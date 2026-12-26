package net.MechGaming.EndlessSands.mixin;

import net.MechGaming.EndlessSands.worldgen.BattletowerEditor;
import net.MechGaming.EndlessSands.worldgen.structure.BattlegroundRuinsStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundSetStructureBlockPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

public final class BattletowerEditorMixins {
    private BattletowerEditorMixins() { }

    @Mixin(StructureBlockEntity.class)
    public static abstract class StructureBlock {
        @ModifyArg(method = "load", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(III)I"),
                index = 2, require = 6)
        private int endlessSands$editSize(int maximum) {
            return BattletowerEditor.isEnabled() ? 127 : maximum;
        }

        @Inject(method = "saveStructure(Z)Z", at = @At("RETURN"), cancellable = true)
        private void endlessSands$exportTower(boolean toDisk, CallbackInfoReturnable<Boolean> result) {
            if (!toDisk || !result.getReturnValue() || !BattletowerEditor.isEnabled()) return;
            var control = (StructureBlockEntity) (Object) this;
            if (control.getLevel() instanceof ServerLevel level
                    && BattlegroundRuinsStructure.TEMPLATE.toString().equals(control.getStructureName())
                    && BattletowerEditor.WORLD.equals(level.getServer().getWorldData().getLevelName())) {
                result.setReturnValue(BattletowerEditor.export(level));
            }
        }
    }

    @Mixin(ServerboundSetStructureBlockPacket.class)
    public static abstract class StructurePacket {
        @ModifyArg(method = "<init>(Lnet/minecraft/network/FriendlyByteBuf;)V",
                at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(III)I"), index = 2, require = 6)
        private int endlessSands$editSize(int maximum) {
            return BattletowerEditor.isEnabled() ? 127 : maximum;
        }
    }

    @Mixin(ServerLevel.class)
    public static abstract class EditorTicks {
        @Inject(method = "tickFluid", at = @At("HEAD"), cancellable = true)
        private void endlessSands$preserveTemplateLiquids(BlockPos pos, Fluid fluid, CallbackInfo callback) {
            if (BattletowerEditor.isEnabled()) callback.cancel();
        }

        @Inject(method = "tickBlock", at = @At("HEAD"), cancellable = true)
        private void endlessSands$preserveTemplateBlocks(BlockPos pos, Block block, CallbackInfo callback) {
            if (BattletowerEditor.isEnabled()) callback.cancel();
        }
    }
}
