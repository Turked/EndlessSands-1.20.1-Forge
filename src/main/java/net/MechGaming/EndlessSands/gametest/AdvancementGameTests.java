package net.MechGaming.EndlessSands.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.serialization.Lifecycle;
import io.netty.buffer.Unpooled;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.advancement.AdvancementType;
import net.MechGaming.EndlessSands.advancement.QuestAdvancementVisibility;
import net.MechGaming.EndlessSands.entity.ModEntities;
import net.MechGaming.EndlessSands.event.ModEvents;
import net.MechGaming.EndlessSands.item.ModItems;
import net.MechGaming.EndlessSands.util.ExpandedInventoryHelper;
import net.MechGaming.EndlessSands.util.FarOffVoiceQuest;
import net.MechGaming.EndlessSands.worldgen.dimension.ModDimensions;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementList;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.ImpossibleTrigger;
import net.minecraft.advancements.critereon.KilledTrigger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundUpdateAdvancementsPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.advancements.AdvancementVisibilityEvaluator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@GameTestHolder(EndlessSands.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AdvancementGameTests {
    private AdvancementGameTests() {
    }

    @GameTest(template = "empty")
    public static void endlessSandsDimensionsAreStable(GameTestHelper helper) {
        var dimensions = helper.getLevel().getServer().registryAccess().registryOrThrow(Registries.LEVEL_STEM);
        helper.assertTrue(dimensions.containsKey(ModDimensions.ENDLESS_SANDS_LEVEL_STEM)
                        && dimensions.containsKey(ModDimensions.PRISON_REALM_LEVEL_STEM),
                "The stability check needs both custom dimensions");
        helper.assertTrue(new WorldDimensions(dimensions).bake(dimensions).lifecycle() == Lifecycle.stable(),
                "The base game and Endless Sands dimensions still caused the experimental lifecycle");
        var foreign = new MappedRegistry<LevelStem>(Registries.LEVEL_STEM, Lifecycle.stable());
        var overworld = dimensions.getOrThrow(LevelStem.OVERWORLD);
        foreign.register(ResourceKey.create(Registries.LEVEL_STEM,
                        ResourceLocation.fromNamespaceAndPath("other_mod", "test_dimension")),
                new LevelStem(overworld.type(), overworld.generator()), Lifecycle.stable());
        helper.assertTrue(new WorldDimensions(dimensions).bake(foreign.freeze()).lifecycle() == Lifecycle.experimental(),
                "An unrelated custom dimension lost its experimental classification");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void questChainKeepsFragmentsAboveMainRowAfterSync(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        ModEvents.onDatapackSync(new OnDatapackSyncEvent(server.getPlayerList(), null));

        Advancement root = advancement(helper, "a_far_off_voice");
        Advancement champion = advancement(helper, "slay_the_champion");
        Advancement firstFragment = advancement(helper, "collect_that_fragment");
        Advancement fragments = advancement(helper, "collect_fragments");
        Advancement bigThree = advancement(helper, "defeat_the_big_three");
        Advancement heir = advancement(helper, "defeat_the_first_heir");
        Advancement ruins = advancement(helper, "discover_ruins");
        Advancement goToRuins = advancement(helper, "go_to_ruins");
        Advancement freeMe = advancement(helper, "free_me");
        Advancement restore = advancement(helper, "restore_the_battlegrounds");

        helper.assertTrue(AdvancementType.forId(root.getId()) == AdvancementType.COPPER
                        && AdvancementType.forId(firstFragment.getId()) == AdvancementType.IRON
                        && AdvancementType.forId(fragments.getId()) == AdvancementType.IRON
                        && AdvancementType.forId(champion.getId()) == AdvancementType.GOLD
                        && AdvancementType.forId(bigThree.getId()) == AdvancementType.DIAMOND
                        && AdvancementType.forId(heir.getId()) == AdvancementType.DIAMOND,
                "The champion branch did not use the assigned task ranks");
        helper.assertTrue(root.getDisplay().getIcon().is(Items.PAPER)
                        && root.getDisplay().shouldShowToast() && !root.getDisplay().isHidden(),
                "The first voice quest must have a visible paper-icon advancement toast");
        helper.assertTrue(bigThree.getDisplay().getIcon().is(Items.NETHERITE_SWORD),
                "Defeat the big 3 did not use the Netherite Sword icon");
        helper.assertTrue(restore.getDisplay().getIcon().is(Items.SANDSTONE_STAIRS),
                "Restore the battlegrounds did not use vanilla sandstone stairs");

        helper.assertTrue(champion.getParent() == advancement(helper, "a_far_off_voice_iv") && bigThree.getParent() == champion
                        && firstFragment.getParent() == champion && fragments.getParent() == firstFragment
                        && heir.getParent() == champion && ruins.getParent() == heir
                        && goToRuins.getParent() == ruins && restore.getParent() == goToRuins && freeMe.getParent() == restore,
                "The generated quest parents did not preserve the main chain and fragment branch");

        float mainY = champion.getDisplay().getY();
        helper.assertTrue(champion.getDisplay().getX() == root.getDisplay().getX(),
                "Slay the Champion must start in the first column");
        float nextX = champion.getDisplay().getX();
        for (Advancement quest : new Advancement[]{heir, ruins, goToRuins, restore, freeMe}) {
            nextX += 1.0F;
            helper.assertTrue(quest.getDisplay().getX() == nextX && quest.getDisplay().getY() == mainY,
                    "Main quest " + quest.getId() + " was not in sequence on the champion's row");
        }
        helper.assertTrue(bigThree.getDisplay().getX() == heir.getDisplay().getX()
                        && firstFragment.getDisplay().getX() == bigThree.getDisplay().getX()
                        && firstFragment.getDisplay().getY() == mainY - 2.0F
                        && fragments.getDisplay().getX() == firstFragment.getDisplay().getX() + 1.0F
                        && fragments.getDisplay().getY() == firstFragment.getDisplay().getY()
                        && bigThree.getDisplay().getY() == mainY - 1.0F,
                "The fragment branch did not follow the champion on the row above the Big 3");
        helper.assertTrue(freeMe.getDisplay().getIcon().is(ModItems.PHARAOH_ADVANCEMENT_ICON.get()),
                "Free Me did not use the Pharaoh character icon");
        helper.assertTrue(freeMe.getDisplay().getTitle().getSiblings().isEmpty(),
                "Free Me has text appended to its translated title");
        Advancement secondWord = advancement(helper, "a_far_off_voice_ii");
        Advancement thirdWord = advancement(helper, "a_far_off_voice_iii");
        Advancement fourthWord = advancement(helper, "a_far_off_voice_iv");
        Advancement translator = advancement(helper, "craft_a_translator");
        Advancement translateKill = advancement(helper, "translate_the_message");
        Advancement translateThe = advancement(helper, "translate_the_message_ii");
        Advancement translateBoss = advancement(helper, "translate_the_message_iii");
        Advancement parent = root;
        float voiceX = root.getDisplay().getX();
        for (Advancement quest : new Advancement[]{translator, translateKill, secondWord, translateThe,
                thirdWord, translateBoss, fourthWord}) {
            helper.assertTrue(quest.getParent() == parent, "Incorrect prerequisite for " + quest.getId());
            parent = quest;
            voiceX += 1.0F;
            helper.assertTrue(quest.getDisplay().getX() == voiceX
                            && quest.getDisplay().getY() == root.getDisplay().getY()
                            && quest.getDisplay().getY() == mainY + 1.0F,
                    "The translator was not between I and II on the conversation's row");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void translatorAllowsBlockInteractionBeforeKeying(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = conversationPlayer(helper, new ArrayList<>());
        var support = new BlockPos(2, 1, 2);
        var button = support.above();
        helper.setBlock(support, Blocks.STONE);
        var buttonState = Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.FLOOR);
        var buttonPos = helper.absolutePos(button);
        var buttonHit = new BlockHitResult(Vec3.atCenterOf(buttonPos), Direction.UP, buttonPos, false);
        var supportPos = helper.absolutePos(support);
        var supportHit = new BlockHitResult(Vec3.atCenterOf(supportPos), Direction.UP, supportPos, false);

        for (InteractionHand hand : InteractionHand.values()) {
            helper.setBlock(button, buttonState);
            var translator = new ItemStack(ModItems.MORSE_CODE_DEVICE.get());
            player.setItemInHand(hand, translator);
            helper.assertTrue(player.gameMode.useItemOn(player, level, translator, hand, buttonHit).consumesAction()
                            && helper.getBlockState(button).getValue(ButtonBlock.POWERED) && !player.isUsingItem(),
                    "The translator intercepted a button click in " + hand);
            helper.assertTrue(!player.gameMode.useItemOn(player, level, translator, hand, supportHit).consumesAction(),
                    "The translator intercepted the block interaction fallback in " + hand);
            helper.assertTrue(player.gameMode.useItem(player, level, translator, hand).consumesAction()
                            && player.isUsingItem() && player.getUsedItemHand() == hand,
                    "The translator could not key a tone when aiming at an ordinary block in " + hand);
            player.releaseUsingItem();
            player.setItemInHand(hand, ItemStack.EMPTY);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void morseConversationRevealsChampionWithoutAwardingBossKill(GameTestHelper helper) {
        List<String> messages = new ArrayList<>();
        ServerPlayer player = conversationPlayer(helper, messages);
        Advancement root = advancement(helper, "a_far_off_voice");
        Advancement second = advancement(helper, "a_far_off_voice_ii");
        Advancement third = advancement(helper, "a_far_off_voice_iii");
        Advancement fourth = advancement(helper, "a_far_off_voice_iv");
        Advancement translator = advancement(helper, "craft_a_translator");
        Advancement champion = advancement(helper, "slay_the_champion");
        try {
            FarOffVoiceQuest.queueGreeting(player);
            player.tickCount = 100;
            FarOffVoiceQuest.tick(player);
            helper.assertTrue(messages.isEmpty() && !player.getAdvancements().getOrStartProgress(root).isDone(),
                    "The first advancement or clue appeared before the client acknowledged joining");
            FarOffVoiceQuest.joinedWorld(player);
            player.tickCount = 139;
            FarOffVoiceQuest.tick(player);
            helper.assertTrue(messages.isEmpty(), "The first toast did not wait for the join grace period");
            player.tickCount = 140;
            FarOffVoiceQuest.tick(player);
            helper.assertTrue(messages.equals(List.of("<A Far Off Voice> -.- .. .-.. .-..")),
                    "The first-join clue was missing, incorrectly prefixed, or repeated");
            helper.assertTrue(visibleQuests(root, player).equals(Set.of(root, translator)),
                    "A new player's quest tab did not reveal just the first clue and optional translator");

            FarOffVoiceQuest.answer(player, "boss");
            FarOffVoiceQuest.answer(player, "the");
            FarOffVoiceQuest.answer(player, "skill and killing");
            helper.assertTrue(!player.getAdvancements().getOrStartProgress(second).isDone(),
                    "Out-of-order chat or a word fragment incorrectly advanced the conversation");
            FarOffVoiceQuest.answer(player, "KILL");
            helper.assertTrue(!player.getAdvancements().getOrStartProgress(second).isDone(),
                    "Chat bypassed the translator prerequisite");
            equipTranslator(player);
            Advancement translateKill = advancement(helper, "translate_the_message");
            Advancement translateThe = advancement(helper, "translate_the_message_ii");
            Advancement translateBoss = advancement(helper, "translate_the_message_iii");
            FarOffVoiceQuest.translated(player, "XK I L LY");
            helper.assertTrue(player.getAdvancements().getOrStartProgress(translateKill).isDone()
                            && visibleQuests(root, player).contains(second),
                    "Translating KILL with spaces did not reveal the second voice quest");
            FarOffVoiceQuest.answer(player, "I think it means KILL!");
            FarOffVoiceQuest.answer(player, "Kill");
            helper.assertTrue(player.getAdvancements().getOrStartProgress(second).isDone()
                            && !player.getAdvancements().getOrStartProgress(third).isDone()
                            && visibleQuests(root, player).equals(Set.of(root, translator, translateKill, second, translateThe)),
                    "Decoding Kill did not reveal only the second conversation node");
            FarOffVoiceQuest.disconnected(player);
            FarOffVoiceQuest.queueGreeting(player);
            FarOffVoiceQuest.joinedWorld(player);
            player.tickCount += 40;
            FarOffVoiceQuest.tick(player);
            FarOffVoiceQuest.tick(player);
            helper.assertTrue(messages.get(messages.size() - 1).equals("<A Far Off Voice> - .... ."),
                    "Rejoining did not repeat the latest undecoded clue");
            FarOffVoiceQuest.answer(player, "another");
            helper.assertTrue(!player.getAdvancements().getOrStartProgress(third).isDone(),
                    "The letters 'the' inside another word counted as an answer");
            FarOffVoiceQuest.translated(player, "TMT H EX");
            helper.assertTrue(player.getAdvancements().getOrStartProgress(translateThe).isDone(),
                    "A correct THE translation surrounded by other letters failed to award the advancement");
            FarOffVoiceQuest.answer(player, "Is THE the next word?");
            FarOffVoiceQuest.answer(player, "the");
            helper.assertTrue(messages.equals(List.of("<A Far Off Voice> -.- .. .-.. .-..",
                            "<A Far Off Voice> - .... .", "<A Far Off Voice> - .... .",
                            "<A Far Off Voice> -... --- ... ...")),
                    "The conversation did not send exactly one clue for Kill, The, and Boss");
            helper.assertTrue(visibleQuests(root, player).equals(Set.of(root, translator, translateKill, second, translateThe, third, translateBoss))
                            && !player.getAdvancements().getOrStartProgress(fourth).isDone(),
                    "Reading the Boss clue revealed the champion before actually decoding it");
            FarOffVoiceQuest.answer(player, "embossed and bosses");
            helper.assertTrue(!player.getAdvancements().getOrStartProgress(fourth).isDone(),
                    "A fragment of another word incorrectly counted as decoding Boss");
            FarOffVoiceQuest.translated(player, "XB O S SY");
            FarOffVoiceQuest.answer(player, "It says kill the BOSS!");
            FarOffVoiceQuest.answer(player, "boss");
            helper.assertTrue(player.getAdvancements().getOrStartProgress(fourth).isDone()
                            && visibleQuests(root, player).equals(Set.of(root, translator, translateKill, second, translateThe, third, translateBoss, fourth, champion)),
                    "Decoding Boss did not finish the conversation and reveal the unearned champion quest");
            helper.assertTrue(!player.getAdvancements().getOrStartProgress(champion).isDone()
                            && !champion.getDisplay().isHidden(),
                    "Decoding the clue either awarded a boss kill or left the revealed quest hidden on the client");
            helper.assertTrue(visibleQuests(advancement(helper, "what_have_i_done"), player).isEmpty(),
                    "The dimension quest tab was exposed before entering the dimension");
            int messagesAfterCompletion = messages.size();
            FarOffVoiceQuest.greet(player);
            FarOffVoiceQuest.disconnected(player);
            FarOffVoiceQuest.queueGreeting(player);
            FarOffVoiceQuest.joinedWorld(player);
            player.tickCount += 40;
            FarOffVoiceQuest.tick(player);
            FarOffVoiceQuest.tick(player);
            helper.assertTrue(messages.size() == messagesAfterCompletion,
                    "Rejoining repeated a Morse clue after the entire conversation was decoded");
        } finally {
            FarOffVoiceQuest.disconnected(player);
            player.getAdvancements().stopListening();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void translatorRecipeUnlocksFromTheFirstClueRatherThanIngredients(GameTestHelper helper) {
        List<String> messages = new ArrayList<>();
        ServerPlayer player = conversationPlayer(helper, messages);
        ResourceLocation recipeId = ResourceLocation.fromNamespaceAndPath(EndlessSands.MOD_ID, "morse_code_device");
        try {
            var recipe = player.server.getRecipeManager().byKey(recipeId).orElse(null);
            helper.assertTrue(recipe != null, "The translator recipe failed to load");
            helper.assertTrue(List.of(advancement(helper, "a_far_off_voice").getRewards().getRecipes())
                            .contains(recipeId),
                    "Voice I did not grant the translator recipe as an advancement reward");
            int slot = 0;
            for (var item : List.of(Items.IRON_INGOT, Items.REDSTONE, Items.NOTE_BLOCK)) {
                ItemStack ingredient = new ItemStack(item);
                player.getInventory().setItem(slot++, ingredient);
                CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), ingredient);
                helper.assertTrue(!player.getRecipeBook().contains(recipeId),
                        "A recipe ingredient unlocked the translator before the first message");
            }
            FarOffVoiceQuest.greet(player);
            helper.assertTrue(messages.equals(List.of("<A Far Off Voice> -.- .. .-.. .-.."))
                            && player.getRecipeBook().contains(recipeId),
                    "Receiving the first clue did not unlock the translator recipe");
        } finally {
            FarOffVoiceQuest.disconnected(player);
            player.getAdvancements().stopListening();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void completedVoiceConversationRepairsAnOlderRecipeBookOnRejoin(GameTestHelper helper) {
        List<String> messages = new ArrayList<>();
        ServerPlayer player = conversationPlayer(helper, messages);
        ResourceLocation recipeId = ResourceLocation.fromNamespaceAndPath(EndlessSands.MOD_ID, "morse_code_device");
        try {
            FarOffVoiceQuest.greet(player);
            equipTranslator(player);
            translateAndAnswer(player, "kill");
            translateAndAnswer(player, "the");
            translateAndAnswer(player, "boss");
            var recipe = player.server.getRecipeManager().byKey(recipeId).orElseThrow();
            player.resetRecipes(List.of(recipe));
            helper.assertTrue(!player.getRecipeBook().contains(recipeId),
                    "The migration check did not remove the recipe from the older player's book");
            messages.clear();
            FarOffVoiceQuest.disconnected(player);
            FarOffVoiceQuest.queueGreeting(player);
            FarOffVoiceQuest.joinedWorld(player);
            player.tickCount += 40;
            FarOffVoiceQuest.tick(player);
            helper.assertTrue(player.getRecipeBook().contains(recipeId) && messages.isEmpty(),
                    "Rejoin failed to restore the recipe or repeated an already decoded clue");
        } finally {
            FarOffVoiceQuest.disconnected(player);
            player.getAdvancements().stopListening();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void translatorInventoryQuestRequiresTheDevice(GameTestHelper helper) {
        ServerPlayer player = conversationPlayer(helper, new ArrayList<>());
        try {
            FarOffVoiceQuest.greet(player);
            Advancement translator = advancement(helper, "craft_a_translator");
            var progress = player.getAdvancements().getOrStartProgress(translator);
            helper.assertTrue(translator.getDisplay().getIcon().is(ModItems.MORSE_CODE_DEVICE.get()),
                    "Craft a translator did not show the translator item");
            ItemStack iron = new ItemStack(Items.IRON_INGOT);
            player.getInventory().setItem(0, iron);
            CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), iron);
            helper.assertTrue(!progress.isDone(), "A recipe ingredient incorrectly completed Craft a translator");
            ItemStack device = new ItemStack(ModItems.MORSE_CODE_DEVICE.get());
            player.getInventory().setItem(1, device);
            CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), device);
            helper.assertTrue(progress.isDone(), "Receiving a translator in the inventory did not complete its quest");
            helper.assertTrue(!player.getAdvancements().getOrStartProgress(
                            advancement(helper, "a_far_off_voice_ii")).isDone(),
                    "Obtaining the translator incorrectly decoded the first clue");
            helper.assertTrue(visibleQuests(advancement(helper, "a_far_off_voice"), player)
                            .equals(Set.of(advancement(helper, "a_far_off_voice"), translator,
                                    advancement(helper, "translate_the_message"))),
                    "Crafting a translator did not reveal just the first translation");
        } finally {
            FarOffVoiceQuest.disconnected(player);
            player.getAdvancements().stopListening();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void failedPreparedArrivalDoesNotAwardDimensionQuest(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        helper.assertTrue(server.getLevel(ModDimensions.ENDLESS_SANDS_LEVEL) != null,
                "The Endless Sands dimension failed to load for the arrival check");
        BlockPos preparedSpawn = new BlockPos(10, 80, 10);
        int[] teleportAttempts = {0};
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "BlockedArrivalTest")) {
            @Override
            public void teleportTo(ServerLevel destination, double x, double y, double z, float yaw, float pitch) {
                teleportAttempts[0]++;
                helper.assertTrue(destination.dimension().equals(ModDimensions.ENDLESS_SANDS_LEVEL)
                                && x == 10.5D && y == 80.0D && z == 10.5D,
                        "The ritual did not use its already prepared arrival position");
                // Simulate a dimension-travel hook rejecting the transfer.
            }
        };
        player.connection = new ServerGamePacketListenerImpl(server,
                new Connection(PacketFlow.SERVERBOUND), player);
        try {
            helper.assertTrue(!ModEvents.enterEndlessSands(player, preparedSpawn) && teleportAttempts[0] == 1,
                    "A canceled prepared arrival was reported as successful");
            helper.assertTrue(!player.getAdvancements().getOrStartProgress(
                            advancement(helper, "what_have_i_done")).isDone()
                            && !ExpandedInventoryHelper.isUnlocked(player),
                    "A canceled arrival unlocked the dimension advancement or expanded inventory");
        } finally {
            player.getAdvancements().stopListening();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void bossKillUnlocksChampionWithoutSolvingConversation(GameTestHelper helper) {
        ServerPlayer player = conversationPlayer(helper, new ArrayList<>());
        try {
            FarOffVoiceQuest.greet(player);
            var championTrigger = (KilledTrigger.TriggerInstance) advancement(helper, "slay_the_champion")
                    .getCriteria().get("slain_boss").getTrigger();
            for (EntityType<?> bossType : List.of(EntityType.WITHER, EntityType.ENDER_DRAGON,
                    EntityType.ELDER_GUARDIAN, ModEntities.PHARAOH.get())) {
                var boss = bossType.create(helper.getLevel());
                helper.assertTrue(boss != null && championTrigger.matches(player,
                                EntityPredicate.createContext(player, boss),
                                helper.getLevel().damageSources().playerAttack(player)),
                        "The champion quest did not accept boss " + EntityType.getKey(bossType));
            }
            var zombie = EntityType.ZOMBIE.create(helper.getLevel());
            helper.assertTrue(zombie != null && !championTrigger.matches(player,
                            EntityPredicate.createContext(player, zombie),
                            helper.getLevel().damageSources().playerAttack(player)),
                    "An ordinary mob incorrectly counted as a champion");
            var dragon = EntityType.ENDER_DRAGON.create(helper.getLevel());
            helper.assertTrue(dragon != null, "The boss criterion test could not create an Ender Dragon");
            CriteriaTriggers.PLAYER_KILLED_ENTITY.trigger(player, dragon,
                    helper.getLevel().damageSources().playerAttack(player));
            Advancement root = advancement(helper, "a_far_off_voice");
            Advancement champion = advancement(helper, "slay_the_champion");
            Advancement heir = advancement(helper, "defeat_the_first_heir");
            Advancement lastMessage = advancement(helper, "a_far_off_voice_iv");
            helper.assertTrue(player.getAdvancements().getOrStartProgress(champion).isDone()
                            && player.getAdvancements().getOrStartProgress(heir).isDone()
                            && !player.getAdvancements().getOrStartProgress(lastMessage).isDone(),
                    "A real boss kill incorrectly depended on completing the Morse conversation");
            Set<Advancement> visible = visibleQuests(root, player);
            helper.assertTrue(visible.equals(Set.of(root, advancement(helper, "craft_a_translator"), champion, heir,
                            advancement(helper, "collect_that_fragment"), advancement(helper, "defeat_the_big_three"),
                            advancement(helper, "discover_ruins"))),
                    "Finishing the bosses did not reveal both completed tasks and exactly their next steps");

            var update = roundTrip(new ClientboundUpdateAdvancementsPacket(
                    false, syncedQuests(root, player), Set.of(), Map.of()));
            var clientTree = new AdvancementList();
            clientTree.add(update.getAdded());
            helper.assertTrue(visible.stream().allMatch(quest -> clientTree.get(quest.getId()) != null),
                    "An earned quest or its next step could not be built from the synced advancement tree");
        } finally {
            player.getAdvancements().stopListening();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void queuedMorseReplyWaitsUntilAfterPlayerChat(GameTestHelper helper) {
        List<String> messages = new ArrayList<>();
        ServerPlayer player = conversationPlayer(helper, messages);
        FarOffVoiceQuest.greet(player);
        equipTranslator(player);
        FarOffVoiceQuest.translated(player, "KILL");
        messages.add("<MorseQuestTest> The word is kill.");
        FarOffVoiceQuest.queueAnswer(player, "The word is kill.");
        FarOffVoiceQuest.tick(player);
        helper.assertTrue(messages.size() == 2, "The voice replied in the player's chat broadcast tick");
        helper.runAfterDelay(2, () -> {
            try {
                FarOffVoiceQuest.tick(player);
                helper.assertTrue(messages.equals(List.of("<A Far Off Voice> -.- .. .-.. .-..",
                                "<MorseQuestTest> The word is kill.", "<A Far Off Voice> - .... .")),
                        "The queued voice response was missing or appeared before the player's message");
                helper.succeed();
            } finally {
                FarOffVoiceQuest.disconnected(player);
                player.getAdvancements().stopListening();
            }
        });
    }

    @GameTest(template = "empty")
    public static void everySavedQuestRevealsItselfAndItsNextSteps(GameTestHelper helper) throws IOException {
        var server = helper.getLevel().getServer();
        var manager = server.getAdvancements();
        var quests = manager.getAllAdvancements().stream()
                .filter(quest -> EndlessSands.MOD_ID.equals(quest.getId().getNamespace()) && quest.getDisplay() != null)
                .toList();
        helper.assertTrue(quests.stream().map(quest -> quest.getRoot()).distinct().count() >= 2,
                "The save regression did not load both quest trees");

        var player = conversationPlayer(helper, new ArrayList<>());
        List<ClientboundUpdateAdvancementsPacket> updates = new ArrayList<>();
        player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player) {
            @Override
            public void send(Packet<?> packet) {
                if (packet instanceof ClientboundUpdateAdvancementsPacket update) updates.add(update);
            }
        };
        var file = server.getWorldPath(LevelResource.ROOT).resolve("quest-visibility-" + player.getUUID() + ".json");
        var saved = new PlayerAdvancements(server.getFixerUpper(), server.getPlayerList(), manager, file, player);
        try {
            for (Advancement earned : quests) {
                // Simulate an existing save in which this is the only quest the player earned.
                Files.deleteIfExists(file);
                saved.reload(manager);
                AdvancementProgress earnedProgress = saved.getOrStartProgress(earned);
                earned.getCriteria().keySet().forEach(earnedProgress::grantProgress);
                saved.save();

                updates.clear();
                saved.reload(manager);
                saved.flushDirty(player);
                helper.assertTrue(updates.size() == 1 && updates.get(0).shouldReset(),
                        "The initial sync was missing for saved quest " + earned.getId());
                ClientboundUpdateAdvancementsPacket update = roundTrip(updates.get(0));
                var clientTree = new AdvancementList();
                clientTree.add(update.getAdded());
                Map<ResourceLocation, AdvancementProgress> clientProgress = update.getProgress();
                for (var entry : clientProgress.entrySet()) {
                    Advancement quest = clientTree.get(entry.getKey());
                    helper.assertTrue(quest != null, "The client could not build advancement " + entry.getKey());
                    entry.getValue().update(quest.getCriteria(), quest.getRequirements());
                }

                Set<ResourceLocation> expected = new HashSet<>();
                expected.add(earned.getId());
                for (Advancement next : earned.getChildren()) {
                    if (next.getDisplay() != null) expected.add(next.getId());
                }
                Advancement root = earned.getRoot();
                if (root.getId().getPath().equals("a_far_off_voice")) expected.add(root.getId());

                Set<ResourceLocation> revealed = new HashSet<>();
                for (Advancement quest : clientTree.getAllAdvancements()) {
                    if (QuestAdvancementVisibility.manages(quest)
                            && QuestAdvancementVisibility.isRevealed(quest, prerequisite -> {
                        AdvancementProgress progress = clientProgress.get(prerequisite.getId());
                        return progress != null && progress.isDone();
                    })) {
                        revealed.add(quest.getId());
                    }
                }
                helper.assertTrue(revealed.equals(expected),
                        "Saved quest " + earned.getId() + " showed " + revealed + " instead of " + expected);
            }
        } finally {
            saved.stopListening();
            player.getAdvancements().stopListening();
            Files.deleteIfExists(file);
        }
        helper.succeed();
    }

    private static ClientboundUpdateAdvancementsPacket roundTrip(ClientboundUpdateAdvancementsPacket update) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            update.write(buffer);
            return new ClientboundUpdateAdvancementsPacket(buffer);
        } finally {
            buffer.release();
        }
    }

    @GameTest(template = "empty")
    public static void firstFragmentAcceptsAnyOneRelicAndRevealsCollection(GameTestHelper helper) {
        for (var item : List.of(Items.NETHER_STAR, ModItems.ELDER_EYE.get(), Items.DRAGON_EGG)) {
            ServerPlayer player = conversationPlayer(helper, new ArrayList<>());
            try {
                Advancement firstFragment = advancement(helper, "collect_that_fragment");
                var progress = player.getAdvancements().getOrStartProgress(firstFragment);
                ItemStack ordinaryItem = new ItemStack(Items.IRON_INGOT);
                player.getInventory().setItem(0, ordinaryItem);
                CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), ordinaryItem);
                helper.assertTrue(!progress.isDone(), "An ordinary item completed Collect that Fragment");

                ItemStack relic = new ItemStack(item);
                player.getInventory().setItem(1, relic);
                CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), relic);
                helper.assertTrue(progress.isDone(), "One " + relic.getDescriptionId() + " did not complete the fragment quest");
                var visible = visibleQuests(advancement(helper, "a_far_off_voice"), player);
                helper.assertTrue(visible.contains(firstFragment)
                                && visible.contains(advancement(helper, "collect_fragments"))
                                && !visible.contains(advancement(helper, "slay_the_champion")),
                        "An early fragment did not reveal its own quest and next step while keeping the boss quest hidden");
                helper.assertTrue(!player.getAdvancements().getOrStartProgress(
                                advancement(helper, "defeat_the_big_three")).isDone(),
                        "Collecting a fragment incorrectly awarded boss kills");
            } finally {
                FarOffVoiceQuest.disconnected(player);
                player.getAdvancements().stopListening();
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void bigThreeAndFragmentsCountDistinctBossesAndFiveItems(GameTestHelper helper) {
        ServerPlayer player = conversationPlayer(helper, new ArrayList<>());
        try {
            Advancement bigThree = advancement(helper, "defeat_the_big_three");
            var bosses = player.getAdvancements().getOrStartProgress(bigThree);
            helper.assertTrue("0/3".equals(bosses.getProgressText()), "Big 3 did not start with a 0/3 counter");
            for (EntityType<?> bossType : List.of(EntityType.WITHER, EntityType.WITHER,
                    EntityType.ELDER_GUARDIAN, EntityType.ENDER_DRAGON)) {
                var boss = bossType.create(helper.getLevel());
                CriteriaTriggers.PLAYER_KILLED_ENTITY.trigger(player, boss,
                        helper.getLevel().damageSources().playerAttack(player));
                if (bossType == EntityType.WITHER) {
                    helper.assertTrue("1/3".equals(bosses.getProgressText()),
                            "Repeated kills of the same boss incorrectly advanced Big 3");
                }
            }
            helper.assertTrue(bosses.isDone(), "Killing each of the Big 3 did not complete the quest");
            var fragments = player.getAdvancements().getOrStartProgress(advancement(helper, "collect_fragments"));
            helper.assertTrue("0/5".equals(fragments.getProgressText()), "Fragments did not start at 0/5");
            player.getInventory().setItem(0, new ItemStack(ModItems.ELDER_EYE.get()));
            player.getInventory().setItem(1, new ItemStack(Items.NETHER_STAR));
            player.tickCount = 5;
            FarOffVoiceQuest.tick(player);
            helper.assertTrue("2/5".equals(fragments.getProgressText()), "One eye and one star did not count as 2/5");
            player.getInventory().setItem(2, new ItemStack(ModItems.ELDER_EYE.get()));
            player.getInventory().setItem(3, new ItemStack(Items.NETHER_STAR));
            player.tickCount = 10;
            FarOffVoiceQuest.tick(player);
            helper.assertTrue("4/5".equals(fragments.getProgressText()), "Split stacks did not count as four fragments");
            player.getInventory().setItem(4, new ItemStack(Items.DRAGON_EGG));
            player.tickCount = 15;
            FarOffVoiceQuest.tick(player);
            helper.assertTrue(fragments.isDone(), "Two eyes, two stars, and an egg did not complete fragments");

            Advancement restore = advancement(helper, "restore_the_battlegrounds");
            helper.assertTrue(!player.getAdvancements().getOrStartProgress(restore).isDone(),
                    "Restore completed before discovering the ruins");
            FarOffVoiceQuest.ruinsHintDelivered(player);
            player.tickCount = 5;
            FarOffVoiceQuest.tick(player);
            helper.assertTrue(FarOffVoiceQuest.needsRuinsArrival(player)
                            && !player.getAdvancements().getOrStartProgress(restore).isDone(),
                    "Receiving the ruins coordinates prematurely completed the journey");
            FarOffVoiceQuest.reachedRuins(player);
            helper.assertTrue(!FarOffVoiceQuest.shouldSendRuinsHint(player),
                    "The ruins chat reminder remained active after arrival");
            player.tickCount = 20;
            FarOffVoiceQuest.tick(player);
            helper.assertTrue(!player.getAdvancements().getOrStartProgress(restore).isDone()
                            && restore.getDisplay().shouldShowToast() && restore.getDisplay().shouldAnnounceChat(),
                    "Restoration must have both notifications and wait for the channels to be repaired");
        } finally {
            FarOffVoiceQuest.disconnected(player);
            player.getAdvancements().stopListening();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void questDescriptionsUseTheirSpeakerAndInstructionColours(GameTestHelper helper) {
        for (Advancement quest : helper.getLevel().getServer().getAdvancements().getAllAdvancements()) {
            if (!quest.getId().getNamespace().equals(EndlessSands.MOD_ID) || quest.getDisplay() == null) {
                continue;
            }
            quest.getDisplay().getDescription().visit((style, text) -> {
                if (!text.isBlank()) {
                    helper.assertTrue(style.getColor() != null
                                    && Set.of(0xFF55FF, 0xFFA500, 0x55D6FF).contains(style.getColor().getValue()),
                            "Quest " + quest.getId() + " contains unclassified description text: " + text);
                }
                return Optional.empty();
            }, Style.EMPTY);
        }
        for (String path : new String[]{"a_far_off_voice", "a_far_off_voice_ii", "a_far_off_voice_iii"}) {
            helper.assertTrue(advancement(helper, path).getDisplay().getDescription()
                            .getStyle().getColor().getValue() == 0x55D6FF,
                    "A Morse quest's player thought was not cyan");
        }
        for (String path : new String[]{"a_far_off_voice_ii", "a_far_off_voice_iii", "a_far_off_voice_iv"}) {
            Component description = advancement(helper, path).getDisplay().getDescription();
            helper.assertTrue(description.getSiblings().size() == 2
                            && description.getSiblings().get(0).getString().equals("\n"),
                    "The Morse reply hint was not placed on its own line");
            Component hint = description.getSiblings().get(1);
            helper.assertTrue(hint.getContents() instanceof TranslatableContents text
                            && text.getKey().equals("advancements.endlesssands." + path + ".instructions")
                            && hint.getStyle().getColor() != null && hint.getStyle().getColor().getValue() == 0xFFA500,
                    "The Morse reply hint was missing or was not orange");
        }
        for (String path : new String[]{"translate_the_message", "translate_the_message_ii", "translate_the_message_iii"}) {
            helper.assertTrue(advancement(helper, path).getDisplay().getDescription().getSiblings().isEmpty(),
                    "A translation quest still showed a chat reply");
        }
        helper.assertTrue(advancement(helper, "a_far_off_voice_iv").getDisplay().getDescription()
                        .getStyle().getColor().getValue() == 0xFF55FF,
                "The final decoded command was not magenta");
        Component restoreDescription = advancement(helper, "restore_the_battlegrounds").getDisplay().getDescription();
        Component instructions = restoreDescription.getSiblings().get(1);
        helper.assertTrue(instructions.getStyle().getColor().getValue() == 0xFFA500
                        && !instructions.getStyle().isItalic(),
                "The restoration instructions were not ordinary orange text");
        helper.assertTrue(instructions.getContents() instanceof TranslatableContents,
                "The restoration instruction stopped using its translation key");
        Object[] instructionArgs = ((TranslatableContents) instructions.getContents()).getArgs();
        helper.assertTrue(instructionArgs.length == 1 && instructionArgs[0] instanceof Component stairs
                        && stairs.getStyle().isItalic(),
                "Only the liquid lines stairs phrase should be italicized in the restoration instruction");
        helper.succeed();
    }

    private static void equipTranslator(ServerPlayer player) {
        var device = new ItemStack(ModItems.MORSE_CODE_DEVICE.get());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, device);
        CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), device);
    }

    private static void translateAndAnswer(ServerPlayer player, String word) {
        FarOffVoiceQuest.translated(player, word);
        FarOffVoiceQuest.answer(player, word);
    }

    private static ServerPlayer conversationPlayer(GameTestHelper helper, List<String> messages) {
        var server = helper.getLevel().getServer();
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "MorseQuestTest")) {
            @Override
            public void sendSystemMessage(Component message) {
                messages.add(message.getString());
            }
        };
        player.connection = new ServerGamePacketListenerImpl(server,
                new Connection(PacketFlow.SERVERBOUND), player);
        return player;
    }

    private static Set<Advancement> visibleQuests(Advancement root, ServerPlayer player) {
        Set<Advancement> visible = syncedQuests(root, player);
        visible.removeIf(quest -> !QuestAdvancementVisibility.isRevealed(quest,
                prerequisite -> player.getAdvancements().getOrStartProgress(prerequisite).isDone()));
        return visible;
    }

    private static Set<Advancement> syncedQuests(Advancement root, ServerPlayer player) {
        Set<Advancement> synced = new HashSet<>();
        // Exercise the actual server evaluator, including the registered visibility mixin.
        AdvancementVisibilityEvaluator.evaluateVisibility(root,
                quest -> player.getAdvancements().getOrStartProgress(quest).isDone(),
                (quest, shown) -> {
                    if (shown) {
                        synced.add(quest);
                    }
                });
        return synced;
    }

    @GameTest(template = "empty")
    public static void firstHeirRequiresEnderDragonRatherThanAnotherBoss(GameTestHelper helper) {
        var criterion = advancement(helper, "defeat_the_first_heir")
                .getCriteria().get("defeated_ender_dragon");
        helper.assertTrue(criterion != null && criterion.getTrigger() instanceof KilledTrigger.TriggerInstance,
                "The first heir quest was not connected to a kill trigger");
        var trigger = (KilledTrigger.TriggerInstance) criterion.getTrigger();
        var level = helper.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(
                UUID.fromString("47756be5-c311-46fd-bd7e-d664668e8d26"), "QuestCriteriaTest"));
        var dragon = EntityType.ENDER_DRAGON.create(level);
        var wither = EntityType.WITHER.create(level);
        helper.assertTrue(dragon != null && wither != null, "Bosses could not be created for the quest check");
        helper.assertTrue(trigger.getCriterion().equals(CriteriaTriggers.PLAYER_KILLED_ENTITY.getId()),
                "The heir quest did not listen for a player kill");
        helper.assertTrue(trigger.matches(player, EntityPredicate.createContext(player, dragon),
                        level.damageSources().playerAttack(player)),
                "Defeating the Ender Dragon did not satisfy the first heir quest");
        helper.assertTrue(!trigger.matches(player, EntityPredicate.createContext(player, wither),
                        level.damageSources().playerAttack(player)),
                "Defeating a Wither incorrectly satisfied the first heir quest");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void ruinsDiscoveryAndFreeMeUseTheirActualCompletionEvents(GameTestHelper helper) {
        var discovery = advancement(helper, "discover_ruins").getCriteria().get("located_battleground_ruins");
        helper.assertTrue(discovery != null && discovery.getTrigger() instanceof ImpossibleTrigger.TriggerInstance,
                "Discover ruins must be awarded when its coordinates are sent");
        var arrival = advancement(helper, "go_to_ruins").getCriteria().get("reached_ruins");
        helper.assertTrue(arrival != null && arrival.getTrigger() instanceof ImpossibleTrigger.TriggerInstance,
                "Go to ruins must be awarded on arrival");

        var freeMe = advancement(helper, "free_me").getCriteria().get("freed_pharaoh");
        helper.assertTrue(freeMe != null && freeMe.getTrigger() instanceof ImpossibleTrigger.TriggerInstance,
                "Free Me must be awarded by the successful Pharaoh ritual, not by entering an unrelated portal");
        helper.succeed();
    }

    private static Advancement advancement(GameTestHelper helper, String path) {
        Advancement advancement = helper.getLevel().getServer().getAdvancements().getAdvancement(
                ResourceLocation.fromNamespaceAndPath(EndlessSands.MOD_ID, path));
        helper.assertTrue(advancement != null && advancement.getDisplay() != null,
                "Generated quest " + path + " failed to load");
        return advancement;
    }
}
