package net.MechGaming.EndlessSands.glyph;

import net.MechGaming.EndlessSands.EndlessSands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.Recipe;

public final class CraftingKnowledge {
    public static boolean canUseRecipe(ServerPlayer player, Recipe<?> recipe){
        boolean fromEndlessSands = isEndlessSandsRecipe(recipe);
        return !fromEndlessSands
                || recipe.getId().getPath().equals("morse_code_device")
                || GlyphUnlocks.has(player, Glyph.CRAFTING_KNOWLEDGE);
    }

    private static boolean isEndlessSandsRecipe(Recipe<?> recipe){
        return recipe.getId().getNamespace().equals(EndlessSands.MOD_ID);
    }

    public static void awardRecipes(ServerPlayer player){
        player.awardRecipes(player.serverLevel().getRecipeManager().getRecipes().stream()
                .filter(CraftingKnowledge::isEndlessSandsRecipe)
                .toList());
    }

    // Removes recipes from client who had them before this updateC
    public static void removeLockedRecipes(ServerPlayer player) {
        player.resetRecipes(player.serverLevel().getRecipeManager().getRecipes().stream()
                .filter(recipe -> !canUseRecipe(player, recipe))
                .toList());
    }
}
