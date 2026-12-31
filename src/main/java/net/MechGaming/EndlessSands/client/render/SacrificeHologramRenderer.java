package net.MechGaming.EndlessSands.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.MechGaming.EndlessSands.block.custom.DragonEggHalfBlock;
import net.MechGaming.EndlessSands.block.custom.ZenioniteSacrificeHolderBlock;
import net.MechGaming.EndlessSands.block.entity.ZenioniteSacrificeHolderBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID, value = Dist.CLIENT)
public final class SacrificeHologramRenderer implements BlockEntityRenderer<ZenioniteSacrificeHolderBlockEntity> {
    private static final ResourceLocation HOLOGRAM = ResourceLocation.fromNamespaceAndPath("minecraft", "block/white_concrete");

    public SacrificeHologramRenderer(BlockEntityRendererProvider.Context context) { }

    @SubscribeEvent
    public static void hideHolderOutline(RenderHighlightEvent.Block event) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.getBlockState(event.getTarget().getBlockPos())
                .is(ModBlocks.ZENIONITE_SACRIFICE_HOLDER.get())) event.setCanceled(true);
    }

    @Override
    public void render(ZenioniteSacrificeHolderBlockEntity holder, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int light, int overlay) {
        if (holder.getLevel() == null || holder.getBlockState().getValue(ZenioniteSacrificeHolderBlock.OCCUPIED)) return;
        var texture = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(HOLOGRAM);
        BlueprintShell.queue(holder.getBlockPos(), Vec3.ZERO, DragonEggHalfBlock.EGG_SHAPE, texture);
    }
}
