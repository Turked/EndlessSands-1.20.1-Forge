package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.client.AdvancementDescriptionScroll;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(AdvancementWidget.class)
public abstract class AdvancementWidgetMixin {
    @Shadow @Final private AdvancementTab tab;
    @Shadow @Final private List<FormattedCharSequence> description;
    @Shadow @Final private int x;
    @Shadow @Final private int y;
    @Shadow @Final private int width;

    @Unique private double endlessSands$descriptionOffset;
    @Unique private boolean endlessSands$descriptionDrawn;
    @Unique private int endlessSands$screenOriginX;
    @Unique private int endlessSands$screenOriginY;

    @Inject(method = "drawHover", at = @At("HEAD"), require = 1)
    private void endlessSands$hoverDescription(GuiGraphics graphics, int scrollX, int scrollY,
            float fade, int windowX, int windowY, CallbackInfo callback) {
        endlessSands$descriptionDrawn = false;
        endlessSands$screenOriginX = windowX + 9;
        endlessSands$screenOriginY = windowY + 18;
        int iconX = endlessSands$screenOriginX + scrollX + x;
        int iconY = endlessSands$screenOriginY + scrollY + y;
        var area = new AdvancementDescriptionScroll.HoverArea(
                Math.max(iconX, endlessSands$screenOriginX + 1),
                Math.max(iconY, endlessSands$screenOriginY + 1),
                Math.min(iconX + 26, endlessSands$screenOriginX + 233),
                Math.min(iconY + 26, endlessSands$screenOriginY + 112));
        var controller = ((AdvancementDescriptionScroll.Host) tab.getScreen()).endlessSands$descriptionScroll();
        controller.hover(this, description.size(), area, Util.getMillis());
        endlessSands$descriptionOffset = controller.offset();
    }

    @Redirect(method = "drawHover", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/gui/screens/advancements/AdvancementWidget;description:Ljava/util/List;"),
            require = 1)
    private List<FormattedCharSequence> endlessSands$limitVisibleRows(AdvancementWidget widget) {
        // Only the tooltip uses this view. Constructor wrapping and width remain vanilla.
        return description.size() > AdvancementDescriptionScroll.VISIBLE_ROWS
                ? description.subList(0, AdvancementDescriptionScroll.VISIBLE_ROWS) : description;
    }

    @Redirect(method = "drawHover", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)I"),
            require = 2)
    private int endlessSands$drawScrollingDescription(GuiGraphics graphics, Font font,
            FormattedCharSequence line, int textX, int textY, int color, boolean shadow) {
        if (description.size() <= AdvancementDescriptionScroll.VISIBLE_ROWS) {
            return graphics.drawString(font, line, textX, textY, color, shadow);
        }
        if (endlessSands$descriptionDrawn) return 0;
        endlessSands$descriptionDrawn = true;

        int rowHeight = AdvancementDescriptionScroll.ROW_HEIGHT;
        int firstRow = (int) (endlessSands$descriptionOffset / rowHeight);
        float partialRow = (float) (endlessSands$descriptionOffset - firstRow * rowHeight);
        int endRow = Math.min(description.size(), firstRow + AdvancementDescriptionScroll.VISIBLE_ROWS + 1);
        int screenX = textX + endlessSands$screenOriginX;
        int screenY = textY + endlessSands$screenOriginY;

        // GuiGraphics scissor coordinates are absolute; the advancement tree pose is translated.
        graphics.flush();
        graphics.enableScissor(screenX - 5, screenY, screenX + width - 5,
                screenY + AdvancementDescriptionScroll.VISIBLE_ROWS * rowHeight);
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(0.0F, -partialRow, 0.0F);
            for (int row = firstRow; row < endRow; row++) {
                graphics.drawString(font, description.get(row), textX,
                        textY + (row - firstRow) * rowHeight, color, shadow);
            }
        } finally {
            graphics.flush();
            graphics.pose().popPose();
            graphics.disableScissor();
        }
        return 0;
    }
}
