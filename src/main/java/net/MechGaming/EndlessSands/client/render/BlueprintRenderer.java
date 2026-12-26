package net.MechGaming.EndlessSands.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.MechGaming.EndlessSands.block.custom.LinedStairBlock;
import net.MechGaming.EndlessSands.entity.custom.BlueprintEntity;
import net.MechGaming.EndlessSands.util.LinedStairData;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.RenderShape;
import net.minecraftforge.client.model.data.ModelData;

public class BlueprintRenderer extends EntityRenderer<BlueprintEntity> {
    private final BlockRenderDispatcher blockRenderer;

    public BlueprintRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blockRenderer = context.getBlockRenderDispatcher();
        this.shadowRadius = 0.0F;
        this.shadowStrength = 0.0F;
    }

    @Override
    public void render(BlueprintEntity blueprint, float yaw, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int packedLight) {
        var level = blueprint.level();
        var pos = blueprint.blockPosition();
        if (!BlueprintEntity.isOpenSlot(level.getBlockState(pos))) return;

        var projected = blueprint.getProjectedState();
        var state = projected.getBlock() instanceof LinedStairBlock
                ? LinedStairData.toSourceState(projected, blueprint.getOriginalStair()) : projected;
        if (state.getRenderShape() != RenderShape.MODEL) return;

        var model = blockRenderer.getBlockModel(state);
        var data = model.getModelData(level, pos, state, ModelData.EMPTY);
        var offset = state.getOffset(level, pos);
        poses.pushPose();
        poses.translate(offset.x - 0.5, offset.y, offset.z - 0.5);
        BlueprintShell.render(state.getShape(level, pos), model.getParticleIcon(data), poses, buffers);
        poses.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(BlueprintEntity blueprint) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
