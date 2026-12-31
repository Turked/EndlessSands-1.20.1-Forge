package net.MechGaming.EndlessSands.worldgen;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.MechGaming.EndlessSands.block.custom.LinedStairBlock;
import net.MechGaming.EndlessSands.block.entity.LinedStairBlockEntity;
import net.MechGaming.EndlessSands.block.entity.ZenionitePortalFrameBlockEntity;
import net.MechGaming.EndlessSands.block.entity.ZenioniteStairBlockEntity;
import net.MechGaming.EndlessSands.block.entity.ZenioniteStairBlockEntity.Lane;
import net.MechGaming.EndlessSands.entity.custom.BlueprintEntity;
import net.MechGaming.EndlessSands.fluid.BattlegroundLiquidEvaporation;
import net.MechGaming.EndlessSands.network.ModMessages;
import net.MechGaming.EndlessSands.network.packet.RuinsHighlightsS2CPacket;
import net.MechGaming.EndlessSands.util.AncientWaterlogging;
import net.MechGaming.EndlessSands.util.FarOffVoiceQuest;
import net.MechGaming.EndlessSands.util.LinedStairData;
import net.MechGaming.EndlessSands.worldgen.structure.BattlegroundRuinsStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Checks the reserved battleground's channels without loading terrain. */
@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID)
public final class BattlegroundBlueprints {
    private static final String UPGRADED = EndlessSands.MOD_ID + "_channel_blueprints_v1";
    private static final Set<String> STAIR_PROPERTIES = Set.of("facing", "half");
    private static final ResourceLocation RED_SANDSTONE_STAIRS =
            ResourceLocation.fromNamespaceAndPath("minecraft", "red_sandstone_stairs");
    private static final List<BlockPos> OLD_BARREL_LOCATIONS = List.of(
            new BlockPos(43, 6, 47), new BlockPos(43, 6, 39), new BlockPos(50, 6, 46));
    private static final Map<ServerLevel, TemplateLayout> TEMPLATES = new WeakHashMap<>();
    private static final Map<ServerLevel, Map<BattlegroundJourneyData.Plan, SiteLayout>> SITES = new WeakHashMap<>();
    private static final Map<ServerPlayer, RuinsHighlightsS2CPacket> SENT_HIGHLIGHTS = new WeakHashMap<>();
    private static final RuinsHighlightsS2CPacket EMPTY_HIGHLIGHTS = new RuinsHighlightsS2CPacket(List.of(), List.of());

