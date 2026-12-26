package net.MechGaming.EndlessSands.gametest;

import com.mojang.authlib.GameProfile;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.MechGaming.EndlessSands.block.custom.ZenioniteBeaconBlock;
import net.MechGaming.EndlessSands.event.DragonEggSacrificeEvents;
import net.MechGaming.EndlessSands.mixin.BattlegroundChunkMapAccessor;
import net.MechGaming.EndlessSands.worldgen.BattlegroundJourneyData;
import net.MechGaming.EndlessSands.worldgen.BattlegroundJourneyEvents;
import net.MechGaming.EndlessSands.worldgen.BattlegroundJourneyGeneration;
import net.MechGaming.EndlessSands.worldgen.structure.BattlegroundRuinsStructure;
import net.MechGaming.EndlessSands.worldgen.structure.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@GameTestHolder(EndlessSands.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BattlegroundRuinsGameTests {
    private BattlegroundRuinsGameTests() {
    }

    @GameTest(template = "empty", batch = "battlegroundRuins")
    public static void evaporationRecognizesCommandPlacedRuinsWithoutASavedHolder(GameTestHelper helper) {
        var level = helper.getLevel();
        var template = level.getStructureManager().getOrCreate(BattlegroundRuinsStructure.TEMPLATE);
        BlockPos center = helper.absolutePos(new BlockPos(3, 12, 3));
        for (Rotation rotation : Rotation.values()) {
            var settings = new StructurePlaceSettings().setRotation(rotation);
            // The shipped template's portal center is (46,5,43); its holder is runtime-created.
            BlockPos origin = center.subtract(StructureTemplate.transform(new BlockPos(46, 5, 43),
                    Mirror.NONE, rotation, BlockPos.ZERO));
            Map<BlockPos, BlockState> original = new HashMap<>();
            try {
                // Place the actual NBT landmarks, without inventing a saved holder record.
                for (Block landmark : List.of(ModBlocks.ZENIONITE_PORTAL_FRAME.get(),
                        ModBlocks.ZENIONITE_BEACON.get(), ModBlocks.ZENIONITE_CHARGER.get())) {
                    for (var info : template.filterBlocks(origin, settings, landmark)) {
                        original.put(info.pos(), level.getBlockState(info.pos()));
                        level.setBlock(info.pos(), info.state(), Block.UPDATE_CLIENTS);
                    }
                }
                helper.assertTrue(template.getBoundingBox(settings, origin)
                                .equals(DragonEggSacrificeEvents.battlegroundBounds(level, center)),
                        "A command-placed ruin was not recognized for evaporation in rotation " + rotation);
                for (var beacon : template.filterBlocks(origin, settings, ModBlocks.ZENIONITE_BEACON.get())) {
                    level.setBlock(beacon.pos(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                helper.assertTrue(DragonEggSacrificeEvents.battlegroundBounds(level, center) == null,
                        "An unmatched player-built portal received a whole ruin evaporation boundary");
            } finally {
                original.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_CLIENTS));
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "battlegroundRuins")
    public static void structureIsPlaceableWithoutRandomScheduling(GameTestHelper helper) {
        Registry<Structure> structures = helper.getLevel().registryAccess()
                .registryOrThrow(Registries.STRUCTURE);
        helper.assertTrue(structures.containsKey(ModStructures.BATTLEGROUND_RUINS.location()),
                "The /place structure ID was not registered");

        Vec3i size = helper.getLevel().getStructureManager()
                .getOrCreate(BattlegroundRuinsStructure.TEMPLATE).getSize();
        helper.assertTrue(size.getX() > 0 && size.getY() > 0 && size.getZ() > 0,
                "The battleground ruins NBT template was missing or empty");

        Structure battleground = structures.getOrThrow(ModStructures.BATTLEGROUND_RUINS);
        var level = helper.getLevel();
        var generator = level.getChunkSource().getGenerator();
        StructureStart commandStart = battleground.generate(level.registryAccess(), generator,
                generator.getBiomeSource(), level.getChunkSource().randomState(),
                level.getStructureManager(), level.getSeed(),
                new ChunkPos(BlockPos.ZERO), 0, level, biome -> true);
        helper.assertTrue(commandStart.isValid(),
                "The configured structure could not create the start used by /place structure");
        // The courtyard (local Y=5) must be below the low edges, not balanced on a central hill.
        int floorY = commandStart.getPieces().get(0).getBoundingBox().minY() + 5;
        for (int dx : new int[]{-46, 0, 46}) {
            for (int dz : new int[]{-43, 0, 43}) {
                int ground = generator.getBaseHeight(8 + dx, 8 + dz,
                        Heightmap.Types.OCEAN_FLOOR_WG, level, level.getChunkSource().randomState());
                helper.assertTrue(floorY <= ground - 3, "The ruin floor was not buried below its low terrain edges");
            }
        }

        Registry<StructureSet> structureSets = helper.getLevel().registryAccess()
                .registryOrThrow(Registries.STRUCTURE_SET);
        boolean naturallyScheduled = structureSets.stream()
                .flatMap(set -> set.structures().stream())
                .anyMatch(entry -> entry.structure().unwrapKey()
                        .map(ModStructures.BATTLEGROUND_RUINS::equals).orElse(false));
        helper.assertTrue(!naturallyScheduled,
                "Battleground ruins must use its guaranteed journey instead of a random structure set");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "battlegroundRuins")
    public static void journeyRotationsSurviveSavingAndAlignTheSandHalves(GameTestHelper helper) {
        var manager = helper.getLevel().getStructureManager();
        var context = StructurePieceSerializationContext.fromLevel(helper.getLevel());
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            for (boolean targetBadlands : new boolean[]{false, true}) {
                var plan = new BattlegroundJourneyData.Plan(8192, 8192, 72, direction, targetBadlands);
                var piece = new BattlegroundRuinsStructure.Piece(manager, plan.templateOrigin(), plan.rotation());
                CompoundTag saved = piece.createTag(context);
                var restored = new BattlegroundRuinsStructure.Piece(manager, saved);
                helper.assertTrue(restored.getBoundingBox().equals(piece.getBoundingBox())
                                && restored.createTag(context).getString("JourneyRotation")
                                .equals(plan.rotation().name()),
                        "A saved ruin lost its orientation toward the biome frontier");
                helper.assertTrue(piece.getBoundingBox().equals(plan.structureBounds()),
                        "The reserved footprint did not match the rotated template");
                BlockPos redPoint = StructureTemplate.transform(new BlockPos(46, 5, 12),
                        Mirror.NONE, plan.rotation(), BlockPos.ZERO).offset(plan.templateOrigin());
                BlockPos sandPoint = StructureTemplate.transform(new BlockPos(46, 5, 74),
                        Mirror.NONE, plan.rotation(), BlockPos.ZERO).offset(plan.templateOrigin());
                helper.assertTrue(plan.biomeAt(redPoint.getX(), redPoint.getZ()).equals(Biomes.BADLANDS)
                                && plan.biomeAt(sandPoint.getX(), sandPoint.getZ()).equals(Biomes.DESERT),
                        "A template sand half did not match its assigned biome");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "battlegroundRuins")
    public static void journeyUnlockAndReservationSurviveSaving(GameTestHelper helper) {
        var data = new BattlegroundJourneyData();
        var plan = new BattlegroundJourneyData.Plan(8192, -8192, 72, Direction.WEST, false);
        helper.assertTrue(!data.reserve(plan), "A journey was reserved before defeating the dragon");
        data.unlock();
        helper.assertTrue(data.reserve(plan), "An unlocked world could not reserve its first journey");
        helper.assertTrue(!data.reserve(new BattlegroundJourneyData.Plan(0, 0, 64, Direction.NORTH, true)),
                "A second reservation replaced the world's original journey");
        CompoundTag saved = data.save(new CompoundTag());
        var restored = BattlegroundJourneyData.load(saved);
        helper.assertTrue(restored.isUnlocked() && restored.save(new CompoundTag()).equals(saved),
                "Saving lost the dragon unlock or a planned structure coordinate/orientation");
        helper.assertTrue(!restored.reserve(plan), "Reloading allowed the world to reserve a second journey");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "battlegroundRuinsLocate")
    public static void locateFindsReservedRuinsWithoutGeneratingTheirChunks(GameTestHelper helper) {
        var level = helper.getLevel().getServer().overworld();
        var original = BattlegroundJourneyData.get(level);
        String dataName = "endlesssands_battleground_journey";
        try {
            level.getDataStorage().set(dataName, new BattlegroundJourneyData());
            BattlegroundJourneyData.unload(level);
            var data = BattlegroundJourneyData.get(level);
            var generator = level.getChunkSource().getGenerator();
            var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
            var battleground = structures.getHolderOrThrow(ModStructures.BATTLEGROUND_RUINS);
            var unrelated = structures.getHolderOrThrow(BuiltinStructures.END_CITY);
            BlockPos origin = new BlockPos(2_000_000, 72, 2_000_000);
            var requested = HolderSet.direct(battleground);
            helper.assertTrue(generator.findNearestMapStructure(level, requested, origin, 100, false) == null,
                    "Locate invented a battleground before a journey was reserved");

            var plan = new BattlegroundJourneyData.Plan(origin.getX() + 1024, origin.getZ(),
                    72, Direction.EAST, true);
            data.unlock();
            helper.assertTrue(data.reserve(plan), "Could not reserve the locate test journey");
            var chunks = (BattlegroundChunkMapAccessor) level.getChunkSource().chunkMap;
            helper.assertTrue(chunks.endlessSands$updatingChunk(plan.startChunk().toLong()) == null,
                    "The distant locate test chunk was already loaded");
            var located = generator.findNearestMapStructure(level, requested, origin, 100, false);
            helper.assertTrue(located != null && located.getSecond().equals(battleground)
                            && located.getFirst().equals(new BlockPos(plan.centerX(), plan.floorY(), plan.centerZ())),
                    "Native locate could not find the reserved battleground without a random structure set");
            helper.assertTrue(generator.findNearestMapStructure(level, HolderSet.direct(unrelated),
                            origin, 0, false) == null,
                    "Locating an unrelated structure returned the battleground");
            helper.assertTrue(generator.findNearestMapStructure(level, requested, origin, 100, true) == null,
                    "An explorer-map search consumed an ungenerated quest structure");
            helper.assertTrue(chunks.endlessSands$updatingChunk(plan.startChunk().toLong()) == null,
                    "Locating a reserved ruin generated its chunk");
            helper.succeed();
        } finally {
            level.getDataStorage().set(dataName, original);
            BattlegroundJourneyData.unload(level);
            BattlegroundJourneyData.get(level);
            original.setDirty();
        }
    }

    @GameTest(template = "empty", batch = "battlegroundRuinsPlanner", timeoutTicks = 24_000)
    public static void enteringDesertReservesAnUntouchedOppositeBiomeThroughEvents(GameTestHelper helper) {
        var level = helper.getLevel().getServer().overworld();
        var original = BattlegroundJourneyData.get(level);
        String dataName = "endlesssands_battleground_journey";

        class PlannerRun {
            // GameTestServer accelerates ticks while chunk workers still need real
            // CPU/disk time. Bound this asynchronous integration check by both clocks.
            private final long deadlineNanos = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(90);
            private final Map<BlockPos, Holder<Biome>> originalBiomes = new HashMap<>();
            private final Map<ChunkPos, ChunkAccess> generatedChunks = new HashMap<>();
            private ChunkAccess source;
            private boolean biomeChanged;
            private boolean finished;

            private void start() {
                level.getDataStorage().set(dataName, new BattlegroundJourneyData());
                BattlegroundJourneyEvents.onLevelUnload(new LevelEvent.Unload(level));
                BattlegroundJourneyData.get(level).unlock();

                // Only this disposable, distant test chunk changes. Its natural
                // neighbors stay untouched, exercising the fallback as well when
                // the generator has no connected desert here.
                ChunkPos entry = new ChunkPos(65_536, 65_536);
                source = level.getChunk(entry.x, entry.z);
                for (int y = QuartPos.fromBlock(level.getMinBuildHeight());
                     y < QuartPos.fromBlock(level.getMaxBuildHeight()); y++) {
                    for (int z = entry.z * 4; z < entry.z * 4 + 4; z++) {
                        for (int x = entry.x * 4; x < entry.x * 4 + 4; x++) {
                            originalBiomes.put(new BlockPos(x, y, z), source.getNoiseBiome(x, y, z));
                        }
                    }
                }
                var desert = level.registryAccess().registryOrThrow(Registries.BIOME)
                        .getHolderOrThrow(Biomes.DESERT);
                biomeChanged = true;
                source.fillBiomesFromNoise((x, y, z, sampler) -> desert,
                        level.getChunkSource().randomState().sampler());
                var player = FakePlayerFactory.get(level, new GameProfile(
                        UUID.fromString("c6bca9d4-83d6-47f9-bebd-3608b0d0bc98"), "JourneyPlannerTest"));
                player.setPos(entry.getMiddleBlockX(), level.getSeaLevel() + 2, entry.getMiddleBlockZ());
                player.setYRot(180.0F);
                player.tickCount = 20;
                helper.assertTrue(level.getBiome(player.blockPosition()).is(Biomes.DESERT),
                        "The planner test did not place its player inside a desert");
                BattlegroundJourneyEvents.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));

                // Crossing small alternating patches must not repeatedly abandon the
                // first desert's search. Fire these before the search gets its first tick.
                var badlands = level.registryAccess().registryOrThrow(Registries.BIOME)
                        .getHolderOrThrow(Biomes.BADLANDS);
                for (Holder<Biome> entered : List.of(badlands, desert, badlands)) {
                    source.fillBiomesFromNoise((x, y, z, sampler) -> entered,
                            level.getChunkSource().randomState().sampler());
                    BattlegroundJourneyEvents.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
                }
            }

            private void tick() {
                if (finished) return;
                try {
                    // Clean up before the framework's timeout, which cannot run a
                    // finally block belonging to this asynchronous test callback.
                    helper.assertTrue(helper.getTick() < 23_998 && System.nanoTime() < deadlineNanos,
                            "Entering a desert never finished generating its guaranteed ruins: plan="
                                    + BattlegroundJourneyData.currentPlan(level) + ", observedChunks="
                                    + generatedChunks.size() + ", statuses=" + generatedChunks.values().stream()
                                    .collect(java.util.stream.Collectors.groupingBy(
                                            chunk -> chunk.getStatus().toString(), java.util.stream.Collectors.counting())));
                    var plan = BattlegroundJourneyData.currentPlan(level);
                    if (plan == null) return;
                    helper.assertTrue(plan.targetBadlands(),
                            "Crossing into badlands replaced the first desert's journey search");
                    var chunks = (BattlegroundChunkMapAccessor) level.getChunkSource().chunkMap;
                    BoundingBox bounds = plan.structureBounds();
                    int expected = 0;
                    for (int x = bounds.minX() >> 4; x <= bounds.maxX() >> 4; ++x) {
                        for (int z = bounds.minZ() >> 4; z <= bounds.maxZ() >> 4; ++z) {
                            ++expected;
                            var pos = new ChunkPos(x, z);
                            var holder = chunks.endlessSands$updatingChunk(pos.toLong());
                            if (holder == null) holder = chunks.endlessSands$pendingUnloads().get(pos.toLong());
                            if (holder != null && holder.getLastAvailable() != null) {
                                generatedChunks.put(pos, holder.getLastAvailable());
                            }
                        }
                    }
                    if (!BattlegroundJourneyEvents.isSiteReady(level)) return;
                    helper.assertTrue(generatedChunks.size() == expected
                                    && generatedChunks.values().stream()
                                    .allMatch(chunk -> chunk.getStatus().isOrAfter(ChunkStatus.FEATURES)),
                            "The reserved structure was not generated without player exploration");
                    var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                            .getOrThrow(ModStructures.BATTLEGROUND_RUINS);
                    var start = generatedChunks.get(plan.startChunk()).getStartForStructure(structure);
                    helper.assertTrue(start != null && start.isValid(),
                            "The automatically generated ruin did not retain its native structure start");
                    BlockPos beaconPos = templatePosition(plan, new BlockPos(43, 6, 43));
                    helper.assertTrue(generatedChunks.get(new ChunkPos(beaconPos)).getBlockState(beaconPos)
                                    .is(ModBlocks.ZENIONITE_BEACON.get()),
                            "The reserved site reached FEATURES without placing its battleground template");
                    cleanup();
                    helper.succeed();
                } catch (RuntimeException | Error failure) {
                    cleanup();
                    throw failure;
                }
            }

            private void cleanup() {
                if (finished) return;
                finished = true;
                BattlegroundJourneyEvents.onLevelUnload(new LevelEvent.Unload(level));
                try {
                    if (source != null && biomeChanged) {
                        source.fillBiomesFromNoise((x, y, z, sampler) -> originalBiomes.get(new BlockPos(x, y, z)),
                                level.getChunkSource().randomState().sampler());
                        source.setUnsaved(true);
                    }
                } finally {
                    level.getDataStorage().set(dataName, original);
                    BattlegroundJourneyData.get(level);
                    original.setDirty();
                    level.getDataStorage().save();
                }
            }
        }

        PlannerRun run = new PlannerRun();
        try {
            run.start();
            helper.onEachTick(run::tick);
        } catch (RuntimeException | Error failure) {
            run.cleanup();
            throw failure;
        }
    }

    @GameTest(template = "empty", batch = "battlegroundRuinsPipeline", timeoutTicks = 1200)
    public static void journeyGeneratesThroughTheNativeChunkPipeline(GameTestHelper helper) {
        var level = helper.getLevel().getServer().overworld();
        helper.assertTrue(level.dimension() == Level.OVERWORLD, "The pipeline test requires the Overworld");
        var original = BattlegroundJourneyData.get(level);
        String dataName = "endlesssands_battleground_journey";
        // Keep the test independent of any real journey already present in this test world.
        level.getDataStorage().set(dataName, new BattlegroundJourneyData());
        BattlegroundJourneyData.unload(level);
        var testData = BattlegroundJourneyData.get(level);
        try {
            int centerX = 196_616;
            int centerZ = 196_616;
            var chunks = (BattlegroundChunkMapAccessor) level.getChunkSource().chunkMap;
            boolean fresh = false;
            // Re-running tests in the same disposable world must still exercise generation.
            for (int attempt = 0; attempt < 64; ++attempt) {
                ChunkPos candidate = new ChunkPos(centerX >> 4, centerZ >> 4);
                if (chunks.endlessSands$updatingChunk(candidate.toLong()) == null
                        && !chunks.endlessSands$pendingUnloads().containsKey(candidate.toLong())
                        && level.getChunkSource().chunkMap.read(candidate).join().isEmpty()) {
                    fresh = true;
                    break;
                }
                centerX += 1024;
            }
            helper.assertTrue(fresh, "Could not find untouched terrain for the native pipeline test");
            int buriedFloor = BattlegroundRuinsStructure.buriedFloor(level.getChunkSource().getGenerator(),
                    level, level.getChunkSource().randomState(), centerX, centerZ, 43, 46);
            var plan = new BattlegroundJourneyData.Plan(centerX, centerZ, buriedFloor, Direction.EAST, true);
            testData.unlock();
            helper.assertTrue(testData.reserve(plan), "Could not reserve the pipeline test journey");

            ChunkPos center = plan.startChunk();
            ChunkAccess terrain = level.getChunkSource().getChunk(center.x, center.z, ChunkStatus.CARVERS, true);
            helper.assertTrue(terrain != null, "Native generation did not produce terrain");
            // Mark an omitted basement cell and a saved-air cell. Placement must preserve both.
            BlockPos basement = templatePosition(plan, new BlockPos(46, 1, 48));
            var airCells = level.getStructureManager().getOrCreate(BattlegroundRuinsStructure.TEMPLATE)
                    .filterBlocks(plan.templateOrigin(), new StructurePlaceSettings().setRotation(plan.rotation()), Blocks.AIR)
                    .stream().map(StructureTemplate.StructureBlockInfo::pos)
                    .filter(pos -> new ChunkPos(pos).equals(center) && pos.getY() == plan.floorY() + 2)
                    .toList();
            BlockPos dune = airCells.stream().filter(pos -> Math.abs(pos.getX() - plan.centerX()) > 6
                            || Math.abs(pos.getZ() - plan.centerZ()) > 6).findFirst().orElseThrow();
            BlockPos courtyard = airCells.stream().filter(pos -> Math.abs(pos.getX() - plan.centerX()) <= 6
                            && Math.abs(pos.getZ() - plan.centerZ()) <= 6).findFirst().orElseThrow();
            // Decoration may legitimately replace deepslate with a granite/ore vein.
            // Bedrock isolates this assertion from those unrelated biome features.
            terrain.setBlockState(basement, Blocks.BEDROCK.defaultBlockState(), false);
            terrain.setBlockState(dune, Blocks.GOLD_BLOCK.defaultBlockState(), false);
            terrain.setBlockState(courtyard, Blocks.GOLD_BLOCK.defaultBlockState(), false);
            BlockPos towerBase = templatePosition(plan, new BlockPos(12, 0, 18));
            ChunkPos towerPos = new ChunkPos(towerBase);
            var towerTerrain = level.getChunkSource().getChunk(towerPos.x, towerPos.z, ChunkStatus.CARVERS, true);
            BlockPos bedrock = towerBase.atY(level.getMinBuildHeight() + 8);
            towerTerrain.setBlockState(bedrock, Blocks.BEDROCK.defaultBlockState(), false);
            towerTerrain.setBlockState(bedrock.below(), Blocks.GOLD_BLOCK.defaultBlockState(), false);
            // FEATURES is enough to place the template; FULL would unnecessarily load and
            // tick entities. Native generation supplies its own lightweight dependencies.
            ChunkAccess centerChunk = level.getChunkSource().getChunk(center.x, center.z, ChunkStatus.FEATURES, true);
            ChunkAccess eastChunk = level.getChunkSource().getChunk(center.x + 1, center.z, ChunkStatus.FEATURES, true);
            helper.assertTrue(centerChunk != null && eastChunk != null, "Native generation failed to produce test chunks");
            var towerChunk = level.getChunkSource().getChunk(towerPos.x, towerPos.z, ChunkStatus.FEATURES, true);
            for (int y = bedrock.getY() + 1; y <= towerBase.getY(); ++y) {
                helper.assertTrue(towerChunk.getBlockState(towerBase.atY(y)).is(Blocks.OBSIDIAN),
                        "The rotated tower foundation has a gap at Y=" + y);
            }
            helper.assertTrue(towerChunk.getBlockState(bedrock).is(Blocks.BEDROCK)
                            && towerChunk.getBlockState(bedrock.below()).is(Blocks.GOLD_BLOCK),
                    "The tower foundation went through bedrock");
            Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                    .getOrThrow(ModStructures.BATTLEGROUND_RUINS);
            BlockPos redSand = templatePosition(plan, new BlockPos(46, 5, 35));
            BlockPos ordinarySand = templatePosition(plan, new BlockPos(46, 5, 48));
            helper.assertTrue(eastChunk.getBlockState(redSand).is(Blocks.RED_SAND)
                            && centerChunk.getBlockState(ordinarySand).is(Blocks.SAND),
                    "Native decoration did not place both rotated template halves");
            helper.assertTrue(centerChunk.getBlockState(basement).is(Blocks.BEDROCK),
                    "Ruin generation replaced natural underground terrain with a sandstone pedestal");
            helper.assertTrue(centerChunk.getBlockState(dune).is(Blocks.GOLD_BLOCK),
                    "Saved template air excavated the terrain that should partially bury the ruin");
            helper.assertTrue(centerChunk.getBlockState(courtyard).isAir(),
                    "Buried terrain obstructed the ritual courtyard");
            helper.assertTrue(eastChunk.getNoiseBiome(QuartPos.fromBlock(redSand.getX()),
                            QuartPos.fromBlock(redSand.getY()), QuartPos.fromBlock(redSand.getZ())).is(Biomes.BADLANDS)
                            && centerChunk.getNoiseBiome(QuartPos.fromBlock(ordinarySand.getX()),
                            QuartPos.fromBlock(ordinarySand.getY()), QuartPos.fromBlock(ordinarySand.getZ())).is(Biomes.DESERT),
                    "Native biome generation did not align desert and badlands with the rotated ruin");
            helper.assertTrue(level.structureManager().getStructureAt(redSand, structure).isValid(),
                    "Native structure discovery cannot find a placed journey ruin");

            BlockPos framePos = templatePosition(plan, new BlockPos(43, 5, 42));
            helper.assertTrue(centerChunk.getBlockState(framePos).is(ModBlocks.ZENIONITE_PORTAL_FRAME.get()),
                    "The rotated ritual frame was missing");
            CompoundTag frame = centerChunk.getBlockEntityNbtForSaving(framePos);
            helper.assertTrue(frame != null && frame.getBoolean("PharaohGate")
                            && !frame.getBoolean("SacrificeComplete"),
                    "Natural placement lost the template's prepared Pharaoh ritual");
            for (int localX : new int[]{43, 49}) {
                BlockPos beaconPos = templatePosition(plan, new BlockPos(localX, 6, 43));
                Direction facing = plan.rotation().rotate(localX == 43 ? Direction.EAST : Direction.WEST);
                helper.assertTrue(centerChunk.getBlockState(beaconPos)
                                .getValue(ZenioniteBeaconBlock.CHAIN_FACING) == facing,
                        "The generated ruin's sideways beacon did not face the portal after rotation");
                CompoundTag beacon = centerChunk.getBlockEntityNbtForSaving(beaconPos);
                helper.assertTrue(beacon != null && beacon.getBoolean("PharaohGateLink")
                                && !beacon.hasUUID("Owner") && !beacon.getBoolean("CustomBeamTarget")
                                && !beacon.contains("BeamTargetX") && !beacon.contains("BeamTargetY")
                                && !beacon.contains("BeamTargetZ"),
                        "A generated beacon retained its author's ownership/coordinates or lost its gate link");
            }
        } finally {
            // Restore both the persistent saved-data object and the worker-facing cache,
            // including after an assertion fails during native generation.
            level.getDataStorage().set(dataName, original);
            BattlegroundJourneyData.unload(level);
            BattlegroundJourneyData.get(level);
            original.setDirty();
            level.getDataStorage().save();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "battlegroundRuins")
    public static void journeyStartParticipatesInVanillaStructureReferences(GameTestHelper helper) {
        var level = helper.getLevel();
        var plan = new BattlegroundJourneyData.Plan(8192, 8192, 72, Direction.NORTH, true);
        ChunkPos targetPos = new ChunkPos(plan.startChunk().x + 2, plan.startChunk().z);
        List<ChunkAccess> neighbors = new ArrayList<>();
        ProtoChunk target = null;
        ProtoChunk start = null;
        for (int z = targetPos.z - 8; z <= targetPos.z + 8; ++z) {
            for (int x = targetPos.x - 8; x <= targetPos.x + 8; ++x) {
                ProtoChunk chunk = emptyChunk(helper, new ChunkPos(x, z));
                chunk.setStatus(ChunkStatus.STRUCTURE_STARTS);
                if (chunk.getPos().equals(targetPos)) target = chunk;
                if (chunk.getPos().equals(plan.startChunk())) start = chunk;
                neighbors.add(chunk);
            }
        }
        helper.assertTrue(start != null && target != null, "The test did not build its chunk neighborhood");
        BattlegroundJourneyGeneration.finishStage(level, ChunkStatus.STRUCTURE_STARTS, start, plan);
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .getOrThrow(ModStructures.BATTLEGROUND_RUINS);
        helper.assertTrue(start.getStartForStructure(structure).isValid(),
                "The planned chunk did not receive a native structure start");
        var region = new WorldGenRegion(level, neighbors, ChunkStatus.STRUCTURE_REFERENCES, -1);
        var structures = level.structureManager().forWorldGenRegion(region);
        level.getChunkSource().getGenerator().createReferences(region, structures, target);
        target.setStatus(ChunkStatus.STRUCTURE_REFERENCES);
        helper.assertTrue(target.getReferencesForStructure(structure).contains(plan.startChunk().toLong()),
                "Vanilla did not reference the ruin from another chunk in its footprint");
        helper.assertTrue(!structures.startsForStructure(SectionPos.bottomOf(target), structure).isEmpty(),
                "Vanilla decoration and discovery cannot find the guaranteed structure");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "battlegroundRuins")
    public static void journeyBiomesPreserveColumnsOutsideTheReservedPatch(GameTestHelper helper) {
        var level = helper.getLevel();
        var plan = new BattlegroundJourneyData.Plan(8192, 8192, 72, Direction.NORTH, true);
        var plains = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.PLAINS);
        // The 160-block inclusive edge crosses this chunk between its first two quart columns.
        ProtoChunk chunk = emptyChunk(helper, new ChunkPos((plan.centerX() + 160) >> 4, plan.centerZ() >> 4));
        chunk.fillBiomesFromNoise((x, y, z, sampler) -> plains, level.getChunkSource().randomState().sampler());
        chunk.setStatus(ChunkStatus.BIOMES);
        BattlegroundJourneyGeneration.finishStage(level, ChunkStatus.BIOMES, chunk, plan);
        for (int x = chunk.getPos().getMinBlockX(); x <= chunk.getPos().getMaxBlockX(); x += 4) {
            for (int z = chunk.getPos().getMinBlockZ(); z <= chunk.getPos().getMaxBlockZ(); z += 4) {
                var expected = plan.containsBiomeColumn(x, z) ? plan.biomeAt(x, z) : Biomes.PLAINS;
                helper.assertTrue(chunk.getNoiseBiome(QuartPos.fromBlock(x), 18, QuartPos.fromBlock(z)).is(expected),
                        "Biome overlay changed an unreserved column or assigned the wrong sand half");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "battlegroundRuins")
    public static void journeyPreservesLowAndHighTerrainWithoutAddingAPedestal(GameTestHelper helper) {
        var level = helper.getLevel();
        var plan = new BattlegroundJourneyData.Plan(8192, 8192, 72, Direction.NORTH, true);
        BoundingBox bounds = plan.structureBounds();
        ProtoChunk chunk = emptyChunk(helper, new ChunkPos(bounds.minX() >> 4, plan.centerZ() >> 4));
        chunk.setStatus(ChunkStatus.CARVERS);
        int insideX = bounds.minX();
        int outsideX = insideX - 1;
        int z = plan.centerZ();
        chunk.setBlockState(new BlockPos(insideX, 40, z), Blocks.STONE.defaultBlockState(), false);
        chunk.setBlockState(new BlockPos(insideX + 1, 100, z), Blocks.STONE.defaultBlockState(), false);
        chunk.setBlockState(new BlockPos(outsideX, 100, z), Blocks.GOLD_BLOCK.defaultBlockState(), false);
        BattlegroundJourneyGeneration.finishStage(level, ChunkStatus.CARVERS, chunk, plan);
        helper.assertTrue(chunk.getBlockState(new BlockPos(insideX, 50, z)).isAir()
                        && chunk.getBlockState(new BlockPos(insideX, 72, z)).isAir(),
                "Generation built a pedestal above the low terrain");
        helper.assertTrue(chunk.getBlockState(new BlockPos(insideX, 40, z)).is(Blocks.STONE)
                        && chunk.getBlockState(new BlockPos(insideX + 1, 100, z)).is(Blocks.STONE),
                "Generation flattened the natural terrain instead of burying the ruin");
        helper.assertTrue(chunk.getBlockState(new BlockPos(outsideX, 100, z)).is(Blocks.GOLD_BLOCK),
                "Ground preparation changed a column outside the structure footprint");
        helper.succeed();
    }

    private static ProtoChunk emptyChunk(GameTestHelper helper, ChunkPos pos) {
        var level = helper.getLevel();
        return new ProtoChunk(pos, UpgradeData.EMPTY, level,
                level.registryAccess().registryOrThrow(Registries.BIOME), null);
    }

    private static BlockPos templatePosition(BattlegroundJourneyData.Plan plan, BlockPos local) {
        return StructureTemplate.transform(local, Mirror.NONE, plan.rotation(), BlockPos.ZERO)
                .offset(plan.templateOrigin());
    }
}
