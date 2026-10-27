package net.MechGaming.EndlessSands.network.packet;

import net.MechGaming.EndlessSands.client.DragonEggRitualClientState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record DragonEggRitualS2CPacket(boolean active, float yaw, float pitch) {
    public static void encode(DragonEggRitualS2CPacket message, FriendlyByteBuf buffer) {
        buffer.writeBoolean(message.active);
        buffer.writeFloat(message.yaw);
        buffer.writeFloat(message.pitch);
    }

    public static DragonEggRitualS2CPacket decode(FriendlyByteBuf buffer) {
        return new DragonEggRitualS2CPacket(buffer.readBoolean(), buffer.readFloat(), buffer.readFloat());
    }

    public static void handle(DragonEggRitualS2CPacket message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> DragonEggRitualClientState.set(message.active, message.yaw, message.pitch)));
        context.setPacketHandled(true);
    }
}
