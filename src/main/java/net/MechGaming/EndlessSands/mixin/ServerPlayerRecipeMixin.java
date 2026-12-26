package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.glyph.CraftingKnowledge;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.Collection;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerRecipeMixin {
    @ModifyVariable(method = "awardRecipes", at = @At("HEAD"), argsOnly = true)
    private Collection<Recipe<?>> endlessSands$filterREcipeUnlocks(Collection<Recipe<?>> recipes){
        ServerPlayer player = (ServerPlayer) (Object) this;
        return recipes.stream()
                .filter(recipe -> CraftingKnowledge.canUseRecipe(player, recipe))
                .toList();
    }
}
