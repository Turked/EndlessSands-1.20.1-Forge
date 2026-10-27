package net.MechGaming.EndlessSands.client.screen;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.inventory.ZenioniteChargerMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;

import java.util.List;

public class ZenioniteChargerScreen extends AbstractContainerScreen<ZenioniteChargerMenu> {
    private static final int SCREEN_HEIGHT = 206;
    private static final int BAR_SCALE = 3;
    private static final int BAR_HEIGHT = 16 * BAR_SCALE;

    private static final int OUTER_COLOR = 0xFF221813;
    private static final int PANEL_COLOR = 0xFF3A2A1F;
    private static final int SLOT_DARK_COLOR = 0xFF5A4129;
    private static final int SLOT_MID_COLOR = 0xFF7A5833;
    private static final int SLOT_LIGHT_COLOR = 0xFF9A7240;
    private static final int BORDER_COLOR = 0xFFC2914F;
    private static final int HIGHLIGHT_COLOR = 0xFFE0B866;
    private static final int TEXT_COLOR = 0xFFFFF0A3;

    private static final ResourceLocation EMPTY_TEXTURE = blockTexture("zenionite_charger_side_empty");
    private static final ResourceLocation POWER_TEXTURE = blockTexture("zenionite_charger_side_power_iso");
    private static final ResourceLocation RITUAL_POWER_TEXTURE =
            blockTexture("zenionite_charger_side_power_mk2_iso");
    private static final Component POWER_LABEL =
            Component.translatable("gui.endlesssands.zenionite_charger.power");

