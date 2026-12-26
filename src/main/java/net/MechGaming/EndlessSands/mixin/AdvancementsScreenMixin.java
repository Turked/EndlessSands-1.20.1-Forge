package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.client.AdvancementDescriptionScroll;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.advancement.QuestAdvancementVisibility;
import net.MechGaming.EndlessSands.client.QuestAdvancementDisplay;
import net.minecraft.advancements.Advancement;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

@Mixin(AdvancementsScreen.class)
public abstract class AdvancementsScreenMixin extends Screen implements AdvancementDescriptionScroll.Host {
    @Unique
    private final AdvancementDescriptionScroll endlessSands$descriptionScroll = new AdvancementDescriptionScroll();

    protected AdvancementsScreenMixin(Component title) {
        super(title);
    }

    @Override
    public AdvancementDescriptionScroll endlessSands$descriptionScroll() {
        return endlessSands$descriptionScroll;
    }

    @Inject(method = "render", at = @At("HEAD"), require = 1)
    private void endlessSands$beginDescriptionFrame(CallbackInfo callback) {
        endlessSands$descriptionScroll.beginFrame();
    }

    @Inject(method = "render", at = @At("RETURN"), require = 1)
    private void endlessSands$endDescriptionFrame(CallbackInfo callback) {
        endlessSands$descriptionScroll.endFrame();
    }

    @Inject(method = {"init", "removed", "onSelectedTabChanged", "onAdvancementsCleared"},
            at = @At("HEAD"), require = 1)
    private void endlessSands$resetDescription(CallbackInfo callback) {
        endlessSands$descriptionScroll.reset();
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        // Detect leaving and returning between rendered frames as well.
        endlessSands$descriptionScroll.mouseMoved(mouseX, mouseY);
        super.mouseMoved(mouseX, mouseY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return endlessSands$descriptionScroll.mouseScrolled(mouseX, mouseY, delta, Util.getMillis())
                || super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Mixin(AdvancementTab.class)
    public static abstract class TabTitle {
        @Unique private static final int endlessSands$VIEW_WIDTH = 234;
        @Unique private static final int endlessSands$VIEW_HEIGHT = 113;
        @Unique private static final int endlessSands$EDGE_SPACE = 3;

        @Shadow @Final private Advancement advancement;
        @Shadow @Final private Map<Advancement, AdvancementWidget> widgets;
        @Shadow private int minX;
        @Shadow private int minY;
        @Shadow private int maxX;
        @Shadow private int maxY;
        @Shadow private double scrollX;
        @Shadow private double scrollY;
        @Shadow private boolean centered;

        @Inject(method = "drawContents", at = @At("HEAD"), require = 1)
        private void endlessSands$boundRevealedQuests(GuiGraphics graphics, int x, int y, CallbackInfo callback) {
            if (!QuestAdvancementVisibility.manages(advancement)) return;

            int left = Integer.MAX_VALUE;
            int top = Integer.MAX_VALUE;
            int right = Integer.MIN_VALUE;
            int bottom = Integer.MIN_VALUE;
            for (var entry : widgets.entrySet()) {
                if (!QuestAdvancementDisplay.isRevealed(entry.getKey())) continue;
                AdvancementWidget widget = entry.getValue();
                left = Math.min(left, widget.getX() + 3);
                top = Math.min(top, widget.getY());
                right = Math.max(right, widget.getX() + 3 + 26);
                bottom = Math.max(bottom, widget.getY() + 26);
            }
            if (left != Integer.MAX_VALUE) {
                minX = left;
                minY = top;
                maxX = right;
                maxY = bottom;
                if (!centered) {
                    scrollX = Math.floorDiv(endlessSands$VIEW_WIDTH - left - right, 2);
                    scrollY = Math.floorDiv(endlessSands$VIEW_HEIGHT - top - bottom, 2);
                    centered = true;
                }
                endlessSands$pan(0, 0);
            }
        }

        @Inject(method = "scroll", at = @At("HEAD"), cancellable = true, require = 1)
        private void endlessSands$panRevealedQuests(double dragX, double dragY, CallbackInfo callback) {
            if (QuestAdvancementVisibility.manages(advancement) && centered) {
                endlessSands$pan(dragX, dragY);
                callback.cancel();
            }
        }

        @Unique
        private void endlessSands$pan(double dragX, double dragY) {
            scrollX = endlessSands$boundedScroll(scrollX + dragX, minX, maxX, endlessSands$VIEW_WIDTH);
            scrollY = endlessSands$boundedScroll(scrollY + dragY, minY, maxY, endlessSands$VIEW_HEIGHT);
        }

        @Unique
        private static double endlessSands$boundedScroll(double scroll, int min, int max, int viewport) {
            if (max - min + 2 * endlessSands$EDGE_SPACE <= viewport) {
                return Math.floorDiv(viewport - min - max, 2);
            }
            return Mth.clamp(scroll, viewport - max - endlessSands$EDGE_SPACE, endlessSands$EDGE_SPACE - min);
        }

        @Inject(method = "getTitle", at = @At("HEAD"), cancellable = true)
        private void endlessSands$conversationTabName(CallbackInfoReturnable<Component> callback) {
            if (advancement.getId().getNamespace().equals(EndlessSands.MOD_ID)
                    && advancement.getId().getPath().equals("a_far_off_voice")) {
                callback.setReturnValue(Component.translatable("advancements.endlesssands.a_far_off_voice.tab"));
            }
        }
    }
}
