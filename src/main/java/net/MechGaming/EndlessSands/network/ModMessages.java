package net.MechGaming.EndlessSands.network;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.network.packet.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public final class ModMessages {
    private static final String PROTOCOL_VERSION = "10";
    private static int packetId;

    public static final SimpleChannel CHANNEL =
            NetworkRegistry.newSimpleChannel(
                    ResourceLocation.fromNamespaceAndPath(
                            EndlessSands.MOD_ID,
                            "messages"
                    ),
                    () -> PROTOCOL_VERSION,
                    PROTOCOL_VERSION::equals,
                    PROTOCOL_VERSION::equals
            );

    private ModMessages() {}

    public static void register() {
        CHANNEL.registerMessage(packetId++, MorseTranslationC2SPacket.class,
                MorseTranslationC2SPacket::encode, MorseTranslationC2SPacket::decode,
                MorseTranslationC2SPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(packetId++, RuinsCoordinatesS2CPacket.class,
                RuinsCoordinatesS2CPacket::encode, RuinsCoordinatesS2CPacket::decode,
                RuinsCoordinatesS2CPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(
                packetId++,
                BeginBuriedInSandS2CPacket.class,
                BeginBuriedInSandS2CPacket::encode,
                BeginBuriedInSandS2CPacket::decode,
                BeginBuriedInSandS2CPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );

        CHANNEL.registerMessage(
                packetId++,
                EscapeBuriedInSandC2SPacket.class,
                EscapeBuriedInSandC2SPacket::encode,
                EscapeBuriedInSandC2SPacket::decode,
                EscapeBuriedInSandC2SPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );

        CHANNEL.registerMessage(
                packetId++,
                EndBuriedInSandS2CPacket.class,
                EndBuriedInSandS2CPacket::encode,
                EndBuriedInSandS2CPacket::decode,
                EndBuriedInSandS2CPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );

        CHANNEL.registerMessage(
                packetId++,
                HeatstrokeWarningS2CPacket.class,
                HeatstrokeWarningS2CPacket::encode,
                HeatstrokeWarningS2CPacket::decode,
                HeatstrokeWarningS2CPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );

        CHANNEL.registerMessage(
                packetId++,
                OpenArmGuardMenuC2SPacket.class,
                OpenArmGuardMenuC2SPacket::encode,
                OpenArmGuardMenuC2SPacket::decode,
                OpenArmGuardMenuC2SPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );

        CHANNEL.registerMessage(
                packetId++,
                OpenArmGuardMenuS2CPacket.class,
                OpenArmGuardMenuS2CPacket::encode,
                OpenArmGuardMenuS2CPacket::decode,
                OpenArmGuardMenuS2CPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );

        CHANNEL.registerMessage(
                packetId++,
                ArmGuardCommandC2SPacket.class,
                ArmGuardCommandC2SPacket::encode,
                ArmGuardCommandC2SPacket::decode,
                ArmGuardCommandC2SPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );

        CHANNEL.registerMessage(
                packetId++,
                ZenioniteBeaconControlC2SPacket.class,
                ZenioniteBeaconControlC2SPacket::encode,
                ZenioniteBeaconControlC2SPacket::decode,
                ZenioniteBeaconControlC2SPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );

        CHANNEL.registerMessage(
                packetId++,
                OpenDragonEggSacrificeS2CPacket.class,
                OpenDragonEggSacrificeS2CPacket::encode,
                OpenDragonEggSacrificeS2CPacket::decode,
                OpenDragonEggSacrificeS2CPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );

        CHANNEL.registerMessage(
                packetId++,
                ConfirmDragonEggSacrificeC2SPacket.class,
                ConfirmDragonEggSacrificeC2SPacket::encode,
                ConfirmDragonEggSacrificeC2SPacket::decode,
                ConfirmDragonEggSacrificeC2SPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );

        CHANNEL.registerMessage(
                packetId++,
                DragonEggRitualS2CPacket.class,
                DragonEggRitualS2CPacket::encode,
                DragonEggRitualS2CPacket::decode,
                DragonEggRitualS2CPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );

        CHANNEL.registerMessage(
                packetId++,
                RuinsHighlightsS2CPacket.class,
                RuinsHighlightsS2CPacket::encode,
                RuinsHighlightsS2CPacket::decode,
                RuinsHighlightsS2CPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(packetId++, CursedSandstormS2CPacket.class,
                CursedSandstormS2CPacket::encode, CursedSandstormS2CPacket::decode,
                CursedSandstormS2CPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(packetId++, ZenioniteKnowledgeS2CPacket.class,
                ZenioniteKnowledgeS2CPacket::encode, ZenioniteKnowledgeS2CPacket::decode,
                ZenioniteKnowledgeS2CPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(packetId++, BattlegroundBarrierS2CPacket.class,
                BattlegroundBarrierS2CPacket::encode, BattlegroundBarrierS2CPacket::decode,
                BattlegroundBarrierS2CPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void sendToPlayer(
            Object message,
            ServerPlayer player
    ) {
        CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                message
        );
    }

    public static void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }
}
