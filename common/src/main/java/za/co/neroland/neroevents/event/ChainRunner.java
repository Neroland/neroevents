package za.co.neroland.neroevents.event;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

import za.co.neroland.neroevents.NeroEventsCommon;
import za.co.neroland.neroevents.event.EventScheduler.Eligibility;
import za.co.neroland.neroevents.event.EventScheduler.RuleCheck;
import za.co.neroland.neroevents.event.anchor.AnchorStrategy;
import za.co.neroland.neroevents.event.chain.ChainDefinition;
import za.co.neroland.neroevents.event.chain.ChainDefinition.Step;
import za.co.neroland.neroevents.event.chain.ChainMachine;
import za.co.neroland.neroevents.event.chain.ChainRecord;
import za.co.neroland.neroevents.event.chain.ChainView;
import za.co.neroland.neroevents.telemetry.NeroEventsTelemetry;

/**
 * Runs the stories on top of the engine: starts a chapter's event through the engine's normal path, watches it to
 * its end, scores it with {@link ChainMachine} and waits out the pause before the next one. The saved
 * {@link ChainRecord}s are the only state, so a restart needs no special case: a chapter whose event is gone
 * counts as interrupted and the story goes on.
 *
 * <p>Server thread only. No player is known here; the ending's credited participants are read from its event
 * once, to open their record gate.
 */
final class ChainRunner {

    /** Every scheduling rule in the order it is checked; the first failing one is what the commands show. */
    static final List<String> RULES = List.of("disabled", "chain_cap", "running", "calm_window", "first_event",
            "consent_admin", "cooldown", "band_cap", "conditions", "steps");

    /** A chapter that has to wait for a free slot of its kind is tried again after this many ticks. */
    static final int RETRY_TICKS = 200;
    /** How long past its time a chapter may wait before the story is given up. */
    static final int GIVE_UP_TICKS = 6000;
    /** How far from a story's place something still belongs to it (blocks, horizontally). */
    static final int SITE_RADIUS = 48;

    private final EventEngine engine;
    private Supplier<Map<Identifier, ChainDefinition>> source = Map::of;

    ChainRunner(EventEngine engine) {
        this.engine = engine;
    }

    void source(Supplier<Map<Identifier, ChainDefinition>> value) {
        this.source = value;
    }

    Map<Identifier, ChainDefinition> definitions() {
        return source.get();
    }

    private List<ChainRecord> runs() {
        return engine.state().chains();
    }

    /** Stories between two chapters: each still holds one slot of the event caps. */
    int heldSlots() {
        int held = 0;
        for (ChainRecord run : runs()) {
            if (run.waiting()) {
                held++;
            }
        }
        return held;
    }

    // --- scheduling -------------------------------------------------------------------------------------

    /** The chapter's first event that is loaded and not switched off, or {@code null}. */
    private @Nullable EventDefinition usable(Step step) {
        Map<Identifier, EventDefinition> events = engine.definitions();
        for (Identifier id : step.events()) {
            EventDefinition def = events.get(id);
            if (def != null && !engine.settings().disabled(def)
                    && EventScheduler.killSwitch(def, engine.settings()).isEmpty()) {
                return def;
            }
        }
        return null;
    }

    Eligibility eligibility(ChainDefinition chain, SchedulerSnapshot snap) {
        for (String rule : RULES) {
            if (fails(rule, chain, snap)) {
                return new Eligibility(false, rule, List.of(), chain.weight());
            }
        }
        return new Eligibility(chain.weight() > 0, chain.weight() > 0 ? null : "request_only",
                chain.conditions().evaluate(snap).candidateDimensions(), chain.weight());
    }

    List<RuleCheck> explain(ChainDefinition chain, SchedulerSnapshot snap) {
        List<RuleCheck> out = new ArrayList<>();
        for (String rule : RULES) {
            out.add(new RuleCheck(rule, !fails(rule, chain, snap),
                    "conditions".equals(rule) ? chain.conditions().evaluate(snap).firstFailure() : null));
        }
        return out;
    }

    private boolean fails(String rule, ChainDefinition chain, SchedulerSnapshot snap) {
        EngineSettings s = engine.settings();
        return switch (rule) {
            case "disabled" -> !chain.enabled() || EngineSettings.switchedOff(s.eventsDisabled, chain.id(), null);
            case "chain_cap" -> runs().size() >= s.maxConcurrentChains;
            case "running" -> running(chain.id());
            case "calm_window" -> snap.calmWindow() && !chain.calmExempt();
            case "first_event" -> snap.firstEventHold();
            case "consent_admin" -> snap.effectiveConsent() == ConsentMode.ADMIN;
            case "cooldown" -> engine.state().chainCooldownUntil(chain.id()) > snap.now();
            case "band_cap" -> EventScheduler.bandCapReached(snap, s);
            case "conditions" -> !chain.conditions().evaluate(snap).eligible();
            case "steps" -> chain.steps().stream().anyMatch(step -> usable(step) == null);
            default -> false;
        };
    }

