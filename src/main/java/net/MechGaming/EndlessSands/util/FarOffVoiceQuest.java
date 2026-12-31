package net.MechGaming.EndlessSands.util;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.Advancement;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.regex.Pattern;

/** Per-player conversation progress; completing the conversation never awards a boss kill. */
public final class FarOffVoiceQuest {
    private static final String ROOT = "a_far_off_voice";
    private static final String SECOND = "a_far_off_voice_ii";
    private static final String THIRD = "a_far_off_voice_iii";
    private static final String FOURTH = "a_far_off_voice_iv";
    private static final String CRAFT = "craft_a_translator";
    private static final String TRANSLATE_KILL = "translate_the_message";
    private static final String TRANSLATE_THE = "translate_the_message_ii";
    private static final String TRANSLATE_BOSS = "translate_the_message_iii";
    private static final String TRANSLATED = "translated_message";
    private static final ResourceLocation TRANSLATOR_RECIPE = ResourceLocation.fromNamespaceAndPath(
            EndlessSands.MOD_ID, "morse_code_device");
    private static final Pattern KILL_WORD = Pattern.compile("(?iu)(?<![\\p{L}\\p{N}_])kill(?![\\p{L}\\p{N}_])");
    private static final Pattern THE_WORD = Pattern.compile("(?iu)(?<![\\p{L}\\p{N}_])the(?![\\p{L}\\p{N}_])");
    private static final Pattern BOSS_WORD = Pattern.compile("(?iu)(?<![\\p{L}\\p{N}_])boss(?![\\p{L}\\p{N}_])");
    private static final Map<ServerPlayer, Integer> GREETINGS = new WeakHashMap<>();
    private static final ConcurrentLinkedQueue<PendingAnswer> ANSWERS = new ConcurrentLinkedQueue<>();

    private FarOffVoiceQuest() {
    }

    public static void queueGreeting(ServerPlayer player) {
        // Wait for the client's first position acknowledgement before starting the grace period.
        GREETINGS.put(player, Integer.MAX_VALUE);
    }

    public static void joinedWorld(ServerPlayer player) {
        if (GREETINGS.getOrDefault(player, 0) == Integer.MAX_VALUE) {
            GREETINGS.put(player, player.tickCount + 40);
        }
    }

    public static void disconnected(ServerPlayer player) {
        GREETINGS.remove(player);
        ANSWERS.removeIf(answer -> answer.player == player);
    }

    public static void queueAnswer(ServerPlayer player, String message) {
        ANSWERS.add(new PendingAnswer(player, message, player.server.getTickCount() + 1));
    }

    // Do this every tick
    public static void tick(ServerPlayer player) {
        if (player.tickCount % 5 == 0) updateCollectedFragments(player);
        Integer greetingAt = GREETINGS.get(player);
        if (greetingAt != null && player.tickCount >= greetingAt) {
            GREETINGS.remove(player);
            greet(player);
        }
        for (PendingAnswer pending : ANSWERS) {
            if (pending.player == player && player.server.getTickCount() >= pending.tick
                    && ANSWERS.remove(pending)) {
                answer(player, pending.message);
            }
        }
    }

    public static void greet(ServerPlayer player) {
        // Existing saves completed Voice I before it had a recipe reward. Repair their
        // recipe books even after the final clue, without repeating a completed conversation.
        if (done(player, ROOT) && !player.getRecipeBook().contains(TRANSLATOR_RECIPE)) {
            player.awardRecipesByKey(new ResourceLocation[]{TRANSLATOR_RECIPE});
        }
        if (done(player, SECOND)) award(player, TRANSLATE_KILL, TRANSLATED);
        if (done(player, THIRD)) award(player, TRANSLATE_THE, TRANSLATED);
        if (done(player, FOURTH)) {
            award(player, TRANSLATE_BOSS, TRANSLATED);
            return;
        }
        award(player, ROOT, "show_tab");
        say(player, done(player, THIRD) ? "-... --- ... ..."
                : done(player, SECOND) ? "- .... ." : "-.- .. .-.. .-..");
    }

