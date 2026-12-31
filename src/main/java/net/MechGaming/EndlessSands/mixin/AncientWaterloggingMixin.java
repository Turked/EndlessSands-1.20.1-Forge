package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.util.AncientWaterlogging;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.FlowingFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SimpleWaterloggedBlock.class)
public interface AncientWaterloggingMixin {
    @Mixin(BlockItem.class)
    abstract class Placement {
        @Inject(method = "getPlacementState", at = @At("RETURN"), cancellable = true)
        private void endlessSands$preserveWaterWhenPlacingBlock(BlockPlaceContext context,
                                                              CallbackInfoReturnable<BlockState> callback) {
            BlockState placed = callback.getReturnValue();
            if (placed == null || !AncientWaterlogging.canContain(placed)
                    || !(placed.getBlock() instanceof SimpleWaterloggedBlock container)) return;
            var fluid = context.getLevel().getFluidState(context.getClickedPos());
            if (AncientWaterlogging.supports(fluid.getType()) && (placed.getValue(BlockStateProperties.WATERLOGGED)
                    || container.canPlaceLiquid(context.getLevel(), context.getClickedPos(), placed, Fluids.WATER))) {
                callback.setReturnValue(AncientWaterlogging.withFluid(placed, fluid));
            }
        }
    }

    /** Respect host-specific placement behavior, including extinguishing candles and campfires. */
    @Mixin(FlowingFluid.class)
    abstract class Flowing {
        @Redirect(method = "canHoldFluid", at = @At(value = "INVOKE",
                target = "Lnet/minecraft/world/level/block/LiquidBlockContainer;canPlaceLiquid(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/Fluid;)Z"))
        private boolean endlessSands$allowAncientWater(LiquidBlockContainer container, BlockGetter level,
                BlockPos pos, BlockState state, Fluid fluid) {
            return container.canPlaceLiquid(level, pos, state,
                    container instanceof SimpleWaterloggedBlock && AncientWaterlogging.canContain(state)
                            && state.getFluidState().isEmpty() && AncientWaterlogging.supports(fluid)
                            ? Fluids.WATER : fluid);
        }

        @Redirect(method = "spreadTo", at = @At(value = "INVOKE",
                target = "Lnet/minecraft/world/level/block/LiquidBlockContainer;placeLiquid(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)Z"))
        private boolean endlessSands$preserveAncientWater(LiquidBlockContainer container, LevelAccessor level,
                BlockPos pos, BlockState state, FluidState fluid) {
            if (!(container instanceof SimpleWaterloggedBlock) || !AncientWaterlogging.canContain(state)
                    || !AncientWaterlogging.supports(fluid.getType())) {
                return container.placeLiquid(level, pos, state, fluid);
            }
            if (!state.getFluidState().isEmpty()) return AncientWaterlogging.placeLiquid(level, pos, state, fluid);
            // Some waterloggable blocks have their own placement actions (such as extinguishing
            // candles). Let them run, then preserve the actual incoming flow rather than a source.
            boolean placed = container.placeLiquid(level, pos, state, fluid);
            if (!placed) placed = container.placeLiquid(level, pos, state, Fluids.WATER.getSource(false));
            BlockState filled = level.getBlockState(pos);
            if (placed && !level.isClientSide() && filled.is(state.getBlock())
                    && filled.getValue(BlockStateProperties.WATERLOGGED)) {
                BlockState converted = AncientWaterlogging.withFluid(filled, fluid);
                if (!converted.equals(filled)) level.setBlock(pos, converted, 3);
                Fluid stored = converted.getFluidState().getType();
                level.scheduleTick(pos, stored, stored.getTickDelay(level));
            }
            return placed;
        }
    }

    /**
     * @author Endless Sands
     * @reason Accept ancient water in addition to vanilla water. Interface methods cannot use injectors.
     */
    @Overwrite
    default boolean canPlaceLiquid(BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) {
        return AncientWaterlogging.canContain(state) ? AncientWaterlogging.canAccept(state, fluid) : fluid == Fluids.WATER;
    }

    /**
     * @author Endless Sands
     * @reason Preserve contained fluid identity while retaining vanilla placement and tick behavior.
     */
    @Overwrite
    default boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluidState) {
        if (AncientWaterlogging.canContain(state)) return AncientWaterlogging.placeLiquid(level, pos, state, fluidState);
        if (state.getValue(BlockStateProperties.WATERLOGGED)
                || fluidState.getType() != Fluids.WATER) return false;
        if (!level.isClientSide()) {
            BlockState filled = state.setValue(BlockStateProperties.WATERLOGGED, true);
            level.setBlock(pos, filled, 3);
            Fluid fluid = filled.getFluidState().getType();
            level.scheduleTick(pos, fluid, fluid.getTickDelay(level));
        }
        return true;
    }

    /**
     * @author Endless Sands
     * @reason Prevent old waterlogging hosts from yielding a creative-only filled bucket.
     */
    @Overwrite
    default ItemStack pickupBlock(LevelAccessor level, BlockPos pos, BlockState state) {
        if (state.getValue(BlockStateProperties.WATERLOGGED)) {
            if (AncientWaterlogging.isAncient(state) || !state.getFluidState().isSource()) return ItemStack.EMPTY;
            BlockState dry = state.setValue(BlockStateProperties.WATERLOGGED, false);
            if (AncientWaterlogging.canContain(state)) {
                dry = AncientWaterlogging.withFluid(state, Fluids.EMPTY.defaultFluidState());
            }
            level.setBlock(pos, dry, 3);
            if (!state.canSurvive(level, pos)) level.destroyBlock(pos, true);
            return new ItemStack(Items.WATER_BUCKET);
        }
        return ItemStack.EMPTY;
    }
}
