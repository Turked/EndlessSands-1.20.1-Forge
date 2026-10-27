package net.MechGaming.EndlessSands.util;

import net.MechGaming.EndlessSands.EndlessSands;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.Advancement;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.advancements.AdvancementVisibilityEvaluator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** Per-player conversation progress; completing the conversation never awards a boss kill. */
public final class FarOffVoiceQuest {
    private static final String ROOT = "a_far_off_voice";
    private static final String SECOND = "a_far_off_voice_ii";
    private static final String THIRD = "a_far_off_voice_iii";
    private static final String FOURTH = "a_far_off_voice_iv";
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

    public static void tick(ServerPlayer player) {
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
        if (player.tickCount % 5 == 0) {
            updateCollectedFragments(player);
            if (done(player, "discover_ruins")) {
                award(player, "restore_the_battlegrounds", "discovered_ruins");
            }
        }
    }

    public static void greet(ServerPlayer player) {
        // Existing saves completed Voice I before it had a recipe reward. Repair their
        // recipe books even after the final clue, without repeating a completed conversation.
        if (done(player, ROOT) && !player.getRecipeBook().contains(TRANSLATOR_RECIPE)) {
            player.awardRecipesByKey(new ResourceLocation[]{TRANSLATOR_RECIPE});
        }
        if (done(player, FOURTH)) return;
        award(player, ROOT, "show_tab");
        say(player, done(player, THIRD) ? "-... --- ... ..."
                : done(player, SECOND) ? "- .... ." : "-.- .. .-.. .-..");
    }

    public static void answer(ServerPlayer player, String message) {
        if (!done(player, ROOT) || done(player, FOURTH)) {
            return;
        }
        if (!done(player, SECOND) && KILL_WORD.matcher(message).find()) {
            if (award(player, SECOND, "decoded_kill")) {
                say(player, "- .... .");
            }
        } else if (done(player, SECOND) && !done(player, THIRD) && THE_WORD.matcher(message).find()) {
            if (award(player, THIRD, "decoded_the")) {
                say(player, "-... --- ... ...");
            }
        } else if (done(player, THIRD) && BOSS_WORD.matcher(message).find()) {
            award(player, FOURTH, "decoded_boss");
        }
    }

    public static void updateCollectedFragments(ServerPlayer player) {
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

    /**
     * The server reveals one quest at a time instead of vanilla's two-generation preview.
     * DisplayInfo.hidden must stay false: the client otherwise hides a revealed, unfinished quest.
     */
    public static boolean evaluateVisibility(Advancement root, Predicate<Advancement> completed,
                                             AdvancementVisibilityEvaluator.Output output) {
        if (!root.getId().getNamespace().equals(EndlessSands.MOD_ID)
                || !(root.getId().getPath().equals(ROOT)
                || root.getId().getPath().equals("what_have_i_done"))) {
            return false;
        }

        List<Advancement> quests = new ArrayList<>();
        collect(root, quests);
        boolean decoded = quests.stream().filter(quest -> Set.of(ROOT, SECOND, THIRD, FOURTH)
                .contains(quest.getId().getPath()) && completed.test(quest)).count() == 4;
        Set<Advancement> visible = new HashSet<>();
        for (Advancement quest : quests) {
            String path = quest.getId().getPath();
            boolean show = completed.test(quest) || switch (path) {
                case ROOT -> true;
                case SECOND, THIRD, FOURTH -> false;
                case "slay_the_champion" -> decoded;
                default -> quest.getParent() != null && completed.test(quest.getParent());
            };
            if (show) {
                // Earned descendants still work out of order and need their connecting parents.
                for (Advancement ancestor = quest; ancestor != null; ancestor = ancestor.getParent()) {
                    visible.add(ancestor);
                }
            }
        }
        quests.forEach(quest -> output.accept(quest, visible.contains(quest)));
        return true;
    }

    private static void collect(Advancement advancement, List<Advancement> quests) {
        quests.add(advancement);
        advancement.getChildren().forEach(child -> collect(child, quests));
    }

    private record PendingAnswer(ServerPlayer player, String message, int tick) {
    }
}
