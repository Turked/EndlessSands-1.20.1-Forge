package net.MechGaming.EndlessSands.client.screen;

import net.MechGaming.EndlessSands.network.ModMessages;
import net.MechGaming.EndlessSands.network.packet.ConfirmDragonEggSacrificeC2SPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;

import java.util.UUID;

public class DragonEggSacrificeScreen extends Screen {
    private final BlockPos holderPos;
    private final InteractionHand hand;
    private final UUID ballot;
    private int yes;
    private int cast;
    private int total;
    private boolean hasVoted;
    private Button accept;
    private Button decline;

    private DragonEggSacrificeScreen(BlockPos holderPos, InteractionHand hand, UUID ballot) {
        super(Component.translatable("screen.endlesssands.sacrifice.title"));
        this.holderPos = holderPos;
        this.hand = hand;
        this.ballot = ballot;
    }

    public static void receiveVote(BlockPos holderPos, InteractionHand hand, UUID ballot, int yes, int cast,
                                   int total, boolean hasVoted) {
        var minecraft = Minecraft.getInstance();
        if (ballot == null) {
            if (!isVoteOpen()) minecraft.setScreen(new DragonEggSacrificeScreen(holderPos, hand, null));
        } else if (minecraft.screen instanceof DragonEggSacrificeScreen screen && ballot.equals(screen.ballot)) {
            screen.updateVote(yes, cast, total, hasVoted);
            if (total == 0) minecraft.setScreen(null);
        } else if (total > 0) {
            var screen = new DragonEggSacrificeScreen(holderPos, hand, ballot);
            screen.updateVote(yes, cast, total, hasVoted);
            minecraft.setScreen(screen);
        }
    }

    public static boolean isVoteOpen() {
        var minecraft = Minecraft.getInstance();
        return minecraft.gameMode != null && minecraft.screen instanceof DragonEggSacrificeScreen screen
                && screen.total > 0;
    }

    private void updateVote(int yes, int cast, int total, boolean hasVoted) {
        this.yes = yes;
        this.cast = cast;
        this.total = total;
        this.hasVoted |= hasVoted;
        if (accept != null) accept.active = !this.hasVoted;
        if (decline != null) decline.active = !this.hasVoted;
    }

    private void submit(boolean yes) {
        if (ballot == null) {
            if (yes) {
                ModMessages.sendToServer(new ConfirmDragonEggSacrificeC2SPacket(holderPos, hand, null, true));
            }
            onClose();
            return;
        }
        if (hasVoted) return;
        updateVote(this.yes, cast, total, true);
        ModMessages.sendToServer(new ConfirmDragonEggSacrificeC2SPacket(holderPos, hand, ballot, yes));
    }

    @Override
    protected void init() {
        int y = this.height / 2 + 20;
        accept = addRenderableWidget(Button.builder(
                Component.translatable(ballot == null ? "screen.endlesssands.sacrifice.place"
                        : "screen.endlesssands.sacrifice.vote")
                        .withStyle(ChatFormatting.ITALIC), button -> submit(true))
                .bounds(this.width / 2 - 155, y, 150, 20).build());
        decline = addRenderableWidget(Button.builder(
                Component.translatable(ballot == null ? "screen.endlesssands.sacrifice.walk_away"
                        : "screen.endlesssands.sacrifice.vote_no")
                        .withStyle(ChatFormatting.ITALIC), button -> submit(false))
                .bounds(this.width / 2 + 5, y, 150, 20).build());
        accept.active = !hasVoted;
        decline.active = !hasVoted;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.drawCenteredString(this.font, this.title, this.width / 2,
                this.height / 2 - 35, 0xFFFFFFFF);
        if (ballot != null) {
            graphics.drawCenteredString(this.font,
                    Component.translatable("screen.endlesssands.sacrifice.vote_count", yes, total),
                    this.width / 2, this.height / 2 - 13, 0xFFFFFFFF);
            graphics.drawCenteredString(this.font, Component.translatable(
                    hasVoted ? "screen.endlesssands.sacrifice.vote_waiting" : "screen.endlesssands.sacrifice.vote_paused",
                    cast, total), this.width / 2, this.height / 2 + 1, 0xFFFFFFFF);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return ballot == null;
    }

    @Override
    public void onClose() {
        if (ballot == null) super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        // The server keeps processing network packets while its world simulation is paused.
        return ballot == null;
    }
}
