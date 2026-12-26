package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.block.ModBlocks;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LivingEntity.class)
public abstract class CursedQuicksandClimbMixin {
    @Redirect(method = "handleRelativeFrictionAndCalculateMovement", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/world/level/block/Block;)Z"))
    private boolean endlessSands$allowPowderSnowBootsToClimbQuicksand(BlockState state, Block powderSnow) {
        return state.is(powderSnow) || state.is(ModBlocks.CURSED_QUICKSAND.get());
    }
}
