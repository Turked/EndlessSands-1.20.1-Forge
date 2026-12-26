package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.event.DragonEggSacrificeEvents;
import net.MechGaming.EndlessSands.util.ExpandedInventoryHelper;
import net.MechGaming.EndlessSands.util.FarOffVoiceQuest;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
    @Shadow
    public ServerPlayer player;

    @Shadow
    private boolean clientIsFloating;

    @Shadow
    private boolean clientVehicleIsFloating;

    @Redirect(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;doTick()V"))
    private void endlessSands$pausePlayerDuringVote(ServerPlayer player) {
        if (DragonEggSacrificeEvents.isVotePending(player.serverLevel().getServer())) {
            this.clientIsFloating = false;
            this.clientVehicleIsFloating = false;
            player.resetLastActionTime();
        } else {
            player.doTick();
        }
    }

    @Inject(method = {"handleMovePlayer", "handleMoveVehicle", "handlePlayerInput", "handlePlayerAction",
            "handleUseItemOn", "handleUseItem", "handleInteract", "handlePlayerCommand", "handleSetCarriedItem",
            "handleContainerClick", "handleSetCreativeModeSlot"}, at = @At("HEAD"), cancellable = true)
    private void endlessSands$pauseGameplayInputDuringVote(CallbackInfo callback) {
        // Let Netty's call reach vanilla's thread handoff so the check runs on the server thread.
        var server = player.getServer();
        if (server != null && server.isSameThread() && DragonEggSacrificeEvents.isVotePending(server)) callback.cancel();
    }

    @Inject(method = "handleAcceptTeleportPacket", at = @At(value = "FIELD",
            target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;awaitingPositionFromClient:Lnet/minecraft/world/phys/Vec3;",
            opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void endlessSands$clientJoinedWorld(ServerboundAcceptTeleportationPacket packet, CallbackInfo callback) {
        FarOffVoiceQuest.joinedWorld(player);
    }

    @Inject(method = "broadcastChatMessage", at = @At("RETURN"))
    private void endlessSands$answerAfterPlayerChat(PlayerChatMessage message, CallbackInfo callback) {
        // Forge's chat event happens before asynchronous filtering can finish. Start the
        // later-tick response only once the player's message has actually been broadcast.
        FarOffVoiceQuest.queueAnswer(player, message.signedContent());
    }

    @ModifyConstant(method = "handleEditBook", constant = @Constant(intValue = 40))
    private int endlessSands$moveOffhandBookSlot(int original) {
        return ExpandedInventoryHelper.EXPANDED_OFFHAND_SLOT;
    }

    @Inject(method = "handleSetCarriedItem", at = @At("HEAD"), cancellable = true)
    private void endlessSands$blockLockedTenthHotbarSlot(ServerboundSetCarriedItemPacket packet,
                                                         CallbackInfo callbackInfo) {
        if (packet.getSlot() == ExpandedInventoryHelper.VANILLA_HOTBAR_SIZE
                && !ExpandedInventoryHelper.isUnlocked(this.player)) {
            callbackInfo.cancel();
        }
    }
}
