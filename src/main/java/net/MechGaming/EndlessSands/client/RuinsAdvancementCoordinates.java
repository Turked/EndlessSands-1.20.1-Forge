package net.MechGaming.EndlessSands.client;

import net.MechGaming.EndlessSands.EndlessSands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID, value = Dist.CLIENT)
public final class RuinsAdvancementCoordinates {
    private static final ResourceLocation ADVANCEMENT =
            ResourceLocation.fromNamespaceAndPath(EndlessSands.MOD_ID, "go_to_ruins");
    private static Component description;

    private RuinsAdvancementCoordinates() { }

    public static void receive(int x, int z) {
        description = Component.translatable("advancements.endlesssands.go_to_ruins.description", x, z)
                .withStyle(style -> style.withColor(TextColor.fromRgb(0xFFA500)));
    }

    public static Component descriptionFor(ResourceLocation id, Component fallback) {
        return description != null && ADVANCEMENT.equals(id) ? description : fallback;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        description = null;
    }
}
