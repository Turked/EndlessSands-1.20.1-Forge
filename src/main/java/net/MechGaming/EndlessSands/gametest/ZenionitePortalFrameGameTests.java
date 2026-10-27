package net.MechGaming.EndlessSands.gametest;

import com.mojang.authlib.GameProfile;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.MechGaming.EndlessSands.block.custom.CursedSandLayerBlock;
import net.MechGaming.EndlessSands.block.custom.LinedStairBlock;
import net.MechGaming.EndlessSands.block.custom.ZenionitePortalBlock;
import net.MechGaming.EndlessSands.block.custom.ZenionitePortalFrameBlock;
import net.MechGaming.EndlessSands.block.custom.ZenioniteSacrificeHolderBlock;
import net.MechGaming.EndlessSands.block.entity.ModBlockEntities;
import net.MechGaming.EndlessSands.block.entity.LinedStairBlockEntity;
import net.MechGaming.EndlessSands.block.entity.ZenioniteStairBlockEntity;
import net.MechGaming.EndlessSands.block.entity.ZenioniteBatteryBlockEntity;
import net.MechGaming.EndlessSands.block.entity.ZenioniteChargerBlockEntity;
import net.MechGaming.EndlessSands.block.entity.ZenionitePortalFrameBlockEntity;
import net.MechGaming.EndlessSands.config.EndlessSandsConfig;
import net.MechGaming.EndlessSands.effect.BuriedInSandState;
import net.MechGaming.EndlessSands.event.BuriedInSandEvents;
import net.MechGaming.EndlessSands.event.DragonEggSacrificeEvents;
import net.MechGaming.EndlessSands.fluid.ModFluids;
import net.MechGaming.EndlessSands.util.AncientWaterlogging;
import net.MechGaming.EndlessSands.network.ModMessages;
import net.MechGaming.EndlessSands.network.packet.BeginBuriedInSandS2CPacket;
import net.MechGaming.EndlessSands.network.packet.EndBuriedInSandS2CPacket;
import net.MechGaming.EndlessSands.worldgen.dimension.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.network.NetworkDirection;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@GameTestHolder(EndlessSands.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ZenionitePortalFrameGameTests {
    private static final BlockPos PORTAL_CENTER = new BlockPos(3, 1, 3);

    private ZenionitePortalFrameGameTests() {
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void ritualEvaporationDriesEveryChannelStorageWithoutChangingOutsideLiquid(GameTestHelper helper) {
        BlockPos local = new BlockPos(1, 2, 1);
        BlockPos pos = helper.absolutePos(local);
        BlockPos outside = helper.absolutePos(new BlockPos(3, 2, 1));
        var level = helper.getLevel();
        level.setBlock(outside, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
        var sweep = new DragonEggSacrificeEvents.RuinEvaporation(new BoundingBox(pos));
        try {
            FluidState[] fluids = {Fluids.WATER.getSource(false), Fluids.LAVA.getSource(false),
                    ModFluids.ANCIENT_OCEAN_WATER.get().getSource(false), ModFluids.STAR_TOUCHED_LAVA.get().getSource(false),
                    Fluids.FLOWING_WATER.getFlowing(3, false), Fluids.FLOWING_LAVA.getFlowing(3, false),
                    ModFluids.FLOWING_ANCIENT_OCEAN_WATER.get().getFlowing(3, false),
                    ModFluids.FLOWING_STAR_TOUCHED_LAVA.get().getFlowing(3, false)};
            for (FluidState fluid : fluids) {
                level.setBlock(pos, fluid.createLegacyBlock(), Block.UPDATE_ALL);
                sweep.tick(level);
                helper.assertTrue(level.getBlockState(pos).isAir(), "A free-standing ritual liquid did not evaporate: " + fluid);

                BlockState dry = ModBlocks.LINED_STAIRS.get().defaultBlockState().setValue(StairBlock.FACING, Direction.WEST);
                level.setBlock(pos, LinedStairBlock.withFluidState(dry, fluid), Block.UPDATE_ALL);
                var channel = (LinedStairBlockEntity) level.getBlockEntity(pos);
                channel.setOriginalStairId(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("minecraft", "quartz_stairs"));
                sweep.tick(level);
                helper.assertTrue(level.getBlockState(pos).equals(dry) && level.getBlockEntity(pos) == channel
                                && channel.getOriginalStairId().getPath().equals("quartz_stairs"),
                        "Drying a lined stair damaged its geometry or retained liquid: " + fluid);
            }
            for (boolean ancient : new boolean[]{false, true}) {
                BlockState dry = Blocks.SANDSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
                BlockState wet = dry.setValue(BlockStateProperties.WATERLOGGED, true);
                level.setBlock(pos, ancient ? AncientWaterlogging.withAncientWater(wet) : wet, Block.UPDATE_ALL);
                sweep.tick(level);
                helper.assertTrue(level.getBlockState(pos).equals(dry), "Waterlogging did not dry without changing the ordinary stair");
            }
            level.setBlock(pos, ModBlocks.ZENIONITE_STAIRS.get().defaultBlockState(), Block.UPDATE_ALL);
            var lanes = (ZenioniteStairBlockEntity) level.getBlockEntity(pos);
            lanes.setFluid(ZenioniteStairBlockEntity.Lane.LEFT, ModFluids.ANCIENT_OCEAN_WATER.get().getSource(false));
            lanes.setFluid(ZenioniteStairBlockEntity.Lane.RIGHT, ModFluids.STAR_TOUCHED_LAVA.get().getSource(false));
            sweep.tick(level);
            helper.assertTrue(level.getBlockEntity(pos) == lanes
                            && lanes.getFluid(ZenioniteStairBlockEntity.Lane.LEFT).isEmpty()
                            && lanes.getFluid(ZenioniteStairBlockEntity.Lane.RIGHT).isEmpty(),
                    "Both fluids stored in the Zenionite stair were not evaporated");
            helper.assertTrue(level.getBlockState(outside).equals(Blocks.WATER.defaultBlockState()),
                    "The ritual evaporated a source outside the structure bounds");
        } finally {
            sweep.release(level);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames", timeoutTicks = 80)
    public static void ritualEvaporationStaysDryAfterScheduledSourceAndChannelTicks(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos bottom = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos top = bottom.above(4);
        for (int y = 0; y <= 4; y++) {
            BlockPos pos = bottom.above(y);
            for (Direction side : Direction.Plane.HORIZONTAL) level.setBlock(pos.relative(side), Blocks.GLASS.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(bottom.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(top, Fluids.WATER.getSource(false).createLegacyBlock(), Block.UPDATE_ALL);
        level.setBlock(top.below(), Fluids.FLOWING_WATER.getFlowing(8, true).createLegacyBlock(), Block.UPDATE_ALL);
        level.setBlock(bottom.above(2), LinedStairBlock.withFluidState(ModBlocks.LINED_STAIRS.get().defaultBlockState(),
                Fluids.WATER.getSource(false)), Block.UPDATE_ALL);
        level.setBlock(bottom.above(), ModBlocks.ZENIONITE_STAIRS.get().defaultBlockState(), Block.UPDATE_ALL);
        var lanes = (ZenioniteStairBlockEntity) level.getBlockEntity(bottom.above());
        lanes.setFluid(ZenioniteStairBlockEntity.Lane.LEFT, Fluids.WATER.getSource(false));
        lanes.setFluid(ZenioniteStairBlockEntity.Lane.RIGHT, ModFluids.STAR_TOUCHED_LAVA.get().getSource(false));
        level.setBlock(bottom, Fluids.FLOWING_WATER.getFlowing(8, true).createLegacyBlock(), Block.UPDATE_ALL);
        level.scheduleTick(top, Fluids.WATER, 5);
        level.scheduleTick(bottom.above(2), Fluids.WATER, 5);

        var sweep = new DragonEggSacrificeEvents.RuinEvaporation(BoundingBox.fromCorners(bottom, top));
        sweep.finish();
        sweep.tick(level);
        helper.runAfterDelay(1, () -> {
            try {
                sweep.tick(level);
                helper.assertTrue(sweep.isFinished(), "A dry structure did not finish its settling sweep");
            } finally {
                sweep.release(level);
            }
        });
        helper.runAfterDelay(40, () -> {
            for (int y = 0; y <= 4; y++) helper.assertTrue(level.getFluidState(bottom.above(y)).isEmpty(),
                    "A scheduled tick recreated evaporated channel liquid at height " + y);
            helper.assertTrue(lanes.getFluid(ZenioniteStairBlockEntity.Lane.LEFT).isEmpty()
                            && lanes.getFluid(ZenioniteStairBlockEntity.Lane.RIGHT).isEmpty(),
                    "A stored Zenionite lane refilled after evaporation");
            helper.assertTrue(level.getBlockState(bottom.above(2)).is(ModBlocks.LINED_STAIRS.get())
                            && level.getBlockState(bottom.above()).is(ModBlocks.ZENIONITE_STAIRS.get()),
                    "The dry channel stairs were removed");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void rejoiningBuriedPlayerRestoresReadyState(GameTestHelper helper) {
        List<Packet<?>> packets = new ArrayList<>();
        ServerPlayer player = burialLoginPlayer(helper, packets);
        try {
            player.setPos(10.5D, 80D, 20.5D);
            player.getFoodData().setFoodLevel(13);
            BuriedInSandState.activate(player);
            CompoundTag saved = player.getPersistentData().copy();
            BuriedInSandState.deactivate(player);
            player.getPersistentData().merge(saved);
            player.setPos(11D, 81D, 21D);
            player.getFoodData().setFoodLevel(20);

            BuriedInSandEvents.onPlayerLoggedIn(new PlayerEvent.PlayerLoggedInEvent(player));

            assertBurialLoginPacket(helper, packets,
                    new BeginBuriedInSandS2CPacket(player.getId(), false));
            helper.assertTrue(BuriedInSandState.isActive(player)
                            && BuriedInSandState.getX(player) == 10.5D
                            && BuriedInSandState.getY(player) == 80D
                            && BuriedInSandState.getZ(player) == 20.5D
                            && BuriedInSandState.getFood(player) == 13,
                    "Rejoining reset the saved burial position or food instead of restoring the ready state");
        } finally {
            player.getAdvancements().stopListening();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void rejoiningEscapedPlayerDoesNotRestartBurial(GameTestHelper helper) {
        List<Packet<?>> packets = new ArrayList<>();
        ServerPlayer player = burialLoginPlayer(helper, packets);
        try {
            BuriedInSandState.activate(player);
            BuriedInSandState.deactivate(player);

            BuriedInSandEvents.onPlayerLoggedIn(new PlayerEvent.PlayerLoggedInEvent(player));

            assertBurialLoginPacket(helper, packets, new EndBuriedInSandS2CPacket(player.getId()));
            helper.assertTrue(!BuriedInSandState.isActive(player),
                    "An already escaped player was buried again simply by logging into Endless Sands");
        } finally {
            player.getAdvancements().stopListening();
        }
        helper.succeed();
    }

    private static ServerPlayer burialLoginPlayer(GameTestHelper helper, List<Packet<?>> packets) {
        var server = helper.getLevel().getServer();
        var destination = server.getLevel(ModDimensions.ENDLESS_SANDS_LEVEL);
        helper.assertTrue(destination != null, "Endless Sands did not load for the burial login check");
        ServerPlayer player = new ServerPlayer(server, destination,
                new GameProfile(UUID.randomUUID(), "BurialLoginTest"));
        Connection connection = new Connection(PacketFlow.SERVERBOUND) {
            @Override
            public void send(Packet<?> packet) {
                packets.add(packet);
            }
        };
        player.connection = new ServerGamePacketListenerImpl(server, connection, player);
        return player;
    }

    private static void assertBurialLoginPacket(GameTestHelper helper, List<Packet<?>> packets, Object message) {
        helper.assertTrue(packets.size() == 1 && packets.get(0) instanceof ClientboundCustomPayloadPacket,
                "Login did not send exactly one authoritative burial-state packet");
        ClientboundCustomPayloadPacket actual = (ClientboundCustomPayloadPacket) packets.get(0);
        ClientboundCustomPayloadPacket expected = (ClientboundCustomPayloadPacket)
                ModMessages.CHANNEL.toVanillaPacket(message, NetworkDirection.PLAY_TO_CLIENT);
        FriendlyByteBuf actualData = actual.getData();
        FriendlyByteBuf expectedData = expected.getData();
        try {
            helper.assertTrue(actual.getIdentifier().equals(expected.getIdentifier())
                            && actualData.equals(expectedData),
                    "Login sent the wrong burial state or kept waiting for a dimension transfer that already finished");
        } finally {
            actualData.release();
            expectedData.release();
        }
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void registrationCapacityAndCapabilities(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        BlockState state = ModBlocks.ZENIONITE_PORTAL_FRAME.get().defaultBlockState();
        helper.assertTrue(!state.getValue(ZenionitePortalFrameBlock.POWERED),
                "The portal frame started powered without RF");
        helper.assertTrue(!state.getValue(ZenionitePortalFrameBlock.BEDROCK),
                "The portal frame started with Bedrock inserted");
        helper.assertTrue(state.getBlock().getStateDefinition().getPossibleStates().size() == 1296,
                "Frame state definitions did not include the four three-way connection ports");
        helper.assertTrue(ModBlockEntities.ZENIONITE_PORTAL_FRAME.isPresent(),
                "The portal frame block entity type was not registered");

        helper.setBlock(pos, state);
        ZenionitePortalFrameBlockEntity frame = frame(helper, pos);
        helper.assertTrue(frame.getEnergyCapacity()
                        == ZenionitePortalFrameBlockEntity.ENERGY_CAPACITY
                        * EndlessSandsConfig.getRfMultiplier(),
                "Portal frame capacity was not 3 RF times the RF multiplier");
        long lossWindowTicks = (long) EndlessSandsConfig.DEFAULT_RF_TRANSFER_INTERVAL_TICKS
                * ZenionitePortalFrameBlockEntity.LOSS_INTERVAL_MULTIPLIER;
        long twoChargerProduction = lossWindowTicks
                / ZenioniteChargerBlockEntity.PRODUCTION_TICKS * 2L;
        helper.assertTrue(twoChargerProduction
                        > ZenionitePortalFrameBlockEntity.MINIMUM_PORTAL_FRAMES,
                "Two normal chargers did not outproduce a full portal's aggregate passive loss");

        for (Direction direction : Direction.values()) {
            IEnergyStorage energy = energy(frame, direction);
            helper.assertTrue(energy.canReceive() && !energy.canExtract(),
                    direction + " was not exposed as an RF probe face");
            helper.assertTrue(energy.getMaxEnergyStored() == frame.getEnergyCapacity(),
                    direction + " reported the wrong capacity");
        }
        frame.fillEnergyToCapacity();
        helper.assertTrue(frame.getEnergyStored() == frame.getEnergyCapacity(),
                "The admin fill path did not maximize portal-frame RF");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void acceptsBedrockAndRejectsEnderEyes(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.ZENIONITE_PORTAL_FRAME.get().defaultBlockState());
        BlockPos absolutePos = helper.absolutePos(pos);
        FakePlayer player = FakePlayerFactory.getMinecraft(helper.getLevel());
        BlockHitResult hit = new BlockHitResult(
                Vec3.atCenterOf(absolutePos), Direction.UP, absolutePos, false);

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ENDER_EYE));
        player.getMainHandItem().useOn(new UseOnContext(
                player, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(!helper.getBlockState(pos)
                        .getValue(ZenionitePortalFrameBlock.BEDROCK),
                "A vanilla Ender Eye filled the Zenionite Portal Frame");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BEDROCK));
        BlockState state = helper.getBlockState(pos);
        InteractionResult result = state.getBlock().use(
                state, helper.getLevel(), absolutePos, player,
                InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(result.consumesAction(),
                "Bedrock insertion did not consume the interaction");
        helper.assertTrue(helper.getBlockState(pos)
                        .getValue(ZenionitePortalFrameBlock.BEDROCK),
                "Bedrock did not fill the Zenionite Portal Frame");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void invalidPoweredFrameBreaksWithoutDrops(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.ZENIONITE_PORTAL_FRAME.get().defaultBlockState());
        ZenionitePortalFrameBlockEntity frame = frame(helper, pos);
        IEnergyStorage energy = energy(frame, Direction.DOWN);

        helper.assertTrue(energy.receiveEnergy(1, true) == 1,
                "A simulated RF probe did not report the frame's available capacity");
        helper.assertTrue(helper.getBlockState(pos).is(ModBlocks.ZENIONITE_PORTAL_FRAME.get()),
                "A simulated RF probe broke the frame");
        helper.assertTrue(energy.receiveEnergy(1, false) == 0,
                "An invalid portal structure accepted RF");
        helper.assertTrue(helper.getBlockState(pos).isAir(),
                "The invalid powered frame did not break");

        BlockPos absolutePos = helper.absolutePos(pos);
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(
                ItemEntity.class,
                new AABB(absolutePos).inflate(1.0D),
                item -> item.getItem().is(ModBlocks.ZENIONITE_PORTAL_FRAME.get().asItem())
        );
        helper.assertTrue(drops.isEmpty(),
                "The invalid powered frame dropped an item");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void exactPortalRoutesBatteryPowerThroughF1F2AndF3(GameTestHelper helper) {
        PortalFixture portal = placePortal(helper, PORTAL_CENTER, Direction.Axis.Z);
        Direction batterySide = Direction.NORTH;
        Direction crossSide = Direction.EAST;
        BlockPos batteryPos = PORTAL_CENTER.relative(batterySide, 2);
        BlockPos f1Pos = batteryPos.relative(crossSide);
        BlockPos cornerPos = f1Pos.relative(crossSide);
        BlockPos f2Pos = cornerPos.relative(batterySide.getOpposite());
        BlockPos f3Pos = f2Pos.relative(batterySide.getOpposite());

        helper.assertTrue(portal.frames().size()
                        == ZenionitePortalFrameBlockEntity.MINIMUM_PORTAL_FRAMES,
                "The strict portal fixture did not contain exactly ten frames");
        for (BlockPos framePos : portal.frames()) {
            helper.assertTrue(ZenionitePortalFrameBlockEntity.isValidCircuit(
                            helper.getLevel(), helper.absolutePos(framePos)),
                    "A frame in the exact portal structure was rejected at " + framePos);
        }
        helper.assertTrue(ZenionitePortalFrameBlockEntity.isBatteryInValidCircuit(
                        helper.getLevel(), helper.absolutePos(batteryPos)),
                "The valid portal battery was not exposed to the beacon gate control");

        ZenionitePortalFrameBlockEntity f1 = frame(helper, f1Pos);
        ZenionitePortalFrameBlockEntity f2 = frame(helper, f2Pos);
        ZenionitePortalFrameBlockEntity f3 = frame(helper, f3Pos);
        ZenionitePortalFrameBlockEntity.updatePortalState(helper.getLevel(), helper.absolutePos(f1Pos));
        assertPorts(helper, f1Pos, Direction.WEST, null, Direction.EAST);
        assertPorts(helper, f2Pos, Direction.NORTH, null, Direction.SOUTH);
        assertPorts(helper, f3Pos, Direction.NORTH, Direction.SOUTH, null);
        helper.assertTrue(energy(f1, Direction.DOWN).receiveEnergy(1, false) == 0,
                "F1 accepted current from a side not attached to its battery");
        helper.assertTrue(helper.getBlockState(f1Pos).is(ModBlocks.ZENIONITE_PORTAL_FRAME.get()),
                "A valid F1 frame broke after refusing a wrong-side input");

        ZenioniteBatteryBlockEntity battery = battery(helper, batteryPos);
        helper.assertTrue(energy(battery, Direction.DOWN).receiveEnergy(5, false) == 5,
                "The battery did not accept enough RF to feed both F1 paths");
        int transferInterval = EndlessSandsConfig.getRfTransferIntervalTicks();
        tickBattery(helper, batteryPos, battery, transferInterval * 5);
        helper.assertTrue(f1.getEnergyStored() == 3,
                "Current did not enter the selected F1 frame from its battery");

        tickFrame(helper, f1Pos, f1, transferInterval - 1);
        helper.assertTrue(f1.getEnergyStored() == 3 && f2.getEnergyStored() == 0,
                "F1 transferred RF before the configured interval");
        tickFrame(helper, f1Pos, f1, 1);
        helper.assertTrue(f1.getEnergyStored() == 2 && f2.getEnergyStored() == 1,
                "F1 did not route RF across the unrestricted corner into F2");
        tickFrame(helper, f1Pos, f1, transferInterval);
        helper.assertTrue(f1.getEnergyStored() == 1 && f2.getEnergyStored() == 2,
                "F1 did not continue routing toward F2");

        tickFrame(helper, f2Pos, f2, transferInterval);
        helper.assertTrue(f2.getEnergyStored() == 1 && f3.getEnergyStored() == 1,
                "F2 did not output toward the middle F3 frame");
        tickFrame(helper, f3Pos, f3, transferInterval);
        helper.assertTrue(f3.getEnergyStored() == 1,
                "F3 output RF even though it must be an input-only endpoint");

        tickFrame(helper, f1Pos, f1,
                transferInterval * (ZenionitePortalFrameBlockEntity.LOSS_INTERVAL_MULTIPLIER - 2) - 1);
        helper.assertTrue(f1.getEnergyStored() == 1,
                "F1 lost its remaining RF before one hundred transfer intervals elapsed");
        tickFrame(helper, f1Pos, f1, 1);
        helper.assertTrue(f1.getEnergyStored() == 0,
                "F1 did not lose one RF after one hundred transfer intervals");
        helper.assertTrue(!helper.getBlockState(f1Pos)
                        .getValue(ZenionitePortalFrameBlock.POWERED),
                "An empty F1 frame retained its powered texture state");

        for (int x = PORTAL_CENTER.getX() - 1; x <= PORTAL_CENTER.getX() + 1; x++) {
            for (int z = PORTAL_CENTER.getZ() - 1; z <= PORTAL_CENTER.getZ() + 1; z++) {
                helper.assertTrue(helper.getBlockState(new BlockPos(x, 1, z)).is(Blocks.AIR),
                        "Powering the structure without Bedrock created a portal");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void chargedBedrockFramesOpenAndClosePortal(GameTestHelper helper) {
        PortalFixture portal = placePortal(helper, PORTAL_CENTER, Direction.Axis.Z);

        for (BlockPos framePosition : portal.frames()) {
            helper.setBlock(framePosition, helper.getBlockState(framePosition)
                    .setValue(ZenionitePortalFrameBlock.BEDROCK, true));
            frame(helper, framePosition).fillEnergyToCapacity();
        }
        ZenionitePortalFrameBlockEntity.updatePortalState(
                helper.getLevel(), helper.absolutePos(portal.frames().get(0)));

        for (int x = PORTAL_CENTER.getX() - 1; x <= PORTAL_CENTER.getX() + 1; x++) {
            for (int z = PORTAL_CENTER.getZ() - 1; z <= PORTAL_CENTER.getZ() + 1; z++) {
                helper.assertTrue(helper.getBlockState(new BlockPos(x, 1, z))
                                .is(ModBlocks.ZENIONITE_PORTAL.get()),
                        "A ready gate did not fill its 3x3 interior with portal blocks");
                helper.assertTrue(!helper.getBlockState(new BlockPos(x, 1, z))
                                .getValue(ZenionitePortalBlock.TRANSFER_ACTIVE),
                        "A newly opened gate did not start on its prison-realm animation");
            }
        }

        BlockPos firstBattery = portal.batteries().get(0);
        ZenionitePortalFrameBlockEntity.PortalConnection connection =
                ZenionitePortalFrameBlockEntity.getActivePortalForBattery(
                        helper.getLevel(), helper.absolutePos(firstBattery));
        helper.assertTrue(connection != null
                        && connection.center().equals(helper.absolutePos(PORTAL_CENTER))
                        && connection.oppositeBattery().equals(
                        helper.absolutePos(portal.batteries().get(1))),
                "The active gate did not resolve its center and opposite battery");
        ZenionitePortalFrameBlockEntity.setPortalTransferActive(
                helper.getLevel(), helper.absolutePos(PORTAL_CENTER), true);
        helper.assertTrue(helper.getBlockState(PORTAL_CENTER)
                        .getValue(ZenionitePortalBlock.TRANSFER_ACTIVE),
                "The active gate did not switch to its transfer animation");

        BlockPos disabledFrame = portal.frames().get(0);
        helper.setBlock(disabledFrame, helper.getBlockState(disabledFrame)
                .setValue(ZenionitePortalFrameBlock.BEDROCK, false));
        ZenionitePortalFrameBlockEntity.updatePortalState(
                helper.getLevel(), helper.absolutePos(disabledFrame));

        for (int x = PORTAL_CENTER.getX() - 1; x <= PORTAL_CENTER.getX() + 1; x++) {
            for (int z = PORTAL_CENTER.getZ() - 1; z <= PORTAL_CENTER.getZ() + 1; z++) {
                helper.assertTrue(helper.getBlockState(new BlockPos(x, 1, z)).isAir(),
                        "The portal remained after one frame lost its Bedrock");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void quarterTurnArbitraryFacingAndCornerBatteriesAreValid(
            GameTestHelper helper
    ) {
        PortalFixture portal = placePortal(helper, PORTAL_CENTER, Direction.Axis.X);
        for (BlockPos framePos : portal.frames()) {
            helper.setBlock(framePos, helper.getBlockState(framePos)
                    .setValue(ZenionitePortalFrameBlock.FACING, Direction.NORTH));
        }
        helper.setBlock(new BlockPos(1, 1, 1),
                ModBlocks.ZENIONITE_BATTERY.get().defaultBlockState());
        helper.setBlock(new BlockPos(5, 1, 1),
                ModBlocks.ZENIONITE_BATTERY.get().defaultBlockState());
        helper.setBlock(new BlockPos(1, 1, 5),
                ModBlocks.ZENIONITE_BATTERY.get().defaultBlockState());
        helper.setBlock(new BlockPos(5, 1, 5),
                ModBlocks.ZENIONITE_BATTERY.get().defaultBlockState());
        helper.setBlock(PORTAL_CENTER, Blocks.STONE);

        for (BlockPos framePos : portal.frames()) {
            helper.assertTrue(ZenionitePortalFrameBlockEntity.isValidCircuit(
                            helper.getLevel(), helper.absolutePos(framePos)),
                    "The rotated portal, arbitrary frame facing, or corner batteries were rejected");
        }

        BlockPos middleBatteryPos = PORTAL_CENTER.relative(Direction.WEST, 2);
        ZenioniteBatteryBlockEntity middleBattery = battery(helper, middleBatteryPos);
        helper.assertTrue(energy(middleBattery, Direction.DOWN).receiveEnergy(2, false) == 2,
                "The middle battery did not accept the regression-test RF");
        tickBattery(helper, middleBatteryPos, middleBattery,
                EndlessSandsConfig.getRfTransferIntervalTicks() * 2);
        helper.assertTrue(helper.getBlockState(middleBatteryPos.relative(Direction.NORTH))
                        .is(ModBlocks.ZENIONITE_PORTAL_FRAME.get())
                        && helper.getBlockState(middleBatteryPos.relative(Direction.SOUTH))
                        .is(ModBlocks.ZENIONITE_PORTAL_FRAME.get()),
                "A powered middle battery destroyed one of its valid neighboring F1 frames");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void missingBatteryAndOldLoopsAreInvalid(GameTestHelper helper) {
        placePortal(helper, PORTAL_CENTER, Direction.Axis.Z);
        BlockPos batteryPos = PORTAL_CENTER.relative(Direction.NORTH, 2);
        helper.setBlock(batteryPos, Blocks.AIR);
        BlockPos f1Pos = batteryPos.relative(Direction.EAST);
        helper.assertTrue(!ZenionitePortalFrameBlockEntity.isValidCircuit(
                        helper.getLevel(), helper.absolutePos(f1Pos)),
                "A portal missing one of its two batteries was accepted");

        clearPortalArea(helper);
        List<BlockPos> oldLoop = rectanglePerimeter(1, 1, 1, 4, 3);
        for (BlockPos pos : oldLoop) {
            helper.setBlock(pos, ModBlocks.ZENIONITE_PORTAL_FRAME.get().defaultBlockState());
        }
        helper.assertTrue(!ZenionitePortalFrameBlockEntity.isValidCircuit(
                        helper.getLevel(), helper.absolutePos(oldLoop.get(0))),
                "The old generic ten-frame loop was still accepted");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void rfAndTimersPersistAcrossNbtRoundTrip(GameTestHelper helper) {
        placePortal(helper, PORTAL_CENTER, Direction.Axis.Z);
        BlockPos batteryPos = PORTAL_CENTER.relative(Direction.NORTH, 2);
        BlockPos f1Pos = batteryPos.relative(Direction.WEST);
        ZenionitePortalFrameBlockEntity original = frame(helper, f1Pos);
        energy(original, Direction.EAST).receiveEnergy(1, false);

        CompoundTag saved = original.saveWithoutMetadata();
        ZenionitePortalFrameBlockEntity restored = new ZenionitePortalFrameBlockEntity(
                helper.absolutePos(f1Pos), helper.getBlockState(f1Pos));
        restored.load(saved);

        helper.assertTrue(restored.getEnergyStored() == 1,
                "The portal frame lost RF during an NBT round trip");
        helper.assertTrue(restored.getTransferCooldownTicks()
                        == EndlessSandsConfig.getRfTransferIntervalTicks(),
                "The transfer timer did not persist");
        helper.assertTrue(restored.getLossCooldownTicks()
                        == EndlessSandsConfig.getRfTransferIntervalTicks()
                        * ZenionitePortalFrameBlockEntity.LOSS_INTERVAL_MULTIPLIER,
                "The passive-loss timer did not persist");
        helper.succeed();
    }


    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void largeGateAcceptsAllRotationsAndShowsDirectionalPorts(GameTestHelper helper) {
        BlockPos center = new BlockPos(4, 2, 4);
        for (Rotation rotation : Rotation.values()) {
            PortalFixture portal = placeLargePortal(helper, center, rotation);
            helper.assertTrue(portal.frames().size() == 18, "The large fixture must contain 18 frames");
            for (BlockPos position : portal.frames()) {
                helper.assertTrue(ZenionitePortalFrameBlockEntity.isValidCircuit(
                        helper.getLevel(), helper.absolutePos(position)), "Large gate rejected " + rotation + " " + position);
            }
            ZenionitePortalFrameBlockEntity.updatePortalState(
                    helper.getLevel(), helper.absolutePos(portal.frames().get(0)));
            // Independent expected NW path from the user's diagram, then rotate the expectations.
            assertPorts(helper, center.offset(new BlockPos(-3, 0, -1).rotate(rotation)),
                    rotation.rotate(Direction.SOUTH), null, rotation.rotate(Direction.EAST));
            assertPorts(helper, center.offset(new BlockPos(-2, 0, -1).rotate(rotation)),
                    rotation.rotate(Direction.WEST), null, rotation.rotate(Direction.NORTH));
            assertPorts(helper, center.offset(new BlockPos(-1, 0, -2).rotate(rotation)),
                    rotation.rotate(Direction.WEST), null, rotation.rotate(Direction.NORTH));
            assertPorts(helper, center.offset(new BlockPos(-1, 0, -3).rotate(rotation)),
                    rotation.rotate(Direction.SOUTH), null, rotation.rotate(Direction.EAST));
            assertPorts(helper, center.offset(new BlockPos(0, 0, -3).rotate(rotation)),
                    rotation.rotate(Direction.WEST), rotation.rotate(Direction.EAST), null);
            for (BlockPos batteryPos : portal.batteries()) {
                helper.assertTrue(ZenionitePortalFrameBlockEntity.isBatteryInValidCircuit(
                        helper.getLevel(), helper.absolutePos(batteryPos)), "Large gate battery was not recognized");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void largeGateRoutesBatteryPowerToBothInputOnlyEndpoints(GameTestHelper helper) {
        BlockPos center = new BlockPos(4, 2, 4);
        PortalFixture portal = placeLargePortal(helper, center, Rotation.NONE);
        // The diagonal relay corner may contain any block, including another battery.
        helper.setBlock(center.offset(-2, 0, -2), ModBlocks.ZENIONITE_BATTERY.get());
        for (BlockPos batteryPos : portal.batteries()) battery(helper, batteryPos).fillEnergyToCapacity();
        int interval = EndlessSandsConfig.getRfTransferIntervalTicks();
        for (int step = 0; step < 70; step++) {
            for (BlockPos batteryPos : portal.batteries()) {
                tickBattery(helper, batteryPos, battery(helper, batteryPos), interval);
            }
            for (BlockPos framePos : portal.frames()) {
                tickFrame(helper, framePos, frame(helper, framePos), interval);
            }
        }
        for (BlockPos framePos : portal.frames()) {
            helper.assertTrue(frame(helper, framePos).getEnergyStored() > 0,
                    "Battery RF did not reach large-gate frame " + framePos);
        }
        for (int z : new int[]{-3, 3}) {
            BlockPos sinkPos = center.offset(0, 0, z);
            ZenionitePortalFrameBlockEntity sink = frame(helper, sinkPos);
            int before = sink.getEnergyStored();
            tickFrame(helper, sinkPos, sink, interval * 2);
            helper.assertTrue(before == sink.getEnergyStored(), "An input-only endpoint exported RF");
            helper.assertTrue(energy(sink, Direction.WEST).receiveEnergy(1, false) == 0,
                    "A sink accepted direct external RF instead of routed frame input");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void largeGateFillsOnlyInteriorAirAndUpdatesEveryPortalCell(GameTestHelper helper) {
        BlockPos center = new BlockPos(4, 2, 4);
        PortalFixture portal = placeLargePortal(helper, center, Rotation.CLOCKWISE_90);
        helper.setBlock(center, Blocks.STONE);
        helper.setBlock(center.offset(0, 0, 1), Blocks.GLASS);
        chargeAndFillFrames(helper, portal);
        int portalCount = 0;
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                BlockPos position = center.offset(x, 0, z);
                if (helper.getBlockState(position).is(ModBlocks.ZENIONITE_PORTAL.get())) {
                    portalCount++;
                    helper.assertTrue(Math.abs(x) + Math.abs(z) <= 2, "Portal escaped the shaped interior");
                    helper.assertTrue(ZenionitePortalFrameBlockEntity.isPortalInteriorActive(
                            helper.getLevel(), helper.absolutePos(position)), "A valid outer portal cell was rejected");
                }
            }
        }
        helper.assertTrue(portalCount == 11, "Expected 13 interior cells minus two occupied blocks");
        helper.assertTrue(helper.getBlockState(center).is(Blocks.STONE)
                && helper.getBlockState(center.offset(0, 0, 1)).is(Blocks.GLASS), "Gate overwrote interior blocks");
        for (BlockPos batteryPos : portal.batteries()) {
            var connection = ZenionitePortalFrameBlockEntity.getActivePortalForBattery(
                    helper.getLevel(), helper.absolutePos(batteryPos));
            helper.assertTrue(connection != null && connection.center().equals(helper.absolutePos(center)),
                    "Occupied center disabled the active gate's beacon connection");
        }
        ZenionitePortalFrameBlockEntity.setPortalTransferActive(helper.getLevel(), helper.absolutePos(center), true);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            helper.assertTrue(helper.getBlockState(center.relative(side, 2))
                    .getValue(ZenionitePortalBlock.TRANSFER_ACTIVE), "Transfer state missed an outer portal tip");
        }
        helper.setBlock(center, Blocks.AIR);
        ZenionitePortalFrameBlockEntity.updatePortalState(
                helper.getLevel(), helper.absolutePos(portal.frames().get(0)));
        helper.assertTrue(helper.getBlockState(center).is(ModBlocks.ZENIONITE_PORTAL.get()),
                "Removing the occupied center did not let it fill with portal");
        helper.assertTrue(helper.getBlockState(center).getValue(ZenionitePortalBlock.TRANSFER_ACTIVE),
                "A newly cleared interior cell lost the ongoing transfer state");
        BlockPos broken = portal.frames().get(0);
        helper.setBlock(broken, helper.getBlockState(broken).setValue(ZenionitePortalFrameBlock.BEDROCK, false));
        ZenionitePortalFrameBlockEntity.updatePortalState(helper.getLevel(), helper.absolutePos(broken));
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                helper.assertTrue(!helper.getBlockState(center.offset(x, 0, z)).is(ModBlocks.ZENIONITE_PORTAL.get()),
                        "Gate left behind an active portal after losing Bedrock");
            }
        }
        helper.assertTrue(helper.getBlockState(center.offset(0, 0, 1)).is(Blocks.GLASS),
                "Closing the portal removed an occupied cell");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void largeGateRevalidatesCachedShapeAndRequiresSameHeight(GameTestHelper helper) {
        BlockPos center = new BlockPos(4, 2, 4);
        PortalFixture portal = placeLargePortal(helper, center, Rotation.NONE);
        BlockPos probe = center.offset(-3, 0, -1);
        helper.assertTrue(ZenionitePortalFrameBlockEntity.isValidCircuit(
                helper.getLevel(), helper.absolutePos(probe)), "Initial shape was invalid");
        BlockPos missing = center.offset(0, 0, 3);
        BlockState state = helper.getBlockState(missing);
        helper.setBlock(missing, Blocks.AIR);
        helper.setBlock(missing.above(), state);
        helper.assertTrue(!ZenionitePortalFrameBlockEntity.isValidCircuit(
                helper.getLevel(), helper.absolutePos(probe)), "Cached gate accepted a frame on another Y level");
        helper.setBlock(missing.above(), Blocks.AIR);
        helper.setBlock(missing, state);
        helper.assertTrue(ZenionitePortalFrameBlockEntity.isValidCircuit(
                helper.getLevel(), helper.absolutePos(probe)), "Repaired gate was not rediscovered");
        helper.setBlock(portal.batteries().get(0), Blocks.AIR);
        helper.assertTrue(!ZenionitePortalFrameBlockEntity.isValidCircuit(
                helper.getLevel(), helper.absolutePos(probe)), "Cached gate accepted a missing battery");
        helper.assertTrue(energy(frame(helper, probe), Direction.SOUTH).receiveEnergy(1, false) == 0
                        && helper.getBlockState(probe).isAir(),
                "Invalid large-gate frame did not reject RF and break without drops");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void largeGateRetainsPharaohCompletionAndCanReopen(GameTestHelper helper) {
        BlockPos center = new BlockPos(4, 2, 4);
        PortalFixture portal = placeLargePortal(helper, center, Rotation.NONE);
        BlockPos chargerPos = portal.batteries().get(0).below();
        BlockPos corner = center.offset(-2, 0, -2);
        helper.setBlock(chargerPos, ModBlocks.CREATIVE_ZENIONITE_CHARGER.get());
        helper.setBlock(corner, ModBlocks.ZENIONITE_CHARGER.get());
        chargeAndFillFrames(helper, portal);
        helper.assertTrue(!ZenionitePortalFrameBlockEntity.canAcceptDragonEgg(
                        helper.getLevel(), helper.absolutePos(center.above())),
                "An ordinary gate accepted the egg before imprisoning the Pharaoh");
        helper.assertTrue(ZenionitePortalFrameBlockEntity.completePortalWithPharaoh(
                helper.getLevel(), helper.absolutePos(center)), "Pharaoh completion rejected the large gate");
        for (BlockPos pos : portal.frames()) {
            helper.assertTrue(frame(helper, pos).isPharaohGate()
                            && !helper.getBlockState(pos).getValue(ZenionitePortalFrameBlock.BEDROCK),
                    "A large-gate frame did not consume Bedrock and enter ritual mode");
        }
        for (BlockPos pos : new BlockPos[]{chargerPos, corner}) {
            ZenioniteChargerBlockEntity charger = (ZenioniteChargerBlockEntity) helper.getBlockEntity(pos);
            helper.assertTrue(charger.isPharaohGate(), "A gate charger did not enter ritual mode");
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            helper.assertTrue(helper.getBlockState(center.relative(side, 2))
                    .getValue(ZenionitePortalBlock.PHARAOH_IMPRISONED), "Outer portal tip missed Pharaoh completion");
        }
        helper.assertTrue(ZenionitePortalFrameBlockEntity.getActivePortalForBattery(
                helper.getLevel(), helper.absolutePos(portal.batteries().get(0))) == null,
                "A completed gate still allowed beacon imprisonment");
        helper.assertTrue(!ZenionitePortalFrameBlockEntity.canAcceptDragonEgg(
                        helper.getLevel(), helper.absolutePos(center.above())),
                "The drained Pharaoh gate accepted the egg before mystical RF restored its power");
        for (BlockPos pos : portal.frames()) {
            frame(helper, pos).fillEnergyToCapacity();
        }
        ZenionitePortalFrameBlockEntity.updatePortalState(helper.getLevel(),
                helper.absolutePos(portal.frames().get(0)));
        helper.assertTrue(helper.getBlockState(center).is(ModBlocks.ZENIONITE_PORTAL.get())
                        && helper.getBlockState(center)
                        .getValue(ZenionitePortalBlock.PHARAOH_IMPRISONED),
                "Mystical RF did not reopen the completed portal with its Endless Sands texture state");
        helper.assertTrue(helper.getBlockState(center.above())
                        .is(ModBlocks.ZENIONITE_SACRIFICE_HOLDER.get())
                        && ZenionitePortalFrameBlockEntity.canAcceptDragonEgg(
                        helper.getLevel(), helper.absolutePos(center.above())),
                "The reopened gate did not create its centered Dragon Egg sacrifice holder");
        BlockState holder = helper.getBlockState(center.above());
        helper.assertTrue(holder.getRenderShape() == RenderShape.INVISIBLE
                        && holder.getShape(helper.getLevel(), helper.absolutePos(center.above()))
                        .bounds().equals(new AABB(0, 0, 0, 1, 1, 1)),
                "The empty sacrifice holder was not an invisible full-cube interaction target");
        helper.assertTrue(holder.setValue(ZenioniteSacrificeHolderBlock.OCCUPIED, true)
                        .getRenderShape() == RenderShape.MODEL,
                "The accepted Dragon Egg lost its visible model");
        helper.assertTrue(!ZenionitePortalFrameBlockEntity.canAcceptDragonEgg(
                        helper.getLevel(), helper.absolutePos(center.above().east())),
                "The Pharaoh gate accepted an egg outside the center of its chains");

        ZenionitePortalFrameBlockEntity.completeDragonEggSacrifice(
                helper.getLevel(), helper.absolutePos(center));
        for (BlockPos position : portal.frames()) {
            ZenionitePortalFrameBlockEntity frame = frame(helper, position);
            CompoundTag saved = frame.saveWithoutMetadata();
            frame.load(saved);
            helper.assertTrue(frame.isSacrificeComplete(),
                    "A completed egg sacrifice was lost after reloading a portal frame");
        }
        ZenionitePortalFrameBlockEntity.updatePortalState(
                helper.getLevel(), helper.absolutePos(portal.frames().get(0)));
        helper.assertTrue(helper.getBlockState(center.above()).isAir()
                        && !ZenionitePortalFrameBlockEntity.canAcceptDragonEgg(
                        helper.getLevel(), helper.absolutePos(center.above())),
                "The completed sacrifice recreated its holder or accepted another egg");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void cinematicSandCannotDropPocketSandWhenItsLandingBreaks(GameTestHelper helper) {
        BlockPos blocked = helper.absolutePos(new BlockPos(4, 2, 4));
        BlockState layerState = ModBlocks.CURSED_SAND_LAYER.get().defaultBlockState()
                .setValue(CursedSandLayerBlock.LAYERS, 3);
        CursedSandLayerBlock layers = (CursedSandLayerBlock) layerState.getBlock();
        helper.getLevel().setBlock(blocked, Blocks.STONE.defaultBlockState(), 2);
        helper.getLevel().setBlock(blocked.below(), Blocks.STONE.defaultBlockState(), 2);
        FallingBlockEntity falling = FallingBlockEntity.fall(helper.getLevel(), blocked.above(3), layerState);
        falling.dropItem = false;
        try {
            for (int attempt = 0; attempt < 32; attempt++) {
                layers.onBrokenAfterFall(helper.getLevel(), blocked, falling);
            }
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                            new AABB(blocked).inflate(2)).isEmpty(),
                    "A no-drop cinematic layer generated pocket sand after a blocked landing");

            falling.dropItem = true;
            for (int attempt = 0; attempt < 32; attempt++) {
                layers.onBrokenAfterFall(helper.getLevel(), blocked, falling);
            }
            List<ItemEntity> normalDrops = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                    new AABB(blocked).inflate(2));
            helper.assertTrue(!normalDrops.isEmpty(), "Ordinary falling sand lost its normal resource drops");
            normalDrops.forEach(ItemEntity::discard);

            falling.dropItem = false;
            helper.getLevel().setBlock(blocked, ModBlocks.CURSED_SAND_LAYER.get().defaultBlockState(), 2);
            layers.onBrokenAfterFall(helper.getLevel(), blocked, falling);
            helper.assertTrue(helper.getLevel().getBlockState(blocked).is(ModBlocks.CURSED_SAND.get()),
                    "A no-drop layer failed to merge into existing sand");
        } finally {
            falling.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void stormSandKeepsNoDropPolicyThroughSecondaryFalls(GameTestHelper helper) {
        BlockPos center = new BlockPos(4, 2, 4);
        PortalFixture portal = placeLargePortal(helper, center, Rotation.NONE);
        chargeAndFillFrames(helper, portal);
        helper.assertTrue(ZenionitePortalFrameBlockEntity.completePortalWithPharaoh(
                helper.getLevel(), helper.absolutePos(center)), "Could not prepare the Pharaoh gate");
        for (BlockPos framePos : portal.frames()) frame(helper, framePos).fillEnergyToCapacity();
        ZenionitePortalFrameBlockEntity.updatePortalState(helper.getLevel(),
                helper.absolutePos(portal.frames().get(0)));

        var server = helper.getLevel().getServer();
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "StormSandDrops"));
        player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND) {
            @Override
            public void send(Packet<?> packet) { }
        }, player);
        BlockPos holder = helper.absolutePos(center.above());
        player.setPos(holder.getX() + 0.5D, holder.getY(), holder.getZ() + 0.5D);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DRAGON_EGG));
        DragonEggSacrificeEvents.tryBegin(player, holder, InteractionHand.MAIN_HAND);
        helper.assertTrue(DragonEggSacrificeEvents.isInProgress(helper.getLevel(), helper.absolutePos(center)),
                "The no-drop check did not start a real ritual");

        BlockPos settled = helper.absolutePos(new BlockPos(1, 6, 1));
        BlockState sand = ModBlocks.CURSED_SAND_LAYER.get().defaultBlockState();
        CursedSandLayerBlock layers = (CursedSandLayerBlock) sand.getBlock();
        FallingBlockEntity initial = FallingBlockEntity.fall(helper.getLevel(), settled.above(3), sand);
        initial.dropItem = false;
        try {
            helper.getLevel().setBlock(settled.below(), Blocks.STONE.defaultBlockState(), 2);
            helper.getLevel().setBlock(settled, sand, 2);
            layers.onLand(helper.getLevel(), settled, sand, Blocks.AIR.defaultBlockState(), initial);
            helper.assertTrue(DragonEggSacrificeEvents.isStormSand(helper.getLevel(), settled),
                    "A landed storm layer lost its cinematic origin");
            layers.tick(sand, helper.getLevel(), settled, helper.getLevel().random);
            List<FallingBlockEntity> secondary = helper.getLevel().getEntitiesOfClass(
                    FallingBlockEntity.class, new AABB(settled).inflate(2));
            helper.assertTrue(!secondary.isEmpty() && secondary.stream().noneMatch(block -> block.dropItem),
                    "Lateral sand collapse restored item drops on cinematic sand");
            secondary.forEach(FallingBlockEntity::discard);

            helper.getLevel().setBlock(settled.below(), Blocks.AIR.defaultBlockState(), 2);
            helper.getLevel().setBlock(settled, sand, 2);
            layers.onLand(helper.getLevel(), settled, sand, Blocks.AIR.defaultBlockState(), initial);
            layers.tick(sand, helper.getLevel(), settled, helper.getLevel().random);
            secondary = helper.getLevel().getEntitiesOfClass(FallingBlockEntity.class, new AABB(settled).inflate(2));
            helper.assertTrue(!secondary.isEmpty() && secondary.stream().noneMatch(block -> block.dropItem),
                    "A vertical second fall restored item drops on cinematic sand");
            secondary.forEach(FallingBlockEntity::discard);

            helper.getLevel().setBlock(settled, sand, 2);
            DragonEggSacrificeEvents.rememberStormSand(helper.getLevel(), settled);
            helper.getLevel().setBlock(settled, Blocks.AIR.defaultBlockState(), 2);
            helper.getLevel().setBlock(settled, sand, 2);
            helper.assertTrue(!DragonEggSacrificeEvents.isStormSand(helper.getLevel(), settled),
                    "A replacement player-placed layer inherited an old cinematic marker");
            layers.tick(sand, helper.getLevel(), settled, helper.getLevel().random);
            secondary = helper.getLevel().getEntitiesOfClass(FallingBlockEntity.class, new AABB(settled).inflate(2));
            helper.assertTrue(!secondary.isEmpty() && secondary.stream().allMatch(block -> block.dropItem),
                    "Ordinary sand lost drops merely because it was near a ritual");
            secondary.forEach(FallingBlockEntity::discard);
        } finally {
            initial.discard();
            DragonEggSacrificeEvents.logout(new PlayerEvent.PlayerLoggedOutEvent(player));
            player.getAdvancements().stopListening();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void ritualFinalFallIsExactlyFiveByFiveBlocks(GameTestHelper helper) {
        BlockPos feet = helper.absolutePos(new BlockPos(4, 1, 4));
        BlockPos center = feet.above(9);
        for (int y = 2; y <= 9; y++) helper.getLevel().setBlock(feet.above(y), Blocks.AIR.defaultBlockState(), 2);
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                helper.getLevel().setBlock(center.offset(x, 0, z), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        BlockPos outsideSheet = center.east(3);
        helper.getLevel().setBlock(outsideSheet, Blocks.STONE.defaultBlockState(), 2);
        DragonEggSacrificeEvents.spawnFinalSand(helper.getLevel(), feet);
        List<FallingBlockEntity> blocks = helper.getLevel().getEntitiesOfClass(
                FallingBlockEntity.class, new AABB(center).inflate(3));
        try {
            helper.assertTrue(blocks.size() == 25, "The finale did not spawn exactly 25 falling blocks");
            helper.assertTrue(blocks.stream().map(FallingBlockEntity::getStartPos).distinct().count() == 25,
                    "The finale repeated columns instead of making a complete sheet");
            for (FallingBlockEntity block : blocks) {
                BlockPos start = block.getStartPos();
                helper.assertTrue(Math.abs(start.getX() - center.getX()) <= 2
                                && Math.abs(start.getZ() - center.getZ()) <= 2 && start.getY() == center.getY()
                                && block.getBlockState().is(ModBlocks.CURSED_SAND.get()),
                        "The finale spawned outside its five-block footprint or used a thin layer");
            }
            helper.assertTrue(helper.getLevel().getBlockState(outsideSheet).is(Blocks.STONE),
                    "The finale replaced terrain outside its footprint");
        } finally {
            blocks.forEach(FallingBlockEntity::discard);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void ritualFinalFallFitsBelowRoofWithoutReplacingHolder(GameTestHelper helper) {
        BlockPos feet = helper.absolutePos(new BlockPos(4, 1, 4));
        BlockPos center = feet.above(3);
        helper.getLevel().setBlock(feet.above(2), Blocks.AIR.defaultBlockState(), 2);
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                helper.getLevel().setBlock(center.offset(x, 0, z), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        BlockPos roof = center.above();
        BlockPos holder = center.east();
        helper.getLevel().setBlock(roof, Blocks.STONE.defaultBlockState(), 2);
        helper.getLevel().setBlock(holder, ModBlocks.ZENIONITE_SACRIFICE_HOLDER.get().defaultBlockState()
                .setValue(ZenioniteSacrificeHolderBlock.OCCUPIED, true), 2);
        DragonEggSacrificeEvents.spawnFinalSand(helper.getLevel(), feet);
        List<FallingBlockEntity> blocks = helper.getLevel().getEntitiesOfClass(
                FallingBlockEntity.class, new AABB(center).inflate(3));
        try {
            helper.assertTrue(blocks.size() == 24 && blocks.stream().allMatch(block -> block.getStartPos().getY() == center.getY())
                            && blocks.stream().anyMatch(block -> block.getStartPos().equals(center)),
                    "The finale stayed above the roof or missed the clear player column");
            helper.assertTrue(helper.getLevel().getBlockState(roof).is(Blocks.STONE)
                            && helper.getLevel().getBlockState(holder).is(ModBlocks.ZENIONITE_SACRIFICE_HOLDER.get()),
                    "The finale replaced the roof or ritual holder");
        } finally {
            blocks.forEach(FallingBlockEntity::discard);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void ritualBurialUsesEyeHeightAndDetectsFallingSandImmediately(GameTestHelper helper) {
        FakePlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "RitualEyeTest"));
        BlockPos feet = helper.absolutePos(new BlockPos(4, 1, 4));
        player.setPos(feet.getX() + 0.5D, feet.getY(), feet.getZ() + 0.5D);
        BlockPos eye = BlockPos.containing(player.getEyePosition());
        helper.getLevel().setBlock(feet, ModBlocks.CURSED_SAND.get().defaultBlockState(), 2);
        helper.getLevel().setBlock(eye, ModBlocks.CURSED_SAND_LAYER.get().defaultBlockState(), 2);
        helper.assertTrue(!DragonEggSacrificeEvents.isHeadBuried(player),
                "Sand below the eyes triggered burial early");
        helper.getLevel().setBlock(eye, ModBlocks.CURSED_SAND_LAYER.get().defaultBlockState()
                .setValue(CursedSandLayerBlock.LAYERS, 3), 2);
        helper.assertTrue(DragonEggSacrificeEvents.isHeadBuried(player),
                "A settled sand layer covering the eyes did not trigger burial");
        helper.getLevel().setBlock(eye, Blocks.AIR.defaultBlockState(), 2);
        FallingBlockEntity falling = FallingBlockEntity.fall(helper.getLevel(), eye,
                ModBlocks.CURSED_SAND.get().defaultBlockState());
        try {
            helper.assertTrue(DragonEggSacrificeEvents.isHeadBuried(player),
                    "The falling block covering the eyes waited to settle before triggering burial");
        } finally {
            falling.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "zenionitePortalFrames")
    public static void obstructedFinalFallCannotStrandPlayerOrReplaceObstruction(GameTestHelper helper) {
        FakePlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "RitualRoofTest"));
        BlockPos feet = helper.absolutePos(new BlockPos(4, 1, 4));
        player.setPos(feet.getX(), feet.getY(), feet.getZ());
        BlockPos eye = BlockPos.containing(player.getEyePosition());
        helper.getLevel().setBlock(eye, Blocks.STONE.defaultBlockState(), 2);
        helper.getLevel().setBlock(eye.above(), Blocks.STONE.defaultBlockState(), 2);
        DragonEggSacrificeEvents.finishObstructedFall(player);
        List<FallingBlockEntity> blocks = helper.getLevel().getEntitiesOfClass(
                FallingBlockEntity.class, player.getBoundingBox().inflate(1));
        try {
            helper.assertTrue(DragonEggSacrificeEvents.isHeadBuried(player),
                    "An obstruction or exact column edge prevented the final head contact");
            helper.assertTrue(helper.getLevel().getBlockState(eye).is(Blocks.STONE)
                            && helper.getLevel().getBlockState(eye.above()).is(Blocks.STONE),
                    "The fallback replaced existing terrain");
        } finally {
            blocks.forEach(FallingBlockEntity::discard);
        }
        helper.succeed();
    }

    private static void chargeAndFillFrames(GameTestHelper helper, PortalFixture portal) {
        for (BlockPos position : portal.frames()) {
            helper.setBlock(position, helper.getBlockState(position).setValue(ZenionitePortalFrameBlock.BEDROCK, true));
            frame(helper, position).fillEnergyToCapacity();
        }
        ZenionitePortalFrameBlockEntity.updatePortalState(
                helper.getLevel(), helper.absolutePos(portal.frames().get(0)));
    }

    private static void assertPorts(GameTestHelper helper, BlockPos pos, Direction input,
                                    Direction secondInput, Direction output) {
        BlockState state = helper.getBlockState(pos);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var expected = side == input || side == secondInput ? ZenionitePortalFrameBlock.Port.INPUT
                    : side == output ? ZenionitePortalFrameBlock.Port.OUTPUT : ZenionitePortalFrameBlock.Port.NONE;
            helper.assertTrue(state.getValue(ZenionitePortalFrameBlock.portProperty(side)) == expected,
                    "Wrong " + side + " port at " + pos + ": expected " + expected);
        }
    }

    private static PortalFixture placeLargePortal(GameTestHelper helper, BlockPos center, Rotation rotation) {
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) helper.setBlock(center.offset(x, 0, z), Blocks.AIR);
        }
        String[] rows = {"..FFF..", "..F.F..", "FF...FF", "B.....B", "FF...FF", "..F.F..", "..FFF.."};
        List<BlockPos> frames = new ArrayList<>();
        List<BlockPos> batteries = new ArrayList<>();
        for (int z = 0; z < rows.length; z++) {
            for (int x = 0; x < rows[z].length(); x++) {
                BlockPos pos = center.offset(new BlockPos(x - 3, 0, z - 3).rotate(rotation));
                if (rows[z].charAt(x) == 'F') {
                    // Deliberately face all frames the same way: placement facing must not define wiring.
                    placeFrame(helper, pos, Direction.NORTH);
                    frames.add(pos);
                } else if (rows[z].charAt(x) == 'B') {
                    helper.setBlock(pos, ModBlocks.ZENIONITE_BATTERY.get());
                    batteries.add(pos);
                }
            }
        }
        return new PortalFixture(frames, batteries);
    }

    private static PortalFixture placePortal(
            GameTestHelper helper,
            BlockPos center,
            Direction.Axis batteryAxis
    ) {
        Direction[] batterySides = batteryAxis == Direction.Axis.Z
                ? new Direction[]{Direction.NORTH, Direction.SOUTH}
                : new Direction[]{Direction.WEST, Direction.EAST};
        Direction[] crossSides = batteryAxis == Direction.Axis.Z
                ? new Direction[]{Direction.WEST, Direction.EAST}
                : new Direction[]{Direction.NORTH, Direction.SOUTH};
        List<BlockPos> frames = new ArrayList<>();
        List<BlockPos> batteries = new ArrayList<>();

        for (Direction batterySide : batterySides) {
            BlockPos batteryPos = center.relative(batterySide, 2);
            helper.setBlock(batteryPos, ModBlocks.ZENIONITE_BATTERY.get().defaultBlockState());
            batteries.add(batteryPos);

            for (Direction crossSide : crossSides) {
                BlockPos f1Pos = batteryPos.relative(crossSide);
                BlockPos cornerPos = f1Pos.relative(crossSide);
                BlockPos f2Pos = cornerPos.relative(batterySide.getOpposite());
                placeFrame(helper, f1Pos, batterySide.getOpposite());
                placeFrame(helper, f2Pos, crossSide.getOpposite());
                frames.add(f1Pos);
                frames.add(f2Pos);
            }
        }

        for (Direction crossSide : crossSides) {
            BlockPos f3Pos = center.relative(crossSide, 2);
            placeFrame(helper, f3Pos, crossSide.getOpposite());
            frames.add(f3Pos);
        }
        return new PortalFixture(frames, batteries);
    }

    private static void placeFrame(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, ModBlocks.ZENIONITE_PORTAL_FRAME.get().defaultBlockState()
                .setValue(ZenionitePortalFrameBlock.FACING, facing));
    }

    private static void clearPortalArea(GameTestHelper helper) {
        for (int x = 1; x <= 5; x++) {
            for (int z = 1; z <= 5; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.AIR);
            }
        }
    }

    private static List<BlockPos> rectanglePerimeter(
            int minX,
            int y,
            int minZ,
            int maxX,
            int maxZ
    ) {
        List<BlockPos> result = new ArrayList<>();
        for (int x = minX; x <= maxX; x++) {
            result.add(new BlockPos(x, y, minZ));
        }
        for (int z = minZ + 1; z <= maxZ; z++) {
            result.add(new BlockPos(maxX, y, z));
        }
        for (int x = maxX - 1; x >= minX; x--) {
            result.add(new BlockPos(x, y, maxZ));
        }
        for (int z = maxZ - 1; z > minZ; z--) {
            result.add(new BlockPos(minX, y, z));
        }
        return result;
    }

    private static ZenionitePortalFrameBlockEntity frame(
            GameTestHelper helper,
            BlockPos relativePos
    ) {
        if (helper.getBlockEntity(relativePos) instanceof ZenionitePortalFrameBlockEntity frame) {
            return frame;
        }
        throw new IllegalStateException("Missing Zenionite Portal Frame block entity at "
                + relativePos);
    }

    private static ZenioniteBatteryBlockEntity battery(
            GameTestHelper helper,
            BlockPos relativePos
    ) {
        if (helper.getBlockEntity(relativePos) instanceof ZenioniteBatteryBlockEntity battery) {
            return battery;
        }
        throw new IllegalStateException("Missing Zenionite Battery block entity at " + relativePos);
    }

    private static IEnergyStorage energy(
            ZenionitePortalFrameBlockEntity frame,
            Direction side
    ) {
        return frame.getCapability(ForgeCapabilities.ENERGY, side)
                .orElseThrow(() -> new IllegalStateException(
                        "Missing portal-frame energy capability on " + side));
    }

    private static IEnergyStorage energy(
            ZenioniteBatteryBlockEntity battery,
            Direction side
    ) {
        return battery.getCapability(ForgeCapabilities.ENERGY, side)
                .orElseThrow(() -> new IllegalStateException(
                        "Missing battery energy capability on " + side));
    }

    private static void tickFrame(
            GameTestHelper helper,
            BlockPos relativePos,
            ZenionitePortalFrameBlockEntity frame,
            int count
    ) {
        BlockPos absolutePos = helper.absolutePos(relativePos);
        for (int tick = 0; tick < count; tick++) {
            ZenionitePortalFrameBlockEntity.serverTick(
                    helper.getLevel(),
                    absolutePos,
                    helper.getLevel().getBlockState(absolutePos),
                    frame
            );
        }
    }

    private static void tickBattery(
            GameTestHelper helper,
            BlockPos relativePos,
            ZenioniteBatteryBlockEntity battery,
            int count
    ) {
        BlockPos absolutePos = helper.absolutePos(relativePos);
        for (int tick = 0; tick < count; tick++) {
            ZenioniteBatteryBlockEntity.serverTick(
                    helper.getLevel(),
                    absolutePos,
                    helper.getLevel().getBlockState(absolutePos),
                    battery
            );
        }
    }

    private record PortalFixture(List<BlockPos> frames, List<BlockPos> batteries) {
    }
}
