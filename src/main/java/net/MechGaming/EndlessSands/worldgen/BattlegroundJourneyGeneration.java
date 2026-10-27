package net.MechGaming.EndlessSands.worldgen;

import net.MechGaming.EndlessSands.worldgen.structure.BattlegroundRuinsStructure;
import net.MechGaming.EndlessSands.worldgen.structure.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;

import java.util.List;

/** Applies a reserved journey site while its chunks are first being generated. */
public final class BattlegroundJourneyGeneration {
    private BattlegroundJourneyGeneration() {
    }

    public static void finishStage(ServerLevel level, ChunkStatus status, ChunkAccess chunk,
                                   BattlegroundJourneyData.Plan plan) {
        // Never edit a loaded level chunk or a chunk being upgraded from an older world.
        if (!isNewChunk(chunk)) {
            return;
        }
        if (status == ChunkStatus.STRUCTURE_STARTS) {
            addStructureStart(level, chunk, plan);
        } else if (status == ChunkStatus.BIOMES) {
            applyBiomes(level, chunk, plan);
        }
    }

    public static void finishFeatures(ServerLevel level, ChunkGenerator generator, ChunkAccess chunk,
                                       List<ChunkAccess> neighbors, BattlegroundJourneyData.Plan plan) {
        // Vanilla already placed the registered start when ordinary structures are enabled.
        // This quest remains guaranteed in worlds that disable random structure generation.
        if (!isNewChunk(chunk) || level.structureManager().shouldGenerateStructures()) {
            return;
        }
        ChunkPos pos = chunk.getPos();
        if (!plan.structureBounds().intersects(pos.getMinBlockX(), pos.getMinBlockZ(),
                pos.getMaxBlockX(), pos.getMaxBlockZ())) {
            return;
        }

        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Structure structure = registry.getOrThrow(ModStructures.BATTLEGROUND_RUINS);
        var region = new WorldGenRegion(level, neighbors, ChunkStatus.FEATURES, 1);
        var structures = level.structureManager().forWorldGenRegion(region);
        var starts = structures.startsForStructure(SectionPos.bottomOf(chunk), structure);
        if (starts.isEmpty()) {
            return;
        }

        // Match vanilla's per-structure decoration seed and writable chunk boundary.
        int index = 0;
        for (Structure entry : registry) {
            if (entry.step() == structure.step()) {
                if (entry == structure) break;
                ++index;
            }
        }
        WorldgenRandom random = new WorldgenRandom(new XoroshiroRandomSource(0L));
        long decorationSeed = random.setDecorationSeed(level.getSeed(), pos.getMinBlockX(), pos.getMinBlockZ());
        random.setFeatureSeed(decorationSeed, index, structure.step().ordinal());
        BoundingBox writable = new BoundingBox(pos.getMinBlockX(), chunk.getMinBuildHeight() + 1,
                pos.getMinBlockZ(), pos.getMaxBlockX(), chunk.getMaxBuildHeight() - 1, pos.getMaxBlockZ());
        region.setCurrentlyGenerating(() -> ModStructures.BATTLEGROUND_RUINS.location().toString());
        try {
            for (StructureStart start : starts) {
                start.placeInChunk(region, structures, generator, random, writable, pos);
            }
        } finally {
            region.setCurrentlyGenerating(null);
        }
    }

    private static boolean isNewChunk(ChunkAccess chunk) {
        return chunk instanceof ProtoChunk && !(chunk instanceof ImposterProtoChunk) && !chunk.isUpgrading();
    }

    private static void addStructureStart(ServerLevel level, ChunkAccess chunk,
                                          BattlegroundJourneyData.Plan plan) {
        if (!chunk.getPos().equals(plan.startChunk())) {
            return;
        }
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .getOrThrow(ModStructures.BATTLEGROUND_RUINS);
        StructureStart existing = chunk.getStartForStructure(structure);
        if (existing != null && existing.isValid()) {
            return;
        }
        var piece = new BattlegroundRuinsStructure.Piece(level.getStructureManager(),
                plan.templateOrigin(), plan.rotation());
        chunk.setStartForStructure(structure, new StructureStart(structure, chunk.getPos(), 0,
                new PiecesContainer(List.of(piece))));
        // The normal callback happened before this completion hook added the start.
        level.onStructureStartsAvailable(chunk);
    }

    private static void applyBiomes(ServerLevel level, ChunkAccess chunk,
                                    BattlegroundJourneyData.Plan plan) {
        ChunkPos chunkPos = chunk.getPos();
        if (!intersectsBiomePatch(chunkPos, plan)) {
            return;
        }
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        Holder<Biome> desert = biomes.getHolderOrThrow(Biomes.DESERT);
        Holder<Biome> badlands = biomes.getHolderOrThrow(Biomes.BADLANDS);
        // Each section fills a new palette before replacing the old one, so preserving
        // untouched columns here also preserves blending and existing cave biomes.
        chunk.fillBiomesFromNoise((quartX, quartY, quartZ, sampler) -> {
            int blockX = QuartPos.toBlock(quartX);
            int blockZ = QuartPos.toBlock(quartZ);
            if (!plan.containsBiomeColumn(blockX, blockZ)) {
                return chunk.getNoiseBiome(quartX, quartY, quartZ);
            }
            return plan.biomeAt(blockX, blockZ).equals(Biomes.BADLANDS) ? badlands : desert;
        }, level.getChunkSource().randomState().sampler());
        chunk.setUnsaved(true);
    }

    private static boolean intersectsBiomePatch(ChunkPos chunk, BattlegroundJourneyData.Plan plan) {
        for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x += 4) {
            for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z += 4) {
                if (plan.containsBiomeColumn(x, z)) {
                    return true;
                }
            }
        }
        return false;
    }

}
