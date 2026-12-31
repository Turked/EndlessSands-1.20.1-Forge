package net.MechGaming.EndlessSands.gametest;

import com.mojang.authlib.GameProfile;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.MechGaming.EndlessSands.block.custom.CursedSandLayerBlock;
import net.MechGaming.EndlessSands.block.entity.LinedStairBlockEntity;
import net.MechGaming.EndlessSands.item.ModItems;
import net.MechGaming.EndlessSands.weather.BattlegroundStormTerrain;
import net.MechGaming.EndlessSands.weather.CursedSandstorms;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Set;
import java.util.UUID;

@GameTestHolder(EndlessSands.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CursedSandstormGameTests {
    private CursedSandstormGameTests() { }

    @GameTest(template = "empty")
    public static void droppedPocketSandExpiresAfterThirtySeconds(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 2, 2));
        var sand = new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(),
                new ItemStack(ModItems.CURSED_POCKET_SAND.get()));
        var normal = new ItemEntity(level, pos.getX() + 2, pos.getY(), pos.getZ(), new ItemStack(Items.SAND));
        helper.assertTrue(sand.lifespan == 600 && normal.lifespan == 6000,
                "Dropped pocket sand should expire in 30 seconds while ordinary sand lasts five minutes");

        // Recreate an older saved drop just before its new expiration time.
        var saved = sand.saveWithoutId(new CompoundTag());
        saved.putInt("Lifespan", 6000);
        saved.putShort("Age", (short) 598);
        sand.load(saved);
        sand.setNoGravity(true);
        level.addFreshEntity(sand);
        helper.assertTrue(sand.lifespan == 600, "An old saved drop kept its former lifetime");
        sand.tick();
        helper.assertTrue(!sand.isRemoved() && sand.getAge() == 599, "Pocket sand expired too early");
        sand.tick();
        helper.assertTrue(sand.isRemoved(), "Pocket sand did not expire at 600 ticks");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void sandstormRemembersItsBarrierUntilTheLastTransfer(GameTestHelper helper) {
        var storms = new CursedSandstorms();
        var portal = new BlockPos(12, 60, 20);
        var first = UUID.randomUUID();
        var last = UUID.randomUUID();
        storms.startEncounter(portal, BoundingBox.fromCorners(portal.offset(-2, -1, -3), portal.offset(2, 5, 3)),
                Set.of(first, last));
        helper.assertTrue(storms.isActiveAt(10, 17), "The edge of the battleground should be in the storm");
        helper.assertTrue(!storms.isActiveAt(9, 17), "The storm should stay within the battleground");
        helper.assertTrue(storms.recordArrival(first), "The first arrival was not recorded");
        storms = CursedSandstorms.load(storms.save(new CompoundTag()));
        helper.assertTrue(!storms.recordArrival(UUID.randomUUID()), "A nonparticipant released the barrier");
        helper.assertTrue(storms.isActiveAt(12, 20) && storms.enclosure(last) != null && storms.activeBarriers().size() == 1,
                "The barrier must persist after a reload while a player still awaits transfer");
        helper.assertTrue(storms.recordArrival(last), "The last transfer was not recorded");
        helper.assertTrue(!storms.isActiveAt(12, 20) && storms.activeBarriers().isEmpty(),
                "The last transfer must clear both the storm and the barrier");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void cursedSandDepositsOneLayerAtATime(GameTestHelper helper) {
        var floor = new BlockPos(2, 1, 2);
        var deposit = floor.above();
        var level = helper.getLevel();
        var worldPos = helper.absolutePos(deposit);
        helper.setBlock(floor, Blocks.STONE);
        helper.setBlock(deposit, Blocks.AIR);
        for (int layers = 1; layers < 4; layers++) {
            helper.assertTrue(CursedSandLayerBlock.depositLayer(level, worldPos), "The layer could not accumulate");
            helper.assertBlockPresent(ModBlocks.CURSED_SAND_LAYER.get(), deposit);
            helper.assertTrue(level.getBlockState(worldPos).getValue(CursedSandLayerBlock.LAYERS) == layers,
                    "The storm must add one layer per deposit");
        }
        helper.assertTrue(CursedSandLayerBlock.depositLayer(level, worldPos), "The last layer could not accumulate");
        helper.assertBlockPresent(ModBlocks.CURSED_SAND.get(), deposit);
        helper.assertTrue(!CursedSandLayerBlock.depositLayer(level, worldPos), "Existing full blocks should stay in place");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stormBlocksElytraUntilThePlayerLeavesItsBounds(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "storm_glider"));
        var stormCenter = helper.absolutePos(new BlockPos(2, 2, 2));
        var storms = CursedSandstorms.get(level);
        storms.startEncounter(stormCenter, BoundingBox.fromCorners(stormCenter, stormCenter), Set.of(player.getUUID()));
        try {
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
            player.setPos(stormCenter.getX() + 0.5, stormCenter.getY(), stormCenter.getZ() + 0.5);
            player.setOnGround(false);
            helper.assertTrue(!player.tryToStartFallFlying(), "The storm let the player open their Elytra");
            player.setPos(stormCenter.getX() + 1.5, stormCenter.getY(), stormCenter.getZ() + 0.5);
            helper.assertTrue(player.tryToStartFallFlying(), "The storm prevented gliding outside its bounds");
        } finally {
            storms.resetEncounter(level, stormCenter);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void battlegroundStormDropsFourLayersAndCorruptsTheRuinsOverTime(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos portal = helper.absolutePos(new BlockPos(2, 2, 2));
        var site = BoundingBox.fromCorners(portal.offset(-1, -1, -1), portal.offset(1, 1, 1));
        var storms = new CursedSandstorms();
        var survivor = UUID.randomUUID();
        var base = portal.below();
        var far = portal.offset(1, 1, 1);
        var stairPos = portal.east();
        var linedPos = portal.west();
        level.setBlockAndUpdate(base, Blocks.SANDSTONE.defaultBlockState());
        level.setBlockAndUpdate(far, Blocks.SEA_LANTERN.defaultBlockState());
        var stair = Blocks.RED_SANDSTONE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.SHAPE, StairsShape.INNER_LEFT);
        level.setBlock(stairPos, stair, 18);
        var lined = ModBlocks.LINED_STAIRS.get().defaultBlockState().setValue(StairBlock.WATERLOGGED, true);
        level.setBlock(linedPos, lined, 18);
        storms.startEncounter(portal, site, Set.of(survivor));
        storms.tickBattlegrounds(level);

        var falling = level.getEntitiesOfClass(FallingBlockEntity.class,
                new AABB(portal.offset(-4, 8, -4), portal.offset(5, 12, 5)));
        helper.assertTrue(falling.size() == 9 * 9 * 4 && falling.stream().allMatch(entity ->
                        entity.getBlockState().is(ModBlocks.CURSED_SAND.get()) && !entity.dropItem),
                "The ritual did not release a four-layer square of cursed sand");
        falling.forEach(FallingBlockEntity::discard);
        helper.assertTrue(level.getBlockState(base).is(ModBlocks.CURSED_SAPROLITE.get())
                        && level.getBlockState(far).is(Blocks.SEA_LANTERN),
                "Corruption should start at the portal base before reaching the upper ruins");
        storms = CursedSandstorms.load(storms.save(new CompoundTag()));
        for (int i = 1; i <= 8; i++) storms.tickBattlegrounds(level);
        var converted = level.getBlockState(stairPos);
        helper.assertTrue(converted.is(ModBlocks.CURSED_COBBLED_SAPROLITE_STAIRS.get())
                        && converted.getValue(StairBlock.FACING) == Direction.EAST
                        && converted.getValue(StairBlock.SHAPE) == StairsShape.INNER_LEFT,
                "The wave changed the orientation or shape of the converted stair");
        helper.assertTrue(level.getBlockState(linedPos).equals(lined)
                        && level.getBlockEntity(linedPos) instanceof LinedStairBlockEntity linedStair
                        && linedStair.getOriginalStairId().equals(ModBlocks.CURSED_COBBLED_SAPROLITE_STAIRS.getId()),
                "The lined stair did not preserve its fluid while changing material");
        helper.assertTrue(level.getBlockState(far).isAir(), "The corruption wave did not break the sea lantern");
        for (int i = 9; i < CursedSandstorms.SUFFOCATION_TICK - 1; i++) storms.tickBattlegrounds(level);
        helper.assertTrue(!storms.shouldSuffocate(survivor), "The ritual timed out before three minutes");
        storms.tickBattlegrounds(level);
        helper.assertTrue(CursedSandstorms.load(storms.save(new CompoundTag())).shouldSuffocate(survivor),
                "Suffocation was not due at three minutes after reloading the encounter");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void quicksandHasAStableThreeBlockDepthAndStaysInsideTheRuins(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos feet = helper.absolutePos(new BlockPos(2, 5, 2));
        var site = BoundingBox.fromCorners(feet.offset(0, -4, 0), feet.offset(2, 1, 2));
        var sand = ModBlocks.CURSED_SAND.get().defaultBlockState();
        for (int i = 1; i <= 4; i++) level.setBlock(feet.below(i), sand, 18);
        level.setBlock(feet.below().west(), sand, 18);
        BattlegroundStormTerrain.softenSand(level, feet, site);
        for (int i = 1; i <= 3; i++) helper.assertTrue(level.getBlockState(feet.below(i)).is(ModBlocks.CURSED_QUICKSAND.get()),
                "The sand should become quicksand three blocks below the surface");
        BattlegroundStormTerrain.softenSand(level, feet.below(3), site);
        helper.assertTrue(level.getBlockState(feet.below(4)).equals(sand) && level.getBlockState(feet.below().west()).equals(sand),
                "The quicksand deepened under a sinking player or spread outside the ruin");
        helper.succeed();
    }
}
