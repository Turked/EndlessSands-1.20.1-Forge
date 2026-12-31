package net.MechGaming.EndlessSands.client;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.item.ModItems;
import net.MechGaming.EndlessSands.network.ModMessages;
import net.MechGaming.EndlessSands.network.packet.MorseTranslationC2SPacket;
import net.MechGaming.EndlessSands.sound.ModSounds;
import net.MechGaming.EndlessSands.util.MorseCodeDecoder;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Local input feedback uses wall time, so the device keeps its rhythm despite server lag. */
@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID, value = Dist.CLIENT)
public final class MorseCodeDeviceClient {
    private static final MorseCodeDecoder DECODER = new MorseCodeDecoder();
    private static Player owner;
    private static Tone tone;
    private static String reportedTranslation = "";

    private MorseCodeDeviceClient() {
    }

    public static void press(Player player) {
        if (player != Minecraft.getInstance().player || DECODER.isPressed()) return;
        if (owner != player) clear();
        owner = player;
        DECODER.press(Util.getMillis());
        if (tone != null) Minecraft.getInstance().getSoundManager().stop(tone);
        tone = new Tone();
        Minecraft.getInstance().getSoundManager().play(tone);
        show();
    }

    public static void release(LivingEntity entity) {
        if (entity != owner) return;
        DECODER.release(Util.getMillis());
        if (tone != null) tone.release();
        show();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || owner == null) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != owner || minecraft.level == null || !owner.isAlive()
                || minecraft.screen != null && !keepsTranslation(minecraft.screen)
                || !(owner.getMainHandItem().is(ModItems.MORSE_CODE_DEVICE.get())
                || owner.getOffhandItem().is(ModItems.MORSE_CODE_DEVICE.get()))) {
            clear();
            return;
        }
        if (DECODER.isPressed() && !owner.isUsingItem()) release(owner);
        DECODER.tick(Util.getMillis());
        show();
    }

    @SubscribeEvent
    public static void opening(ScreenEvent.Opening event) {
        if (owner == null || event.getNewScreen() == null) return;
        Minecraft minecraft = Minecraft.getInstance();
        // Release the keyed tone and let the current letter finish while reading or answering.
        if (owner == minecraft.player && owner.isUsingItem() && minecraft.gameMode != null) {
            minecraft.gameMode.releaseUsingItem(owner);
        }
        release(owner);
        if (!keepsTranslation(event.getNewScreen())) clear();
    }

    private static boolean keepsTranslation(Screen screen) {
        return screen instanceof ChatScreen || screen instanceof AdvancementsScreen;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }

    private static void show() {
        if (owner == null) return;
        owner.displayClientMessage(Component.literal(DECODER.display(Util.getMillis())), true);
        String text = DECODER.translatedText();
        if (!text.equals(reportedTranslation)) {
            reportedTranslation = text;
            if (MorseCodeDecoder.containsKeyword(text, "KILL") || MorseCodeDecoder.containsKeyword(text, "THE")
                    || MorseCodeDecoder.containsKeyword(text, "BOSS")) {
                ModMessages.sendToServer(new MorseTranslationC2SPacket(text));
            }
        }
    }

    private static void clear() {
        if (tone != null) Minecraft.getInstance().getSoundManager().stop(tone);
        if (owner != null) owner.displayClientMessage(Component.empty(), true);
        tone = null;
        owner = null;
        reportedTranslation = "";
        DECODER.clear();
    }

    private static final class Tone extends AbstractTickableSoundInstance {
        private final long started = Util.getMillis();
        private long end = Long.MAX_VALUE;

        private Tone() {
            super(ModSounds.MORSE_CODE_TONE.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            relative = true;
            attenuation = Attenuation.NONE;
            // The constant-amplitude sample loops in OpenAL without replaying a note-block attack/decay.
            looping = true;
            delay = 0;
            volume = 0.45F;
        }

        private void release() {
            end = Math.max(started + 100, Util.getMillis());
        }

        @Override
        public void tick() {
            if (Util.getMillis() >= end) stop();
        }
    }
}
