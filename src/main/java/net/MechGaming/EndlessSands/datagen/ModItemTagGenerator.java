package net.MechGaming.EndlessSands.datagen;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.MechGaming.EndlessSands.item.ModItems;
import net.MechGaming.EndlessSands.util.ModTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.CompletableFuture;

public class ModItemTagGenerator extends ItemTagsProvider {
    public ModItemTagGenerator(PackOutput pOutput, CompletableFuture<HolderLookup.Provider> pLookupProvider, CompletableFuture<TagLookup<Block>> pBlockTags, @Nullable ExistingFileHelper existingFileHelper) {
        super(pOutput, pLookupProvider, pBlockTags, EndlessSands.MOD_ID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider pProvider) {
        this.tag(ItemTags.TRIMMABLE_ARMOR).add(
                ModItems.DRAGONITE_HELMET.get(),
                ModItems.DRAGONITE_CHESTPLATE.get(),
                ModItems.DRAGONITE_LEGGINGS.get(),
                ModItems.DRAGONITE_BOOTS.get()
        );

        this.tag(ItemTags.COALS).add(ModBlocks.CRUD_LOG.get().asItem());

        this.tag(ModTags.Items.CRUD_LOG_RECIPE_EQUIVALENTS).add(
                ModBlocks.CRUD_LOG.get().asItem(),
                Items.CHARCOAL
        );

        this.tag(ModTags.Items.IS_MEAT).add(
                Items.BEEF,
                Items.PORKCHOP,
                Items.MUTTON,
                Items.CHICKEN,
                Items.RABBIT,
                ModItems.RAW_VULTURE_MEAT.get()
        );

        this.tag(ModTags.Items.IS_FRAGMENT)
                .add(Items.DRAGON_EGG, Items.NETHER_STAR)
                .addTag(ModTags.Items.ELDER_EYES
        );

        this.tag(ModTags.Items.IS_SUN_GEAR).add(ModItems.TWIG_HAT.get());
        this.tag(ModTags.Items.DOES_GIVE_SHADE).add(ModItems.TWIG_HAT.get());
        this.tag(ModTags.Items.IS_SHADE).add(ModItems.TWIG_HAT.get());

        this.tag(ModTags.Items.ELDER_EYES)
                .addOptional(ModItems.ELDER_EYE.getId())
                .addOptional(ResourceLocation.fromNamespaceAndPath("upgrade_aquatic", "elder_eye")
        );
    }
}
