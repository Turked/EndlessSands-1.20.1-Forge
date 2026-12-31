package net.MechGaming.EndlessSands.gametest;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.MechGaming.EndlessSands.block.custom.LinedStairBlock;
import net.MechGaming.EndlessSands.block.custom.ZenioniteStairBlock;
import net.MechGaming.EndlessSands.block.entity.LinedStairBlockEntity;
import net.MechGaming.EndlessSands.block.entity.ZenioniteStairBlockEntity;
import net.MechGaming.EndlessSands.block.entity.ZenioniteStairBlockEntity.Lane;
import net.MechGaming.EndlessSands.fluid.FluidConversion;
import net.MechGaming.EndlessSands.fluid.ModFluids;
import net.MechGaming.EndlessSands.item.ModItems;
import net.MechGaming.EndlessSands.util.AncientWaterlogging;
import net.MechGaming.EndlessSands.worldgen.BattlegroundJourneyData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.WaterFluid;
import net.minecraft.world.level.material.LavaFluid;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder(EndlessSands.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FluidGameTests {
    private FluidGameTests() { }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void registrationAndVanillaProperties(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        WaterFluid water = ModFluids.ANCIENT_OCEAN_WATER.get();
        LavaFluid lava = ModFluids.STAR_TOUCHED_LAVA.get();
        helper.assertTrue(water.is(FluidTags.WATER) && lava.is(FluidTags.LAVA), "Missing vanilla fluid tags");
        helper.assertTrue(water.getTickDelay(level) == Fluids.WATER.getTickDelay(level)
                && water.getDropOff(level) == ((WaterFluid) Fluids.WATER).getDropOff(level)
                && lava.getTickDelay(level) == Fluids.LAVA.getTickDelay(level)
                && lava.getDropOff(level) == ((LavaFluid) Fluids.LAVA).getDropOff(level), "Overworld flow differs from vanilla");
        ServerLevel nether = level.getServer().getLevel(Level.NETHER);
        helper.assertTrue(nether != null && lava.getTickDelay(nether) == Fluids.LAVA.getTickDelay(nether)
                && lava.getDropOff(nether) == ((LavaFluid) Fluids.LAVA).getDropOff(nether), "Nether lava flow differs from vanilla");
        helper.assertTrue(lava.getFluidType().getLightLevel() == 15, "Lava must emit full light");
        helper.assertTrue(lava.getFluidType().getTemperature() == 2600, "Star Touched Lava must be twice as hot");
        helper.assertTrue(ForgeHooks.getBurnTime(new ItemStack(ModItems.STAR_TOUCHED_LAVA_BUCKET.get()),
                RecipeType.SMELTING) == 20_000, "Lava bucket fuel time changed");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void netherStarConvertsConnectedSourcesAndFlow(GameTestHelper helper) {
        conversion(helper, true);
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void elderEyeConvertsOnlyItsSourceAndConnectedFlow(GameTestHelper helper) {
        conversion(helper, false);
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void eightConnectedLavaSourceBlocksConvertIncludingLoggedSources(GameTestHelper helper) {
        BlockPos start = new BlockPos(1, 2, 1);
        for (int i = 0; i < 8; i++) {
            place(helper, start.offset(i % 3, 0, i / 3), Blocks.LAVA.defaultBlockState());
        }
        BlockPos lined = start.east();
        BlockState linedState = LinedStairBlock.withFluidState(ModBlocks.LINED_STAIRS.get().defaultBlockState(),
                Fluids.LAVA.getSource(false));
        place(helper, lined, linedState);
        BlockPos dual = start.south().east();
        place(helper, dual, ModBlocks.ZENIONITE_STAIRS.get().defaultBlockState()
                .setValue(ZenioniteStairBlock.FACING, Direction.NORTH));
        ZenioniteStairBlockEntity stair = (ZenioniteStairBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(dual));
        stair.setFluid(Lane.LEFT, Fluids.LAVA.getSource(false));
        stair.setFluid(Lane.RIGHT, Fluids.LAVA.getSource(false));
        BlockPos flow = start.offset(3, 0, 1);
        place(helper, flow, Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 4));
        ItemEntity star = drop(helper, start, new ItemStack(Items.NETHER_STAR, 2));
        FluidConversion.tryConvert(star);
        FluidConversion.advanceConversions(helper.getLevel());
        for (int i = 0; i < 8; i++) {
            BlockPos pos = start.offset(i % 3, 0, i / 3);
            if (pos.equals(dual)) continue;
            helper.assertTrue(helper.getBlockState(pos).getFluidState().getType() == ModFluids.STAR_TOUCHED_LAVA.get(),
                    "An eight-source pool left a vanilla lava source at " + pos);
        }
        helper.assertTrue(helper.getBlockState(lined).is(ModBlocks.LINED_STAIRS.get())
                        && helper.getBlockState(dual).is(ModBlocks.ZENIONITE_STAIRS.get())
                        && stair.getFluid(Lane.LEFT).getType() == ModFluids.STAR_TOUCHED_LAVA.get()
                        && stair.getFluid(Lane.RIGHT).getType() == ModFluids.STAR_TOUCHED_LAVA.get(),
                "Connected logged sources lost their host or both lanes counted as two source blocks");
        helper.assertTrue(helper.getBlockState(flow).is(ModBlocks.STAR_TOUCHED_LAVA.get())
                        && helper.getBlockState(flow).getValue(LiquidBlock.LEVEL) == 4,
                "An eight-source pool did not preserve its connected flow");
        helper.assertTrue(star.getItem().getCount() == 1, "A whole source pool must consume only one star");
        star.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void ninthConnectedLavaSourceCancelsTheWholeConversion(GameTestHelper helper) {
        BlockPos start = new BlockPos(1, 2, 1);
        for (int i = 0; i < 9; i++) {
            place(helper, start.offset(i % 3, 0, i / 3), Blocks.LAVA.defaultBlockState());
        }
        BlockPos flow = start.offset(3, 0, 1);
        place(helper, flow, Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 4));
        ItemEntity star = drop(helper, start, new ItemStack(Items.NETHER_STAR, 2));
        FluidConversion.tryConvert(star);
        FluidConversion.advanceConversions(helper.getLevel());
        for (int i = 0; i < 9; i++) {
            helper.assertTrue(helper.getBlockState(start.offset(i % 3, 0, i / 3)).is(Blocks.LAVA),
                    "The ninth source left part of the rejected pool converted");
        }
        helper.assertTrue(star.getItem().getCount() == 2 && helper.getBlockState(flow).is(Blocks.LAVA),
                "A rejected source pool consumed a star or infected its flowing lava");
        place(helper, start.offset(2, 0, 2), Blocks.STONE.defaultBlockState());
        FluidConversion.tryConvert(star);
        helper.assertTrue(star.getItem().getCount() == 1
                        && helper.getBlockState(start).is(ModBlocks.STAR_TOUCHED_LAVA.get()),
                "The preserved star could not convert the pool after reducing it to eight sources");
        star.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void netherStarsSurviveLavaAndFireUntilTheyReachASource(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        place(helper, pos, Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 4));
        ItemEntity star = drop(helper, pos, new ItemStack(Items.NETHER_STAR, 2));
        star.setNoGravity(true);
        helper.assertTrue(star.fireImmune(), "Nether Stars must be fire immune");
        helper.assertTrue(!star.hurt(helper.getLevel().damageSources().lava(), 100.0F)
                        && !star.hurt(helper.getLevel().damageSources().inFire(), 100.0F)
                        && !star.hurt(helper.getLevel().damageSources().onFire(), 100.0F),
                "Lava or fire damaged a Nether Star");
        star.lavaHurt();
        helper.assertTrue(!star.isOnFire(), "Lava ignited a Nether Star");
        star.setSecondsOnFire(10);
        for (int tick = 0; tick < 60; tick++) star.tick();
        helper.assertTrue(!star.isRemoved() && star.getItem().getCount() == 2 && !star.isOnFire(),
                "A Nether Star burned or was consumed by flowing lava");
        ItemEntity stick = drop(helper, pos, new ItemStack(Items.STICK));
        stick.hurt(helper.getLevel().damageSources().lava(), 100.0F);
        helper.assertTrue(stick.isRemoved(), "Ordinary items became lava proof");
        place(helper, pos, Blocks.LAVA.defaultBlockState());
        BlockPos absolute = helper.absolutePos(pos);
        star.setPos(absolute.getX() + 0.5, absolute.getY() + 0.2, absolute.getZ() + 0.5);
        FluidConversion.tryConvert(star);
        helper.assertTrue(helper.getBlockState(pos).is(ModBlocks.STAR_TOUCHED_LAVA.get())
                        && star.getItem().getCount() == 1,
                "A surviving Nether Star could not convert a source");
        star.hurt(helper.getLevel().damageSources().cactus(), 100.0F);
        helper.assertTrue(star.isRemoved(), "Fire immunity also prevented unrelated item damage");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void elderEyesConvertWaterloggedBlocksWithoutReplacingThem(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        for (Block block : new Block[]{Blocks.OAK_SLAB, Blocks.SANDSTONE_STAIRS,
                Blocks.OAK_TRAPDOOR, Blocks.CHAIN, Blocks.COBBLESTONE_WALL}) {
            BlockState host = block.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true);
            place(helper, pos, host);
            place(helper, pos.below(), Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
            ItemEntity eye = drop(helper, pos, new ItemStack(ModItems.ELDER_EYE.get(), 2));
            BlockPos absolute = helper.absolutePos(pos);
            eye.setPos(absolute.getX() + 0.5, absolute.getY() + 0.6, absolute.getZ() + 0.75);
            FluidConversion.tryConvert(eye);
            FluidConversion.advanceConversions(helper.getLevel());
            BlockState converted = helper.getBlockState(pos);
            helper.assertTrue(converted.is(block) && converted.getValue(BlockStateProperties.WATERLOGGED)
                            && converted.getFluidState().getType() == ModFluids.ANCIENT_OCEAN_WATER.get(),
                    "Waterlogged " + block + " did not retain its block and converted fluid");
            BlockState restored = NbtUtils.readBlockState(helper.getLevel().holderLookup(Registries.BLOCK),
                    NbtUtils.writeBlockState(converted));
            helper.assertTrue(restored.equals(converted)
                            && restored.getFluidState().getType() == ModFluids.ANCIENT_OCEAN_WATER.get(),
                    "Converted waterlogged " + block + " lost its fluid identity after saving and loading");
            for (var property : host.getProperties()) {
                if (property == AncientWaterlogging.ANCIENT_OCEAN_LOGGED) continue;
                helper.assertTrue(converted.getValue(property).equals(host.getValue(property)),
                        "Conversion changed a host block property: " + property.getName());
            }
            helper.assertTrue(helper.getBlockState(pos.below()).is(ModBlocks.ANCIENT_OCEAN_WATER.get())
                            && helper.getBlockState(pos.below()).getValue(LiquidBlock.LEVEL) == 8,
                    "Waterlogged source did not convert its connected waterfall");
            helper.assertTrue(eye.getItem().getCount() == 1, "Logged conversion consumed the wrong item count");
            ItemStack bucket = ((BucketPickup) block).pickupBlock(helper.getLevel(), helper.absolutePos(pos), converted);
            helper.assertTrue(bucket.isEmpty() && helper.getBlockState(pos).equals(converted),
                    "Converted logged water could be collected");
            place(helper, pos, host.setValue(BlockStateProperties.WATERLOGGED, false));
            FluidConversion.tryConvert(eye);
            helper.assertTrue(!eye.isRemoved() && eye.getItem().getCount() == 1,
                    "A dry host block consumed an Elder Eye");
            eye.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void elderEyesConvertLinedStairSourcesAndFlow(GameTestHelper helper) {
        linedStairConversion(helper, false);
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void netherStarsConvertLinedStairSourcesAndFlow(GameTestHelper helper) {
        linedStairConversion(helper, true);
    }

    private static void linedStairConversion(GameTestHelper helper, boolean lava) {
        BlockPos source = new BlockPos(1, 2, 1);
        BlockPos flowing = source.east();
        BlockPos falling = flowing.below();
        BlockPos otherSource = source.south();
        FlowingFluid original = lava ? Fluids.LAVA : Fluids.WATER;
        FlowingFluid converted = lava ? ModFluids.STAR_TOUCHED_LAVA.get() : ModFluids.ANCIENT_OCEAN_WATER.get();
        Item trigger = lava ? Items.NETHER_STAR : ModItems.ELDER_EYE.get();
        BlockState stairState = ModBlocks.LINED_STAIRS.get().defaultBlockState()
                .setValue(LinedStairBlock.FACING, Direction.NORTH);
        place(helper, source, LinedStairBlock.withFluidState(stairState, original.getSource(false)));
        place(helper, flowing, LinedStairBlock.withFluidState(stairState, original.getFlowing(3, false)));
        place(helper, falling, original.getFlowing(8, true).createLegacyBlock());
        place(helper, otherSource, LinedStairBlock.withFluidState(stairState, original.getSource(false)));
        LinedStairBlockEntity host = (LinedStairBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(source));
        ResourceLocation stairId = ResourceLocation.fromNamespaceAndPath("minecraft", "stone_brick_stairs");
        host.setOriginalStairId(stairId);
        ItemEntity failed = drop(helper, flowing, new ItemStack(trigger));
        FluidConversion.tryConvert(failed);
        helper.assertTrue(!failed.isRemoved() && failed.getItem().getCount() == 1,
                "A flowing logged fluid consumed a conversion item");
        ItemEntity item = drop(helper, source, new ItemStack(trigger, 2));
        BlockPos absolute = helper.absolutePos(source);
        item.setPos(absolute.getX() + 0.5, absolute.getY() + 0.6, absolute.getZ() + 0.75);
        FluidConversion.tryConvert(item);
        FluidConversion.advanceConversions(helper.getLevel());
        BlockState sourceState = helper.getBlockState(source);
        FluidState flow = helper.getBlockState(flowing).getFluidState();
        helper.assertTrue(sourceState.is(ModBlocks.LINED_STAIRS.get())
                        && sourceState.getFluidState().getType() == converted && sourceState.getFluidState().isSource()
                        && sourceState.getValue(LinedStairBlock.FACING) == Direction.NORTH
                        && helper.getLevel().getBlockEntity(helper.absolutePos(source)) == host
                        && host.getOriginalStairId().equals(stairId),
                "Conversion replaced a lined stair or lost its source stair data");
        helper.assertTrue(helper.getBlockState(flowing).is(ModBlocks.LINED_STAIRS.get())
                        && flow.getType() == converted.getFlowing() && flow.getAmount() == 3 && !flow.isSource(),
                "Conversion did not preserve a lined stair's flow depth");
        helper.assertTrue(helper.getBlockState(falling).getFluidState().getType() == converted.getFlowing()
                        && helper.getBlockState(falling).getValue(LiquidBlock.LEVEL) == 8,
                "Conversion did not continue from a lined stair into its waterfall");
        helper.assertTrue(helper.getBlockState(otherSource).getFluidState().getType() == converted,
                "The adjacent logged source did not convert");
        helper.assertTrue(item.getItem().getCount() == 1, "Logged conversion did not consume exactly one item");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void dualStairConversionsFollowOnlyTheTouchedLaneAndPersist(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, 1, 1);
        BlockPos flowing = source.north();
        BlockState host = ModBlocks.ZENIONITE_STAIRS.get().defaultBlockState()
                .setValue(ZenioniteStairBlock.FACING, Direction.NORTH);
        place(helper, source, host);
        place(helper, flowing, host);
        ZenioniteStairBlockEntity stair = (ZenioniteStairBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(source));
        ZenioniteStairBlockEntity flow = (ZenioniteStairBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(flowing));
        stair.setFluid(Lane.LEFT, Fluids.WATER.getSource(false));
        stair.setFluid(Lane.RIGHT, Fluids.LAVA.getSource(false));
        flow.setFluid(Lane.LEFT, Fluids.FLOWING_WATER.getFlowing(4, false));
        flow.setFluid(Lane.RIGHT, Fluids.FLOWING_WATER.getFlowing(2, false));
        BlockPos absolute = helper.absolutePos(source);
        ItemEntity star = drop(helper, source, new ItemStack(Items.NETHER_STAR, 2));
        star.setPos(absolute.getX() + 0.25, absolute.getY() + 0.6, absolute.getZ() + 0.5);
        FluidConversion.tryConvert(star);
        helper.assertTrue(star.getItem().getCount() == 2 && stair.getFluid(Lane.RIGHT).getType() == Fluids.LAVA,
                "A Nether Star converted the untouched opposite lane");
        ItemEntity eye = drop(helper, source, new ItemStack(ModItems.ELDER_EYE.get(), 2));
        eye.setPos(absolute.getX() + 0.25, absolute.getY() + 0.6, absolute.getZ() + 0.5);
        FluidConversion.tryConvert(eye);
        FluidConversion.advanceConversions(helper.getLevel());
        helper.assertTrue(stair.getFluid(Lane.LEFT).getType() == ModFluids.ANCIENT_OCEAN_WATER.get()
                        && stair.getFluid(Lane.RIGHT).getType() == Fluids.LAVA && eye.getItem().getCount() == 1,
                "The source's two lanes did not convert independently");
        helper.assertTrue(flow.getFluid(Lane.LEFT).getType() == ModFluids.FLOWING_ANCIENT_OCEAN_WATER.get()
                        && flow.getFluid(Lane.LEFT).getAmount() == 4
                        && flow.getFluid(Lane.RIGHT).getType() == Fluids.FLOWING_WATER,
                "Conversion crossed into an unconnected lane or lost flow depth");
        flow.setFluid(Lane.RIGHT, Fluids.FLOWING_LAVA.getFlowing(5, false));
        star.setPos(absolute.getX() + 0.75, absolute.getY() + 0.6, absolute.getZ() + 0.5);
        FluidConversion.tryConvert(star);
        FluidConversion.advanceConversions(helper.getLevel());
        helper.assertTrue(stair.getFluid(Lane.RIGHT).getType() == ModFluids.STAR_TOUCHED_LAVA.get()
                        && flow.getFluid(Lane.RIGHT).getType() == ModFluids.FLOWING_STAR_TOUCHED_LAVA.get()
                        && flow.getFluid(Lane.RIGHT).getAmount() == 5 && star.getItem().getCount() == 1,
                "The logged lava source and its connected flow did not convert");
        ZenioniteStairBlockEntity restored = new ZenioniteStairBlockEntity(absolute, helper.getBlockState(source));
        restored.load(stair.saveWithFullMetadata());
        helper.assertTrue(restored.getFluid(Lane.LEFT).getType() == ModFluids.ANCIENT_OCEAN_WATER.get()
                        && restored.getFluid(Lane.RIGHT).getType() == ModFluids.STAR_TOUCHED_LAVA.get(),
                "Converted lane fluids did not survive saving and loading");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void ancientWaterFlowWaterlogsAndExtinguishesCampfiresAndCandles(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, 2, 1);
        BlockPos target = source.below();
        FlowingFluid water = ModFluids.ANCIENT_OCEAN_WATER.get();
        place(helper, target.below(), Blocks.STONE.defaultBlockState());
        for (Block block : new Block[]{Blocks.CAMPFIRE, Blocks.CANDLE}) {
            place(helper, source, Blocks.AIR.defaultBlockState());
            place(helper, target, block.defaultBlockState().setValue(BlockStateProperties.LIT, true));
            place(helper, source, water.getSource(false).createLegacyBlock());
            water.tick(helper.getLevel(), helper.absolutePos(source), water.getSource(false));
            BlockState filled = helper.getBlockState(target);
            helper.assertTrue(filled.is(block) && filled.getValue(BlockStateProperties.WATERLOGGED)
                            && !filled.getValue(BlockStateProperties.LIT),
                    "Ancient water flow did not waterlog and extinguish " + block);
            helper.assertTrue(filled.getFluidState().getType() == ModFluids.FLOWING_ANCIENT_OCEAN_WATER.get()
                            && !filled.getFluidState().isSource() && filled.getFluidState().getValue(FlowingFluid.FALLING),
                    "Extinguishing " + block + " changed the incoming falling Ancient Ocean Water");
            helper.assertTrue(((BucketPickup) block).pickupBlock(helper.getLevel(), helper.absolutePos(target), filled)
                            .isEmpty(),
                    "Waterlogged " + block + " yielded a creative-only bucket");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void fallingWaterThroughWallsDoesNotCreateSources(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos source = new BlockPos(1, 3, 1);
        BlockPos wall = source.below();
        BlockPos outlet = wall.below();
        for (FlowingFluid water : new FlowingFluid[]{Fluids.WATER, ModFluids.ANCIENT_OCEAN_WATER.get()}) {
            place(helper, source, Blocks.AIR.defaultBlockState());
            place(helper, wall, Blocks.SANDSTONE_WALL.defaultBlockState());
            place(helper, outlet, Blocks.AIR.defaultBlockState());
            place(helper, source, water.getSource(false).createLegacyBlock());
            water.tick(level, helper.absolutePos(source), water.getSource(false));
            BlockState filled = helper.getBlockState(wall);
            FluidState flow = filled.getFluidState();
            helper.assertTrue(filled.is(Blocks.SANDSTONE_WALL) && flow.equals(water.getFlowing(8, true)),
                    "Falling water upgraded to a source inside a sandstone wall");
            helper.assertTrue(((BucketPickup) filled.getBlock()).pickupBlock(level, helper.absolutePos(wall), filled).isEmpty(),
                    "A falling waterlogged fluid was collected as a source bucket");
            ((FlowingFluid) flow.getType()).tick(level, helper.absolutePos(wall), flow);
            FluidState out = helper.getBlockState(outlet).getFluidState();
            helper.assertTrue(out.equals(water.getFlowing(8, true)), "Water leaving the wall changed flow strength");
            place(helper, source, Blocks.AIR.defaultBlockState());
            ((FlowingFluid) flow.getType()).tick(level, helper.absolutePos(wall), level.getFluidState(helper.absolutePos(wall)));
            helper.assertTrue(helper.getBlockState(wall).is(Blocks.SANDSTONE_WALL)
                            && helper.getBlockState(wall).getFluidState().isEmpty(),
                    "Removing the upstream source left a permanent waterlogged wall");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void horizontalWaterThroughWallsLosesFlowStrengthNormally(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos source = new BlockPos(1, 2, 1);
        BlockPos wall = source.east();
        BlockPos outlet = wall.east();
        for (BlockPos pos : new BlockPos[]{source, wall, outlet}) {
            place(helper, pos.below(), Blocks.STONE.defaultBlockState());
            place(helper, pos.north(), Blocks.STONE.defaultBlockState());
            place(helper, pos.south(), Blocks.STONE.defaultBlockState());
        }
        place(helper, source.west(), Blocks.STONE.defaultBlockState());
        place(helper, outlet.east(), Blocks.STONE.defaultBlockState());
        for (FlowingFluid water : new FlowingFluid[]{Fluids.WATER, ModFluids.ANCIENT_OCEAN_WATER.get()}) {
            place(helper, source, Blocks.AIR.defaultBlockState());
            place(helper, outlet, Blocks.AIR.defaultBlockState());
            place(helper, wall, Blocks.SANDSTONE_WALL.defaultBlockState());
            place(helper, source, water.getSource(false).createLegacyBlock());
            water.tick(level, helper.absolutePos(source), water.getSource(false));
            BlockState filled = helper.getBlockState(wall);
            FluidState flow = filled.getFluidState();
            helper.assertTrue(filled.is(Blocks.SANDSTONE_WALL) && flow.equals(water.getFlowing(7, false)),
                    "The first block of horizontal flow became a source in a sandstone wall");
            BlockState restored = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), NbtUtils.writeBlockState(filled));
            helper.assertTrue(restored.getFluidState().equals(flow), "Saved waterlogged wall lost its flowing water level");
            ((FlowingFluid) flow.getType()).tick(level, helper.absolutePos(wall), flow);
            helper.assertTrue(helper.getBlockState(outlet).getFluidState().equals(water.getFlowing(6, false)),
                    "The flow failed to lose a level after leaving the wall");
        }
        helper.succeed();
    }

    private static void conversion(GameTestHelper helper, boolean lava) {
        Block vanilla = lava ? Blocks.LAVA : Blocks.WATER;
        Block converted = lava ? ModBlocks.STAR_TOUCHED_LAVA.get() : ModBlocks.ANCIENT_OCEAN_WATER.get();
        Item trigger = lava ? Items.NETHER_STAR : ModItems.ELDER_EYE.get();
        BlockPos source = new BlockPos(1, 2, 1);
        BlockPos flowing = source.east();
        BlockPos falling = flowing.below();
        BlockPos otherSource = source.south();
        BlockPos disconnected = source.north().west();
        BlockPos terminalSource = flowing.east();
        BlockPos beyondTerminal = terminalSource.east();
        place(helper, source, vanilla.defaultBlockState());
        place(helper, flowing, vanilla.defaultBlockState().setValue(LiquidBlock.LEVEL, 4));
        place(helper, falling, vanilla.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
        place(helper, otherSource, vanilla.defaultBlockState());
        place(helper, disconnected, vanilla.defaultBlockState().setValue(LiquidBlock.LEVEL, 3));
        place(helper, terminalSource, vanilla.defaultBlockState());
        place(helper, beyondTerminal, vanilla.defaultBlockState());
        ItemEntity drop = drop(helper, source, new ItemStack(trigger, 2));
        drop.tick(); // Exercise the actual item-tick hook, not just the conversion helper.
        FluidConversion.advanceConversions(helper.getLevel());
        helper.assertTrue(helper.getBlockState(source).is(converted), "Source did not convert");
        helper.assertTrue(helper.getBlockState(flowing).is(converted)
                && helper.getBlockState(flowing).getValue(LiquidBlock.LEVEL) == 4, "Flow depth was not preserved");
        helper.assertTrue(helper.getBlockState(falling).is(converted)
                && helper.getBlockState(falling).getValue(LiquidBlock.LEVEL) == 8, "Falling flow did not convert");
        helper.assertTrue(helper.getBlockState(otherSource).is(converted), "The adjacent source did not convert");
        helper.assertTrue(helper.getBlockState(terminalSource).is(converted), "The source at the end of the flow did not convert");
        helper.assertTrue(helper.getBlockState(beyondTerminal).is(vanilla), "Conversion spread beyond the extra source block");
        helper.assertTrue(helper.getBlockState(disconnected).is(vanilla), "Disconnected flow was converted");
        helper.assertTrue(drop.getItem().getCount() == 1, "Conversion must consume exactly one item");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void conversionRequiresCorrectItemAndSource(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        place(helper, pos, Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 4));
        ItemEntity star = drop(helper, pos, new ItemStack(Items.NETHER_STAR));
        FluidConversion.tryConvert(star);
        helper.assertTrue(!star.isRemoved() && helper.getBlockState(pos).is(Blocks.LAVA), "Flowing lava accepted a star");
        place(helper, pos, Blocks.WATER.defaultBlockState());
        FluidConversion.tryConvert(star);
        helper.assertTrue(!star.isRemoved() && helper.getBlockState(pos).is(Blocks.WATER), "Star converted water");
        ItemEntity eye = drop(helper, pos, new ItemStack(ModItems.ELDER_EYE.get()));
        place(helper, pos, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 2));
        FluidConversion.tryConvert(eye);
        helper.assertTrue(!eye.isRemoved(), "Flowing water consumed an elder eye");
        place(helper, pos, Blocks.LAVA.defaultBlockState());
        FluidConversion.tryConvert(eye);
        helper.assertTrue(!eye.isRemoved() && helper.getBlockState(pos).is(Blocks.LAVA), "Eye converted lava");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void creativeBucketsPlaceButCannotBeRefilled(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        for (Item bucket : new Item[]{ModItems.ANCIENT_OCEAN_WATER_BUCKET.get(), ModItems.STAR_TOUCHED_LAVA_BUCKET.get()}) {
            place(helper, pos, Blocks.AIR.defaultBlockState());
            ItemStack stack = new ItemStack(bucket);
            helper.assertTrue(FluidUtil.getFluidContained(stack).isPresent(),
                    ForgeRegistries.ITEMS.getKey(bucket) + " lacks fluid capability");
            helper.assertTrue(((BucketItem) bucket).emptyContents(null, helper.getLevel(), helper.absolutePos(pos), null, stack),
                    "Bucket failed to place its fluid");
            BlockState state = helper.getBlockState(pos);
            ItemStack result = ((BucketPickup) state.getBlock()).pickupBlock(helper.getLevel(), helper.absolutePos(pos), state);
            helper.assertTrue(result.isEmpty() && helper.getBlockState(pos).equals(state),
                    "Attempted pickup yielded a creative-only bucket or removed its source");
            helper.assertTrue(stack.getCraftingRemainingItem().is(Items.BUCKET), "Empty bucket remainder missing");
        }
        BlockState slab = Blocks.OAK_SLAB.defaultBlockState();
        place(helper, pos, slab);
        helper.assertTrue(((BucketItem) ModItems.ANCIENT_OCEAN_WATER_BUCKET.get()).emptyContents(null,
                helper.getLevel(), helper.absolutePos(pos), null,
                new ItemStack(ModItems.ANCIENT_OCEAN_WATER_BUCKET.get())), "Slab waterlogging failed");
        helper.assertTrue(helper.getBlockState(pos).getValue(BlockStateProperties.WATERLOGGED), "Slab remained dry");
        BlockState logged = helper.getBlockState(pos);
        helper.assertTrue(logged.getFluidState().getType() == ModFluids.ANCIENT_OCEAN_WATER.get()
                        && ((BucketPickup) logged.getBlock()).pickupBlock(helper.getLevel(), helper.absolutePos(pos), logged)
                        .isEmpty(),
                "A waterlogged slab yielded a creative-only bucket");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "battlegroundLiquidPlacement")
    public static void battlegroundEvaporatesPlacedSourcesButAllowsBoundaryDispensersAndFlow(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos boundary = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos inside = boundary.west();
        String dataName = "endlesssands_battleground_journey";
        var original = BattlegroundJourneyData.get(level);
        level.getDataStorage().set(dataName, new BattlegroundJourneyData());
        var data = BattlegroundJourneyData.get(level);
        data.unlock();
        data.reserve(new BattlegroundJourneyData.Plan(boundary.getX() - 7, boundary.getZ() - 33,
                level.getSeaLevel(), Direction.NORTH, true));
        try {
            for (int dy : new int[]{0, 80}) {
                BlockPos pos = inside.above(dy);
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                for (Item item : new Item[]{Items.WATER_BUCKET, Items.LAVA_BUCKET,
                        ModItems.ANCIENT_OCEAN_WATER_BUCKET.get(), ModItems.STAR_TOUCHED_LAVA_BUCKET.get()}) {
                    ItemStack bucket = new ItemStack(item);
                    helper.assertTrue(((BucketItem) item).emptyContents(null, level, pos, null, bucket)
                                    && level.getBlockState(pos).isAir(),
                            "A placed source survived inside the cylinder at height " + pos.getY() + ": " + item);
                }
            }

            BlockState slab = Blocks.OAK_SLAB.defaultBlockState();
            level.setBlockAndUpdate(inside, slab);
            helper.assertTrue(((BucketItem) Items.WATER_BUCKET).emptyContents(null, level, inside, null,
                            new ItemStack(Items.WATER_BUCKET)) && level.getBlockState(inside).equals(slab),
                    "The ward let a bucket bypass evaporation by waterlogging a block");

            level.setBlockAndUpdate(inside, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(boundary, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(inside.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(boundary.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(boundary.north(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(boundary.south(), Blocks.STONE.defaultBlockState());

            BlockPos dispenserPos = boundary.east();
            BlockState dispenserState = Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.WEST);
            level.setBlockAndUpdate(dispenserPos, dispenserState);
            if (level.getBlockEntity(dispenserPos) instanceof DispenserBlockEntity dispenser) {
                dispenser.setItem(0, new ItemStack(Items.WATER_BUCKET));
                dispenserState.tick(level, dispenserPos, level.random);
                helper.assertTrue(dispenser.getItem(0).is(Items.BUCKET) && level.getFluidState(boundary).isSource(),
                        "A dispenser on the exact boundary could not release water");
            } else {
                throw new IllegalStateException("Could not create the test dispenser");
            }
            level.getFluidState(boundary).tick(level, boundary);
            FluidState flow = level.getFluidState(inside);
            helper.assertTrue(flow.is(FluidTags.WATER) && !flow.isSource(),
                    "Ordinary water could not flow from the boundary into the radius");

            level.setBlockAndUpdate(boundary, dispenserState);
            if (level.getBlockEntity(boundary) instanceof DispenserBlockEntity insideDispenser) {
                insideDispenser.setItem(0, new ItemStack(Items.WATER_BUCKET));
                dispenserState.tick(level, boundary, level.random);
                helper.assertTrue(insideDispenser.getItem(0).is(Items.BUCKET) && !level.getFluidState(inside).isSource(),
                        "A dispenser inside the radius bypassed evaporation or lost its empty bucket");
            } else {
                throw new IllegalStateException("Could not move the test dispenser");
            }
        } finally {
            level.getDataStorage().set(dataName, original);
            BattlegroundJourneyData.get(level);
            original.setDirty();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void emptyBucketShattersWithoutDrainingSource(GameTestHelper helper) {
        BlockPos relative = new BlockPos(2, 2, 3);
        BlockPos target = helper.absolutePos(relative);
        var player = helper.makeMockSurvivalPlayer();
        player.moveTo(target.getX() + 0.5D, target.getY() + 0.5D - player.getEyeHeight(),
                target.getZ() - 1.5D, 0.0F, 0.0F);
        for (var block : java.util.List.of(ModBlocks.ANCIENT_OCEAN_WATER.get(), ModBlocks.STAR_TOUCHED_LAVA.get())) {
            place(helper, relative, block.defaultBlockState());
            var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
            player.setItemInHand(hand, new ItemStack(Items.BUCKET, 2));
            var result = Items.BUCKET.use(helper.getLevel(), player, hand);
            helper.assertTrue(result.getObject().is(Items.BUCKET) && result.getObject().getCount() == 1,
                    "Scooping a restricted source did not break exactly one bucket");
            helper.assertTrue(helper.getBlockState(relative).is(block), "The broken bucket drained the source");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void mobWaterImmersionAndLavaBurningRetainVanillaBehavior(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        place(helper, pos, ModBlocks.ANCIENT_OCEAN_WATER.get().defaultBlockState());
        place(helper, pos.above(), ModBlocks.ANCIENT_OCEAN_WATER.get().defaultBlockState());
        Cow cow = helper.spawn(EntityType.COW, pos);
        cow.setNoAi(true);
        cow.setNoGravity(true);
        cow.setSecondsOnFire(10);
        cow.setAirSupply(20);
        for (int i = 0; i < 4; i++) cow.tick();
        helper.assertTrue(cow.isInWater() && cow.isEyeInFluid(FluidTags.WATER), "Ancient water did not use vanilla immersion");
        helper.assertTrue(!cow.isOnFire() && cow.getAirSupply() < 20, "Ancient water must extinguish and permit drowning");
        // Remove water first, otherwise ordinary lava/water cooling should (correctly) occur.
        place(helper, pos.above(), Blocks.AIR.defaultBlockState());
        place(helper, pos, Blocks.AIR.defaultBlockState());
        place(helper, pos, ModBlocks.STAR_TOUCHED_LAVA.get().defaultBlockState());
        float health = cow.getHealth();
        for (int i = 0; i < 4; i++) {
            cow.setDeltaMovement(Vec3.ZERO);
            cow.tick();
        }
        helper.assertTrue(cow.isInLava() && cow.isOnFire() && cow.getHealth() < health,
                "Star Touched Lava did not retain vanilla burning/damage");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void ancientWaterLetsPlayersBreatheWithFullOxygenBubbles(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        Player player = helper.makeMockSurvivalPlayer();
        BlockPos absolute = helper.absolutePos(pos);
        player.setPos(absolute.getX() + 0.5, absolute.getY(), absolute.getZ() + 0.5);
        player.setNoGravity(true);
        player.setAirSupply(-19); // Enter with almost no air; breathing must prevent even the first drowning hit.
        float health = player.getHealth();
        place(helper, pos, ModBlocks.ANCIENT_OCEAN_WATER.get().defaultBlockState());
        place(helper, pos.above(), ModBlocks.ANCIENT_OCEAN_WATER.get().defaultBlockState());
        for (int i = 0; i < 400; i++) {
            player.baseTick();
            helper.assertTrue(player.getAirSupply() == player.getMaxAirSupply(), "Oxygen decreased in Ancient Ocean Water");
            // This is the same condition Forge's air HUD uses, even when air is completely full.
            helper.assertTrue(player.isEyeInFluidType(ForgeMod.WATER_TYPE.get()), "Full oxygen bubbles would be hidden");
        }
        helper.assertTrue(player.isInWater() && player.getHealth() == health, "Ancient water lost swimming or caused drowning");
        Player waterBreathingPlayer = helper.makeMockSurvivalPlayer();
        waterBreathingPlayer.setPos(absolute.getX() + 0.5, absolute.getY(), absolute.getZ() + 0.5);
        waterBreathingPlayer.setAirSupply(-19);
        waterBreathingPlayer.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 200));
        waterBreathingPlayer.baseTick();
        helper.assertTrue(waterBreathingPlayer.getAirSupply() == waterBreathingPlayer.getMaxAirSupply(),
                "Water Breathing prevented ancient water from refilling oxygen on entry");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void ancientWaterBreathingFollowsTheFluidAtThePlayersEyes(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        Player player = helper.makeMockSurvivalPlayer();
        BlockPos absolute = helper.absolutePos(pos);
        player.setPos(absolute.getX() + 0.5, absolute.getY(), absolute.getZ() + 0.5);
        player.setNoGravity(true);
        place(helper, pos, ModBlocks.ANCIENT_OCEAN_WATER.get().defaultBlockState());
        for (int depth : new int[]{0, 1, 8}) {
            place(helper, pos.above(), ModBlocks.ANCIENT_OCEAN_WATER.get().defaultBlockState().setValue(LiquidBlock.LEVEL, depth));
            player.baseTick();
            helper.assertTrue(player.getAirSupply() == player.getMaxAirSupply()
                    && player.isEyeInFluidType(ForgeMod.WATER_TYPE.get()), "Source/flowing/falling ancient water did not allow breathing");
            // Feet remain in Ancient Ocean Water, but ordinary water covers the eyes.
            place(helper, pos.above(), Blocks.WATER.defaultBlockState());
            player.baseTick();
            helper.assertTrue(player.getAirSupply() == player.getMaxAirSupply() - 1, "Breathing leaked into ordinary water");
        }
        player.setAirSupply(-19);
        float health = player.getHealth();
        player.invulnerableTime = 0;
        player.baseTick();
        helper.assertTrue(player.getHealth() < health, "Ordinary water no longer causes drowning");
        // A thin layer below eye height must not activate immersion/the oxygen HUD.
        place(helper, pos.above(), ModBlocks.ANCIENT_OCEAN_WATER.get().defaultBlockState().setValue(LiquidBlock.LEVEL, 7));
        player.baseTick();
        helper.assertTrue(player.getEyeInFluidType().isAir(), "Shallow water below the eyes counted as submerged");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void starLavaDoublesDamageButKeepsItsTimingAndFireProtection(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        float[] vanillaDamage = new float[24];
        for (boolean starTouched : new boolean[]{false, true}) {
            place(helper, pos, Blocks.AIR.defaultBlockState());
            place(helper, pos, (starTouched ? ModBlocks.STAR_TOUCHED_LAVA.get() : Blocks.LAVA).defaultBlockState());
            Cow cow = helper.spawn(EntityType.COW, pos);
            cow.setNoAi(true);
            cow.setNoGravity(true);
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0D);
            cow.setHealth(200.0F);
            for (int tick = 0; tick < vanillaDamage.length; tick++) {
                float health = cow.getHealth();
                cow.baseTick();
                float damage = health - cow.getHealth();
                if (starTouched) {
                    helper.assertTrue(damage == vanillaDamage[tick] * 2.0F, "Lava damage amount/timing differs at tick " + tick);
                } else {
                    vanillaDamage[tick] = damage;
                }
            }
            helper.assertTrue(cow.isInLava() && cow.isOnFire() && vanillaDamage[0] == 0.0F
                    && vanillaDamage[1] == 4.0F, "Vanilla lava contact/first-tick grace was lost");
            cow.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200));
            cow.invulnerableTime = 0;
            float protectedHealth = cow.getHealth();
            cow.lavaHurt();
            helper.assertTrue(cow.getHealth() == protectedHealth, "Lava bypassed Fire Resistance");
            cow.discard();
        }
        var blaze = helper.spawn(EntityType.BLAZE, pos);
        float health = blaze.getHealth();
        blaze.lavaHurt();
        helper.assertTrue(blaze.getHealth() == health, "Star lava damaged a fire-immune mob");
        Player player = helper.makeMockSurvivalPlayer();
        BlockPos absolute = helper.absolutePos(pos);
        player.setPos(absolute.getX() + 0.5, absolute.getY(), absolute.getZ() + 0.5);
        health = player.getHealth();
        player.lavaHurt();
        helper.assertTrue(player.getHealth() == health - 8.0F, "Star lava did not deal 8 damage to a survival player");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void starLavaDamageUsesActualContactIncludingFlowAndHitboxEdges(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        Cow cow = helper.spawn(EntityType.COW, pos);
        cow.setNoAi(true);
        cow.setNoGravity(true);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20.0D);
        BlockPos absolute = helper.absolutePos(pos);
        for (int depth : new int[]{0, 1, 7, 8}) {
            place(helper, pos, ModBlocks.STAR_TOUCHED_LAVA.get().defaultBlockState().setValue(LiquidBlock.LEVEL, depth));
            cow.setPos(absolute.getX() + 0.5, absolute.getY(), absolute.getZ() + 0.5);
            cow.setHealth(20.0F);
            cow.invulnerableTime = 0;
            cow.lavaHurt();
            helper.assertTrue(cow.getHealth() == 12.0F,
                    "Star lava depth " + depth + " did not deal 8 damage; remaining health: " + cow.getHealth());
        }
        // Same block coordinates, but hovering above the shallow fluid's surface is not contact.
        place(helper, pos, ModBlocks.STAR_TOUCHED_LAVA.get().defaultBlockState().setValue(LiquidBlock.LEVEL, 7));
        cow.setPos(absolute.getX() + 0.5, absolute.getY() + 0.5, absolute.getZ() + 0.5);
        cow.setHealth(20.0F);
        cow.invulnerableTime = 0;
        cow.clearFire();
        cow.baseTick();
        helper.assertTrue(!cow.isInLava() && cow.getHealth() == 20.0F, "Shallow lava hurt an entity above its surface");
        // The entity's center is outside the fluid block, but its hitbox still touches the side.
        place(helper, pos, ModBlocks.STAR_TOUCHED_LAVA.get().defaultBlockState());
        cow.setPos(absolute.getX() + 1.1, absolute.getY(), absolute.getZ() + 0.5);
        cow.setHealth(20.0F);
        cow.invulnerableTime = 0;
        cow.baseTick();
        helper.assertTrue(cow.isInLava() && cow.getHealth() == 12.0F, "Star lava touching the hitbox edge did not deal double damage");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void lavaCoolingWorksWithBothWaterTypes(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        for (Block lava : new Block[]{Blocks.LAVA, ModBlocks.STAR_TOUCHED_LAVA.get()}) {
            for (Block water : new Block[]{Blocks.WATER, ModBlocks.ANCIENT_OCEAN_WATER.get()}) {
                for (int depth : new int[]{0, 4}) {
                    place(helper, pos, Blocks.AIR.defaultBlockState());
                    place(helper, pos.east(), Blocks.AIR.defaultBlockState());
                    place(helper, pos.east(), water.defaultBlockState());
                    place(helper, pos, lava.defaultBlockState().setValue(LiquidBlock.LEVEL, depth));
                    helper.assertTrue(helper.getBlockState(pos).is(depth == 0 ? Blocks.OBSIDIAN : Blocks.COBBLESTONE),
                            "Lava/water cooling product differs from vanilla");
                }
            }
        }
        place(helper, pos.east(), Blocks.AIR.defaultBlockState());
        place(helper, pos.below(), Blocks.SOUL_SOIL.defaultBlockState());
        place(helper, pos.east(), Blocks.BLUE_ICE.defaultBlockState());
        place(helper, pos, ModBlocks.STAR_TOUCHED_LAVA.get().defaultBlockState());
        helper.assertTrue(helper.getBlockState(pos).is(Blocks.BASALT), "Star lava did not form basalt");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "reskinned_fluids")
    public static void bothReskinsActuallyFlow(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, 2, 1);
        for (FlowingFluid fluid : new FlowingFluid[]{ModFluids.ANCIENT_OCEAN_WATER.get(), ModFluids.STAR_TOUCHED_LAVA.get()}) {
            place(helper, source, Blocks.AIR.defaultBlockState());
            place(helper, source.below(), Blocks.AIR.defaultBlockState());
            place(helper, source, fluid.defaultFluidState().createLegacyBlock());
            fluid.tick(helper.getLevel(), helper.absolutePos(source), fluid.defaultFluidState());
            helper.assertTrue(helper.getLevel().getFluidState(helper.absolutePos(source.below())).getType()
                    == fluid.getFlowing(), "Fluid did not flow downward with its custom flowing type");
        }
        helper.succeed();
    }

    private static void place(GameTestHelper helper, BlockPos pos, BlockState state) {
        helper.getLevel().setBlock(helper.absolutePos(pos), state, Block.UPDATE_CLIENTS);
    }

    private static ItemEntity drop(GameTestHelper helper, BlockPos pos, ItemStack stack) {
        BlockPos absolute = helper.absolutePos(pos);
        ItemEntity item = new ItemEntity(helper.getLevel(), absolute.getX() + 0.5,
                absolute.getY() + 0.2, absolute.getZ() + 0.5, stack);
        item.setDeltaMovement(Vec3.ZERO);
        helper.getLevel().addFreshEntity(item);
        return item;
    }
}
