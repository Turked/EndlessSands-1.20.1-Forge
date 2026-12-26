package net.MechGaming.EndlessSands.worldgen.structure;

import com.mojang.serialization.Codec;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.MechGaming.EndlessSands.block.custom.ZenioniteBeaconBlock;
import net.MechGaming.EndlessSands.block.entity.ZenioniteBeaconBlockEntity;
import net.MechGaming.EndlessSands.fluid.BattlegroundLiquidEvaporation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.Optional;
import java.util.List;

/** The command-placeable template also used by the guaranteed desert journey. */
public final class BattlegroundRuinsStructure extends Structure {
    public static final Codec<BattlegroundRuinsStructure> CODEC =
            Structure.simpleCodec(BattlegroundRuinsStructure::new);
    public static final ResourceLocation TEMPLATE = ResourceLocation.fromNamespaceAndPath(
            "endless_sands", "battleground_ruins");
    public static final BlockPos PORTAL_CENTER = new BlockPos(46, 5, 43);

    public BattlegroundRuinsStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int centerX = context.chunkPos().getMiddleBlockX();
        int centerZ = context.chunkPos().getMiddleBlockZ();
        StructureTemplate template = context.structureTemplateManager().getOrCreate(TEMPLATE);
        Vec3i size = template.getSize();
        int floorY = buriedFloor(context.chunkGenerator(), context.heightAccessor(), context.randomState(),
                centerX, centerZ, size.getX() / 2, size.getZ() / 2);
        BlockPos templatePos = new BlockPos(centerX - size.getX() / 2,
                floorY - 5, centerZ - size.getZ() / 2);

