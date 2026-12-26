package net.MechGaming.EndlessSands.fluid;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.custom.LinedStairBlock;
import net.MechGaming.EndlessSands.block.custom.ZenioniteStairBlock;
import net.MechGaming.EndlessSands.block.entity.ZenioniteStairBlockEntity;
import net.MechGaming.EndlessSands.block.entity.ZenioniteStairBlockEntity.Lane;
import net.MechGaming.EndlessSands.item.ModItems;
import net.MechGaming.EndlessSands.util.AncientWaterlogging;
import net.MechGaming.EndlessSands.util.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.furnace.FurnaceFuelBurnTimeEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID)
public final class FluidConversion {
    private static final int BLOCKS_PER_TICK = 256;
    private static final int MAX_SOURCE_BLOCKS = 8;

    private FluidConversion() { }

    /** Check contact before movement, including liquids stored inside a host block. */
    public static void tryConvert(ItemEntity item) {
        // If item isn't proper return
        if (!(item.level() instanceof ServerLevel level) || item.isRemoved()) return;

        // If item was dropped by a slain mob return
        if (isMobDrop(item)){
            return;
        }

        // The rest
        ItemStack stack = item.getItem();
        boolean lava = stack.is(Items.NETHER_STAR);
        if (!lava && !stack.is(ModTags.Items.ELDER_EYES)) return;
        for (BlockPos pos : BlockPos.betweenClosedStream(item.getBoundingBox()).toList()) {
            if (!level.hasChunkAt(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (level.getBlockEntity(pos) instanceof ZenioniteStairBlockEntity stair) {
                for (Lane lane : Lane.values()) {
                    if (touchesLane(item.getBoundingBox(), pos, state, lane)
                            && convertSource(item, level, pos, state, stair.getFluid(lane), lava, lane)) return;
                }
            } else if (convertSource(item, level, pos, state, state.getFluidState(), lava, null)) return;
        }
    }

    private static boolean convertSource(ItemEntity item, ServerLevel level, BlockPos pos,
                                         BlockState state, FluidState fluid, boolean lava, @Nullable Lane lane) {
        if (!isOriginal(fluid, lava) || !fluid.isSource()
                || item.getBoundingBox().minY >= pos.getY() + fluid.getHeight(level, pos)) return false;
        Source touched = new Source(pos.immutable(), state, fluid, lane);
        List<Source> sources = connectedSources(level, touched, lava);
        if (sources == null) return false;
        for (int i = 0; i < sources.size(); i++) {
            Source source = sources.get(i);
            if (!replace(level, source.pos, source.state, source.fluid, lava, source.lane)) {
                // A host refusing conversion must not leave half of a pool converted.
                for (int changed = 0; changed < i; changed++) sources.get(changed).restore(level);
                return false;
            }
        }
        ItemStack stack = item.getItem();
        stack.shrink(1);
        if (stack.isEmpty()) item.discard();
        else item.setItem(stack);
        ConversionData data = ConversionData.get(level);
        for (Source source : sources) {
            data.enqueue(new Frontier(source.pos, lava, true, source.lane, null, null, false));
        }
        return true;
    }

    /** Check the whole source pool before changing any liquid or consuming the item. */
    @Nullable
    private static List<Source> connectedSources(ServerLevel level, Source touched, boolean lava) {
        ArrayDeque<Source> pending = new ArrayDeque<>();
        Set<Source> visited = new HashSet<>();
        Set<BlockPos> sourceBlocks = new HashSet<>();
        List<Source> sources = new ArrayList<>();
        pending.add(touched);
        while (!pending.isEmpty()) {
            Source source = pending.removeFirst();
            if (!visited.add(source)) continue;
            sourceBlocks.add(source.pos);
            if (sourceBlocks.size() > MAX_SOURCE_BLOCKS) return null;
            sources.add(source);
            Direction laneSide = source.lane == null ? null
                    : ZenioniteStairBlock.worldSideForLane(source.state, source.lane);
            for (Direction direction : Direction.values()) {
                if (source.lane != null && !ZenioniteStairBlock.canLaneSpreadToward(
                        source.state, source.lane, direction)) continue;
                BlockPos neighbor = source.pos.relative(direction);
                // Do not accept part of a pool whose remaining sources cannot yet be checked.
                if (!level.hasChunkAt(neighbor)) return null;
                BlockState state = level.getBlockState(neighbor);
                if (level.getBlockEntity(neighbor) instanceof ZenioniteStairBlockEntity stair) {
                    Lane target = connectedLane(state, direction, laneSide);
                    for (Lane lane : Lane.values()) {
                        if (target == null || lane == target) {
                            addSource(pending, neighbor, state, stair.getFluid(lane), lava, lane);
                        }
                    }
                } else {
                    addSource(pending, neighbor, state, state.getFluidState(), lava, null);
                }
            }
        }
        return sources;
    }

    private static void addSource(ArrayDeque<Source> pending, BlockPos pos, BlockState state,
                                  FluidState fluid, boolean lava, @Nullable Lane lane) {
        if (isOriginal(fluid, lava) && fluid.isSource()) {
            pending.addLast(new Source(pos, state, fluid, lane));
        }
    }

    @Nullable
    private static Lane connectedLane(BlockState state, @Nullable Direction movement,
                                      @Nullable Direction worldLaneSide) {
        return movement == null ? null : worldLaneSide == null
                ? ZenioniteStairBlock.laneForExactWorldSide(state, movement.getOpposite())
                : ZenioniteStairBlock.laneForFlow(state, movement, worldLaneSide);
    }

    private static boolean touchesLane(AABB bounds, BlockPos pos, BlockState state, Lane lane) {
        return switch (ZenioniteStairBlock.worldSideForLane(state, lane)) {
            case WEST -> bounds.minX < pos.getX() + 0.5D;
            case EAST -> bounds.maxX > pos.getX() + 0.5D;
            case NORTH -> bounds.minZ < pos.getZ() + 0.5D;
            case SOUTH -> bounds.maxZ > pos.getZ() + 0.5D;
            default -> false;
        };
    }

    @SubscribeEvent
    public static void levelTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level) {
            advanceConversions(level);
        }
    }

