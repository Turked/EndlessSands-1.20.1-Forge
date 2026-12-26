package net.MechGaming.EndlessSands.client;

import com.mojang.math.Axis;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.MechGaming.EndlessSands.network.packet.DragonEggRitualS2CPacket.Scene;
import net.MechGaming.EndlessSands.util.DragonEggRitualAnimation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;
import java.util.function.Consumer;

@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID, value = Dist.CLIENT)
public final class DragonEggRitualClientState {
    private static Scene scene;
    private static RenderBorder sceneBarrier;
    private static ResourceLocation stormDimension;
    private static List<RenderBorder> stormBarriers = List.of();

    private DragonEggRitualClientState() { }

    public static void set(Scene current) {
        scene = current;
        sceneBarrier = current == null ? null : new RenderBorder(current.bounds());
    }

    public static void setStormBarriers(ResourceLocation dimension, List<BoundingBox> bounds) {
        stormDimension = dimension;
        stormBarriers = bounds.stream().map(RenderBorder::new).toList();
    }

    public static void forEachBarrier(ResourceLocation dimension, Consumer<WorldBorder> draw) {
        boolean storm = dimension.equals(stormDimension);
        if (storm) stormBarriers.forEach(draw);
        if (scene != null && dimension.equals(scene.dimension())
                && (!storm || stormBarriers.stream().noneMatch(border -> border.bounds.isInside(scene.center())))) {
            draw.accept(sceneBarrier);
        }
    }

    public static Vec3 chainTarget(Level level, BlockPos beacon, float partialTick) {
        if (scene == null || !level.dimension().location().equals(scene.dimension())) return null;
        BlockPos landing = beacon.getX() < scene.center().getX() || beacon.getZ() < scene.center().getZ()
                ? scene.leftHalf() : scene.rightHalf();
        int side = landing.equals(scene.leftHalf()) ? -1 : 1;
        if (beacon.getY() != landing.getY()
                || (scene.alongZ() ? beacon.getX() != landing.getX() || beacon.getZ() != landing.getZ() + side
                    : beacon.getZ() != landing.getZ() || beacon.getX() != landing.getX() + side)) return null;

        var pose = DragonEggRitualAnimation.sample(elapsed(level, partialTick), side, landingDistance(scene, landing));
        var position = new Vector3f(side * 7F / 16F, -1F / 32F, 0);
        position.rotateX((float) Math.toRadians(pose.halfX())).add((float) pose.offset(), 0, 0);
        new Quaternionf().rotateY(scene.alongZ() ? -(float) Math.PI / 2 : 0)
                .rotateZ((float) Math.toRadians(pose.wholeZ()))
                .rotateX((float) Math.toRadians(pose.wholeX())).transform(position);
        return Vec3.atCenterOf(scene.center().above()).add(position.x, position.y, position.z);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null) return;
        var dimension = level.dimension().location();
        if (scene == null || !dimension.equals(scene.dimension())) return;
        float elapsed = elapsed(level, event.getPartialTick());
        if (elapsed >= DragonEggRitualAnimation.LAND_TICK) return;
        var buffers = minecraft.renderBuffers().bufferSource();
        var camera = event.getCamera().getPosition();
        var poses = event.getPoseStack();
        poses.pushPose();
        poses.translate(-camera.x, -camera.y, -camera.z);
        for (int side : new int[]{-1, 1}) {
            BlockPos landing = side < 0 ? scene.leftHalf() : scene.rightHalf();
            var pose = DragonEggRitualAnimation.sample(elapsed, side, landingDistance(scene, landing));
            var half = side < 0 ? ModBlocks.DRAGON_EGG_LEFT_HALF : ModBlocks.DRAGON_EGG_RIGHT_HALF;
            Vec3 center = Vec3.atCenterOf(scene.center().above());
            poses.pushPose();
            poses.translate(center.x, center.y, center.z);
            if (scene.alongZ()) poses.mulPose(Axis.YP.rotationDegrees(-90));
            poses.mulPose(Axis.ZP.rotationDegrees(pose.wholeZ()));
            poses.mulPose(Axis.XP.rotationDegrees(pose.wholeX()));
            poses.translate(pose.offset(), 0, 0);
            poses.mulPose(Axis.XP.rotationDegrees(pose.halfX()));
            poses.translate(-0.5D, -0.5D, -0.5D);
            minecraft.getBlockRenderer().renderSingleBlock(half.get().defaultBlockState(), poses, buffers,
                    LevelRenderer.getLightColor(level, scene.center().above()), OverlayTexture.NO_OVERLAY);
            poses.popPose();
        }
        poses.popPose();
    }

    private static final class RenderBorder extends WorldBorder {
        private final BoundingBox bounds;

        private RenderBorder(BoundingBox bounds) {
            this.bounds = bounds;
        }

        @Override public double getMinX() { return bounds.minX(); }
        @Override public double getMaxX() { return bounds.maxX() + 1.0; }
        @Override public double getMinZ() { return bounds.minZ(); }
        @Override public double getMaxZ() { return bounds.maxZ() + 1.0; }
    }

    private static double landingDistance(Scene active, BlockPos landing) {
        return active.alongZ() ? Math.abs(landing.getZ() - active.center().getZ())
                : Math.abs(landing.getX() - active.center().getX());
    }

    private static float elapsed(Level level, float partialTick) {
        return Math.max(0, level.getGameTime() - scene.startTick() + partialTick);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        set(null);
        setStormBarriers(null, List.of());
    }
}
