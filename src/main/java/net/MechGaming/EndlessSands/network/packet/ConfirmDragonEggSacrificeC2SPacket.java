package net.MechGaming.EndlessSands.network.packet;

import net.MechGaming.EndlessSands.event.DragonEggSacrificeEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;
import java.util.UUID;

public record ConfirmDragonEggSacrificeC2SPacket(BlockPos holderPos, InteractionHand hand, UUID ballot, boolean yes) {
    public static void encode(ConfirmDragonEggSacrificeC2SPacket message, FriendlyByteBuf buffer) {
        buffer.writeBlockPos(message.holderPos);
        buffer.writeEnum(message.hand);
        buffer.writeBoolean(message.ballot != null);
        if (message.ballot != null) buffer.writeUUID(message.ballot);
        buffer.writeBoolean(message.yes);
    }

    public static ConfirmDragonEggSacrificeC2SPacket decode(FriendlyByteBuf buffer) {
        return new ConfirmDragonEggSacrificeC2SPacket(buffer.readBlockPos(), buffer.readEnum(InteractionHand.class),
                buffer.readBoolean() ? buffer.readUUID() : null, buffer.readBoolean());
    }

    public static void handle(ConfirmDragonEggSacrificeC2SPacket message,
                              Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                if (message.ballot == null) DragonEggSacrificeEvents.tryBegin(player, message.holderPos, message.hand);
                else DragonEggSacrificeEvents.vote(player, message.ballot, message.yes);
            }
        });
        context.setPacketHandled(true);
    }
}
