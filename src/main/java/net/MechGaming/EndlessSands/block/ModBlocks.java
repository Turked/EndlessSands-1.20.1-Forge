package net.MechGaming.EndlessSands.block;

import net.MechGaming.EndlessSands.fluid.ModFluids;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.custom.*;
import net.MechGaming.EndlessSands.item.ModItems;
import net.MechGaming.EndlessSands.item.custom.FuelBlockItem;
import net.MechGaming.EndlessSands.item.custom.LinedStairBlockItem;
import net.MechGaming.EndlessSands.item.custom.VultureNestBlockItem;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Supplier;

public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, EndlessSands.MOD_ID);

    public static final RegistryObject<StructureVoidBlock> MARKED_STRUCTURE_VOID = registerBlock(
            "structure_void_marked_for_destruction",
            () -> new StructureVoidBlock(BlockBehaviour.Properties.copy(Blocks.STRUCTURE_VOID).noLootTable()) {
                @Override
                public RenderShape getRenderShape(net.minecraft.world.level.block.state.BlockState state) {
                    return RenderShape.MODEL;
                }
            });

    public static final RegistryObject<Block> CURSED_SAND = registerBlock("cursed_sand",
            () -> new CursedSandBlock(BlockBehaviour.Properties.copy(Blocks.SAND).randomTicks()));
    public static final RegistryObject<Block> CURSED_QUICKSAND = registerBlock("cursed_quicksand",
            () -> new CursedQuicksandBlock(BlockBehaviour.Properties.copy(Blocks.POWDER_SNOW)
                    .mapColor(MapColor.SAND)
                    .sound(SoundType.SAND).noOcclusion().isSuffocating((state, level, pos) -> false)));
    // You can override default block behaviors with . like ...copy(Blocks.SAND).sound(SoundType.SOUL_SAND)

    public static final RegistryObject<Block> CURSED_SAPROLITE = registerBlock("cursed_saprolite",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.STONE)));

    public static final RegistryObject<Block> CURSED_COBBLED_SAPROLITE = registerBlock("cursed_cobbled_saprolite",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.COBBLESTONE)));

    public static final RegistryObject<Block> CURSED_COBBLED_SAPROLITE_STAIRS = registerBlock("cursed_cobbled_saprolite_stairs",
            () -> new StairBlock(() -> CURSED_COBBLED_SAPROLITE.get().defaultBlockState(),
                    BlockBehaviour.Properties.copy(CURSED_COBBLED_SAPROLITE.get())));
    public static final RegistryObject<Block> CURSED_COBBLED_SAPROLITE_WALL = registerBlock("cursed_cobbled_saprolite_wall",
            () -> new WallBlock(BlockBehaviour.Properties.copy(CURSED_COBBLED_SAPROLITE.get())));
    public static final RegistryObject<Block> CURSED_COBBLED_SAPROLITE_SLAB = registerBlock("cursed_cobbled_saprolite_slab",
            () -> new SlabBlock(BlockBehaviour.Properties.copy(CURSED_COBBLED_SAPROLITE.get())));

    public static final RegistryObject<Block> CORE_ROCK = registerBlock("core_rock",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.BEDROCK)));

    public static final RegistryObject<Block> DEEP_CRYSTAL_ROCK = registerBlock("deep_crystal_rock",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.STONE)));

    public static final RegistryObject<Block> LOWER_CRUST_ROCK = registerBlock("lower_crust_rock",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.STONE)));

    public static final RegistryObject<Block> CRYSTAL_ROCK = registerBlock("crystal_rock",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.STONE)));

    public static final RegistryObject<Block> ZENIONITE = registerBlock("zenionite",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.DIAMOND_BLOCK)));

    public static final RegistryObject<ZenioniteChargerBlock> ZENIONITE_CHARGER =
            registerBlock("zenionite_charger",
                    () -> new ZenioniteChargerBlock(zenioniteDeviceProperties()));

    public static final RegistryObject<ZenioniteBatteryBlock> ZENIONITE_BATTERY =
            registerBlock("zenionite_battery",
                    () -> new ZenioniteBatteryBlock(zenioniteDeviceProperties()));

    public static final RegistryObject<ZenionitePortalFrameBlock> ZENIONITE_PORTAL_FRAME =
            registerBlock("zenionite_portal_frame",
                    () -> new ZenionitePortalFrameBlock(
                            BlockBehaviour.Properties.copy(Blocks.END_PORTAL_FRAME)
                                    .strength(-1.0F, 3_600_000.0F)
                                    .noLootTable()
                                    .pushReaction(PushReaction.BLOCK)));

    public static final RegistryObject<ZenionitePortalBlock> ZENIONITE_PORTAL =
            BLOCKS.register("zenionite_portal",
                    () -> new ZenionitePortalBlock(
                            BlockBehaviour.Properties.copy(Blocks.END_PORTAL).noLootTable()));

    public static final RegistryObject<Block> PRISON_CONCRETE =
            BLOCKS.register("prison_concrete",
                    () -> new Block(BlockBehaviour.Properties.copy(Blocks.GRAY_CONCRETE)
                            .strength(-1.0F, 3_600_000.0F)
                            .noLootTable()
                            .pushReaction(PushReaction.BLOCK)));

    public static final RegistryObject<ZenioniteBeaconBlock> ZENIONITE_BEACON =
            registerBlock("zenionite_beacon",
                    () -> new ZenioniteBeaconBlock(unbreakable(BlockBehaviour.Properties.copy(Blocks.BEACON))));

    public static final RegistryObject<DragonEggHalfBlock> DRAGON_EGG_LEFT_HALF =
            registerBlock("dragon_egg_left_half", () -> new DragonEggHalfBlock(
                    unbreakable(BlockBehaviour.Properties.copy(Blocks.DRAGON_EGG)).noOcclusion(), false));
    public static final RegistryObject<DragonEggHalfBlock> DRAGON_EGG_RIGHT_HALF =
            registerBlock("dragon_egg_right_half", () -> new DragonEggHalfBlock(
                    unbreakable(BlockBehaviour.Properties.copy(Blocks.DRAGON_EGG)).noOcclusion(), true));

    public static final RegistryObject<ZenioniteStairBlock> ZENIONITE_STAIRS =
            registerBlock("zenionite_stairs",
                    () -> new ZenioniteStairBlock(zenioniteDeviceProperties()));

    public static final RegistryObject<LinedStairBlock> LINED_STAIRS =
            BLOCKS.register("lined_stairs", () -> new LinedStairBlock(
                    BlockBehaviour.Properties.copy(Blocks.SANDSTONE_STAIRS)
                            .noLootTable()
                            .pushReaction(PushReaction.BLOCK)
            ));

    public static final RegistryObject<Item> LINED_STAIRS_ITEM =
            ModItems.ITEMS.register("lined_stairs",
                    () -> new LinedStairBlockItem(LINED_STAIRS.get(), new Item.Properties()));

    public static final RegistryObject<Block> CURSED_BEDROCK = registerBlock("cursed_bedrock",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.STONE)));

    public static final RegistryObject<Block> SUSPICIOUS_CURSED_SAND = registerBlock("suspicious_cursed_sand",
            () -> new SuspiciousCursedSandBlock(CURSED_SAND.get(),
                    BlockBehaviour.Properties.copy(Blocks.SUSPICIOUS_SAND).noLootTable()));

    public static final RegistryObject<Block> FERTILE_SOIL = registerBlock("fertile_soil",
            () -> new Block(BlockBehaviour.Properties.copy(ModBlocks.CURSED_SAND.get())));

    public static final RegistryObject<Block> OLDWORLD_SAPLING = registerBlock("oldworld_sapling",
            () -> new OldworldSaplingBlock(BlockBehaviour.Properties.copy(Blocks.OAK_SAPLING)));

    public static final RegistryObject<Block> ROTTED_LOG = registerBlock("rotted_log",
            () -> new RotatedPillarBlock(BlockBehaviour.Properties.copy(Blocks.ACACIA_LOG)));

    public static final RegistryObject<Block> VILLAGE_POT = registerBlock("village_pot",
            () -> new BrittlePotBlock(BlockBehaviour.Properties.copy(Blocks.DECORATED_POT)));

    public static final RegistryObject<Block> ROTTED_PLANKS = registerBlock("rotted_planks",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.OAK_PLANKS)));

    public static final RegistryObject<Block> ROTTED_STAIRS = registerBlock("rotted_stairs",
            () -> new StairBlock(() -> ModBlocks.ROTTED_PLANKS.get().defaultBlockState(),
                    BlockBehaviour.Properties.copy(Blocks.OAK_PLANKS)));

    public static final RegistryObject<Block> ROTTED_SLAB = registerBlock("rotted_slab",
            () -> new SlabBlock(BlockBehaviour.Properties.copy(Blocks.OAK_PLANKS)));

    public static final RegistryObject<Block> ROTTED_BUTTON = registerBlock("rotted_button",
            () -> new ButtonBlock(BlockBehaviour.Properties.copy(Blocks.OAK_BUTTON),
                    BlockSetType.ACACIA, 10, true));

    public static final RegistryObject<Block> ROTTED_PRESSURE_PLATE = registerBlock("rotted_pressure_plate",
            () -> new PressurePlateBlock(PressurePlateBlock.Sensitivity.EVERYTHING,
                    BlockBehaviour.Properties.copy(Blocks.OAK_PLANKS),
                    BlockSetType.ACACIA));

    public static final RegistryObject<Block> ROTTED_FENCE = registerBlock("rotted_fence",
            () -> new FenceBlock(BlockBehaviour.Properties.copy(Blocks.OAK_PLANKS)));

    public static final RegistryObject<Block> ROTTED_FENCE_GATE = registerBlock("rotted_fence_gate",
            () -> new FenceGateBlock(BlockBehaviour.Properties.copy(Blocks.OAK_PLANKS),
                    SoundEvents.FENCE_GATE_OPEN, SoundEvents.FENCE_GATE_CLOSE));

    public static final RegistryObject<Block> ROTTED_WALL = registerBlock("rotted_wall",
            () -> new WallBlock(BlockBehaviour.Properties.copy(Blocks.OAK_PLANKS)));

    public static final RegistryObject<Block> ROTTED_DOOR = registerBlock("rotted_door",
            () -> new DoorBlock(BlockBehaviour.Properties.copy(Blocks.OAK_PLANKS).noOcclusion(), BlockSetType.ACACIA));

    public static final RegistryObject<Block> ROTTED_TRAPDOOR = registerBlock("rotted_trapdoor",
            () -> new TrapDoorBlock(BlockBehaviour.Properties.copy(Blocks.OAK_PLANKS).noOcclusion(), BlockSetType.ACACIA));

    public static final RegistryObject<Block> CURSED_SAND_LAYER = registerBlockWithoutItem("cursed_sand_layer",
            () -> new CursedSandLayerBlock(BlockBehaviour.Properties.copy(ModBlocks.CURSED_SAND.get()).noOcclusion().randomTicks()));

    public static final RegistryObject<Block> CRUD_LOG = registerFuelBlock("crud_log",
            () -> new CrudLogBlock(BlockBehaviour.Properties.copy(Blocks.ACACIA_LOG)), 1600);

    public static final RegistryObject<Block> VULTURE_NEST = registerBlock("vulture_nest",
            () -> new VultureNestBlock(BlockBehaviour.Properties.copy(Blocks.HAY_BLOCK).strength(0.4f).noOcclusion()));

    public static final RegistryObject<Block> TWIG = registerBlock("twig",
            () -> new TwigBlock(BlockBehaviour.Properties.of()
                    .strength(0.1f)
                    .sound(SoundType.WOOD)
                    .noCollission()
                    .noOcclusion()));

    // Keep new registrations after the established blocks so existing numeric IDs remain stable.
    public static final RegistryObject<ZenioniteChargerBlock> CREATIVE_ZENIONITE_CHARGER =
            registerBlock("creative_zenionite_charger",
                    () -> new ZenioniteChargerBlock(
                            zenioniteDeviceProperties(), true));

    public static final RegistryObject<Block> ZENIONITE_SACRIFICE_HOLDER =
            registerBlockWithoutItem("zenionite_sacrifice_holder",
                    () -> new ZenioniteSacrificeHolderBlock(
                            BlockBehaviour.Properties.copy(ZENIONITE.get())
                                    .strength(-1.0F, 3_600_000.0F)
                                    .noLootTable()
                                    .noOcclusion()
                                    .pushReaction(PushReaction.BLOCK)));

    private static BlockBehaviour.Properties zenioniteDeviceProperties() {
        return unbreakable(BlockBehaviour.Properties.copy(ZENIONITE.get()));
    }

    private static BlockBehaviour.Properties unbreakable(BlockBehaviour.Properties properties) {
        return properties
                .strength(-1.0F, 3_600_000.0F)
                .noLootTable()
                .pushReaction(PushReaction.BLOCK);
    }

    public static final RegistryObject<LiquidBlock> ANCIENT_OCEAN_WATER =
            BLOCKS.register("ancient_ocean_water", () -> new LiquidBlock(
                    ModFluids.ANCIENT_OCEAN_WATER, BlockBehaviour.Properties.copy(Blocks.WATER).noLootTable()));
    public static final RegistryObject<LiquidBlock> STAR_TOUCHED_LAVA =
            BLOCKS.register("star_touched_lava", () -> new LiquidBlock(
                    ModFluids.STAR_TOUCHED_LAVA, BlockBehaviour.Properties.copy(Blocks.LAVA).noLootTable()));


    private static <T extends Block> RegistryObject<T> registerBlock(String name, Supplier<T> block){
        RegistryObject<T> toReturn = BLOCKS.register(name, block);
        registerBlockItem(name, toReturn);
        return toReturn;
    }

    private static <T extends Block> RegistryObject<Item> registerBlockItem(String name, RegistryObject<T> block) {
        if (name.equals("vulture_nest")) {
            return ModItems.ITEMS.register(name, () -> new VultureNestBlockItem(block.get(), new Item.Properties()));
        }

        if (name.equals("twig")) {
            return ModItems.ITEMS.register(name, () -> new FuelBlockItem(block.get(), new Item.Properties(), 50));
        }

        return ModItems.ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    private static <T extends Block> RegistryObject<T> registerBlockWithoutItem(String name, Supplier<T> block){
        return BLOCKS.register(name, block);
    }

    public static void register(IEventBus eventBus){
        BLOCKS.register(eventBus);
    }

    private static <T extends Block> RegistryObject<T> registerFuelBlock(String name, Supplier<T> block, int burnTime){
        RegistryObject<T> toReturn = BLOCKS.register(name, block);
        ModItems.ITEMS.register(name, () -> new FuelBlockItem(toReturn.get(), new Item.Properties(), burnTime));
        return toReturn;
    }
}
