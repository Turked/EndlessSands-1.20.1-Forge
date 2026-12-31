package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.util.AncientWaterlogging;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class AncientWaterloggedBlockStateMixin {
    /** Walls build their shape maps from explicit vanilla property combinations. */
    @Mixin(WallBlock.class)
    public abstract static class WallShapes {
        @ModifyVariable(method = {"getShape", "getCollisionShape"}, at = @At("HEAD"),
                argsOnly = true, require = 1)
        private BlockState endlessSands$useUnchangedWallGeometry(BlockState state) {
            return state.setValue(AncientWaterlogging.ANCIENT_OCEAN_LOGGED, false)
                    .setValue(AncientWaterlogging.WATER_LEVEL, 0);
        }
    }

    @Inject(method = "getFluidState", at = @At("HEAD"), cancellable = true, require = 1)
    private void endlessSands$retainAncientWater(CallbackInfoReturnable<FluidState> callback) {
        BlockState state = (BlockState) (Object) this;
        if (AncientWaterlogging.canContain(state) && state.getValue(BlockStateProperties.WATERLOGGED)
                && (AncientWaterlogging.isAncient(state) || state.getValue(AncientWaterlogging.WATER_LEVEL) != 0)) {
            callback.setReturnValue(AncientWaterlogging.getFluid(state));
        }
    }

    @Inject(method = "updateShape", at = @At("RETURN"), require = 1)
    private void endlessSands$scheduleContainedWater(Direction direction, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos neighborPos,
            CallbackInfoReturnable<BlockState> callback) {
        scheduleLoggedWater(level, pos, callback.getReturnValue());
    }

    @Inject(method = "onPlace", at = @At("RETURN"))
    private void endlessSands$schedulePlacedWater(Level level, BlockPos pos, BlockState oldState,
                                                   boolean moving, CallbackInfo callback) {
        scheduleLoggedWater(level, pos, (BlockState) (Object) this);
    }

    private static void scheduleLoggedWater(LevelAccessor level, BlockPos pos, BlockState state) {
        if (!AncientWaterlogging.canContain(state)) return;
        FluidState fluid = state.getFluidState();
        if (!fluid.isEmpty()) level.scheduleTick(pos, fluid.getType(), fluid.getType().getTickDelay(level));
    }
}
