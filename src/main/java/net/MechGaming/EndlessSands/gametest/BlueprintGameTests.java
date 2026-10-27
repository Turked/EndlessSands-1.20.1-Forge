package net.MechGaming.EndlessSands.gametest;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.MechGaming.EndlessSands.block.entity.LinedStairBlockEntity;
import net.MechGaming.EndlessSands.entity.ModEntities;
import net.MechGaming.EndlessSands.entity.custom.BlueprintEntity;
import net.MechGaming.EndlessSands.worldgen.BattlegroundBlueprints;
import net.MechGaming.EndlessSands.worldgen.structure.BattlegroundRuinsStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@GameTestHolder(EndlessSands.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlueprintGameTests {
    private BlueprintGameTests() {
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
    public static void shippedRuinsHaveSixteenEmptyRepairSlotsAndKeepArchitecturalStairs(GameTestHelper helper) {
        var level = helper.getLevel();
        var template = level.getStructureManager().getOrCreate(BattlegroundRuinsStructure.TEMPLATE);
        var guides = shippedGuides(helper);
        helper.assertTrue(guides.size() == 16, "The battleground template did not contain its 16 modular repair guides");
        Set<BlockPos> air = new HashSet<>();
        template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.AIR)
                .forEach(info -> air.add(info.pos()));
        Set<BlockPos> repairSlots = new HashSet<>();
        for (CompoundTag entry : guides) {
            BlockPos pos = templatePos(entry);
            CompoundTag nbt = entry.getCompound("nbt");
            BlockState projected = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),
                    nbt.getCompound("BlockState"));
            BlockState required = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),
                    nbt.getCompound("RequiredState"));
            helper.assertTrue(repairSlots.add(pos) && air.contains(pos)
                            && pos.getY() == 8 && pos.getX() >= 79 && pos.getX() <= 86
                            && pos.getZ() >= 35 && pos.getZ() <= 38
                            && projected.is(Blocks.SANDSTONE_STAIRS)
                            && required.is(ModBlocks.LINED_STAIRS.get()),
                    "A repair guide lost its empty channel gap or its projected and required stair models");
            Set<String> properties = new HashSet<>();
            nbt.getList("MatchProperties", Tag.TAG_STRING).forEach(tag -> properties.add(tag.getAsString()));
            helper.assertTrue(properties.equals(Set.of("facing", "half"))
                            && nbt.contains("LegacyBlockState", Tag.TAG_COMPOUND)
                            && nbt.getString("LegacyOriginalStair").equals("minecraft:sandstone_stairs"),
                    "A shipped repair guide lost the generic property checks or old-save migration metadata");
        }
        helper.assertTrue(!template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.SANDSTONE_STAIRS)
                        .isEmpty() && !template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(),
                        ModBlocks.LINED_STAIRS.get()).isEmpty(),
                "Converting the damaged channel deleted architectural stairs or the intact liquid channels");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public static void olderRuinsGainGuidesOnceAndKeepPlayerBlocksAndLaterRepairs(GameTestHelper helper) {
        var level = helper.getLevel();
        var guides = shippedGuides(helper);
        helper.assertTrue(guides.size() >= 5, "The migration fixture needs five shipped guide positions");
        // A separate chunk avoids changing the migration marker of another test or journey fixture.
        ChunkPos fixtureChunk = new ChunkPos(85120 + (helper.absolutePos(BlockPos.ZERO).getX() >> 4),
                -85120 + (helper.absolutePos(BlockPos.ZERO).getZ() >> 4));
        Rotation rotation = Rotation.CLOCKWISE_90;
        BlockPos localMin = new BlockPos(guides.stream().map(BlueprintGameTests::templatePos)
                .mapToInt(BlockPos::getX).min().orElseThrow(),
                guides.stream().map(BlueprintGameTests::templatePos).mapToInt(BlockPos::getY).min().orElseThrow(),
                guides.stream().map(BlueprintGameTests::templatePos).mapToInt(BlockPos::getZ).min().orElseThrow());
        BlockPos anchor = new BlockPos(fixtureChunk.getMinBlockX() + 6, level.getMinBuildHeight() + 160,
                fixtureChunk.getMinBlockZ() + 2);
        BlockPos origin = anchor.subtract(StructureTemplate.transform(localMin, Mirror.NONE, rotation, BlockPos.ZERO));
        level.getChunkSource().addRegionTicket(TicketType.FORCED, fixtureChunk, 2, fixtureChunk);
        // Entity-ticking promotion requires every chunk in the surrounding 5x5 range
        // to reach FULL. Loading only the center leaves this distant fixture unpromoted.
        try {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    level.getChunk(fixtureChunk.x + dx, fixtureChunk.z + dz);
                }
            }
        } catch (RuntimeException | Error failure) {
            level.getChunkSource().removeRegionTicket(TicketType.FORCED, fixtureChunk, 2, fixtureChunk);
            throw failure;
        }
        // A full terrain chunk may still be waiting on its asynchronously loaded entities.
        // Remove the ticket just before the test deadline even if that readiness never arrives.
        helper.runAtTickTime(159, () -> level.getChunkSource()
                .removeRegionTicket(TicketType.FORCED, fixtureChunk, 2, fixtureChunk));
        helper.startSequence().thenWaitUntil(() -> {
            helper.assertTrue(level.isPositionEntityTicking(fixtureChunk.getWorldPosition()),
                    "The migration fixture's chunk entities have not loaded");
        }).thenExecute(() -> {
            Map<BlockPos, BlockState> originals = new HashMap<>();
            Map<BlockPos, CompoundTag> originalBlockEntities = new HashMap<>();
            Set<BlueprintEntity> created = new HashSet<>();
            try {
                helper.assertTrue(level.isPositionEntityTicking(fixtureChunk.getWorldPosition()),
                        "The migration fixture's chunk entities had not loaded");
                List<BlockPos> positions = guides.stream().map(BlueprintGameTests::templatePos)
                        .map(pos -> StructureTemplate.transform(pos, Mirror.NONE, rotation, BlockPos.ZERO).offset(origin))
                        .toList();
                for (int index = 0; index < positions.size(); index++) {
                    BlockPos pos = positions.get(index);
                    helper.assertTrue(new ChunkPos(pos).equals(fixtureChunk), "A migration fixture escaped its isolated chunk");
                    originals.put(pos, level.getBlockState(pos));
                    var blockEntity = level.getBlockEntity(pos);
                    if (blockEntity != null) originalBlockEntities.put(pos, blockEntity.saveWithFullMetadata());
                    CompoundTag nbt = guides.get(index).getCompound("nbt");
                    BlockState legacy = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),
                            nbt.getCompound("LegacyBlockState")).rotate(rotation);
                    level.setBlock(pos, legacy, 2);
                    helper.assertTrue(level.getBlockEntity(pos) instanceof LinedStairBlockEntity,
                            "The old placeholder fixture did not create its lined-stair data");
                    ((LinedStairBlockEntity) level.getBlockEntity(pos)).setOriginalStairId(
                            ResourceLocation.parse(nbt.getString("LegacyOriginalStair")));
                }
                CompoundTag legacyNbt = guides.get(0).getCompound("nbt");
                BlockState required = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),
                        legacyNbt.getCompound("RequiredState")).rotate(rotation);
                BlockPos legacyPos = positions.get(0);

                BlockPos playerStairPos = positions.get(1);
                BlockState playerStair = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),
                        guides.get(1).getCompound("nbt").getCompound("LegacyBlockState")).rotate(rotation);
                level.setBlock(playerStairPos, playerStair, 2);
                ((LinedStairBlockEntity) level.getBlockEntity(playerStairPos)).setOriginalStairId(
                        ResourceLocation.fromNamespaceAndPath("minecraft", "red_sandstone_stairs"));
                BlockPos ordinaryStairPos = positions.get(2);
                level.setBlock(ordinaryStairPos, Blocks.SANDSTONE_STAIRS.defaultBlockState(), 2);
                BlockPos ordinaryBlockPos = positions.get(3);
                level.setBlock(ordinaryBlockPos, Blocks.GOLD_BLOCK.defaultBlockState(), 2);
                BlockPos existingPos = positions.get(4);
                level.setBlock(existingPos, Blocks.AIR.defaultBlockState(), 2);
                CompoundTag existingNbt = guides.get(4).getCompound("nbt");
                BlueprintEntity existing = BlueprintEntity.place(level, existingPos,
                        NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),
                                existingNbt.getCompound("BlockState")).rotate(rotation),
                        NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),
                                existingNbt.getCompound("RequiredState")).rotate(rotation), "facing", "half");
                created.add(existing);
                BattlegroundBlueprints.upgradeChunk(level, origin, rotation, fixtureChunk);
                // Removing one neighboring placeholder changes another stair's inner/outer
                // shape. Stable material, facing and half must still recognize every old slot.
                for (int index = 0; index < positions.size(); index++) {
                    if (index >= 1 && index <= 4) continue;
                    BlockPos pos = positions.get(index);
                    var migrated = level.getEntitiesOfClass(BlueprintEntity.class, new AABB(pos),
                            entity -> entity.blockPosition().equals(pos));
                    created.addAll(migrated);
                    BlockState rotatedRequirement = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),
                            guides.get(index).getCompound("nbt").getCompound("RequiredState")).rotate(rotation);
                    helper.assertTrue(level.getBlockState(pos).isAir() && migrated.size() == 1
                                    && migrated.get(0).isCompletedBy(rotatedRequirement),
                            "Neighbor shape updates left an old solid placeholder or incorrectly rotated its guide at " + pos);
                }
                var converted = level.getEntitiesOfClass(BlueprintEntity.class, new AABB(legacyPos),
                        entity -> entity.blockPosition().equals(legacyPos));
                created.addAll(converted);
                helper.assertTrue(level.getBlockState(legacyPos).isAir() && converted.size() == 1
                                && converted.get(0).isCompletedBy(required),
                        "The old solid placeholder did not become one correctly rotated repair guide");
                var existingGuides = level.getEntitiesOfClass(BlueprintEntity.class, new AABB(existingPos),
                        entity -> entity.blockPosition().equals(existingPos));
                helper.assertTrue(existingGuides.size() == 1 && existingGuides.get(0) == existing,
                        "Migration duplicated a guide already shipped with the new structure");
                helper.assertTrue(level.getBlockState(playerStairPos).is(ModBlocks.LINED_STAIRS.get())
                                && level.getBlockEntity(playerStairPos) instanceof LinedStairBlockEntity stairs
                                && stairs.getOriginalStairId().getPath().equals("red_sandstone_stairs")
                                && level.getBlockState(ordinaryStairPos).is(Blocks.SANDSTONE_STAIRS)
                                && level.getBlockState(ordinaryBlockPos).is(Blocks.GOLD_BLOCK),
                        "Upgrading old ruins removed unrelated player blocks or differently skinned lined stairs");
                level.setBlock(legacyPos, required, 2);
                converted.get(0).tickCount = 10;
                converted.get(0).tick();
                helper.assertTrue(converted.get(0).isRemoved(), "Completing the migrated repair did not dismiss its guide");
                BattlegroundBlueprints.upgradeChunk(level, origin, rotation, fixtureChunk);
                helper.assertTrue(level.getBlockState(legacyPos).is(ModBlocks.LINED_STAIRS.get())
                                && level.getEntitiesOfClass(BlueprintEntity.class, new AABB(legacyPos),
                                entity -> entity.blockPosition().equals(legacyPos)).isEmpty(),
                        "A later visit converted the player's repaired channel into a new gap");
                helper.succeed();
            } finally {
                for (BlockPos pos : originals.keySet()) {
                    created.addAll(level.getEntitiesOfClass(BlueprintEntity.class, new AABB(pos),
                            entity -> entity.blockPosition().equals(pos)));
                }
                created.forEach(BlueprintEntity::discard);
                originals.forEach((pos, state) -> level.setBlock(pos, state, 2));
                originalBlockEntities.forEach((pos, nbt) -> {
                    var blockEntity = level.getBlockEntity(pos);
                    if (blockEntity != null) blockEntity.load(nbt);
                });
                level.getChunkSource().removeRegionTicket(TicketType.FORCED, fixtureChunk, 2, fixtureChunk);
            }
        });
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

    private static List<CompoundTag> shippedGuides(GameTestHelper helper) {
        var template = helper.getLevel().getStructureManager().getOrCreate(BattlegroundRuinsStructure.TEMPLATE);
        List<CompoundTag> guides = new ArrayList<>();
        for (Tag tag : template.save(new CompoundTag()).getList("entities", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) tag;
            if (entry.getCompound("nbt").getString("id").equals(EndlessSands.MOD_ID + ":blueprint")) {
                guides.add(entry);
            }
        }
        return guides;
    }

    private static BlockPos templatePos(CompoundTag entry) {
        ListTag coordinates = entry.getList("blockPos", Tag.TAG_INT);
        return new BlockPos(coordinates.getInt(0), coordinates.getInt(1), coordinates.getInt(2));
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
