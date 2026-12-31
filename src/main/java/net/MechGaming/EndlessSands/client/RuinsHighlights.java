package net.MechGaming.EndlessSands.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.entity.LinedStairBlockEntity;
import net.MechGaming.EndlessSands.entity.custom.BlueprintEntity;
import net.MechGaming.EndlessSands.item.ModItems;
import net.MechGaming.EndlessSands.network.packet.RuinsHighlightsS2CPacket.Requirement;
import net.MechGaming.EndlessSands.util.LinedStairData;
import net.MechGaming.EndlessSands.worldgen.BattlegroundRuinsEditor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID, value = Dist.CLIENT)
public final class RuinsHighlights {
    private static final MultiBufferSource.BufferSource HIGHLIGHTS =
            MultiBufferSource.immediate(new BufferBuilder(256));
    private static List<BlockPos> openings = List.of();
    private static List<Requirement> slots = List.of();

    private RuinsHighlights() { }

    public static void update(List<BlockPos> openings, List<Requirement> slots) {
        RuinsHighlights.openings = List.copyOf(openings);
        RuinsHighlights.slots = List.copyOf(slots);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) update(List.of(), List.of());
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null) return;

        var player = minecraft.player;
        boolean showExcludedStairs = BattlegroundRuinsEditor.isEditorWorld(minecraft.getSingleplayerServer())
                && player != null && (player.getMainHandItem().is(ModItems.UN_BLUEPRINT_TOOL.get())
                || player.getOffhandItem().is(ModItems.UN_BLUEPRINT_TOOL.get()));
        if (openings.isEmpty() && slots.isEmpty() && !showExcludedStairs) return;

        // Recheck the local block state each frame, including predicted block breaks.
        var red = new ArrayList<BlockPos>();
        var yellow = new ArrayList<BlockPos>();
        for (BlockPos pos : openings) {
            if (visible(event, level, pos) && !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                red.add(pos);
            }
        }
        for (Requirement slot : slots) {
            BlockPos pos = slot.pos();
            if (!visible(event, level, pos)) continue;
            var state = level.getBlockState(pos);
            if (!BlueprintEntity.isOpenSlot(state)
                    && !BlueprintEntity.matchesRequiredState(state, slot.state(), slot.properties())) yellow.add(pos);
        }
        if (showExcludedStairs) {
            addExcludedStairs(event, level, minecraft.options.getEffectiveRenderDistance(), yellow);
        }
        if (red.isEmpty() && yellow.isEmpty()) return;
        drawPass(event, RenderType.debugFilledBox(), true, red, yellow);
        drawPass(event, RenderType.lines(), false, red, yellow);
    }

    private static void addExcludedStairs(RenderLevelStageEvent event, Level level, int renderDistance,
                                          List<BlockPos> yellow) {
        var center = new ChunkPos(event.getCamera().getBlockPosition());
        for (int z = center.z - renderDistance; z <= center.z + renderDistance; z++) {
            for (int x = center.x - renderDistance; x <= center.x + renderDistance; x++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var blockEntity : chunk.getBlockEntities().values()) {
                    if (blockEntity instanceof LinedStairBlockEntity stair
                            && stair.getPersistentData().getBoolean(LinedStairData.NO_BLUEPRINT_TAG)
                            && visible(event, level, stair.getBlockPos())) {
                        yellow.add(stair.getBlockPos());
                    }
                }
            }
        }
    }

    private static boolean visible(RenderLevelStageEvent event, Level level, BlockPos pos) {
        return level.hasChunkAt(pos) && event.getFrustum().isVisible(new AABB(pos).inflate(0.004D));
    }

    private static void drawPass(RenderLevelStageEvent event, RenderType type, boolean filled,
                                 List<BlockPos> red, List<BlockPos> yellow) {
        var vertices = HIGHLIGHTS.getBuffer(type);
        draw(event, vertices, red, 0.15F, 0.15F, filled);
        draw(event, vertices, yellow, 0.9F, 0.1F, filled);
        HIGHLIGHTS.endBatch(type);
    }

    private static void draw(RenderLevelStageEvent event, VertexConsumer vertices, List<BlockPos> positions,
                             float green, float blue, boolean filled) {
        var camera = event.getCamera().getPosition();
        for (BlockPos pos : positions) {
            AABB bounds = new AABB(pos).inflate(filled ? 0.003D : 0.004D);
            AABB box = bounds.move(-camera.x, -camera.y, -camera.z);
            if (filled) {
                LevelRenderer.addChainedFilledBoxVertices(event.getPoseStack(), vertices,
                        box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, 1.0F, green, blue, 0.32F);
            } else {
                LevelRenderer.renderLineBox(event.getPoseStack(), vertices, box, 1.0F, green, blue, 1.0F);
            }
        }
    }
}
