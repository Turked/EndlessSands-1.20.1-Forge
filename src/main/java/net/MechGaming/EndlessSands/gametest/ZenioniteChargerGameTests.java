package net.MechGaming.EndlessSands.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.MechGaming.EndlessSands.block.custom.ZenioniteChargerBlock;
import net.MechGaming.EndlessSands.block.custom.ZenioniteStairBlock;
import net.MechGaming.EndlessSands.block.entity.ModBlockEntities;
import net.MechGaming.EndlessSands.block.entity.ZenioniteChargerBlockEntity;
import net.MechGaming.EndlessSands.block.entity.ZenioniteStairBlockEntity;
import net.MechGaming.EndlessSands.config.EndlessSandsConfig;
import net.MechGaming.EndlessSands.inventory.ModMenuTypes;
import net.MechGaming.EndlessSands.inventory.ZenioniteChargerMenu;
import net.MechGaming.EndlessSands.fluid.ModFluids;
import net.MechGaming.EndlessSands.glyph.Glyph;
import net.MechGaming.EndlessSands.glyph.GlyphUnlocks;
import net.MechGaming.EndlessSands.item.ModItems;
import net.MechGaming.EndlessSands.util.ExpandedInventoryHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.fml.ModList;

import java.io.IOException;
import java.nio.file.Files;

