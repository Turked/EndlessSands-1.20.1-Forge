package net.MechGaming.EndlessSands.util;

import net.MechGaming.EndlessSands.block.custom.LinedStairBlock;
import net.MechGaming.EndlessSands.block.custom.ZenioniteStairBlock;
import net.MechGaming.EndlessSands.fluid.AncientOceanWaterFluid;
import net.MechGaming.EndlessSands.fluid.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/** Stores water identity and flow strength for ordinary waterloggable blocks. */
public final class AncientWaterlogging {
    public static final BooleanProperty ANCIENT_OCEAN_LOGGED =
            BooleanProperty.create("endlesssands_ancient_ocean_logged");
    // Zero is a source so blocks saved before this property existed retain their fluid.
    public static final IntegerProperty WATER_LEVEL = IntegerProperty.create("endlesssands_logged_water_level", 0, 9);

    private AncientWaterlogging() {
    }

    public static boolean canContain(BlockState state) {
        return state.hasProperty(BlockStateProperties.WATERLOGGED)
                && state.hasProperty(ANCIENT_OCEAN_LOGGED)
                && state.hasProperty(WATER_LEVEL)
                && !(state.getBlock() instanceof LinedStairBlock)
                && !(state.getBlock() instanceof ZenioniteStairBlock);
    }

    public static boolean isAncient(BlockState state) {
        return canContain(state) && state.getValue(BlockStateProperties.WATERLOGGED)
                && state.getValue(ANCIENT_OCEAN_LOGGED);
    }

    public static BlockState withAncientWater(BlockState state) {
        return withFluid(state, ModFluids.ANCIENT_OCEAN_WATER.get().getSource(false));
    }

    public static boolean supports(Fluid fluid) {
        return fluid == Fluids.WATER || fluid == Fluids.FLOWING_WATER || fluid instanceof AncientOceanWaterFluid;
    }

    public static FluidState getFluid(BlockState state) {
        if (!state.getValue(BlockStateProperties.WATERLOGGED)) return Fluids.EMPTY.defaultFluidState();
        FlowingFluid water = isAncient(state) && ModFluids.ANCIENT_OCEAN_WATER.isPresent()
                ? ModFluids.ANCIENT_OCEAN_WATER.get() : Fluids.WATER;
        int level = state.getValue(WATER_LEVEL);
        if (level == 0) return water.getSource(false);
        return level == 9 ? water.getFlowing(8, true) : water.getFlowing(level, false);
    }

    public static BlockState withFluid(BlockState state, FluidState fluid) {
        int level = fluid.isEmpty() || fluid.isSource() ? 0
                : fluid.getValue(FlowingFluid.FALLING) ? 9 : fluid.getAmount();
        return state.setValue(BlockStateProperties.WATERLOGGED, !fluid.isEmpty())
                .setValue(ANCIENT_OCEAN_LOGGED, fluid.getType() instanceof AncientOceanWaterFluid)
                .setValue(WATER_LEVEL, level);
    }

    public static boolean canAccept(BlockState state, Fluid incoming) {
        var stored = state.getFluidState();
        return supports(incoming) && (stored.isEmpty() || !stored.isSource() && stored.getType().isSame(incoming));
    }

    public static boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState incoming) {
        if (!canAccept(state, incoming.getType()) || strength(incoming) <= strength(state.getFluidState())) return false;
        if (!level.isClientSide()) {
            level.setBlock(pos, withFluid(state, incoming), 3);
            level.scheduleTick(pos, incoming.getType(), incoming.getType().getTickDelay(level));
        }
        return true;
    }

    private static int strength(FluidState fluid) {
        return fluid.isEmpty() ? 0 : fluid.isSource() ? 9 : fluid.getAmount();
    }
}
