package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.fluid.AncientOceanWaterFluid;
import net.MechGaming.EndlessSands.item.ModItems;
import net.MechGaming.EndlessSands.util.AncientWaterlogging;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(SimpleWaterloggedBlock.class)
public interface AncientWaterloggingMixin {
    /** Respect host-specific placement behavior, including extinguishing candles and campfires. */
    @Mixin(FlowingFluid.class)
    abstract class Flowing {
        @Redirect(method = "canHoldFluid", at = @At(value = "INVOKE",
                target = "Lnet/minecraft/world/level/block/LiquidBlockContainer;canPlaceLiquid(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/Fluid;)Z"))
        private boolean endlessSands$allowAncientWater(LiquidBlockContainer container, BlockGetter level,
                BlockPos pos, BlockState state, Fluid fluid) {
            return container.canPlaceLiquid(level, pos, state,
                    container instanceof SimpleWaterloggedBlock && AncientWaterlogging.canContain(state)
                            && fluid instanceof AncientOceanWaterFluid ? Fluids.WATER : fluid);
        }

        @Redirect(method = "spreadTo", at = @At(value = "INVOKE",
                target = "Lnet/minecraft/world/level/block/LiquidBlockContainer;placeLiquid(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)Z"))
        private boolean endlessSands$preserveAncientWater(LiquidBlockContainer container, LevelAccessor level,
                BlockPos pos, BlockState state, FluidState fluid) {
            if (!(container instanceof SimpleWaterloggedBlock) || !AncientWaterlogging.canContain(state)
                    || !(fluid.getType() instanceof AncientOceanWaterFluid)) {
                return container.placeLiquid(level, pos, state, fluid);
            }
            boolean placed = container.placeLiquid(level, pos, state, Fluids.WATER.getSource(false));
            BlockState filled = level.getBlockState(pos);
            if (placed && !level.isClientSide() && filled.is(state.getBlock())
                    && filled.getValue(BlockStateProperties.WATERLOGGED)) {
                BlockState converted = AncientWaterlogging.withAncientWater(filled);
                level.setBlock(pos, converted, 3);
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
        return fluid == Fluids.WATER
                || AncientWaterlogging.canContain(state) && fluid instanceof AncientOceanWaterFluid;
    }

    /**
     * @author Endless Sands
     * @reason Preserve contained fluid identity while retaining vanilla placement and tick behavior.
     */
    @Overwrite
    default boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluidState) {
        boolean supportsIdentity = AncientWaterlogging.canContain(state);
        boolean ancient = supportsIdentity && fluidState.getType() instanceof AncientOceanWaterFluid;
        if (state.getValue(BlockStateProperties.WATERLOGGED)
                || !ancient && fluidState.getType() != Fluids.WATER) return false;
        if (!level.isClientSide()) {
            BlockState filled = state.setValue(BlockStateProperties.WATERLOGGED, true);
            if (supportsIdentity) filled = filled.setValue(AncientWaterlogging.ANCIENT_OCEAN_LOGGED, ancient);
            level.setBlock(pos, filled, 3);
            Fluid fluid = filled.getFluidState().getType();
            level.scheduleTick(pos, fluid, fluid.getTickDelay(level));
        }
        return true;
    }

    /**
     * @author Endless Sands
     * @reason Return the contained water's bucket and clear its identity when draining the host.
     */
    @Overwrite
    default ItemStack pickupBlock(LevelAccessor level, BlockPos pos, BlockState state) {
        if (state.getValue(BlockStateProperties.WATERLOGGED)) {
            boolean ancient = AncientWaterlogging.isAncient(state);
            BlockState dry = state.setValue(BlockStateProperties.WATERLOGGED, false);
            if (AncientWaterlogging.canContain(state)) {
                dry = dry.setValue(AncientWaterlogging.ANCIENT_OCEAN_LOGGED, false);
            }
            level.setBlock(pos, dry, 3);
            if (!state.canSurvive(level, pos)) level.destroyBlock(pos, true);
            return new ItemStack(ancient ? ModItems.ANCIENT_OCEAN_WATER_BUCKET.get() : Items.WATER_BUCKET);
        }
        return ItemStack.EMPTY;
    }
}