    private boolean running(Identifier chainId) {
        return runs().stream().anyMatch(run -> run.chainId().equals(chainId));
    }

    /** The chains the scheduler may pick this pass, with where each may start. */
    Map<Identifier, Eligibility> eligible(SchedulerSnapshot snap) {
        Map<Identifier, Eligibility> out = new TreeMap<>();
        for (ChainDefinition chain : source.get().values()) {
            Eligibility e = eligibility(chain, snap);
            if (e.eligible()) {
                out.put(chain.id(), e);
            }
        }
        return out;
    }

    // --- starting ---------------------------------------------------------------------------------------

    /**
     * Starts a story with its first chapter.
     *
     * @param scheduled the scheduler picked it: the first chapter is voted on when votes are on
     * @return the refusal code, or empty when it started
     */
    Optional<String> start(ChainDefinition chain, Identifier dimension, @Nullable BlockPos anchor, boolean scheduled,
            long now) {
        if (running(chain.id())) {
            return Optional.of("running");
        }
        Step first = chain.first();
        EventDefinition def = usable(first);
        if (def == null) {
            return Optional.of("steps");
        }
        long cooldown = engine.cooldownTicks(chain.cooldownTicks());
        EventEngine.Creation created = engine.createInstance(def, dimension, EventOrigin.CHAIN, anchor, now);
        EventInstance instance = created.instance();
        if (instance == null) {
            engine.state().setChainCooldownUntil(chain.id(), now + cooldown / 2L);
            return Optional.of(created.code() == null ? "payload_error" : created.code());
        }
        instance.rewardCeiling(chain.chainBudget());
        engine.state().setChainCooldownUntil(chain.id(), now + cooldown);
        ChainRecord run = new ChainRecord(UUID.randomUUID(), chain.id(), scheduled, first.id(), List.of(), dimension,
                Optional.ofNullable(instance.anchor()), Optional.of(instance.id()), 0L, 0L, 0L);
        List<ChainRecord> runs = new ArrayList<>(runs());
        runs.add(run);
        engine.state().setChains(runs);
        log(run, "started");
        engine.announcer().storyStarted(view(run, chain, now));
        return Optional.empty();
    }

    /** Whether this event is the first chapter of a scheduled story that has to be voted on. */
    boolean votes(EventInstance instance) {
        for (ChainRecord run : runs()) {
            if (run.instance().filter(instance.id()::equals).isPresent()) {
                ChainDefinition chain = source.get().get(run.chainId());
                return chain != null && run.scheduled() && run.played().isEmpty() && !chain.consentExempt();
            }
        }
        return false;
    }

    // --- the tick ---------------------------------------------------------------------------------------

    void tick(long now) {
        for (ChainRecord run : runs()) {
            try {
                tick(run, now);
            } catch (RuntimeException | LinkageError failure) {
                NeroEventsTelemetry.captureHandledException(failure, "engine", "chain");
                NeroEventsCommon.LOGGER.warn("[NeroEvents] Story {} {} failed ({}); ending it.", run.chainId(),
                        run.shortId(), failure.getClass().getName());
                replace(run, null);
            }
        }
    }

    private void tick(ChainRecord run, long now) {
        ChainDefinition chain = source.get().get(run.chainId());
        Step step = chain == null ? null : chain.step(run.step());
        if (chain == null || step == null) {
            log(run, "dropped: no longer defined");
            replace(run, null);
            return;
        }
        if (run.waiting()) {
            if (now >= run.dueAt()) {
                begin(run, chain, step, now);
            }
            return;
        }
        EventInstance instance = engine.find(run.instance().orElseThrow());
        if (instance != null && !instance.phase().terminal()) {
            return;
        }
        if (instance != null && instance.phase() != EventPhase.DONE) {
            if (run.played().isEmpty()) {
                long until = now + engine.cooldownTicks(chain.cooldownTicks()) / 2L;
                engine.state().setChainCooldownUntil(chain.id(), until);
            }
            end(run, chain, now, "chapter " + instance.phase());
            return;
        }
        finished(run, chain, step, instance, now);
    }

    private void finished(ChainRecord run, ChainDefinition chain, Step step, @Nullable EventInstance instance,
            long now) {
        EventOutcome outcome = instance == null ? EventOutcome.INTERRUPTED : instance.outcome();
        int score = instance == null ? ChainMachine.INTERRUPTED_SCORE
                : ChainMachine.score(outcome, instance.progressDone(), instance.progressTotal());
        long paid = instance == null ? 0L : instance.rewardOutcome().chargedValue();
        Step next = ChainMachine.next(chain, step, outcome, score).orElse(null);
        if (next != null) {
            long due = now + next.interludeTicks();
            ChainRecord waiting = run.waitingFor(next.id(), new ChainRecord.Played(step.id(), score), paid, due,
                    due + GIVE_UP_TICKS);
            replace(run, waiting);
            log(waiting, step.id() + " scored " + score + ", next " + next.id());
            engine.announcer().storyNext(view(waiting, chain, now));
            return;
        }
        if (step.ending()) {
            engine.storyFinished(chain.id(), ChainMachine.endingIndex(chain, step.id()), instance);
        }
        end(run, chain, now, step.id() + " scored " + score);
    }

