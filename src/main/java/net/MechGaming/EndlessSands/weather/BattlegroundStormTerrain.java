package net.MechGaming.EndlessSands.weather;

import net.MechGaming.EndlessSands.block.ModBlocks;
import net.MechGaming.EndlessSands.block.entity.LinedStairBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

public final class BattlegroundStormTerrain {
    private static final int SAND_RADIUS = 4;
    private static final int DROP_HEIGHT = 4;
    private static final int QUICKSAND_DEPTH = 3;
    private static final int PRESERVE_SHAPE = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final Set<Block> SANDSTONE = Set.of(Blocks.SANDSTONE, Blocks.RED_SANDSTONE,
            Blocks.SMOOTH_SANDSTONE, Blocks.SMOOTH_RED_SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.CUT_RED_SANDSTONE);
    private static final Set<Block> SANDSTONE_STAIRS = Set.of(Blocks.SANDSTONE_STAIRS, Blocks.RED_SANDSTONE_STAIRS,
            Blocks.SMOOTH_SANDSTONE_STAIRS, Blocks.SMOOTH_RED_SANDSTONE_STAIRS);
    private static final Set<Block> SANDSTONE_SLABS = Set.of(Blocks.SANDSTONE_SLAB, Blocks.RED_SANDSTONE_SLAB,
            Blocks.SMOOTH_SANDSTONE_SLAB, Blocks.SMOOTH_RED_SANDSTONE_SLAB,
            Blocks.CUT_SANDSTONE_SLAB, Blocks.CUT_RED_SANDSTONE_SLAB);

    private BattlegroundStormTerrain() { }

