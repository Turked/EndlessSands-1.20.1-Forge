package net.MechGaming.EndlessSands.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.io.IOException;

/** Applies storm and quicksand visibility to the finished world image, including shader-pack rendering. */
@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID, value = Dist.CLIENT)
public final class CursedSandstormFogRenderer {
    private static ShaderInstance shader;
    private static TextureTarget depthCopy;

    private CursedSandstormFogRenderer() { }

    public static void registerShader(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(EndlessSands.MOD_ID, "cursed_sandstorm_fog"),
                DefaultVertexFormat.POSITION_TEX), loaded -> shader = loaded);
    }

    static boolean isReady() {
        return shader != null;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || shader == null) return;
        boolean quicksand = CursedQuicksandClient.hasQuicksandFog(event.getCamera());
        if (!quicksand && !CursedSandstormClient.obscures(event.getCamera())) {
            releaseDepthBuffer();
            return;
        }

        RenderTarget scene = Minecraft.getInstance().getMainRenderTarget();
        if (scene.getDepthTextureId() < 0 || scene.width <= 0 || scene.height <= 0) return;
        prepareDepthCopy(scene);
        // Copy the scene depth so the texture sampled by the shader is not attached to
        // the framebuffer that the fog pass is drawing into.
        depthCopy.copyDepthFrom(scene);
        scene.bindWrite(true);

        shader.setSampler("SceneDepth", depthCopy.getDepthTextureId());
        shader.getUniform("InverseProjection").set(new Matrix4f(event.getProjectionMatrix()).invert());
        shader.getUniform("QuicksandSurfaceMask").set(0);
        shader.getUniform("MinimumFogOpacity").set(quicksand ? CursedQuicksandClient.FOG_MIN_OPACITY : 0F);
        if (quicksand) {
            shader.getUniform("StormColor").set(CursedQuicksandClient.FOG_RED,
                    CursedQuicksandClient.FOG_GREEN, CursedQuicksandClient.FOG_BLUE);
            shader.getUniform("StormRange").set(0F, CursedQuicksandClient.FOG_END);
            setQuicksandSurface(event.getCamera());
        } else {
            shader.getUniform("StormColor").set(CursedSandstormClient.FOG_RED,
                    CursedSandstormClient.FOG_GREEN, CursedSandstormClient.FOG_BLUE);
            shader.getUniform("StormRange").set(CursedSandstormClient.FOG_START, CursedSandstormClient.FOG_END);
        }

        ShaderInstance previousShader = RenderSystem.getShader();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            RenderSystem.setShader(() -> shader);
            BufferBuilder buffer = Tesselator.getInstance().getBuilder();
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            buffer.vertex(-1, -1, 0).uv(0, 0).endVertex();
            buffer.vertex(1, -1, 0).uv(1, 0).endVertex();
            buffer.vertex(1, 1, 0).uv(1, 1).endVertex();
            buffer.vertex(-1, 1, 0).uv(0, 1).endVertex();
            BufferUploader.drawWithShader(buffer.end());
        } finally {
            RenderSystem.setShader(() -> previousShader);
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
        }
    }

    private static void setQuicksandSurface(Camera camera) {
        if (!CursedQuicksandClient.isSubmerged(camera)) return;
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        var eye = camera.getPosition();
        var column = camera.getBlockPosition().immutable();
        var top = column;
        var quicksand = ModBlocks.CURSED_QUICKSAND.get();
        while (top.getY() + 1 - eye.y < CursedQuicksandClient.FOG_END
                && level.getBlockState(top.above()).is(quicksand)) {
            top = top.above();
        }
        float surfaceDepth = (float) (top.getY() + 1 - eye.y);
        if (surfaceDepth <= 0 || surfaceDepth >= CursedQuicksandClient.FOG_END
                || level.getBlockState(top.above()).is(quicksand)) return;

        // Only render the underside of actual exposed quicksand surfaces near the camera.
        int mask = 0;
        for (int dz = -2; dz <= 2; dz++) {
            for (int dx = -2; dx <= 2; dx++) {
                BlockPos pos = top.offset(dx, 0, dz);
                if (level.getBlockState(pos).is(quicksand) && level.getBlockState(pos.above()).isAir()) {
                    mask |= 1 << ((dz + 2) * 5 + dx + 2);
                }
            }
        }
        if (mask == 0) return;

        var left = camera.getLeftVector();
        var up = camera.getUpVector();
        var forward = camera.getLookVector();
        shader.getUniform("CameraToWorld").set(new Matrix4f(
                -left.x, -left.y, -left.z, 0,
                up.x, up.y, up.z, 0,
                -forward.x, -forward.y, -forward.z, 0,
                0, 0, 0, 1));
        shader.getUniform("QuicksandSurfaceDepth").set(surfaceDepth);
        shader.getUniform("QuicksandCameraOffset").set((float) (eye.x - column.getX()),
                (float) (eye.z - column.getZ()));
        shader.getUniform("QuicksandSurfaceMask").set(mask);
        shader.setSampler("SandTexture", minecraft.getTextureManager().getTexture(CursedQuicksandClient.SAND).getId());
    }

    private static void prepareDepthCopy(RenderTarget scene) {
        if (depthCopy == null || depthCopy.isStencilEnabled() != scene.isStencilEnabled()) {
            if (depthCopy != null) depthCopy.destroyBuffers();
            depthCopy = new TextureTarget(scene.width, scene.height, true, Minecraft.ON_OSX);
            if (scene.isStencilEnabled()) depthCopy.enableStencil();
        } else if (depthCopy.width != scene.width || depthCopy.height != scene.height) {
            depthCopy.resize(scene.width, scene.height, Minecraft.ON_OSX);
        }
    }

    static void releaseDepthBuffer() {
        if (depthCopy == null) return;
        RenderTarget old = depthCopy;
        depthCopy = null;
        if (RenderSystem.isOnRenderThread()) old.destroyBuffers();
        else RenderSystem.recordRenderCall(old::destroyBuffers);
    }
}
