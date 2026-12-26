package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.event.CursedSandstormEvents;
import net.MechGaming.EndlessSands.weather.CursedSandstorms;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

public final class CursedSandstormMixins {
    private CursedSandstormMixins() { }

    @Mixin(ServerLevel.class)
    public abstract static class ChunkPrecipitation {
        @Inject(method = "tickChunk", at = @At("TAIL"))
        private void endlessSands$accumulateCursedSand(LevelChunk chunk, int randomTickSpeed, CallbackInfo callback) {
            var level = (ServerLevel) (Object) this;
            CursedSandstorms.get(level).tickChunk(level, chunk);
        }
    }

    @Mixin(Player.class)
    public abstract static class Elytra {
        @Inject(method = "tryToStartFallFlying", at = @At("HEAD"), cancellable = true)
        private void endlessSands$disableGlidingDuringStorm(CallbackInfoReturnable<Boolean> callback) {
            if ((Object) this instanceof ServerPlayer player && CursedSandstormEvents.affects(player)) {
                callback.setReturnValue(false);
            }
        }
    }
}
