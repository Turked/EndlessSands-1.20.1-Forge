package net.MechGaming.EndlessSands.item;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.MechGaming.EndlessSands.config.EndlessSandsConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

import static net.minecraft.world.item.CreativeModeTabs.BUILDING_BLOCKS;
import static net.minecraft.world.item.CreativeModeTabs.COMBAT;
import static net.minecraft.world.item.CreativeModeTabs.FOOD_AND_DRINKS;
import static net.minecraft.world.item.CreativeModeTabs.FUNCTIONAL_BLOCKS;
import static net.minecraft.world.item.CreativeModeTabs.INGREDIENTS;
import static net.minecraft.world.item.CreativeModeTabs.NATURAL_BLOCKS;
import static net.minecraft.world.item.CreativeModeTabs.REDSTONE_BLOCKS;
import static net.minecraft.world.item.CreativeModeTabs.SPAWN_EGGS;
import static net.minecraft.world.item.CreativeModeTabs.TOOLS_AND_UTILITIES;

public class ModCreativeModeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, EndlessSands.MOD_ID);

    public static final RegistryObject<CreativeModeTab> ENDLESS_SANDS_TAB = CREATIVE_MODE_TABS.register("endless_sands_tab",
            () -> CreativeModeTab.builder().icon(() -> new ItemStack(ModItems.CURSED_POCKET_SAND.get()))
                    .title(Component.translatable("creativetab.endless_sands_tab"))
                    .displayItems((parameters, output) -> {
                        if (EndlessSandsConfig.useEndlessSandsCreativeTab()) {
                            for (CreativeEntry entry : entries()) {
                                if (entry.item().isPresent()) {
                                    output.accept(entry.item().get());
                                }
                            }
                        }
                    })
                    .build());

    private static void addVanillaTabContents(BuildCreativeModeTabContentsEvent event) {
        if (EndlessSandsConfig.useEndlessSandsCreativeTab()) {
            return;
        }

        for (CreativeEntry entry : entries()) {
            if (entry.vanillaTabs().contains(event.getTabKey()) && entry.item().isPresent()) {
                event.accept(entry.item());
            }
        }
    }

    // The list order is the display order of the dedicated tab.
    private static List<CreativeEntry> entries() {
        return List.of(
                entry(ModItems.CURSED_POCKET_SAND, COMBAT, INGREDIENTS),
                entry(ModItems.BITTY_BONE, INGREDIENTS),
                entry(ModItems.ITTY_BITTY_BONE, INGREDIENTS),
                entry(ModItems.OLDWORLD_POPPY, INGREDIENTS),
                entry(ModItems.SCROLL_OF_LORE, TOOLS_AND_UTILITIES),
                entry(ModItems.SCROLL_OF_WISDOM, TOOLS_AND_UTILITIES),
                entry(ModItems.SCROLL_OF_MEDIOCRITY, TOOLS_AND_UTILITIES),
                entry(ModItems.SCROLL_OF_YEARNING, TOOLS_AND_UTILITIES),
                entry(ModItems.ELDER_EYE, INGREDIENTS),

                entry(ModItems.MORSE_CODE_DEVICE, TOOLS_AND_UTILITIES),
                entry(ModItems.ANCIENT_OCEAN_WATER_BUCKET, TOOLS_AND_UTILITIES),
                entry(ModItems.STAR_TOUCHED_LAVA_BUCKET, TOOLS_AND_UTILITIES),
                entry(ModItems.TINY_OLDWORLD_JAR, TOOLS_AND_UTILITIES),
                entry(ModItems.BRITTLE_BONE_MEAL, TOOLS_AND_UTILITIES, INGREDIENTS),
                entry(ModItems.OLDWORLD_SCROLL, TOOLS_AND_UTILITIES),
                entry(ModItems.VULTURE_EGG, COMBAT, INGREDIENTS),
                entry(ModItems.TWIG_HAT, COMBAT),
                entry(ModItems.TWIG_VISOR, INGREDIENTS),
                entry(ModItems.LEATHER_SCRAP, INGREDIENTS),
                entry(ModItems.LIQUID_LINING, INGREDIENTS),
                entry(ModItems.ARM_GUARD, TOOLS_AND_UTILITIES, COMBAT),
                entry(ModItems.CREATIVE_ARM_GUARD, TOOLS_AND_UTILITIES, COMBAT),
                entry(ModItems.VULTURE_SPAWN_EGG, SPAWN_EGGS),

                entry(ModItems.HANDFUL_OF_SCRAMBLED_EGGS, FOOD_AND_DRINKS),
                entry(ModItems.BOILED_VULTURE_EGG, FOOD_AND_DRINKS),
                entry(ModItems.RAW_VULTURE_MEAT, FOOD_AND_DRINKS),

                entry(ModItems.ROTTED_WOOD, INGREDIENTS),
                entry(ModBlocks.CRUD_LOG, NATURAL_BLOCKS, BUILDING_BLOCKS),

                entry(ModItems.DRAGONITE_SWORD, COMBAT),
                entry(ModItems.DRAGONITE_PICKAXE, TOOLS_AND_UTILITIES),
                entry(ModItems.DRAGONITE_AXE, TOOLS_AND_UTILITIES, COMBAT),
                entry(ModItems.DRAGONITE_SHOVEL, TOOLS_AND_UTILITIES),
                entry(ModItems.DRAGONITE_HOE, TOOLS_AND_UTILITIES),

                entry(ModItems.DRAGONITE_HELMET, COMBAT),
                entry(ModItems.DRAGONITE_CHESTPLATE, COMBAT),
                entry(ModItems.DRAGONITE_LEGGINGS, COMBAT),
                entry(ModItems.DRAGONITE_BOOTS, COMBAT),

                entry(ModBlocks.CURSED_SAND, NATURAL_BLOCKS),
                entry(ModBlocks.CURSED_QUICKSAND, NATURAL_BLOCKS),
                entry(ModBlocks.SUSPICIOUS_CURSED_SAND, NATURAL_BLOCKS, FUNCTIONAL_BLOCKS),
                entry(ModBlocks.CURSED_SAPROLITE, NATURAL_BLOCKS, BUILDING_BLOCKS),
                entry(ModBlocks.CURSED_COBBLED_SAPROLITE, BUILDING_BLOCKS),
                entry(ModBlocks.CURSED_COBBLED_SAPROLITE_STAIRS, BUILDING_BLOCKS),
                entry(ModBlocks.CURSED_COBBLED_SAPROLITE_WALL, BUILDING_BLOCKS),
                entry(ModBlocks.CURSED_COBBLED_SAPROLITE_SLAB, BUILDING_BLOCKS),
                entry(ModBlocks.CORE_ROCK, NATURAL_BLOCKS),
                entry(ModBlocks.DEEP_CRYSTAL_ROCK, NATURAL_BLOCKS, BUILDING_BLOCKS),
                entry(ModBlocks.LOWER_CRUST_ROCK, NATURAL_BLOCKS, BUILDING_BLOCKS),
                entry(ModBlocks.CRYSTAL_ROCK, NATURAL_BLOCKS, BUILDING_BLOCKS),
                entry(ModBlocks.ZENIONITE, BUILDING_BLOCKS),
                entry(ModBlocks.ZENIONITE_PORTAL_FRAME, FUNCTIONAL_BLOCKS),
                entry(ModBlocks.ZENIONITE_BEACON, FUNCTIONAL_BLOCKS),
                entry(ModBlocks.ZENIONITE_STAIRS, FUNCTIONAL_BLOCKS, BUILDING_BLOCKS),
                entry(ModBlocks.ZENIONITE_CHARGER, FUNCTIONAL_BLOCKS),
                entry(ModBlocks.CREATIVE_ZENIONITE_CHARGER, FUNCTIONAL_BLOCKS),
                entry(ModBlocks.ZENIONITE_BATTERY, FUNCTIONAL_BLOCKS),
                entry(ModBlocks.LINED_STAIRS_ITEM, FUNCTIONAL_BLOCKS, BUILDING_BLOCKS),
                entry(ModBlocks.CURSED_BEDROCK, NATURAL_BLOCKS),
                entry(ModBlocks.FERTILE_SOIL, NATURAL_BLOCKS),
                entry(ModBlocks.OLDWORLD_SAPLING, NATURAL_BLOCKS),
                entry(ModBlocks.ROTTED_LOG, NATURAL_BLOCKS, BUILDING_BLOCKS),
                entry(ModBlocks.ROTTED_PLANKS, BUILDING_BLOCKS),

                entry(ModBlocks.TWIG, NATURAL_BLOCKS, INGREDIENTS),
                entry(ModBlocks.VILLAGE_POT, FUNCTIONAL_BLOCKS),
                entry(ModBlocks.VULTURE_NEST, NATURAL_BLOCKS, FUNCTIONAL_BLOCKS),

                entry(ModBlocks.ROTTED_DOOR, BUILDING_BLOCKS, REDSTONE_BLOCKS),
                entry(ModBlocks.ROTTED_SLAB, BUILDING_BLOCKS),
                entry(ModBlocks.ROTTED_TRAPDOOR, BUILDING_BLOCKS, REDSTONE_BLOCKS),
                entry(ModBlocks.ROTTED_WALL, BUILDING_BLOCKS),
                entry(ModBlocks.ROTTED_FENCE, BUILDING_BLOCKS),
                entry(ModBlocks.ROTTED_FENCE_GATE, BUILDING_BLOCKS, REDSTONE_BLOCKS),
                entry(ModBlocks.ROTTED_BUTTON, BUILDING_BLOCKS, REDSTONE_BLOCKS),
                entry(ModBlocks.ROTTED_PRESSURE_PLATE, BUILDING_BLOCKS, REDSTONE_BLOCKS),
                entry(ModBlocks.ROTTED_STAIRS, BUILDING_BLOCKS)
        );
    }

    @SafeVarargs
    private static CreativeEntry entry(RegistryObject<? extends ItemLike> item,
                                       ResourceKey<CreativeModeTab>... vanillaTabs) {
        return new CreativeEntry(item, List.of(vanillaTabs));
    }

    private record CreativeEntry(RegistryObject<? extends ItemLike> item,
                                 List<ResourceKey<CreativeModeTab>> vanillaTabs) {}

    public static void register(IEventBus eventBus) {
        CREATIVE_MODE_TABS.register(eventBus);
        eventBus.addListener(ModCreativeModeTabs::addVanillaTabContents);
    }
}
