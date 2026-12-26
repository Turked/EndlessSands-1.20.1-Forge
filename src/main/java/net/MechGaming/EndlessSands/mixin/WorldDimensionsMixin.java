package net.MechGaming.EndlessSands.mixin;

import com.mojang.serialization.Lifecycle;
import net.MechGaming.EndlessSands.worldgen.dimension.ModDimensions;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldDimensions.class)
public abstract class WorldDimensionsMixin {
    @Inject(method = "checkStability", at = @At("HEAD"), cancellable = true, require = 1)
    private static void endlessSands$stableDimensions(ResourceKey<LevelStem> key, LevelStem stem,
                                                      CallbackInfoReturnable<Lifecycle> callback) {
        if (key.equals(ModDimensions.ENDLESS_SANDS_LEVEL_STEM)
                || key.equals(ModDimensions.PRISON_REALM_LEVEL_STEM)) {
            callback.setReturnValue(Lifecycle.stable());
        }
    }

    // The registry combines this initial value with each entry's lifecycle on registration.
    @Redirect(method = "bake", at = @At(value = "NEW",
            target = "(Lnet/minecraft/resources/ResourceKey;Lcom/mojang/serialization/Lifecycle;)Lnet/minecraft/core/MappedRegistry;"),
            require = 1)
    private MappedRegistry<LevelStem> endlessSands$useIndividualLifecycles(
            ResourceKey<? extends Registry<LevelStem>> key, Lifecycle ignored) {
        return new MappedRegistry<>(key, Lifecycle.stable());
    }
}
