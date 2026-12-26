package net.MechGaming.EndlessSands.event;

import com.mojang.logging.LogUtils;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.MechGaming.EndlessSands.block.custom.DragonEggHalfBlock;
import net.MechGaming.EndlessSands.block.custom.ZenioniteSacrificeHolderBlock;
import net.MechGaming.EndlessSands.block.entity.ZenionitePortalFrameBlockEntity;
import net.MechGaming.EndlessSands.network.ModMessages;
import net.MechGaming.EndlessSands.network.packet.DragonEggRitualS2CPacket;
import net.MechGaming.EndlessSands.network.packet.DragonEggRitualS2CPacket.Scene;
import net.MechGaming.EndlessSands.network.packet.OpenDragonEggSacrificeS2CPacket;
import net.MechGaming.EndlessSands.util.DragonEggRitualAnimation;
import net.MechGaming.EndlessSands.util.FarOffVoiceQuest;
import net.MechGaming.EndlessSands.worldgen.BattlegroundBlueprints;
import net.MechGaming.EndlessSands.worldgen.BattlegroundJourneyData;
import net.MechGaming.EndlessSands.worldgen.SacrificeWorldBackup;
import net.MechGaming.EndlessSands.worldgen.dimension.ModDimensions;
import net.MechGaming.EndlessSands.worldgen.structure.BattlegroundRuinsStructure;
import net.MechGaming.EndlessSands.worldgen.structure.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID)
public final class DragonEggSacrificeEvents {
    public static final String KEEP_ITEMS_ON_RITUAL_DEATH = "endlesssands_ritual_keep_items";
    private static final String RITUAL_HALF_PORTAL = "endlesssands_ritual_half_portal";
    private static final TicketType<BlockPos> RITUAL_TICKET =
            TicketType.create("endlesssands_dragon_egg_ritual", BlockPos::compareTo);
    private static final ResourceLocation FREE_ME =
            ResourceLocation.fromNamespaceAndPath(EndlessSands.MOD_ID, "free_me");
    private static Ballot ballot;
    private static Ritual ritual;

    private DragonEggSacrificeEvents() { }

    public static void tryBegin(ServerPlayer player, BlockPos holder, InteractionHand hand) {
        if (ritual != null || ballot != null || player.distanceToSqr(Vec3.atCenterOf(holder)) > 64
                || !canOfferEgg(player, player.serverLevel(), holder, hand)) return;
        var pending = new Ballot(player, holder, hand);
        pending.votes.put(player.getUUID(), true);
        ballot = pending;
        resolveVote(player.getServer());
    }

    public static void vote(ServerPlayer player, UUID id, boolean yes) {
        if (isVotePending(player.getServer()) && ballot.id.equals(id)
                && player.getServer().getPlayerList().getPlayer(player.getUUID()) == player
                && ballot.votes.putIfAbsent(player.getUUID(), yes) == null) {
            resolveVote(player.getServer());
        }
    }

    public static boolean isVotePending(MinecraftServer server) {
        return ballot != null && ballot.level.getServer() == server;
    }

    private static boolean canOfferEgg(ServerPlayer player, ServerLevel level, BlockPos holder, InteractionHand hand) {
        if (!player.isAlive() || !player.getItemInHand(hand).is(Items.DRAGON_EGG) || !level.hasChunkAt(holder)) return false;
        var state = level.getBlockState(holder);
        return state.is(ModBlocks.ZENIONITE_SACRIFICE_HOLDER.get())
                && !state.getValue(ZenioniteSacrificeHolderBlock.OCCUPIED)
                && ZenionitePortalFrameBlockEntity.canAcceptDragonEgg(level, holder);
    }

    private static List<ServerPlayer> online(MinecraftServer server) {
        return server.getPlayerList().getPlayers();
    }

    private static void sendBallot(ServerPlayer player, Ballot pending, VoteCount count) {
        if (count.total > 0 && player.containerMenu != player.inventoryMenu) player.closeContainer();
        ModMessages.sendToPlayer(new OpenDragonEggSacrificeS2CPacket(pending.holder, pending.hand, pending.id,
                count.yes, count.cast, count.total, pending.votes.containsKey(player.getUUID())), player);
    }

