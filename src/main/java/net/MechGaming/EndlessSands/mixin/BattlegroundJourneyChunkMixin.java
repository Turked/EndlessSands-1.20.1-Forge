package net.MechGaming.EndlessSands.mixin;

import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Pair;
import net.MechGaming.EndlessSands.worldgen.BattlegroundJourneyData;
import net.MechGaming.EndlessSands.worldgen.BattlegroundJourneyGeneration;
import net.MechGaming.EndlessSands.worldgen.structure.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;

@Mixin(ChunkStatus.class)
public abstract class BattlegroundJourneyChunkMixin {
    @Inject(method = "generate", at = @At("RETURN"), cancellable = true)
    private void endlesssands$finishJourneyGeneration(Executor executor, ServerLevel level,
            ChunkGenerator generator, StructureTemplateManager templates,
            ThreadedLevelLightEngine lightEngine,
            Function<ChunkAccess, CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>>> task,
            List<ChunkAccess> chunks,
            CallbackInfoReturnable<CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>>> cir) {
        ChunkStatus status = (ChunkStatus) (Object) this;
        if (status != ChunkStatus.STRUCTURE_STARTS && status != ChunkStatus.BIOMES
                && status != ChunkStatus.FEATURES) {
            return;
        }
        BattlegroundJourneyData.Plan plan = BattlegroundJourneyData.currentPlan(level);
        if (plan == null) {
            return;
        }
        // Biome generation runs on a worker. Chain the edit into its actual future so
        // dependent noise, surface, and structure-reference stages cannot race it.
        cir.setReturnValue(cir.getReturnValue().thenApply(result -> result.mapLeft(chunk -> {
            if (status == ChunkStatus.FEATURES) {
                BattlegroundJourneyGeneration.finishFeatures(level, generator, chunk, chunks, plan);
            } else {
                BattlegroundJourneyGeneration.finishStage(level, status, chunk, plan);
            }
            return chunk;
        })));
    }

    @Mixin(ChunkGenerator.class)
    public static abstract class Locate {
        @Inject(method = "findNearestMapStructure", at = @At("RETURN"), cancellable = true)
        private void endlesssands$locateReservedJourney(ServerLevel level, HolderSet<Structure> requested,
                BlockPos origin, int searchRadius, boolean skipKnownStructures,
                CallbackInfoReturnable<Pair<BlockPos, Holder<Structure>>> cir) {
            // Explorer maps consume structure references when skipping known starts.
            // Keep their vanilla behavior; ordinary /locate does not consume a start.
            if (skipKnownStructures) return;
            BattlegroundJourneyData.Plan plan = BattlegroundJourneyData.currentPlan(level);
            if (plan == null) return;
            var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                    .getHolderOrThrow(ModStructures.BATTLEGROUND_RUINS);
            if (!requested.contains(structure)) return;

            BlockPos position = new BlockPos(plan.centerX(), plan.floorY(), plan.centerZ());
            var original = cir.getReturnValue();
            // The journey has no random placement set, so vanilla cannot locate it.
            // Compare against other requested structures without loading the ruin.
            if (original == null || position.distSqr(origin) < original.getFirst().distSqr(origin)) {
                cir.setReturnValue(Pair.of(position, structure));
            }
        }
    }
}
