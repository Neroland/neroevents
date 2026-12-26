package za.co.neroland.neroevents.scavenger;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.neroevents.creatures.WaveSpawner;
import za.co.neroland.neroevents.event.PayloadContext;
import za.co.neroland.neroevents.participation.Contributions;
import za.co.neroland.neroevents.payload.EventEntityIndex;
import za.co.neroland.neroevents.payload.PendingCredits;

/**
 * The scavengers of one running event: who is still to come, who is alive, and the counts that decide how it
 * went. Both scavenger payloads own one. Saved: the three counts. In memory only: the queue, the living, the
 * blows at objectives, and the pending credits; no player is ever saved.
 */
public final class ScavengerSquad {

    /** Live squads by event, so damage and work outside the payload tick can find theirs. */
    private static final Map<UUID, ScavengerSquad> LIVE = new ConcurrentHashMap<>();

    /** Blows remembered between two ticks; far more than a full crew can land. */
    private static final int MAX_HITS = 256;

    private final UUID instance;
    private final Deque<ScavengerRole> toPlace = new ArrayDeque<>();
    private final Set<UUID> alive = new LinkedHashSet<>();
    private final Set<UUID> counted = new HashSet<>();
    private final Deque<BlockPos> hits = new ArrayDeque<>();
    private final PendingCredits pending = new PendingCredits();
    private int placed;
    private int killed;
    private int escaped;

    public ScavengerSquad(UUID instance) {
        this.instance = instance;
    }

    // --- life ----------------------------------------------------------------------------------------

    /** Makes the squad findable from damage and work hooks. */
    public void enlist() {
        LIVE.put(instance, this);
    }

    /** Sends everyone away and forgets the squad. */
    public void disband(@Nullable ScavengerWorld world) {
        toPlace.clear();
        if (world != null) {
            for (UUID mob : alive) {
                world.dismiss(mob);
            }
        }
        alive.clear();
        pending.clear();
        synchronized (hits) {
            hits.clear();
        }
        LIVE.remove(instance);
        EventEntityIndex.clearInstance(instance);
    }

    /** Picks the squad up again after a restart: whatever of it is loaded around {@code centre}. */
    public void recall(ScavengerWorld world, @Nullable BlockPos centre) {
        enlist();
        if (centre != null) {
            for (UUID mob : world.find(instance, centre)) {
                join(mob);
            }
        }
    }

    private void join(UUID mob) {
        EventEntityIndex.bind(mob, instance);
        alive.add(mob);
    }

    // --- waves ---------------------------------------------------------------------------------------

    /** Queues a wave. */
    public void muster(List<ScavengerRole> crew) {
        toPlace.addAll(crew);
    }

    /**
     * Places up to {@code attempts} of the queue on the ring around the anchor, each at a protection-checked
     * surface position in a loaded chunk. A refused place drops that scavenger. Stops at {@code maxAlive}.
     * Returns how many appeared.
     */
    public int place(PayloadContext ctx, ScavengerWorld world, int radiusMin, int radiusMax, int attempts, int maxAlive,
            @Nullable ScavengerObjective objective) {
        BlockPos anchor = ctx.anchor();
        int appeared = 0;
        for (int i = 0; i < attempts && !toPlace.isEmpty() && alive.size() < maxAlive; i++) {
            ScavengerRole role = toPlace.removeFirst();
            BlockPos pos = anchor == null ? null : WaveSpawner.ringPosition(ctx.world(), ctx.dimension(), anchor,
                    radiusMin, radiusMax, ctx.random());
            if (pos == null || !ctx.protection().mayAffect(ctx.dimension(), pos).allowed()) {
                continue;
            }
            UUID mob = world.spawn(instance, role, pos, objective);
            if (mob != null) {
                join(mob);
                placed++;
                appeared++;
            }
        }
        return appeared;
    }

    public boolean arriving() {
        return !toPlace.isEmpty();
    }

    /** Drops the dead and the gone; returns whether nobody is left. */
    public boolean sweep(ScavengerWorld world) {
        alive.removeIf(world::isGone);
        return alive.isEmpty();
    }

    /** The living leave without loot and count as escaped. */
    public void withdraw(ScavengerWorld world) {
        toPlace.clear();
        for (UUID mob : alive) {
            world.dismiss(mob);
            EventEntityIndex.unbind(mob);
            escaped++;
        }
        alive.clear();
    }

    // --- hooks outside the tick ----------------------------------------------------------------------

    /** The live squad of an event. */
    public static Optional<ScavengerSquad> live(@Nullable UUID instance) {
        return Optional.ofNullable(instance == null ? null : LIVE.get(instance));
    }

    /** A hit on one of the event's scavengers: credit for the damage, and a kill counted once per scavenger. */
    public static void onDamage(UUID instance, LivingEntity victim, DamageSource source, float amount) {
        ScavengerSquad squad = LIVE.get(instance);
        if (squad == null) {
            return;
        }
        squad.pending.damage(source, amount);
        if (victim.isDeadOrDying()) {
            MinecraftServer server = victim.level() instanceof ServerLevel level ? level.getServer() : null;
            squad.recordKill(victim.getUUID(), Contributions.attributable(server, source.getEntity()));
        }
    }

    /** Counts a kill by a player, once per victim. */
    public synchronized boolean recordKill(UUID victim, boolean attributable) {
        if (!attributable || victim == null || !counted.add(victim)) {
            return false;
        }
        killed++;
        return true;
    }

    /** A scavenger landed one blow on its objective; the payload picks it up on its next tick. */
    public static void onWork(@Nullable UUID instance, BlockPos pos) {
        ScavengerSquad squad = instance == null ? null : LIVE.get(instance);
        if (squad != null) {
            synchronized (squad.hits) {
                if (squad.hits.size() < MAX_HITS) {
                    squad.hits.add(pos.immutable());
                }
            }
        }
    }

    /** The blows since the last call. */
    public List<BlockPos> takeHits() {
        synchronized (hits) {
            List<BlockPos> out = new ArrayList<>(hits);
            hits.clear();
            return out;
        }
    }

    // --- numbers -------------------------------------------------------------------------------------

    public Set<UUID> alive() {
        return Set.copyOf(alive);
    }

    public PendingCredits pending() {
        return pending;
    }

    public int placed() {
        return placed;
    }

    public synchronized int killed() {
        return killed;
    }

    public int escaped() {
        return escaped;
    }

    /** Whether players beat at least {@code fraction} of everyone who came. */
    public boolean beaten(double fraction) {
        return placed > 0 && killed() >= (int) Math.ceil(fraction * placed);
    }

    public void save(CompoundTag tag) {
        tag.putInt("placed", placed);
        tag.putInt("killed", killed());
        tag.putInt("escaped", escaped);
    }

    public void load(CompoundTag tag) {
        placed = Math.max(0, tag.getIntOr("placed", 0));
        killed = Math.max(0, tag.getIntOr("killed", 0));
        escaped = Math.max(0, tag.getIntOr("escaped", 0));
    }

    /** Test isolation. */
    static void resetForTests() {
        LIVE.clear();
    }
}
