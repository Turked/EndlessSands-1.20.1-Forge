package net.MechGaming.EndlessSands.block.entity;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, EndlessSands.MOD_ID);

    public static final RegistryObject<BlockEntityType<VultureNestBlockEntity>> VULTURE_NEST =
            BLOCK_ENTITIES.register("vulture_nest", () ->
                    BlockEntityType.Builder.of(VultureNestBlockEntity::new, ModBlocks.VULTURE_NEST.get()).build(null));

    public static final RegistryObject<BlockEntityType<LinedStairBlockEntity>> LINED_STAIRS =
            BLOCK_ENTITIES.register("lined_stairs", () ->
                    BlockEntityType.Builder.of(LinedStairBlockEntity::new, ModBlocks.LINED_STAIRS.get()).build(null));

    public static final RegistryObject<BlockEntityType<ZenioniteChargerBlockEntity>> ZENIONITE_CHARGER =
            BLOCK_ENTITIES.register("zenionite_charger", () ->
                    BlockEntityType.Builder.of(ZenioniteChargerBlockEntity::new,
                            ModBlocks.ZENIONITE_CHARGER.get(),
                            ModBlocks.CREATIVE_ZENIONITE_CHARGER.get()).build(null));

    public static final RegistryObject<BlockEntityType<ZenioniteBatteryBlockEntity>> ZENIONITE_BATTERY =
            BLOCK_ENTITIES.register("zenionite_battery", () ->
                    BlockEntityType.Builder.of(ZenioniteBatteryBlockEntity::new,
                            ModBlocks.ZENIONITE_BATTERY.get()).build(null));

    public static final RegistryObject<BlockEntityType<ZenionitePortalFrameBlockEntity>>
            ZENIONITE_PORTAL_FRAME = BLOCK_ENTITIES.register("zenionite_portal_frame", () ->
            BlockEntityType.Builder.of(ZenionitePortalFrameBlockEntity::new,
                    ModBlocks.ZENIONITE_PORTAL_FRAME.get()).build(null));

    public static final RegistryObject<BlockEntityType<ZenioniteStairBlockEntity>> ZENIONITE_STAIRS =
            BLOCK_ENTITIES.register("zenionite_stairs", () ->
                    BlockEntityType.Builder.of(ZenioniteStairBlockEntity::new,
                            ModBlocks.ZENIONITE_STAIRS.get()).build(null));

    public static final RegistryObject<BlockEntityType<ZenioniteBeaconBlockEntity>> ZENIONITE_BEACON =
            BLOCK_ENTITIES.register("zenionite_beacon", () ->
                    BlockEntityType.Builder.of(ZenioniteBeaconBlockEntity::new,
                            ModBlocks.ZENIONITE_BEACON.get()).build(null));

    public static final RegistryObject<BlockEntityType<ZenioniteSacrificeHolderBlockEntity>> ZENIONITE_SACRIFICE_HOLDER =
            BLOCK_ENTITIES.register("zenionite_sacrifice_holder", () ->
                    BlockEntityType.Builder.of(ZenioniteSacrificeHolderBlockEntity::new,
                            ModBlocks.ZENIONITE_SACRIFICE_HOLDER.get()).build(null));

    public static void register(IEventBus eventBus) {
        BLOCK_ENTITIES.register(eventBus);
    }
}
