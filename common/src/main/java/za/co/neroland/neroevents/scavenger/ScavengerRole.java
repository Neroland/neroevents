package za.co.neroland.neroevents.scavenger;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.random.RandomGenerator;

/**
 * The three jobs in a scavenger crew. All of them share one body and one entity type; the job decides the gear,
 * the numbers and what they go for: a Scout runs at players, a Cutter burns what it hits and works the objective,
 * a Hauler is slow, armoured and shrugs off a push.
 */
public enum ScavengerRole {

    SCOUT(18.0D, 0.34D, 3.0D, 0.0D, 0.0D, 0.92F, 30),
    CUTTER(24.0D, 0.29D, 4.0D, 2.0D, 0.1D, 1.0F, 20),
    HAULER(44.0D, 0.23D, 6.0D, 8.0D, 0.6D, 1.12F, 40);

    private final double health;
    private final double speed;
    private final double damage;
    private final double armour;
    private final double knockbackResistance;
    private final float scale;
    private final int workTicks;

    ScavengerRole(double health, double speed, double damage, double armour, double knockbackResistance, float scale,
            int workTicks) {
        this.health = health;
        this.speed = speed;
        this.damage = damage;
        this.armour = armour;
        this.knockbackResistance = knockbackResistance;
        this.scale = scale;
        this.workTicks = workTicks;
    }

    public double health() {
        return health;
    }

    public double speed() {
        return speed;
    }

    public double damage() {
        return damage;
    }

    public double armour() {
        return armour;
    }

    public double knockbackResistance() {
        return knockbackResistance;
    }

    /** How large the body is drawn. */
    public float scale() {
        return scale;
    }

    /** Ticks between two blows at an objective block. */
    public int workTicks() {
        return workTicks;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The role with this ordinal; anything out of range is a Scout. */
    public static ScavengerRole byOrdinal(int ordinal) {
        ScavengerRole[] roles = values();
        return ordinal >= 0 && ordinal < roles.length ? roles[ordinal] : SCOUT;
    }

    /**
     * Who comes in one wave of {@code count}: a third Cutters, and from the second wave on one Hauler for every
     * six; the rest are Scouts. The order is shuffled, so the ring fills with a mixed crew.
     */
    public static List<ScavengerRole> crew(int wave, int count, RandomGenerator random) {
        int haulers = wave <= 0 ? 0 : Math.max(1, count / 6);
        int cutters = Math.max(1, count / 3);
        List<ScavengerRole> out = new ArrayList<>(Math.max(0, count));
        for (int i = 0; i < count; i++) {
            out.add(i < haulers ? HAULER : i < haulers + cutters ? CUTTER : SCOUT);
        }
        for (int i = out.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            ScavengerRole swap = out.get(i);
            out.set(i, out.get(j));
            out.set(j, swap);
        }
        return out;
    }
}
