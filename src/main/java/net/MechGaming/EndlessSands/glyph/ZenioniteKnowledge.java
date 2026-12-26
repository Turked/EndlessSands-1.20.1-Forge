package net.MechGaming.EndlessSands.glyph;

import net.MechGaming.EndlessSands.network.ModMessages;
import net.MechGaming.EndlessSands.network.packet.ZenioniteKnowledgeS2CPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class ZenioniteKnowledge {
    private ZenioniteKnowledge() { }

    public static boolean canUse(Player player) {
        return GlyphUnlocks.has(player, Glyph.ZENIONITE_KNOWLEDGE);
    }

    public static void sync(ServerPlayer player) {
        if (canUse(player)) ModMessages.sendToPlayer(new ZenioniteKnowledgeS2CPacket(), player);
    }
}
