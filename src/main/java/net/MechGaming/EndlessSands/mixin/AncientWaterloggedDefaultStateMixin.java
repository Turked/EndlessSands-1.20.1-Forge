package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.util.AncientWaterlogging;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Block.class)
public abstract class AncientWaterloggedDefaultStateMixin {
    @ModifyVariable(method = "registerDefaultState", at = @At("HEAD"), argsOnly = true, require = 1)
    private BlockState endlessSands$defaultToOrdinaryWater(BlockState state) {
        // BooleanProperty enumerates true first. Preserve vanilla water in old saves
        // and in every block's default placement state unless explicitly converted.
        return AncientWaterlogging.canContain(state)
                ? state.setValue(AncientWaterlogging.ANCIENT_OCEAN_LOGGED, false)
                        .setValue(AncientWaterlogging.WATER_LEVEL, 0) : state;
    }
}
