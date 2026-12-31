package net.MechGaming.EndlessSands.client;

import com.mojang.blaze3d.shaders.FogShape;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.weather.CursedSandstormWind;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID, value = Dist.CLIENT)
public final class CursedSandstormClient {
    private static final DustParticleOptions DUST = new DustParticleOptions(new Vector3f(0.66F, 0.42F, 0.18F), 0.85F);
    static final float FOG_RED = 208F / 255F;
    static final float FOG_GREEN = 154F / 255F;
    static final float FOG_BLUE = 69F / 255F;
    static final float FOG_START = 0.5F;
    static final float FOG_END = 3F;
    private static ResourceLocation stormDimension;
    private static WindSound windSound;

    private CursedSandstormClient() { }

    public static void update(ResourceLocation dimension, boolean active, float windX, float windZ) {
        stormDimension = active ? dimension : null;
        if (!active) {
            stopWindSound();
            CursedSandstormFogRenderer.releaseDepthBuffer();
            return;
        }
        var minecraft = Minecraft.getInstance();
        if ((windX == 0 && windZ == 0) || !isActive(minecraft) || minecraft.player.getAbilities().flying) return;

        var impulse = new Vec3(windX, 0, windZ);
        Vec3 direction = impulse.normalize();
        double allowance = 0.16 - minecraft.player.getDeltaMovement().dot(direction);
        if (allowance > 0) {
            Vec3 push = direction.scale(Math.min(impulse.length(), allowance));
            minecraft.player.push(push.x, 0, push.z);
        }
    }

    private static boolean isActive(Minecraft minecraft) {
        return stormDimension != null && minecraft.level != null && minecraft.player != null
                && minecraft.player.isAlive() && !minecraft.player.isSpectator()
                && stormDimension.equals(minecraft.level.dimension().location());
    }

    public static boolean obscures(Camera camera) {
        return isActive(Minecraft.getInstance()) && camera.getFluidInCamera() == FogType.NONE
                && !CursedQuicksandClient.isSubmerged(camera);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void fogColor(ViewportEvent.ComputeFogColor event) {
        if (!obscures(event.getCamera())) return;
        event.setRed(FOG_RED);
        event.setGreen(FOG_GREEN);
        event.setBlue(FOG_BLUE);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void fogDistance(ViewportEvent.RenderFog event) {
        if (!obscures(event.getCamera())) return;
        if (event.getMode() == FogRenderer.FogMode.FOG_SKY) {
            event.setNearPlaneDistance(0F);
            event.setFarPlaneDistance(FOG_END);
        } else if (CursedSandstormFogRenderer.isReady()) {
            // The late depth pass handles the visible gradient, while the terrain fog
            // keeps normal fog culling in effect beyond the storm's visibility range.
            event.setNearPlaneDistance(FOG_END);
            event.setFarPlaneDistance(FOG_END + 0.01F);
        } else {
            event.setNearPlaneDistance(FOG_START);
            event.setFarPlaneDistance(FOG_END);
        }
        event.setFogShape(FogShape.SPHERE);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var minecraft = Minecraft.getInstance();
        var camera = minecraft.gameRenderer.getMainCamera();
        if (!obscures(camera)) {
            stopWindSound();
            return;
        }
        if (minecraft.isPaused()) return;
        long tick = minecraft.level.getGameTime();
        var wind = CursedSandstormWind.at(tick);
        if (windSound == null) {
            windSound = new WindSound();
            minecraft.getSoundManager().play(windSound);
        }

        int count = switch (minecraft.options.particles().get()) {
            case ALL -> 7;
            case DECREASED -> 4;
            case MINIMAL -> 2;
        };
        var random = minecraft.level.random;
        Vec3 origin = camera.getPosition();
        Vec3 sideways = new Vec3(-wind.direction().z, 0, wind.direction().x);
        for (int i = 0; i < count; i++) {
            double across = (random.nextDouble() - 0.5) * 5;
            double lift = (random.nextDouble() - 0.5) * 3;
            Vec3 spawn = origin.add(wind.direction().scale(-2.4 + random.nextDouble() * 2.8))
                    .add(sideways.scale(across)).add(0, lift, 0);
            if (!minecraft.level.getBlockState(BlockPos.containing(spawn)).isAir()) continue;
            Vec3 motion = wind.direction().scale(0.24 + 0.28 * wind.gust())
                    .add(sideways.scale(-lift * 0.055)).add(0, across * 0.045 - 0.012, 0);
            var particle = minecraft.particleEngine.createParticle(DUST, spawn.x, spawn.y, spawn.z, 0, 0, 0);
            if (particle != null) {
                particle.setParticleSpeed(motion.x, motion.y, motion.z);
                particle.setLifetime(12 + random.nextInt(9));
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        stormDimension = null;
        stopWindSound();
        CursedSandstormFogRenderer.releaseDepthBuffer();
    }

    private static void stopWindSound() {
        if (windSound != null) {
            Minecraft.getInstance().getSoundManager().stop(windSound);
            windSound = null;
        }
    }

    private static final class WindSound extends AbstractTickableSoundInstance {
        WindSound() {
            super(SoundEvents.AMBIENT_SOUL_SAND_VALLEY_LOOP.value(), SoundSource.WEATHER, RandomSource.create());
            looping = true;
            relative = true;
            attenuation = Attenuation.NONE;
            volume = 0.36F;
        }

        @Override
        public void tick() {
            var minecraft = Minecraft.getInstance();
            if (!isActive(minecraft)) {
                stop();
                return;
            }
            float gust = (float) CursedSandstormWind.at(minecraft.level.getGameTime()).gust();
            volume = 0.32F + gust * 0.36F;
            pitch = 0.84F + gust * 0.18F;
        }
    }
}
