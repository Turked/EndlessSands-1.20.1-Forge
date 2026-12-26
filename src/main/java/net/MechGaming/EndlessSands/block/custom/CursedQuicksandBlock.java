package net.MechGaming.EndlessSands.block.custom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PowderSnowBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class CursedQuicksandBlock extends Block {
    private static final Vec3 SINK_MOVEMENT = new Vec3(0.9, 1.5, 0.9);
    private static final VoxelShape LANDING_SHAPE = Shapes.box(0, 0, 0, 1, 0.9, 1);

    public CursedQuicksandBlock(Properties properties) {
        super(properties);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context instanceof EntityCollisionContext entityContext && entityContext.getEntity() != null) {
            Entity entity = entityContext.getEntity();
            if (entity.fallDistance > 2.5F) return LANDING_SHAPE;
            if (entity instanceof FallingBlockEntity || PowderSnowBlock.canEntityWalkOnPowderSnow(entity)
                    && context.isAbove(Shapes.block(), pos, false) && !context.isDescending()) {
                return Shapes.block();
            }
        }
        return Shapes.empty();
    }

    @Override
    public VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    public boolean skipRendering(BlockState state, BlockState adjacent, Direction side) {
        return adjacent.is(this) || super.skipRendering(state, adjacent, side);
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!(entity instanceof LivingEntity) || entity.getFeetBlockState().is(this)) {
            entity.makeStuckInBlock(state, SINK_MOVEMENT);
            var random = level.getRandom();
            if (level.isClientSide && (entity.xOld != entity.getX() || entity.zOld != entity.getZ())
                    && random.nextBoolean()) {
                level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state),
                        entity.getX(), pos.getY() + 1, entity.getZ(),
                        (random.nextDouble() - 0.5) * 0.17, 0.05, (random.nextDouble() - 0.5) * 0.17);
            }
        }
        if (!level.isClientSide && entity instanceof LivingEntity living && living.tickCount % 10 == 0
                && pos.equals(BlockPos.containing(living.getEyePosition()))) {
            living.hurt(level.damageSources().inWall(), 1.0F);
        }
    }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float distance) {
        // The soft surface cushions a fall while the entity sinks.
    }
}
