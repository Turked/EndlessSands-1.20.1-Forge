package net.MechGaming.EndlessSands.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.custom.ZenioniteBeaconBlock;
import net.MechGaming.EndlessSands.block.entity.ZenioniteBeaconBlockEntity;
import net.MechGaming.EndlessSands.client.DragonEggRitualClientState;
import net.minecraft.core.Direction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class ZenioniteBeaconRenderer
        implements BlockEntityRenderer<ZenioniteBeaconBlockEntity> {
    public static final ResourceLocation MODEL_LOCATION = ResourceLocation.fromNamespaceAndPath(
            EndlessSands.MOD_ID, "block/beacon_laser");

    private static final float BLOCKS_PER_TICK = 0.05F;
    private static final float MODEL_HEIGHT = 20.0F / 16.0F;
    private static final int VIEW_DISTANCE = 256;

    private final ModelBlockRenderer modelRenderer;

    public ZenioniteBeaconRenderer(BlockEntityRendererProvider.Context context) {
        modelRenderer = context.getBlockRenderDispatcher().getModelRenderer();
    }

    @Override
    public void render(
            ZenioniteBeaconBlockEntity beacon,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        Level level = beacon.getLevel();
        if (level == null
                || !beacon.getBlockState().getValue(ZenioniteBeaconBlock.BEAM_ACTIVE)) {
            return;
        }

        BakedModel model = Minecraft.getInstance().getModelManager().getModel(MODEL_LOCATION);
        if (model == Minecraft.getInstance().getModelManager().getMissingModel()) {
            return;
        }

        Vec3 start = beacon.getBeamStart();
        Vec3 ritualTarget = DragonEggRitualClientState.chainTarget(level, beacon.getBlockPos(), partialTick);
        Vec3 target = ritualTarget == null ? beacon.getBeamTarget() : ritualTarget;
        Vec3 difference = target.subtract(start);
        double distance = difference.length();
        if (distance < 0.001D) {
            return;
        }

        boolean sideways = beacon.getBlockState().getValue(ZenioniteBeaconBlock.CHAIN_FACING) != Direction.UP;
        double beamLength = sideways && ritualTarget == null
                ? Math.min(distance, Math.max(0, level.getGameTime() - beacon.getChainStartTick() + partialTick) * 0.2D)
                : distance;
        if (beamLength < 0.001D) return;
        Vec3 direction = difference.scale(1.0D / distance);
        Quaternionf rotation = new Quaternionf().rotationTo(
                new Vector3f(0.0F, 1.0F, 0.0F),
                new Vector3f((float) direction.x, (float) direction.y, (float) direction.z)
        );
        float movementOffset = Mth.frac(
                (level.getGameTime() + partialTick) * BLOCKS_PER_TICK);
        VertexConsumer vertices = buffer.getBuffer(Sheets.cutoutBlockSheet());

        poseStack.pushPose();
        poseStack.translate(start.x - beacon.getBlockPos().getX(),
                start.y - beacon.getBlockPos().getY(),
                start.z - beacon.getBlockPos().getZ());
        poseStack.mulPose(rotation);
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        double linkStart = sideways ? 0.0D : movementOffset - 1.0D;
        while (linkStart < beamLength) {
            double visibleStart = Math.max(0.0D, linkStart);
            double visibleEnd = Math.min(beamLength, linkStart + MODEL_HEIGHT);
            boolean finalLink = linkStart + MODEL_HEIGHT >= beamLength;

            poseStack.pushPose();
            poseStack.translate(0.0D, linkStart, 0.0D);
            if (visibleStart == linkStart && visibleEnd == linkStart + MODEL_HEIGHT) {
                modelRenderer.renderModel(poseStack.last(), vertices, null, model, 1, 1, 1,
                        LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            } else {
                float low = (float) (visibleStart - linkStart);
                float high = (float) (visibleEnd - linkStart);
                for (BakedQuad quad : model.getQuads(null, null, RandomSource.create(42))) {
                    BakedQuad visible = clipLinkFace(quad, low, high);
                    if (visible != null) vertices.putBulkData(poseStack.last(), visible, 1, 1, 1,
                            LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                }
            }
            poseStack.popPose();
            if (finalLink) {
                break;
            }
            linkStart += 1.0D;
        }
        poseStack.popPose();
    }

    /** Clip the axis-aligned link quads in model space, keeping the original texture scale. */
    private static BakedQuad clipLinkFace(BakedQuad quad, float low, float high) {
        int[] original = quad.getVertices();
        int stride = DefaultVertexFormat.BLOCK.getIntegerSize();
        float bottom = Float.POSITIVE_INFINITY;
        float top = Float.NEGATIVE_INFINITY;
        for (int index = 0; index < original.length; index += stride) {
            float y = Float.intBitsToFloat(original[index + 1]);
            bottom = Math.min(bottom, y);
            top = Math.max(top, y);
        }
        if (bottom >= low && top <= high) return quad;
        if (top <= low || bottom >= high) return null;

        int[] clipped = original.clone();
        for (int index = 0; index < original.length; index += stride) {
            float y = Float.intBitsToFloat(original[index + 1]);
            float cutY = Mth.clamp(y, low, high);
            if (cutY == y) continue;
            for (int edge = 0; edge < original.length; edge += stride) {
                if (original[edge] != original[index] || original[edge + 2] != original[index + 2]
                        || original[edge + 1] == original[index + 1]) continue;
                float otherY = Float.intBitsToFloat(original[edge + 1]);
                float fraction = (cutY - y) / (otherY - y);
                clipped[index + 1] = Float.floatToRawIntBits(cutY);
                for (int component = 4; component <= 5; component++) {
                    float start = Float.intBitsToFloat(original[index + component]);
                    float end = Float.intBitsToFloat(original[edge + component]);
                    clipped[index + component] = Float.floatToRawIntBits(Mth.lerp(fraction, start, end));
                }
                break;
            }
        }
        return new BakedQuad(clipped, quad.getTintIndex(), quad.getDirection(), quad.getSprite(), quad.isShade(),
                quad.hasAmbientOcclusion());
    }

    @Override
    public boolean shouldRenderOffScreen(ZenioniteBeaconBlockEntity beacon) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public boolean shouldRender(ZenioniteBeaconBlockEntity beacon, Vec3 cameraPos) {
        Vec3 beaconCenter = Vec3.atCenterOf(beacon.getBlockPos())
                .multiply(1.0D, 0.0D, 1.0D);
        Vec3 horizontalCamera = cameraPos.multiply(1.0D, 0.0D, 1.0D);
        return beaconCenter.closerThan(horizontalCamera, VIEW_DISTANCE);
    }
}
