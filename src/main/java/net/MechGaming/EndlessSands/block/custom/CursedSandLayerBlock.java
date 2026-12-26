package net.MechGaming.EndlessSands.block.custom;

import net.MechGaming.EndlessSands.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CursedSandLayerBlock extends FallingBlock {
    public static final IntegerProperty LAYERS = IntegerProperty.create("layers", 1, 3);

    private static final VoxelShape[] SHAPE_BY_LAYER = new VoxelShape[]{
            Block.box(0, 0, 0, 16, 0, 16),
            Block.box(0, 0, 0, 16, 4, 16),
            Block.box(0, 0, 0, 16, 8, 16),
            Block.box(0, 0, 0, 16, 12, 16),
    };

    public CursedSandLayerBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(LAYERS, 1));
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        super.onRemove(state, level, pos, newState, isMoving);

        if (state.getBlock() != newState.getBlock()) {
            if (CursedSandPhysics.shouldReactToSupportRemoval()) {
                CursedSandPhysics.collapseNearbyAfterSupportChanged(level, pos);
            }
        }
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE_BY_LAYER[state.getValue(LAYERS)];
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE_BY_LAYER[state.getValue(LAYERS) - 1];
    }

    @Override
    public VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return SHAPE_BY_LAYER[state.getValue(LAYERS)];
    }

    @Override
    public VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE_BY_LAYER[state.getValue(LAYERS)];
    }

    @Override
    public boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LAYERS);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (CursedSandPhysics.shouldCollapse(level, pos)) {
            CursedSandPhysics.splitIntoFallingLayers(level, pos, getLayerCount(state));
            return;
        }

        super.tick(state, level, pos, random);
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        this.tick(state, level, pos, random);
    }

    @Override
    public boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return getLayerCount(state) < 3 || context.getItemInHand().isEmpty();
    }

    static int getLayerCount(BlockState state) {
        return state.hasProperty(LAYERS) ? state.getValue(LAYERS) : 1;
    }

    static void setLayerCount(Level level, BlockPos pos, int totalLayers) {
        level.setBlock(pos, stateForLayers(totalLayers), Block.UPDATE_ALL);
    }

    private static BlockState stateForLayers(int totalLayers) {
        return totalLayers >= 4 ? ModBlocks.CURSED_SAND.get().defaultBlockState()
                : ModBlocks.CURSED_SAND_LAYER.get().defaultBlockState().setValue(LAYERS, totalLayers);
    }

    public static boolean depositLayer(ServerLevel level, BlockPos pos) {
        var existing = level.getBlockState(pos);
        var below = pos.below();
        if (!existing.is(ModBlocks.CURSED_SAND_LAYER.get())
                && (!existing.isAir() || !level.getBlockState(below).isFaceSturdy(level, below, Direction.UP))) {
            return false;
        }
        int layers = existing.is(ModBlocks.CURSED_SAND_LAYER.get()) ? existing.getValue(LAYERS) + 1 : 1;
        var next = stateForLayers(layers);
        return level.setBlockAndUpdate(pos, Block.pushEntitiesUp(existing, next, level, pos));
    }

    public static int depositDepth(BlockState state) {
        if (state.isAir()) return 0;
        if (state.is(ModBlocks.CURSED_SAND_LAYER.get())) return state.getValue(LAYERS);
        return state.is(ModBlocks.CURSED_SAND.get()) ? 4 : -1;
    }

    public static void rewindDeposit(ServerLevel level, BlockPos pos, int before, int after) {
        if (depositDepth(level.getBlockState(pos)) == after) {
            level.setBlock(pos, before == 0 ? Blocks.AIR.defaultBlockState() : stateForLayers(before),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    static boolean tryGrowLayer(Level level, BlockPos pos, int fallingLayers) {
        BlockState existingState = level.getBlockState(pos);

        if (!existingState.is(ModBlocks.CURSED_SAND_LAYER.get())) {
            return false;
        }

        int totalLayers = getLayerCount(existingState) + fallingLayers;

        setLayerCount(level, pos, totalLayers);

        return true;
    }

    @Override
    public void onLand(Level level, BlockPos pos, BlockState fallingState, BlockState replacedState, FallingBlockEntity fallingEntity) {
        if (level.isClientSide()) {
            return;
        }

        int fallingLayers = getLayerCount(fallingState);

        if (replacedState.is(this)) {
            int totalLayers = getLayerCount(replacedState) + fallingLayers;
            setLayerCount(level, pos, totalLayers);
            return;
        }

        if (tryGrowLayer(level, pos.below(), fallingLayers)) {
            level.removeBlock(pos, false);
        }
    }

    @Override
    public void onBrokenAfterFall(Level level, BlockPos pos, FallingBlockEntity fallingEntity) {
        if (level.isClientSide()) return;
        int fallingLayers = getLayerCount(fallingEntity.getBlockState());

        if (tryGrowLayer(level, pos, fallingLayers) || tryGrowLayer(level, pos.below(), fallingLayers)) {
            return;
        }

        if (fallingEntity.dropItem) Block.dropResources(fallingEntity.getBlockState(), level, pos);
    }
}
