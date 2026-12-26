package net.MechGaming.EndlessSands.block.custom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class DragonEggHalfBlock extends Block {
    public static final BooleanProperty ALONG_Z = BooleanProperty.create("along_z");
    private static final int[][] TIERS = {{5, 0, 1}, {6, 1, 3}, {7, 3, 8}, {6, 8, 11},
            {5, 11, 13}, {3, 13, 15}, {2, 15, 16}};
    public static final VoxelShape EGG_SHAPE = Shapes.or(shape(false, false), shape(true, false));
    private final VoxelShape alongX;
    private final VoxelShape alongZ;

    public DragonEggHalfBlock(Properties properties, boolean right) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ALONG_Z, false));
        alongX = shape(right, false);
        alongZ = shape(right, true);
    }

    private static VoxelShape shape(boolean right, boolean alongZ) {
        VoxelShape shape = Shapes.empty();
        for (int[] tier : TIERS) {
            int radius = tier[0], low = right ? 8 : 8 - radius, high = right ? 8 + radius : 8;
            shape = Shapes.or(shape, alongZ ? box(8 - radius, tier[1], low, 8 + radius, tier[2], high)
                    : box(low, tier[1], 8 - radius, high, tier[2], 8 + radius));
        }
        return shape;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(ALONG_Z, context.getHorizontalDirection().getAxis() == Direction.Axis.Z);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90
                ? state.cycle(ALONG_Z) : state;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(ALONG_Z) ? alongZ : alongX;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ALONG_Z);
    }
}
