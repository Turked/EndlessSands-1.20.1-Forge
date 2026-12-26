package net.MechGaming.EndlessSands.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.MechGaming.EndlessSands.block.custom.DragonEggHalfBlock;
import net.MechGaming.EndlessSands.block.custom.ZenioniteSacrificeHolderBlock;
import net.MechGaming.EndlessSands.block.entity.ZenioniteSacrificeHolderBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

public final class SacrificeHologramRenderer implements BlockEntityRenderer<ZenioniteSacrificeHolderBlockEntity> {
    private static final ResourceLocation HOLOGRAM = ResourceLocation.fromNamespaceAndPath("minecraft", "block/white_concrete");

    public SacrificeHologramRenderer(BlockEntityRendererProvider.Context context) { }

    @Override
    public void render(ZenioniteSacrificeHolderBlockEntity holder, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int light, int overlay) {
        if (holder.getLevel() == null || holder.getBlockState().getValue(ZenioniteSacrificeHolderBlock.OCCUPIED)) return;
        var texture = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(HOLOGRAM);
        BlueprintShell.render(DragonEggHalfBlock.EGG_SHAPE, texture, poses, buffers);
    }
}
