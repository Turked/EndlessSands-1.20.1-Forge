package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.fluid.RestrictedFluidBuckets;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DispenserBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DispenserBlock.class)
public abstract class DispenserBucketMixin {
    @Inject(method = "getDispenseMethod", at = @At("RETURN"), cancellable = true, require = 1)
    private void endlessSands$checkEmptyBucket(ItemStack stack, CallbackInfoReturnable<DispenseItemBehavior> callback) {
        if (!stack.is(Items.BUCKET)) return;
        DispenseItemBehavior original = callback.getReturnValue();
        callback.setReturnValue((source, bucket) -> {
            var target = source.getPos().relative(source.getBlockState().getValue(DispenserBlock.FACING));
            if (!RestrictedFluidBuckets.shattersDispenserBucket(source.getLevel(), target)) {
                return original.dispense(source, bucket);
            }
            RestrictedFluidBuckets.shatter(source.getLevel(), target, bucket);
            return bucket.isEmpty() ? ItemStack.EMPTY : bucket;
        });
    }
}
