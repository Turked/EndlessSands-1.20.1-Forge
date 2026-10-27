package net.MechGaming.EndlessSands.item;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ModCreativeModeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, EndlessSands.MOD_ID);

    public static final RegistryObject<CreativeModeTab> ENDLESS_SANDS_TAB = CREATIVE_MODE_TABS.register("endless_sands_tab",
            () -> CreativeModeTab.builder().icon(() -> new ItemStack(ModItems.CURSED_POCKET_SAND.get()))
                    .title(Component.translatable("creativetab.endless_sands_tab"))
                    .displayItems((pParameters, pOutput) -> {
                        // Item Items
                        pOutput.accept(ModItems.CURSED_POCKET_SAND.get());
                        pOutput.accept(ModItems.BITTY_BONE.get());
                        pOutput.accept(ModItems.ITTY_BITTY_BONE.get());
                        pOutput.accept(ModItems.OLDWORLD_POPPY.get());
                        pOutput.accept(ModItems.SCROLL_OF_LORE.get());
                        pOutput.accept(ModItems.SCROLL_OF_WISDOM.get());
                        pOutput.accept(ModItems.SCROLL_OF_MEDIOCRITY.get());
                        pOutput.accept(ModItems.SCROLL_OF_YEARNING.get());
                        if (ModItems.ELDER_EYE.isPresent()) {
                            pOutput.accept(ModItems.ELDER_EYE.get());
                        }

                        // Advanced Items
                        pOutput.accept(ModItems.MORSE_CODE_DEVICE.get());
                        pOutput.accept(ModItems.ANCIENT_OCEAN_WATER_BUCKET.get());
                        pOutput.accept(ModItems.STAR_TOUCHED_LAVA_BUCKET.get());
                        pOutput.accept(ModItems.TINY_OLDWORLD_JAR.get());
                        pOutput.accept(ModItems.BRITTLE_BONE_MEAL.get());
                        pOutput.accept(ModItems.OLDWORLD_SCROLL.get());
                        pOutput.accept(ModItems.VULTURE_EGG.get());
                        pOutput.accept(ModItems.TWIG_HAT.get());
                        pOutput.accept(ModItems.TWIG_VISOR.get());
                        pOutput.accept(ModItems.LEATHER_SCRAP.get());
                        pOutput.accept(ModItems.LIQUID_LINING.get());
                        pOutput.accept(ModItems.ARM_GUARD.get());
                        pOutput.accept(ModItems.CREATIVE_ARM_GUARD.get());
                        pOutput.accept(ModItems.VULTURE_SPAWN_EGG.get());

                        //Food Items
                        pOutput.accept(ModItems.HANDFUL_OF_SCRAMBLED_EGGS.get());
                        pOutput.accept(ModItems.BOILED_VULTURE_EGG.get());
                        pOutput.accept(ModItems.RAW_VULTURE_MEAT.get());

                        //Fuel Items
                        pOutput.accept(ModItems.ROTTED_WOOD.get());
                        pOutput.accept(ModBlocks.CRUD_LOG.get());

                        //Tool Items
                        pOutput.accept(ModItems.DRAGONITE_SWORD.get());
                        pOutput.accept(ModItems.DRAGONITE_PICKAXE.get());
                        pOutput.accept(ModItems.DRAGONITE_AXE.get());
                        pOutput.accept(ModItems.DRAGONITE_SHOVEL.get());
                        pOutput.accept(ModItems.DRAGONITE_HOE.get());

                        //Armor Items
                        pOutput.accept(ModItems.DRAGONITE_HELMET.get());
                        pOutput.accept(ModItems.DRAGONITE_CHESTPLATE.get());
                        pOutput.accept(ModItems.DRAGONITE_LEGGINGS.get());
                        pOutput.accept(ModItems.DRAGONITE_BOOTS.get());

                        // Block Items
                        pOutput.accept(ModBlocks.CURSED_SAND.get());
                        pOutput.accept(ModBlocks.SUSPICIOUS_CURSED_SAND.get());
                        pOutput.accept(ModBlocks.CURSED_SAPROLITE.get());
                        pOutput.accept(ModBlocks.CURSED_COBBLED_SAPROLITE.get());
                        pOutput.accept(ModBlocks.CORE_ROCK.get());
                        pOutput.accept(ModBlocks.DEEP_CRYSTAL_ROCK.get());
                        pOutput.accept(ModBlocks.LOWER_CRUST_ROCK.get());
                        pOutput.accept(ModBlocks.CRYSTAL_ROCK.get());
                        pOutput.accept(ModBlocks.ZENIONITE.get());
                        pOutput.accept(ModBlocks.ZENIONITE_PORTAL_FRAME.get());
                        pOutput.accept(ModBlocks.ZENIONITE_BEACON.get());
                        pOutput.accept(ModBlocks.ZENIONITE_STAIRS.get());
                        pOutput.accept(ModBlocks.ZENIONITE_CHARGER.get());
                        pOutput.accept(ModBlocks.CREATIVE_ZENIONITE_CHARGER.get());
                        pOutput.accept(ModBlocks.ZENIONITE_BATTERY.get());
                        pOutput.accept(ModBlocks.LINED_STAIRS_ITEM.get());
                        pOutput.accept(ModBlocks.CURSED_BEDROCK.get());
                        pOutput.accept(ModBlocks.FERTILE_SOIL.get());
                        pOutput.accept(ModBlocks.OLDWORLD_SAPLING.get());
                        pOutput.accept(ModBlocks.ROTTED_LOG.get());
                        pOutput.accept(ModBlocks.ROTTED_PLANKS.get());


                        // Advanced Blocks
                        pOutput.accept(ModBlocks.TWIG.get());
                        pOutput.accept(ModBlocks.VILLAGE_POT.get());
                        pOutput.accept(ModBlocks.VULTURE_NEST.get());

                        //Building Blocks
                        pOutput.accept(ModBlocks.ROTTED_DOOR.get());
                        pOutput.accept(ModBlocks.ROTTED_SLAB.get());
                        pOutput.accept(ModBlocks.ROTTED_TRAPDOOR.get());
                        pOutput.accept(ModBlocks.ROTTED_WALL.get());
                        pOutput.accept(ModBlocks.ROTTED_FENCE.get());
                        pOutput.accept(ModBlocks.ROTTED_FENCE_GATE.get());
                        pOutput.accept(ModBlocks.ROTTED_BUTTON.get());
                        pOutput.accept(ModBlocks.ROTTED_PRESSURE_PLATE.get());
                        pOutput.accept(ModBlocks.ROTTED_STAIRS.get());
                    })
                    .build());

    public static void register(IEventBus eventBus){
        CREATIVE_MODE_TABS.register(eventBus);
    }

}
