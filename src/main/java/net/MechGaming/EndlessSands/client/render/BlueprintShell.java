package net.MechGaming.EndlessSands.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.MechGaming.EndlessSands.mixin.VoxelShapeAccessor;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Renders the boundary of a union of voxels, so adjacent tiers never contribute internal faces. */
final class BlueprintShell {
    private static final RenderType SURFACE = RenderType.entityTranslucentCull(TextureAtlas.LOCATION_BLOCKS);
    private static final Map<VoxelShape, List<Face>> SHELLS = new WeakHashMap<>();

    private BlueprintShell() { }

    static void render(VoxelShape shape, TextureAtlasSprite texture, PoseStack poses, MultiBufferSource buffers) {
        poses.pushPose();
        poses.translate(0.5, 0.5, 0.5);
        poses.scale(0.998F, 0.998F, 0.998F);
        poses.translate(-0.5, -0.5, -0.5);
        var pose = poses.last();
        var surface = buffers.getBuffer(SURFACE);
        for (Face face : SHELLS.computeIfAbsent(shape, BlueprintShell::build)) {
            for (Vec3 point : face.vertices) vertex(surface, pose, texture, point, face.normal);
        }
        var outline = buffers.getBuffer(RenderType.lines());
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
                .color(64, normal == Direction.UP ? 205 : 169, 255, 94)
                .uv(texture.getU(Mth.clamp(u, 0, 1) * 16), texture.getV(Mth.clamp(v, 0, 1) * 16))
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(), normal.getStepX(), normal.getStepY(), normal.getStepZ())
                .endVertex();
    }

    private static void lineVertex(VertexConsumer outline, PoseStack.Pose pose, double x, double y, double z, Vec3 normal) {
        outline.vertex(pose.pose(), (float) x, (float) y, (float) z).color(0.35F, 0.88F, 1F, 0.72F)
                .normal(pose.normal(), (float) normal.x, (float) normal.y, (float) normal.z).endVertex();
    }

    private record Face(Direction normal, List<Vec3> vertices) { }
}