    private static VoteCount countVotes(Ballot pending, List<ServerPlayer> voters) {
        int yes = 0;
        int cast = 0;
        for (ServerPlayer voter : voters) {
            Boolean choice = pending.votes.get(voter.getUUID());
            if (choice == null) continue;
            cast++;
            if (choice) yes++;
        }
        return new VoteCount(yes, cast, voters.size());
    }

    private static void closeBallot(List<ServerPlayer> voters, boolean accepted) {
        var pending = ballot;
        ballot = null;
        for (ServerPlayer player : voters) {
            sendBallot(player, pending, VoteCount.CLOSED);
            if (!accepted) {
                player.displayClientMessage(Component.translatable("screen.endlesssands.sacrifice.vote_cancelled"), true);
            }
        }
    }

    private static void resolveVote(MinecraftServer server) {
        if (!isVotePending(server)) return;
        var pending = ballot;
        var voters = online(server);
        var owner = server.getPlayerList().getPlayer(pending.owner);
        if (owner == null || owner.serverLevel() != pending.level
                || !canOfferEgg(owner, pending.level, pending.holder, pending.hand)) {
            closeBallot(voters, false);
            return;
        }
        VoteCount count = countVotes(pending, voters);
        if (count.cast == count.total) {
            boolean unanimous = count.yes == count.total;
            if (!unanimous) {
                closeBallot(voters, false);
                return;
            }
            try {
                var backup = SacrificeWorldBackup.save(server);
                LogUtils.getLogger().info("Saved pre-sacrifice world backup to {}", backup);
            } catch (IOException | UncheckedIOException exception) {
                LogUtils.getLogger().error("Could not save the pre-sacrifice world backup", exception);
                closeBallot(voters, false);
                voters.forEach(player -> player.sendSystemMessage(
                        Component.translatable("screen.endlesssands.sacrifice.backup_failed")));
                return;
            }
            closeBallot(voters, true);
            begin(owner, pending.level, pending.holder, pending.hand, voters);
        } else if (!count.equals(pending.lastCount)) {
            pending.lastCount = count;
            for (ServerPlayer voter : voters) sendBallot(voter, pending, count);
        }
    }

    private static void begin(ServerPlayer owner, ServerLevel level, BlockPos holder, InteractionHand hand,
                              List<ServerPlayer> voters) {
        BlockPos center = holder.below();
        var gate = ZenionitePortalFrameBlockEntity.sacrificeGate(level, center);
        if (gate == null) return;
        var halves = eggHalves(gate);
        var ruins = battlegroundBounds(level, center);
        var bounds = ruins == null ? BoundingBox.fromCorners(center.offset(-8, -4, -8), center.offset(8, 12, 8)) : ruins;
        var scene = new Scene(level.dimension().location(), center, halves.left, halves.right, bounds, level.getGameTime());
        var participants = new HashSet<UUID>();
        for (ServerPlayer voter : voters) {
            if (voter.isAlive() && !voter.isSpectator()) participants.add(voter.getUUID());
        }
        var porch = findGatheringSpot(level, center, halves.axis.getClockWise(), owner.position(), bounds);
        ritual = new Ritual(level, scene, porch, gate.frames(), participants);

        FarOffVoiceQuest.updateCollectedFragments(owner);
        owner.getItemInHand(hand).shrink(1);
        level.setBlock(holder, level.getBlockState(holder).setValue(ZenioniteSacrificeHolderBlock.OCCUPIED, true),
                Block.UPDATE_ALL);
        level.getChunkSource().addRegionTicket(RITUAL_TICKET, new ChunkPos(center), 2, center);
        if (ruins != null) BattlegroundBlueprints.retireRepairs(level, center, ruins);
        for (ServerPlayer player : voters) {
            if (participants.contains(player.getUUID()) && !isInside(player, ritual)) gather(player, ritual);
        }
        var eggSound = Blocks.DRAGON_EGG.defaultBlockState().getSoundType(level, holder, owner);
        level.playSound(null, holder, eggSound.getPlaceSound(), SoundSource.BLOCKS,
                (eggSound.getVolume() + 1.0F) / 2.0F, eggSound.getPitch() * 0.8F);
        broadcastScene(level, scene);
    }

