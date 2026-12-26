package net.MechGaming.EndlessSands.network.packet;

import net.MechGaming.EndlessSands.client.CursedSandstormClient;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record CursedSandstormS2CPacket(ResourceLocation dimension, boolean active, float windX, float windZ) {
    public CursedSandstormS2CPacket(ResourceLocation dimension, boolean active) {
        this(dimension, active, 0, 0);
    }

    public static void encode(CursedSandstormS2CPacket packet, FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(packet.dimension);
        buffer.writeBoolean(packet.active);
        buffer.writeFloat(packet.windX);
        buffer.writeFloat(packet.windZ);
    }

    public static CursedSandstormS2CPacket decode(FriendlyByteBuf buffer) {
        return new CursedSandstormS2CPacket(buffer.readResourceLocation(), buffer.readBoolean(),
                buffer.readFloat(), buffer.readFloat());
    }

    public static void handle(CursedSandstormS2CPacket packet, Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> CursedSandstormClient.update(packet.dimension, packet.active, packet.windX, packet.windZ)));
        context.setPacketHandled(true);
    }
}
