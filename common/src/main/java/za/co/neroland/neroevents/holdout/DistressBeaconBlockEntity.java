package za.co.neroland.neroevents.holdout;

import java.util.UUID;

import net.minecraft.core.BlockPos;
//? if <26.4
/*import net.minecraft.core.HolderLookup;*/
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.nerolandcore.repair.FieldRepairable;

import za.co.neroland.neroevents.payload.registry.CorePayloadBlockEntities;

/**
 * A Distress Beacon's block entity. Saved: the event it belongs to and the health it shows. Synced to clients for
 * the health ring: the health in percent, never the event id. The holdout keeps the real health; this is its
 * display. Nothing here names a player.
 */
public class DistressBeaconBlockEntity extends BlockEntity implements FieldRepairable {

    private static final String TAG_INSTANCE = "NeroEventsInstance";
    private static final String KEY_PERCENT = "healthPercent";

    private @Nullable UUID instanceId;
    private int healthPercent = 100;

    public DistressBeaconBlockEntity(BlockPos pos, BlockState state) {
        super(CorePayloadBlockEntities.DISTRESS_BEACON.get(), pos, state);
    }

    /** Ties the beacon to a running event. */
    public void bind(UUID instance) {
        this.instanceId = instance;
        this.healthPercent = 100;
        changed(getBlockState());
    }

    /** Shows this much health; sends an update only when what a player sees changes. */
    public void show(int health, int maxHealth) {
        int percent = maxHealth <= 0 ? 0 : Math.max(0, Math.min(100, (int) Math.ceil(health * 100.0D / maxHealth)));
        BlockState state = getBlockState();
        BlockState wanted = state.setValue(DistressBeaconBlock.DAMAGE,
                DistressBeaconBlock.damageFor(health, maxHealth));
        if (percent == healthPercent && wanted == state) {
            return;
        }
        healthPercent = percent;
        if (wanted != state && level != null) {
            level.setBlock(worldPosition, wanted, Block.UPDATE_CLIENTS);
        }
        changed(wanted);
    }

    private void changed(BlockState state) {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public @Nullable UUID instanceId() {
        return instanceId;
    }

    /** What the health ring shows, 0 to 100. */
    public int healthPercent() {
        return healthPercent;
    }

    public boolean active() {
        return getBlockState().getValue(DistressBeaconBlock.ACTIVE);
    }

    @Override
    public Result fieldRepair(ServerLevel serverLevel, BlockPos pos, BlockState state, ServerPlayer player) {
        return HoldoutPayload.repair(instanceId, player.getUUID()) ? Result.REPAIRED : Result.NOT_NEEDED;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Only what the renderer needs: never the event id. */
    @Override
    //? if >=26.4 {
    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider registries) {
    //?} else {
    /*public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
    *///?}
        CompoundTag tag = new CompoundTag();
        tag.putInt(KEY_PERCENT, healthPercent);
        return tag;
    }

    //? if >=1.21.6 {
    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
    //?} else {
    /*@Override
    protected void saveAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ValueOutput output = ValueOutput.of(tag, registries);
    *///?}
        if (instanceId != null) {
            output.putString(TAG_INSTANCE, instanceId.toString());
        }
        output.putInt(KEY_PERCENT, healthPercent);
    }

    //? if >=1.21.6 {
    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
    //?} else {
    /*@Override
    protected void loadAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ValueInput input = ValueInput.of(tag, registries);
    *///?}
        String raw = input.getStringOr(TAG_INSTANCE, "");
        try {
            this.instanceId = raw.isEmpty() ? null : UUID.fromString(raw);
        } catch (IllegalArgumentException malformed) {
            this.instanceId = null;
        }
        this.healthPercent = Math.max(0, Math.min(100, input.getIntOr(KEY_PERCENT, 100)));
    }
}
