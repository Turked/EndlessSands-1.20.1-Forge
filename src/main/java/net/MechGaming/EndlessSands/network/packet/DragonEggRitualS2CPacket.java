package net.MechGaming.EndlessSands.network.packet;

import net.MechGaming.EndlessSands.client.DragonEggRitualClientState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record DragonEggRitualS2CPacket(Scene scene) {
    public record Scene(ResourceLocation dimension, BlockPos center, BlockPos leftHalf, BlockPos rightHalf,
                        BoundingBox bounds, long startTick) {
        public boolean alongZ() {
            return leftHalf.getZ() != rightHalf.getZ();
        }
    }

    public static void encode(DragonEggRitualS2CPacket message, FriendlyByteBuf buffer) {
        buffer.writeBoolean(message.scene != null);
        if (message.scene == null) return;
        var scene = message.scene;
        buffer.writeResourceLocation(scene.dimension);
        buffer.writeBlockPos(scene.center);
        buffer.writeBlockPos(scene.leftHalf);
        buffer.writeBlockPos(scene.rightHalf);
        var bounds = scene.bounds;
        buffer.writeBlockPos(new BlockPos(bounds.minX(), bounds.minY(), bounds.minZ()));
        buffer.writeBlockPos(new BlockPos(bounds.maxX(), bounds.maxY(), bounds.maxZ()));
        buffer.writeLong(scene.startTick);
    }

    public static DragonEggRitualS2CPacket decode(FriendlyByteBuf buffer) {
        if (!buffer.readBoolean()) return new DragonEggRitualS2CPacket(null);
        return new DragonEggRitualS2CPacket(new Scene(buffer.readResourceLocation(), buffer.readBlockPos(),
                buffer.readBlockPos(), buffer.readBlockPos(),
                BoundingBox.fromCorners(buffer.readBlockPos(), buffer.readBlockPos()), buffer.readLong()));
    }

    public static void handle(DragonEggRitualS2CPacket message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> DragonEggRitualClientState.set(message.scene)));
        context.setPacketHandled(true);
    }
}
