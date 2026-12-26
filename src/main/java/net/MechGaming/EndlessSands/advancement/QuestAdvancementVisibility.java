package net.MechGaming.EndlessSands.advancement;

import net.MechGaming.EndlessSands.EndlessSands;
import net.minecraft.advancements.Advancement;
import net.minecraft.server.advancements.AdvancementVisibilityEvaluator;

import java.util.function.Predicate;

public final class QuestAdvancementVisibility {
    private QuestAdvancementVisibility() { }

    public static boolean manages(Advancement advancement) {
        Advancement root = advancement.getRoot();
        return EndlessSands.MOD_ID.equals(root.getId().getNamespace()) && root.getDisplay() != null;
    }

    public static boolean isRevealed(Advancement advancement, Predicate<Advancement> completed) {
        var display = advancement.getDisplay();
        if (display == null) return false;
        if (completed.test(advancement)) return true;
        if (display.isHidden()) return false;

        Advancement prerequisite = advancement.getParent();
        return prerequisite == null ? "a_far_off_voice".equals(advancement.getId().getPath())
                : completed.test(prerequisite);
    }

    public static void evaluate(Advancement root, Predicate<Advancement> completed,
                                AdvancementVisibilityEvaluator.Output output) {
        include(root, completed, output);
    }

    private static boolean include(Advancement advancement, Predicate<Advancement> completed,
                                   AdvancementVisibilityEvaluator.Output output) {
        boolean send = isRevealed(advancement, completed);
        // The client needs the intervening parents to build an out-of-order branch.
        for (Advancement child : advancement.getChildren()) {
            if (include(child, completed, output)) send = true;
        }
        output.accept(advancement, send);
        return send;
    }
}
