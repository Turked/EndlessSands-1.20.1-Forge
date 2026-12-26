package net.MechGaming.EndlessSands.event;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.network.ModMessages;
import net.MechGaming.EndlessSands.network.packet.BattlegroundBarrierS2CPacket;
import net.MechGaming.EndlessSands.network.packet.CursedSandstormS2CPacket;
import net.MechGaming.EndlessSands.weather.BattlegroundStormTerrain;
import net.MechGaming.EndlessSands.weather.CursedSandstormWind;
import net.MechGaming.EndlessSands.weather.CursedSandstorms;
import net.MechGaming.EndlessSands.worldgen.dimension.ModDimensions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID)
public final class CursedSandstormEvents {
    private static final Set<UUID> VISIBLE_TO = new HashSet<>();
    private static final Map<UUID, Vec3> LAST_INSIDE = new HashMap<>();
    private static final Set<UUID> SUFFOCATED = new HashSet<>();
    private static final int WIND_PUSH_INTERVAL = 4;

    private CursedSandstormEvents() { }

    public static void startAtBattleground(ServerLevel level, BlockPos portal, BoundingBox site, Set<UUID> survivors) {
        CursedSandstorms.get(level).startEncounter(portal, site, survivors);
        broadcastBarriers(level);
        syncLevel(level);
    }

    static void resetBattleground(ServerLevel level, BlockPos portal) {
        CursedSandstorms.get(level).resetEncounter(level, portal);
        broadcastBarriers(level);
        syncLevel(level);
    }

    static void playerArrivedInEndlessSands(ServerPlayer player) {
        LAST_INSIDE.remove(player.getUUID());
        for (ServerLevel level : player.serverLevel().getServer().getAllLevels()) {
            if (CursedSandstorms.get(level).recordArrival(player.getUUID())) {
                broadcastBarriers(level);
                syncLevel(level);
            }
        }
    }

    public static boolean affects(ServerPlayer player) {
        return affects(player, CursedSandstorms.get(player.serverLevel()));
    }

