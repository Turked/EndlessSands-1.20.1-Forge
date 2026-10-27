package net.MechGaming.EndlessSands.entity.custom;

import net.MechGaming.EndlessSands.entity.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.HashSet;
import java.util.Set;

/** A persistent visual repair guide, with no block, collision, selection or fluid obstruction. */
public class BlueprintEntity extends Entity {
    private static final EntityDataAccessor<BlockState> PROJECTED_STATE = SynchedEntityData.defineId(
            BlueprintEntity.class, EntityDataSerializers.BLOCK_STATE);
    private BlockState requiredState = Blocks.AIR.defaultBlockState();
    private final Set<String> matchProperties = new HashSet<>();
    private Rotation placementRotation = Rotation.NONE;
    private Mirror placementMirror = Mirror.NONE;

    public BlueprintEntity(EntityType<? extends BlueprintEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.setInvulnerable(true);
    }

    /** Project any baked block model. The required block may differ from its visible model. */
    public static BlueprintEntity place(ServerLevelAccessor level, BlockPos pos, BlockState projected,
                                        BlockState required, String... properties) {
        BlueprintEntity blueprint = new BlueprintEntity(ModEntities.BLUEPRINT.get(), level.getLevel());
        blueprint.setProjectedState(projected);
        blueprint.setRequiredState(required, properties);
        blueprint.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        level.addFreshEntity(blueprint);
        return blueprint;
    }

    public BlockState getProjectedState() {
        return this.entityData.get(PROJECTED_STATE);
    }

    public void setProjectedState(BlockState state) {
        this.entityData.set(PROJECTED_STATE, state);
    }

    public void setRequiredState(BlockState state, String... properties) {
        this.requiredState = state;
        this.matchProperties.clear();
        this.matchProperties.addAll(Set.of(properties));
    }

    public boolean isCompletedBy(BlockState state) {
        BlockState required = this.requiredState.isAir() ? getProjectedState() : this.requiredState;
        if (required.isAir() || !state.is(required.getBlock())) return false;
        for (String name : this.matchProperties) {
            Property<?> property = required.getBlock().getStateDefinition().getProperty(name);
            if (property == null || !state.getValue(property).equals(required.getValue(property))) return false;
        }
        return true;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(PROJECTED_STATE, Blocks.AIR.defaultBlockState());
    }

    @Override
    public void tick() {
        super.tick();
        this.setDeltaMovement(Vec3.ZERO);
        if (!this.level().isClientSide && this.tickCount % 10 == 0
                && isCompletedBy(this.level().getBlockState(blockPosition()))) {
            this.discard();
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.setNoGravity(true);
        this.setInvulnerable(true);
        setProjectedState(NbtUtils.readBlockState(level().holderLookup(Registries.BLOCK),
                tag.getCompound("BlockState")));
        this.requiredState = tag.contains("RequiredState", Tag.TAG_COMPOUND)
                ? NbtUtils.readBlockState(level().holderLookup(Registries.BLOCK), tag.getCompound("RequiredState"))
                : getProjectedState();
        this.matchProperties.clear();
        for (Tag property : tag.getList("MatchProperties", Tag.TAG_STRING)) {
            this.matchProperties.add(property.getAsString());
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("BlockState", NbtUtils.writeBlockState(getProjectedState()));
        tag.put("RequiredState", NbtUtils.writeBlockState(this.requiredState));
        ListTag properties = new ListTag();
        this.matchProperties.stream().sorted().forEach(name -> properties.add(StringTag.valueOf(name)));
        tag.put("MatchProperties", properties);
    }

    // StructureTemplate queries both transforms, then moves the entity. Apply them to block states
    // in mirror-then-rotation order, just as it does to real blocks, including inner/outer stairs.
    @Override
    public float rotate(Rotation rotation) {
        this.placementRotation = rotation;
        return super.rotate(rotation);
    }

    @Override
    public float mirror(Mirror mirror) {
        this.placementMirror = mirror;
        return super.mirror(mirror);
    }

    @Override
    public void moveTo(double x, double y, double z, float yaw, float pitch) {
        if (this.placementMirror != Mirror.NONE || this.placementRotation != Rotation.NONE) {
            setProjectedState(getProjectedState().mirror(this.placementMirror).rotate(this.placementRotation));
            this.requiredState = this.requiredState.mirror(this.placementMirror).rotate(this.placementRotation);
            this.placementMirror = Mirror.NONE;
            this.placementRotation = Rotation.NONE;
        }
        super.moveTo(x, y, z, yaw, pitch);
    }

    @Override
    public boolean canCollideWith(Entity other) {
        return false;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
