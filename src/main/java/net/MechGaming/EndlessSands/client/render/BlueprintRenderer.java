package net.MechGaming.EndlessSands.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.MechGaming.EndlessSands.entity.custom.BlueprintEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.model.data.ModelData;

import java.util.List;

/** Projects any baked block model without placing its geometry in the world. */
public class BlueprintRenderer extends EntityRenderer<BlueprintEntity> {
    private static final float[] BRIGHTNESS = {1.0F, 1.0F, 1.0F, 1.0F};
    private static final int[] LIGHT = {
            LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT,
            LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT
    };
    private final BlockRenderDispatcher blockRenderer;

    public BlueprintRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blockRenderer = context.getBlockRenderDispatcher();
        this.shadowRadius = 0.0F;
        this.shadowStrength = 0.0F;
    }

    @Override
    public void render(
            BlueprintEntity blueprint,
            float yaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight
    ) {
        BlockState state = blueprint.getProjectedState();
        if (state.getRenderShape() != RenderShape.MODEL) {
            return;
        }

        BlockPos pos = blueprint.blockPosition();
        BakedModel model = this.blockRenderer.getBlockModel(state);
        ModelData modelData = model.getModelData(blueprint.level(), pos, state, ModelData.EMPTY);
        RandomSource random = RandomSource.create();
        long seed = state.getSeed(pos);
        VertexConsumer surface = buffers.getBuffer(
                RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS, false));

        poseStack.pushPose();
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        Vec3 offset = state.getOffset(blueprint.level(), pos);
        poseStack.translate(offset.x, offset.y, offset.z);

        // Null selects every layer's quads, including multipart and Forge models.
        for (Direction direction : Direction.values()) {
            random.setSeed(seed);
            renderQuads(surface, poseStack.last(),
                    model.getQuads(state, direction, random, modelData, null));
        }
        random.setSeed(seed);
        renderQuads(surface, poseStack.last(),
                model.getQuads(state, null, random, modelData, null));

        VertexConsumer edges = buffers.getBuffer(RenderType.lines());
        PoseStack.Pose pose = poseStack.last();
        state.getShape(blueprint.level(), pos).forAllEdges((x0, y0, z0, x1, y1, z1) -> {
            float dx = (float) (x1 - x0);
            float dy = (float) (y1 - y0);
            float dz = (float) (z1 - z0);
            float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (length > 0.0F) {
                edges.vertex(pose.pose(), (float) x0, (float) y0, (float) z0)
                        .color(0.35F, 0.95F, 1.0F, 0.55F)
                        .normal(pose.normal(), dx / length, dy / length, dz / length)
                        .endVertex();
                edges.vertex(pose.pose(), (float) x1, (float) y1, (float) z1)
                        .color(0.35F, 0.95F, 1.0F, 0.55F)
                        .normal(pose.normal(), dx / length, dy / length, dz / length)
                        .endVertex();
            }
        });
        poseStack.popPose();
    }

    private static void renderQuads(
            VertexConsumer surface,
            PoseStack.Pose pose,
            List<BakedQuad> quads
    ) {
        for (BakedQuad quad : quads) {
            surface.putBulkData(pose, quad, BRIGHTNESS, 0.15F, 0.85F, 1.0F, 0.25F,
                    LIGHT, OverlayTexture.NO_OVERLAY, false);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(BlueprintEntity blueprint) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