    public ZenioniteChargerScreen(ZenioniteChargerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = ZenioniteChargerMenu.screenWidth(menu.isExpanded());
        this.imageHeight = SCREEN_HEIGHT;
        this.inventoryLabelY = 106;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
        this.renderBarTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int left = this.leftPos;
        int top = this.topPos;

        graphics.fill(left, top, left + this.imageWidth, top + this.imageHeight, OUTER_COLOR);
        graphics.fill(left + 1, top + 1, left + this.imageWidth - 1, top + 2, HIGHLIGHT_COLOR);
        graphics.fill(left + 1, top + 2, left + 2, top + this.imageHeight - 1, BORDER_COLOR);
        graphics.fill(left + 2, top + 2, left + this.imageWidth - 2, top + this.imageHeight - 2,
                PANEL_COLOR);

        drawPanel(graphics, left + 6, top + 19, this.imageWidth - 12, 84);
        drawPanel(graphics, left + 5, top + 116, this.imageWidth - 10, 84);

        for (Slot slot : this.menu.slots) {
            drawSlotBackground(graphics, left + slot.x, top + slot.y);
        }

        int barY = top + barY();
        boolean ritual = this.menu.isPharaohGate();
        drawFluidBar(graphics, left + waterBarX(), barY,
                this.menu.getWaterFluid(), this.menu.getWaterLevel());
        drawBar(graphics, left + powerBarX(), barY, 5, 6,
                ritual ? RITUAL_POWER_TEXTURE : POWER_TEXTURE,
                this.menu.getPowerLevel(), false, this.menu.isPowerDraining());
        drawFluidBar(graphics, left + lavaBarX(), barY,
                this.menu.getLavaFluid(), this.menu.getLavaLevel());
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        Component displayTitle = menu.isPharaohGate()
                ? Component.translatable("gui.endlesssands.zenionite_charger.ritual_title") : title;
        graphics.drawCenteredString(this.font, displayTitle, this.imageWidth / 2, 7, TEXT_COLOR);
        drawBarLabel(graphics, waterLabel(), waterBarX() + 7);
        drawBarLabel(graphics, powerLabel(), powerBarX() + 9);
        drawBarLabel(graphics, lavaLabel(), lavaBarX() + 7);
        graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX,
                this.inventoryLabelY, TEXT_COLOR, false);
    }

    private void renderBarTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        int relativeX = mouseX - this.leftPos;
        int relativeY = mouseY - this.topPos;
        if (relativeY < 19 || relativeY >= barY() + BAR_HEIGHT + 2) {
            return;
        }

        if (relativeX >= waterBarX() - 2 && relativeX < waterBarX() + 17) {
            renderLevelTooltip(graphics, waterLabel(), this.menu.getWaterLevel(), mouseX, mouseY);
        } else if (relativeX >= powerBarX() - 2 && relativeX < powerBarX() + 20) {
            renderLevelTooltip(graphics, powerLabel(), this.menu.getPowerLevel(), mouseX, mouseY);
        } else if (relativeX >= lavaBarX() - 2 && relativeX < lavaBarX() + 17) {
            renderLevelTooltip(graphics, lavaLabel(), this.menu.getLavaLevel(), mouseX, mouseY);
        }
    }

    private Component waterLabel() {
        return Component.translatable(menu.getWaterFluid().getFluidType().getDescriptionId());
    }

    private Component lavaLabel() {
        return Component.translatable(menu.getLavaFluid().getFluidType().getDescriptionId());
    }

    private Component powerLabel() {
        return menu.isPharaohGate()
                ? Component.translatable("gui.endlesssands.mystical_rf") : POWER_LABEL;
    }

    private void drawBarLabel(GuiGraphics graphics, Component label, int centerX) {
        if (!menu.isPharaohGate()) {
            graphics.drawCenteredString(font, label, centerX, 26, TEXT_COLOR);
            return;
        }
        List<FormattedCharSequence> lines = font.split(label, 44);
        int y = 38 - (lines.size() - 1) * 9;
        for (FormattedCharSequence line : lines) {
            graphics.drawCenteredString(font, line, centerX, y, TEXT_COLOR);
            y += 9;
        }
    }

    private void renderLevelTooltip(GuiGraphics graphics, Component label, int level, int mouseX, int mouseY) {
        Component tooltip = Component.empty().append(label).append(": " + level + " / 8");
        graphics.renderTooltip(this.font, tooltip, mouseX, mouseY);
    }

    private static void drawPanel(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, SLOT_DARK_COLOR);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, BORDER_COLOR);
        graphics.fill(x + 2, y + 2, x + width - 2, y + height - 2, PANEL_COLOR);
    }

    private static void drawSlotBackground(GuiGraphics graphics, int x, int y) {
        graphics.fill(x - 2, y - 2, x + 18, y + 18, SLOT_DARK_COLOR);
        graphics.fill(x - 1, y - 1, x + 17, y + 17, BORDER_COLOR);
        graphics.fill(x, y, x + 16, y + 16, SLOT_MID_COLOR);
        graphics.fill(x + 1, y + 1, x + 15, y + 15, SLOT_LIGHT_COLOR);
        graphics.fill(x + 2, y + 2, x + 15, y + 15, PANEL_COLOR);
    }

    private static void drawBar(GuiGraphics graphics, int x, int y, int sourceX, int sourceWidth,
                                ResourceLocation fillTexture, int level, boolean plainBackground,
                                boolean revealFromTop) {
        int displayWidth = sourceWidth * BAR_SCALE;
        graphics.fill(x - 2, y - 2, x + displayWidth + 2, y + BAR_HEIGHT + 2, SLOT_DARK_COLOR);
        graphics.fill(x - 1, y - 1, x + displayWidth + 1, y + BAR_HEIGHT + 1, HIGHLIGHT_COLOR);
        if (plainBackground) {
            graphics.fill(x, y, x + displayWidth, y + BAR_HEIGHT, PANEL_COLOR);
        } else {
            graphics.blit(EMPTY_TEXTURE, x, y, displayWidth, BAR_HEIGHT,
                    (float) sourceX, 0.0F, sourceWidth, 16, 16, 16);
        }

        int displayFillHeight = Math.max(0, Math.min(8, level)) * 2 * BAR_SCALE;
        if (displayFillHeight <= 0) {
            return;
        }

        int clipTop = revealFromTop ? y : y + BAR_HEIGHT - displayFillHeight;
        int clipBottom = revealFromTop ? y + displayFillHeight : y + BAR_HEIGHT;
        graphics.enableScissor(x, clipTop, x + displayWidth, clipBottom);
        graphics.blit(fillTexture, x, y, displayWidth, BAR_HEIGHT,
                (float) sourceX, 0.0F, sourceWidth, 16, 16, 16);
        graphics.disableScissor();
    }

    private static void drawFluidBar(GuiGraphics graphics, int x, int y, Fluid fluid, int level) {
        int width = 5 * BAR_SCALE;
        graphics.fill(x - 2, y - 2, x + width + 2, y + BAR_HEIGHT + 2, SLOT_DARK_COLOR);
        graphics.fill(x - 1, y - 1, x + width + 1, y + BAR_HEIGHT + 1, HIGHLIGHT_COLOR);
        graphics.fill(x, y, x + width, y + BAR_HEIGHT, PANEL_COLOR);
        int fillHeight = Math.max(0, Math.min(8, level)) * 2 * BAR_SCALE;
        if (fillHeight == 0) {
            return;
        }
        IClientFluidTypeExtensions properties = IClientFluidTypeExtensions.of(fluid);
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(properties.getStillTexture());
        int color = properties.getTintColor();
        graphics.enableScissor(x, y + BAR_HEIGHT - fillHeight, x + width, y + BAR_HEIGHT);
        graphics.setColor(((color >> 16) & 255) / 255.0F, ((color >> 8) & 255) / 255.0F,
                (color & 255) / 255.0F, ((color >>> 24) & 255) / 255.0F);
        // Use the same animated atlas sprite as the fluid in the world.
        for (int row = 0; row < BAR_HEIGHT; row += width) {
            graphics.blit(x, y + row, 0, width, width, sprite);
        }
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.disableScissor();
    }

    private int waterBarX() {
        return menu.isPharaohGate() ? 36 : 44;
    }

    private int powerBarX() {
        return (this.imageWidth - 18) / 2;
    }

    private int lavaBarX() {
        return this.imageWidth - (menu.isPharaohGate() ? 51 : 59);
    }

    private int barY() {
        return menu.isPharaohGate() ? 51 : 38;
    }

    private static ResourceLocation blockTexture(String name) {
        return ResourceLocation.fromNamespaceAndPath(
                EndlessSands.MOD_ID, "textures/block/" + name + ".png");
    }

}
