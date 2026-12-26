package za.co.neroland.neroevents.holdout;

import java.util.UUID;

import net.minecraft.core.BlockPos;

/**
 * The Distress Beacon's block in the level, behind one seam: {@link ServerBeaconSite} on a running server, a fake
 * in tests. Nothing here loads a chunk.
 */
public interface BeaconSite {

    /** Whether a beacon can be set here: the cell and the one above are free and the ground below is solid. */
    boolean fits(BlockPos pos);

    /** Sets a running beacon that belongs to {@code instance}; false when the level refused it. */
    boolean place(BlockPos pos, UUID instance);

    /** Whether the event's beacon still stands; true when its chunk is not loaded, since nobody can have taken it. */
    boolean stands(BlockPos pos, UUID instance);

    /** Shows the beacon's health on the block. */
    void show(BlockPos pos, int health, int maxHealth);

    /** A blow landed on the beacon this tick. */
    void struck(BlockPos pos);

    /** Takes the event's beacon away; {@code broken} when it fell rather than went quiet. */
    void remove(BlockPos pos, UUID instance, boolean broken);

    /** The damage step for this much health: whole above three quarters, then one step per quarter. */
    static int damageFor(int health, int maxHealth) {
        double fraction = maxHealth <= 0 ? 0.0D : (double) health / maxHealth;
        return fraction > 0.75D ? 0 : fraction > 0.5D ? 1 : fraction > 0.25D ? 2 : DistressBeaconBlock.MAX_DAMAGE;
    }
}
