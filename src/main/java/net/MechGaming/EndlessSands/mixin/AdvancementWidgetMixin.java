package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.advancement.AdvancementType;
import net.MechGaming.EndlessSands.advancement.QuestAdvancementVisibility;
import net.MechGaming.EndlessSands.client.AdvancementDescriptionScroll;
import net.MechGaming.EndlessSands.client.QuestAdvancementDisplay;
import net.MechGaming.EndlessSands.client.RuinsAdvancementCoordinates;
import net.minecraft.Util;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(AdvancementWidget.class)
public abstract class AdvancementWidgetMixin {
    @Unique private static final int ENDLESS_SANDS$FRAME_SIZE = 26;
    @Unique private static final float ENDLESS_SANDS$COLUMN_SPACING = 35.0F;
    @Unique private static final ResourceLocation ENDLESS_SANDS$VOICE_IV =
            ResourceLocation.fromNamespaceAndPath(EndlessSands.MOD_ID, "a_far_off_voice_iv");

    @Shadow @Final private Advancement advancement;
    @Shadow @Final private AdvancementTab tab;
    @Shadow private AdvancementWidget parent;
    @Shadow @Final private List<AdvancementWidget> children;
    @Shadow @Final private List<FormattedCharSequence> description;
    @Shadow @Final private int x;
    @Shadow @Final private int y;
    @Shadow @Final private int width;

    @Unique private double endlessSands$descriptionOffset;
    @Unique private boolean endlessSands$descriptionDrawn;
    @Unique private int endlessSands$screenOriginX;
    @Unique private int endlessSands$screenOriginY;

    @ModifyConstant(method = "<init>", constant = @Constant(floatValue = 28.0F), require = 1)
    private float endlessSands$spaceColumns(float vanillaSpacing) {
        return EndlessSands.MOD_ID.equals(advancement.getId().getNamespace())
                ? ENDLESS_SANDS$COLUMN_SPACING : vanillaSpacing;
    }

    @Redirect(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/advancements/DisplayInfo;getDescription()Lnet/minecraft/network/chat/Component;"),
            require = 1)
    private Component endlessSands$showRuinsCoordinates(DisplayInfo display) {
        return RuinsAdvancementCoordinates.descriptionFor(advancement.getId(), display.getDescription());
    }

    @Redirect(method = {"draw", "drawHover"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V"),
            require = 4)
    private void endlessSands$drawFrame(GuiGraphics graphics, ResourceLocation texture,
                                      int x, int y, int u, int v, int width, int height) {
        AdvancementType type = AdvancementType.forId(advancement.getId());
        if (type == null || v < 128) {
            graphics.blit(texture, x, y, u, v, width, height);
            return;
        }
        // The icon's vanilla position is five pixels in from the frame on each side.
        graphics.blit(type.frameTexture(v == 128), x, y, 0, 0, width, height,
                ENDLESS_SANDS$FRAME_SIZE, ENDLESS_SANDS$FRAME_SIZE);
    }

    @Inject(method = "drawConnectivity", at = @At("HEAD"), cancellable = true, require = 1)
    private void endlessSands$drawConnections(GuiGraphics graphics, int scrollX, int scrollY,
                                               boolean dropShadow, CallbackInfo callback) {
        if (!EndlessSands.MOD_ID.equals(advancement.getId().getNamespace())) return;

        if (parent != null && !endlessSands$hideIncomingConnection()
                && (!QuestAdvancementVisibility.manages(advancement)
                || (QuestAdvancementDisplay.isRevealed(advancement)
                        && QuestAdvancementDisplay.isRevealed(advancement.getParent())))) {
            endlessSands$drawParentConnection(graphics, scrollX, scrollY, dropShadow);
        }
        for (AdvancementWidget child : children) child.drawConnectivity(graphics, scrollX, scrollY, dropShadow);
        callback.cancel();
    }

    @Inject(method = "draw", at = @At("HEAD"), cancellable = true, require = 1)
    private void endlessSands$drawRevealedChildren(GuiGraphics graphics, int scrollX, int scrollY,
                                                  CallbackInfo callback) {
        if (QuestAdvancementVisibility.manages(advancement) && !QuestAdvancementDisplay.isRevealed(advancement)) {
            for (AdvancementWidget child : children) child.draw(graphics, scrollX, scrollY);
            callback.cancel();
        }
    }

    @Inject(method = "isMouseOver", at = @At("HEAD"), cancellable = true, require = 1)
    private void endlessSands$skipUnrevealedTooltip(int scrollX, int scrollY, int mouseX, int mouseY,
                                                   CallbackInfoReturnable<Boolean> callback) {
        if (QuestAdvancementVisibility.manages(advancement) && !QuestAdvancementDisplay.isRevealed(advancement)) {
            callback.setReturnValue(false);
        }
    }

    @Unique
    private boolean endlessSands$hideIncomingConnection() {
        Advancement prerequisite = advancement.getParent();
        return advancement.getId().getPath().equals("slay_the_champion")
                && prerequisite != null && ENDLESS_SANDS$VOICE_IV.equals(prerequisite.getId());
    }

    @Unique
    private void endlessSands$drawParentConnection(GuiGraphics graphics, int scrollX, int scrollY, boolean dropShadow) {
        int parentX = scrollX + parent.getX() + 16;
        int parentY = scrollY + parent.getY() + 13;
        int childX = scrollX + x + 16;
        int childY = scrollY + y + 13;
        int junctionX = Math.floorDiv(parentX + childX, 2);
        int color = dropShadow ? 0xFF000000 : 0xFFFFFFFF;
        int radius = dropShadow ? 1 : 0;
        for (int offset = -radius; offset <= radius; offset++) {
            if (parentY == childY) {
                graphics.hLine(parentX, childX, childY + offset, color);
            } else {
                graphics.hLine(parentX, junctionX, parentY + offset, color);
                graphics.hLine(junctionX, childX, childY + offset, color);
                graphics.vLine(junctionX + offset, parentY, childY, color);
            }
        }
    }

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