    private BattlegroundBlueprints() { }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || BattlegroundRuinsEditor.isEnabled() || level.getGameTime() % 20 != 0) return;
        var journey = BattlegroundJourneyEvents.isSiteReady(level) ? BattlegroundJourneyData.currentPlan(level) : null;
        var nearby = new HashMap<BattlegroundJourneyData.Plan, List<ServerPlayer>>();
        for (ServerPlayer player : level.players()) {
            BlockPos pos = player.blockPosition();
            BattlegroundJourneyData.Plan plan = null;
            if (journey != null && closeTo(pos, journey.centerX(), journey.centerZ())
                    && FarOffVoiceQuest.hasReachedRuins(player)) {
                plan = journey;
            } else {
                BlockPos command = BattlegroundLiquidEvaporation.nearestCommandPortal(level, pos).orElse(null);
                if (command != null && closeTo(pos, command.getX(), command.getZ())) plan = commandPlan(command);
            }
            if (plan == null) sendHighlights(player, EMPTY_HIGHLIGHTS);
            else nearby.computeIfAbsent(plan, key -> new ArrayList<>()).add(player);
        }
        for (var entry : nearby.entrySet()) {
            var plan = entry.getKey();
            if (repairsRetired(level, plan)) {
                entry.getValue().forEach(player -> sendHighlights(player, EMPTY_HIGHLIGHTS));
                continue;
            }
            RepairStatus repair = checkActiveSite(level, plan);
            var highlights = site(level, plan).highlights();
            for (ServerPlayer player : entry.getValue()) {
                sendHighlights(player, highlights);
                if (plan.equals(journey) && repair.complete()) FarOffVoiceQuest.restoredBattlegrounds(player);
            }
        }
    }

    private static boolean closeTo(BlockPos pos, int x, int z) {
        return Math.abs((long) pos.getX() - x) <= 96 && Math.abs((long) pos.getZ() - z) <= 96;
    }

    static BattlegroundJourneyData.Plan commandPlan(BlockPos center) {
        return new BattlegroundJourneyData.Plan(center.getX(), center.getZ(), center.getY(), Direction.NORTH, true);
    }

    public static void retireRepairs(ServerLevel level, BlockPos center, BoundingBox bounds) {
        var data = upgrades(level);
        if (data.retiredSites.putIfAbsent(center.immutable(), bounds) != null) return;
        data.setDirty();
        level.getEntitiesOfClass(BlueprintEntity.class, AABB.of(bounds),
                guide -> bounds.isInside(guide.blockPosition())).forEach(BlueprintEntity::discard);
        for (ServerPlayer player : level.players()) {
            var highlights = SENT_HIGHLIGHTS.get(player);
            if (highlights != null && (highlights.slots().stream().anyMatch(slot -> bounds.isInside(slot.pos()))
                    || highlights.openings().stream().anyMatch(bounds::isInside))) {
                sendHighlights(player, EMPTY_HIGHLIGHTS);
            }
        }
    }

    public static void resumeRepairs(ServerLevel level, BlockPos center) {
        var data = upgrades(level);
        if (data.retiredSites.remove(center) != null) data.setDirty();
    }

    @SubscribeEvent
    public static void skipRetiredBlueprints(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof BlueprintEntity guide && event.getLevel() instanceof ServerLevel level
                && !BattlegroundRuinsEditor.isEnabled()
                && upgrades(level).retiredSites.values().stream().anyMatch(bounds -> bounds.isInside(guide.blockPosition()))) {
            event.setCanceled(true);
        }
    }

    private static boolean repairsRetired(ServerLevel level, BattlegroundJourneyData.Plan plan) {
        BlockPos center = new BlockPos(plan.centerX(), plan.floorY(), plan.centerZ());
        if (upgrades(level).retiredSites.containsKey(center)) return true;
        // Import a completed sacrifice from saves that predate retired repairs.
        if (level.hasChunksAt(center.offset(-8, 0, -8), center.offset(8, 0, 8))
                && ZenionitePortalFrameBlockEntity.isSacrificeComplete(level, center)) {
            retireRepairs(level, center, plan.structureBounds());
            return true;
        }
        return false;
    }

    public static void setStairExcluded(ServerLevel level, BlockPos pos, boolean excluded) {
        if (BattlegroundRuinsEditor.isEnabled()) return;
        UpgradeData data = upgrades(level);
        boolean changed = excluded ? data.excludedStairs.add(pos.asLong()) : data.excludedStairs.remove(pos.asLong());
        if (changed) {
            data.setDirty();
            SITES.remove(level);
        }
    }

    private static void sendHighlights(ServerPlayer player, RuinsHighlightsS2CPacket highlights) {
        if (!highlights.equals(SENT_HIGHLIGHTS.getOrDefault(player, EMPTY_HIGHLIGHTS))) {
            ModMessages.sendToPlayer(highlights, player);
            if (highlights.equals(EMPTY_HIGHLIGHTS)) SENT_HIGHLIGHTS.remove(player);
            else SENT_HIGHLIGHTS.put(player, highlights);
        }
    }

    @SubscribeEvent
    public static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) SENT_HIGHLIGHTS.remove(player);
    }

    private static SiteLayout site(ServerLevel level, BattlegroundJourneyData.Plan plan) {
        return SITES.computeIfAbsent(level, key -> new HashMap<>())
                .computeIfAbsent(plan, key -> placeLayout(template(level), key, upgrades(level).excludedStairs));
    }

    public static RepairStatus checkSite(ServerLevel level, BattlegroundJourneyData.Plan plan) {
        if (repairsRetired(level, plan)) return new RepairStatus(false, Set.of(), Set.of());
        return checkActiveSite(level, plan);
    }

    private static RepairStatus checkActiveSite(ServerLevel level, BattlegroundJourneyData.Plan plan) {
        SiteLayout site = site(level, plan);
        if (site.oldBarrelPending) removeOldRepairBarrel(level, site);
        var red = new HashSet<BlockPos>();
        var yellow = new HashSet<BlockPos>();
        boolean complete = !site.chunks().isEmpty();
        for (var entry : site.chunks().entrySet()) {
            ChunkPos pos = entry.getKey();
            var chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
            if (chunk == null) {
                complete = false;
                continue;
            }
            boolean entitiesReady = level.isPositionEntityTicking(pos.getWorldPosition());
            for (StairSlot slot : entry.getValue().stairs()) {
                BlockState state = chunk.getBlockState(slot.pos());
                if (BlueprintEntity.matchesRequiredState(state, slot.required(), slot.properties())) {
                    if (chunk.getBlockEntity(slot.pos()) instanceof LinedStairBlockEntity stair) {
                        ResourceLocation material = stair.getOriginalStairId();
                        if (!slot.material().equals(material) && (material.equals(LinedStairData.FALLBACK_STAIR_ID)
                                || material.equals(RED_SANDSTONE_STAIRS))) {
                            stair.setOriginalStairId(slot.material());
                        }
                    }
                    continue;
                }
                complete = false;
                if (BlueprintEntity.isOpenSlot(state)) {
                    if (entitiesReady) ensureHologram(level, slot);
                } else {
                    yellow.add(slot.pos());
                }
            }
            for (BlockPos opening : entry.getValue().openings()) {
                if (!chunk.getBlockState(opening).getCollisionShape(level, opening).isEmpty()) red.add(opening);
            }
        }
        return new RepairStatus(complete && red.isEmpty(), Set.copyOf(red), Set.copyOf(yellow));
    }

    private static void removeOldRepairBarrel(ServerLevel level, SiteLayout site) {
        boolean allLoaded = true;
        for (BlockPos local : OLD_BARREL_LOCATIONS) {
            BlockPos pos = worldPos(local, site.plan.templateOrigin(), site.plan.rotation());
            LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) {
                allLoaded = false;
            } else if (chunk.getBlockEntity(pos) instanceof BarrelBlockEntity barrel
                    && Component.translatable("container.endlesssands.battleground_supplies").equals(barrel.getCustomName())) {
                level.removeBlock(pos, false);
            }
        }
        site.oldBarrelPending = !allLoaded;
    }

    public static int excavate(ServerLevel level, BattlegroundJourneyData.Plan plan, boolean restore) {
        TemplateLayout template = template(level);
        BlockPos origin = plan.templateOrigin();
        Rotation rotation = plan.rotation();
        int changed = 0;
        int clearFlags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
        for (BlockPos local : template.clearance()) {
            BlockPos pos = worldPos(local, origin, rotation);
            if (clearExcavationBlock(level, pos, template.protectedSources().contains(local), clearFlags)) {
                changed++;
            }
        }
        var site = site(level, plan);
        var liveExclusions = upgrades(level).excludedStairs;
        removeOldRepairBarrel(level, site);
        for (StairSlot local : template.stairs()) {
            if (!template.explicitGaps().contains(local.pos())) continue;
            StairSlot slot = local.at(origin, rotation);
            if (liveExclusions.contains(slot.pos().asLong())) continue;
            BlockState current = level.getBlockState(slot.pos());
            if (!BlueprintEntity.matchesRequiredState(current, slot.required(), slot.properties())
                    && !current.is(slot.required().getBlock())
                    && clearExcavationBlock(level, slot.pos(), template.protectedSources().contains(local.pos()), clearFlags)) {
                changed++;
            }
        }
        var bounds = level.getStructureManager().getOrCreate(BattlegroundRuinsStructure.TEMPLATE)
                .getBoundingBox(new StructurePlaceSettings().setRotation(rotation), origin);
        changed += clearAboveRuins(level, bounds, clearFlags);
        changed += drainLoggedBlocks(level, template, origin, rotation, bounds, clearFlags);
        if (!restore) return changed;

        for (BlockPos local : template.excluded()) {
            BlockPos pos = worldPos(local, origin, rotation);
            if (level.getBlockState(pos).is(ModBlocks.LINED_STAIRS.get())
                    && level.setBlock(pos, Blocks.AIR.defaultBlockState(), clearFlags)) changed++;
        }
        for (StairSlot local : template.stairs()) {
            StairSlot slot = local.at(origin, rotation);
            if (liveExclusions.contains(slot.pos().asLong())) {
                if (level.getBlockState(slot.pos()).is(ModBlocks.LINED_STAIRS.get())
                        && level.setBlock(slot.pos(), Blocks.AIR.defaultBlockState(), clearFlags)) changed++;
                continue;
            }
            BlockState current = level.getBlockState(slot.pos());
            boolean matches = BlueprintEntity.matchesRequiredState(current, slot.required(), slot.properties());
            if (!matches && level.setBlock(slot.pos(), slot.required(), Block.UPDATE_ALL)) changed++;
            if (level.getBlockEntity(slot.pos()) instanceof LinedStairBlockEntity stair) {
                stair.setOriginalStairId(slot.material());
            }
            if (!matches || template.explicitGaps().contains(local.pos())) {
                level.getEntitiesOfClass(BlueprintEntity.class, new AABB(slot.pos()),
                        guide -> guide.blockPosition().equals(slot.pos())
                                && guide.isCompletedBy(level.getBlockState(slot.pos())))
                        .forEach(BlueprintEntity::discard);
            }
        }
        return changed;
    }

    private static boolean clearExcavationBlock(ServerLevel level, BlockPos pos, boolean protectedSource, int flags) {
        var state = level.getBlockState(pos);
        return !state.isAir() && !(protectedSource && state.getFluidState().isSource())
                && !state.is(ModBlocks.ZENIONITE_PORTAL.get()) && !state.is(ModBlocks.ZENIONITE_SACRIFICE_HOLDER.get())
                && !state.is(ModBlocks.DRAGON_EGG_LEFT_HALF.get()) && !state.is(ModBlocks.DRAGON_EGG_RIGHT_HALF.get())
                && level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);
    }

    private static int clearAboveRuins(ServerLevel level, BoundingBox bounds, int flags) {
        int changed = 0;
        var pos = new BlockPos.MutableBlockPos();
        // WORLD_SURFACE includes fluids and non-solid blocks, and skips empty sky.
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                var chunk = level.getChunk(x >> 4, z >> 4);
                int top = Math.min(level.getMaxBuildHeight() - 1,
                        chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15));
                for (int y = top; y > bounds.maxY(); y--) {
                    if (clearExcavationBlock(level, pos.set(x, y, z), false, flags)) changed++;
                }
            }
        }
        return changed;
    }

    private static int drainLoggedBlocks(ServerLevel level, TemplateLayout template, BlockPos origin, Rotation rotation,
                                         BoundingBox bounds, int flags) {
        var protectedSources = new HashSet<BlockPos>();
        template.protectedSources().forEach(local -> protectedSources.add(worldPos(local, origin, rotation)));
        var protectedLanes = new HashMap<BlockPos, Set<Lane>>();
        template.sourceLanes().forEach((local, lanes) -> protectedLanes.put(worldPos(local, origin, rotation), lanes));

        int changed = 0;
        for (BlockPos pos : BlockPos.betweenClosed(bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX(), bounds.maxY(), bounds.maxZ())) {
            var state = level.getBlockState(pos);
            if (state.is(ModBlocks.ZENIONITE_STAIRS.get())) {
                if (level.getBlockEntity(pos) instanceof ZenioniteStairBlockEntity stair) {
                    boolean drained = false;
                    Set<Lane> authored = protectedLanes.getOrDefault(pos, Set.of());
                    for (Lane lane : Lane.values()) {
                        if (stair.getFluid(lane).isSource() && (protectedSources.contains(pos) || authored.contains(lane))) {
                            continue;
                        }
                        drained |= stair.setFluid(lane, Fluids.EMPTY.defaultFluidState());
                    }
                    if (drained) changed++;
                }
            } else if (state.is(ModBlocks.LINED_STAIRS.get())
                    || state.hasProperty(BlockStateProperties.WATERLOGGED) && state.getValue(BlockStateProperties.WATERLOGGED)) {
                var fluid = state.getFluidState();
                if (fluid.isEmpty() || (fluid.isSource() && protectedSources.contains(pos))) continue;
                if (level.setBlock(pos, dryState(state), flags)) changed++;
            }
        }
        return changed;
    }

    private static BlockState dryState(BlockState state) {
        if (state.is(ModBlocks.LINED_STAIRS.get())) {
            return LinedStairBlock.withFluidState(state, Fluids.EMPTY.defaultFluidState());
        }
        BlockState dry = state.setValue(BlockStateProperties.WATERLOGGED, false);
        return AncientWaterlogging.canContain(state) ? AncientWaterlogging.withFluid(state, Fluids.EMPTY.defaultFluidState()) : dry;
    }

    private static void ensureHologram(ServerLevel level, StairSlot slot) {
        BlockPos pos = slot.pos();
        if (level.getEntitiesOfClass(BlueprintEntity.class, new AABB(pos),
                entity -> entity.blockPosition().equals(pos)).isEmpty()) {
            BlueprintEntity.place(level, pos, slot.projected(), slot.required(),
                    slot.properties().toArray(String[]::new)).setOriginalStair(slot.material());
        }
    }

    private static TemplateLayout template(ServerLevel level) {
        return TEMPLATES.computeIfAbsent(level, BattlegroundBlueprints::readTemplate);
    }

    private static UpgradeData upgrades(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(UpgradeData::load, UpgradeData::new, UPGRADED);
    }

    private static TemplateLayout readTemplate(ServerLevel level) {
        var template = level.getStructureManager().getOrCreate(BattlegroundRuinsStructure.TEMPLATE);
        CompoundTag saved = template.save(new CompoundTag());
        var blocks = level.holderLookup(Registries.BLOCK);
        var stairs = new LinkedHashMap<BlockPos, StairSlot>();
        var explicitGaps = new HashSet<BlockPos>();
        var excluded = new HashSet<BlockPos>();
        var openings = new HashSet<BlockPos>();
        var clearance = new ArrayList<BlockPos>();
        var protectedSources = new HashSet<BlockPos>();
        var sourceLanes = new HashMap<BlockPos, Set<Lane>>();
        for (Tag entry : saved.getList("entities", Tag.TAG_COMPOUND)) {
            CompoundTag entity = (CompoundTag) entry;
            CompoundTag nbt = entity.getCompound("nbt");
            if (!nbt.getString("id").equals(EndlessSands.MOD_ID + ":blueprint")
                    || nbt.contains("LegacyBlockState", Tag.TAG_COMPOUND)) continue;
            BlockPos pos = readPos(entity, "blockPos");
            BlockState projected = NbtUtils.readBlockState(blocks, nbt.getCompound("BlockState"));
            BlockState required = nbt.contains("RequiredState", Tag.TAG_COMPOUND)
                    ? NbtUtils.readBlockState(blocks, nbt.getCompound("RequiredState")) : projected;
            var properties = new HashSet<String>();
            for (Tag property : nbt.getList("MatchProperties", Tag.TAG_STRING)) {
                properties.add(property.getAsString());
            }
            ResourceLocation material = nbt.contains(BlueprintEntity.ORIGINAL_STAIR_TAG, Tag.TAG_STRING)
                    ? LinedStairData.validateId(ResourceLocation.tryParse(nbt.getString(BlueprintEntity.ORIGINAL_STAIR_TAG)))
                    : pos.getZ() < BattlegroundRuinsStructure.PORTAL_CENTER.getZ()
                            ? RED_SANDSTONE_STAIRS : LinedStairData.FALLBACK_STAIR_ID;
            var slot = new StairSlot(pos, projected, required, Set.copyOf(properties), material);
            stairs.put(pos, slot);
            explicitGaps.add(pos);
            if (required.getFluidState().isSource()) protectedSources.add(pos);
        }

        ListTag palette = saved.getList("palette", Tag.TAG_COMPOUND);
        if (palette.isEmpty() && saved.contains("palettes", Tag.TAG_LIST)) {
            palette = saved.getList("palettes", Tag.TAG_LIST).getList(0);
        }
        List<BlockState> states = palette.stream()
                .map(tag -> NbtUtils.readBlockState(blocks, (CompoundTag) tag)).toList();
        ListTag placed = saved.getList("blocks", Tag.TAG_COMPOUND);
        for (Tag entry : placed) {
            CompoundTag block = (CompoundTag) entry;
            BlockState state = states.get(block.getInt("state"));
            if (state.is(Blocks.DISPENSER)) {
                protectedSources.add(readPos(block, "pos").relative(state.getValue(DispenserBlock.FACING)));
            }
            if (state.getFluidState().isSource()) {
                protectedSources.add(readPos(block, "pos"));
            } else if (state.is(ModBlocks.ZENIONITE_STAIRS.get()) && block.contains("nbt", Tag.TAG_COMPOUND)) {
                var lanes = EnumSet.noneOf(Lane.class);
                for (Lane lane : Lane.values()) {
                    if (ZenioniteStairBlockEntity.getSavedFluid(block.getCompound("nbt"), lane).isSource()) lanes.add(lane);
                }
                if (!lanes.isEmpty()) sourceLanes.put(readPos(block, "pos"), Set.copyOf(lanes));
            }
            if (state.isAir() || state.is(ModBlocks.MARKED_STRUCTURE_VOID.get())) {
                BlockPos pos = readPos(block, "pos");
                clearance.add(pos);
                if (!state.isAir()) openings.add(pos);
            }
            if (state.is(ModBlocks.LINED_STAIRS.get())) {
                BlockPos pos = readPos(block, "pos");
                if (LinedStairData.isBlueprintExcluded(block.getCompound("nbt").getCompound("ForgeData"))) {
                    excluded.add(pos);
                    continue;
                }
                ResourceLocation material = LinedStairData.validateId(ResourceLocation.tryParse(
                        block.getCompound("nbt").getString(LinedStairData.ORIGINAL_STAIR_TAG)));
                stairs.putIfAbsent(pos, new StairSlot(pos, state, state, STAIR_PROPERTIES, material));
            }
        }

        excluded.forEach(stairs::remove);
        explicitGaps.removeAll(excluded);
        clearance.removeIf(stairs::containsKey);
        openings.removeAll(stairs.keySet());
        return new TemplateLayout(List.copyOf(stairs.values()), Set.copyOf(openings),
                List.copyOf(clearance), Set.copyOf(explicitGaps), Set.copyOf(excluded), Set.copyOf(protectedSources),
                Map.copyOf(sourceLanes));
    }

    private static BlockPos readPos(CompoundTag tag, String key) {
        ListTag pos = tag.getList(key, Tag.TAG_INT);
        return new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2));
    }

    private static SiteLayout placeLayout(TemplateLayout layout, BattlegroundJourneyData.Plan plan,
                                         Set<Long> excludedStairs) {
        BlockPos origin = plan.templateOrigin();
        Rotation rotation = plan.rotation();
        var chunks = new HashMap<ChunkPos, ChannelChunk>();
        var requirements = new ArrayList<RuinsHighlightsS2CPacket.Requirement>();
        var openings = new ArrayList<BlockPos>();
        for (StairSlot local : layout.stairs()) {
            StairSlot slot = local.at(origin, rotation);
            if (excludedStairs.contains(slot.pos().asLong())) continue;
            chunks.computeIfAbsent(new ChunkPos(slot.pos()), key -> new ChannelChunk()).stairs().add(slot);
            requirements.add(new RuinsHighlightsS2CPacket.Requirement(slot.pos(), slot.required(), slot.properties()));
        }
        for (BlockPos local : layout.openings()) {
            BlockPos pos = worldPos(local, origin, rotation);
            chunks.computeIfAbsent(new ChunkPos(pos), key -> new ChannelChunk()).openings().add(pos);
            openings.add(pos);
        }
        return new SiteLayout(plan, chunks,
                new RuinsHighlightsS2CPacket(List.copyOf(openings), List.copyOf(requirements)));
    }

    private static BlockPos worldPos(BlockPos local, BlockPos origin, Rotation rotation) {
        return StructureTemplate.transform(local, Mirror.NONE, rotation, BlockPos.ZERO).offset(origin);
    }

    public record RepairStatus(boolean complete, Set<BlockPos> red, Set<BlockPos> yellow) { }

    private record StairSlot(BlockPos pos, BlockState projected, BlockState required, Set<String> properties,
                             ResourceLocation material) {
        private StairSlot at(BlockPos origin, Rotation rotation) {
            return new StairSlot(worldPos(pos, origin, rotation), projected.rotate(rotation),
                    required.rotate(rotation), properties, material);
        }
    }

    private record TemplateLayout(List<StairSlot> stairs, Set<BlockPos> openings,
                                  List<BlockPos> clearance, Set<BlockPos> explicitGaps, Set<BlockPos> excluded,
                                  Set<BlockPos> protectedSources, Map<BlockPos, Set<Lane>> sourceLanes) { }

    private static final class SiteLayout {
        private final BattlegroundJourneyData.Plan plan;
        private final Map<ChunkPos, ChannelChunk> chunks;
        private final RuinsHighlightsS2CPacket highlights;
        private boolean oldBarrelPending = true;

        private SiteLayout(BattlegroundJourneyData.Plan plan, Map<ChunkPos, ChannelChunk> chunks,
                           RuinsHighlightsS2CPacket highlights) {
            this.plan = plan;
            this.chunks = chunks;
            this.highlights = highlights;
        }

        private Map<ChunkPos, ChannelChunk> chunks() { return chunks; }
        private RuinsHighlightsS2CPacket highlights() { return highlights; }
    }

    private record ChannelChunk(List<StairSlot> stairs, List<BlockPos> openings) {
        private ChannelChunk() {
            this(new ArrayList<>(), new ArrayList<>());
        }
    }

    private static final class UpgradeData extends SavedData {
        private final Set<Long> excludedStairs = new HashSet<>();
        private final Map<BlockPos, BoundingBox> retiredSites = new HashMap<>();

        private static UpgradeData load(CompoundTag tag) {
            var data = new UpgradeData();
            for (long stair : tag.getLongArray("ExcludedStairs")) data.excludedStairs.add(stair);
            for (Tag entry : tag.getList("RetiredSites", Tag.TAG_COMPOUND)) {
                var site = (CompoundTag) entry;
                int[] bounds = site.getIntArray("Bounds");
                if (bounds.length == 6) data.retiredSites.put(BlockPos.of(site.getLong("Center")),
                        new BoundingBox(bounds[0], bounds[1], bounds[2], bounds[3], bounds[4], bounds[5]));
            }
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            tag.putLongArray("ExcludedStairs", this.excludedStairs.stream().mapToLong(Long::longValue).toArray());
            var sites = new ListTag();
            retiredSites.forEach((center, bounds) -> {
                var site = new CompoundTag();
                site.putLong("Center", center.asLong());
                site.putIntArray("Bounds", new int[]{bounds.minX(), bounds.minY(), bounds.minZ(),
                        bounds.maxX(), bounds.maxY(), bounds.maxZ()});
                sites.add(site);
            });
            tag.put("RetiredSites", sites);
            return tag;
        }
    }
}