    public static void answer(ServerPlayer player, String message) {
        if (!done(player, ROOT) || done(player, FOURTH)) {
            return;
        }
        if (!done(player, SECOND) && done(player, TRANSLATE_KILL) && KILL_WORD.matcher(message).find()) {
            if (award(player, SECOND, "decoded_kill")) {
                say(player, "- .... .");
            }
        } else if (done(player, SECOND) && !done(player, THIRD)
                && done(player, TRANSLATE_THE) && THE_WORD.matcher(message).find()) {
            if (award(player, THIRD, "decoded_the")) {
                say(player, "-... --- ... ...");
            }
        } else if (done(player, THIRD) && done(player, TRANSLATE_BOSS) && BOSS_WORD.matcher(message).find()) {
            award(player, FOURTH, "decoded_boss");
        }
    }

    public static void translated(ServerPlayer player, String text) {
        if (!player.getMainHandItem().is(ModItems.MORSE_CODE_DEVICE.get())
                && !player.getOffhandItem().is(ModItems.MORSE_CODE_DEVICE.get())) return;
        if (done(player, THIRD) && MorseCodeDecoder.containsKeyword(text, "BOSS")) {
            award(player, TRANSLATE_BOSS, TRANSLATED);
        } else if (done(player, SECOND) && MorseCodeDecoder.containsKeyword(text, "THE")) {
            award(player, TRANSLATE_THE, TRANSLATED);
        } else if (done(player, CRAFT) && MorseCodeDecoder.containsKeyword(text, "KILL")) {
            award(player, TRANSLATE_KILL, TRANSLATED);
        }
    }

    public static void ruinsHintDelivered(ServerPlayer player) {
        award(player, "discover_ruins", "located_battleground_ruins");
    }

    public static boolean needsRuinsArrival(ServerPlayer player) {
        return done(player, "discover_ruins") && shouldSendRuinsHint(player);
    }

    public static boolean shouldSendRuinsHint(ServerPlayer player) {
        return !hasReachedRuins(player);
    }

    public static boolean hasReachedRuins(ServerPlayer player) {
        return done(player, "go_to_ruins");
    }

    public static void reachedRuins(ServerPlayer player) {
        award(player, "go_to_ruins", "reached_ruins");
    }

    public static void restoredBattlegrounds(ServerPlayer player) {
        if (hasReachedRuins(player) && !done(player, "restore_the_battlegrounds")) {
            award(player, "restore_the_battlegrounds", "discovered_ruins");
        }
    }

    public static void restoreExistingRuinsProgress(ServerPlayer player) {
        if (done(player, "discover_ruins") && done(player, "restore_the_battlegrounds")) reachedRuins(player);
    }

    public static void updateCollectedFragments(ServerPlayer player) {
        if (done(player, "collect_fragments")) return;
        int eyes = 0;
        int stars = 0;
        int eggs = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(ModTags.Items.ELDER_EYES)) eyes += stack.getCount();
            if (stack.is(Items.NETHER_STAR)) stars += stack.getCount();
            if (stack.is(Items.DRAGON_EGG)) eggs += stack.getCount();
        }
        if (eyes >= 1) award(player, "collect_fragments", "ocean_fragment_1");
        if (eyes >= 2) award(player, "collect_fragments", "ocean_fragment_2");
        if (stars >= 1) award(player, "collect_fragments", "nether_fragment_1");
        if (stars >= 2) award(player, "collect_fragments", "nether_fragment_2");
        if (eggs >= 1) award(player, "collect_fragments", "dragon_egg");
    }

    private static void say(ServerPlayer player, String message) {
        player.sendSystemMessage(Component.literal("<A Far Off Voice> " + message)
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private static boolean award(ServerPlayer player, String path, String criterion) {
        Advancement advancement = advancement(player, path);
        return advancement != null && player.getAdvancements().award(advancement, criterion);
    }

    private static boolean done(ServerPlayer player, String path) {
        Advancement advancement = advancement(player, path);
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    private static Advancement advancement(ServerPlayer player, String path) {
        return player.server.getAdvancements().getAdvancement(
                ResourceLocation.fromNamespaceAndPath(EndlessSands.MOD_ID, path));
    }

    private record PendingAnswer(ServerPlayer player, String message, int tick) {
    }
}
