package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.client.CursedQuicksandClient;
import net.minecraft.client.Camera;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CursedQuicksandCameraMixin {
    @Inject(method = "getFluidInCamera", at = @At("RETURN"), cancellable = true)
    private void endlessSands$quicksandFog(CallbackInfoReturnable<FogType> callback) {
        // Use the same camera fog classification as powder snow, including for shaders.
        if (callback.getReturnValue() == FogType.NONE
                && CursedQuicksandClient.hasQuicksandFog((Camera) (Object) this)) {
            callback.setReturnValue(FogType.POWDER_SNOW);
        }
    }
}
