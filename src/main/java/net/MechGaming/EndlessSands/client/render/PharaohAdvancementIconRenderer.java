package net.MechGaming.EndlessSands.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.entity.client.ModModelLayers;
import net.MechGaming.EndlessSands.entity.client.PharaohModel;
import net.MechGaming.EndlessSands.entity.custom.PharaohEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class PharaohAdvancementIconRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(EndlessSands.MOD_ID, "textures/entity/pharaoh.png");

    private PharaohModel<PharaohEntity> model;

    public PharaohAdvancementIconRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
                             MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (this.model == null) {
            this.model = new PharaohModel<>(
                    Minecraft.getInstance().getEntityModels().bakeLayer(ModModelLayers.PHARAOH_LAYER)
            );
        }

        poseStack.pushPose();
        poseStack.translate(0.5F, 0.7F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(205.0F));
        poseStack.scale(-0.38F, -0.38F, 0.38F);

        VertexConsumer vertices = buffer.getBuffer(this.model.renderType(TEXTURE));
        this.model.renderToBuffer(
                poseStack,
                vertices,
                LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,
                1.0F,
                1.0F,
                1.0F,
                1.0F
        );
        poseStack.popPose();
    }
}
