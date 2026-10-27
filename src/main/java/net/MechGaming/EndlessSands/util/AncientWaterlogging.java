package net.MechGaming.EndlessSands.util;

import net.MechGaming.EndlessSands.block.custom.LinedStairBlock;
import net.MechGaming.EndlessSands.block.custom.ZenioniteStairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Fluid identity for blocks whose normal waterlogging only stores a boolean. */
public final class AncientWaterlogging {
    public static final BooleanProperty ANCIENT_OCEAN_LOGGED =
            BooleanProperty.create("endlesssands_ancient_ocean_logged");

    private AncientWaterlogging() {
    }

    public static boolean canContain(BlockState state) {
        return state.hasProperty(BlockStateProperties.WATERLOGGED)
                && state.hasProperty(ANCIENT_OCEAN_LOGGED)
                && !(state.getBlock() instanceof LinedStairBlock)
                && !(state.getBlock() instanceof ZenioniteStairBlock);
    }

    public static boolean isAncient(BlockState state) {
        return canContain(state) && state.getValue(BlockStateProperties.WATERLOGGED)
                && state.getValue(ANCIENT_OCEAN_LOGGED);
    }

    public static BlockState withAncientWater(BlockState state) {
        return state.setValue(BlockStateProperties.WATERLOGGED, true)
                .setValue(ANCIENT_OCEAN_LOGGED, true);
    }
}
