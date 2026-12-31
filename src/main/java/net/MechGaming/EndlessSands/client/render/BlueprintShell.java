package net.MechGaming.EndlessSands.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.mixin.VoxelShapeAccessor;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.mojang.math.Axis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.WeakHashMap;

/** Renders the boundary of a union of voxels after opaque and translucent world geometry. */
@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID, value = Dist.CLIENT)
public final class BlueprintShell {
    private static final Map<VoxelShape, List<Face>> SHELLS = new WeakHashMap<>();
    private static final Map<BlockPos, PendingShell> PENDING = new HashMap<>();
    private static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediate(new BufferBuilder(256));
    private static Matrix4f worldView;
    private static Matrix3f worldNormal;

    private BlueprintShell() { }

    static void queue(BlockPos pos, Vec3 offset, VoxelShape shape, TextureAtlasSprite texture) {
        PENDING.put(pos.immutable(), new PendingShell(offset, shape, texture));
    }

    @SubscribeEvent
    public static void renderQueued(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES && !PENDING.isEmpty()) {
            // AFTER_LEVEL exposes the projection stack instead of the world-view stack.
            worldView = new Matrix4f(event.getPoseStack().last().pose());
            worldNormal = new Matrix3f(event.getPoseStack().last().normal());
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        if (PENDING.isEmpty()) {
            worldView = null;
            worldNormal = null;
            return;
        }
        var camera = event.getCamera().getPosition();
        var poses = new PoseStack();
        if (worldView != null) {
            poses.last().pose().set(worldView);
            poses.last().normal().set(worldNormal);
        } else {
            poses.mulPose(Axis.XP.rotationDegrees(event.getCamera().getXRot()));
            poses.mulPose(Axis.YP.rotationDegrees(event.getCamera().getYRot() + 180F));
        }
        worldView = null;
        worldNormal = null;
        var shells = new ArrayList<>(PENDING.entrySet());
        PENDING.clear();
        shells.sort(Comparator.comparingDouble((Map.Entry<BlockPos, PendingShell> entry) ->
                Vec3.atCenterOf(entry.getKey()).distanceToSqr(camera)).reversed());
        var previousProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        var sorting = RenderSystem.getVertexSorting();
        var modelView = RenderSystem.getModelViewStack();
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
        RenderSystem.setProjectionMatrix(event.getProjectionMatrix(), sorting);
        modelView.pushPose();
        modelView.setIdentity();
        RenderSystem.applyModelViewMatrix();
        try {
            for (var entry : shells) {
                var pos = entry.getKey();
                var shell = entry.getValue();
                if (!event.getFrustum().isVisible(new AABB(pos).inflate(0.01))) continue;
                poses.pushPose();
                poses.translate(pos.getX() - camera.x + shell.offset.x,
                        pos.getY() - camera.y + shell.offset.y, pos.getZ() - camera.z + shell.offset.z);
                render(shell.shape, shell.texture, poses);
                poses.popPose();
            }
            BUFFERS.endBatch();
        } finally {
            modelView.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(previousProjection, sorting);
        }
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) PENDING.clear();
    }

    private static void render(VoxelShape shape, TextureAtlasSprite texture, PoseStack poses) {
        poses.pushPose();
        poses.translate(0.5, 0.5, 0.5);
        poses.scale(0.998F, 0.998F, 0.998F);
        poses.translate(-0.5, -0.5, -0.5);
        var pose = poses.last();
        var surface = BUFFERS.getBuffer(Types.SURFACE);
        for (Face face : SHELLS.computeIfAbsent(shape, BlueprintShell::build)) {
            for (Vec3 point : face.vertices) vertex(surface, pose, texture, point, face.normal);
        }
        var outline = BUFFERS.getBuffer(Types.OUTLINE);
        shape.forAllEdges((x, y, z, nx, ny, nz) -> {
            Vec3 normal = new Vec3(nx - x, ny - y, nz - z).normalize();
            lineVertex(outline, pose, x, y, z, normal);
            lineVertex(outline, pose, nx, ny, nz, normal);
        });
        poses.popPose();
    }

    private static List<Face> build(VoxelShape shape) {
        var coordinates = (VoxelShapeAccessor) shape;
        var result = new ArrayList<Face>();
        coordinates.endlessSands$voxels().forAllFaces((normal, x, y, z) -> {
            double x0 = coordinates.endlessSands$coordinate(Direction.Axis.X, x);
            double y0 = coordinates.endlessSands$coordinate(Direction.Axis.Y, y);
            double z0 = coordinates.endlessSands$coordinate(Direction.Axis.Z, z);
            double x1 = coordinates.endlessSands$coordinate(Direction.Axis.X, x + 1);
            double y1 = coordinates.endlessSands$coordinate(Direction.Axis.Y, y + 1);
            double z1 = coordinates.endlessSands$coordinate(Direction.Axis.Z, z + 1);
            List<Vec3> vertices = switch (normal) {
                case NORTH -> List.of(new Vec3(x1, y0, z0), new Vec3(x0, y0, z0), new Vec3(x0, y1, z0), new Vec3(x1, y1, z0));
                case SOUTH -> List.of(new Vec3(x0, y0, z1), new Vec3(x1, y0, z1), new Vec3(x1, y1, z1), new Vec3(x0, y1, z1));
                case EAST -> List.of(new Vec3(x1, y0, z1), new Vec3(x1, y0, z0), new Vec3(x1, y1, z0), new Vec3(x1, y1, z1));
                case WEST -> List.of(new Vec3(x0, y0, z0), new Vec3(x0, y0, z1), new Vec3(x0, y1, z1), new Vec3(x0, y1, z0));
                case UP -> List.of(new Vec3(x0, y1, z1), new Vec3(x1, y1, z1), new Vec3(x1, y1, z0), new Vec3(x0, y1, z0));
                case DOWN -> List.of(new Vec3(x0, y0, z0), new Vec3(x1, y0, z0), new Vec3(x1, y0, z1), new Vec3(x0, y0, z1));
            };
            result.add(new Face(normal, vertices));
        });
        return result;
    }

    private static void vertex(VertexConsumer surface, PoseStack.Pose pose, TextureAtlasSprite texture,
                               Vec3 point, Direction normal) {
        double u = switch (normal) {
            case NORTH -> 1 - point.x;
            case EAST -> 1 - point.z;
            case WEST -> point.z;
            default -> point.x;
        };
        double v = normal.getAxis() == Direction.Axis.Y ? point.z : 1 - point.y;
        surface.vertex(pose.pose(), (float) point.x, (float) point.y, (float) point.z)
                .uv(texture.getU(Mth.clamp(u, 0, 1) * 16), texture.getV(Mth.clamp(v, 0, 1) * 16))
                .color(64, normal == Direction.UP ? 205 : 169, 255, 94)
                .endVertex();
    }

    private static void lineVertex(VertexConsumer outline, PoseStack.Pose pose, double x, double y, double z, Vec3 normal) {
        outline.vertex(pose.pose(), (float) x, (float) y, (float) z).color(0.35F, 0.88F, 1F, 0.72F)
                .normal(pose.normal(), (float) normal.x, (float) normal.y, (float) normal.z).endVertex();
    }

    private record Face(Direction normal, List<Vec3> vertices) { }
    private record PendingShell(Vec3 offset, VoxelShape shape, TextureAtlasSprite texture) { }

    private abstract static class Types extends RenderType {
        // World translucency has already been composited. Surface depth now hides the rear
        // outline edges without preventing water or portal pixels from being rendered.
        private static final RenderType SURFACE = create("endlesssands_blueprint_surface",
                DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 256, false, false,
                CompositeState.builder().setShaderState(new ShaderStateShard(GameRenderer::getPositionTexColorShader))
                        .setTextureState(new TextureStateShard(TextureAtlas.LOCATION_BLOCKS, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setDepthTestState(LEQUAL_DEPTH_TEST)
                        .setCullState(CULL).setWriteMaskState(COLOR_DEPTH_WRITE).setOutputState(MAIN_TARGET)
                        .createCompositeState(false));
        private static final RenderType OUTLINE = create("endlesssands_blueprint_outline",
                DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES, 256, false, false,
                CompositeState.builder().setShaderState(RENDERTYPE_LINES_SHADER)
                        .setLineState(new LineStateShard(OptionalDouble.empty())).setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setDepthTestState(LEQUAL_DEPTH_TEST).setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE)
                        .setLayeringState(VIEW_OFFSET_Z_LAYERING).setOutputState(MAIN_TARGET).createCompositeState(false));

        private Types() {
            super("endlesssands_blueprint", DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS,
                    256, false, false, () -> { }, () -> { });
        }
    }
}
