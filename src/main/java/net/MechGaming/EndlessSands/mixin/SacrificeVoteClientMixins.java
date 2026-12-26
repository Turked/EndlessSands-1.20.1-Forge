package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.client.screen.DragonEggSacrificeScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class SacrificeVoteClientMixins {
    private SacrificeVoteClientMixins() { }

    @Mixin(Minecraft.class)
    public abstract static class ModalScreen {
        @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
        private void endlessSands$keepSacrificeVoteOpen(Screen next, CallbackInfo callback) {
            if (DragonEggSacrificeScreen.isVoteOpen()) callback.cancel();
        }
    }

    @Mixin(ClientLevel.class)
    public abstract static class WorldTick {
        @Inject(method = {"tick", "tickEntities"}, at = @At("HEAD"), cancellable = true)
        private void endlessSands$pauseWorldDuringVote(CallbackInfo callback) {
            if (DragonEggSacrificeScreen.isVoteOpen()) callback.cancel();
        }
    }
}
