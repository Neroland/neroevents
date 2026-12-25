package za.co.neroland.neroevents.event.chain;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;

/**
 * One running story, as saved. World data only: the ids are random engine-minted UUIDs, the scores come from
 * outcomes and progress, and no player is named anywhere.
 *
 * @param scheduled   the scheduler started it (its first chapter may be voted on)
 * @param step        the chapter running, or the one waited for
 * @param played      the finished chapters in order
 * @param instance    the running chapter's event; empty during the pause between two chapters
 * @param dueAt       when the next chapter is announced (only meaningful during the pause)
 * @param giveUpAt    when a chapter that cannot start is given up on
 * @param spent       reward value paid so far
 */
public record ChainRecord(UUID id, Identifier chainId, boolean scheduled, String step, List<Played> played,
        Identifier dimension, Optional<BlockPos> anchor, Optional<UUID> instance, long dueAt, long giveUpAt,
        long spent) {

    /** One finished chapter and its score. */
    public record Played(String step, int score) {
        public static final Codec<Played> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.STRING.fieldOf("step").forGetter(Played::step),
                Codec.INT.fieldOf("score").forGetter(Played::score)
        ).apply(inst, Played::new));
    }

    public static final Codec<ChainRecord> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(ChainRecord::id),
            Identifier.CODEC.fieldOf("chain").forGetter(ChainRecord::chainId),
            Codec.BOOL.optionalFieldOf("scheduled", false).forGetter(ChainRecord::scheduled),
            Codec.STRING.fieldOf("step").forGetter(ChainRecord::step),
            Played.CODEC.listOf().optionalFieldOf("played", List.of()).forGetter(ChainRecord::played),
            Identifier.CODEC.fieldOf("dimension").forGetter(ChainRecord::dimension),
            BlockPos.CODEC.optionalFieldOf("anchor").forGetter(ChainRecord::anchor),
            UUIDUtil.CODEC.optionalFieldOf("instance").forGetter(ChainRecord::instance),
            Codec.LONG.optionalFieldOf("due_at", 0L).forGetter(ChainRecord::dueAt),
            Codec.LONG.optionalFieldOf("give_up_at", 0L).forGetter(ChainRecord::giveUpAt),
            Codec.LONG.optionalFieldOf("spent", 0L).forGetter(ChainRecord::spent)
    ).apply(inst, ChainRecord::new));

    public ChainRecord {
        played = List.copyOf(played);
    }

    /** The first eight characters of the id, used by commands and logs. */
    public String shortId() {
        return id.toString().substring(0, 8);
    }

    /** Whether the story is between two chapters. */
    public boolean waiting() {
        return instance.isEmpty();
    }

    public ChainRecord running(UUID instanceId) {
        return new ChainRecord(id, chainId, scheduled, step, played, dimension, anchor, Optional.of(instanceId), 0L, 0L,
                spent);
    }

    public ChainRecord waitingFor(String nextStep, Played finished, long paid, long due, long giveUp) {
        List<Played> done = new ArrayList<>(played);
        done.add(finished);
        return new ChainRecord(id, chainId, scheduled, nextStep, done, dimension, anchor, Optional.empty(), due, giveUp,
                spent + paid);
    }

    public ChainRecord postponed(long due) {
        return new ChainRecord(id, chainId, scheduled, step, played, dimension, anchor, Optional.empty(), due, giveUpAt,
                spent);
    }
}
