package net.MechGaming.EndlessSands.event;

import com.mojang.datafixers.util.Either;
import com.mojang.logging.LogUtils;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.MechGaming.EndlessSands.block.custom.CursedSandLayerBlock;
import net.MechGaming.EndlessSands.block.custom.LinedStairBlock;
import net.MechGaming.EndlessSands.block.custom.ZenioniteSacrificeHolderBlock;
import net.MechGaming.EndlessSands.block.entity.ZenionitePortalFrameBlockEntity;
import net.MechGaming.EndlessSands.block.entity.ZenioniteStairBlockEntity;
import net.MechGaming.EndlessSands.mixin.BattlegroundChunkMapAccessor;
import net.MechGaming.EndlessSands.network.ModMessages;
import net.MechGaming.EndlessSands.network.packet.BeginBuriedInSandS2CPacket;
import net.MechGaming.EndlessSands.network.packet.DragonEggRitualS2CPacket;
import net.MechGaming.EndlessSands.worldgen.dimension.ModDimensions;
import net.MechGaming.EndlessSands.worldgen.BattlegroundJourneyData;
import net.MechGaming.EndlessSands.worldgen.structure.BattlegroundRuinsStructure;
import net.MechGaming.EndlessSands.worldgen.structure.ModStructures;
import net.MechGaming.EndlessSands.util.AncientWaterlogging;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID)
public final class DragonEggSacrificeEvents {
    public static final int DURATION_TICKS = 30 * 20;
    private static final int COVER_RADIUS = 24;
    private static final List<BlockPos> COVER_COLUMNS = coverColumns();
    private static final List<BlockPos> RAIN_COLUMNS = COVER_COLUMNS.stream()
            .filter(pos -> Math.abs(pos.getX()) <= 8 && Math.abs(pos.getZ()) <= 8).toList();
    private static final int COLUMNS_PER_TICK = 32;
    public static final int CAMERA_PAN_TICKS = 80;
    private static final int FINAL_FALL_TICK = DURATION_TICKS - 40;
    private static final TicketType<UUID> ARRIVAL_TICKET = TicketType.create(
            "endlesssands_ritual_arrival", UUID::compareTo, 40);
    private static final TicketType<UUID> EVAPORATION_TICKET = TicketType.create(
            "endlesssands_ritual_evaporation", UUID::compareTo, 40);
    private static final ResourceLocation FREE_ME =
            ResourceLocation.fromNamespaceAndPath(EndlessSands.MOD_ID, "free_me");
    private static final String FREED_PHARAOH_CRITERION = "freed_pharaoh";
    private static final Map<UUID, Ritual> ACTIVE = new HashMap<>();

    private DragonEggSacrificeEvents() { }

    public static void tryBegin(ServerPlayer player, BlockPos holderPos, InteractionHand hand) {
        if (!(player.level() instanceof ServerLevel level)
                || player.distanceToSqr(holderPos.getX() + 0.5D, holderPos.getY() + 0.5D,
                holderPos.getZ() + 0.5D) > 64.0D
                || ACTIVE.containsKey(player.getUUID())
                || !ZenionitePortalFrameBlockEntity.canAcceptDragonEgg(level, holderPos)) {
            return;
        }
        BlockState holder = level.getBlockState(holderPos);
        ItemStack sacrifice = player.getItemInHand(hand);
        if (!holder.is(ModBlocks.ZENIONITE_SACRIFICE_HOLDER.get())
                || holder.getValue(ZenioniteSacrificeHolderBlock.OCCUPIED)
                || !sacrifice.is(Items.DRAGON_EGG)) {
            return;
        }

        // The sacrifice is intentionally consumed even in creative mode: this action is irreversible.
        sacrifice.shrink(1);
        level.setBlock(holderPos, holder.setValue(ZenioniteSacrificeHolderBlock.OCCUPIED, true),
                Block.UPDATE_ALL);
        ACTIVE.put(player.getUUID(), new Ritual(player, holderPos.below()));
        ModMessages.sendToPlayer(new DragonEggRitualS2CPacket(true, player.getYRot(), player.getXRot()), player);
    }

    public static boolean isInProgress(ServerLevel level, BlockPos portalCenter) {
        return ACTIVE.values().stream().anyMatch(ritual -> ritual.portalCenter.equals(portalCenter)
                && level.dimension().equals(ritual.dimension));
    }

