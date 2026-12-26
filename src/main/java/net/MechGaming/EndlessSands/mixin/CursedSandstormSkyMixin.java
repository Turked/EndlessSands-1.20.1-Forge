package net.MechGaming.EndlessSands.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.MechGaming.EndlessSands.client.CursedSandstormClient;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class CursedSandstormSkyMixin {
    @Inject(method = "renderSky", at = @At("HEAD"), cancellable = true)
    private void endlessSands$obscureSky(PoseStack poses, Matrix4f projection, float partialTick, Camera camera,
                                       boolean foggy, Runnable restoreFog, CallbackInfo callback) {
        if (CursedSandstormClient.obscures(camera)) callback.cancel();
    }
}