    private static EggHalves eggHalves(ZenionitePortalFrameBlockEntity.SacrificeGate gate) {
        BlockPos first = gate.sourceBattery().above();
        BlockPos second = gate.oppositeBattery().above();
        Direction towardSecond = Direction.getNearest(second.getX() - first.getX(), 0, second.getZ() - first.getZ());
        if (towardSecond == Direction.WEST || towardSecond == Direction.NORTH) {
            var swap = first;
            first = second;
            second = swap;
            towardSecond = towardSecond.getOpposite();
        }
        return new EggHalves(first.relative(towardSecond), second.relative(towardSecond.getOpposite()), towardSecond);
    }

    public static boolean resetBattleground(ServerLevel level, BlockPos center, ServerPlayer recipient) {
        var gate = ZenionitePortalFrameBlockEntity.sacrificeGate(level, center);
        if (gate == null) return false;
        var holder = level.getBlockState(center.above());
        boolean consumed = ZenionitePortalFrameBlockEntity.isSacrificeComplete(level, center)
                || (holder.is(ModBlocks.ZENIONITE_SACRIFICE_HOLDER.get())
                    && holder.getValue(ZenioniteSacrificeHolderBlock.OCCUPIED));
        if (ballot != null && ballot.level == level && ballot.holder.equals(center.above())) {
            closeBallot(online(level.getServer()), false);
        }
        if (ritual != null && ritual.level == level && ritual.scene.center().equals(center)) {
            broadcastScene(level, null);
            ritual = null;
            consumed = true;
            level.getChunkSource().removeRegionTicket(RITUAL_TICKET, new ChunkPos(center), 2, center);
        }

        CursedSandstormEvents.resetBattleground(level, center);
        if (consumed) {
            var halves = eggHalves(gate);
            if (level.getBlockState(halves.left).is(ModBlocks.DRAGON_EGG_LEFT_HALF.get())) level.removeBlock(halves.left, false);
            if (level.getBlockState(halves.right).is(ModBlocks.DRAGON_EGG_RIGHT_HALF.get())) level.removeBlock(halves.right, false);
            var area = new AABB(halves.left).minmax(new AABB(halves.right)).inflate(4);
            level.getEntitiesOfClass(ItemEntity.class, area, item -> item.getPersistentData().contains(RITUAL_HALF_PORTAL)
                    && item.getPersistentData().getLong(RITUAL_HALF_PORTAL) == center.asLong()).forEach(ItemEntity::discard);
        }
        ZenionitePortalFrameBlockEntity.resetDragonEggSacrifice(level, center, consumed);
        BattlegroundBlueprints.resumeRepairs(level, center);
        if (consumed) {
            ItemStack egg = new ItemStack(Items.DRAGON_EGG);
            if (recipient != null) recipient.getInventory().placeItemBackInInventory(egg);
            else level.addFreshEntity(new ItemEntity(level, center.getX() + 0.5, center.getY() + 2, center.getZ() + 0.5, egg));
        }
        return true;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 10 == 0) resolveVote(server);
        var active = ritual;
        if (active == null) return;
        for (ServerPlayer player : online(server)) {
            if (!active.players.contains(player.getUUID()) || !player.isAlive()) continue;
            if (isInside(player, active)) {
                active.insidePositions.put(player.getUUID(), player.position());
            } else if (player.level() == active.level && active.insidePositions.containsKey(player.getUUID())) {
                Vec3 inside = active.insidePositions.get(player.getUUID());
                player.connection.teleport(inside.x, inside.y, inside.z, player.getYRot(), player.getXRot());
                player.setDeltaMovement(Vec3.ZERO);
            } else {
                gather(player, active);
            }
        }
        long elapsed = active.level.getGameTime() - active.scene.startTick();
        if (elapsed >= DragonEggRitualAnimation.LAND_TICK) landHalves(active);
        if (elapsed >= DragonEggRitualAnimation.END_TICK) finish(active, true);
        else if (elapsed >= DragonEggRitualAnimation.SPLIT_END) spillMist(active);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (isVotePending(player.getServer())) {
            sendBallot(player, ballot, countVotes(ballot, online(player.getServer())));
        }
        if (ritual != null && ritual.players.contains(player.getUUID())) {
            if (!isInside(player, ritual)) gather(player, ritual);
        }
        if (ritual != null && player.serverLevel() == ritual.level) {
            ModMessages.sendToPlayer(new DragonEggRitualS2CPacket(ritual.scene), player);
        }
    }

    @SubscribeEvent
    public static void onDimensionChanged(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (ritual == null || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.serverLevel() == ritual.level) {
            ModMessages.sendToPlayer(new DragonEggRitualS2CPacket(ritual.scene), player);
        } else if (event.getFrom().equals(ritual.level.dimension())) {
            ModMessages.sendToPlayer(new DragonEggRitualS2CPacket(null), player);
        }
    }

    private static void broadcastScene(ServerLevel level, Scene scene) {
        var packet = new DragonEggRitualS2CPacket(scene);
        for (ServerPlayer player : level.players()) ModMessages.sendToPlayer(packet, player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRitualDeath(LivingDeathEvent event) {
        if (ritual == null || !(event.getEntity() instanceof ServerPlayer player)
                || player.level() != ritual.level || !ritual.players.contains(player.getUUID())) return;
        prepareRitualRespawn(player);
    }

    static void playerArrivedInEndlessSands(ServerPlayer player) {
        if (ritual != null && ritual.players.remove(player.getUUID())) {
            ritual.insidePositions.remove(player.getUUID());
        }
        CursedSandstormEvents.playerArrivedInEndlessSands(player);
    }

    static boolean isRitualParticipant(ServerPlayer player) {
        return ritual != null && player.level() == ritual.level && ritual.players.contains(player.getUUID());
    }

    static boolean prepareRitualRespawn(ServerPlayer player) {
        if (!ModEvents.prepareRandomEndlessRespawn(player)) return false;
        player.getPersistentData().putBoolean(KEEP_ITEMS_ON_RITUAL_DEATH, true);
        return true;
    }

    @SubscribeEvent
    public static void preventLeaving(EntityTravelToDimensionEvent event) {
        if (ritual != null && event.getEntity() instanceof ServerPlayer player
                && ritual.players.contains(player.getUUID()) && player.level() == ritual.level
                && !(event.getDimension().equals(ModDimensions.ENDLESS_SANDS_LEVEL)
                    && ModEvents.hasPendingEndlessRespawn(player))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent event) {
        if (ritual != null) finish(ritual, false);
        ballot = null;
    }

    private static boolean isInside(ServerPlayer player, Ritual active) {
        return player.level() == active.level && isInside(player, active.scene.bounds());
    }

    static boolean isInside(ServerPlayer player, BoundingBox box) {
        var playerBox = player.getBoundingBox();
        return playerBox.minX >= box.minX() && playerBox.maxX <= box.maxX() + 1
                && playerBox.minZ >= box.minZ() && playerBox.maxZ <= box.maxZ() + 1;
    }

    private static void gather(ServerPlayer player, Ritual active) {
        Vec3 destination = Vec3.atBottomCenterOf(active.porch);
        Vec3 towardCenter = Vec3.atCenterOf(active.scene.center()).subtract(destination);
        float yaw = (float) (Math.toDegrees(Math.atan2(towardCenter.z, towardCenter.x)) - 90);
        player.stopRiding();
        player.teleportTo(active.level, destination.x, destination.y, destination.z, yaw, 0);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
        active.insidePositions.put(player.getUUID(), destination);
    }

    private static BlockPos findGatheringSpot(ServerLevel level, BlockPos center, Direction front, Vec3 voter,
                                               BoundingBox bounds) {
        if (voter.subtract(Vec3.atCenterOf(center)).dot(Vec3.atLowerCornerOf(front.getNormal())) < 0) {
            front = front.getOpposite();
        }
        for (Direction side : new Direction[]{front, front.getOpposite()}) {
            for (int distance = 4; distance <= 7; distance++) {
                for (int y = -1; y <= 4; y++) {
                    BlockPos pos = center.relative(side, distance).above(y);
                    Vec3 feet = Vec3.atBottomCenterOf(pos);
                    if (bounds.isInside(pos) && level.getFluidState(pos).isEmpty()
                            && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                            && level.noCollision(new AABB(feet.x - 0.3D, feet.y, feet.z - 0.3D,
                                    feet.x + 0.3D, feet.y + 1.8D, feet.z + 0.3D))) return pos;
                }
            }
        }
        return center.relative(front, 3).above();
    }

    private static void landHalves(Ritual active) {
        if (active.landed) return;
        active.landed = true;
        placeHalf(active, active.scene.leftHalf(), ModBlocks.DRAGON_EGG_LEFT_HALF.get());
        placeHalf(active, active.scene.rightHalf(), ModBlocks.DRAGON_EGG_RIGHT_HALF.get());
    }

    private static void placeHalf(Ritual active, BlockPos pos, DragonEggHalfBlock half) {
        if (active.level.getBlockState(pos).canBeReplaced()) {
            active.level.setBlockAndUpdate(pos, half.defaultBlockState()
                    .setValue(DragonEggHalfBlock.ALONG_Z, active.scene.alongZ()));
        } else {
            var dropped = new ItemEntity(active.level, pos.getX() + 0.5D,
                    pos.getY() + 1D, pos.getZ() + 0.5D, new ItemStack(half));
            dropped.getPersistentData().putLong(RITUAL_HALF_PORTAL, active.scene.center().asLong());
            active.level.addFreshEntity(dropped);
        }
    }

    private static void spillMist(Ritual active) {
        var level = active.level;
        Vec3 origin = Vec3.atCenterOf(active.scene.center().above());
        for (BlockPos frame : active.frames) {
            Vec3 target = Vec3.atCenterOf(frame).add(0, 0.49D, 0);
            double travel = level.random.nextDouble();
            Vec3 mist = origin.lerp(target, travel).add(0, 0.09D * Math.sin(travel * Math.PI), 0);
            level.sendParticles(ParticleTypes.DRAGON_BREATH, mist.x, mist.y, mist.z,
                    2, 0.13D, 0.06D, 0.13D, 0.003D);
        }
    }

    private static void finish(Ritual active, boolean announce) {
        landHalves(active);
        ritual = null;
        var level = active.level;
        BlockPos center = active.scene.center();
        ZenionitePortalFrameBlockEntity.completeDragonEggSacrifice(level, center, active.frames);
        level.getChunkSource().removeRegionTicket(RITUAL_TICKET, new ChunkPos(center), 2, center);
        if (announce) {
            for (BlockPos frame : active.frames) {
                level.playSound(null, frame, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.25F, 0.85F);
            }
        }
        CursedSandstormEvents.startAtBattleground(level, center, active.scene.bounds(), active.players);
        if (!announce) return;
        broadcastScene(level, null);
        var advancement = level.getServer().getAdvancements().getAdvancement(FREE_ME);
        for (ServerPlayer player : online(level.getServer())) {
            if (!active.players.contains(player.getUUID())) continue;
            if (advancement != null) player.getAdvancements().award(advancement, "freed_pharaoh");
        }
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

    private static final class Ballot {
        private final UUID id = UUID.randomUUID();
        private final UUID owner;
        private final ServerLevel level;
        private final BlockPos holder;
        private final InteractionHand hand;
        private final Map<UUID, Boolean> votes = new HashMap<>();
        private VoteCount lastCount = VoteCount.CLOSED;

        private Ballot(ServerPlayer owner, BlockPos holder, InteractionHand hand) {
            this.owner = owner.getUUID();
            this.level = owner.serverLevel();
            this.holder = holder.immutable();
            this.hand = hand;
        }
    }

    private record VoteCount(int yes, int cast, int total) {
        private static final VoteCount CLOSED = new VoteCount(0, 0, 0);
    }
    private record EggHalves(BlockPos left, BlockPos right, Direction axis) { }

    private static final class Ritual {
        private final ServerLevel level;
        private final Scene scene;
        private final BlockPos porch;
        private final List<BlockPos> frames;
        private final Set<UUID> players;
        private final Map<UUID, Vec3> insidePositions = new HashMap<>();
        private boolean landed;

        private Ritual(ServerLevel level, Scene scene, BlockPos porch, List<BlockPos> frames, Set<UUID> players) {
            this.level = level;
            this.scene = scene;
            this.porch = porch;
            this.frames = frames;
            this.players = players;
        }
    }
}
