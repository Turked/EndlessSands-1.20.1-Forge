package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.advancement.AdvancementType;
import net.minecraft.advancements.Advancement;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(AdvancementToast.class)
public abstract class AdvancementToastMixin {
    @Unique private static final int ENDLESS_SANDS$TITLE_WIDTH = 125;

    @Shadow @Final private Advancement advancement;

    @Redirect(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I"),
            require = 2)
    private int endlessSands$drawCompletionTitle(GuiGraphics graphics, Font font, Component vanillaTitle,
                                                  int x, int y, int color, boolean shadow) {
        AdvancementType type = AdvancementType.forId(advancement.getId());
        if (type == null) return graphics.drawString(font, vanillaTitle, x, y, color, shadow);
        Component title = type.completionTitle();
        int width = font.width(title);
        if (width <= ENDLESS_SANDS$TITLE_WIDTH) return graphics.drawString(font, title, x, y, color, shadow);

        float scale = (float) ENDLESS_SANDS$TITLE_WIDTH / width;
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(x, y, 0);
            graphics.pose().scale(scale, scale, 1);
            graphics.drawString(font, title, 0, 0, color, shadow);
        } finally {
            graphics.pose().popPose();
        }
        return x + ENDLESS_SANDS$TITLE_WIDTH;
    }
}
