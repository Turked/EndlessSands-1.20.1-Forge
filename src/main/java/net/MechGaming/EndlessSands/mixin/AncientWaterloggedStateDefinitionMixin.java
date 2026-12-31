package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.block.custom.LinedStairBlock;
import net.MechGaming.EndlessSands.block.custom.ZenioniteStairBlock;
import net.MechGaming.EndlessSands.util.AncientWaterlogging;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

@Mixin(StateDefinition.Builder.class)
public abstract class AncientWaterloggedStateDefinitionMixin {
    @Shadow @Final private Object owner;
    @Shadow @Final private Map<String, Property<?>> properties;

    @Inject(method = "create", at = @At("HEAD"), require = 1)
    private void endlessSands$addWaterIdentity(CallbackInfoReturnable<StateDefinition<?, ?>> callback) {
        // The two custom stairs already store their own fluid identity/amount.
        if (owner instanceof Block && !(owner instanceof LinedStairBlock)
                && !(owner instanceof ZenioniteStairBlock)
                && properties.containsValue(BlockStateProperties.WATERLOGGED)) {
            properties.putIfAbsent(AncientWaterlogging.ANCIENT_OCEAN_LOGGED.getName(),
                    AncientWaterlogging.ANCIENT_OCEAN_LOGGED);
            properties.putIfAbsent(AncientWaterlogging.WATER_LEVEL.getName(), AncientWaterlogging.WATER_LEVEL);
        }
    }
}
