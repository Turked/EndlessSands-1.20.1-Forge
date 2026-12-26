package net.MechGaming.EndlessSands.network.packet;

import net.MechGaming.EndlessSands.client.RuinsHighlights;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

public record RuinsHighlightsS2CPacket(List<BlockPos> openings, List<Requirement> slots) {
    public record Requirement(BlockPos pos, BlockState state, Set<String> properties) { }

    public static void encode(RuinsHighlightsS2CPacket packet, FriendlyByteBuf buffer) {
        buffer.writeCollection(packet.openings(), FriendlyByteBuf::writeBlockPos);
        buffer.writeCollection(packet.slots(), (out, slot) -> {
            out.writeBlockPos(slot.pos());
            out.writeVarInt(Block.getId(slot.state()));
            out.writeCollection(slot.properties(), (bytes, name) -> bytes.writeUtf(name, 64));
        });
    }
    // Read in the same order so each position keeps its color
    public static RuinsHighlightsS2CPacket decode(FriendlyByteBuf buffer){
        return new RuinsHighlightsS2CPacket(
                buffer.readList(FriendlyByteBuf::readBlockPos),
                buffer.readList(in -> new Requirement(in.readBlockPos(), Block.stateById(in.readVarInt()),
                        Set.copyOf(in.readList(bytes -> bytes.readUtf(64))))));
    }

    public static void handle(RuinsHighlightsS2CPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        var context = contextSupplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> RuinsHighlights.update(packet.openings(), packet.slots())));
        context.setPacketHandled(true);
    }
}
