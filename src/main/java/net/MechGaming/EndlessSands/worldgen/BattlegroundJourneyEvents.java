package net.MechGaming.EndlessSands.worldgen;

import net.MechGaming.EndlessSands.worldgen.structure.BattlegroundRuinsStructure;

import com.mojang.datafixers.util.Either;
import com.mojang.logging.LogUtils;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.mixin.BattlegroundChunkMapAccessor;
import net.MechGaming.EndlessSands.network.ModMessages;
import net.MechGaming.EndlessSands.network.packet.RuinsCoordinatesS2CPacket;
import net.MechGaming.EndlessSands.util.FarOffVoiceQuest;
import net.MechGaming.EndlessSands.worldgen.structure.ModStructures;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Reserves untouched terrain ahead of exploration, without loading chunks during the search. */
@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BattlegroundJourneyEvents {
    private static final Map<ServerLevel, Search> SEARCHES = new HashMap<>();
    private static final Map<ServerLevel, GenerationRun> GENERATION = new HashMap<>();
    private static final TicketType<ChunkPos> JOURNEY_TICKET = TicketType.create(
            "endlesssands_battleground", Comparator.comparingLong(ChunkPos::toLong), 300);
    private static final int GENERATION_DISTANCE = -ChunkStatus.getDistance(ChunkStatus.FEATURES);
    private static final String HINT_POSITION = EndlessSands.MOD_ID + ".battleground_hint";
    private static final int SEARCH_STEPS_PER_TICK = 4;
    private static final int MAX_CONNECTED_CHUNKS = 256;
    private static final int MAX_CONNECTED_SEARCH_TICKS = 200;
    private static final int BIOME_PATCH_RADIUS = 160;
    private static final int FALLBACK_STEP_CHUNKS = 8;

    private BattlegroundJourneyEvents() { }

    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            BattlegroundJourneyData.get(level);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            SEARCHES.remove(level);
            GenerationRun generation = GENERATION.remove(level);
            if (generation != null) generation.releaseTicket(level);
            BattlegroundJourneyData.unload(level);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SEARCHES.clear();
        GENERATION.clear();
    }

    @SubscribeEvent
    public static void onDragonDefeated(LivingDeathEvent event) {
        if (event.getEntity() instanceof EnderDragon dragon && dragon.level() instanceof ServerLevel level
                && level.dimension() == Level.END) {
            BattlegroundJourneyData.get(level.getServer().overworld()).unlock();
        }
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        FarOffVoiceQuest.restoreExistingRuinsProgress(player);
        var plan = BattlegroundJourneyData.currentPlan(player.server.getLevel(Level.OVERWORLD));
        if (plan != null) deliverHint(player, plan);
    }

    private static void deliverHint(ServerPlayer player, BattlegroundJourneyData.Plan plan) {
        ModMessages.sendToPlayer(new RuinsCoordinatesS2CPacket(plan.centerX(), plan.centerZ()), player);
        player.getPersistentData().putLong(HINT_POSITION, new BlockPos(plan.centerX(), plan.floorY(), plan.centerZ()).asLong());
        if (!FarOffVoiceQuest.shouldSendRuinsHint(player)) return;
        player.sendSystemMessage(Component.translatable("message.endlesssands.battleground_journey",
                plan.centerX(), plan.centerZ()).withStyle(ChatFormatting.LIGHT_PURPLE));
        FarOffVoiceQuest.ruinsHintDelivered(player);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 20 != 0 || player.level().dimension() != Level.OVERWORLD) return;
        ServerLevel level = player.serverLevel();
        BattlegroundJourneyData data = BattlegroundJourneyData.get(level);
        var plan = BattlegroundJourneyData.currentPlan(level);
        if (plan != null) {
            long position = new BlockPos(plan.centerX(), plan.floorY(), plan.centerZ()).asLong();
            if (!player.getPersistentData().contains(HINT_POSITION)
                    || player.getPersistentData().getLong(HINT_POSITION) != position) {
                deliverHint(player, plan);
            }
            if (FarOffVoiceQuest.needsRuinsArrival(player)) {
                var bounds = plan.structureBounds();
                BlockPos pos = player.blockPosition();
                if (pos.getX() >= bounds.minX() && pos.getX() <= bounds.maxX()
                        && pos.getZ() >= bounds.minZ() && pos.getZ() <= bounds.maxZ()) {
                    FarOffVoiceQuest.reachedRuins(player);
                }
            }
            return;
        }
        if (!data.isUnlocked()) {
            ServerLevel end = level.getServer().getLevel(Level.END);
            if (end == null || end.getDragonFight() == null || !end.getDragonFight().hasPreviouslyKilledDragon()) return;
            data.unlock(); // Existing worlds that defeated the dragon before installing this feature.
        }

        Holder<Biome> biome = level.getBiome(player.blockPosition());
        boolean badlands = biome.is(BiomeTags.IS_BADLANDS);
        if (!badlands && !biome.is(Biomes.DESERT)) return;
        Search search = SEARCHES.get(level);
        // Crossing scattered badlands inside a desert must not discard the search.
        if (search == null || search.exhausted && !search.origin.equals(player.chunkPosition())) {
            SEARCHES.put(level, new Search(player.chunkPosition(), badlands,
                    player.getDirection()));
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        var plan = BattlegroundJourneyData.currentPlan(level);
        if (plan != null) {
            SEARCHES.remove(level);
            GenerationRun generation = GENERATION.get(level);
            if (generation == null || !generation.plan.equals(plan)) {
                if (generation != null) generation.releaseTicket(level);
                generation = new GenerationRun(plan);
                GENERATION.put(level, generation);
                LogUtils.getLogger().debug("Generating reserved Battleground Ruins at {}, {}",
                        plan.centerX(), plan.centerZ());
            }
            generation.tick(level);
            return;
        }
        Search search = SEARCHES.get(level);
        if (search == null || search.exhausted) return;
        search.tick(level);
    }

    /** The reserved site's complete footprint has passed decoration, without a player loading it. */
    public static boolean isSiteReady(ServerLevel level) {
        GenerationRun run = GENERATION.get(level);
        return run != null && run.complete && run.plan.equals(BattlegroundJourneyData.currentPlan(level));
    }

    private static final class GenerationRun {
        private final BattlegroundJourneyData.Plan plan;
        private final ArrayDeque<ChunkPos> remaining = new ArrayDeque<>();
        private ChunkPos active;
        private CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>> pending;
        private int retryAfter;
        private boolean complete;

        private GenerationRun(BattlegroundJourneyData.Plan plan) {
            this.plan = plan;
            // Generate the center first, then each piece of the structure. Biome changes
            // stay inside the same fixed patch; this queue never extends its boundaries.
            remaining.add(plan.startChunk());
            var bounds = plan.structureBounds();
            for (int z = bounds.minZ() >> 4; z <= bounds.maxZ() >> 4; z++) {
                for (int x = bounds.minX() >> 4; x <= bounds.maxX() >> 4; x++) {
                    ChunkPos chunk = new ChunkPos(x, z);
                    if (!chunk.equals(plan.startChunk())) remaining.add(chunk);
                }
            }
        }

        private void tick(ServerLevel level) {
            if (complete) return;
            if (retryAfter > 0) {
                retryAfter--;
                return;
            }
            if (active == null) active = remaining.peekFirst();
            if (active == null) {
                complete = true;
                LogUtils.getLogger().debug("Finished generating reserved Battleground Ruins at {}, {}",
                        plan.centerX(), plan.centerZ());
                return;
            }
            var source = level.getChunkSource();
            source.addRegionTicket(JOURNEY_TICKET, active, GENERATION_DISTANCE, active);
            if (pending == null) {
                ChunkHolder holder = ((BattlegroundChunkMapAccessor) source.chunkMap)
                        .endlessSands$updatingChunk(active.toLong());
                if (holder == null || holder.getTicketLevel() > ChunkLevel.byStatus(ChunkStatus.FEATURES)) return;
                // Unlike ServerChunkCache.getChunkFuture on the server thread, this
                // schedules generation without blocking the tick until it finishes.
                pending = holder.getOrScheduleFuture(ChunkStatus.FEATURES, source.chunkMap);
                return;
            }
            if (!pending.isDone()) return;
            try {
                ChunkAccess chunk = pending.join().left().orElse(null);
                if (chunk == null) {
                    releaseTicket(level);
                    retryAfter = 20;
                    return;
                }
                if (active.equals(plan.startChunk())) {
                    var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                            .getOrThrow(ModStructures.BATTLEGROUND_RUINS);
                    var start = chunk.getStartForStructure(structure);
                    if (start == null || !start.isValid()) {
                        throw new IllegalStateException("Reserved Battleground Ruins has no structure start at " + active);
                    }
                }
                remaining.removeFirst();
                LogUtils.getLogger().debug("Finished Battleground Ruins chunk {}; {} remaining", active, remaining.size());
                releaseTicket(level);
            } catch (RuntimeException failure) {
                LogUtils.getLogger().error("Could not finish reserved Battleground Ruins", failure);
                releaseTicket(level);
                retryAfter = 20 * 60;
            }
        }

        private void releaseTicket(ServerLevel level) {
            if (active != null) {
                level.getChunkSource().removeRegionTicket(JOURNEY_TICKET, active, GENERATION_DISTANCE, active);
            }
            active = null;
            pending = null;
        }
    }

    private static boolean inFlight(ServerLevel level, ChunkPos position) {
        var chunks = (BattlegroundChunkMapAccessor) level.getChunkSource().chunkMap;
        return chunks.endlessSands$updatingChunk(position.toLong()) != null
                || chunks.endlessSands$pendingUnloads().containsKey(position.toLong());
    }

    private static List<ChunkPos> protectedFootprint(BattlegroundJourneyData.Plan plan) {
        List<ChunkPos> chunks = new ArrayList<>();
        // Protect the whole biome patch, not just the smaller ruin, including saved
        // partial chunks. The margin also protects neighboring feature writes.
        for (int x = ((plan.centerX() - BIOME_PATCH_RADIUS) >> 4) - 1;
             x <= ((plan.centerX() + BIOME_PATCH_RADIUS) >> 4) + 1; x++) {
            for (int z = ((plan.centerZ() - BIOME_PATCH_RADIUS) >> 4) - 1;
                 z <= ((plan.centerZ() + BIOME_PATCH_RADIUS) >> 4) + 1; z++) {
                chunks.add(new ChunkPos(x, z));
            }
        }
        return chunks;
    }

    private static CompletableFuture<Boolean> untouched(ServerLevel level, List<ChunkPos> footprint) {
        List<CompletableFuture<Optional<CompoundTag>>> reads = new ArrayList<>();
        for (ChunkPos chunk : footprint) {
            if (inFlight(level, chunk)) return CompletableFuture.completedFuture(false);
        }
        for (ChunkPos chunk : footprint) reads.add(level.getChunkSource().chunkMap.read(chunk));
        return CompletableFuture.allOf(reads.toArray(CompletableFuture[]::new))
                .thenApply(ignored -> reads.stream().allMatch(read -> read.join().isEmpty()))
                .exceptionally(error -> false); // Never overwrite a chunk whose disk status could not be read.
    }

    private static final class Search {
        private final boolean badlands;
        private final Direction[] directions;
        private final ArrayDeque<ChunkPos> frontier = new ArrayDeque<>();
        private final Set<Long> seen = new HashSet<>();
        private final Set<Long> attemptedEdges = new HashSet<>();
        private final Map<Long, Integer> biomeCache = new HashMap<>();
        private final ChunkPos origin;
        private ChunkPos current;
        private int searchTicks;
        private int nextDirection;
        private boolean fallback;
        private int ring = 1;
        private int ringPosition;
        private BattlegroundJourneyData.Plan candidate;
        private List<ChunkPos> footprint;
        private CompletableFuture<Boolean> pending;
        private boolean probeInvalidated;
        private boolean exhausted;

        private Search(ChunkPos origin, boolean badlands, Direction preferred) {
            this.origin = origin;
            this.badlands = badlands;
            directions = new Direction[]{preferred, preferred.getClockWise(), preferred.getCounterClockWise(), preferred.getOpposite()};
            frontier.add(origin);
            seen.add(origin.toLong());
        }

        private void tick(ServerLevel level) {
            searchTicks++;
            if (pending != null) {
                probeInvalidated |= footprint.stream().anyMatch(chunk -> inFlight(level, chunk));
                if (!pending.isDone()) return;
                if (pending.join() && !probeInvalidated) {
                    // Terrain sampling is relatively expensive; only do it after a
                    // complete empty-footprint check has selected a usable site.
                    int floor = drySiteFloor(level);
                    if (floor != Integer.MIN_VALUE) {
                        var finalPlan = new BattlegroundJourneyData.Plan(candidate.centerX(), candidate.centerZ(),
                                floor, candidate.targetDirection(), candidate.targetBadlands());
                        if (BattlegroundJourneyData.get(level).reserve(finalPlan)) {
                            // Persist before the server requests the reserved chunks.
                            level.getDataStorage().save();
                            LogUtils.getLogger().debug("Reserved Battleground Ruins at {}, {}",
                                    finalPlan.centerX(), finalPlan.centerZ());
                        }
                        return;
                    }
                }
                pending = null;
            }

            for (int step = 0; step < SEARCH_STEPS_PER_TICK && !exhausted; step++) {
                if (!fallback && (seen.size() >= MAX_CONNECTED_CHUNKS
                        || searchTicks >= MAX_CONNECTED_SEARCH_TICKS
                        || current == null && frontier.isEmpty())) {
                    fallback = true;
                    frontier.clear();
                    biomeCache.clear();
                    seen.clear();
                    current = null;
                }
                if (fallback) {
                    if (tryFallback(level)) return;
                    continue;
                }

                if (current == null) {
                    current = frontier.removeFirst();
                    nextDirection = 0;
                }
                ChunkPos from = current;
                Direction direction = directions[nextDirection++];
                // Advance the cursor before an asynchronous candidate probe. If the
                // probe fails, the next tick still visits every remaining direction.
                if (nextDirection == directions.length) current = null;
                ChunkPos next = new ChunkPos(from.x + direction.getStepX(), from.z + direction.getStepZ());
                int fromMask = sourceBiomeMask(level, from);
                if (from.equals(origin) && fromMask == 0) fromMask = 0xFFFF;
                boolean connected = connects(fromMask, sourceBiomeMask(level, next), direction);
                if (connected && seen.add(next.toLong())) frontier.addLast(next);
                if (!connected && attemptedEdges.add(next.toLong()) && tryCandidate(level, next, direction)) return;
            }
        }

        private int sourceBiomeMask(ServerLevel level, ChunkPos position) {
            return biomeCache.computeIfAbsent(position.toLong(), ignored -> {
                var generator = level.getChunkSource().getGenerator();
                int surface = generator.getBaseHeight(position.getMiddleBlockX(), position.getMiddleBlockZ(),
                        Heightmap.Types.WORLD_SURFACE_WG, level, level.getChunkSource().randomState());
                int quartY = QuartPos.fromBlock(Math.max(level.getSeaLevel() + 1, surface));
                int mask = 0;
                for (int z = 0; z < 4; z++) {
                    for (int x = 0; x < 4; x++) {
                        Holder<Biome> biome = generator.getBiomeSource().getNoiseBiome(
                                QuartPos.fromBlock(position.getMinBlockX()) + x, quartY,
                                QuartPos.fromBlock(position.getMinBlockZ()) + z,
                                level.getChunkSource().randomState().sampler());
                        if (badlands ? biome.is(BiomeTags.IS_BADLANDS) : biome.is(Biomes.DESERT)) {
                            mask |= 1 << (z * 4 + x);
                        }
                    }
                }
                return mask;
            });
        }

        private int drySiteFloor(ServerLevel level) {
            var generator = level.getChunkSource().getGenerator();
            var random = level.getChunkSource().randomState();
            // A coastal biome boundary can otherwise reserve ocean terrain, leaving
            // an underwater "desert" around a tall sandstone platform. Check land on
            // both sides without generating or loading any of these columns.
            for (int dx : new int[]{-96, 0, 96}) {
                for (int dz : new int[]{-96, 0, 96}) {
                    int x = candidate.centerX() + dx;
                    int z = candidate.centerZ() + dz;
                    int surface = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random);
                    int ground = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                    if (surface > ground) return Integer.MIN_VALUE;
                }
            }
            var bounds = candidate.structureBounds();
            return BattlegroundRuinsStructure.buriedFloor(generator, level, random,
                    candidate.centerX(), candidate.centerZ(), bounds.getXSpan() / 2, bounds.getZSpan() / 2);
        }

        private static boolean connects(int from, int to, Direction direction) {
            for (int edge = 0; edge < 4; edge++) {
                int fromBit = switch (direction) {
                    case NORTH -> edge;
                    case SOUTH -> 12 + edge;
                    case WEST -> edge * 4;
                    default -> edge * 4 + 3;
                };
                int toBit = switch (direction) {
                    case NORTH -> 12 + edge;
                    case SOUTH -> edge;
                    case WEST -> edge * 4 + 3;
                    default -> edge * 4;
                };
                if ((from & 1 << fromBit) != 0 && (to & 1 << toBit) != 0) return true;
            }
            return false;
        }

        private boolean tryFallback(ServerLevel level) {
            // A small biome may already be surrounded by generated terrain. Search
            // outward for a complete untouched pair instead of changing that terrain.
            // Rings are produced lazily: work per tick and memory stay bounded even
            // in extensively explored worlds. No arbitrary distance ends the search.
            var border = level.getWorldBorder();
            double furthest = Math.max(Math.max(Math.abs(border.getMinX() - origin.getMiddleBlockX()),
                            Math.abs(border.getMaxX() - origin.getMiddleBlockX())),
                    Math.max(Math.abs(border.getMinZ() - origin.getMiddleBlockZ()),
                            Math.abs(border.getMaxZ() - origin.getMiddleBlockZ())));
            if ((long) (ring - 1) * FALLBACK_STEP_CHUNKS * 16 > furthest) {
                exhausted = true; // Only the world border can exhaust the fallback.
                return false;
            }
            int perimeter = 8 * ring;
            int offset = (ringPosition + ring) % perimeter;
            int side = offset / (2 * ring);
            int along = offset % (2 * ring);
            int x = switch (side) {
                case 0 -> -ring + along;
                case 1 -> ring;
                case 2 -> ring - along;
                default -> -ring;
            };
            int z = switch (side) {
                case 0 -> -ring;
                case 1 -> -ring + along;
                case 2 -> ring;
                default -> ring - along;
            };
            if (++ringPosition == perimeter) {
                ring++;
                ringPosition = 0;
            }
            Direction forward = directions[0];
            Direction right = forward.getClockWise();
            ChunkPos next = new ChunkPos(origin.x + (x * right.getStepX() - z * forward.getStepX()) * FALLBACK_STEP_CHUNKS,
                    origin.z + (x * right.getStepZ() - z * forward.getStepZ()) * FALLBACK_STEP_CHUNKS);
            if (attemptedEdges.contains(next.toLong())) return false;
            Direction outward = Math.abs(x) > Math.abs(z)
                    ? (x > 0 ? right : right.getOpposite())
                    : (z < 0 ? forward : forward.getOpposite());
            return tryCandidate(level, next, outward);
        }

        private boolean tryCandidate(ServerLevel level, ChunkPos position, Direction direction) {
            // Occupied centers are common near the player; reject these before disk I/O.
            if (inFlight(level, position)) return false;
            int centerX = position.getMiddleBlockX();
            int centerZ = position.getMiddleBlockZ();
            int floor = level.getSeaLevel() + 1;
            candidate = new BattlegroundJourneyData.Plan(centerX, centerZ, floor, direction, !badlands);
            int protectedRadius = BIOME_PATCH_RADIUS + 16;
            if (!level.getWorldBorder().isWithinBounds(new BlockPos(centerX - protectedRadius, floor, centerZ - protectedRadius))
                    || !level.getWorldBorder().isWithinBounds(new BlockPos(centerX + protectedRadius, floor, centerZ + protectedRadius))) return false;
            footprint = protectedFootprint(candidate);
            probeInvalidated = false;
            pending = untouched(level, footprint);
            if (pending.isDone() && !pending.join()) {
                pending = null;
                return false;
            }
            return true;
        }
    }
}
