package net.MechGaming.EndlessSands.network.packet;

import net.MechGaming.EndlessSands.client.screen.DragonEggSacrificeScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

public record OpenDragonEggSacrificeS2CPacket(BlockPos holderPos, InteractionHand hand, UUID ballot,
                                             int yes, int cast, int total, boolean hasVoted) {
    public OpenDragonEggSacrificeS2CPacket(BlockPos holderPos, InteractionHand hand) {
        this(holderPos, hand, null, 0, 0, 0, false);
    }

    public static void encode(OpenDragonEggSacrificeS2CPacket message, FriendlyByteBuf buffer) {
        buffer.writeBlockPos(message.holderPos);
        buffer.writeEnum(message.hand);
        buffer.writeBoolean(message.ballot != null);
        if (message.ballot != null) buffer.writeUUID(message.ballot);
        buffer.writeVarInt(message.yes);
        buffer.writeVarInt(message.cast);
        buffer.writeVarInt(message.total);
        buffer.writeBoolean(message.hasVoted);
    }

    public static OpenDragonEggSacrificeS2CPacket decode(FriendlyByteBuf buffer) {
        return new OpenDragonEggSacrificeS2CPacket(buffer.readBlockPos(), buffer.readEnum(InteractionHand.class),
                buffer.readBoolean() ? buffer.readUUID() : null, buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
                buffer.readBoolean());
    }

    public static void handle(OpenDragonEggSacrificeS2CPacket message,
                              Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> DragonEggSacrificeScreen.receiveVote(message.holderPos, message.hand,
                        message.ballot, message.yes, message.cast, message.total, message.hasVoted)));
        context.setPacketHandled(true);
    }
}
