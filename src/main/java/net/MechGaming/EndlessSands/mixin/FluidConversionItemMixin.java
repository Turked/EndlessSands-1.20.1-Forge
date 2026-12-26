package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.fluid.FluidConversion;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemEntity.class)
public abstract class FluidConversionItemMixin {
    @Inject(method = "fireImmune", at = @At("HEAD"), cancellable = true, require = 1)
    private void endlessSands$protectNetherStarsFromFire(CallbackInfoReturnable<Boolean> callback) {
        ItemEntity item = (ItemEntity) (Object) this;
        // Covers lava, direct fire damage and burning before the item reaches a source.
        if (item.getItem().is(Items.NETHER_STAR)) callback.setReturnValue(true);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void endlessSands$convertFluidBeforeBurning(CallbackInfo callback) {
        ItemEntity item = (ItemEntity) (Object) this;
        FluidConversion.tryConvert(item);
        if (item.isRemoved()) callback.cancel();
    }

    @Inject(method = "tryToMerge", at = @At("HEAD"), cancellable = true)
    private void endlessSands$keepMobDropsSeperate(ItemEntity other, CallbackInfo callback){
        ItemEntity item = (ItemEntity) (Object) this;
        if (FluidConversion.isMobDrop(item) != FluidConversion.isMobDrop(other)){
            callback.cancel();
        }
    }
}
