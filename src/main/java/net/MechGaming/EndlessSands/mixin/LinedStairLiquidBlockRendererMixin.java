package net.MechGaming.EndlessSands.mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.MechGaming.EndlessSands.util.LinedStairFluidSurface;
import net.minecraft.client.renderer.block.LiquidBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LiquidBlockRenderer.class)
public abstract class LinedStairLiquidBlockRendererMixin {
    /* LiquidBlockRenderer is shared by client chunk-build threads. */
    @Unique
    private static final ThreadLocal<BlockPos> ENDLESS_SANDS$FLUID_RENDER_POS = new ThreadLocal<>();

    @Inject(method = "tesselate", at = @At("HEAD"))
    private void endlessSands$beginLinedStairFluidRender(
            BlockAndTintGetter level,
            BlockPos pos,
            VertexConsumer vertexConsumer,
            BlockState blockState,
            FluidState fluidState,
            CallbackInfo callback
    ) {
        ENDLESS_SANDS$FLUID_RENDER_POS.set(pos.immutable());
    }

    @Inject(method = "calculateAverageHeight", at = @At("RETURN"), cancellable = true)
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

    @Inject(method = "tesselate", at = @At("RETURN"))
    private void endlessSands$endLinedStairFluidRender(
            BlockAndTintGetter level,
            BlockPos pos,
            VertexConsumer vertexConsumer,
            BlockState blockState,
            FluidState fluidState,
            CallbackInfo callback
    ) {
        ENDLESS_SANDS$FLUID_RENDER_POS.remove();
    }
}
