package net.MechGaming.EndlessSands.advancement;

import net.MechGaming.EndlessSands.EndlessSands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public enum AdvancementType {
    COPPER, IRON, GOLD, DIAMOND, NETHERITE;

    private final String material = name().toLowerCase(Locale.ROOT);
    private final Component completionTitle =
            Component.translatable("advancements.endlesssands.task." + material);
    private final ResourceLocation completedFrame = frameTexture("_complete.png");
    private final ResourceLocation incompleteFrame = frameTexture("_incomplete.png");

    @Nullable
    public static AdvancementType forId(ResourceLocation id) {
        if (!EndlessSands.MOD_ID.equals(id.getNamespace())) return null;
        return switch (id.getPath()) {
            case "collect_that_fragment", "collect_fragments" -> IRON;
            case "slay_the_champion" -> GOLD;
            case "defeat_the_big_three", "defeat_the_first_heir" -> DIAMOND;
            default -> COPPER;
        };
    }

    public Component completionTitle() {
        return completionTitle;
    }

    public ResourceLocation frameTexture(boolean completed) {
        return completed ? completedFrame : incompleteFrame;
    }

    private ResourceLocation frameTexture(String suffix) {
        return ResourceLocation.fromNamespaceAndPath(EndlessSands.MOD_ID,
                "textures/item/advancements/" + material + suffix);
    }
}
