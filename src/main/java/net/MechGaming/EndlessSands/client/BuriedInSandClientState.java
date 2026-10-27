package net.MechGaming.EndlessSands.client;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.client.screen.BuriedInSandScreen;
import net.MechGaming.EndlessSands.network.ModMessages;
import net.MechGaming.EndlessSands.network.packet.EscapeBuriedInSandC2SPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.MechGaming.EndlessSands.worldgen.dimension.ModDimensions;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Set;

@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID, value = Dist.CLIENT)
public final class BuriedInSandClientState {
    private static final Set<Integer> BURIED_PLAYERS =
            new HashSet<>();

    private static boolean dontAskAgain;
    private static boolean transitionActive;
    private static boolean serverReady;
    private static boolean escapeRequested;

    private BuriedInSandClientState() {}

    public static void preview(int entityId) {
        BURIED_PLAYERS.add(entityId);

        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.player == null
                || minecraft.player.getId() != entityId) {
            return;
        }

        transitionActive = true;
        serverReady = escapeRequested = false;

        /*
         * Always cover the screen during the short period before the
         * server's BeginBuriedInSand packet arrives.
         *
         * Do not auto-escape here. The server may not have activated
         * its authoritative state yet.
         */
        if (!(minecraft.screen instanceof BuriedInSandScreen)) {
            minecraft.setScreen(new BuriedInSandScreen());
        }
    }

    public static void begin(int entityId, boolean preparingDimension) {
        BURIED_PLAYERS.add(entityId);

        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.player == null
                || minecraft.player.getId() != entityId) {
            return;
        }

        transitionActive = true;
        serverReady = !preparingDimension;
        escapeRequested = false;
        if (!(minecraft.screen instanceof BuriedInSandScreen)) {
            minecraft.setScreen(new BuriedInSandScreen());
        }
    }

    /** Wait for destination block data; render-mesh compilation is not a loading acknowledgement. */
    public static boolean canEscape() {
        Minecraft minecraft = Minecraft.getInstance();
        return transitionActive && serverReady && !escapeRequested
                && minecraft.player != null && minecraft.level != null
                && minecraft.level.dimension().equals(ModDimensions.ENDLESS_SANDS_LEVEL)
                && minecraft.level.hasChunkAt(minecraft.player.blockPosition());
    }

    public static void requestEscape() {
        if (!canEscape()) return;
        escapeRequested = true;
        ModMessages.sendToServer(new EscapeBuriedInSandC2SPacket());
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END && transitionActive && dontAskAgain && canEscape()) requestEscape();
    }

    @SubscribeEvent
    public static void opening(ScreenEvent.Opening event) {
        if (transitionActive && event.getNewScreen() instanceof ReceivingLevelScreen) {
            event.setNewScreen(new BuriedInSandScreen());
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        BURIED_PLAYERS.clear();
        transitionActive = serverReady = escapeRequested = false;
    }

    public static void end(int entityId) {
        BURIED_PLAYERS.remove(entityId);

        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.player != null
                && minecraft.player.getId() == entityId) {
            transitionActive = serverReady = escapeRequested = false;
            if (minecraft.screen instanceof BuriedInSandScreen) minecraft.setScreen(null);
        }
    }

    public static boolean isBuried(int entityId) {
        return BURIED_PLAYERS.contains(entityId);
    }

    public static boolean getDontAskAgain() {
        return dontAskAgain;
    }

    public static void setDontAskAgain(boolean value) {
        dontAskAgain = value;
    }
}