    static void blastAndDropSand(ServerLevel level, BlockPos portal) {
        Vec3 center = Vec3.atCenterOf(portal);
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || player.distanceToSqr(center) > 25.0) continue;
            var offset = player.position().subtract(center).multiply(1, 0, 1);
            var outward = offset.lengthSqr() < 1.0E-6 ? Vec3.atLowerCornerOf(player.getDirection().getNormal())
                    : offset.normalize();
            player.stopRiding();
            player.setDeltaMovement(outward.scale(1.65).add(0, 0.62, 0));
            player.hurtMarked = true;
        }

        // Choose a clear launch plane so the falling square leaves roofs and player blocks intact.
        int maxLaunch = level.getMaxBuildHeight() - DROP_HEIGHT;
        int firstLaunch = Math.min(portal.getY() + 8, maxLaunch);
        var pos = new BlockPos.MutableBlockPos();
        for (int y = firstLaunch; y <= maxLaunch; y++) {
            if (!clearLaunchVolume(level, portal, y, pos)) continue;
            var sand = ModBlocks.CURSED_SAND.get().defaultBlockState();
            for (int x = -SAND_RADIUS; x <= SAND_RADIUS; x++) {
                for (int z = -SAND_RADIUS; z <= SAND_RADIUS; z++) {
                    for (int layer = 0; layer < DROP_HEIGHT; layer++) {
                        FallingBlockEntity.fall(level, new BlockPos(portal.getX() + x, y + layer, portal.getZ() + z),
                                sand).dropItem = false;
                    }
                }
            }
            return;
        }
    }

    private static boolean clearLaunchVolume(ServerLevel level, BlockPos portal, int y, BlockPos.MutableBlockPos pos) {
        for (int x = -SAND_RADIUS; x <= SAND_RADIUS; x++) {
            for (int z = -SAND_RADIUS; z <= SAND_RADIUS; z++) {
                for (int layer = 0; layer < DROP_HEIGHT; layer++) {
                    if (!level.getBlockState(pos.set(portal.getX() + x, y + layer, portal.getZ() + z)).isAir()) return false;
                }
            }
        }
        return true;
    }

    static int furthestRing(BlockPos portal, BoundingBox site) {
        int x = Math.max(portal.getX() - site.minX(), site.maxX() - portal.getX());
        int y = Math.max(portal.getY() - site.minY(), site.maxY() - portal.getY());
        int z = Math.max(portal.getZ() - site.minZ(), site.maxZ() - portal.getZ());
        return Math.max(x, Math.max(y, z));
    }

    static void corruptRing(ServerLevel level, BlockPos portal, BoundingBox site, int radius) {
        int lowY = portal.getY() - radius;
        int highY = portal.getY() + radius;
        var pos = new BlockPos.MutableBlockPos();
        for (int x = Math.max(site.minX(), portal.getX() - radius); x <= Math.min(site.maxX(), portal.getX() + radius); x++) {
            for (int z = Math.max(site.minZ(), portal.getZ() - radius); z <= Math.min(site.maxZ(), portal.getZ() + radius); z++) {
                if (Math.abs(x - portal.getX()) == radius || Math.abs(z - portal.getZ()) == radius) {
                    for (int y = Math.max(site.minY(), lowY); y <= Math.min(site.maxY(), highY); y++) {
                        corruptBlock(level, pos.set(x, y, z));
                    }
                } else {
                    if (lowY >= site.minY() && lowY <= site.maxY()) corruptBlock(level, pos.set(x, lowY, z));
                    if (highY >= site.minY() && highY <= site.maxY()) corruptBlock(level, pos.set(x, highY, z));
                }
            }
        }
    }

    private static void corruptBlock(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        if (state.is(ModBlocks.LINED_STAIRS.get())) {
            if (level.getBlockEntity(pos) instanceof LinedStairBlockEntity stair) {
                stair.setOriginalStairId(ModBlocks.CURSED_COBBLED_SAPROLITE_STAIRS.getId());
            }
            return;
        }
        if (block == Blocks.SHROOMLIGHT || block == Blocks.SEA_LANTERN) {
            level.destroyBlock(pos, false);
            return;
        }
        Block replacement = null;
        if (block == Blocks.SAND || block == Blocks.RED_SAND) replacement = ModBlocks.CURSED_SAND.get();
        else if (block == Blocks.CHISELED_SANDSTONE || block == Blocks.CHISELED_RED_SANDSTONE) {
            replacement = ModBlocks.CURSED_COBBLED_SAPROLITE.get();
        } else if (SANDSTONE.contains(block)) replacement = ModBlocks.CURSED_SAPROLITE.get();
        else if (SANDSTONE_STAIRS.contains(block)) replacement = ModBlocks.CURSED_COBBLED_SAPROLITE_STAIRS.get();
        else if (SANDSTONE_SLABS.contains(block)) replacement = ModBlocks.CURSED_COBBLED_SAPROLITE_SLAB.get();
        else if (block == Blocks.SANDSTONE_WALL || block == Blocks.RED_SANDSTONE_WALL) {
            replacement = ModBlocks.CURSED_COBBLED_SAPROLITE_WALL.get();
        }
        if (replacement != null) level.setBlock(pos, replacement.withPropertiesOf(state), PRESERVE_SHAPE);
    }

    public static void softenSand(ServerLevel level, BlockPos feet, BoundingBox site) {
        var quicksand = ModBlocks.CURSED_QUICKSAND.get();
        var pos = new BlockPos.MutableBlockPos();
        for (int dx = -SAND_RADIUS; dx <= SAND_RADIUS; dx++) {
            for (int dz = -SAND_RADIUS; dz <= SAND_RADIUS; dz++) {
                if (dx * dx + dz * dz > SAND_RADIUS * SAND_RADIUS) continue;
                int x = feet.getX() + dx;
                int z = feet.getZ() + dz;
                if (!site.intersects(x, z, x, z)) continue;
                int y = Math.min(feet.getY() + 1, site.maxY());
                int minY = Math.max(feet.getY() - 3, site.minY());
                while (y >= minY && !isCursedSand(level.getBlockState(pos.set(x, y, z)))) y--;
                if (y < minY) continue;
                while (y < site.maxY() && level.getBlockState(pos.set(x, y + 1, z)).is(quicksand)) y++;
                for (int depth = 0; depth < QUICKSAND_DEPTH && y - depth >= site.minY(); depth++) {
                    BlockState state = level.getBlockState(pos.set(x, y - depth, z));
                    if (!isCursedSand(state)) break;
                    if (!state.is(quicksand)) level.setBlock(pos, quicksand.defaultBlockState(), PRESERVE_SHAPE);
                }
            }
        }
    }

    private static boolean isCursedSand(BlockState state) {
        return state.is(ModBlocks.CURSED_SAND.get()) || state.is(ModBlocks.CURSED_SAND_LAYER.get())
                || state.is(ModBlocks.CURSED_QUICKSAND.get());
    }
}
