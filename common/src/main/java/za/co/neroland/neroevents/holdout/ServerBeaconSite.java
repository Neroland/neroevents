package za.co.neroland.neroevents.holdout;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.neroevents.event.PayloadContext;
import za.co.neroland.neroevents.event.ServerPayloadContext;
import za.co.neroland.neroevents.payload.PayloadSounds;
import za.co.neroland.neroevents.payload.registry.CorePayloadBlocks;

/** The running-server {@link BeaconSite}. */
public final class ServerBeaconSite implements BeaconSite {

    private static final float SOUND_RANGE = 32.0F;

    private final ServerLevel level;

    private ServerBeaconSite(ServerLevel level) {
        this.level = level;
    }

    /** The context's site, or null when it is not a running server's or its dimension is not loaded. */
    public static @Nullable BeaconSite of(PayloadContext context) {
        ServerLevel level = context instanceof ServerPayloadContext s ? s.level() : null;
        return level == null ? null : new ServerBeaconSite(level);
    }

    private boolean loaded(BlockPos pos) {
        return level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }

    @Override
    public boolean fits(BlockPos pos) {
        if (!loaded(pos)) {
            return false;
        }
        BlockState here = level.getBlockState(pos);
        BlockPos above = pos.above();
        BlockPos below = pos.below();
        return here.canBeReplaced() && here.getFluidState().isEmpty()
                && level.getBlockState(above).getCollisionShape(level, above).isEmpty()
                && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    public boolean place(BlockPos pos, UUID instance) {
        BlockState state = CorePayloadBlocks.DISTRESS_BEACON.get().defaultBlockState()
                .setValue(DistressBeaconBlock.ACTIVE, true);
        if (!level.setBlock(pos, state, Block.UPDATE_ALL)) {
            return false;
        }
        if (level.getBlockEntity(pos) instanceof DistressBeaconBlockEntity beacon) {
            beacon.bind(instance);
            sound(pos, PayloadSounds.DISTRESS_BEACON_WAKE, 48.0F);
            return true;
        }
        return false;
    }

    @Override
    public boolean stands(BlockPos pos, UUID instance) {
        return !loaded(pos) || level.getBlockEntity(pos) instanceof DistressBeaconBlockEntity beacon
                && instance.equals(beacon.instanceId());
    }

    @Override
    public void show(BlockPos pos, int health, int maxHealth) {
        if (loaded(pos) && level.getBlockEntity(pos) instanceof DistressBeaconBlockEntity beacon) {
            beacon.show(health, maxHealth);
        }
    }

    @Override
    public void struck(BlockPos pos) {
        if (loaded(pos)) {
            sound(pos, PayloadSounds.DISTRESS_BEACON_HIT, SOUND_RANGE);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5D, pos.getY() + 0.7D, pos.getZ() + 0.5D,
                    5, 0.35D, 0.3D, 0.35D, 0.05D);
        }
    }

    @Override
    public void remove(BlockPos pos, UUID instance, boolean broken) {
        if (!loaded(pos) || !stands(pos, instance)) {
            return; // an unloaded one goes quiet by itself: DistressBeaconBlock#randomTick
        }
        if (broken) {
            level.levelEvent(2001, pos, Block.getId(level.getBlockState(pos)));
            sound(pos, PayloadSounds.DISTRESS_BEACON_FALL, 48.0F);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5D, pos.getY() + 0.7D, pos.getZ() + 0.5D, 24,
                    0.4D, 0.4D, 0.4D, 0.02D);
        }
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    private void sound(BlockPos pos, String path, float range) {
        PayloadSounds.play(level, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, path, range);
    }
}
