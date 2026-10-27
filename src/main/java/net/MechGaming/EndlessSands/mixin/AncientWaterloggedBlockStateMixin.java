package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.fluid.ModFluids;
import net.MechGaming.EndlessSands.util.AncientWaterlogging;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class AncientWaterloggedBlockStateMixin {
    /** Walls build their shape maps from explicit vanilla property combinations. */
    @Mixin(WallBlock.class)
    public abstract static class WallShapes {
        @ModifyVariable(method = {"getShape", "getCollisionShape"}, at = @At("HEAD"),
                argsOnly = true, require = 1)
        private BlockState endlessSands$useUnchangedWallGeometry(BlockState state) {
            return state.setValue(AncientWaterlogging.ANCIENT_OCEAN_LOGGED, false);
        }
    }

    @Inject(method = "getFluidState", at = @At("HEAD"), cancellable = true, require = 1)
    private void endlessSands$retainAncientWater(CallbackInfoReturnable<FluidState> callback) {
        BlockState state = (BlockState) (Object) this;
        // Vanilla block caches are built before custom fluids are registered.
        if (AncientWaterlogging.isAncient(state) && ModFluids.ANCIENT_OCEAN_WATER.isPresent()) {
            callback.setReturnValue(ModFluids.ANCIENT_OCEAN_WATER.get().getSource(false));
        }
    }

    @Inject(method = "updateShape", at = @At("RETURN"), require = 1)
    private void endlessSands$scheduleContainedWater(Direction direction, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos neighborPos,
            CallbackInfoReturnable<BlockState> callback) {
        if (AncientWaterlogging.isAncient(callback.getReturnValue())) {
            var fluid = ModFluids.ANCIENT_OCEAN_WATER.get();
            level.scheduleTick(pos, fluid, fluid.getTickDelay(level));
        }
    }
}
