package za.co.neroland.neroevents.scavenger;

import net.minecraft.core.BlockPos;

/** The block a scavenger was sent to work on, and what kind of work it is. */
public record ScavengerObjective(Kind kind, BlockPos pos) {

    /** What the crew came for: to break a beacon, or to take a wreck apart. */
    public enum Kind {
        /** Hit the beacon until it falls. Only from right beside it. */
        BEACON(2.6D),
        /** Cut one piece out of a wreck. From a few blocks away, since wrecks are tall and tilted. */
        WRECK(6.0D);

        private final double reach;

        Kind(double reach) {
            this.reach = reach;
        }

        public double reach() {
            return reach;
        }

        public static Kind byOrdinal(int ordinal) {
            return ordinal == 1 ? WRECK : BEACON;
        }
    }
}