    /** Keep granular sand from spilling sideways into the player before the final fall. */
    public static boolean keepsSandColumnClear(ServerLevel level, BlockPos position) {
        for (Ritual ritual : ACTIVE.values()) {
            if (!ritual.finalBlockSpawned && ritual.dimension.equals(level.dimension())
                    && Mth.floor(ritual.x) == position.getX() && Mth.floor(ritual.z) == position.getZ()) {
                return true;
            }
        }
        return false;
    }

    /** Remember only sand produced by an active storm, so ordinary sand retains its drops. */
    public static void rememberStormSand(Level level, BlockPos position) {
        if (level.isClientSide()) return;
        for (Ritual ritual : ACTIVE.values()) {
            if (ritual.dimension.equals(level.dimension())
                    && Math.abs(position.getX() - Mth.floor(ritual.x)) <= COVER_RADIUS + 2
                    && Math.abs(position.getZ() - Mth.floor(ritual.z)) <= COVER_RADIUS + 2) {
                ritual.stormSand.add(position.asLong());
            }
        }
    }

    public static boolean isStormSand(Level level, BlockPos position) {
        return ACTIVE.values().stream().anyMatch(ritual -> ritual.dimension.equals(level.dimension())
                && ritual.stormSand.contains(position.asLong()));
    }

