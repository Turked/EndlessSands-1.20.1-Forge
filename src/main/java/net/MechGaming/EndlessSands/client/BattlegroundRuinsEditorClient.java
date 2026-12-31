package net.MechGaming.EndlessSands.client;

import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.worldgen.BattlegroundRuinsEditor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.Optional;

@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID, value = Dist.CLIENT)
public final class BattlegroundRuinsEditorClient {
    private static boolean opened;

    private BattlegroundRuinsEditorClient() { }

    @SubscribeEvent
    public static void openEditor(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || opened || !BattlegroundRuinsEditor.isEnabled()) return;
        Minecraft minecraft = Minecraft.getInstance();
        var screen = minecraft.screen;
        if (minecraft.getOverlay() != null
                || !(screen instanceof TitleScreen || screen instanceof AccessibilityOnboardingScreen)) return;
        opened = true;
        String world = BattlegroundRuinsEditor.WORLD;
        if (minecraft.getLevelSource().levelExists(world)) {
            minecraft.createWorldOpenFlows().loadLevel(screen, world);
            return;
        }

        var settings = new LevelSettings(world, GameType.CREATIVE, false,
                Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
        minecraft.createWorldOpenFlows().createFreshLevel(world, settings, new WorldOptions(0L, false, false),
                registry -> {
                    var biome = registry.registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.THE_VOID);
                    var flat = new FlatLevelGeneratorSettings(Optional.empty(), biome, List.of());
                    flat.getLayersInfo().add(new FlatLayerInfo(1, Blocks.AIR));
                    flat.updateLayers();
                    return WorldPresets.createNormalWorldDimensions(registry)
                            .replaceOverworldGenerator(registry, new FlatLevelSource(flat));
                });
    }
}
