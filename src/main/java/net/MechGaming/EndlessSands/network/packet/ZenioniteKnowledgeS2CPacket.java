package net.MechGaming.EndlessSands.network.packet;

import net.MechGaming.EndlessSands.glyph.Glyph;
import net.MechGaming.EndlessSands.glyph.GlyphUnlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ZenioniteKnowledgeS2CPacket() {
    public static void encode(ZenioniteKnowledgeS2CPacket packet, FriendlyByteBuf buffer) { }

    public static ZenioniteKnowledgeS2CPacket decode(FriendlyByteBuf buffer) {
        return new ZenioniteKnowledgeS2CPacket();
    }

    public static void handle(ZenioniteKnowledgeS2CPacket packet, Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> Client::grantGlyph));
        context.setPacketHandled(true);
    }

    private static final class Client {
        private static void grantGlyph() {
            var player = Minecraft.getInstance().player;
            if (player != null) GlyphUnlocks.grant(player, Glyph.ZENIONITE_KNOWLEDGE);
        }
    }
}
