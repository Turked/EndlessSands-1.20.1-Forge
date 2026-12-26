package net.MechGaming.EndlessSands.worldgen;

import net.MechGaming.EndlessSands.worldgen.structure.BattlegroundRuinsStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/** One persistent, shared encounter per world; generation workers only read its immutable plan. */
public final class BattlegroundJourneyData extends SavedData {
    private static final String DATA_NAME = "endlesssands_battleground_journey";
    private static final Map<ServerLevel, BattlegroundJourneyData> ACTIVE =
            Collections.synchronizedMap(new WeakHashMap<>());
    private boolean dragonDefeated;
    @Nullable private volatile Plan plan;

    public static BattlegroundJourneyData get(ServerLevel level) {
        BattlegroundJourneyData data = level.getDataStorage().computeIfAbsent(
                BattlegroundJourneyData::load, BattlegroundJourneyData::new, DATA_NAME);
        ACTIVE.put(level, data);
        return data;
    }

    @Nullable
    public static Plan currentPlan(ServerLevel level) {
        BattlegroundJourneyData data = ACTIVE.get(level);
        return data == null ? null : data.plan;
    }

    public static void unload(ServerLevel level) {
        ACTIVE.remove(level);
    }

    public boolean isUnlocked() {
        return dragonDefeated;
    }

    public void unlock() {
        if (!dragonDefeated) {
            dragonDefeated = true;
            setDirty();
        }
    }

    public boolean reserve(Plan candidate) {
        if (!dragonDefeated || plan != null) return false;
        plan = candidate;
        setDirty();
        return true;
    }

    public static BattlegroundJourneyData load(CompoundTag tag) {
        BattlegroundJourneyData data = new BattlegroundJourneyData();
        data.dragonDefeated = tag.getBoolean("DragonDefeated");
        if (tag.contains("Plan", CompoundTag.TAG_COMPOUND)) {
            CompoundTag saved = tag.getCompound("Plan");
            Direction direction = Direction.byName(saved.getString("Direction"));
            if (direction != null && direction.getAxis().isHorizontal()) {
                data.plan = new Plan(saved.getInt("X"), saved.getInt("Z"), saved.getInt("FloorY"),
                        direction, saved.getBoolean("TargetBadlands"));
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("DragonDefeated", dragonDefeated);
        Plan current = plan;
        if (current != null) {
            CompoundTag saved = new CompoundTag();
            saved.putInt("X", current.centerX());
            saved.putInt("Z", current.centerZ());
            saved.putInt("FloorY", current.floorY());
            saved.putString("Direction", current.targetDirection().getName());
            saved.putBoolean("TargetBadlands", current.targetBadlands());
            tag.put("Plan", saved);
        }
        return tag;
    }

    public record Plan(int centerX, int centerZ, int floorY, Direction targetDirection,
                       boolean targetBadlands) {
        public Plan {
            if (!targetDirection.getAxis().isHorizontal()) {
                throw new IllegalArgumentException("A biome frontier must be horizontal");
            }
        }

        public Rotation rotation() {
            Direction redSide = targetBadlands ? targetDirection : targetDirection.getOpposite();
            return switch (redSide) {
                case EAST -> Rotation.CLOCKWISE_90;
                case SOUTH -> Rotation.CLOCKWISE_180;
                case WEST -> Rotation.COUNTERCLOCKWISE_90;
                default -> Rotation.NONE;
            };
        }

        public BlockPos templateOrigin() {
            BlockPos anchor = StructureTemplate.transform(BattlegroundRuinsStructure.PORTAL_CENTER,
                    Mirror.NONE, rotation(), BlockPos.ZERO);
            return new BlockPos(centerX, floorY, centerZ).subtract(anchor);
        }

        public BoundingBox structureBounds() {
            boolean sideways = rotation() == Rotation.CLOCKWISE_90 || rotation() == Rotation.COUNTERCLOCKWISE_90;
            int halfX = sideways ? 43 : 46;
            int halfZ = sideways ? 46 : 43;
            return new BoundingBox(centerX - halfX, floorY - 5, centerZ - halfZ,
                    centerX + halfX, floorY + 42, centerZ + halfZ);
        }

        public ChunkPos startChunk() {
            return new ChunkPos(new BlockPos(centerX, floorY, centerZ));
        }

        public boolean containsBiomeColumn(int blockX, int blockZ) {
            return Math.abs((long) blockX - centerX) <= 160L
                    && Math.abs((long) blockZ - centerZ) <= 160L;
        }

        public ResourceKey<Biome> biomeAt(int blockX, int blockZ) {
            long distance = ((long) blockX - centerX) * targetDirection.getStepX()
                    + ((long) blockZ - centerZ) * targetDirection.getStepZ();
            boolean badlands = distance >= 0 ? targetBadlands : !targetBadlands;
            return badlands ? Biomes.BADLANDS : Biomes.DESERT;
        }
    }
}
