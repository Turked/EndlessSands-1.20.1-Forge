package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.event.DragonEggSacrificeEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerFunctionManager;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(MinecraftServer.class)
public abstract class SacrificeVoteServerMixin {
    @Unique
    private static final ServerLevel[] endlessSands$NO_LEVELS = new ServerLevel[0];

    @Shadow(remap = false)
    private ServerLevel[] getWorldArray() {
        throw new AssertionError();
    }

    @Redirect(method = "tickChildren", at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/server/MinecraftServer;getWorldArray()[Lnet/minecraft/server/level/ServerLevel;"))
    private ServerLevel[] endlessSands$pauseWorldsDuringVote(MinecraftServer server) {
        // Skip both world simulation and Forge's level tick events, while leaving connection ticks running.
        return DragonEggSacrificeEvents.isVotePending(server) ? endlessSands$NO_LEVELS : getWorldArray();
    }

    @Redirect(method = "tickChildren", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/ServerFunctionManager;tick()V"))
    private void endlessSands$pauseScheduledFunctionsDuringVote(ServerFunctionManager functions) {
        if (!DragonEggSacrificeEvents.isVotePending((MinecraftServer) (Object) this)) functions.tick();
    }
}
