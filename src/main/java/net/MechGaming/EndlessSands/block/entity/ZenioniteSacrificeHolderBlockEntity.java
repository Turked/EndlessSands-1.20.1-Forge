package net.MechGaming.EndlessSands.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class ZenioniteSacrificeHolderBlockEntity extends BlockEntity {
    public ZenioniteSacrificeHolderBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ZENIONITE_SACRIFICE_HOLDER.get(), pos, state);
    }
}
