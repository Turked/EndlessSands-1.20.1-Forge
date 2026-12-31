package net.MechGaming.EndlessSands.worldgen;

import com.mojang.logging.LogUtils;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.entity.custom.BlueprintEntity;
import net.MechGaming.EndlessSands.mixin.StairShapeInvoker;
import net.MechGaming.EndlessSands.worldgen.structure.BattlegroundRuinsStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.block.state.properties.StructureMode;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.BitSet;

@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID)
public final class BattlegroundRuinsEditor {
    public static final String WORLD = "Battleground Ruins Editor";
    private static final BlockPos ORIGIN = new BlockPos(0, 80, 0);
    private static final BlockPos CONTROL = ORIGIN.west(2);
    private static final int EDIT_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private BattlegroundRuinsEditor() { }

    public static boolean isEnabled() {
        return Boolean.getBoolean("endlesssands.battlegroundRuinsEditor");
    }

    public static boolean isEditorWorld(MinecraftServer server) {
        return isEnabled() && server != null && WORLD.equals(server.getWorldData().getLevelName());
    }

    public static StairsShape getStairShape(ServerLevel level, BlockPos pos, BlockState stair) {
        return StairShapeInvoker.endlessSands$getStairsShape(stair, new ProjectedNeighbors(level), pos);
    }

    private record ProjectedNeighbors(ServerLevel level) implements BlockGetter {
        @Override
        public BlockState getBlockState(BlockPos pos) {
            if (!level.hasChunkAt(pos)) return Blocks.AIR.defaultBlockState();
            var state = level.getBlockState(pos);
            if (!state.isAir() && !state.is(Blocks.STRUCTURE_VOID)) return state;

            for (var guide : level.getEntitiesOfClass(BlueprintEntity.class, new AABB(pos))) {
                if (guide.blockPosition().equals(pos) && StairBlock.isStairs(guide.getProjectedState())) {
                    return guide.getProjectedState();
                }
            }
            return state;
        }

        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return level.getBlockEntity(pos);
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return level.getFluidState(pos);
        }

        @Override
        public int getHeight() {
            return level.getHeight();
        }

        @Override
        public int getMinBuildHeight() {
            return level.getMinBuildHeight();
        }
    }

    @SubscribeEvent
    public static void seedEditor(ServerStartedEvent event) {
        if (!isEditorWorld(event.getServer())) return;
        ServerLevel level = event.getServer().overworld();
        var data = level.getDataStorage().computeIfAbsent(EditorData::load, EditorData::new, "endlesssands_battleground_ruins_editor");
        if (data.initialized) return;

        var template = level.getStructureManager().get(BattlegroundRuinsStructure.TEMPLATE).orElseThrow();
        Vec3i size = template.getSize();
        var saved = template.save(new CompoundTag());
        BitSet included = new BitSet(size.getX() * size.getY() * size.getZ());
        for (Tag entry : saved.getList("blocks", Tag.TAG_COMPOUND)) {
            var pos = ((CompoundTag) entry).getList("pos", Tag.TAG_INT);
            included.set(index(pos.getInt(0), pos.getInt(1), pos.getInt(2), size));
        }

        // The vanilla save format omits structure voids. Restore those omitted cells for editing.
        for (BlockPos local : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(size).offset(-1, -1, -1))) {
            if (!included.get(index(local.getX(), local.getY(), local.getZ(), size))) {
                level.setBlock(ORIGIN.offset(local), Blocks.STRUCTURE_VOID.defaultBlockState(), EDIT_FLAGS);
            }
        }
        var settings = new StructurePlaceSettings().setKnownShape(true).setKeepLiquids(false);
        if (!template.placeInWorld(level, ORIGIN, ORIGIN, settings, level.random, EDIT_FLAGS)) {
            throw new IllegalStateException("Could not load the Battleground Ruins into its editor world");
        }

        for (BlockPos pos : BlockPos.betweenClosed(CONTROL.offset(-2, -1, -1), CONTROL.offset(0, -1, 1))) {
            level.setBlock(pos, Blocks.SMOOTH_STONE.defaultBlockState(), EDIT_FLAGS);
        }
        level.setBlock(CONTROL, Blocks.STRUCTURE_BLOCK.defaultBlockState(), EDIT_FLAGS);
        if (level.getBlockEntity(CONTROL) instanceof StructureBlockEntity control) {
            control.setMode(StructureMode.SAVE);
            control.setStructureName(BattlegroundRuinsStructure.TEMPLATE);
            control.setStructurePos(ORIGIN.subtract(CONTROL));
            control.setStructureSize(size);
            control.setIgnoreEntities(false);
            control.setShowAir(false);
            control.setChanged();
        }
        level.setDefaultSpawnPos(CONTROL.west(), -90.0F);
        level.setDayTime(6_000);
        level.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(0, event.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, event.getServer());
        level.getGameRules().getRule(GameRules.RULE_RANDOMTICKING).set(0, event.getServer());
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, event.getServer());
        data.initialized = true;
        data.setDirty();
    }

    private static int index(int x, int y, int z, Vec3i size) {
        return (y * size.getZ() + z) * size.getX() + x;
    }

    public static boolean export(ServerLevel level) {
        String export = System.getProperty("endlesssands.battlegroundRuinsExport");
        if (export == null) return true;
        Path target = Path.of(export);
        Path saved = level.getStructureManager().getPathToGeneratedStructure(BattlegroundRuinsStructure.TEMPLATE, ".nbt");
        try {
            Path backup = saved.resolveSibling("battleground_ruins.before-editor.nbt");
            if (Files.exists(target) && !Files.exists(backup)) Files.copy(target, backup);
            Path staged = Files.createTempFile(target.getParent(), "battleground-ruins-", ".nbt.tmp");
            try {
                Files.copy(saved, staged, StandardCopyOption.REPLACE_EXISTING);
                try {
                    Files.move(staged, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException unsupported) {
                    Files.move(staged, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(staged);
            }
            return true;
        } catch (IOException exception) {
            LogUtils.getLogger().error("Could not export the Battleground Ruins from {} to {}", saved, target, exception);
            return false;
        }
    }

    private static final class EditorData extends SavedData {
        private boolean initialized;

        private static EditorData load(CompoundTag tag) {
            var data = new EditorData();
            data.initialized = tag.getBoolean("Initialized");
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            tag.putBoolean("Initialized", initialized);
            return tag;
        }
    }
}