    private static boolean affects(ServerPlayer player, CursedSandstorms storms) {
        return player.isAlive() && !player.isSpectator() && storms.isActiveAt(player.getBlockX(), player.getBlockZ());
    }

    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("endlesssands")
                .then(Commands.literal("sandstorm").requires(source -> source.hasPermission(2))
                        .then(Commands.literal("start").executes(context -> setTestStorm(context.getSource(), true)))
                        .then(Commands.literal("stop").executes(context -> setTestStorm(context.getSource(), false)))));
    }

    private static int setTestStorm(CommandSourceStack source, boolean active) {
        ServerLevel level = source.getServer().getLevel(ModDimensions.ENDLESS_SANDS_LEVEL);
        if (level == null) {
            source.sendFailure(Component.translatable("commands.endlesssands.sandstorm.no_dimension"));
            return 0;
        }
        boolean changed = CursedSandstorms.get(level).setManual(active);
        syncLevel(level);
        source.sendSuccess(() -> Component.translatable(active ? "commands.endlesssands.sandstorm.started"
                : "commands.endlesssands.sandstorm.stopped"), false);
        return changed ? 1 : 0;
    }

    @SubscribeEvent
    public static void levelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        var storms = CursedSandstorms.get(level);
        storms.tickBattlegrounds(level);
        boolean gustTick = level.getGameTime() % WIND_PUSH_INTERVAL == 0;
        boolean quicksandTick = level.getGameTime() % 5 == 0;
        for (ServerPlayer player : List.copyOf(level.players())) {
            var id = player.getUUID();
            if (player.isAlive() && !player.isSpectator()) storms.includePlayerAt(id, player.blockPosition());
            var enclosure = storms.enclosure(id);
            if (enclosure == null) {
                LAST_INSIDE.remove(id);
            } else if (player.isAlive() && !ModEvents.hasPendingEndlessRespawn(player)) {
                confine(player, enclosure);
                if (quicksandTick) BattlegroundStormTerrain.softenSand(level, player.blockPosition(), enclosure);
                if (storms.shouldSuffocate(id) && !SUFFOCATED.contains(id)) {
                    player.hurt(level.damageSources().inWall(), 1.0F);
                    SUFFOCATED.add(id);
                }
            }
            if (SUFFOCATED.remove(id) && player.isAlive() && (enclosure != null
                    || DragonEggSacrificeEvents.isRitualParticipant(player))) {
                if ((!ModEvents.hasPendingEndlessRespawn(player) || level.getGameTime() % 20 == 0)
                        && transportBuriedPlayer(player)) continue;
                SUFFOCATED.add(id);
            }
            boolean active = affects(player, storms);
            syncPlayer(player, active, false);
            if (!active) continue;
            if (player.isFallFlying()) player.stopFallFlying();
            if (gustTick && !player.getAbilities().flying) pushWithWind(player, CursedSandstormWind.at(level.getGameTime()));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void suffocated(LivingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getAmount() <= 0
                || !event.getSource().is(DamageTypes.IN_WALL)) return;
        if (CursedSandstorms.get(player.serverLevel()).enclosure(player.getUUID()) == null
                && !DragonEggSacrificeEvents.isRitualParticipant(player)) return;
        SUFFOCATED.add(player.getUUID());
        // Finish the transfer after damage processing and avoid a death screen on a lethal suffocation tick.
        event.setAmount(Math.min(event.getAmount(), Math.max(0.0F, player.getHealth() - 1.0F)));
    }

    private static boolean transportBuriedPlayer(ServerPlayer player) {
        if (!ModEvents.hasPendingEndlessRespawn(player) && !ModEvents.prepareRandomEndlessRespawn(player)) return false;
        if (!ModEvents.finishEndlessRespawn(player)) return false;
        player.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("message.endlesssands.ritual_suffocation", player.getDisplayName()), false);
        return true;
    }

    private static void confine(ServerPlayer player, BoundingBox bounds) {
        if (DragonEggSacrificeEvents.isInside(player, bounds)) {
            LAST_INSIDE.put(player.getUUID(), player.position());
            return;
        }
        Vec3 previous = LAST_INSIDE.get(player.getUUID());
        if (previous == null) {
            double inset = player.getBbWidth() / 2 + 0.02;
            previous = new Vec3(Mth.clamp(player.getX(), bounds.minX() + inset, bounds.maxX() + 1 - inset),
                    player.getY(), Mth.clamp(player.getZ(), bounds.minZ() + inset, bounds.maxZ() + 1 - inset));
        }
        player.stopRiding();
        player.connection.teleport(previous.x, previous.y, previous.z, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
    }

    @SubscribeEvent
    public static void preventLeaving(EntityTravelToDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && CursedSandstorms.get(player.serverLevel()).enclosure(player.getUUID()) != null
                && !(event.getDimension().equals(ModDimensions.ENDLESS_SANDS_LEVEL)
                    && ModEvents.hasPendingEndlessRespawn(player))) {
            event.setCanceled(true);
        }
    }

    private static void pushWithWind(ServerPlayer player, CursedSandstormWind wind) {
        Vec3 upstream = wind.direction().scale(-4);
        Vec3 head = player.getEyePosition();
        Vec3 body = player.position().add(0, player.getBbHeight() * 0.45, 0);
        int clearRays = (windReaches(player, head, upstream) ? 1 : 0) + (windReaches(player, body, upstream) ? 1 : 0);
        if (clearRays == 0) return;

        double strength = (0.035 + 0.055 * wind.gust()) * clearRays / 2;
        // Apply the gust to the client's current motion without overwriting its vertical velocity.
        ModMessages.sendToPlayer(new CursedSandstormS2CPacket(player.level().dimension().location(), true,
                (float) (wind.direction().x * strength), (float) (wind.direction().z * strength)), player);
    }

    private static boolean windReaches(ServerPlayer player, Vec3 from, Vec3 upstream) {
        var trace = new ClipContext(from, from.add(upstream), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player);
        return player.level().clip(trace).getType() == HitResult.Type.MISS;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void playerDied(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && CursedSandstorms.get(player.serverLevel()).enclosure(player.getUUID()) != null) {
            DragonEggSacrificeEvents.prepareRitualRespawn(player);
        }
    }

    @SubscribeEvent
    public static void playerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) syncEnvironment(player);
    }

    @SubscribeEvent
    public static void playerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) syncEnvironment(player);
    }

    @SubscribeEvent
    public static void playerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) syncEnvironment(player);
    }

    @SubscribeEvent
    public static void playerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        VISIBLE_TO.remove(event.getEntity().getUUID());
        LAST_INSIDE.remove(event.getEntity().getUUID());
        SUFFOCATED.remove(event.getEntity().getUUID());
    }

    private static void syncEnvironment(ServerPlayer player) {
        var level = player.serverLevel();
        ModMessages.sendToPlayer(barriers(level), player);
        syncPlayer(player, affects(player), true);
    }

    private static void broadcastBarriers(ServerLevel level) {
        var packet = barriers(level);
        for (ServerPlayer player : level.players()) ModMessages.sendToPlayer(packet, player);
    }

    private static BattlegroundBarrierS2CPacket barriers(ServerLevel level) {
        return new BattlegroundBarrierS2CPacket(level.dimension().location(), CursedSandstorms.get(level).activeBarriers());
    }

    private static void syncLevel(ServerLevel level) {
        var storms = CursedSandstorms.get(level);
        for (ServerPlayer player : level.players()) syncPlayer(player, affects(player, storms), false);
    }

    private static void syncPlayer(ServerPlayer player, boolean active, boolean force) {
        boolean changed = active ? VISIBLE_TO.add(player.getUUID()) : VISIBLE_TO.remove(player.getUUID());
        if (changed || force) {
            ModMessages.sendToPlayer(new CursedSandstormS2CPacket(player.level().dimension().location(), active), player);
        }
    }
}
