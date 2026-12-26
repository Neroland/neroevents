package za.co.neroland.neroevents.testing.scavenger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.neroevents.payload.PendingCredits;
import za.co.neroland.neroevents.protect.Footprint;
import za.co.neroland.neroevents.scavenger.ScavengerObjective;
import za.co.neroland.neroevents.scavenger.ScavengerRole;
import za.co.neroland.neroevents.scavenger.ScavengerWorld;

/** A level for scavengers without a server: what was spawned, dismissed, stripped and credited. */
public final class FakeScavengerWorld implements ScavengerWorld {

    public boolean peaceful;
    public final Map<UUID, BlockPos> spawned = new LinkedHashMap<>();
    public final Map<UUID, ScavengerRole> roles = new HashMap<>();
    public final Map<UUID, ScavengerObjective> work = new HashMap<>();
    public final Set<UUID> gone = new HashSet<>();
    public final List<UUID> dismissed = new ArrayList<>();
    public final Map<UUID, BlockPos> players = new LinkedHashMap<>();
    public final Set<BlockPos> wreck = new java.util.LinkedHashSet<>();
    public final List<BlockPos> stripped = new ArrayList<>();
    public final List<String> credits = new ArrayList<>();

    /** Spawned, not gone and not sent away. */
    public List<UUID> living() {
        List<UUID> out = new ArrayList<>(spawned.keySet());
        out.removeAll(gone);
        out.removeAll(dismissed);
        return out;
    }

    @Override
    public void resetIndex() {
    }

    @Override
    public boolean peaceful() {
        return peaceful;
    }

    @Override
    public int drain(PendingCredits pending) {
        return pending.drainInto(uuid -> uuid, new PendingCredits.Sink<UUID>() {
            @Override
            public boolean loot(UUID player, String onceKey) {
                return credits.add("loot " + player);
            }

            @Override
            public boolean supplyClaim(UUID player, UUID podUuid) {
                return credits.add("claim " + player);
            }

            @Override
            public boolean objective(UUID player, double fraction) {
                return credits.add("objective " + player);
            }

            @Override
            public boolean survival(UUID player, int waveIndex) {
                return credits.add("survival " + player);
            }

            @Override
            public boolean damage(DamageSource source, float amount) {
                return credits.add("damage " + amount);
            }
        });
    }

    @Override
    public List<UUID> playersInBounds(Footprint bounds) {
        List<UUID> out = new ArrayList<>();
        players.forEach((id, pos) -> {
            if (bounds.contains(pos.getX(), pos.getZ())) {
                out.add(id);
            }
        });
        return out;
    }

    @Override
    public boolean isGone(UUID entity) {
        return gone.contains(entity);
    }

    @Override
    public UUID spawn(UUID instance, ScavengerRole role, BlockPos pos, @Nullable ScavengerObjective objective) {
        UUID id = UUID.randomUUID();
        spawned.put(id, pos);
        roles.put(id, role);
        assign(id, objective);
        return id;
    }

    @Override
    public boolean busy(UUID entity) {
        return work.containsKey(entity);
    }

    @Override
    public void assign(UUID entity, @Nullable ScavengerObjective objective) {
        if (objective == null) {
            work.remove(entity);
        } else {
            work.put(entity, objective);
        }
    }

    @Override
    public void dismiss(UUID entity) {
        dismissed.add(entity);
    }

    @Override
    public List<UUID> find(UUID instance, BlockPos centre) {
        return living();
    }

    @Override
    public List<BlockPos> wreckPieces(BlockPos centre, int radius) {
        return List.copyOf(wreck);
    }

    @Override
    public boolean strip(BlockPos pos) {
        stripped.add(pos);
        return wreck.remove(pos);
    }
}
