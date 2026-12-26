package net.MechGaming.EndlessSands.client;

import net.MechGaming.EndlessSands.advancement.QuestAdvancementVisibility;
import net.MechGaming.EndlessSands.mixin.ClientAdvancementProgressAccessor;
import net.minecraft.advancements.Advancement;
import net.minecraft.client.Minecraft;

public final class QuestAdvancementDisplay {
    private QuestAdvancementDisplay() { }

    public static boolean isRevealed(Advancement advancement) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return false;
        var advancements = connection.getAdvancements();
        if (advancements.getAdvancements().get(advancement.getId()) == null) return false;
        var progress = ((ClientAdvancementProgressAccessor) advancements).endlessSands$getProgress();
        return QuestAdvancementVisibility.isRevealed(advancement, quest -> {
            var questProgress = progress.get(quest);
            return questProgress != null && questProgress.isDone();
        });
    }
}
