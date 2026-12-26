package net.MechGaming.EndlessSands.fluid;

import net.MechGaming.EndlessSands.block.entity.ZenioniteStairBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;

public final class RestrictedFluidBuckets {
    private RestrictedFluidBuckets() { }

    public static boolean shattersBucket(FluidState fluid) {
        return fluid.isSource() && (fluid.getType() == ModFluids.ANCIENT_OCEAN_WATER.get()
                || fluid.getType() == ModFluids.STAR_TOUCHED_LAVA.get());
    }

    public static boolean shattersDispenserBucket(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof ZenioniteStairBlockEntity stair) {
            for (var lane : ZenioniteStairBlockEntity.Lane.values()) {
                FluidState fluid = stair.getFluid(lane);
                if (fluid.isSource()) return shattersBucket(fluid);
            }
        }
        return shattersBucket(level.getFluidState(pos));
    }

    public static void shatter(Level level, BlockPos pos, ItemStack bucket) {
        if (level.isClientSide) return;
        bucket.shrink(1);
        level.playSound(null, pos, SoundEvents.ITEM_BREAK, SoundSource.BLOCKS, 1.0F, 1.0F);
    }
}
