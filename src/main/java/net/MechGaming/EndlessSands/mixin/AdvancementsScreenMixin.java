package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.client.AdvancementDescriptionScroll;
import net.MechGaming.EndlessSands.EndlessSands;
import net.minecraft.advancements.Advancement;
import net.minecraft.Util;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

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
        @Shadow @Final private Advancement advancement;

        @Inject(method = "getTitle", at = @At("HEAD"), cancellable = true)
        private void endlessSands$conversationTabName(CallbackInfoReturnable<Component> callback) {
            if (advancement.getId().getNamespace().equals(EndlessSands.MOD_ID)
                    && advancement.getId().getPath().equals("a_far_off_voice")) {
                callback.setReturnValue(Component.translatable("advancements.endlesssands.a_far_off_voice.tab"));
            }
        }
    }
}
