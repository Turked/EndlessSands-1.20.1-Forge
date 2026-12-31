package net.MechGaming.EndlessSands.item.custom;

import net.MechGaming.EndlessSands.block.ModBlocks;
import net.MechGaming.EndlessSands.block.entity.LinedStairBlockEntity;
import net.MechGaming.EndlessSands.entity.custom.BlueprintEntity;
import net.MechGaming.EndlessSands.util.LinedStairData;
import net.MechGaming.EndlessSands.worldgen.BattlegroundBlueprints;
import net.MechGaming.EndlessSands.worldgen.BattlegroundRuinsEditor;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;

public final class BattlegroundRuinsMarkerItem extends Item {
    private final boolean blueprint;

    public BattlegroundRuinsMarkerItem(Properties properties, boolean blueprint) {
        super(properties);
        this.blueprint = blueprint;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        // A hologram may be in front of an interactable block such as a dispenser.
        return removeLookedAtBlueprint(context.getLevel(), context.getPlayer());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var result = removeLookedAtBlueprint(level, player);
        return new InteractionResultHolder<>(result, player.getItemInHand(hand));
    }

    private InteractionResult removeLookedAtBlueprint(Level level, Player player) {
        if (!blueprint || player == null || !player.isCreative() || !BattlegroundRuinsEditor.isEnabled()
                || (level instanceof ServerLevel server && !BattlegroundRuinsEditor.isEditorWorld(server.getServer()))) {
            return InteractionResult.PASS;
        }

        var eye = player.getEyePosition();
        var end = eye.add(player.getViewVector(1.0F).scale(player.getBlockReach()));
        var blockHit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        double blockDistance = eye.distanceToSqr(blockHit.getLocation());
        boolean hitVoid = blockHit.getType() == HitResult.Type.BLOCK
                && level.getBlockState(blockHit.getBlockPos()).is(Blocks.STRUCTURE_VOID);
        BlueprintEntity closest = null;
        double closestDistance = Double.POSITIVE_INFINITY;
        for (var guide : level.getEntitiesOfClass(BlueprintEntity.class, new AABB(eye, end).inflate(0.001D))) {
            var pos = guide.blockPosition();
            boolean hitGuideVoid = hitVoid && pos.equals(blockHit.getBlockPos());
            var hit = guide.getProjectedState().getShape(level, pos).clip(eye, end, pos);
            double distance = hit == null ? blockDistance : eye.distanceToSqr(hit.getLocation());
            if ((hitGuideVoid || (hit != null && distance <= blockDistance)) && distance < closestDistance) {
                closest = guide;
                closestDistance = distance;
            }
        }
        if (closest == null) return InteractionResult.PASS;

        if (!level.isClientSide()) {
            closest.discard();
            player.displayClientMessage(Component.translatable("message.endlesssands.blueprint.removed"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        if (player == null || !player.isCreative()) return InteractionResult.PASS;
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var state = level.getBlockState(pos);
        if (!blueprint) {
            if (!(level.getBlockEntity(pos) instanceof LinedStairBlockEntity stair)) return InteractionResult.PASS;
            if (level instanceof ServerLevel server) {
                var data = stair.getPersistentData();
                boolean excluded = !data.getBoolean(LinedStairData.NO_BLUEPRINT_TAG);
                if (excluded) {
                    data.putBoolean(LinedStairData.NO_BLUEPRINT_TAG, true);
                    server.getEntitiesOfClass(BlueprintEntity.class, new AABB(pos),
                            guide -> guide.blockPosition().equals(pos)).forEach(BlueprintEntity::discard);
                } else {
                    data.remove(LinedStairData.NO_BLUEPRINT_TAG);
                }
                stair.setChanged();
                server.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
                BattlegroundBlueprints.setStairExcluded(server, pos, excluded);
                player.displayClientMessage(Component.translatable(excluded
                        ? "message.endlesssands.blueprint.excluded"
                        : "message.endlesssands.blueprint.reenabled"), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }

        if (state.isAir() || state.is(Blocks.STRUCTURE_BLOCK) || state.is(Blocks.STRUCTURE_VOID)
                || state.is(ModBlocks.MARKED_STRUCTURE_VOID.get())) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) {
            var material = server.getBlockEntity(pos) instanceof LinedStairBlockEntity stair
                    ? stair.getOriginalStairId() : null;
            if (!server.setBlockAndUpdate(pos, Blocks.STRUCTURE_VOID.defaultBlockState())) return InteractionResult.FAIL;
            BattlegroundBlueprints.setStairExcluded(server, pos, false);
            server.getEntitiesOfClass(BlueprintEntity.class, new AABB(pos),
                    guide -> guide.blockPosition().equals(pos)).forEach(BlueprintEntity::discard);
            String[] properties = state.getBlock() instanceof StairBlock ? new String[]{"facing", "half"} : new String[0];
            var guide = BlueprintEntity.place(server, pos, state, state, properties);
            if (material != null) guide.setOriginalStair(material);
            player.displayClientMessage(Component.translatable("message.endlesssands.blueprint.created"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
