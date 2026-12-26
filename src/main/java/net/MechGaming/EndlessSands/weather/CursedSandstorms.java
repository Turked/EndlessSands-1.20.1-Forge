package net.MechGaming.EndlessSands.weather;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.MechGaming.EndlessSands.block.custom.CursedSandLayerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class CursedSandstorms extends SavedData {
    public static final int SUFFOCATION_TICK = 3 * 60 * 20;
    private static final int CORRUPTION_STEP_TICKS = 4;
    private static final String DATA_NAME = "endlesssands_cursed_sandstorms";
    private static final ResourceLocation DEPOSITION_RANDOM =
            ResourceLocation.fromNamespaceAndPath(EndlessSands.MOD_ID, "cursed_sandstorm_deposition");
    private final Map<BlockPos, Encounter> encounters = new HashMap<>();
    private boolean manual;

    public static CursedSandstorms get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(CursedSandstorms::load, CursedSandstorms::new, DATA_NAME);
    }

    public void startEncounter(BlockPos portal, BoundingBox site, Set<UUID> survivors) {
        if (survivors.isEmpty()) return;
        encounters.put(portal.immutable(), new Encounter(site, new HashSet<>(survivors), new HashMap<>()));
        setDirty();
    }

    public void resetEncounter(ServerLevel level, BlockPos portal) {
        var encounter = encounters.remove(portal);
        if (encounter == null) return;
        setDirty();
        encounter.deposits.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.<BlockPos>comparingInt(BlockPos::getY).reversed()))
                .forEach(entry -> CursedSandLayerBlock.rewindDeposit(level, entry.getKey(),
                        entry.getValue().before, entry.getValue().after));
    }

    public boolean setManual(boolean active) {
        if (manual == active) return false;
        manual = active;
        setDirty();
        return true;
    }

    public boolean isActiveAt(int x, int z) {
        if (manual) return true;
        for (Encounter encounter : encounters.values()) {
            if (encounter.isActive() && encounter.contains(x, z)) return true;
        }
        return false;
    }

    public List<BoundingBox> activeBarriers() {
        return encounters.values().stream().filter(Encounter::isActive).map(Encounter::site).toList();
    }

    public BoundingBox enclosure(UUID player) {
        for (Encounter encounter : encounters.values()) {
            if (encounter.survivors.contains(player)) return encounter.site;
        }
        return null;
    }

    public boolean includePlayerAt(UUID player, BlockPos position) {
        if (enclosure(player) != null) return false;
        for (Encounter encounter : encounters.values()) {
            if (encounter.isActive() && encounter.site.isInside(position)) {
                encounter.survivors.add(player);
                setDirty();
                return true;
            }
        }
        return false;
    }

    public boolean shouldSuffocate(UUID player) {
        return encounters.values().stream().anyMatch(encounter ->
                encounter.age >= SUFFOCATION_TICK && encounter.survivors.contains(player));
    }

    public void tickBattlegrounds(ServerLevel level) {
        var iterator = encounters.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            var encounter = entry.getValue();
            var portal = entry.getKey();
            var corruptionOrigin = portal.below();
            int lastRing = BattlegroundStormTerrain.furthestRing(corruptionOrigin, encounter.site);
            if (encounter.age == 0) {
                BattlegroundStormTerrain.blastAndDropSand(level, portal);
            }
            if (encounter.nextRing <= lastRing && encounter.age % CORRUPTION_STEP_TICKS == 0) {
                BattlegroundStormTerrain.corruptRing(level, corruptionOrigin, encounter.site, encounter.nextRing++);
                setDirty();
            }
            if (encounter.age < SUFFOCATION_TICK && (encounter.isActive() || encounter.nextRing <= lastRing)) {
                encounter.age++;
                setDirty();
            }
            if (!encounter.isActive() && encounter.nextRing > lastRing && encounter.deposits.isEmpty()) {
                iterator.remove();
                setDirty();
            }
        }
    }

    public boolean recordArrival(UUID player) {
        boolean changed = false;
        for (Encounter encounter : encounters.values()) {
            if (!encounter.survivors.remove(player)) continue;
            setDirty();
            changed = true;
        }
        return changed;
    }

    public void tickChunk(ServerLevel level, LevelChunk chunk) {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        if (!manual && (encounters.isEmpty() || encounters.values().stream().noneMatch(encounter ->
                encounter.isActive() && encounter.site.intersects(minX, minZ, minX + 15, minZ + 15)))) return;

        // Vanilla snow gets the same one-column sample on one tick in sixteen.
        var random = level.getRandomSequence(DEPOSITION_RANDOM);
        if (random.nextInt(4) != 0) return;
        int x = minX + random.nextInt(16);
        int z = minZ + random.nextInt(16);
        var encounter = encounters.values().stream().filter(candidate -> candidate.isActive() && candidate.contains(x, z))
                .findFirst().orElse(null);
        if (!manual && encounter == null) return;

        var surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z));
        if (level.getBlockState(surface.below()).is(ModBlocks.CURSED_SAND_LAYER.get())) {
            surface = surface.below();
        }
        if (!level.isOutsideBuildHeight(surface) && level.isAreaLoaded(surface, 1)) {
            int before = CursedSandLayerBlock.depositDepth(level.getBlockState(surface));
            if (CursedSandLayerBlock.depositLayer(level, surface) && encounter != null) {
                var old = encounter.deposits.get(surface);
                encounter.deposits.put(surface, new Deposit(old != null && old.after == before ? old.before : before, before + 1));
                setDirty();
            }
        }
    }

    public static CursedSandstorms load(CompoundTag tag) {
        var storms = new CursedSandstorms();
        storms.manual = tag.getBoolean("Manual");
        for (Tag entry : tag.getList("Encounters", Tag.TAG_COMPOUND)) {
            var saved = (CompoundTag) entry;
            var survivors = new HashSet<UUID>();
            for (Tag id : saved.getList("Survivors", Tag.TAG_INT_ARRAY)) {
                if (id instanceof IntArrayTag ints && ints.size() == 4) {
                    survivors.add(NbtUtils.loadUUID(id));
                }
            }
            var deposits = new HashMap<BlockPos, Deposit>();
            for (Tag item : saved.getList("Deposits", Tag.TAG_COMPOUND)) {
                var deposit = (CompoundTag) item;
                int before = deposit.getByte("Before");
                int after = deposit.getByte("After");
                if (before >= 0 && before < after && after <= 4) {
                    deposits.put(BlockPos.of(deposit.getLong("Pos")), new Deposit(before, after));
                }
            }
            var portal = BlockPos.of(saved.getLong("Portal"));
            if (saved.contains("NextRing") || !survivors.isEmpty() || !deposits.isEmpty()) {
                var site = BoundingBox.fromCorners(BlockPos.of(saved.getLong("Min")), BlockPos.of(saved.getLong("Max")));
                var encounter = new Encounter(site, survivors, deposits);
                encounter.age = saved.getInt("Age");
                encounter.nextRing = saved.getInt("NextRing");
                if (survivors.isEmpty() && !saved.contains("NextRing")) {
                    encounter.age = SUFFOCATION_TICK;
                    encounter.nextRing = Integer.MAX_VALUE;
                }
                storms.encounters.put(portal, encounter);
            }
        }
        return storms;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("Manual", manual);
        var savedEncounters = new ListTag();
        encounters.forEach((portal, encounter) -> {
            var saved = new CompoundTag();
            var site = encounter.site;
            saved.putLong("Portal", portal.asLong());
            saved.putLong("Min", BlockPos.asLong(site.minX(), site.minY(), site.minZ()));
            saved.putLong("Max", BlockPos.asLong(site.maxX(), site.maxY(), site.maxZ()));
            saved.putInt("Age", encounter.age);
            saved.putInt("NextRing", encounter.nextRing);
            var survivors = new ListTag();
            encounter.survivors.forEach(id -> survivors.add(NbtUtils.createUUID(id)));
            saved.put("Survivors", survivors);
            var deposits = new ListTag();
            encounter.deposits.forEach((pos, depth) -> {
                var deposit = new CompoundTag();
                deposit.putLong("Pos", pos.asLong());
                deposit.putByte("Before", (byte) depth.before);
                deposit.putByte("After", (byte) depth.after);
                deposits.add(deposit);
            });
            saved.put("Deposits", deposits);
            savedEncounters.add(saved);
        });
        tag.put("Encounters", savedEncounters);
        return tag;
    }

    private record Deposit(int before, int after) { }

    private static final class Encounter {
        private final BoundingBox site;
        private final Set<UUID> survivors;
        private final Map<BlockPos, Deposit> deposits;
        private int age;
        private int nextRing;

        private Encounter(BoundingBox site, Set<UUID> survivors, Map<BlockPos, Deposit> deposits) {
            this.site = site;
            this.survivors = survivors;
            this.deposits = deposits;
        }

        BoundingBox site() {
            return site;
        }

        boolean isActive() {
            return !survivors.isEmpty();
        }

        boolean contains(int x, int z) {
            return x >= site.minX() && x <= site.maxX() && z >= site.minZ() && z <= site.maxZ();
        }
    }
}
