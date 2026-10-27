package net.MechGaming.EndlessSands.util;

import net.MechGaming.EndlessSands.block.custom.LinedStairBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.material.Fluid;

/** Shared surface geometry for the vanilla and Embeddium fluid renderers. */
public final class LinedStairFluidSurface {
    // Leave 1.5 pixels above the seat for shader waves (Complementary water can
    // move down by 0.075 blocks), not just a z-fighting epsilon.
    // Both renderers subtract another 0.001 from the finished top face.
    private static final float SURFACE_BASE = 9.5F / 16.0F;

    private LinedStairFluidSurface() {
    }

    public static float heightAtCorner(
            BlockGetter level,
            Fluid fluid,
            BlockPos renderPos,
            BlockPos diagonalPos,
            float height
    ) {
        if (height >= 1.0F || height < 0.0F) {
            return height;
        }

        // All four blocks sharing a corner must make the same decision, including
        // ordinary fluid entering/leaving the channel, so their top faces meet.
        if (hasSeat(level, fluid, renderPos)
                || hasSeat(level, fluid, diagonalPos)
                || hasSeat(level, fluid, new BlockPos(renderPos.getX(), renderPos.getY(), diagonalPos.getZ()))
                || hasSeat(level, fluid, new BlockPos(diagonalPos.getX(), renderPos.getY(), renderPos.getZ()))) {
            // Fit the whole fluid slope into the space above the seat. Clamping
            // weak levels to a minimum instead would flatten the end of the flow.
            return SURFACE_BASE + (1.0F - SURFACE_BASE) * height;
        }
        return height;
    }

    private static boolean hasSeat(BlockGetter level, Fluid fluid, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof LinedStairBlock
                && state.getValue(LinedStairBlock.HALF) == Half.BOTTOM
                && fluid.isSame(state.getFluidState().getType());
    }
}