    public static void forgetStormSand(Level level, BlockPos position) {
        if (level.isClientSide()) return;
        for (Ritual ritual : ACTIVE.values()) {
            if (ritual.dimension.equals(level.dimension())) ritual.stormSand.remove(position.asLong());
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        Ritual ritual = ACTIVE.get(player.getUUID());
        if (ritual == null || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (!level.dimension().equals(ritual.dimension)) {
            ACTIVE.remove(player.getUUID());
            ritual.releaseArrival(player);
            ModMessages.sendToPlayer(new DragonEggRitualS2CPacket(false, 0, 0), player);
            return;
        }

        ritual.ticks++;
        ritual.prepareArrival(player);
        if (ritual.evaporation != null) {
            if (ritual.ticks >= FINAL_FALL_TICK) ritual.evaporation.finish();
            ritual.evaporation.tick(level);
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        player.clearFire();
        float pitch = ritual.initialPitch;
        int panStart = DURATION_TICKS - CAMERA_PAN_TICKS;
        if (ritual.ticks >= panStart) {
            float progress = Mth.clamp((ritual.ticks - panStart) / (float) CAMERA_PAN_TICKS, 0.0F, 1.0F);
            float eased = progress * progress * (3.0F - 2.0F * progress);
            pitch = Mth.lerp(eased, ritual.initialPitch, -90.0F);
        }
        player.connection.teleport(ritual.x, ritual.y, ritual.z, ritual.yaw, pitch);

        if (!ritual.buried) {
            coverVisibleGround(level, ritual);
            spawnSandstorm(level, ritual);
        }
        if (!ritual.finalBlockSpawned && ritual.ticks >= FINAL_FALL_TICK) {
            ritual.finalBlockSpawned = true;
            spawnFinalSand(level, BlockPos.containing(ritual.x, ritual.y, ritual.z));
        }

        if (!ritual.buried && ritual.ticks >= DURATION_TICKS && !isHeadBuried(player)) {
            // A roof, a grid-edge position, or newly placed obstruction must not strand the ritual.
            finishObstructedFall(player);
        }

        if (!ritual.buried && isHeadBuried(player)) {
            ritual.buried = true;
            // Cover the view before any dimension/chunk work. There is no extra end timer.
            ModMessages.sendToPlayer(new BeginBuriedInSandS2CPacket(player.getId(), true), player);
        }
        if (ritual.buried && ritual.arrival != null
                && (ritual.evaporation == null || ritual.evaporation.isFinished())) {
            if (ModEvents.enterEndlessSands(player, ritual.arrival)) {
                ACTIVE.remove(player.getUUID());
                ritual.releaseArrival(player);
                ModMessages.sendToPlayer(new DragonEggRitualS2CPacket(false, 0, 0), player);
                ZenionitePortalFrameBlockEntity.completeDragonEggSacrifice(level, ritual.portalCenter);
                Advancement advancement = player.getServer().getAdvancements().getAdvancement(FREE_ME);
                if (advancement != null) {
                    player.getAdvancements().award(advancement, FREED_PHARAOH_CRITERION);
                }
            }
        }
    }

    /** Both the moving block and its settled form count at the exact height of the eyes. */
    public static boolean isHeadBuried(Player player) {
        Vec3 eye = player.getEyePosition();
        BlockPos pos = BlockPos.containing(eye);
        BlockState state = player.level().getBlockState(pos);
        if (state.is(ModBlocks.CURSED_SAND.get())) return true;
        if (state.is(ModBlocks.CURSED_SAND_LAYER.get())
                && eye.y - pos.getY() < state.getValue(CursedSandLayerBlock.LAYERS) / 4D) return true;
        return !player.level().getEntitiesOfClass(FallingBlockEntity.class,
                new AABB(eye, eye).inflate(0.01D), falling -> falling.getBlockState().is(ModBlocks.CURSED_SAND.get())
                        && falling.getBoundingBox().contains(eye)).isEmpty();
    }

    @SubscribeEvent
    public static void protectDuringRitual(LivingAttackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ACTIVE.containsKey(player.getUUID())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void preventRitualInteraction(PlayerInteractEvent event) {
        if (ACTIVE.containsKey(event.getEntity().getUUID()) && event.isCancelable()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Ritual ritual = ACTIVE.remove(player.getUUID());
            if (ritual != null) ritual.releaseArrival(player);
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        for (Ritual ritual : ACTIVE.values()) {
            ServerLevel level = event.getServer().getLevel(ritual.dimension);
            if (level != null && ritual.evaporation != null) ritual.evaporation.release(level);
        }
        ACTIVE.clear();
    }

    /** Resolve the actual ruin, rather than drying an arbitrary radius around player-built portals. */
    public static BoundingBox battlegroundBounds(ServerLevel level, BlockPos portalCenter) {
        var plan = BattlegroundJourneyData.currentPlan(level);
        if (plan != null && plan.structureBounds().isInside(portalCenter)) return plan.structureBounds();

        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(ModStructures.BATTLEGROUND_RUINS);
        var chunk = level.getChunkSource().getChunkNow(portalCenter.getX() >> 4, portalCenter.getZ() >> 4);
        if (structure != null && chunk != null) {
            var start = chunk.getStartForStructure(structure);
            if (start != null && start.isValid() && start.getBoundingBox().isInside(portalCenter)) {
                return start.getBoundingBox();
            }
            for (long reference : chunk.getReferencesForStructure(structure)) {
                var startChunk = level.getChunkSource().getChunkNow(ChunkPos.getX(reference), ChunkPos.getZ(reference));
                if (startChunk == null) continue;
                start = startChunk.getStartForStructure(structure);
                if (start != null && start.isValid() && start.getBoundingBox().isInside(portalCenter)) {
                    return start.getBoundingBox();
                }
            }
        }

        // Command placement does not register a StructureStart. The holder is created
        // only when powered, so anchor the saved template by its portal-frame ring.
        var template = level.getStructureManager().get(BattlegroundRuinsStructure.TEMPLATE).orElse(null);
        if (template == null) return null;
        for (Rotation rotation : Rotation.values()) {
            var settings = new StructurePlaceSettings().setRotation(rotation);
            var frames = template.filterBlocks(BlockPos.ZERO, settings, ModBlocks.ZENIONITE_PORTAL_FRAME.get());
            var ring = BoundingBox.encapsulatingPositions(frames.stream().map(StructureTemplate.StructureBlockInfo::pos).toList());
            if (ring.isEmpty()) continue;
            BlockPos origin = portalCenter.subtract(ring.get().getCenter());
            if (matchingLandmarks(level, template, settings, origin, ModBlocks.ZENIONITE_BEACON.get()) >= 2
                    && matchingLandmarks(level, template, settings, origin, ModBlocks.ZENIONITE_CHARGER.get()) >= 2) {
                return template.getBoundingBox(settings, origin);
            }
        }
        return null;
    }

    private static long matchingLandmarks(ServerLevel level, StructureTemplate template,
                                          StructurePlaceSettings settings, BlockPos origin, Block block) {
        return template.filterBlocks(origin, settings, block).stream()
                .filter(info -> level.hasChunkAt(info.pos()) && level.getBlockState(info.pos()).is(block)).count();
    }

    /** A bounded top-down sweep repeated during the storm, including block-entity fluid lanes. */
    public static final class RuinEvaporation {
        private static final int BLOCKS_PER_TICK = 8192;
        private static final int CHUNK_WAIT_TICKS = 20 * 10;
        private final BoundingBox bounds;
        private final List<ChunkPos> chunks = new ArrayList<>();
        private final UUID ticketId = UUID.randomUUID();
        private final long area;
        private final long volume;
        private long cursor;
        private int loadingTicks;
        private boolean changed;
        private boolean lastPassClean;
        private boolean finishing;
        private boolean finished;
        private int finalPasses = 2;

        public RuinEvaporation(BoundingBox bounds) {
            this.bounds = new BoundingBox(bounds.minX(), bounds.minY(), bounds.minZ(),
                    bounds.maxX(), bounds.maxY(), bounds.maxZ());
            area = (long) bounds.getXSpan() * bounds.getZSpan();
            volume = area * bounds.getYSpan();
            for (int x = bounds.minX() >> 4; x <= bounds.maxX() >> 4; x++) {
                for (int z = bounds.minZ() >> 4; z <= bounds.maxZ() >> 4; z++) chunks.add(new ChunkPos(x, z));
            }
        }

        public void tick(ServerLevel level) {
            if (finished) return;
            boolean loaded = true;
            for (ChunkPos chunk : chunks) {
                // Tickets request only confirmed structure chunks; no synchronous getChunk/join.
                level.getChunkSource().addRegionTicket(EVAPORATION_TICKET, chunk, 0, ticketId);
                loaded &= level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null;
            }
            if (!loaded && ++loadingTicks < CHUNK_WAIT_TICKS) return;
            if (!loaded && loadingTicks == CHUNK_WAIT_TICKS) {
                LogUtils.getLogger().warn("Some battleground chunks could not load for evaporation at {}; continuing with available terrain",
                        bounds);
            }

            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int scanned = 0; scanned < BLOCKS_PER_TICK && cursor < volume; scanned++, cursor++) {
                long column = cursor % area;
                pos.set(bounds.minX() + (int) (column % bounds.getXSpan()),
                        bounds.maxY() - (int) (cursor / area),
                        bounds.minZ() + (int) (column / bounds.getXSpan()));
                if (!level.isOutsideBuildHeight(pos) && level.hasChunkAt(pos)) changed |= evaporate(level, pos);
            }
            if (cursor == volume) {
                // Revisit cells that scheduled liquid ticks may have refilled before
                // upstream sources were removed. Outside rivers must not hold the ritual forever.
                lastPassClean = !changed;
                finished = finishing && (lastPassClean || --finalPasses == 0);
                changed = false;
                cursor = 0;
            }
        }

        public void finish() {
            finishing = true;
        }

        public boolean isFinished() {
            return finished;
        }

        public void release(ServerLevel level) {
            for (ChunkPos chunk : chunks) {
                level.getChunkSource().removeRegionTicket(EVAPORATION_TICKET, chunk, 0, ticketId);
            }
        }

        private static boolean evaporate(ServerLevel level, BlockPos pos) {
            BlockState state = level.getBlockState(pos);
            if (level.getBlockEntity(pos) instanceof ZenioniteStairBlockEntity stair) {
                boolean left = stair.setFluid(ZenioniteStairBlockEntity.Lane.LEFT, Fluids.EMPTY.defaultFluidState());
                boolean right = stair.setFluid(ZenioniteStairBlockEntity.Lane.RIGHT, Fluids.EMPTY.defaultFluidState());
                return left || right;
            }
            if (state.getFluidState().isEmpty()) return false;

            BlockState dry;
            if (state.getBlock() instanceof LinedStairBlock) {
                dry = LinedStairBlock.withFluidState(state, Fluids.EMPTY.defaultFluidState());
            } else if (state.hasProperty(BlockStateProperties.WATERLOGGED)) {
                dry = state.setValue(BlockStateProperties.WATERLOGGED, false);
                if (dry.hasProperty(AncientWaterlogging.ANCIENT_OCEAN_LOGGED)) {
                    dry = dry.setValue(AncientWaterlogging.ANCIENT_OCEAN_LOGGED, false);
                }
            } else if (state.getBlock() instanceof LiquidBlock) {
                dry = Blocks.AIR.defaultBlockState();
            } else if (state.getBlock() instanceof BucketPickup pickup) {
                return !pickup.pickupBlock(level, pos, state).isEmpty();
            } else {
                // Aquatic plants have water as their intrinsic fluid state and cannot survive dry.
                dry = state.canBeReplaced() ? Blocks.AIR.defaultBlockState() : state;
            }
            return dry != state && level.setBlock(pos, dry, Block.UPDATE_ALL);
        }
    }

    private static List<BlockPos> coverColumns() {
        List<BlockPos> columns = new ArrayList<>();
        for (int x = -COVER_RADIUS; x <= COVER_RADIUS; x++) {
            for (int z = -COVER_RADIUS; z <= COVER_RADIUS; z++) {
                if (x != 0 || z != 0) columns.add(new BlockPos(x, 0, z));
            }
        }
        columns.sort(Comparator.comparingInt(pos -> pos.getX() * pos.getX() + pos.getZ() * pos.getZ()));
        return List.copyOf(columns);
    }

    private static void coverVisibleGround(ServerLevel level, Ritual ritual) {
        int start = Math.floorMod((ritual.ticks - 1) * COLUMNS_PER_TICK, COVER_COLUMNS.size());
        for (int offset = 0; offset < COLUMNS_PER_TICK; offset++) {
            BlockPos column = COVER_COLUMNS.get((start + offset) % COVER_COLUMNS.size());
            int x = Mth.floor(ritual.x) + column.getX();
            int z = Mth.floor(ritual.z) + column.getZ();
            if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos target = new BlockPos(x, y, z);
            if (level.getBlockState(target.below()).is(ModBlocks.CURSED_SAND_LAYER.get())) target = target.below();
            if (level.getBlockState(target.below()).is(ModBlocks.CURSED_SAND.get())) continue;
            BlockState current = level.getBlockState(target);
            if (current.is(ModBlocks.CURSED_SAND_LAYER.get())) {
                int layers = Math.min(3, current.getValue(CursedSandLayerBlock.LAYERS) + 1);
                level.setBlock(target, current.setValue(CursedSandLayerBlock.LAYERS, layers),
                        Block.UPDATE_CLIENTS);
                rememberStormSand(level, target);
            } else if (current.isAir() || current.canBeReplaced()) {
                level.setBlock(target, ModBlocks.CURSED_SAND_LAYER.get().defaultBlockState(),
                        Block.UPDATE_CLIENTS);
                rememberStormSand(level, target);
            }
        }
    }

    private static void spawnSandstorm(ServerLevel level, Ritual ritual) {
        if ((ritual.ticks & 1) != 0) return;
        BlockParticleOption particle = new BlockParticleOption(
                ParticleTypes.FALLING_DUST, ModBlocks.CURSED_SAND.get().defaultBlockState());
        level.sendParticles(particle, ritual.x, ritual.y + 3.0D, ritual.z,
                180, 5.0D, 4.0D, 5.0D, 0.18D);

        if (ritual.ticks < FINAL_FALL_TICK) for (int count = 0; count < 3; count++) {
            // A coprime stride scatters the visible rain while visiting every nearby column.
            // Three drops per two ticks keep the active entity count bounded.
            int rainIndex = ((ritual.ticks / 2 - 1) * 3 + count) * 109;
            BlockPos column = RAIN_COLUMNS.get(Math.floorMod(rainIndex, RAIN_COLUMNS.size()));
            int x = Mth.floor(ritual.x) + column.getX();
            int z = Mth.floor(ritual.z) + column.getZ();
            BlockPos spawn = new BlockPos(x, Mth.floor(ritual.y) + 10 + level.random.nextInt(4), z);
            if (level.getBlockState(spawn).isAir()) {
                FallingBlockEntity falling = FallingBlockEntity.fall(level, spawn,
                        ModBlocks.CURSED_SAND_LAYER.get().defaultBlockState());
                falling.dropItem = false;
            }
        }
    }

    /** A single five-block-wide sheet, lowered beneath any roof over the player. */
    public static void spawnFinalSand(ServerLevel level, BlockPos playerFeet) {
        int fallHeight = Math.min(playerFeet.getY() + 9, level.getMaxBuildHeight() - 1);
        for (int y = playerFeet.getY() + 2; y <= fallHeight; y++) {
            if (!level.getBlockState(new BlockPos(playerFeet.getX(), y, playerFeet.getZ())).isAir()) {
                fallHeight = y - 1;
                break;
            }
        }
        BlockPos center = new BlockPos(playerFeet.getX(), fallHeight, playerFeet.getZ());
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                BlockPos pos = center.offset(x, 0, z);
                if (!level.getBlockState(pos).isAir()) continue;
                BlockState sand = ModBlocks.CURSED_SAND.get().defaultBlockState();
                FallingBlockEntity falling = FallingBlockEntity.fall(level, pos, sand);
                falling.dropItem = false;
            }
        }
    }

    public static void finishObstructedFall(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        BlockPos source = BlockPos.containing(eye);
        while (!level.getBlockState(source).isAir() && source.getY() < level.getMaxBuildHeight()) {
            source = source.above();
        }
        FallingBlockEntity falling = FallingBlockEntity.fall(level, source,
                ModBlocks.CURSED_SAND.get().defaultBlockState());
        falling.dropItem = false;
        // Entity overlap supplies the last falling block without replacing the obstruction.
        falling.setPos(eye.x, eye.y - 0.25D, eye.z);
        falling.setStartPos(BlockPos.containing(eye));
    }

    private static final class Ritual {
        private final BlockPos portalCenter;
        private final double x;
        private final double y;
        private final double z;
        private final ResourceKey<Level> dimension;
        private int ticks;
        private final float initialPitch;
        private final float yaw;
        private boolean finalBlockSpawned;
        private boolean buried;
        private final ChunkPos arrivalChunk;
        private BlockPos arrival;
        private CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>> pendingArrival;
        private final RuinEvaporation evaporation;
        private final Set<Long> stormSand = new HashSet<>();

        private Ritual(ServerPlayer player, BlockPos portalCenter) {
            this.dimension = player.level().dimension();
            this.portalCenter = portalCenter.immutable();
            this.x = player.getX();
            this.y = player.getY();
            this.z = player.getZ();
            this.initialPitch = player.getXRot();
            this.yaw = player.getYRot();
            BoundingBox bounds = battlegroundBounds(player.serverLevel(), portalCenter);
            this.evaporation = bounds == null ? null : new RuinEvaporation(bounds);
            BlockPos origin = player.getServer().overworld().getSharedSpawnPos();
            this.arrivalChunk = new ChunkPos(new BlockPos(
                    origin.getX() + player.getRandom().nextInt(2_000_001) - 1_000_000, 0,
                    origin.getZ() + player.getRandom().nextInt(2_000_001) - 1_000_000));
        }

        private void prepareArrival(ServerPlayer player) {
            ServerLevel target = player.getServer().getLevel(ModDimensions.ENDLESS_SANDS_LEVEL);
            if (target == null) return;
            var source = target.getChunkSource();
            source.addRegionTicket(ARRIVAL_TICKET, arrivalChunk, 1, player.getUUID());
            if (arrival != null) return;
            if (pendingArrival == null) {
                ChunkHolder holder = ((BattlegroundChunkMapAccessor) source.chunkMap)
                        .endlessSands$updatingChunk(arrivalChunk.toLong());
                if (holder == null || holder.getTicketLevel() > ChunkLevel.byStatus(ChunkStatus.FULL)) return;
                pendingArrival = holder.getOrScheduleFuture(ChunkStatus.FULL, source.chunkMap);
                return;
            }
            if (!pendingArrival.isDone()) return;
            try {
                ChunkAccess chunk = pendingArrival.join().left().orElse(null);
                if (chunk != null) {
                    int x = arrivalChunk.getMiddleBlockX();
                    int z = arrivalChunk.getMiddleBlockZ();
                    arrival = new BlockPos(x, target.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                }
            } catch (RuntimeException error) {
                LogUtils.getLogger().error("Could not prepare ritual arrival; retrying", error);
            }
            pendingArrival = null;
        }

        private void releaseArrival(ServerPlayer player) {
            ServerLevel source = player.getServer().getLevel(dimension);
            if (source != null && evaporation != null) evaporation.release(source);
            ServerLevel target = player.getServer().getLevel(ModDimensions.ENDLESS_SANDS_LEVEL);
            if (target != null) target.getChunkSource().removeRegionTicket(ARRIVAL_TICKET, arrivalChunk, 1, player.getUUID());
        }
    }
}
