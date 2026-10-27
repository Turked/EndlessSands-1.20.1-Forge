package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.util.LinedStairFluidSurface;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Optional compatibility for the optimized fluid renderer used by Embeddium. */
@Pseudo
@Mixin(targets = "me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.FluidRenderer", remap = false)
public abstract class EmbeddiumLinedStairFluidRendererMixin {
    @Unique
    private static final ThreadLocal<BlockPos> ENDLESS_SANDS$FLUID_RENDER_POS = new ThreadLocal<>();

    @Inject(method = "render", at = @At("HEAD"), require = 0, remap = false)
    private void endlessSands$beginLinedStairFluidRender(
            @Coerce Object levelObject,
            FluidState fluidState,
            BlockPos pos,
            BlockPos origin,
            @Coerce Object buffers,
            CallbackInfo callback
    ) {
        ENDLESS_SANDS$FLUID_RENDER_POS.set(pos.immutable());
    }

    @Inject(method = "fluidCornerHeight", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void endlessSands$keepFluidAboveLinedStairSeat(
            BlockAndTintGetter level,
            Fluid fluid,
            float centerHeight,
            float adjacentHeightA,
            float adjacentHeightB,
            BlockPos cornerPos,
            CallbackInfoReturnable<Float> callback
    ) {
        BlockPos renderPos = ENDLESS_SANDS$FLUID_RENDER_POS.get();
        if (renderPos != null) {
            callback.setReturnValue(LinedStairFluidSurface.heightAtCorner(
                    level, fluid, renderPos, cornerPos, callback.getReturnValue()
            ));
        }
    }

    @Inject(method = "render", at = @At("RETURN"), require = 0, remap = false)
    private void endlessSands$endLinedStairFluidRender(
            @Coerce Object level,
            FluidState fluidState,
            BlockPos pos,
            BlockPos origin,
            @Coerce Object buffers,
            CallbackInfo callback
    ) {
        ENDLESS_SANDS$FLUID_RENDER_POS.remove();
    }
}