@GameTestHolder(EndlessSands.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ZenioniteChargerGameTests {
    private ZenioniteChargerGameTests() {
    }

    @GameTest(template = "empty")
    public static void registrationAndDefaultState(GameTestHelper helper) {
        ZenioniteChargerBlock block = ModBlocks.ZENIONITE_CHARGER.get();
        BlockState state = block.defaultBlockState();
        helper.assertTrue(state.getValue(ZenioniteChargerBlock.WATER) == 0,
                "The charger did not start with an empty water gauge");
        helper.assertTrue(state.getValue(ZenioniteChargerBlock.LAVA) == 0,
                "The charger did not start with an empty lava gauge");
        helper.assertTrue(state.getValue(ZenioniteChargerBlock.POWER) == 0,
                "The charger did not start with an empty power gauge");
        helper.assertTrue(!state.getValue(ZenioniteChargerBlock.POWER_DRAINING),
                "The charger incorrectly started in upward-draining display mode");
        helper.assertTrue(!state.getValue(ZenioniteChargerBlock.PHARAOH_GATE),
                "The charger incorrectly started with ritual textures enabled");
        helper.assertTrue(block.getStateDefinition().getPossibleStates().size() == 2_916,
                "The gauges, power-flow direction, and ritual texture mode did not produce 2,916 combined states");
        helper.assertTrue(ModBlockEntities.ZENIONITE_CHARGER.isPresent(),
                "The charger block entity type was not registered");
        helper.assertTrue(ModMenuTypes.ZENIONITE_CHARGER.isPresent(),
                "The charger menu type was not registered");

        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, state);
        ZenioniteChargerBlockEntity charger = charger(helper, pos);
        int multiplier = Math.max(1, EndlessSandsConfig.RF_MULTIPLIER.get());
        helper.assertTrue(charger.getEnergyCapacity()
                        == ZenioniteChargerBlockEntity.ENERGY_CAPACITY * multiplier,
                "RF capacity was not the configured Charger capacity times the RF multiplier");
        helper.assertTrue(EndlessSandsConfig.DEFAULT_RF_TRANSFER_INTERVAL_TICKS == 10,
                "The default RF transfer interval was not half a second");
        helper.assertTrue(ZenioniteChargerBlockEntity.TANK_CAPACITY == 8_000,
                "A charger fluid tank did not hold eight buckets");
        charger.fillEnergyToCapacity();
        helper.assertTrue(charger.getEnergyStored() == charger.getEnergyCapacity(),
                "The admin fill path did not maximize charger RF");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void ritualMenuUsesSyncedModeBeforeBlockEntityUpdate(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.ZENIONITE_CHARGER.get());
        ZenioniteChargerBlockEntity charger = charger(helper, pos);
        Player player = helper.makeMockPlayer();
        SimpleContainerData syncedData = new SimpleContainerData(ZenioniteChargerMenu.DATA_COUNT);
        ZenioniteChargerMenu menu = new ZenioniteChargerMenu(
                1, player.getInventory(), charger, syncedData);
        helper.assertTrue(!menu.isPharaohGate() && menu.getWaterFluid().isSame(Fluids.WATER)
                        && menu.getLavaFluid().isSame(Fluids.LAVA),
                "An ordinary charger menu did not show its ordinary fluids");

        // The menu packet can arrive before the block entity's saved data.
        syncedData.set(ZenioniteChargerMenu.PHARAOH_GATE_DATA, 1);
        helper.assertTrue(!charger.isPharaohGate() && menu.isPharaohGate(),
                "Stale client block entity data overrode the synchronized ritual mode");
        helper.assertTrue(menu.getWaterFluid().isSame(ModFluids.ANCIENT_OCEAN_WATER.get())
                        && menu.getLavaFluid().isSame(ModFluids.STAR_TOUCHED_LAVA.get()),
                "The ritual menu selected vanilla fluid textures or names");
        helper.assertTrue(menu.getSlot(0).mayPlace(new ItemStack(ModItems.ANCIENT_OCEAN_WATER_BUCKET.get()))
                        && menu.getSlot(1).mayPlace(new ItemStack(ModItems.STAR_TOUCHED_LAVA_BUCKET.get()))
                        && !menu.getSlot(1).mayPlace(new ItemStack(Items.LAVA_BUCKET)),
                "The ritual menu's input slots did not follow the synchronized fluid types");

        charger.beginPharaohGateDrain();
        ZenioniteChargerBlockEntity restored = new ZenioniteChargerBlockEntity(
                charger.getBlockPos(), ModBlocks.ZENIONITE_CHARGER.get().defaultBlockState());
        restored.handleUpdateTag(charger.getUpdateTag());
        helper.assertTrue(restored.isPharaohGate() && charger.getUpdatePacket() != null,
                "The charger did not expose its ritual state in client block entity updates");
        menu.removed(player);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void packagedChargerModelsSelectMysticalOverlays(GameTestHelper helper) throws IOException {
        var parts = readClientAsset("blockstates/zenionite_charger.json").getAsJsonArray("multipart");
        helper.assertTrue(parts.size() == 33,
                "The packaged charger should only bake power overlays");
        int ritualParts = 0;
        for (var element : parts) {
            JsonObject part = element.getAsJsonObject();
            if (!part.has("when")) {
                continue;
            }
            JsonObject when = part.getAsJsonObject("when");
            helper.assertTrue(when.has("pharaoh_gate"),
                    "A charger overlay applies ordinary textures to both fuel modes");
            boolean ritual = when.get("pharaoh_gate").getAsBoolean();
            helper.assertTrue(when.has("power"), "A fluid overlay was baked into the charger blockstate");
            String texture = ritual ? "power_mk2" : "power";
            String model = part.getAsJsonObject("apply").get("model").getAsString();
            JsonObject modelJson = readClientAsset("models/" + model.split(":", 2)[1] + ".json");
            helper.assertTrue(modelJson.getAsJsonObject("textures").get("bar").getAsString()
                            .equals("endlesssands:block/zenionite_charger_side_" + texture + "_iso"),
                    "The power gauge references the wrong " + (ritual ? "mystical" : "ordinary") + " artwork");
            if (ritual) {
                ritualParts++;
            }
        }
        helper.assertTrue(ritualParts == 16, "The charger is missing mystical power gauge levels");
        for (String texture : new String[]{"ancient_ocean_water_iso_alt", "star_touched_lava_iso_alt"}) {
            var path = ModList.get().getModFileById(EndlessSands.MOD_ID).getFile()
                    .findResource("assets", EndlessSands.MOD_ID, "textures/block/zenionite_charger_side_" + texture + ".png");
            helper.assertTrue(Files.isRegularFile(path), "The alternative mystical tank texture is missing");
        }
        helper.succeed();
    }

    private static JsonObject readClientAsset(String relativePath) throws IOException {
        var path = ModList.get().getModFileById(EndlessSands.MOD_ID).getFile()
                .findResource("assets", EndlessSands.MOD_ID, relativePath);
        try (var reader = Files.newBufferedReader(path)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    @GameTest(template = "empty")
    public static void directBucketsFillAndReturnEmpties(GameTestHelper helper) {
        BlockPos relativePos = new BlockPos(1, 1, 1);
        BlockPos absolutePos = helper.absolutePos(relativePos);
        ZenioniteChargerBlock block = ModBlocks.ZENIONITE_CHARGER.get();
        helper.setBlock(relativePos, block.defaultBlockState());
        ZenioniteChargerBlockEntity charger = charger(helper, relativePos);
        Player player = helper.makeMockPlayer();
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absolutePos), Direction.NORTH,
                absolutePos, false);

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        helper.assertTrue(block.use(helper.getBlockState(relativePos), helper.getLevel(), absolutePos,
                player, InteractionHand.MAIN_HAND, hit) == InteractionResult.PASS && charger.getWaterAmount() == 0,
                "A charger must ignore right-clicks from players without Zenionite Knowledge");
        GlyphUnlocks.grant(player, Glyph.ZENIONITE_KNOWLEDGE);
        block.use(helper.getBlockState(relativePos), helper.getLevel(), absolutePos,
                player, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(charger.getWaterAmount() == 1_000,
                "Right-clicking with a water bucket did not add one bucket");
        helper.assertTrue(player.getInventory().contains(new ItemStack(Items.BUCKET)),
                "The water bucket did not return an empty bucket to the player");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LAVA_BUCKET));
        block.use(helper.getBlockState(relativePos), helper.getLevel(), absolutePos,
                player, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(charger.getLavaAmount() == 1_000,
                "Right-clicking with a lava bucket did not add one bucket");
        helper.assertTrue(helper.getBlockState(relativePos).getValue(ZenioniteChargerBlock.WATER) == 1
                        && helper.getBlockState(relativePos).getValue(ZenioniteChargerBlock.LAVA) == 1,
                "The block gauges did not follow direct bucket insertion");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void offhandBucketUseDefersMainHandAndFillsCharger(GameTestHelper helper) {
        BlockPos relativePos = new BlockPos(1, 1, 1);
        BlockPos absolutePos = helper.absolutePos(relativePos);
        ZenioniteChargerBlock block = ModBlocks.ZENIONITE_CHARGER.get();
        helper.setBlock(relativePos, block.defaultBlockState());
        ZenioniteChargerBlockEntity charger = charger(helper, relativePos);
        Player player = helper.makeMockPlayer();
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absolutePos), Direction.NORTH,
                absolutePos, false);

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.WATER_BUCKET));
        GlyphUnlocks.grant(player, Glyph.ZENIONITE_KNOWLEDGE);
        InteractionResult mainHandResult = block.use(helper.getBlockState(relativePos),
                helper.getLevel(), absolutePos, player, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(mainHandResult == InteractionResult.PASS,
                "An empty main hand did not defer to a filled offhand bucket");
        helper.assertTrue(charger.getWaterAmount() == 0,
                "The main-hand pass inserted the offhand bucket prematurely");

        InteractionResult offhandResult = block.use(helper.getBlockState(relativePos),
                helper.getLevel(), absolutePos, player, InteractionHand.OFF_HAND, hit);
        helper.assertTrue(offhandResult.consumesAction(),
                "The offhand water bucket interaction was not consumed");
        helper.assertTrue(charger.getWaterAmount() == 1_000,
                "Right-clicking with an offhand water bucket did not fill the charger");
        helper.assertTrue(player.getOffhandItem().isEmpty(),
                "The filled bucket remained in the player's offhand");
        helper.assertTrue(player.getInventory().contains(new ItemStack(Items.BUCKET)),
                "The offhand interaction did not return an empty bucket to the player");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void menuOffhandSwapUsesCombinedSlotFortyFour(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.ZENIONITE_CHARGER.get().defaultBlockState());
        ZenioniteChargerBlockEntity charger = charger(helper, pos);
        Player player = helper.makeMockPlayer();
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.LAVA_BUCKET));
        helper.assertTrue(player.getInventory().getItem(
                        ExpandedInventoryHelper.EXPANDED_OFFHAND_SLOT).is(Items.LAVA_BUCKET),
                "Combined inventory slot 44 did not resolve to the player's offhand");

        ZenioniteChargerMenu menu = new ZenioniteChargerMenu(
                1, player.getInventory(), charger, charger.getContainerData());
        menu.clicked(ZenioniteChargerBlockEntity.LAVA_SLOT,
                ExpandedInventoryHelper.EXPANDED_OFFHAND_SLOT, ClickType.SWAP, player);

        helper.assertTrue(charger.getLavaAmount() == 1_000,
                "Swapping the offhand lava bucket onto the GUI input did not fill the charger");
        helper.assertTrue(player.getOffhandItem().isEmpty(),
                "The filled bucket remained in the player's offhand after the GUI swap");
        helper.assertTrue(player.getInventory().contains(new ItemStack(Items.BUCKET)),
                "The GUI offhand swap did not return an empty bucket to the player");
        helper.assertTrue(charger.getAutomationItemHandler()
                        .getStackInSlot(ZenioniteChargerBlockEntity.LAVA_SLOT).isEmpty(),
                "Manual GUI insertion incorrectly retained a bucket in the automation slot");
        menu.removed(player);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void fuelConversionUsesTwentyTicksAndOneRf(GameTestHelper helper) {
        int originalMultiplier = EndlessSandsConfig.RF_MULTIPLIER.get();
        int testMultiplier = originalMultiplier == 3 ? 4 : 3;
        try {
            EndlessSandsConfig.RF_MULTIPLIER.set(testMultiplier);
            BlockPos pos = new BlockPos(1, 1, 1);
            helper.setBlock(pos, ModBlocks.ZENIONITE_CHARGER.get().defaultBlockState());
            ZenioniteChargerBlockEntity charger = charger(helper, pos);
            IFluidHandler fluidInput = fluidInput(charger, Direction.NORTH);
            helper.assertTrue(charger.getEnergyCapacity() == 8 * testMultiplier,
                    "The regression test did not exercise a multiplied RF capacity");
            helper.assertTrue(fluidInput.fill(new FluidStack(Fluids.WATER, 1_000),
                    IFluidHandler.FluidAction.EXECUTE) == 1_000, "The water tank refused a bucket");
            helper.assertTrue(fluidInput.fill(new FluidStack(Fluids.LAVA, 1_000),
                    IFluidHandler.FluidAction.EXECUTE) == 1_000, "The lava tank refused a bucket");

            tick(helper, pos, charger, 19);
            helper.assertTrue(charger.getEnergyStored() == 0,
                    "The charger generated RF before twenty valid ticks");
            helper.assertTrue(charger.getWaterAmount() == 1_000 && charger.getLavaAmount() == 1_000,
                    "The charger consumed fuel before generation completed");

            tick(helper, pos, charger, 1);
            helper.assertTrue(charger.getEnergyStored() == 1,
                    "A fuel pair did not generate exactly one RF when capacity was multiplied");
            helper.assertTrue(charger.getWaterAmount() == 0 && charger.getLavaAmount() == 0,
                    "A completed cycle did not consume one bucket of each fluid");
            helper.assertTrue(helper.getBlockState(pos).getValue(ZenioniteChargerBlock.POWER) == 1,
                    "The first RF did not show as one power segment");
            helper.assertTrue(!helper.getBlockState(pos)
                            .getValue(ZenioniteChargerBlock.POWER_DRAINING),
                    "Generated power incorrectly used the upward-draining texture direction");
        } finally {
            EndlessSandsConfig.RF_MULTIPLIER.set(originalMultiplier);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void sourceAndFlowingCollectionUseExactTimers(GameTestHelper helper) {
        BlockPos sourceChargerPos = new BlockPos(1, 1, 1);
        BlockPos flowingChargerPos = new BlockPos(1, 1, 3);
        helper.setBlock(sourceChargerPos, ModBlocks.ZENIONITE_CHARGER.get().defaultBlockState());
        helper.setBlock(flowingChargerPos, ModBlocks.ZENIONITE_CHARGER.get().defaultBlockState());
        helper.setBlock(sourceChargerPos.east(), Blocks.WATER);
        helper.setBlock(flowingChargerPos.east(), Blocks.LAVA.defaultBlockState()
                .setValue(LiquidBlock.LEVEL, 3));
        ZenioniteChargerBlockEntity sourceCharger = charger(helper, sourceChargerPos);
        ZenioniteChargerBlockEntity flowingCharger = charger(helper, flowingChargerPos);

        tick(helper, sourceChargerPos, sourceCharger, 1_199);
        helper.assertTrue(sourceCharger.getWaterAmount() == 0,
                "A source fluid was harvested before 1,200 ticks");
        tick(helper, sourceChargerPos, sourceCharger, 1);
        helper.assertTrue(sourceCharger.getWaterAmount() == 1_000,
                "A source fluid was not harvested on tick 1,200");

        tick(helper, flowingChargerPos, flowingCharger, 11_999);
        helper.assertTrue(flowingCharger.getLavaAmount() == 0,
                "A flowing fluid was harvested before 12,000 ticks");
        tick(helper, flowingChargerPos, flowingCharger, 1);
        helper.assertTrue(flowingCharger.getLavaAmount() == 1_000,
                "A flowing fluid was not harvested on tick 12,000");
        helper.assertTrue(helper.getLevel().getFluidState(helper.absolutePos(sourceChargerPos.east())).isSource(),
                "Environmental collection consumed the water source");
        helper.assertTrue(!helper.getLevel().getFluidState(helper.absolutePos(flowingChargerPos.east())).isSource(),
                "Environmental collection replaced flowing lava with a source");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void sidedCapabilitiesAndAutomationObeyDirections(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.ZENIONITE_CHARGER.get().defaultBlockState());
        ZenioniteChargerBlockEntity charger = charger(helper, pos);

        helper.assertTrue(charger.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.NORTH).isPresent(),
                "A horizontal side did not expose fluid input");
        helper.assertTrue(!charger.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.UP).isPresent()
                        && !charger.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.DOWN).isPresent(),
                "The top or bottom incorrectly exposed fluid input");
        helper.assertTrue(charger.getCapability(ForgeCapabilities.ENERGY, Direction.DOWN).isPresent(),
                "The bottom did not expose RF input");
        helper.assertTrue(charger.getCapability(ForgeCapabilities.ENERGY, Direction.UP).isPresent(),
                "The top did not expose RF output");
        helper.assertTrue(!charger.getCapability(ForgeCapabilities.ENERGY, Direction.NORTH).isPresent(),
                "A horizontal side incorrectly exposed RF");

        IItemHandler sideItems = itemHandler(charger, Direction.WEST);
        helper.assertTrue(sideItems.insertItem(ZenioniteChargerBlockEntity.WATER_SLOT,
                new ItemStack(Items.WATER_BUCKET), false).isEmpty(),
                "A side hopper could not insert a water bucket");
        tick(helper, pos, charger, 1);
        helper.assertTrue(charger.getWaterAmount() == 1_000,
                "An automated water bucket did not fill the tank");
        helper.assertTrue(charger.getAutomationItemHandler()
                        .getStackInSlot(ZenioniteChargerBlockEntity.WATER_SLOT).is(Items.BUCKET),
                "Automation did not retain the empty bucket");
        ItemStack extracted = itemHandler(charger, Direction.DOWN)
                .extractItem(ZenioniteChargerBlockEntity.WATER_SLOT, 1, false);
        helper.assertTrue(extracted.is(Items.BUCKET),
                "A hopper below could not extract the retained empty bucket");

        IEnergyStorage input = energy(charger, Direction.DOWN);
        IEnergyStorage output = energy(charger, Direction.UP);
        helper.assertTrue(input.receiveEnergy(4, false) == 4,
                "The bottom RF input did not accept energy");
        int transferInterval = EndlessSandsConfig.getRfTransferIntervalTicks();
        tick(helper, pos, charger, transferInterval - 1);
        helper.assertTrue(output.extractEnergy(1, true) == 0,
                "The top output RF before the configured transfer interval elapsed");
        tick(helper, pos, charger, 1);
        helper.assertTrue(output.extractEnergy(1, true) == 1,
                "Simulating top output did not report one RF after the transfer interval");
        helper.assertTrue(output.extractEnergy(1, false) == 1,
                "The top did not output one RF after the transfer interval");
        helper.assertTrue(output.extractEnergy(1, false) == 0,
                "The top output again before another transfer interval elapsed");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stackedChargersWaitOneTransferIntervalPerHop(GameTestHelper helper) {
        BlockPos lowerPos = new BlockPos(1, 1, 1);
        BlockPos middlePos = lowerPos.above();
        BlockPos upperPos = middlePos.above();
        helper.setBlock(lowerPos, ModBlocks.ZENIONITE_CHARGER.get().defaultBlockState());
        helper.setBlock(middlePos, ModBlocks.ZENIONITE_CHARGER.get().defaultBlockState());
        helper.setBlock(upperPos, ModBlocks.ZENIONITE_CHARGER.get().defaultBlockState());
        ZenioniteChargerBlockEntity lower = charger(helper, lowerPos);
        ZenioniteChargerBlockEntity middle = charger(helper, middlePos);
        ZenioniteChargerBlockEntity upper = charger(helper, upperPos);

        helper.assertTrue(energy(lower, Direction.DOWN).receiveEnergy(2, false) == 2,
                "The bottom charger could not receive test power");
        helper.assertTrue(helper.getBlockState(lowerPos).getValue(ZenioniteChargerBlock.POWER)
                        == lower.getPowerLevel(),
                "The lower charger's power texture did not match its stored RF before transfer");
        int transferInterval = EndlessSandsConfig.getRfTransferIntervalTicks();
        tick(helper, lowerPos, lower, transferInterval - 1);
        helper.assertTrue(lower.getEnergyStored() == 2 && middle.getEnergyStored() == 0
                        && upper.getEnergyStored() == 0,
                "A stacked charger transferred RF before the first half-second hop completed");

        tick(helper, lowerPos, lower, 1);
        helper.assertTrue(lower.getEnergyStored() == 1 && middle.getEnergyStored() == 1
                        && upper.getEnergyStored() == 0,
                "The first charger-to-charger hop did not transfer exactly one RF on time");

        tick(helper, middlePos, middle, transferInterval - 1);
        helper.assertTrue(middle.getEnergyStored() == 1 && upper.getEnergyStored() == 0,
                "The middle charger forwarded newly received RF without its own interval");
        tick(helper, middlePos, middle, 1);
        helper.assertTrue(lower.getEnergyStored() == 1 && middle.getEnergyStored() == 0
                        && upper.getEnergyStored() == 1,
                "A stacked chain did not complete its second timed hop without loss");
        helper.assertTrue(helper.getBlockState(lowerPos).getValue(ZenioniteChargerBlock.POWER)
                        == lower.getPowerLevel()
                        && helper.getBlockState(upperPos).getValue(ZenioniteChargerBlock.POWER)
                        == upper.getPowerLevel(),
                "The stacked chargers' power textures did not follow upward RF transfer");
        helper.assertTrue(helper.getBlockState(lowerPos)
                        .getValue(ZenioniteChargerBlock.POWER_DRAINING)
                        && !helper.getBlockState(upperPos)
                        .getValue(ZenioniteChargerBlock.POWER_DRAINING),
                "Upward transfer did not drain the sender from the bottom while filling the receiver from below");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void flowingMysticalFuelCanMaintainOneHalfOfTheLargePortal(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, ModBlocks.ZENIONITE_CHARGER.get());
        helper.setBlock(pos.north(), ModFluids.FLOWING_ANCIENT_OCEAN_WATER.get().getFlowing(4, false).createLegacyBlock());
        helper.setBlock(pos.south(), ModFluids.FLOWING_STAR_TOUCHED_LAVA.get().getFlowing(4, false).createLegacyBlock());
        var charger = charger(helper, pos);
        charger.beginPharaohGateDrain();
        int frameLossInterval = 100 * EndlessSandsConfig.getRfTransferIntervalTicks();
        var output = energy(charger, Direction.UP);
        int produced = 0;
        for (int tick = 0; tick < 2 * frameLossInterval; tick++) {
            tick(helper, pos, charger, 1);
            int sent = output.extractEnergy(4, false);
            if (tick >= frameLossInterval) produced += sent;
        }
        helper.assertTrue(produced == 20,
                "A mystical charger on flowing fuel must supply twenty RF per frame-loss interval, got " + produced);
        helper.assertTrue(charger.getWaterIntake() == Direction.NORTH, "The charger did not find the north water inlet");
        helper.setBlock(pos.south(), ModFluids.FLOWING_ANCIENT_OCEAN_WATER.get().getFlowing(4, false).createLegacyBlock());
        helper.setBlock(pos.north(), ModFluids.FLOWING_STAR_TOUCHED_LAVA.get().getFlowing(4, false).createLegacyBlock());
        tick(helper, pos, charger, 1);
        var synced = new ZenioniteChargerBlockEntity(charger.getBlockPos(), charger.getBlockState());
        synced.handleUpdateTag(charger.getUpdateTag());
        helper.assertTrue(synced.getWaterIntake() == Direction.SOUTH && synced.getLavaIntake() == Direction.NORTH
                        && synced.isCollectingWater() && synced.isCollectingLava(),
                "Swapping the incoming flows did not update the tank layout on clients");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void splitChannelTankTexturesFollowBothLanesOnOppositeBattlegroundChargers(GameTestHelper helper) {
        BlockPos lowerPos = new BlockPos(2, 2, 2);
        BlockPos upperPos = lowerPos.above();
        var water = ModFluids.FLOWING_ANCIENT_OCEAN_WATER.get().getFlowing(4, false);
        var lava = ModFluids.FLOWING_STAR_TOUCHED_LAVA.get().getFlowing(4, false);
        helper.setBlock(lowerPos, ModBlocks.ZENIONITE_CHARGER.get());
        helper.setBlock(upperPos, ModBlocks.ZENIONITE_CHARGER.get());
        var lower = charger(helper, lowerPos);
        var upper = charger(helper, upperPos);
        lower.beginPharaohGateDrain();
        upper.beginPharaohGateDrain();
        for (Direction outward : new Direction[]{Direction.WEST, Direction.EAST}) {
            BlockPos inletPos = lowerPos.relative(outward);
            helper.setBlock(inletPos, ModBlocks.ZENIONITE_STAIRS.get().defaultBlockState()
                    .setValue(ZenioniteStairBlock.FACING, outward));
            var inlet = (ZenioniteStairBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(inletPos));
            var south = ZenioniteStairBlock.laneForExactWorldSide(inlet.getBlockState(), Direction.SOUTH);
            var north = ZenioniteStairBlock.laneForExactWorldSide(inlet.getBlockState(), Direction.NORTH);
            inlet.setFluid(south, water);
            inlet.setFluid(north, lava);
            helper.setBlock(upperPos.relative(outward), water.createLegacyBlock());

            tick(helper, lowerPos, lower, 1);
            tick(helper, upperPos, upper, 1);
            boolean waterOnRight = outward == Direction.WEST;
            helper.assertTrue(lower.usesSwappedTankTextures(outward) == waterOnRight
                            && upper.usesSwappedTankTextures(outward) == waterOnRight,
                    "The stacked charger tanks do not line up with the split channel viewed from " + outward);

            inlet.setFluid(south, lava);
            inlet.setFluid(north, water);
            tick(helper, lowerPos, lower, 1);
            tick(helper, upperPos, upper, 1);
            for (ZenioniteChargerBlockEntity charger : new ZenioniteChargerBlockEntity[]{lower, upper}) {
                var synced = new ZenioniteChargerBlockEntity(charger.getBlockPos(), charger.getBlockState());
                synced.handleUpdateTag(charger.getUpdateTag());
                helper.assertTrue(synced.usesSwappedTankTextures(outward) != waterOnRight,
                        "Swapping the fluids did not flip the existing charger's synced textures viewed from " + outward);
            }
            helper.setBlock(inletPos, Blocks.AIR);
            helper.setBlock(upperPos.relative(outward), Blocks.AIR);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stackedRitualChargersTransferMysticalFuelPower(GameTestHelper helper) {
        BlockPos lowerPos = new BlockPos(1, 1, 1);
        BlockPos middlePos = lowerPos.above();
        BlockPos upperPos = middlePos.above();
        for (BlockPos pos : new BlockPos[]{lowerPos, middlePos, upperPos}) {
            helper.setBlock(pos, ModBlocks.ZENIONITE_CHARGER.get());
            charger(helper, pos).beginPharaohGateDrain();
        }
        ZenioniteChargerBlockEntity lower = charger(helper, lowerPos);
        ZenioniteChargerBlockEntity middle = charger(helper, middlePos);
        ZenioniteChargerBlockEntity upper = charger(helper, upperPos);
        IFluidHandler fluids = fluidInput(lower, Direction.NORTH);
        helper.assertTrue(fluids.fill(new FluidStack(ModFluids.ANCIENT_OCEAN_WATER.get(), 1_000),
                        IFluidHandler.FluidAction.EXECUTE) == 1_000
                        && fluids.fill(new FluidStack(ModFluids.STAR_TOUCHED_LAVA.get(), 1_000),
                        IFluidHandler.FluidAction.EXECUTE) == 1_000,
                "The bottom ritual charger did not accept both mystical fuels");
        tick(helper, lowerPos, lower, ZenioniteChargerBlockEntity.PRODUCTION_TICKS);
        helper.assertTrue(lower.getEnergyStored() == 4 && lower.getWaterAmount() == 0
                        && lower.getLavaAmount() == 0 && middle.getEnergyStored() == 0,
                "Mystical fuel did not generate four RF before the first transfer interval");
        int interval = EndlessSandsConfig.getRfTransferIntervalTicks();
        tick(helper, lowerPos, lower, interval);
        helper.assertTrue(lower.getEnergyStored() == 0 && middle.getEnergyStored() == 4
                        && upper.getEnergyStored() == 0,
                "A ritual charger refused mystical RF from the ritual charger below it");
        tick(helper, middlePos, middle, interval - 1);
        helper.assertTrue(middle.getEnergyStored() == 4 && upper.getEnergyStored() == 0,
                "The middle ritual charger skipped the transfer delay");
        tick(helper, middlePos, middle, 1);
        helper.assertTrue(middle.getEnergyStored() == 0 && upper.getEnergyStored() == 4
                        && helper.getBlockState(upperPos).getValue(ZenioniteChargerBlock.PHARAOH_GATE),
                "The upper ritual charger did not receive and display the mystical RF");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stackedChargersKeepOrdinaryAndMysticalPowerSeparate(GameTestHelper helper) {
        BlockPos lowerPos = new BlockPos(1, 1, 1);
        BlockPos upperPos = lowerPos.above();
        helper.setBlock(lowerPos, ModBlocks.ZENIONITE_CHARGER.get());
        helper.setBlock(upperPos, ModBlocks.ZENIONITE_CHARGER.get());
        ZenioniteChargerBlockEntity lower = charger(helper, lowerPos);
        ZenioniteChargerBlockEntity upper = charger(helper, upperPos);
        upper.beginPharaohGateDrain();
        energy(lower, Direction.DOWN).receiveEnergy(1, false);
        tick(helper, lowerPos, lower, EndlessSandsConfig.getRfTransferIntervalTicks());
        helper.assertTrue(lower.getEnergyStored() == 1 && upper.getEnergyStored() == 0
                        && !energy(upper, Direction.DOWN).canReceive(),
                "Ordinary RF bypassed a ritual charger's mystical fuel requirement");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void storagePersistsAcrossNbtRoundTrip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        BlockState state = ModBlocks.ZENIONITE_CHARGER.get().defaultBlockState();
        helper.setBlock(pos, state);
        ZenioniteChargerBlockEntity original = charger(helper, pos);
        IFluidHandler fluids = fluidInput(original, Direction.SOUTH);
        fluids.fill(new FluidStack(Fluids.WATER, 2_500), IFluidHandler.FluidAction.EXECUTE);
        fluids.fill(new FluidStack(Fluids.LAVA, 3_500), IFluidHandler.FluidAction.EXECUTE);
        energy(original, Direction.DOWN).receiveEnergy(3, false);
        original.getAutomationItemHandler().setStackInSlot(
                ZenioniteChargerBlockEntity.WATER_SLOT, new ItemStack(Items.WATER_BUCKET));
        tick(helper, pos, original, 7);

        CompoundTag saved = original.saveWithFullMetadata();
        ZenioniteChargerBlockEntity restored = new ZenioniteChargerBlockEntity(
                helper.absolutePos(pos), helper.getBlockState(pos));
        restored.load(saved);
        helper.assertTrue(restored.getWaterAmount() == original.getWaterAmount()
                        && restored.getLavaAmount() == original.getLavaAmount(),
                "Fluid storage did not survive an NBT round trip");
        helper.assertTrue(restored.getEnergyStored() == original.getEnergyStored(),
                "RF storage did not survive an NBT round trip");
        helper.assertTrue(ItemStack.matches(
                        restored.getAutomationItemHandler().getStackInSlot(
                                ZenioniteChargerBlockEntity.WATER_SLOT),
                        original.getAutomationItemHandler().getStackInSlot(
                                ZenioniteChargerBlockEntity.WATER_SLOT)),
                "Automation inventory did not survive an NBT round trip");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "creativeZenioniteCharger")
    public static void creativeChargerStaysFullAfterInfiniteExtraction(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        ZenioniteChargerBlock block = ModBlocks.CREATIVE_ZENIONITE_CHARGER.get();
        BlockState state = block.defaultBlockState();
        helper.assertTrue(state.getValue(ZenioniteChargerBlock.WATER) == 8
                        && state.getValue(ZenioniteChargerBlock.LAVA) == 8
                        && state.getValue(ZenioniteChargerBlock.POWER) == 8,
                "The Creative Zenionite Charger did not place with every gauge full");
        helper.assertTrue(!state.getValue(ZenioniteChargerBlock.POWER_DRAINING),
                "The creative charger incorrectly placed with a draining texture");
        helper.assertTrue(ModBlockEntities.ZENIONITE_CHARGER.get().isValid(state),
                "The charger block entity type did not accept the creative charger");

        helper.setBlock(pos, state);
        ZenioniteChargerBlockEntity charger = charger(helper, pos);
        IFluidHandler fluids = fluidInput(charger, Direction.NORTH);
        IEnergyStorage input = energy(charger, Direction.DOWN);
        IEnergyStorage output = energy(charger, Direction.UP);
        int capacity = charger.getEnergyCapacity();

        helper.assertTrue(charger.getWaterAmount() == ZenioniteChargerBlockEntity.TANK_CAPACITY
                        && charger.getLavaAmount() == ZenioniteChargerBlockEntity.TANK_CAPACITY
                        && charger.getEnergyStored() == capacity,
                "The creative charger did not expose full fluid and RF storage");
        helper.assertTrue(input.receiveEnergy(capacity, false) == 0,
                "The already-full creative charger accepted RF input");
        helper.assertTrue(output.extractEnergy(1, false) == 1,
                "The creative charger did not provide its normal timed RF output");
        helper.assertTrue(charger.getEnergyStored() == capacity,
                "Extracting RF reduced the creative charger's stored power");

        FluidStack lava = fluids.drain(new FluidStack(Fluids.LAVA, 1_250),
                IFluidHandler.FluidAction.EXECUTE);
        FluidStack water = fluids.drain(new FluidStack(Fluids.WATER, 750),
                IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(lava.getFluid() == Fluids.LAVA && lava.getAmount() == 1_250
                        && water.getFluid() == Fluids.WATER && water.getAmount() == 750,
                "The creative charger did not provide infinite water and lava");
        helper.assertTrue(charger.getWaterAmount() == ZenioniteChargerBlockEntity.TANK_CAPACITY
                        && charger.getLavaAmount() == ZenioniteChargerBlockEntity.TANK_CAPACITY,
                "Extracting fluid reduced the creative charger's displayed storage");
        helper.assertTrue(helper.getBlockState(pos).equals(state),
                "Creative extraction changed the charger's permanently-full block texture");
        helper.succeed();
    }

    private static ZenioniteChargerBlockEntity charger(GameTestHelper helper, BlockPos relativePos) {
        if (helper.getBlockEntity(relativePos) instanceof ZenioniteChargerBlockEntity charger) {
            return charger;
        }
        throw new IllegalStateException("Missing Zenionite Charger block entity at " + relativePos);
    }

    private static void tick(GameTestHelper helper, BlockPos relativePos,
                             ZenioniteChargerBlockEntity charger, int count) {
        BlockPos absolutePos = helper.absolutePos(relativePos);
        for (int tick = 0; tick < count; tick++) {
            ZenioniteChargerBlockEntity.serverTick(helper.getLevel(), absolutePos,
                    helper.getLevel().getBlockState(absolutePos), charger);
        }
    }

    private static IFluidHandler fluidInput(ZenioniteChargerBlockEntity charger, Direction side) {
        return charger.getCapability(ForgeCapabilities.FLUID_HANDLER, side)
                .orElseThrow(() -> new IllegalStateException("Missing fluid capability on " + side));
    }

    private static IItemHandler itemHandler(ZenioniteChargerBlockEntity charger, Direction side) {
        return charger.getCapability(ForgeCapabilities.ITEM_HANDLER, side)
                .orElseThrow(() -> new IllegalStateException("Missing item capability on " + side));
    }

    private static IEnergyStorage energy(ZenioniteChargerBlockEntity charger, Direction side) {
        return charger.getCapability(ForgeCapabilities.ENERGY, side)
                .orElseThrow(() -> new IllegalStateException("Missing energy capability on " + side));
    }
}