    private void begin(ChainRecord run, ChainDefinition chain, Step step, long now) {
        EventDefinition def = usable(step);
        if (def == null || !engine.world().loadedDimensions().contains(run.dimension())) {
            end(run, chain, now, "no event for " + step.id());
            return;
        }
        SchedulerSnapshot snap = engine.snapshot();
        if (EventScheduler.typeCapReached(def.category(), snap, engine.settings())
                || EventScheduler.bossFreeDimensions(def, snap, List.of(run.dimension())).isEmpty()) {
            if (now >= run.giveUpAt()) {
                end(run, chain, now, "no free slot for " + step.id());
            } else {
                replace(run, run.postponed(now + RETRY_TICKS));
            }
            return;
        }
        // A chapter with no place of its own (a market change, a war) does not take the story's.
        BlockPos anchor = def.bounds().kind().strategy() == AnchorStrategy.NONE ? null
                : run.anchor().orElse(null);
        EventEngine.Creation created = engine.createInstance(def, run.dimension(), EventOrigin.CHAIN, anchor, now);
        EventInstance instance = created.instance();
        if (instance == null) {
            end(run, chain, now, step.id() + " could not start (" + created.code() + ")");
            return;
        }
        instance.rewardCeiling(Math.max(0L, chain.chainBudget() - run.spent()));
        replace(run, run.running(instance.id()));
    }

    /** Takes a story off the list; its last event, if one still runs, goes on by itself. */
    private void end(ChainRecord run, ChainDefinition chain, long now, String why) {
        replace(run, null);
        log(run, "over: " + why);
        if (!run.played().isEmpty() || why.contains("scored")) {
            engine.announcer().storyEnded(view(run, chain, now));
        }
    }

    /** An operator ends a story: the pause ends at once, a running chapter is cancelled. */
    boolean stop(Identifier chainId, long now) {
        for (ChainRecord run : runs()) {
            if (run.chainId().equals(chainId)) {
                replace(run, null);
                log(run, "stopped");
                run.instance().ifPresent(id -> engine.cancel(id, "admin"));
                return true;
            }
        }
        return false;
    }

    /** After a restart the reward ceilings of the running chapters are worked out again. */
    void restored() {
        for (ChainRecord run : runs()) {
            ChainDefinition chain = source.get().get(run.chainId());
            EventInstance instance = run.instance().map(engine::find).orElse(null);
            if (chain != null && instance != null) {
                instance.rewardCeiling(Math.max(0L, chain.chainBudget() - run.spent()));
            }
        }
    }

    private void replace(ChainRecord run, @Nullable ChainRecord with) {
        List<ChainRecord> runs = new ArrayList<>();
        for (ChainRecord other : runs()) {
            if (!other.id().equals(run.id())) {
                runs.add(other);
            } else if (with != null) {
                runs.add(with);
            }
        }
        engine.state().setChains(runs);
    }

    // --- views ------------------------------------------------------------------------------------------

    List<ChainView> views(long now) {
        List<ChainView> out = new ArrayList<>();
        for (ChainRecord run : runs()) {
            ChainDefinition chain = source.get().get(run.chainId());
            if (chain != null && chain.step(run.step()) != null) {
                out.add(view(run, chain, now));
            }
        }
        return out;
    }

    private ChainView view(ChainRecord run, ChainDefinition chain, long now) {
        Step step = chain.step(run.step());
        if (step == null) {
            step = chain.first();
        }
        int chapter = run.played().size() + 1;
        return new ChainView(run.id(), run.shortId(), chain.id(), chain.display().title(), chain.display().summary(),
                chapterKey(step), step.intro(), chapter, chapter - 1 + ChainMachine.longestFrom(chain, step),
                run.played().stream().map(ChainRecord.Played::score).toList(), step.ending(), chain.destructive(),
                run.dimension(), run.instance().orElse(null), run.dueAt(), now);
    }

    /** A chapter's own name, or the title of the event it would use. */
    String chapterKey(Step step) {
        if (!step.title().isEmpty()) {
            return step.title();
        }
        EventDefinition def = usable(step);
        return def == null ? "story.neroevents.unknown_chapter" : def.display().title();
    }

    /** Whether a running story takes place around {@code pos} (its wreck must not fall apart yet). */
    boolean siteOf(Identifier dimension, BlockPos pos) {
        for (ChainRecord run : runs()) {
            BlockPos anchor = run.anchor().orElse(null);
            if (anchor != null && run.dimension().equals(dimension) && Math.abs(anchor.getX() - pos.getX()) <= SITE_RADIUS
                    && Math.abs(anchor.getZ() - pos.getZ()) <= SITE_RADIUS) {
                return true;
            }
        }
        return false;
    }

    private static void log(ChainRecord run, String what) {
        NeroEventsCommon.LOGGER.info("[NeroEvents] Story {} {}: {}", run.chainId(), run.shortId(), what);
    }
}