    public static void advanceConversions(ServerLevel level) {
        ConversionData data = ConversionData.get(level);
        ArrayDeque<Frontier> queue = data.pending;
        if (queue.isEmpty()) return;
        // A shared level budget keeps large waterfalls/multiple thrown items from stalling a tick.
        for (int count = 0; count < BLOCKS_PER_TICK && !queue.isEmpty(); count++) {
            Frontier frontier = queue.removeFirst();
            if (!level.hasChunkAt(frontier.pos)) {
                queue.addLast(frontier); // Resume when loaded; never discard the edge of a waterfall.
                continue;
            }
            data.queued.remove(frontier);
            data.setDirty();
            if (!frontier.converted) {
                convertFlow(level, data, frontier.pos, frontier.lava, frontier.movement, frontier.worldLaneSide,
                        frontier.reachSource);
                continue;
            }
            BlockState state = level.getBlockState(frontier.pos);
            FluidState fluid = storedFluid(level, frontier.pos, state, frontier.lane);
            if (!fluid.getType().isSame(replacementFluid(frontier.lava))) continue;
            Direction laneSide = frontier.lane == null ? null
                    : ZenioniteStairBlock.worldSideForLane(state, frontier.lane);
            for (Direction direction : Direction.values()) {
                if (frontier.lane != null && !ZenioniteStairBlock.canLaneSpreadToward(
                        state, frontier.lane, direction)) continue;
                BlockPos neighbor = frontier.pos.relative(direction);
                if (!level.hasChunkAt(neighbor)) {
                    data.enqueue(new Frontier(neighbor, frontier.lava, false, null, direction, laneSide, !fluid.isSource()));
                    continue;
                }
                convertFlow(level, data, neighbor, frontier.lava, direction, laneSide, !fluid.isSource());
            }
            level.updateNeighborsAt(frontier.pos, state.getBlock());
        }
    }

    private static void convertFlow(ServerLevel level, ConversionData data, BlockPos pos, boolean lava,
                                    @Nullable Direction movement, @Nullable Direction worldLaneSide, boolean reachSource) {
        BlockState state = level.getBlockState(pos);
        if (level.getBlockEntity(pos) instanceof ZenioniteStairBlockEntity stair) {
            Lane target = connectedLane(state, movement, worldLaneSide);
            for (Lane lane : Lane.values()) {
                if (target != null && lane != target) continue;
                convertFlow(level, data, pos, state, stair.getFluid(lane), lava, lane, reachSource);
            }
        } else {
            convertFlow(level, data, pos, state, state.getFluidState(), lava, null, reachSource);
        }
    }

    private static void convertFlow(ServerLevel level, ConversionData data, BlockPos pos,
                                    BlockState state, FluidState fluid, boolean lava, @Nullable Lane lane, boolean reachSource) {
        if (!isOriginal(fluid, lava) || (fluid.isSource() && !reachSource)
                || !replace(level, pos, state, fluid, lava, lane)) return;
        // A source at the end of a flow is the extra block, not the start of another conversion.
        if (fluid.isSource()) level.updateNeighborsAt(pos, state.getBlock());
        else data.enqueue(new Frontier(pos.immutable(), lava, true, lane, null, null, false));
    }

    private static FluidState storedFluid(ServerLevel level, BlockPos pos, BlockState state, @Nullable Lane lane) {
        if (lane == null) return state.getFluidState();
        return level.getBlockEntity(pos) instanceof ZenioniteStairBlockEntity stair
                ? stair.getFluid(lane) : Fluids.EMPTY.defaultFluidState();
    }

    private static boolean isOriginal(FluidState fluid, boolean lava) {
        return fluid.getType() == (lava ? Fluids.LAVA : Fluids.WATER)
                || fluid.getType() == (lava ? Fluids.FLOWING_LAVA : Fluids.FLOWING_WATER);
    }

    private static FlowingFluid replacementFluid(boolean lava) {
        return lava ? ModFluids.STAR_TOUCHED_LAVA.get() : ModFluids.ANCIENT_OCEAN_WATER.get();
    }

