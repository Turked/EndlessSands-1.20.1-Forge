package net.MechGaming.EndlessSands.gametest;

import io.netty.buffer.Unpooled;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.MechGaming.EndlessSands.block.custom.LinedStairBlock;
import net.MechGaming.EndlessSands.block.entity.LinedStairBlockEntity;
import net.MechGaming.EndlessSands.block.entity.ZenioniteStairBlockEntity;
import net.MechGaming.EndlessSands.block.entity.ZenioniteStairBlockEntity.Lane;
import net.MechGaming.EndlessSands.entity.ModEntities;
import net.MechGaming.EndlessSands.entity.custom.BlueprintEntity;
import net.MechGaming.EndlessSands.fluid.ModFluids;
import net.MechGaming.EndlessSands.item.ModItems;
import net.MechGaming.EndlessSands.util.AncientWaterlogging;
import net.MechGaming.EndlessSands.util.LinedStairData;
import net.MechGaming.EndlessSands.worldgen.BattlegroundBlueprints;
import net.MechGaming.EndlessSands.worldgen.BattlegroundJourneyData;
import net.MechGaming.EndlessSands.worldgen.BattlegroundRuinsEditor;
import net.MechGaming.EndlessSands.worldgen.structure.BattlegroundRuinsStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ServerboundSetStructureBlockPacket;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.block.state.properties.StructureMode;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@GameTestHolder(EndlessSands.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlueprintGameTests {
    private BlueprintGameTests() {
    }

    @GameTest(template = "empty")
    public static void equivalentLinedStairCornersMatch(GameTestHelper helper) {
        var stair = ModBlocks.LINED_STAIRS.get().defaultBlockState();
        for (var left : List.of(StairsShape.INNER_LEFT, StairsShape.OUTER_LEFT)) {
            var right = left == StairsShape.INNER_LEFT ? StairsShape.INNER_RIGHT : StairsShape.OUTER_RIGHT;
            var required = stair.setValue(StairBlock.FACING, Direction.NORTH).setValue(StairBlock.SHAPE, left);
            var equivalent = stair.setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.SHAPE, right);
            var properties = Set.of("facing", "half");
            helper.assertTrue(BlueprintEntity.matchesRequiredState(equivalent, required, properties)
                            && BlueprintEntity.matchesRequiredState(required, equivalent, properties),
                    "The same physical corner failed when placed from another side");
            helper.assertTrue(!BlueprintEntity.matchesRequiredState(equivalent.setValue(StairBlock.FACING, Direction.EAST),
                            required, properties)
                            && !BlueprintEntity.matchesRequiredState(stair, required, properties)
                            && !BlueprintEntity.matchesRequiredState(equivalent.setValue(StairBlock.HALF, Half.TOP),
                                    required, properties),
                    "A different physical stair completed a corner blueprint");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void retiredRuinsRemoveLoadedAndReturningBlueprints(GameTestHelper helper) {
        var level = helper.getLevel();
        var center = helper.absolutePos(new BlockPos(1, 1, 1));
        var nearby = center.east();
        var otherSite = center.east(3);
        var stair = ModBlocks.LINED_STAIRS.get().defaultBlockState();
        var guide = BlueprintEntity.place(level, nearby, stair, stair);
        var unrelatedGuide = BlueprintEntity.place(level, otherSite, stair, stair);
        try {
            var bounds = BoundingBox.fromCorners(center, nearby.above());
            BattlegroundBlueprints.retireRepairs(level, center, bounds);
            helper.assertTrue(guide.isRemoved() && !unrelatedGuide.isRemoved(),
                    "Retirement did not remove only the sacrificed site's loaded guides");
            BlueprintEntity.place(level, nearby, stair, stair);
            helper.assertTrue(level.getEntitiesOfClass(BlueprintEntity.class, new AABB(nearby)).isEmpty(),
                    "A guide entered the world again after the sacrifice");
        } finally {
            unrelatedGuide.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void unBlueprintToolTogglesAndSyncsStairMarker(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 2, 2));
        var state = ModBlocks.LINED_STAIRS.get().defaultBlockState();
        level.setBlockAndUpdate(pos, state);
        var stair = (LinedStairBlockEntity) level.getBlockEntity(pos);
        var clientCopy = new LinedStairBlockEntity(pos, state);
        var player = helper.makeMockPlayer();
        var tool = ModItems.UN_BLUEPRINT_TOOL.get();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(tool));
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);

        var legacyTag = stair.getUpdateTag();
        var legacyData = new CompoundTag();
        legacyData.putBoolean("NoBattletowerBlueprint", true);
        legacyTag.put("ForgeData", legacyData);
        stair.load(legacyTag);
        helper.assertTrue(stair.getPersistentData().getBoolean(LinedStairData.NO_BLUEPRINT_TAG)
                        && !stair.getPersistentData().contains("NoBattletowerBlueprint"),
                "A previously saved stair exclusion was not migrated");
        helper.assertTrue(tool.useOn(context).consumesAction()
                        && !LinedStairData.isBlueprintExcluded(stair.getPersistentData()),
                "The tool could not undo a migrated stair exclusion");

        helper.assertTrue(tool.useOn(context).consumesAction(), "The first click did not mark the stair");
        clientCopy.handleUpdateTag(stair.getUpdateTag());
        helper.assertTrue(clientCopy.getPersistentData().getBoolean(LinedStairData.NO_BLUEPRINT_TAG),
                "The stair exclusion was missing from the client update");

        helper.assertTrue(tool.useOn(context).consumesAction(), "The second click did not unmark the stair");
        clientCopy.handleUpdateTag(stair.getUpdateTag());
        helper.assertTrue(!stair.getPersistentData().contains(LinedStairData.NO_BLUEPRINT_TAG)
                        && !clientCopy.getPersistentData().getBoolean(LinedStairData.NO_BLUEPRINT_TAG),
                "The stair exclusion stayed active after the second click");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void editorBlueprintCornersFollowProjectedAndRealStairs(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 2, 2));
        var stair = ModBlocks.LINED_STAIRS.get().defaultBlockState()
                .setValue(StairBlock.FACING, Direction.NORTH);
        var neighbor = stair.setValue(StairBlock.FACING, Direction.WEST);
        level.setBlockAndUpdate(pos.north(), Blocks.STRUCTURE_VOID.defaultBlockState());
        var guide = BlueprintEntity.place(level, pos.north(), neighbor, neighbor, "facing", "half");
        helper.assertTrue(BattlegroundRuinsEditor.getStairShape(level, pos, stair) == StairsShape.OUTER_LEFT,
                "A perpendicular front blueprint did not form an outer corner");

        guide.discard();
        helper.assertTrue(BattlegroundRuinsEditor.getStairShape(level, pos, stair) == StairsShape.STRAIGHT,
                "Deleting the neighboring guide did not straighten the stair");

        level.setBlockAndUpdate(pos.south(), neighbor.setValue(StairBlock.FACING, Direction.EAST));
        helper.assertTrue(BattlegroundRuinsEditor.getStairShape(level, pos, stair) == StairsShape.INNER_RIGHT,
                "A perpendicular real stair behind the guide did not form an inner corner");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void repairGuideRequiresTheActualLinedStairAndItsOrientation(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 1, 3));
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        BlockState projected = Blocks.SANDSTONE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.NORTH);
        BlockState required = ModBlocks.LINED_STAIRS.get().defaultBlockState()
                .setValue(StairBlock.FACING, Direction.NORTH);
        BlueprintEntity guide = BlueprintEntity.place(level, pos, projected, required, "facing", "half");
        helper.assertTrue(level.getBlockState(pos).isAir(), "A repair blueprint installed a real stair in the gap");
        for (BlockState wrong : List.of(projected, required.setValue(StairBlock.FACING, Direction.SOUTH),
                required.setValue(StairBlock.HALF, Half.TOP))) {
            level.setBlock(pos, wrong, 3);
            guide.tickCount = 10;
            guide.tick();
            helper.assertTrue(!guide.isRemoved(), "An ordinary or incorrectly oriented stair completed the repair");
        }
        // Neighbor updates may change stair shape, and channels may already contain water.
        // Only the requested orientation and half should matter for this repair guide.
        BlockState repaired = required.setValue(StairBlock.SHAPE, StairsShape.INNER_LEFT)
                .setValue(StairBlock.WATERLOGGED, true);
        level.setBlock(pos, repaired, 3);
        guide.tickCount = 10;
        guide.tick();
        helper.assertTrue(guide.isRemoved() && level.getBlockState(pos).is(required.getBlock()),
                "A correctly repaired lined stair did not remove only its hologram");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void arbitraryProjectedAndRequiredBlocksSurviveEntitySaving(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockState projected = Blocks.OAK_LOG.defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        BlockState required = Blocks.BIRCH_LOG.defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        BlueprintEntity original = new BlueprintEntity(ModEntities.BLUEPRINT.get(), level);
        original.setProjectedState(projected);
        original.setRequiredState(required, "axis");
        original.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        CompoundTag saved = new CompoundTag();
        helper.assertTrue(original.save(saved), "The registered blueprint entity could not save its type and data");
        Entity loaded = EntityType.create(saved, level).orElse(null);
        helper.assertTrue(loaded instanceof BlueprintEntity, "Saved blueprint data did not recreate its registered entity");
        BlueprintEntity restored = (BlueprintEntity) loaded;
        helper.assertTrue(restored.getProjectedState().equals(projected)
                        && restored.blockPosition().equals(pos) && restored.isCompletedBy(required)
                        && !restored.isCompletedBy(projected)
                        && !restored.isCompletedBy(required.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X)),
                "Saving lost a non-stair model, independent required block, position, or matched property");
        helper.assertTrue(restored.noPhysics && restored.isNoGravity() && !restored.isPickable(),
                "Loading a blueprint restored physical or selectable behavior");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void structurePlacementTransformsStairAndNonStairBlueprints(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockState projectedStair = Blocks.SANDSTONE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.EAST)
                .setValue(StairBlock.HALF, Half.TOP)
                .setValue(StairBlock.SHAPE, StairsShape.OUTER_LEFT);
        BlockState requiredStair = ModBlocks.LINED_STAIRS.get().defaultBlockState()
                .setValue(StairBlock.FACING, Direction.EAST)
                .setValue(StairBlock.HALF, Half.TOP)
                .setValue(StairBlock.SHAPE, StairsShape.OUTER_LEFT);
        BlockState projectedLog = Blocks.OAK_LOG.defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        BlockState requiredLog = Blocks.BIRCH_LOG.defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        Vec3 stairPos = new Vec3(1.5D, 1.0D, 1.5D);
        Vec3 logPos = new Vec3(3.5D, 1.0D, 1.5D);
        CompoundTag data = new CompoundTag();
        data.put("size", ints(5, 3, 5));
        ListTag palette = new ListTag();
        palette.add(NbtUtils.writeBlockState(Blocks.AIR.defaultBlockState()));
        data.put("palette", palette);
        data.put("blocks", new ListTag());
        ListTag entities = new ListTag();
        entities.add(templateEntity(helper, stairPos, projectedStair, requiredStair, "facing", "half", "shape"));
        entities.add(templateEntity(helper, logPos, projectedLog, requiredLog, "axis"));
        data.put("entities", entities);
        StructureTemplate template = new StructureTemplate();
        template.load(level.holderLookup(Registries.BLOCK), data);
        BlockPos origin = helper.absolutePos(new BlockPos(2, 1, 2));
        for (Mirror mirror : Mirror.values()) {
            for (Rotation rotation : Rotation.values()) {
                var settings = new StructurePlaceSettings().setMirror(mirror).setRotation(rotation)
                        .setRotationPivot(new BlockPos(2, 0, 2));
                helper.assertTrue(template.placeInWorld(level, origin, origin, settings, level.random, 2),
                        "The in-memory structure could not place its blueprint entities");
                checkPlacedGuide(helper, settings, origin, stairPos, projectedStair, requiredStair,
                        "stair " + mirror + "/" + rotation);
                checkPlacedGuide(helper, settings, origin, logPos, projectedLog, requiredLog,
                        "log " + mirror + "/" + rotation);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void shippedRuinsKeepChannelsWithoutOriginalRepairGuides(GameTestHelper helper) {
        var template = helper.getLevel().getStructureManager().getOrCreate(BattlegroundRuinsStructure.TEMPLATE);
        for (Tag entry : template.save(new CompoundTag()).getList("entities", Tag.TAG_COMPOUND)) {
            CompoundTag nbt = ((CompoundTag) entry).getCompound("nbt");
            helper.assertTrue(!nbt.contains("LegacyBlockState", Tag.TAG_COMPOUND),
                    "The battleground template still contains an original repair guide");
        }
        helper.assertTrue(!template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.SANDSTONE_STAIRS)
                        .isEmpty() && !template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(),
                        ModBlocks.LINED_STAIRS.get()).isEmpty(),
                "Removing the original guides altered the surviving stairs");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void loadingAnOldWorldRetiresOnlyItsOriginalGuides(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        var projected = Blocks.SANDSTONE_STAIRS.defaultBlockState();
        var required = ModBlocks.LINED_STAIRS.get().defaultBlockState();
        CompoundTag authored = templateEntity(helper, Vec3.atBottomCenterOf(pos), projected, required, "facing", "half")
                .getCompound("nbt");
        CompoundTag original = authored.copy();
        original.put("LegacyBlockState", NbtUtils.writeBlockState(required));
        BlueprintEntity oldGuide = (BlueprintEntity) EntityType.create(original, level).orElseThrow();
        BlueprintEntity newGuide = (BlueprintEntity) EntityType.create(authored, level).orElseThrow();
        oldGuide.tick();
        newGuide.tick();
        helper.assertTrue(oldGuide.isRemoved() && !newGuide.isRemoved(),
                "Loading the old guides removed an authored blueprint or kept an original one");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void restoredChannelsRequireEveryStairAndClearOpenings(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos reference = helper.absolutePos(new BlockPos(256, 0, 256));
        var plan = new BattlegroundJourneyData.Plan(reference.getX(), reference.getZ(),
                level.getMaxBuildHeight() - 64, Direction.EAST, true);
        BlockPos origin = plan.templateOrigin();
        var bounds = plan.structureBounds();
        var template = level.getStructureManager().getOrCreate(BattlegroundRuinsStructure.TEMPLATE);
        var settings = new StructurePlaceSettings().setRotation(plan.rotation());
        Map<BlockPos, BlockState> repairs = new HashMap<>();
        List<StructureTemplate.StructureBlockInfo> excluded = new ArrayList<>();
        for (var info : template.filterBlocks(origin, settings, ModBlocks.LINED_STAIRS.get())) {
            if (info.nbt() != null && info.nbt().getCompound("ForgeData").getBoolean(LinedStairData.NO_BLUEPRINT_TAG)) {
                excluded.add(info);
            } else {
                repairs.put(info.pos(), info.state());
            }
        }
        BlockPos existingStair = repairs.keySet().stream().findFirst().orElseThrow();
        var authoredGaps = new HashMap<BlockPos, BlockState>();
        for (Tag entry : template.save(new CompoundTag()).getList("entities", Tag.TAG_COMPOUND)) {
            var entity = (CompoundTag) entry;
            var nbt = entity.getCompound("nbt");
            if (!nbt.getString("id").equals(EndlessSands.MOD_ID + ":blueprint")) continue;
            var coords = entity.getList("blockPos", Tag.TAG_INT);
            var local = new BlockPos(coords.getInt(0), coords.getInt(1), coords.getInt(2));
            var pos = StructureTemplate.calculateRelativePosition(settings, local).offset(origin);
            var state = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), nbt.getCompound("RequiredState"));
            authoredGaps.put(pos, state.rotate(plan.rotation()));
        }
        BlockPos gap = authoredGaps.keySet().stream().findFirst().orElseThrow();
        BlockPos obstruction = template.filterBlocks(origin, settings, ModBlocks.MARKED_STRUCTURE_VOID.get())
                .stream().map(StructureTemplate.StructureBlockInfo::pos)
                .filter(pos -> !repairs.containsKey(pos) && !authoredGaps.containsKey(pos))
                .findFirst().orElseThrow();
        var excludedStair = excluded.get(0);
        var outlets = template.filterBlocks(origin, settings, Blocks.DISPENSER).stream()
                .map(dispenser -> dispenser.pos().relative(dispenser.state().getValue(DispenserBlock.FACING)))
                .toList();
        var outlet = outlets.stream().filter(pos -> !repairs.containsKey(pos) && !authoredGaps.containsKey(pos)).findFirst().orElseThrow();
        var wetStep = repairs.entrySet().stream()
                .filter(step -> !step.getKey().equals(existingStair) && !outlets.contains(step.getKey())
                        && step.getValue().getFluidState().isEmpty()).findFirst().orElseThrow();
        var wetSlabPos = template.filterBlocks(origin, settings, Blocks.SANDSTONE).stream()
                .map(StructureTemplate.StructureBlockInfo::pos).filter(pos -> !outlets.contains(pos)).findFirst().orElseThrow();
        var wetZenionite = template.filterBlocks(origin, settings, ModBlocks.ZENIONITE_STAIRS.get()).stream()
                .filter(stair -> !outlets.contains(stair.pos()) && (stair.nbt() == null
                        || !ZenioniteStairBlockEntity.getSavedFluid(stair.nbt(), Lane.LEFT).isSource()
                        && !ZenioniteStairBlockEntity.getSavedFluid(stair.nbt(), Lane.RIGHT).isSource()))
                .findFirst().orElseThrow();

        var source = level.getChunkSource();
        ChunkPos center = plan.startChunk();
        source.addRegionTicket(TicketType.FORCED, center, 4, center);
        Map<BlockPos, BlockState> originals = new HashMap<>();
        try {
            for (int x = bounds.minX() >> 4; x <= bounds.maxX() >> 4; x++) {
                for (int z = bounds.minZ() >> 4; z <= bounds.maxZ() >> 4; z++) {
                    level.getChunk(x, z);
                }
            }
            repairs.forEach((pos, state) -> {
                originals.put(pos, level.getBlockState(pos));
                level.setBlock(pos, state, 2);
            });
            authoredGaps.keySet().forEach(pos -> originals.putIfAbsent(pos, level.getBlockState(pos)));
            helper.assertTrue(!BattlegroundBlueprints.checkSite(level, plan).complete(),
                    "The authored blueprint gaps were skipped by the restoration check");
            authoredGaps.forEach((pos, state) -> level.setBlock(pos, state, 2));
            helper.assertTrue(BattlegroundBlueprints.checkSite(level, plan).complete(),
                    "Filling the authored gaps and default stair slots did not complete restoration");

            originals.put(obstruction, level.getBlockState(obstruction));
            level.setBlock(obstruction, Blocks.TORCH.defaultBlockState(), 2);
            helper.assertTrue(BattlegroundBlueprints.checkSite(level, plan).complete(),
                    "A torch in a marked opening prevented completing the repair");
            level.setBlock(obstruction, Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(gap, Blocks.STONE.defaultBlockState(), 2);
            var blocked = BattlegroundBlueprints.checkSite(level, plan);
            helper.assertTrue(!blocked.complete() && blocked.red().contains(obstruction)
                            && blocked.yellow().contains(gap),
                    "A destruction marker or a filled blueprint slot was not reported correctly");

            level.removeBlock(existingStair, false);
            level.setBlock(obstruction, Blocks.WATER.defaultBlockState(), 2);
            level.setBlock(gap, Blocks.DEAD_BUSH.defaultBlockState(), 2);
            var slab = Blocks.SANDSTONE_SLAB.defaultBlockState();
            var wetSlab = AncientWaterlogging.withAncientWater(slab);
            originals.putIfAbsent(wetSlabPos, level.getBlockState(wetSlabPos));
            originals.putIfAbsent(outlet, level.getBlockState(outlet));
            originals.putIfAbsent(wetZenionite.pos(), level.getBlockState(wetZenionite.pos()));
            level.setBlock(wetSlabPos, wetSlab, 2);
            level.setBlock(outlet, wetSlab, 2);
            level.setBlock(wetStep.getKey(), LinedStairBlock.withFluidState(wetStep.getValue(),
                    ModFluids.FLOWING_STAR_TOUCHED_LAVA.get().getFlowing(4, false)), 2);
            level.setBlock(wetZenionite.pos(), wetZenionite.state(), 2);
            var laneStair = (ZenioniteStairBlockEntity) level.getBlockEntity(wetZenionite.pos());
            laneStair.setFluid(Lane.LEFT, Fluids.WATER.getSource(false));
            laneStair.setFluid(Lane.RIGHT, ModFluids.STAR_TOUCHED_LAVA.get().getSource(false));
            // Excavation should include the highest valid build coordinate while respecting the footprint.
            int maxY = level.getMaxBuildHeight() - 1;
            var highBlock = new BlockPos(wetSlabPos.getX(), maxY, wetSlabPos.getZ());
            var highLiquid = new BlockPos(wetSlabPos.getX(), bounds.maxY() + 1, wetSlabPos.getZ());
            var outside = new BlockPos(bounds.maxX() + 1, maxY, wetSlabPos.getZ());
            for (var pos : List.of(highBlock, highLiquid, outside)) {
                originals.putIfAbsent(pos, level.getBlockState(pos));
            }
            level.setBlock(highBlock, Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(highLiquid, Blocks.WATER.defaultBlockState(), 2);
            level.setBlock(outside, Blocks.STONE.defaultBlockState(), 2);

            BattlegroundBlueprints.excavate(level, plan, false);
            helper.assertTrue(level.getBlockState(highBlock).isAir()
                            && level.getBlockState(highLiquid).isAir()
                            && level.getBlockState(outside).is(Blocks.STONE),
                    "Unbury did not clear the full column to max build height, or cleared outside the ruins");
            helper.assertTrue(level.getBlockState(obstruction).isAir()
                            && level.getBlockState(gap).isAir()
                            && !BattlegroundBlueprints.checkSite(level, plan).complete(),
                    "Unbury should clear water and non-solid obstructions while leaving repairs pending");
            helper.assertTrue(level.getBlockState(wetSlabPos) == slab, "Unbury did not drain the slab in place");
            helper.assertTrue(level.getBlockState(outlet) == wetSlab, "Unbury drained the source at a structure dispenser");
            helper.assertTrue(level.getBlockState(wetStep.getKey()) == wetStep.getValue(),
                    "Unbury should clear flowing star-touched lava without removing the repaired stair");
            helper.assertTrue(laneStair.getFluid(Lane.LEFT).isEmpty() && laneStair.getFluid(Lane.RIGHT).isEmpty()
                            && level.getBlockState(wetZenionite.pos()).is(ModBlocks.ZENIONITE_STAIRS.get()),
                    "Unbury did not drain both halves of the Zenionite stair in place");

            var excludedPos = excludedStair.pos();
            originals.put(excludedPos, level.getBlockState(excludedPos));
            level.setBlock(excludedPos, excludedStair.state(), 2);
            // Recreate unwanted liquid and obstructions so Restore must perform Unbury itself.
            var wall = Blocks.SANDSTONE_WALL.defaultBlockState();
            level.setBlock(wetSlabPos, AncientWaterlogging.withAncientWater(wall), 2);
            level.setBlock(obstruction, Blocks.WATER.defaultBlockState(), 2);
            level.setBlock(gap, Blocks.DEAD_BUSH.defaultBlockState(), 2);
            level.setBlock(wetStep.getKey(), LinedStairBlock.withFluidState(wetStep.getValue(),
                    ModFluids.FLOWING_STAR_TOUCHED_LAVA.get().getFlowing(4, false)), 2);
            laneStair.setFluid(Lane.LEFT, Fluids.WATER.getSource(false));
            laneStair.setFluid(Lane.RIGHT, ModFluids.STAR_TOUCHED_LAVA.get().getSource(false));

            level.setBlock(highBlock, AncientWaterlogging.withAncientWater(wall), 2);
            BattlegroundBlueprints.excavate(level, plan, true);
            helper.assertTrue(level.getBlockState(highBlock).isAir()
                            && level.getBlockState(outside).is(Blocks.STONE),
                    "Restore did not inherit Unbury's full-height clearance");
            helper.assertTrue(level.getBlockState(wetSlabPos).is(Blocks.SANDSTONE_WALL)
                            && level.getFluidState(wetSlabPos).isEmpty()
                            && level.getBlockState(obstruction).isAir()
                            && level.getBlockState(outlet) == wetSlab
                            && level.getBlockState(wetStep.getKey()) == wetStep.getValue()
                            && laneStair.getFluid(Lane.LEFT).isEmpty() && laneStair.getFluid(Lane.RIGHT).isEmpty(),
                    "Restore should perform all Unbury liquid and obstruction checks before completing repairs");
            helper.assertTrue(level.getBlockState(excludedPos).isAir()
                            && BattlegroundBlueprints.checkSite(level, plan).complete(),
                    "Restore did not rebuild the required slots and remove the Un-Blueprinted stair");
            helper.succeed();
        } finally {
            level.getEntitiesOfClass(BlueprintEntity.class, AABB.of(bounds)).forEach(BlueprintEntity::discard);
            originals.forEach((pos, state) -> level.setBlock(pos, state, 2));
            source.removeRegionTicket(TicketType.FORCED, center, 4, center);
        }
    }

    @GameTest(template = "empty")
    public static void editorStructurePacketPreservesFullBattlegroundRuinsSize(GameTestHelper helper) {
        String property = "endlesssands.battlegroundRuinsEditor";
        String previous = System.getProperty(property);
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            System.setProperty(property, "true");
            var size = helper.getLevel().getStructureManager().getOrCreate(BattlegroundRuinsStructure.TEMPLATE).getSize();
            new ServerboundSetStructureBlockPacket(BlockPos.ZERO,
                    StructureBlockEntity.UpdateType.SAVE_AREA, StructureMode.SAVE,
                    BattlegroundRuinsStructure.TEMPLATE.toString(), new BlockPos(2, 0, 0), size,
                    Mirror.NONE, Rotation.NONE, "", false, false, true, 1.0F, 0L).write(buffer);
            var received = new ServerboundSetStructureBlockPacket(buffer);
            helper.assertTrue(received.getSize().equals(size), "The editor truncated the Battleground Ruins save volume");
        } finally {
            buffer.release();
            if (previous == null) System.clearProperty(property);
            else System.setProperty(property, previous);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void markedVoidRemainsEditableButLeavesUnderlyingTerrain(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos marker = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos target = helper.absolutePos(new BlockPos(3, 2, 3));
        level.setBlock(marker, ModBlocks.MARKED_STRUCTURE_VOID.get().defaultBlockState(), 3);
        level.setBlock(marker.east(), Blocks.GOLD_BLOCK.defaultBlockState(), 3);
        helper.assertTrue(level.getBlockState(marker).getCollisionShape(level, marker).isEmpty(),
                "An authoring void obstructed movement");
        var template = new StructureTemplate();
        template.fillFromWorld(level, marker, new Vec3i(2, 1, 1), false, Blocks.STRUCTURE_VOID);

        level.setBlock(target, Blocks.STONE.defaultBlockState(), 3);
        template.placeInWorld(level, target, target, new StructurePlaceSettings(), level.random, 2);
        helper.assertTrue(level.getBlockState(target).is(Blocks.STONE)
                        && level.getBlockState(target.east()).is(Blocks.GOLD_BLOCK)
                        && !template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(),
                                ModBlocks.MARKED_STRUCTURE_VOID.get()).isEmpty(),
                "A saved destruction marker was lost or replaced the terrain on placement");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void hologramDoesNotActivatePressurePlatesOrTripwires(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 1, 3));
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
        BlueprintEntity guide = BlueprintEntity.place(level, pos, Blocks.SANDSTONE_STAIRS.defaultBlockState(),
                ModBlocks.LINED_STAIRS.get().defaultBlockState());
        helper.assertTrue(guide.isIgnoringBlockTriggers(), "The hologram did not ignore block triggers");
        for (var triggerBlock : List.of(Blocks.OAK_PRESSURE_PLATE, Blocks.TRIPWIRE)) {
            BlockState state = triggerBlock.defaultBlockState();
            level.setBlock(pos, state, 3);
            triggerBlock.entityInside(state, level, pos, guide);
            helper.assertTrue(!level.getBlockState(pos).getValue(BlockStateProperties.POWERED),
                    "A blueprint activated " + triggerBlock.getDescriptionId());
        }
        guide.discard();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void blueprintAllowsRaySelectionAndWaterToPassThroughItsGap(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 1, 3));
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(pos.east(), Blocks.STONE.defaultBlockState(), 3);
        BlueprintEntity guide = BlueprintEntity.place(level, pos, Blocks.SANDSTONE_STAIRS.defaultBlockState(),
                ModBlocks.LINED_STAIRS.get().defaultBlockState());
        var otherEntity = EntityType.PIG.create(level);
        helper.assertTrue(otherEntity != null && guide.noPhysics && guide.isNoGravity()
                        && !guide.isPickable() && !guide.isPushable() && !guide.canBeCollidedWith()
                        && !guide.canBeHitByProjectile() && !guide.canCollideWith(otherEntity)
                        && !otherEntity.canCollideWith(guide),
                "The hologram could obstruct movement or intercept a player's target");
        Vec3 rayStart = Vec3.atCenterOf(pos.west(2));
        Vec3 rayEnd = Vec3.atCenterOf(pos.east(2));
        var hit = level.clip(new ClipContext(rayStart, rayEnd, ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, otherEntity));
        helper.assertTrue(hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos.east()),
                "The repair guide prevented selecting a real block behind its empty gap");
        level.setBlock(pos.above(), Blocks.WATER.defaultBlockState(), 3);
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(level.getFluidState(pos).is(FluidTags.WATER) && !guide.isRemoved()
                            && guide.blockPosition().equals(pos),
                    "Water could not flow through the hologram, displaced it, or incorrectly completed its repair");
            guide.discard();
            helper.succeed();
        });
    }

    private static CompoundTag templateEntity(GameTestHelper helper, Vec3 pos, BlockState projected,
                                               BlockState required, String... properties) {
        BlueprintEntity guide = new BlueprintEntity(ModEntities.BLUEPRINT.get(), helper.getLevel());
        guide.setProjectedState(projected);
        guide.setRequiredState(required, properties);
        guide.setPos(pos.x, pos.y, pos.z);
        CompoundTag nbt = new CompoundTag();
        helper.assertTrue(guide.save(nbt), "The template's blueprint data could not be serialized");
        CompoundTag entry = new CompoundTag();
        entry.put("pos", doubles(pos.x, pos.y, pos.z));
        BlockPos blockPos = BlockPos.containing(pos);
        entry.put("blockPos", ints(blockPos.getX(), blockPos.getY(), blockPos.getZ()));
        entry.put("nbt", nbt);
        return entry;
    }

    private static void checkPlacedGuide(GameTestHelper helper, StructurePlaceSettings settings, BlockPos origin,
                                         Vec3 localPos, BlockState projected, BlockState required, String label) {
        Vec3 pos = StructureTemplate.transformedVec3d(settings, localPos).add(Vec3.atLowerCornerOf(origin));
        var guides = helper.getLevel().getEntities(ModEntities.BLUEPRINT.get(), new AABB(BlockPos.containing(pos))
                .inflate(0.01D), guide -> guide.position().distanceToSqr(pos) < 0.000001D);
        helper.assertTrue(guides.size() == 1, "Structure placement lost or duplicated the " + label + " blueprint");
        BlueprintEntity guide = guides.get(0);
        BlockState transformedProjection = projected.mirror(settings.getMirror()).rotate(settings.getRotation());
        BlockState transformedRequirement = required.mirror(settings.getMirror()).rotate(settings.getRotation());
        helper.assertTrue(guide.getProjectedState().equals(transformedProjection)
                        && guide.isCompletedBy(transformedRequirement),
                "Structure placement did not apply mirror then rotation to the " + label + " states");
        helper.assertTrue(!guide.isCompletedBy(transformedProjection),
                "The " + label + " model incorrectly replaced its independently required block");
        guide.discard();
    }

    private static ListTag ints(int... values) {
        ListTag list = new ListTag();
        for (int value : values) list.add(IntTag.valueOf(value));
        return list;
    }

    private static ListTag doubles(double... values) {
        ListTag list = new ListTag();
        for (double value : values) list.add(DoubleTag.valueOf(value));
        return list;
    }
}
