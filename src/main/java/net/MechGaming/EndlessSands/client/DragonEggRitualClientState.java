package net.MechGaming.EndlessSands.client;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.event.DragonEggSacrificeEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CameraType;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Keeps input devices from steering the ritual camera between server position updates. */
@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID, value = Dist.CLIENT)
public final class DragonEggRitualClientState {
    private static boolean active;
    private static float yaw;
    private static float initialPitch;
    private static int ticks;
    private static CameraType previousCamera;

    private DragonEggRitualClientState() { }

    public static void set(boolean enabled, float lockedYaw, float lockedPitch) {
        Minecraft minecraft = Minecraft.getInstance();
        if (enabled && !active) {
            previousCamera = minecraft.options.getCameraType();
        } else if (!enabled && active && previousCamera != null) {
            minecraft.options.setCameraType(previousCamera);
            previousCamera = null;
        }
        active = enabled;
        yaw = lockedYaw;
        initialPitch = lockedPitch;
        ticks = 0;
        if (enabled) lockPlayer(0);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (!active || event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        ticks++;
        lockPlayer(0);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void render(TickEvent.RenderTickEvent event) {
        if (!active || event.phase != TickEvent.Phase.START) return;
        // Runs after mouse/controller updates and before camera placement, including third person.
        lockPlayer(event.renderTickTime);
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && !BuriedInSandClientState.isBuried(minecraft.player.getId())
                && DragonEggSacrificeEvents.isHeadBuried(minecraft.player)) {
            BuriedInSandClientState.begin(minecraft.player.getId(), true);
        }
    }

    private static void lockPlayer(float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        minecraft.player.setYRot(yaw);
        minecraft.player.yRotO = yaw;
        minecraft.player.yHeadRot = minecraft.player.yHeadRotO = yaw;
        minecraft.player.yBodyRot = minecraft.player.yBodyRotO = yaw;
        minecraft.player.setXRot(pitch(partialTick));
        minecraft.player.xRotO = minecraft.player.getXRot();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        if (!active) return;
        event.setYaw(yaw);
        event.setPitch(pitch((float) event.getPartialTick()));
        event.setRoll(0);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void movement(MovementInputUpdateEvent event) {
        if (!active || event.getEntity() != Minecraft.getInstance().player) return;
        var input = event.getInput();
        input.forwardImpulse = 0;
        input.leftImpulse = 0;
        input.up = input.down = input.left = input.right = input.jumping = input.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void interaction(InputEvent.InteractionKeyMappingTriggered event) {
        if (active) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        set(false, 0, 0);
    }

    private static float pitch(float partialTick) {
        float progress = Mth.clamp((ticks + partialTick - (DragonEggSacrificeEvents.DURATION_TICKS
                - DragonEggSacrificeEvents.CAMERA_PAN_TICKS)) / DragonEggSacrificeEvents.CAMERA_PAN_TICKS, 0F, 1F);
        return Mth.lerp(progress * progress * (3F - 2F * progress), initialPitch, -90F);
    }
}
