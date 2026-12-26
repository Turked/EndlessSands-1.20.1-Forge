package net.MechGaming.EndlessSands.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.custom.ZenioniteChargerBlock;
import net.MechGaming.EndlessSands.block.entity.ZenioniteChargerBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Block;

public final class ZenioniteChargerRenderer implements BlockEntityRenderer<ZenioniteChargerBlockEntity> {
    private static final ResourceLocation WATER = tank("water_iso");
    private static final ResourceLocation LAVA = tank("lava_iso");
    private static final ResourceLocation ANCIENT_WATER = tank("ancient_ocean_water_iso");
    private static final ResourceLocation STAR_LAVA = tank("star_touched_lava_iso");
    private static final ResourceLocation ANCIENT_WATER_ALT = tank("ancient_ocean_water_iso_alt");
    private static final ResourceLocation STAR_LAVA_ALT = tank("star_touched_lava_iso_alt");

    public ZenioniteChargerRenderer(BlockEntityRendererProvider.Context context) { }

    @Override
    public void render(ZenioniteChargerBlockEntity charger, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int light, int overlay) {
        var level = charger.getLevel();
        var state = charger.getBlockState();
        if (level == null || !(state.getBlock() instanceof ZenioniteChargerBlock block) || block.isCreative()) return;
        int water = state.getValue(ZenioniteChargerBlock.WATER);
        int lava = state.getValue(ZenioniteChargerBlock.LAVA);
        if (charger.isCollectingWater()) water = Math.max(water, 1);
        if (charger.isCollectingLava()) lava = Math.max(lava, 1);
        if (water == 0 && lava == 0) return;

        boolean mystical = state.getValue(ZenioniteChargerBlock.PHARAOH_GATE);
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        var vertices = buffers.getBuffer(Sheets.cutoutBlockSheet());
        var pos = charger.getBlockPos();
        for (Direction face : Direction.Plane.HORIZONTAL) {
            var outside = pos.relative(face);
            if (!Block.shouldRenderFace(state, level, pos, face, outside)) continue;
            boolean swapped = charger.usesSwappedTankTextures(face);
            int faceLight = LevelRenderer.getLightColor(level, outside);
            if (water > 0) {
                var sprite = atlas.apply(mystical ? swapped ? ANCIENT_WATER_ALT : ANCIENT_WATER : WATER);
                renderTank(poses.last(), vertices, face, sprite, water, swapped && !mystical, faceLight, overlay);
            }
            if (lava > 0) {
                var sprite = atlas.apply(mystical ? swapped ? STAR_LAVA_ALT : STAR_LAVA : LAVA);
                renderTank(poses.last(), vertices, face, sprite, lava, swapped && !mystical, faceLight, overlay);
            }
        }
    }

    private static void renderTank(PoseStack.Pose pose, VertexConsumer vertices, Direction face,
                                   TextureAtlasSprite sprite, int level, boolean mirror, int light, int overlay) {
        Direction right = face.getCounterClockWise();
        float x = 0.5F + face.getStepX() * 0.501F;
        float z = 0.5F + face.getStepZ() * 0.501F;
        float dx = right.getStepX() * 0.5F;
        float dz = right.getStepZ() * 0.5F;
        float height = level / 8F;
        float uLeft = mirror ? sprite.getU1() : sprite.getU0();
        float uRight = mirror ? sprite.getU0() : sprite.getU1();
        float topV = sprite.getV(16 - level * 2);
        vertex(pose, vertices, face, x - dx, 0, z - dz, uLeft, sprite.getV1(), light, overlay);
        vertex(pose, vertices, face, x + dx, 0, z + dz, uRight, sprite.getV1(), light, overlay);
        vertex(pose, vertices, face, x + dx, height, z + dz, uRight, topV, light, overlay);
        vertex(pose, vertices, face, x - dx, height, z - dz, uLeft, topV, light, overlay);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer vertices, Direction face,
                               float x, float y, float z, float u, float v, int light, int overlay) {
        vertices.vertex(pose.pose(), x, y, z).color(255, 255, 255, 255).uv(u, v)
                .overlayCoords(overlay).uv2(light).normal(pose.normal(), face.getStepX(), 0, face.getStepZ()).endVertex();
    }

    private static ResourceLocation tank(String id) {
        return ResourceLocation.fromNamespaceAndPath(EndlessSands.MOD_ID, "block/zenionite_charger_side_" + id);
    }
}
