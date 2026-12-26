package net.MechGaming.EndlessSands.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.MechGaming.EndlessSands.client.DragonEggRitualClientState;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.level.border.WorldBorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class BattlegroundBarrierRendererMixin {
    @Shadow private ClientLevel level;

    @Shadow
    private void renderWorldBorder(Camera camera) {
        throw new AssertionError();
    }

    @Unique private WorldBorder endlessSands$ritualBorder;

    @Inject(method = "renderWorldBorder", at = @At("RETURN"))
    private void endlessSands$drawBattlegroundBarriers(Camera camera, CallbackInfo callback) {
        if (endlessSands$ritualBorder != null) return;
        DragonEggRitualClientState.forEachBarrier(level.dimension().location(), border -> {
            endlessSands$ritualBorder = border;
            try {
                renderWorldBorder(camera);
            } finally {
                endlessSands$ritualBorder = null;
            }
        });
    }

    @Redirect(method = "renderWorldBorder", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;getWorldBorder()Lnet/minecraft/world/level/border/WorldBorder;"))
    private WorldBorder endlessSands$selectRenderBorder(ClientLevel level) {
        return endlessSands$ritualBorder != null ? endlessSands$ritualBorder : level.getWorldBorder();
    }

    @Redirect(method = "renderWorldBorder", at = @At(value = "INVOKE", remap = false, ordinal = 0,
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderColor(FFFF)V"))
    private void endlessSands$colorRitualBarrier(float red, float green, float blue, float alpha) {
        if (endlessSands$ritualBorder == null) {
            RenderSystem.setShaderColor(red, green, blue, alpha);
        } else {
            RenderSystem.setShaderColor(0.68F, 0.24F, 1.0F, alpha);
        }
    }
}
