package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.fluid.RestrictedFluidBuckets;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LiquidBlock.class)
public abstract class LiquidBlockPickupMixin {
    @Inject(method = "pickupBlock", at = @At("HEAD"), cancellable = true, require = 1)
    private void endlessSands$preventFilledBucket(LevelAccessor level, BlockPos pos, BlockState state,
                                                  CallbackInfoReturnable<ItemStack> callback) {
        if (RestrictedFluidBuckets.shattersBucket(state.getFluidState())) callback.setReturnValue(ItemStack.EMPTY);
    }
}
