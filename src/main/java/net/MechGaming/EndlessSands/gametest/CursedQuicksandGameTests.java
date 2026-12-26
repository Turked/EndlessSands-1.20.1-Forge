package net.MechGaming.EndlessSands.gametest;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(EndlessSands.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CursedQuicksandGameTests {
    private CursedQuicksandGameTests() { }

    @GameTest(template = "empty")
    public static void quicksandSinksAndSuffocatesWithoutFreezing(GameTestHelper helper) {
        BlockPos testPos = new BlockPos(2, 2, 2);
        BlockPos pos = helper.absolutePos(testPos);
        var level = helper.getLevel();
        var quicksand = ModBlocks.CURSED_QUICKSAND.get();
        helper.setBlock(testPos, quicksand);
        var state = level.getBlockState(pos);
        var pig = EntityType.PIG.create(level);
        pig.setPos(pos.getX() + 0.5, pos.getY() + 0.05, pos.getZ() + 0.5);
        helper.assertTrue(state.getCollisionShape(level, pos, CollisionContext.of(pig)).isEmpty(),
                "A normal mob could not sink into the quicksand");
        var player = helper.makeMockPlayer();
        player.setPos(pos.getX() + 0.5, pos.getY() + 1.01, pos.getZ() + 0.5);
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
        helper.assertTrue(!state.getCollisionShape(level, pos, CollisionContext.of(player)).isEmpty(),
                "Leather boots could not support a player above the quicksand");
        float health = pig.getHealth();
        quicksand.entityInside(state, level, pos, pig);
        helper.assertTrue(pig.getHealth() == health - 1.0F
                        && pig.getLastDamageSource() != null
                        && pig.getLastDamageSource().is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)
                        && pig.getTicksFrozen() == 0,
                "Submerged mobs should take suffocation damage and gain no frost");
        helper.succeed();
    }
}
