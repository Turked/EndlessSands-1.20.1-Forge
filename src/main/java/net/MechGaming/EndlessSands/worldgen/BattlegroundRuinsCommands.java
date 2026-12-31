package net.MechGaming.EndlessSands.worldgen;

import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.event.DragonEggSacrificeEvents;
import net.MechGaming.EndlessSands.fluid.BattlegroundLiquidEvaporation;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID)
public final class BattlegroundRuinsCommands {
    private static final SimpleCommandExceptionType NO_RUINS =
            new SimpleCommandExceptionType(Component.literal("No Battleground Ruins have been generated in this dimension."));
    private static final SimpleCommandExceptionType NO_PORTAL =
            new SimpleCommandExceptionType(Component.literal("The battleground portal layout could not be found."));

    private BattlegroundRuinsCommands() { }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        var battleground = Commands.literal("battleground").requires(source -> source.hasPermission(2))
                .then(Commands.literal("unbury").executes(context -> excavate(context.getSource(), false)))
                .then(Commands.literal("restore").executes(context -> excavate(context.getSource(), true)))
                .then(Commands.literal("reset").executes(context -> reset(context.getSource())));
        event.getDispatcher().register(Commands.literal("endlesssands").then(battleground));
    }

    private static int excavate(CommandSourceStack source, boolean restore)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var level = source.getLevel();
        int changed = BattlegroundBlueprints.excavate(level, nearestSite(source), restore);
        source.sendSuccess(() -> Component.literal((restore ? "Restored" : "Unburied")
                + " the battleground. Changed " + changed + " blocks."), true);
        return changed;
    }

    private static int reset(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var plan = nearestSite(source);
        BlockPos center = new BlockPos(plan.centerX(), plan.floorY(), plan.centerZ());
        if (!DragonEggSacrificeEvents.resetBattleground(source.getLevel(), center, source.getPlayer())) {
            throw NO_PORTAL.create();
        }
        source.sendSuccess(() -> Component.literal("Reset the battleground to before the dragon egg sacrifice."), true);
        return 1;
    }

    private static BattlegroundJourneyData.Plan nearestSite(CommandSourceStack source)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var level = source.getLevel();
        BlockPos position = BlockPos.containing(source.getPosition());
        var quest = BattlegroundJourneyData.currentPlan(level);
        if (!BattlegroundJourneyEvents.isSiteReady(level)) quest = null;
        var command = BattlegroundLiquidEvaporation.nearestCommandPortal(level, position).orElse(null);
        if (command != null && (quest == null || command.distSqr(position)
                < new BlockPos(quest.centerX(), quest.floorY(), quest.centerZ()).distSqr(position))) {
            quest = BattlegroundBlueprints.commandPlan(command);
        }
        if (quest == null) throw NO_RUINS.create();

        return quest;
    }
}
