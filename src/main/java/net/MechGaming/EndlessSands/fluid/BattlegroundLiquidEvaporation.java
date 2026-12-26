package net.MechGaming.EndlessSands.fluid;

import net.MechGaming.EndlessSands.particle.ModParticles;
import net.MechGaming.EndlessSands.worldgen.BattlegroundJourneyData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/** Evaporates bucket contents before they can become a source inside the ruins. */
public final class BattlegroundLiquidEvaporation {
    private static final String COMMAND_PORTALS = "endlesssands_placed_battleground_portals";
    // The closest dispenser's water meets the channel 7 east and 33 south of the portal.
    private static final int RADIUS_SQUARED = 7 * 7 + 33 * 33;

    private BattlegroundLiquidEvaporation() { }

    public static boolean tryEvaporate(Level level, BlockPos pos, Fluid fluid, @Nullable Player player) {
        if (!(level instanceof ServerLevel server)
                || !isProtectedFluid(fluid) || !insideBattleground(server, pos)) return false;

        server.sendParticles(ModParticles.BATTLEGROUND_EVAPORATION.get(),
                pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                22, 0.22D, 0.22D, 0.22D, 0.055D);
        server.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 1.7F);
        if (player instanceof ServerPlayer placingPlayer) {
            // Correct the placing client's predicted fluid even though the server block never changed.
            placingPlayer.connection.send(new ClientboundBlockUpdatePacket(server, pos));
        }
        return true;
    }

    private static boolean isProtectedFluid(Fluid fluid) {
        return fluid == Fluids.WATER || fluid == Fluids.LAVA
                || fluid == ModFluids.ANCIENT_OCEAN_WATER.get() || fluid == ModFluids.STAR_TOUCHED_LAVA.get();
    }

    private static boolean insideBattleground(ServerLevel level, BlockPos pos) {
        var plan = BattlegroundJourneyData.currentPlan(level);
        if (plan != null && insideRadius(plan.centerX(), plan.centerZ(), pos)) return true;
        return commandPortals(level).centers.stream().anyMatch(center -> insideRadius(
                center.getX(), center.getZ(), pos));
    }

    private static boolean insideRadius(int centerX, int centerZ, BlockPos pos) {
        long dx = (long) pos.getX() - centerX;
        long dz = (long) pos.getZ() - centerZ;
        return dx * dx + dz * dz < RADIUS_SQUARED;
    }

    public static void rememberCommandPortal(ServerLevel level, BlockPos center) {
        var data = commandPortals(level);
        if (data.centers.add(center.immutable())) data.setDirty();
    }

    public static java.util.Optional<BlockPos> nearestCommandPortal(ServerLevel level, BlockPos position) {
        return commandPortals(level).centers.stream().min(java.util.Comparator.comparingDouble(position::distSqr));
    }

    private static CommandPortals commandPortals(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(CommandPortals::load, CommandPortals::new, COMMAND_PORTALS);
    }

    private static final class CommandPortals extends SavedData {
        private final Set<BlockPos> centers = new HashSet<>();

        private static CommandPortals load(CompoundTag tag) {
            var data = new CommandPortals();
            for (long center : tag.getLongArray("Centers")) data.centers.add(BlockPos.of(center));
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            tag.putLongArray("Centers", centers.stream().mapToLong(BlockPos::asLong).toArray());
            return tag;
        }
    }
}
