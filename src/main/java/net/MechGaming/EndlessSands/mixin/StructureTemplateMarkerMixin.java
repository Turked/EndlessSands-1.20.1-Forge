package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.block.ModBlocks;
import net.MechGaming.EndlessSands.worldgen.BattlegroundRuinsEditor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(StructureTemplate.class)
public abstract class StructureTemplateMarkerMixin {
    @Inject(method = "processBlockInfos(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/core/BlockPos;"
            + "Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings;"
            + "Ljava/util/List;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;)Ljava/util/List;",
            at = @At("RETURN"), cancellable = true, remap = false, require = 1)
    private static void endlessSands$skipDestructionMarkers(ServerLevelAccessor level, BlockPos origin,
            BlockPos pivot, StructurePlaceSettings settings, List<StructureTemplate.StructureBlockInfo> blocks,
            StructureTemplate template, CallbackInfoReturnable<List<StructureTemplate.StructureBlockInfo>> callback) {
        if (!BattlegroundRuinsEditor.isEnabled() && callback.getReturnValue().stream()
                .anyMatch(block -> block.state().is(ModBlocks.MARKED_STRUCTURE_VOID.get()))) {
            callback.setReturnValue(callback.getReturnValue().stream()
                    .filter(block -> !block.state().is(ModBlocks.MARKED_STRUCTURE_VOID.get())).toList());
        }
    }
}
