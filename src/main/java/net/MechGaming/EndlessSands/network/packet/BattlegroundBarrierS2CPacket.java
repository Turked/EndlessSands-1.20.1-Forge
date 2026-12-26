package net.MechGaming.EndlessSands.network.packet;

import net.MechGaming.EndlessSands.client.DragonEggRitualClientState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;

public record BattlegroundBarrierS2CPacket(ResourceLocation dimension, List<BoundingBox> bounds) {
    public static void encode(BattlegroundBarrierS2CPacket message, FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(message.dimension);
        buffer.writeCollection(message.bounds, (out, box) -> {
            out.writeBlockPos(new BlockPos(box.minX(), box.minY(), box.minZ()));
            out.writeBlockPos(new BlockPos(box.maxX(), box.maxY(), box.maxZ()));
        });
    }

    public static BattlegroundBarrierS2CPacket decode(FriendlyByteBuf buffer) {
        return new BattlegroundBarrierS2CPacket(buffer.readResourceLocation(),
                buffer.readList(in -> BoundingBox.fromCorners(in.readBlockPos(), in.readBlockPos())));
    }

    public static void handle(BattlegroundBarrierS2CPacket message, Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> DragonEggRitualClientState.setStormBarriers(message.dimension, message.bounds)));
        context.setPacketHandled(true);
    }
}
