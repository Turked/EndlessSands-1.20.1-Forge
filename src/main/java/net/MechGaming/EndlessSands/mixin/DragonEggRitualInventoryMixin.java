package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.event.DragonEggSacrificeEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.CombatTracker;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class DragonEggRitualInventoryMixin {
    @Redirect(method = {"dropEquipment", "getExperienceReward"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/GameRules;getBoolean(Lnet/minecraft/world/level/GameRules$Key;)Z"))
    private boolean endlessSands$keepRitualDeathItems(GameRules rules, GameRules.Key<GameRules.BooleanValue> key) {
        return rules.getBoolean(key) || (Object) this instanceof ServerPlayer player
                && player.getPersistentData().getBoolean(DragonEggSacrificeEvents.KEEP_ITEMS_ON_RITUAL_DEATH);
    }

    @Mixin(ServerPlayer.class)
    public abstract static class Restore {
        @Redirect(method = "restoreFrom", at = @At(value = "INVOKE",
                target = "Lnet/minecraft/world/level/GameRules;getBoolean(Lnet/minecraft/world/level/GameRules$Key;)Z"))
        private boolean endlessSands$restoreRitualDeathItems(GameRules rules, GameRules.Key<GameRules.BooleanValue> key,
                                                             ServerPlayer oldPlayer, boolean keepEverything) {
            return rules.getBoolean(key)
                    || oldPlayer.getPersistentData().getBoolean(DragonEggSacrificeEvents.KEEP_ITEMS_ON_RITUAL_DEATH);
        }
    }

    @Mixin(CombatTracker.class)
    public abstract static class DeathMessage {
        @Shadow @Final private LivingEntity mob;

        @Inject(method = "getDeathMessage", at = @At("HEAD"), cancellable = true)
        private void endlessSands$ritualDeathMessage(CallbackInfoReturnable<Component> callback) {
            if (mob instanceof ServerPlayer player
                    && player.getPersistentData().getBoolean(DragonEggSacrificeEvents.KEEP_ITEMS_ON_RITUAL_DEATH)) {
                callback.setReturnValue(Component.translatable("death.attack.endlesssands.ritual_sand", player.getDisplayName()));
            }
        }
    }
}
