package net.MechGaming.EndlessSands.datagen;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.MechGaming.EndlessSands.effect.ModEffects;
import net.MechGaming.EndlessSands.entity.ModEntities;
import net.MechGaming.EndlessSands.item.ModItems;
import net.MechGaming.EndlessSands.util.ModTags;
import net.MechGaming.EndlessSands.worldgen.dimension.ModDimensions;
import net.MechGaming.EndlessSands.worldgen.structure.ModStructures;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementRewards;
import net.minecraft.advancements.CriterionTriggerInstance;
import net.minecraft.advancements.FrameType;
import net.minecraft.advancements.RequirementsStrategy;
import net.minecraft.advancements.critereon.EffectsChangedTrigger;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.ImpossibleTrigger;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.advancements.critereon.KilledTrigger;
import net.minecraft.advancements.critereon.LocationPredicate;
import net.minecraft.advancements.critereon.MinMaxBounds;
import net.minecraft.advancements.critereon.MobEffectsPredicate;
import net.minecraft.advancements.critereon.PlayerTrigger;
import net.minecraft.advancements.critereon.RecipeCraftedTrigger;
import net.minecraft.advancements.critereon.TameAnimalTrigger;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.data.ExistingFileHelper;
import net.minecraftforge.common.data.ForgeAdvancementProvider;
import net.minecraftforge.event.entity.player.AdvancementEvent;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public class ModAdvancementProvider extends ForgeAdvancementProvider {
    public ModAdvancementProvider(
            PackOutput output,
            CompletableFuture<HolderLookup.Provider> registries,
            ExistingFileHelper existingFileHelper
    ) {
        super(output, registries, existingFileHelper, List.of(new EndlessSandsAdvancements()));
    }

    private static final class EndlessSandsAdvancements implements AdvancementGenerator {
        private static final ResourceLocation ROOT_ID = modLoc("what_have_i_done");
        private static final ResourceLocation BACKGROUND = modLoc("textures/block/cursed_sand.png");
        private static final ResourceLocation FAR_OFF_VOICE_ROOT_ID = modLoc("a_far_off_voice");
        private static final ResourceLocation END_PORTAL_BACKGROUND = ResourceLocation.fromNamespaceAndPath(
                "minecraft",
                "textures/entity/end_portal.png"
        );
        private static final TextColor ORANGE = TextColor.fromRgb(0xFFA500);
        private static final TextColor PURPLE = TextColor.fromRgb(0xFF55FF);
        private static final TextColor COOL_BLUE = TextColor.fromRgb(0x55D6FF);

        @Override
        public void generate(
                HolderLookup.Provider registries,
                Consumer<Advancement> saver,
                ExistingFileHelper existingFileHelper
        ) {
            Advancement root = Advancement.Builder.advancement()
                    .display(
                            ModBlocks.CURSED_SAND.get(),
                            Component.translatable("advancements.endlesssands.what_have_i_done.title"),
                            translatedDescription("what_have_i_done", ORANGE),
                            BACKGROUND,
                            FrameType.TASK,
                            true,
                            true,
                            false
                    )
                    .addCriterion(
                            "entered_endless_sands",
                            PlayerTrigger.TriggerInstance.located(
                                    LocationPredicate.inDimension(ModDimensions.ENDLESS_SANDS_LEVEL)
                            )
                    )
                    .save(saver, ROOT_ID, existingFileHelper);

            Advancement farOffVoiceRoot = Advancement.Builder.advancement()
                    .display(
                            Items.PAPER,
                            Component.translatable("advancements.endlesssands.a_far_off_voice.title"),
                            translatedDescription("a_far_off_voice", COOL_BLUE),
                            END_PORTAL_BACKGROUND,
                            FrameType.TASK,
                            true,
                            false,
                            false
                    )
                    .addCriterion("show_tab", new ImpossibleTrigger.TriggerInstance())
                    .rewards(AdvancementRewards.Builder.recipe(modLoc("morse_code_device")))
                    .save(saver, FAR_OFF_VOICE_ROOT_ID, existingFileHelper);

            Advancement craftTranslator = simpleAdvancement(
                    farOffVoiceRoot,
                    "craft_a_translator",
                    ModItems.MORSE_CODE_DEVICE.get(),
                    Component.translatable("advancements.endlesssands.craft_a_translator.title"),
                    translatedDescription("craft_a_translator", ORANGE),
                    "has_translator",
                    InventoryChangeTrigger.TriggerInstance.hasItems(ModItems.MORSE_CODE_DEVICE.get()),
                    saver,
                    existingFileHelper
            );

            Advancement translatedKill = translation(craftTranslator, "translate_the_message",
                    ModItems.TRANSLATE_MESSAGE_ADVANCEMENT_ICON.get(), saver, existingFileHelper);
            Advancement secondWord = simpleAdvancement(
                    translatedKill,
                    "a_far_off_voice_ii",
                    Items.PAPER,
                    Component.translatable("advancements.endlesssands.a_far_off_voice_ii.title"),
                    replyDescription("a_far_off_voice_ii", COOL_BLUE),
                    "decoded_kill",
                    new ImpossibleTrigger.TriggerInstance(),
                    saver,
                    existingFileHelper
            );
            Advancement translatedThe = translation(secondWord, "translate_the_message_ii",
                    ModItems.TRANSLATE_MESSAGE_II_ADVANCEMENT_ICON.get(), saver, existingFileHelper);
            Advancement thirdWord = simpleAdvancement(
                    translatedThe,
                    "a_far_off_voice_iii",
                    Items.PAPER,
                    Component.translatable("advancements.endlesssands.a_far_off_voice_iii.title"),
                    replyDescription("a_far_off_voice_iii", COOL_BLUE),
                    "decoded_the",
                    new ImpossibleTrigger.TriggerInstance(),
                    saver,
                    existingFileHelper
            );
            Advancement translatedBoss = translation(thirdWord, "translate_the_message_iii",
                    ModItems.TRANSLATE_MESSAGE_III_ADVANCEMENT_ICON.get(), saver, existingFileHelper);
            Advancement fourthWord = simpleAdvancement(
                    translatedBoss,
                    "a_far_off_voice_iv",
                    Items.PAPER,
                    Component.translatable("advancements.endlesssands.a_far_off_voice_iv.title"),
                    replyDescription("a_far_off_voice_iv", PURPLE),
                    "decoded_boss",
                    new ImpossibleTrigger.TriggerInstance(),
                    saver,
                    existingFileHelper
            );

            Advancement slayChampion = Advancement.Builder.advancement()
                    .parent(fourthWord)
                    .display(
                            Items.DIAMOND_SWORD,
                            Component.translatable("advancements.endlesssands.slay_the_champion.title"),
                            colored("Woah I'm surprised there's any of your kind left in that realm, I thought you all evolved into your end.\n", PURPLE)
                                    .append(colored("Defeat any boss\n", ORANGE))
                                    .append(colored(
                                            "I wonder what that strange voice was, should I really be listening to it?",
                                            COOL_BLUE
                                    )),
                            null,
                            FrameType.TASK,
                            true,
                            true,
                            false
                    )
                    .addCriterion(
                            "slain_boss",
                            KilledTrigger.TriggerInstance.playerKilledEntity(
                                    EntityPredicate.Builder.entity().of(Tags.EntityTypes.BOSSES)
                            )
                    )
                    .save(saver, modLoc("slay_the_champion"), existingFileHelper);

            Advancement collectThatFragment = Advancement.Builder.advancement()
                    .parent(slayChampion)
                    .display(Items.NETHER_STAR,
                            Component.translatable("advancements.endlesssands.collect_that_fragment.title"),
                            Component.translatable("advancements.endlesssands.collect_that_fragment.description", bold("fragment"))
                                    .withStyle(style -> style.withColor(PURPLE))
                                    .append(Component.literal("\n"))
                                    .append(Component.translatable("advancements.endlesssands.collect_that_fragment.instructions")
                                            .withStyle(style -> style.withColor(ORANGE))),
                            null, FrameType.TASK, true, true, false)
                    .addCriterion("nether_star", InventoryChangeTrigger.TriggerInstance.hasItems(Items.NETHER_STAR))
                    .addCriterion("elder_eye", InventoryChangeTrigger.TriggerInstance.hasItems(
                            ItemPredicate.Builder.item().of(ModTags.Items.ELDER_EYES).build()))
                    .addCriterion("dragon_egg", InventoryChangeTrigger.TriggerInstance.hasItems(Items.DRAGON_EGG))
                    .requirements(RequirementsStrategy.OR)
                    .save(saver, modLoc("collect_that_fragment"), existingFileHelper);

            Advancement.Builder.advancement()
                    .parent(slayChampion)
                    .display(Items.NETHERITE_SWORD,
                            Component.translatable("advancements.endlesssands.defeat_the_big_three.title"),
                            translatedDescription("defeat_the_big_three", ORANGE),
                            null, FrameType.TASK, true, true, false)
                    .addCriterion("elder_guardian", bossKill(EntityType.ELDER_GUARDIAN))
                    .addCriterion("wither", bossKill(EntityType.WITHER))
                    .addCriterion("ender_dragon", bossKill(EntityType.ENDER_DRAGON))
                    .save(saver, modLoc("defeat_the_big_three"), existingFileHelper);

            Advancement.Builder.advancement()
                    .parent(collectThatFragment)
                    .display(
                            Items.NETHER_STAR,
                            Component.translatable("advancements.endlesssands.collect_fragments.title"),
                            Component.translatable("advancements.endlesssands.collect_fragments.description",
                                    colored("(2 Elder Eyes)", ORANGE), colored("(2 Nether Stars)", ORANGE),
                                    colored("Dragon Egg", ORANGE)).withStyle(style -> style.withColor(PURPLE)),
                            null,
                            FrameType.TASK,
                            true,
                            true,
                            false
                    )
                    .addCriterion("ocean_fragment_1", new ImpossibleTrigger.TriggerInstance())
                    .addCriterion("ocean_fragment_2", new ImpossibleTrigger.TriggerInstance())
                    .addCriterion("nether_fragment_1", new ImpossibleTrigger.TriggerInstance())
                    .addCriterion("nether_fragment_2", new ImpossibleTrigger.TriggerInstance())
                    .addCriterion("dragon_egg", new ImpossibleTrigger.TriggerInstance())
                    .save(saver, modLoc("collect_fragments"), existingFileHelper);

            Advancement firstHeir = simpleAdvancement(
                    slayChampion,
                    "defeat_the_first_heir",
                    Items.DRAGON_HEAD,
                    Component.translatable("advancements.endlesssands.defeat_the_first_heir.title"),
                    Component.translatable("advancements.endlesssands.defeat_the_first_heir.description",
                            colored("the 1st Heir of Herobrine", PURPLE)).withStyle(style -> style.withColor(ORANGE)),
                    "defeated_ender_dragon",
                    KilledTrigger.TriggerInstance.playerKilledEntity(
                            EntityPredicate.Builder.entity().of(EntityType.ENDER_DRAGON)
                    ),
                    saver,
                    existingFileHelper
            );

            Advancement discoverRuins = simpleAdvancement(
                    firstHeir,
                    "discover_ruins",
                    ModBlocks.ZENIONITE_PORTAL_FRAME.get(),
                    Component.translatable("advancements.endlesssands.discover_ruins.title"),
                    translatedDescription("discover_ruins", PURPLE)
                            .append(Component.literal("\n"))
                            .append(Component.translatable("advancements.endlesssands.discover_ruins.instructions")
                                    .withStyle(style -> style.withColor(ORANGE))),
                    "located_battleground_ruins",
                    new ImpossibleTrigger.TriggerInstance(),
                    saver,
                    existingFileHelper
            );

            Advancement goToRuins = simpleAdvancement(
                    discoverRuins, "go_to_ruins", ModBlocks.ZENIONITE_PORTAL_FRAME.get(),
                    Component.translatable("advancements.endlesssands.go_to_ruins.title"),
                    Component.translatable("advancements.endlesssands.go_to_ruins.description", "x", "z")
                            .withStyle(style -> style.withColor(ORANGE)),
                    "reached_ruins", new ImpossibleTrigger.TriggerInstance(), saver, existingFileHelper
            );

            Advancement restoreBattlegrounds = Advancement.Builder.advancement()
                    .parent(goToRuins)
                    .display(Items.SANDSTONE_STAIRS,
                            Component.translatable("advancements.endlesssands.restore_the_battlegrounds.title"),
                            translatedDescription("restore_the_battlegrounds", PURPLE)
                                    .append(Component.literal("\n"))
                                    .append(Component.translatable("advancements.endlesssands.restore_the_battlegrounds.instructions",
                                                    Component.translatable("advancements.endlesssands.restore_the_battlegrounds.liquid_lines_stairs")
                                                            .withStyle(style -> style.withItalic(true)))
                                            .withStyle(style -> style.withColor(ORANGE))),
                            null, FrameType.TASK, true, true, false)
                    .addCriterion("discovered_ruins", new ImpossibleTrigger.TriggerInstance())
                    .save(saver, modLoc("restore_the_battlegrounds"), existingFileHelper);

            simpleAdvancement(
                    restoreBattlegrounds,
                    "free_me",
                    ModItems.PHARAOH_ADVANCEMENT_ICON.get(),
                    // Vanilla tooltip width follows title width; invisible padding gives the ritual instructions more room.
                    Component.translatable("advancements.endlesssands.free_me.title"),
                    Component.translatable("advancements.endlesssands.free_me.description",
                            colored("(an Elder Eye)", ORANGE), colored("(a Nether Star)", ORANGE))
                            .withStyle(style -> style.withColor(PURPLE)),
                    "freed_pharaoh",
                    new ImpossibleTrigger.TriggerInstance(),
                    saver,
                    existingFileHelper
            );

            heatstrokeAdvancement(
                    root,
                    "cant_beat_the_heat",
                    ModItems.CANT_BEAT_THE_HEAT_ADVANCEMENT_ICON,
                    0,
                    saver,
                    existingFileHelper
            );
            heatstrokeAdvancement(
                    root,
                    "too_hot_to_handle",
                    ModItems.TOO_HOT_TO_HANDLE_ADVANCEMENT_ICON,
                    1,
                    saver,
                    existingFileHelper
            );
            heatstrokeAdvancement(
                    root,
                    "the_sun_is_a_deadly_laser",
                    ModItems.THE_SUN_IS_A_DEADLY_LASER_ADVANCEMENT_ICON,
                    2,
                    saver,
                    existingFileHelper
            );
            Advancement scorchedEarth = heatstrokeAdvancement(
                    root,
                    "scorched_earth",
                    ModItems.SCORCHED_EARTH_ADVANCEMENT_ICON,
                    3,
                    saver,
                    existingFileHelper
            );

            Advancement vulture = simpleAdvancement(
                    root,
                    "find_a_vulture",
                    ModItems.VULTURE_ADVANCEMENT_ICON.get(),
                    Component.translatable("advancements.endlesssands.find_a_vulture.title"),
                    colored("Chickens... or maybe parrots... evolved into these scavengers of the desert\n", PURPLE)
                            .append(colored("Locate a vulture...", ORANGE))
                            .append(colored(" maybe consider ", COOL_BLUE))
                            .append(coloredItalic("following it", COOL_BLUE)),
                    "look_at_vulture",
                    new ImpossibleTrigger.TriggerInstance(),
                    saver,
                    existingFileHelper
            );

            Advancement crudTree = simpleAdvancement(
                    vulture,
                    "what_a_cruddy_tree",
                    ModBlocks.CRUD_LOG.get(),
                    Component.translatable("advancements.endlesssands.what_a_cruddy_tree.title"),
                    colored("The sun's heat bearing down has turned this tree into practically charcoal\n", PURPLE)
                            .append(colored("Locate a crud tree\n", ORANGE))
                            .append(colored(
                                    "I wonder how the vultures would react to their nest being destroyed/stolen?",
                                    COOL_BLUE
                            )),
                    "located_crud_tree",
                    PlayerTrigger.TriggerInstance.located(
                            LocationPredicate.Builder.location()
                                    .setStructure(ModStructures.CRUD_TREE)
                                    .build()
                    ),
                    saver,
                    existingFileHelper
            );

            simpleAdvancement(
                    crudTree,
                    "what_goes_up_mustnt_come_down",
                    ModItems.FLOATING_ISLAND_ADVANCEMENT_ICON.get(),
                    Component.translatable("advancements.endlesssands.what_goes_up_mustnt_come_down.title"),
                    colored("Seems some of the land managed to escape the ", PURPLE)
                            .append(Component.literal("Pharaoh's grasp")
                                    .withStyle(style -> style.withItalic(true)))
                            .append(Component.literal("\n"))
                            .append(colored("Locate a floating island\n", ORANGE))
                            .append(colored(
                                    "These twigs seem mighty useful. Alas, only half as useful as the stuff we could find ",
                                    COOL_BLUE
                            ))
                            .append(coloredItalic("up there", COOL_BLUE)),
                    "located_floating_island",
                    PlayerTrigger.TriggerInstance.located(
                            LocationPredicate.Builder.location()
                                    .setStructure(ModStructures.FLOATING_ISLAND)
                                    .build()
                    ),
                    saver,
                    existingFileHelper
            );

            Advancement.Builder.advancement()
                    .parent(scorchedEarth)
                    .display(
                            ModItems.TWIG_HAT.get(),
                            Component.translatable("advancements.endlesssands.craft_yourself_some_twig_headgear.title"),
                            colored("Craft a twig hat or twig visor", ORANGE),
                            null,
                            FrameType.TASK,
                            true,
                            true,
                            false
                    )
                    .addCriterion(
                            "crafted_twig_hat",
                            RecipeCraftedTrigger.TriggerInstance.craftedItem(modLoc("twig_hat"))
                    )
                    .addCriterion(
                            "crafted_twig_visor",
                            RecipeCraftedTrigger.TriggerInstance.craftedItem(modLoc("twig_visor"))
                    )
                    .requirements(RequirementsStrategy.OR)
                    .save(saver, modLoc("craft_yourself_some_twig_headgear"), existingFileHelper);

            Advancement guardUp = simpleAdvancement(
                    vulture,
                    "guard_up",
                    ModItems.ARM_GUARD.get(),
                    Component.translatable("advancements.endlesssands.guard_up.title"),
                    colored("Craft an arm guard from vulture leather and twigs", ORANGE),
                    "crafted_arm_guard",
                    RecipeCraftedTrigger.TriggerInstance.craftedItem(modLoc("arm_guard")),
                    saver,
                    existingFileHelper
            );

            Advancement newBestFriend = Advancement.Builder.advancement()
                    .parent(guardUp)
                    .display(
                            ModItems.ARM_GUARD.get(),
                            Component.translatable("advancements.endlesssands.new_best_friend.title"),
                            colored("Tame yourself a loyal avian companion... just make sure you've got the proper ", ORANGE)
                                    .append(Component.literal("gear").withStyle(style -> style.withItalic(true)))
                                    .append(Component.literal(" to do so first")),
                            null,
                            FrameType.TASK,
                            true,
                            true,
                            false
                    )
                    .addCriterion(
                            "tamed_vulture",
                            TameAnimalTrigger.TriggerInstance.tamedAnimal(
                                    EntityPredicate.Builder.entity().of(ModEntities.VULTURE.get()).build()
                            )
                    )
                    .save(saver, modLoc("new_best_friend"), existingFileHelper);

            simpleAdvancement(
                    newBestFriend,
                    "the_ruins_of_the_oldworld",
                    ModItems.OLDWORLD_SCROLL.get(),
                    Component.translatable("advancements.endlesssands.the_ruins_of_the_oldworld.title"),
                    colored("Your loyal avian friend can lead you there... just don't get your hopes up on what you will find.", PURPLE)
                            .append(colored("\nFind the remains of an Oldworld village", ORANGE)),
                    "located_remains_of_a_village",
                    PlayerTrigger.TriggerInstance.located(
                            LocationPredicate.Builder.location()
                                    .setStructure(ModStructures.REMAINS_OF_A_VILLAGE)
                                    .build()
                    ),
                    saver,
                    existingFileHelper
            );
        }

        private static Advancement translation(Advancement parent, String path, Item icon,
                                               Consumer<Advancement> saver, ExistingFileHelper files) {
            return simpleAdvancement(parent, path, icon,
                    Component.translatable("advancements.endlesssands." + path + ".title"),
                    translatedDescription(path, ORANGE),
                    "translated_message", new ImpossibleTrigger.TriggerInstance(), saver, files);
        }

        private static Component replyDescription(String path, TextColor color) {
            return translatedDescription(path, color).append("\n")
                    .append(Component.translatable("advancements.endlesssands." + path + ".instructions")
                            .withStyle(style -> style.withColor(ORANGE)));
        }

        private static Advancement simpleAdvancement(
                Advancement parent,
                String id,
                ItemLike icon,
                Component title,
                Component description,
                String criterionName,
                CriterionTriggerInstance criterion,
                Consumer<Advancement> saver,
                ExistingFileHelper existingFileHelper
        ) {
            return Advancement.Builder.advancement()
                    .parent(parent)
                    .display(
                            icon,
                            title,
                            description,
                            null,
                            FrameType.TASK,
                            true,
                            true,
                            false
                    )
                    .addCriterion(criterionName, criterion)
                    .save(saver, modLoc(id), existingFileHelper);
        }

        private static Advancement heatstrokeAdvancement(
                Advancement parent,
                String id,
                RegistryObject<Item> icon,
                int tier,
                Consumer<Advancement> saver,
                ExistingFileHelper existingFileHelper
        ) {
            MobEffectsPredicate.MobEffectInstancePredicate tierPredicate =
                    new MobEffectsPredicate.MobEffectInstancePredicate(
                            MinMaxBounds.Ints.exactly(tier),
                            MinMaxBounds.Ints.ANY,
                            null,
                            null
                    );

            return Advancement.Builder.advancement()
                    .parent(parent)
                    .display(
                            icon.get(),
                            heatstrokeTitle(id),
                            heatstrokeDescription(id),
                            null,
                            FrameType.TASK,
                            true,
                            true,
                            false
                    )
                    .addCriterion(
                            "reach_heatstroke_tier_" + (tier + 1),
                            EffectsChangedTrigger.TriggerInstance.hasEffects(
                                    MobEffectsPredicate.effects().and(ModEffects.HEATSTROKE.get(), tierPredicate)
                            )
                    )
                    .save(saver, modLoc(id), existingFileHelper);
        }

        private static Component heatstrokeTitle(String id) {
            MutableComponent title = Component.translatable("advancements.endlesssands." + id + ".title");

            return switch (id) {
                case "cant_beat_the_heat" -> padTitle(title, 6, 2);
                case "too_hot_to_handle" -> padTitle(title, 9, 1);
                case "scorched_earth" -> padTitle(title, 10, 2);
                default -> title;
            };
        }

        private static Component padTitle(MutableComponent title, int normalSpaces, int boldSpaces) {
            // Default-font spaces are 4 px wide, or 5 px when bold.
            return title
                    .append(Component.literal(" ".repeat(normalSpaces)))
                    .append(bold(" ".repeat(boldSpaces)));
        }

        private static Component heatstrokeDescription(String id) {
            return switch (id) {
                case "cant_beat_the_heat" -> colored("Heatstroke, if not treated ", PURPLE)
                        .append(bold("will"))
                        .append(Component.literal(" lead to death:\n"))
                        .append(coloredLine(
                                "Cause",
                                colored("Being out in the sun for over a minute without a full set of sun gear\n", ORANGE),
                                ORANGE
                        ))
                        .append(coloredLine("Effect", colored("Mining Fatigue I\n", ORANGE), ORANGE))
                        .append(coloredLine(
                                "Cure",
                                colored("Get yourself a full set of sun gear... the ", COOL_BLUE)
                                        .append(coloredItalic(
                                                "not implemented yet don't seem to have too much trouble",
                                                COOL_BLUE
                                        )),
                                COOL_BLUE
                        ));
                case "too_hot_to_handle" -> colored("The longer you're in the sun, the ", PURPLE)
                        .append(bold("worse"))
                        .append(Component.literal(" the effect becomes\n"))
                        .append(coloredLine(
                                "Cause",
                                colored(
                                        "Being out in the sun for over 3 minutes without at least 3 pieces of sun gear on\n",
                                        ORANGE
                                ),
                                ORANGE
                        ))
                        .append(coloredLine("Effect", colored("Mining Fatigue I & Slowness I\n", ORANGE), ORANGE))
                        .append(coloredLine(
                                "Cure",
                                colored("Get yourself at least 3 pieces of sun gear... try out some ", COOL_BLUE)
                                        .append(coloredItalic("not implemented yet", COOL_BLUE)),
                                COOL_BLUE
                        ));
                case "the_sun_is_a_deadly_laser" -> colored("They say heatstroke is one of the ", PURPLE)
                        .append(bold("worst"))
                        .append(Component.literal(" ways to go out\n"))
                        .append(coloredLine(
                                "Cause",
                                colored("Being out in the sun for over 5 minutes without at least 2 pieces of sun gear on\n", ORANGE),
                                ORANGE
                        ))
                        .append(coloredLine("Effect", colored("Mining Fatigue I, Slowness I, & Hunger I\n", ORANGE), ORANGE))
                        .append(coloredLine(
                                "Cure",
                                colored("Get yourself just 2 pieces of sun gear... not implemented yet", COOL_BLUE),
                                COOL_BLUE
                        ));
                case "scorched_earth" -> colored("Guess this is the fate that awaits all ", PURPLE)
                        .append(bold("Oldworld"))
                        .append(Component.literal(" creatures\n"))
                        .append(coloredLine(
                                "Cause",
                                colored("Being out in the sun for over 10 minutes without any shade\n", ORANGE),
                                ORANGE
                        ))
                        .append(coloredLine(
                                "Effect",
                                colored("Mining Fatigue I, Slowness I, Hunger I, & a slow, painful death\n", ORANGE),
                                ORANGE
                        ))
                        .append(coloredLine(
                                "Cure",
                                colored("Get some shade, SPF, or equip yourself a ", COOL_BLUE)
                                        .append(coloredItalic("twig hat", COOL_BLUE)),
                                COOL_BLUE
                        ));
                default -> Component.translatable("advancements.endlesssands." + id + ".description");
            };
        }

        private static MutableComponent bold(String text) {
            return Component.literal(text)
                    .withStyle(style -> style.withBold(true));
        }

        private static MutableComponent translatedDescription(String id, TextColor color) {
            return Component.translatable("advancements.endlesssands." + id + ".description")
                    .withStyle(style -> style.withColor(color));
        }

        private static KilledTrigger.TriggerInstance bossKill(EntityType<?> type) {
            return KilledTrigger.TriggerInstance.playerKilledEntity(EntityPredicate.Builder.entity().of(type));
        }

        private static MutableComponent coloredLine(String label, Component text, TextColor color) {
            return Component.literal("")
                    .append(Component.literal(label)
                            .withStyle(style -> style.withColor(color).withBold(true)))
                    .append(Component.literal(": ")
                            .withStyle(style -> style.withColor(color)))
                    .append(text);
        }

        private static MutableComponent colored(String text, TextColor color) {
            return Component.literal(text)
                    .withStyle(style -> style.withColor(color));
        }

        private static MutableComponent coloredItalic(String text, TextColor color) {
            return Component.literal(text)
                    .withStyle(style -> style.withColor(color).withItalic(true));
        }

        private static ResourceLocation modLoc(String path) {
            return ResourceLocation.fromNamespaceAndPath(EndlessSands.MOD_ID, path);
        }
    }
}
