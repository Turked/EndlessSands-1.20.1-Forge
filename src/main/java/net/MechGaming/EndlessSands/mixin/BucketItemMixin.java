package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.fluid.BattlegroundLiquidEvaporation;
import net.MechGaming.EndlessSands.fluid.RestrictedFluidBuckets;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.event.ForgeEventFactory;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BucketItem.class)
public abstract class BucketItemMixin {
    @Shadow(remap = false)
    public abstract Fluid getFluid();

    @Inject(method = "emptyContents(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;"
            + "Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At(value = "INVOKE", target = "Ljava/util/Optional;isPresent()Z", remap = false),
            cancellable = true, require = 1, remap = false)
    private void endlessSands$evaporateBattlegroundLiquid(@Nullable Player player, Level level, BlockPos pos,
            @Nullable BlockHitResult hit, @Nullable ItemStack stack, CallbackInfoReturnable<Boolean> callback) {
        // Vanilla has resolved the target and checked that this bucket can be emptied there.
        if (BattlegroundLiquidEvaporation.tryEvaporate(level, pos, getFluid(), player)) {
            callback.setReturnValue(true);
        }
    }

    @Redirect(method = "use", at = @At(value = "INVOKE", remap = false, target =
            "Lnet/minecraftforge/event/ForgeEventFactory;onBucketUse(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/phys/HitResult;)Lnet/minecraft/world/InteractionResultHolder;"),
            require = 1)
    private InteractionResultHolder<ItemStack> endlessSands$shatterBucket(
            Player player, Level level, ItemStack stack, HitResult target) {
        if (stack.is(Items.BUCKET) && target instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && level.mayInteract(player, hit.getBlockPos())
                && player.mayUseItemAt(hit.getBlockPos().relative(hit.getDirection()), hit.getDirection(), stack)
                && RestrictedFluidBuckets.shattersBucket(level.getFluidState(hit.getBlockPos()))) {
            RestrictedFluidBuckets.shatter(level, hit.getBlockPos(), stack);
            return InteractionResultHolder.sidedSuccess(stack.isEmpty() ? ItemStack.EMPTY : stack, level.isClientSide);
        }
        return ForgeEventFactory.onBucketUse(player, level, stack, target);
    }
}
