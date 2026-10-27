package net.MechGaming.EndlessSands.worldgen;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.entity.LinedStairBlockEntity;
import net.MechGaming.EndlessSands.entity.custom.BlueprintEntity;
import net.MechGaming.EndlessSands.worldgen.structure.BattlegroundRuinsStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Upgrades only the old template's marked placeholders in already-generated journey ruins. */
@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID)
public final class BattlegroundBlueprints {
    private static final String UPGRADED = EndlessSands.MOD_ID + "_channel_blueprints_v1";
    private static final Map<ServerLevel, List<Guide>> GUIDES = new WeakHashMap<>();

    private BattlegroundBlueprints() { }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.tickCount % 20 != 0
                || !(event.player.level() instanceof ServerLevel level)) return;
        var plan = BattlegroundJourneyData.currentPlan(level);
        if (plan == null) return;
        var chunks = new HashSet<ChunkPos>();
        for (Guide guide : guides(level)) {
            chunks.add(new ChunkPos(worldPos(guide, plan.templateOrigin(), plan.rotation())));
        }
        for (ChunkPos chunk : chunks) {
            // Never load terrain to upgrade it, and wait until the chunk's entities are active.
            if (level.isPositionEntityTicking(chunk.getWorldPosition())) {
                upgradeChunk(level, plan.templateOrigin(), plan.rotation(), chunk);
            }
        }
    }

    public static void upgradeChunk(ServerLevel level, BlockPos origin, Rotation rotation, ChunkPos chunkPos) {
        if (!level.hasChunk(chunkPos.x, chunkPos.z)) return;
        var upgraded = level.getDataStorage().computeIfAbsent(UpgradeData::load, UpgradeData::new, UPGRADED);
        if (upgraded.chunks.contains(chunkPos.toLong())) return;
        for (Guide guide : guides(level)) {
            BlockPos pos = worldPos(guide, origin, rotation);
            if (!new ChunkPos(pos).equals(chunkPos)) continue;
            BlockState state = level.getBlockState(pos);
            BlockState legacy = guide.legacy.rotate(rotation);
            boolean placeholder = state.is(legacy.getBlock())
                    && state.getValue(StairBlock.FACING) == legacy.getValue(StairBlock.FACING)
                    && state.getValue(StairBlock.HALF) == legacy.getValue(StairBlock.HALF)
                    // Shape is derived from neighboring stairs; removing a guide in the next
                    // chunk can already have changed it before this chunk is upgraded.
                    && level.getBlockEntity(pos) instanceof LinedStairBlockEntity stairs
                    && stairs.getOriginalStairId().toString().equals(guide.originalStair);
            if (placeholder) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            if ((placeholder || state.isAir()) && level.getEntitiesOfClass(BlueprintEntity.class,
                    new AABB(pos), entity -> entity.blockPosition().equals(pos)).isEmpty()) {
                EntityType.create(guide.nbt.copy(), level).ifPresent(entity -> {
                    float yaw = entity.rotate(rotation);
                    entity.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, yaw, entity.getXRot());
                    level.addFreshEntity(entity);
                });
            }
        }
        // Once per affected chunk. Repaired channels are never removed on a later visit.
        upgraded.chunks.add(chunkPos.toLong());
        upgraded.setDirty();
    }

    private static BlockPos worldPos(Guide guide, BlockPos origin, Rotation rotation) {
        return StructureTemplate.transform(guide.pos, Mirror.NONE, rotation, BlockPos.ZERO).offset(origin);
    }

    private static List<Guide> guides(ServerLevel level) {
        return GUIDES.computeIfAbsent(level, ignored -> {
            var template = level.getStructureManager().getOrCreate(BattlegroundRuinsStructure.TEMPLATE);
            // Read the sparse entity metadata once. No duplicate coordinate list can drift from the NBT.
            CompoundTag saved = template.save(new CompoundTag());
            var result = new ArrayList<Guide>();
            for (Tag entry : saved.getList("entities", Tag.TAG_COMPOUND)) {
                CompoundTag entity = (CompoundTag) entry;
                CompoundTag nbt = entity.getCompound("nbt");
                if (!nbt.getString("id").equals(EndlessSands.MOD_ID + ":blueprint")
                        || !nbt.contains("LegacyBlockState", Tag.TAG_COMPOUND)) continue;
                var coordinates = entity.getList("blockPos", Tag.TAG_INT);
                result.add(new Guide(new BlockPos(coordinates.getInt(0), coordinates.getInt(1),
                        coordinates.getInt(2)), nbt.copy(),
                        NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),
                                nbt.getCompound("LegacyBlockState")), nbt.getString("LegacyOriginalStair")));
            }
            return List.copyOf(result);
        });
    }

    private record Guide(BlockPos pos, CompoundTag nbt, BlockState legacy, String originalStair) { }

    private static final class UpgradeData extends SavedData {
        private final HashSet<Long> chunks = new HashSet<>();

        private static UpgradeData load(CompoundTag tag) {
            var data = new UpgradeData();
            for (long chunk : tag.getLongArray("Chunks")) data.chunks.add(chunk);
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            tag.putLongArray("Chunks", this.chunks.stream().mapToLong(Long::longValue).sorted().toArray());
            return tag;
        }
    }
}
