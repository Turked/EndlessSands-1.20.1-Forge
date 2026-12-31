package net.MechGaming.EndlessSands.item;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.custom.BrittlePotBlock;
import net.MechGaming.EndlessSands.item.custom.*;
import net.MechGaming.EndlessSands.fluid.ModFluids;
import net.minecraft.world.item.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final String UPGRADE_AQUATIC_MOD_ID = "upgrade_aquatic";

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, EndlessSands.MOD_ID);
    private static final DeferredRegister<Item> OPTIONAL_ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, EndlessSands.MOD_ID);

    public static final RegistryObject<Item> BLUEPRINT_TOOL = ITEMS.register("blueprint",
            () -> new BattlegroundRuinsMarkerItem(new Item.Properties().stacksTo(1), true));
    public static final RegistryObject<Item> UN_BLUEPRINT_TOOL = ITEMS.register("un_blueprint",
            () -> new BattlegroundRuinsMarkerItem(new Item.Properties().stacksTo(1), false));

    public static final RegistryObject<Item> ELDER_EYE = OPTIONAL_ITEMS.register("elder_eye",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> ANCIENT_OCEAN_WATER_BUCKET = ITEMS.register(
            "ancient_ocean_water_bucket", () -> new AncientOceanWaterBucketItem(
                    new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
    public static final RegistryObject<Item> STAR_TOUCHED_LAVA_BUCKET = ITEMS.register(
            "star_touched_lava_bucket", () -> new BucketItem(ModFluids.STAR_TOUCHED_LAVA,
                    new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)) {
                @Override
                public boolean isFoil(ItemStack stack) {
                    return true;
                }

                @Override
                public net.minecraftforge.common.capabilities.ICapabilityProvider initCapabilities(
                        ItemStack stack, net.minecraft.nbt.CompoundTag tag) {
                    return new net.minecraftforge.fluids.capability.wrappers.FluidBucketWrapper(stack);
                }
            });

    public static final RegistryObject<Item> CURSED_POCKET_SAND = ITEMS.register("cursed_pocket_sand",
            () -> new CursedPocketSandItem(new Item.Properties()));

    public static final RegistryObject<Item> BITTY_BONE = ITEMS.register("bitty_bone",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> ITTY_BITTY_BONE = ITEMS.register("itty_bitty_bone",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> TINY_OLDWORLD_JAR = ITEMS.register("tiny_oldworld_jar",
            () -> new TinyOldworldJarItem(new Item.Properties()));

    public static final RegistryObject<Item> OLDWORLD_POPPY = ITEMS.register("oldworld_poppy",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> BRITTLE_BONE_MEAL = ITEMS.register("brittle_bone_meal",
            () -> new BrittleBoneMealItem(new Item.Properties()));

    public static final RegistryObject<Item> OLDWORLD_SCROLL = ITEMS.register("oldworld_scroll",
            () -> new OldworldScrollItem(new Item.Properties()));

    public static final RegistryObject<Item> SCROLL_OF_WISDOM = ITEMS.register("scroll_of_wisdom",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> SCROLL_OF_LORE = ITEMS.register("scroll_of_lore",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> SCROLL_OF_MEDIOCRITY = ITEMS.register("scroll_of_mediocrity",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> SCROLL_OF_YEARNING = ITEMS.register("scroll_of_yearning",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> VULTURE_EGG = ITEMS.register("vulture_egg",
            () -> new VultureEggItem(new Item.Properties().stacksTo(16)));

    public static final RegistryObject<Item> TWIG_HAT = ITEMS.register("twig_hat",
            () -> new TwigHatItem(new Item.Properties().durability(55)));

    public static final RegistryObject<Item> TWIG_VISOR = ITEMS.register("twig_visor",
            () -> new TwigVisorItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> HANDFUL_OF_SCRAMBLED_EGGS = ITEMS.register("handful_of_scrambled_eggs",
            () -> new Item(new Item.Properties().food(ModFoods.HANDFUL_OF_SCRAMBLED_EGGS)));

    public static final RegistryObject<Item> BOILED_VULTURE_EGG = ITEMS.register("boiled_vulture_egg",
            () -> new Item(new Item.Properties().food(ModFoods.Boiled_VULTURE_EGG)));

    public static final RegistryObject<Item> LEATHER_SCRAP = ITEMS.register("leather_scrap",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> LIQUID_LINING = ITEMS.register("liquid_lining",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> RAW_VULTURE_MEAT = ITEMS.register("raw_vulture_meat",
            () -> new Item(new Item.Properties().food(ModFoods.VULTURE_JERKY)));

    public static final RegistryObject<Item> ARM_GUARD = ITEMS.register("arm_guard",
            () -> new ArmGuardItem(new Item.Properties().stacksTo(1), false));

    public static final RegistryObject<Item> CREATIVE_ARM_GUARD = ITEMS.register("creative_arm_guard",
            () -> new ArmGuardItem(new Item.Properties().stacksTo(1), true));

    public static final RegistryObject<Item> VULTURE_SPAWN_EGG = ITEMS.register("vulture_spawn_egg",
            () -> new VultureSpawnEggItem(new Item.Properties()));

    public static final RegistryObject<Item> ROTTED_WOOD = ITEMS.register("rotted_wood",
            () -> new FuelItem(new Item.Properties(), 100));

    public static final RegistryObject<Item> CANT_BEAT_THE_HEAT_ADVANCEMENT_ICON =
            advancementIcon("cant_beat_the_heat_advancement_icon");
    public static final RegistryObject<Item> SCORCHED_EARTH_ADVANCEMENT_ICON =
            advancementIcon("scorched_earth_advancement_icon");
    public static final RegistryObject<Item> THE_SUN_IS_A_DEADLY_LASER_ADVANCEMENT_ICON =
            advancementIcon("the_sun_is_a_deadly_laser_advancement_icon");
    public static final RegistryObject<Item> TOO_HOT_TO_HANDLE_ADVANCEMENT_ICON =
            advancementIcon("too_hot_to_handle_advancement_icon");
    public static final RegistryObject<Item> TRANSLATE_MESSAGE_ADVANCEMENT_ICON =
            advancementIcon("translate_message_advancement_icon");
    public static final RegistryObject<Item> TRANSLATE_MESSAGE_II_ADVANCEMENT_ICON =
            advancementIcon("translate_message_ii_advancement_icon");
    public static final RegistryObject<Item> TRANSLATE_MESSAGE_III_ADVANCEMENT_ICON =
            advancementIcon("translate_message_iii_advancement_icon");
    public static final RegistryObject<Item> FLOATING_ISLAND_ADVANCEMENT_ICON =
            advancementIcon("floating_island_advancement_icon");
    public static final RegistryObject<Item> VULTURE_ADVANCEMENT_ICON = ITEMS.register("vulture_advancement_icon",
            () -> new VultureAdvancementIconItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> PHARAOH_ADVANCEMENT_ICON = ITEMS.register("pharaoh_advancement_icon",
            () -> new PharaohAdvancementIconItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> DRAGONITE = ITEMS.register("dragonite",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> DRAGONITE_SWORD = ITEMS.register("dragonite_sword",
            () -> new SwordItem(ModToolTiers.DRAGONITE, 3, -2.4f, new Item.Properties()));

    public static final RegistryObject<Item> DRAGONITE_PICKAXE = ITEMS.register("dragonite_pickaxe",
            () -> new PickaxeItem(ModToolTiers.DRAGONITE, 1, -2.8f, new Item.Properties()));

    public static final RegistryObject<Item> DRAGONITE_AXE = ITEMS.register("dragonite_axe",
            () -> new AxeItem(ModToolTiers.DRAGONITE, 6.0f, -3.2f, new Item.Properties()));

    public static final RegistryObject<Item> DRAGONITE_SHOVEL = ITEMS.register("dragonite_shovel",
            () -> new ShovelItem(ModToolTiers.DRAGONITE, 1.5f, -3.0f, new Item.Properties()));

    public static final RegistryObject<Item> DRAGONITE_HOE = ITEMS.register("dragonite_hoe",
            () -> new HoeItem(ModToolTiers.DRAGONITE, -5, -0.0f, new Item.Properties()));

    public static final RegistryObject<Item> DRAGONITE_HELMET = ITEMS.register("dragonite_helmet",
            () -> new DragoniteArmorItem(ModArmorMaterials.DRAGONITE, ArmorItem.Type.HELMET, new Item.Properties()));
    public static final RegistryObject<Item> DRAGONITE_CHESTPLATE = ITEMS.register("dragonite_chestplate",
            () -> new DragoniteArmorItem(ModArmorMaterials.DRAGONITE, ArmorItem.Type.CHESTPLATE, new Item.Properties()));
    public static final RegistryObject<Item> DRAGONITE_LEGGINGS = ITEMS.register("dragonite_leggings",
            () -> new DragoniteArmorItem(ModArmorMaterials.DRAGONITE, ArmorItem.Type.LEGGINGS, new Item.Properties()));
    public static final RegistryObject<Item> DRAGONITE_BOOTS = ITEMS.register("dragonite_boots",
            () -> new DragoniteArmorItem(ModArmorMaterials.DRAGONITE, ArmorItem.Type.BOOTS, new Item.Properties()));

    // Keep new registrations after established items so existing numeric IDs remain stable.
    public static final RegistryObject<Item> ADMIN_ZENIONITE = ITEMS.register("admin_zenionite",
            () -> new AdminZenioniteItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> MORSE_CODE_DEVICE = ITEMS.register("morse_code_device",
            () -> new MorseCodeDeviceItem(new Item.Properties().stacksTo(1)));




    private static RegistryObject<Item> advancementIcon(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties().stacksTo(1)));
    }

    public static void register(IEventBus eventBus){
        ITEMS.register(eventBus);
        if (!ModList.get().isLoaded(UPGRADE_AQUATIC_MOD_ID)) {
            OPTIONAL_ITEMS.register(eventBus);
        }
    }
}
