package za.co.neroland.neroevents.scavenger;

import java.util.List;
import java.util.UUID;

import net.minecraft.core.BlockPos;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.neroevents.payload.PendingCredits;
import za.co.neroland.neroevents.protect.Footprint;

/**
 * The level-bound part of the scavenger events, behind one seam: {@link ServerScavengerWorld} on a running
 * server, a fake in tests. Player ids appear only as values handed to {@link PendingCredits}. Nothing here loads
 * a chunk.
 */
public interface ScavengerWorld {

    /** Forgets the entity index of a previous server (identity check; cheap). */
    void resetIndex();

    /** Whether the world is Peaceful, where no crew can fight. */
    boolean peaceful();

    /** Drains queued credits into the event's contribution table; returns how many landed. */
    int drain(PendingCredits pending);

    /** Online, non-spectating players inside the bounds. */
    List<UUID> playersInBounds(Footprint bounds);

    /** Whether the entity is unloaded, removed or dead. */
    boolean isGone(UUID entity);

    /** One scavenger of the event at {@code pos}; null when the level refused it. */
    @Nullable UUID spawn(UUID instance, ScavengerRole role, BlockPos pos, @Nullable ScavengerObjective objective);

    /** Whether the scavenger still has work in hand (true for one that is not loaded: leave it be). */
    boolean busy(UUID entity);

    /** Gives a loaded scavenger new work, or none. */
    void assign(UUID entity, @Nullable ScavengerObjective objective);

    /** The scavenger leaves: gone, without loot. */
    void dismiss(UUID entity);

    /** The event's loaded scavengers around {@code centre} (after a restart). */
    List<UUID> find(UUID instance, BlockPos centre);

    /** The loaded wreck pieces within {@code radius} blocks that a crew may take; never a crate with loot in it. */
    List<BlockPos> wreckPieces(BlockPos centre, int radius);

    /** Cuts one wreck piece out; false when it is no longer one. */
    boolean strip(BlockPos pos);
}
