package net.MechGaming.EndlessSands.network.packet;

import net.MechGaming.EndlessSands.client.RuinsAdvancementCoordinates;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record RuinsCoordinatesS2CPacket(int x, int z) {
    public static void encode(RuinsCoordinatesS2CPacket message, FriendlyByteBuf buffer) {
        buffer.writeInt(message.x).writeInt(message.z);
    }

    public static RuinsCoordinatesS2CPacket decode(FriendlyByteBuf buffer) {
        return new RuinsCoordinatesS2CPacket(buffer.readInt(), buffer.readInt());
    }

    public static void handle(RuinsCoordinatesS2CPacket message, Supplier<NetworkEvent.Context> contextSupplier) {
        var context = contextSupplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> RuinsAdvancementCoordinates.receive(message.x, message.z)));
        context.setPacketHandled(true);
    }
}