        return Optional.of(new GenerationStub(templatePos, builder -> builder.addPiece(
                new Piece(context.structureTemplateManager(), templatePos, Rotation.NONE))));
    }

    /** Sink the courtyard two blocks below the lowest sampled ground, including every edge. */
    public static int buriedFloor(ChunkGenerator generator, LevelHeightAccessor height,
                                  RandomState random, int centerX, int centerZ, int halfX, int halfZ) {
        int lowest = height.getMaxBuildHeight();
        for (int x = -2; x <= 2; ++x) {
            for (int z = -2; z <= 2; ++z) {
                lowest = Math.min(lowest, generator.getBaseHeight(centerX + x * halfX / 2,
                        centerZ + z * halfZ / 2, Heightmap.Types.OCEAN_FLOOR_WG, height, random));
            }
        }
        // Heightmaps return the first air block. The template floor is local Y=5.
        return Math.max(height.getMinBuildHeight() + 5, Math.min(height.getMaxBuildHeight() - 43, lowest - 3));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.BATTLEGROUND_RUINS_TYPE.get();
    }

    public static final class Piece extends TemplateStructurePiece {
        private static final String ROTATION_TAG = "JourneyRotation";
        private static final String NATURAL_PLACEMENT_TAG = "JourneyPlacement";
        private static final BlockIgnoreProcessor PHARAOH_BEACONS = new BlockIgnoreProcessor(List.of()) {
            @Override
            public StructureTemplate.StructureBlockInfo processBlock(LevelReader level, BlockPos origin,
                    BlockPos pivot, StructureTemplate.StructureBlockInfo original,
                    StructureTemplate.StructureBlockInfo placed, StructurePlaceSettings settings) {
                if (placed.state().is(ModBlocks.ZENIONITE_BEACON.get()) && placed.nbt() != null
                        && placed.nbt().getBoolean(ZenioniteBeaconBlockEntity.PHARAOH_GATE_LINK_TAG)) {
                    var facing = ZenioniteBeaconBlock.chainDirectionToward(original.pos(), PORTAL_CENTER);
                    var state = placed.state().setValue(ZenioniteBeaconBlock.CHAIN_FACING, facing);
                    return new StructureTemplate.StructureBlockInfo(placed.pos(), state, placed.nbt());
                }
                return placed;
            }
        };
        // These settings are rebuilt by the piece constructors, never serialized as a processor list.
        private static final BlockIgnoreProcessor BURIED_TERRAIN = new BlockIgnoreProcessor(List.of(Blocks.STRUCTURE_BLOCK)) {
            @Override
            public StructureTemplate.StructureBlockInfo processBlock(LevelReader level, BlockPos origin,
                    BlockPos pivot, StructureTemplate.StructureBlockInfo original,
                    StructureTemplate.StructureBlockInfo placed, StructurePlaceSettings settings) {
                BlockPos local = original.pos();
                boolean ritualCourtyard = local.getX() >= 40 && local.getX() <= 52
                        && local.getZ() >= 37 && local.getZ() <= 49;
                // Leave a small accessible courtyard for the portal and egg. Dunes elsewhere remain intact.
                if (original.state().isAir() && !ritualCourtyard) return null;
                return super.processBlock(level, origin, pivot, original, placed, settings);
            }
        };
        private final boolean naturalPlacement;
        private final List<BlockPos> towerBases;

        public Piece(StructureTemplateManager manager, BlockPos templatePos) {
            this(manager, templatePos, Rotation.NONE, false);
        }

        public Piece(StructureTemplateManager manager, BlockPos templatePos, Rotation rotation) {
            this(manager, templatePos, rotation, true);
        }

        private Piece(StructureTemplateManager manager, BlockPos templatePos, Rotation rotation,
                      boolean naturalPlacement) {
            super(ModStructurePieces.BATTLEGROUND_RUINS.get(), 0, manager, TEMPLATE,
                    TEMPLATE.toString(), placementSettings(rotation, naturalPlacement), templatePos);
            this.naturalPlacement = naturalPlacement;
            this.towerBases = findTowerBases();
        }

        public Piece(StructureTemplateManager manager, CompoundTag tag) {
            super(ModStructurePieces.BATTLEGROUND_RUINS.get(), tag, manager,
                    ignored -> placementSettings(readRotation(tag), tag.getBoolean(NATURAL_PLACEMENT_TAG)));
            this.naturalPlacement = tag.getBoolean(NATURAL_PLACEMENT_TAG);
            this.towerBases = findTowerBases();
        }

        private List<BlockPos> findTowerBases() {
            Vec3i size = template.getSize();
            if (size.getX() < 1 || size.getZ() < 1) return List.of();
            var bottom = new StructurePlaceSettings().setBoundingBox(
                    new BoundingBox(0, 0, 0, size.getX() - 1, 0, size.getZ() - 1));
            return template.filterBlocks(BlockPos.ZERO, bottom, Blocks.OBSIDIAN)
                    .stream().map(StructureTemplate.StructureBlockInfo::pos).toList();
        }

        private static Rotation readRotation(CompoundTag tag) {
            if (tag.contains(ROTATION_TAG)) {
                try {
                    return Rotation.valueOf(tag.getString(ROTATION_TAG));
                } catch (IllegalArgumentException ignored) {
                }
            }
            return Rotation.NONE;
        }

        private static StructurePlaceSettings placementSettings(Rotation rotation, boolean naturalPlacement) {
            return new StructurePlaceSettings()
                    .setMirror(Mirror.NONE)
                    .setRotation(rotation)
                    .setIgnoreEntities(false)
                    // Keep dunes and hills between the ruins instead of excavating a rectangular pit.
                    .addProcessor(naturalPlacement ? BURIED_TERRAIN
                            : BlockIgnoreProcessor.STRUCTURE_BLOCK)
                    .addProcessor(PHARAOH_BEACONS);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putString(ROTATION_TAG, this.placeSettings.getRotation().name());
            tag.putBoolean(NATURAL_PLACEMENT_TAG, naturalPlacement);
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                                RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pivot) {
            super.postProcess(level, structureManager, generator, random, box, chunkPos, pivot);
            extendTowersToBedrock(level, box);
            if (!naturalPlacement) {
                if (level instanceof ServerLevel server) {
                    BlockPos center = StructureTemplate.calculateRelativePosition(placeSettings, PORTAL_CENTER)
                            .offset(templatePosition);
                    if (box.isInside(center)) BattlegroundLiquidEvaporation.rememberCommandPortal(server, center);
                }
                return;
            }
            for (StructureTemplate.StructureBlockInfo beacon : template.filterBlocks(
                    templatePosition, placeSettings, ModBlocks.ZENIONITE_BEACON.get())) {
                if (!box.isInside(beacon.pos())) {
                    continue;
                }
                BlockEntity blockEntity = level.getBlockEntity(beacon.pos());
                if (blockEntity != null) {
                    // Saved build-world coordinates and author ownership must not leak
                    // into a generated ruin. Its completed Pharaoh gate is intentional.
                    CompoundTag data = blockEntity.saveWithoutMetadata();
                    data.remove("Owner");
                    data.remove("CustomBeamTarget");
                    data.remove("BeamTargetX");
                    data.remove("BeamTargetY");
                    data.remove("BeamTargetZ");
                    blockEntity.load(data);
                    blockEntity.setChanged();
                }
            }
        }

        private void extendTowersToBedrock(WorldGenLevel level, BoundingBox box) {
            int bottom = Math.max(box.minY(), level.getMinBuildHeight());
            int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
            var obsidian = Blocks.OBSIDIAN.defaultBlockState();
            var column = new BlockPos.MutableBlockPos();
            for (BlockPos local : towerBases) {
                BlockPos base = StructureTemplate.calculateRelativePosition(placeSettings, local)
                        .offset(templatePosition);
                if (!box.isInside(base)) continue;

                for (int y = base.getY() - 1; y >= bottom; y--) {
                    column.set(base.getX(), y, base.getZ());
                    var state = level.getBlockState(column);
                    if (state.is(Blocks.BEDROCK)) break;
                    if (!state.is(Blocks.OBSIDIAN)) level.setBlock(column, obsidian, flags);
                }
            }
        }

        @Override
        protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level,
                                        RandomSource random, BoundingBox box) {
        }
    }
}