    private static boolean replace(ServerLevel level, BlockPos pos, BlockState state,
                                   FluidState original, boolean lava, @Nullable Lane lane) {
        FlowingFluid replacement = replacementFluid(lava);
        // Preserve source/flow depth/falling state and the block holding the liquid.
        boolean falling = original.hasProperty(FlowingFluid.FALLING) && original.getValue(FlowingFluid.FALLING);
        FluidState converted = original.isSource() ? replacement.getSource(falling)
                : replacement.getFlowing(original.getAmount(), falling);
        if (lane != null) {
            return level.getBlockEntity(pos) instanceof ZenioniteStairBlockEntity stair
                    && stair.setFluid(lane, converted);
        }
        BlockState updated;
        if (state.getBlock() instanceof LiquidBlock) {
            updated = converted.createLegacyBlock();
        } else if (state.getBlock() instanceof LinedStairBlock) {
            updated = LinedStairBlock.withFluidState(state, converted);
        } else if (!lava && original.isSource() && AncientWaterlogging.canContain(state)) {
            updated = AncientWaterlogging.withAncientWater(state);
        } else {
            return false;
        }
        if (!level.setBlock(pos, updated, Block.UPDATE_CLIENTS)) return false;
        level.scheduleTick(pos, converted.getType(), converted.getType().getTickDelay(level));
        return true;
    }

    @SubscribeEvent
    public static void bucketFuel(FurnaceFuelBurnTimeEvent event) {
        if (event.getItemStack().is(ModItems.STAR_TOUCHED_LAVA_BUCKET.get())) event.setBurnTime(20_000);
    }

    private record Frontier(BlockPos pos, boolean lava, boolean converted, @Nullable Lane lane,
                            @Nullable Direction movement, @Nullable Direction worldLaneSide, boolean reachSource) { }

    private record Source(BlockPos pos, BlockState state, FluidState fluid, @Nullable Lane lane) {
        private void restore(ServerLevel level) {
            if (lane == null) level.setBlock(pos, state, Block.UPDATE_CLIENTS);
            else if (level.getBlockEntity(pos) instanceof ZenioniteStairBlockEntity stair) stair.setFluid(lane, fluid);
        }
    }

    /** Persist unfinished work so crossing a chunk boundary or reloading cannot truncate a conversion. */
    private static final class ConversionData extends SavedData {
        private final ArrayDeque<Frontier> pending = new ArrayDeque<>();
        private final Set<Frontier> queued = new HashSet<>();

        private static ConversionData get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(ConversionData::load,
                    ConversionData::new, "endlesssands_fluid_conversions");
        }

        private void enqueue(Frontier frontier) {
            if (queued.add(frontier)) {
                pending.addLast(frontier);
                setDirty();
            }
        }

        private static ConversionData load(CompoundTag tag) {
            ConversionData data = new ConversionData();
            for (Tag entry : tag.getList("Pending", Tag.TAG_COMPOUND)) {
                CompoundTag node = (CompoundTag) entry;
                int laneIndex = node.contains("Lane") ? node.getInt("Lane") : -1;
                data.enqueue(new Frontier(BlockPos.of(node.getLong("Pos")),
                        node.getBoolean("Lava"), node.getBoolean("Converted"),
                        laneIndex >= 0 && laneIndex < Lane.values().length ? Lane.values()[laneIndex] : null,
                        node.contains("Movement") ? Direction.from3DDataValue(node.getInt("Movement")) : null,
                        node.contains("WorldLaneSide") ? Direction.from3DDataValue(node.getInt("WorldLaneSide")) : null,
                        node.getBoolean("ReachSource")));
            }
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            ListTag nodes = new ListTag();
            for (Frontier frontier : pending) {
                CompoundTag node = new CompoundTag();
                node.putLong("Pos", frontier.pos.asLong());
                node.putBoolean("Lava", frontier.lava);
                node.putBoolean("Converted", frontier.converted);
                if (frontier.lane != null) node.putInt("Lane", frontier.lane.ordinal());
                if (frontier.movement != null) node.putInt("Movement", frontier.movement.get3DDataValue());
                if (frontier.worldLaneSide != null) node.putInt("WorldLaneSide", frontier.worldLaneSide.get3DDataValue());
                if (frontier.reachSource) node.putBoolean("ReachSource", true);
                nodes.add(node);
            }
            tag.put("Pending", nodes);
            return tag;
        }
    }

    //No conversions on mob/player death drop
    @SubscribeEvent (priority = EventPriority.LOWEST)
    public static void noConvertDeathDrop(LivingDropsEvent lEvent){
        if (lEvent.getEntity() instanceof Player){
            return;
        }

        for (ItemEntity drop : lEvent.getDrops()){
            ItemStack stack = drop.getItem();
            if (stack.is(Items.NETHER_STAR) || stack.is(ModTags.Items.ELDER_EYES)){
                drop.getPersistentData().putBoolean("endlesssands_mob_drop", true);
            }
        }
    }

    public static boolean isMobDrop(ItemEntity item){
        return item.getPersistentData().getBoolean("endlesssands_mob_drop");
    }
}
