package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.advancement.QuestAdvancementVisibility;
import net.minecraft.advancements.Advancement;
import net.minecraft.server.advancements.AdvancementVisibilityEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Predicate;

@Mixin(AdvancementVisibilityEvaluator.class)
public abstract class QuestAdvancementVisibilityMixin {
    @Inject(method = "evaluateVisibility(Lnet/minecraft/advancements/Advancement;Ljava/util/function/Predicate;Lnet/minecraft/server/advancements/AdvancementVisibilityEvaluator$Output;)V",
            at = @At("HEAD"), cancellable = true)
    private static void endlessSands$revealQuestsAsTheyProgress(Advancement advancement,
                                                              Predicate<Advancement> completed,
                                                              AdvancementVisibilityEvaluator.Output output,
                                                              CallbackInfo callback) {
        if (!QuestAdvancementVisibility.manages(advancement)) return;
        QuestAdvancementVisibility.evaluate(advancement.getRoot(), completed, output);
        callback.cancel();
    }
}
