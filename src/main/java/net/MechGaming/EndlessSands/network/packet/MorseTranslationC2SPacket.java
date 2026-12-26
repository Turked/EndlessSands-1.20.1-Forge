package net.MechGaming.EndlessSands.network.packet;

import net.MechGaming.EndlessSands.util.FarOffVoiceQuest;
import net.MechGaming.EndlessSands.util.MorseCodeDecoder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record MorseTranslationC2SPacket(String text) {
    public static void encode(MorseTranslationC2SPacket message, FriendlyByteBuf buffer) {
        buffer.writeUtf(message.text, MorseCodeDecoder.MAX_TEXT_LENGTH);
    }

    public static MorseTranslationC2SPacket decode(FriendlyByteBuf buffer) {
        return new MorseTranslationC2SPacket(buffer.readUtf(MorseCodeDecoder.MAX_TEXT_LENGTH));
    }

    public static void handle(MorseTranslationC2SPacket message, Supplier<NetworkEvent.Context> contextSupplier) {
        var context = contextSupplier.get();
        context.enqueueWork(() -> {
            var sender = context.getSender();
            if (sender != null) FarOffVoiceQuest.translated(sender, message.text);
        });
        context.setPacketHandled(true);
    }
}
