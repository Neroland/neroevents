package za.co.neroland.neroevents.link;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import net.minecraft.server.MinecraftServer;

import za.co.neroland.nerolandcore.link.LinkEvent;
import za.co.neroland.nerolandcore.link.LinkModuleInfo;
import za.co.neroland.nerolandcore.link.NeroLinkRegistry;

import za.co.neroland.neroevents.NeroEventsCommon;
import za.co.neroland.neroevents.config.NeroEventsConfig;
import za.co.neroland.neroevents.data.NeroEventsData;
import za.co.neroland.neroevents.event.EventEngine;
import za.co.neroland.neroevents.event.EventInstance;
import za.co.neroland.neroevents.event.EventSignals;
import za.co.neroland.neroevents.event.EventView;
import za.co.neroland.neroevents.platform.Services;
import za.co.neroland.neroevents.reward.RewardEvents;

/**
 * NeroEvents' module for Neroland Core's link API, read by the NeroLink bridge and its companion app.
 *
 * <ul>
 *   <li><b>Sections</b> ({@link EventsLinkSnapshots}): {@code schedule}, {@code events}, {@code active},
 *       {@code upcoming}, {@code history}, {@code chains}, {@code me}, {@code wiki}. Everything but {@code me} is the same for every
 *       player; {@code me} holds the requester's own data only.</li>
 *   <li><b>Actions</b> ({@link EventsLinkActions}): {@code vote}, {@code claim_rewards}, {@code remind}. Each has
 *       its own switch, rate limit and duplicate protection; none moves the world.</li>
 *   <li><b>Events</b> ({@link EventsLinkEvents}): topic {@code neroevents.events} — lifecycle broadcasts with ids
 *       and counts only, and player-scoped notifications (reminders, "you earned something") only while
 *       {@code pushNotificationsEnabled} is on.</li>
 * </ul>
 *
 * <p>The module persists nothing. Its in-memory per-player state (reminders, request ids, rate-limit windows) joins
 * the composite eraser as store {@code "link"}, registered before anything is handed to Core, and is cleared when the
 * server changes.
 *
 * <p>{@link #init()} is common init slot 8, the last step, and is guarded: a missing or older Core link API (or
 * anything else) logs one warning and leaves the mod working.
 */
public final class EventsLinkModule {

    public static final String MODULE_ID = NeroEventsCommon.MOD_ID;
    public static final int SCHEMA_VERSION = 2;

    public static final String SECTION_SCHEDULE = "schedule";
    public static final String SECTION_EVENTS = "events";
    public static final String SECTION_ACTIVE = "active";
    public static final String SECTION_UPCOMING = "upcoming";
    public static final String SECTION_HISTORY = "history";
    public static final String SECTION_CHAINS = "chains";
    public static final String SECTION_ME = "me";
    public static final String SECTION_WIKI = "wiki";
    public static final List<String> SECTIONS = List.of(SECTION_SCHEDULE, SECTION_EVENTS, SECTION_ACTIVE,
            SECTION_UPCOMING, SECTION_HISTORY, SECTION_CHAINS, SECTION_ME, SECTION_WIKI);

    public static final String ACTION_VOTE = "vote";
    public static final String ACTION_CLAIM = "claim_rewards";
    public static final String ACTION_REMIND = "remind";
    /** The whole list: nothing else is ever an action. */
    public static final List<String> ACTIONS = List.of(ACTION_VOTE, ACTION_CLAIM, ACTION_REMIND);

    /** The reminder check runs this often (server ticks). */
    static final int TICK_INTERVAL = 20;

    static final EventsLinkReminders REMINDERS = new EventsLinkReminders();
    static final LinkRequestDedup DEDUP = new LinkRequestDedup();
    static final LinkRateLimiter LIMITER = LinkRateLimiter.standard();

    private static volatile EventsLinkEvents events;
    private static volatile boolean registered;
    private static volatile MinecraftServer lastServer;
    /** The {@code "link"} eraser this process added (tests remove it again). */
    static volatile NeroEventsData.StoreEraser activeEraser;

    private EventsLinkModule() {
    }

    /** Common init slot 8, the last step. Guarded; it can never break startup. */
    public static void init() {
        boolean enabled;
        try {
            enabled = NeroEventsConfig.LINK_MODULE_ENABLED.get();
        } catch (RuntimeException | LinkageError e) {
            enabled = true;
        }
        init(new Registrar() {
            @Override
            public void register(EventsLinkSnapshots snapshots, EventsLinkActions actions, LinkModuleInfo info) {
                NeroLinkRegistry.registerSnapshotProvider(snapshots, info);
                NeroLinkRegistry.registerActionHandler(actions, info);
            }

            @Override
            public Consumer<LinkEvent> bus() {
                return event -> NeroLinkRegistry.eventBus().publish(event);
            }
        }, enabled);
    }

    /** What hands the module to Core (a seam so a test can make it throw or capture events). */
    interface Registrar {
        void register(EventsLinkSnapshots snapshots, EventsLinkActions actions, LinkModuleInfo info);

        Consumer<LinkEvent> bus();
    }

    /** @return true when the module was registered */
    static synchronized boolean init(Registrar registrar, boolean enabled) {
        NeroEventsData.StoreEraser linkEraser = null;
        boolean handedOut = false;
        try {
            if (!enabled) {
                NeroEventsCommon.LOGGER.info("[NeroEvents] Link module disabled by config (linkModuleEnabled=false).");
                return false;
            }
            if (registered) {
                return true;
            }
            // Erasure first, so no per-player link state can exist without its eraser.
            linkEraser = eraser();
            NeroEventsData.addStore(linkEraser);
            activeEraser = linkEraser;
            LinkModuleInfo info = new LinkModuleInfo(MODULE_ID, modVersion(), SCHEMA_VERSION, SECTIONS, ACTIONS);
            Consumer<LinkEvent> bus = guarded(registrar.bus());
            EventsLinkEvents pipeline = new EventsLinkEvents(REMINDERS, bus, EventsLinkSettings::fromConfig,
                    System::currentTimeMillis);
            handedOut = true;
            events = pipeline;
            registrar.register(new EventsLinkSnapshots(REMINDERS), new EventsLinkActions(REMINDERS, DEDUP, LIMITER),
                    info);
            EventSignals.subscribe(signal -> {
                try {
                    pipeline.onSignal(signal);
                } catch (RuntimeException | LinkageError e) {
                    warnOnce("signal", e);
                }
            });
            RewardEvents.onRewarded(batch -> {
                try {
                    pipeline.onRewarded(batch);
                } catch (RuntimeException | LinkageError e) {
                    warnOnce("rewarded", e);
                }
            });
            registered = true;
            NeroEventsCommon.LOGGER.info("[NeroEvents] Link module registered ({} sections, {} actions).",
                    SECTIONS.size(), ACTIONS.size());
            return true;
        } catch (RuntimeException | LinkageError e) {
            // The link module is optional; it must never take mod construction down with it. When nothing was handed
            // to Core its eraser goes too; once a provider may be live, the eraser stays with it.
            if (linkEraser != null && !handedOut) {
                NeroEventsData.removeStore(linkEraser);
                activeEraser = null;
            }
            NeroEventsCommon.LOGGER.warn("[NeroEvents] Link module not registered ({}); events are unaffected.",
                    e.getClass().getName());
            return false;
        }
    }

    /**
     * Called from the engine's server tick. Clears the per-player state when the server changes, then about once a
     * second sends the due "starts soon" notes. Never throws.
     */
    public static void tick(MinecraftServer server) {
        EventsLinkEvents pipeline = events;
        if (pipeline == null || server == null) {
            return;
        }
        try {
            if (server != lastServer) {
                lastServer = server;
                clearAll();
            }
            if (server.getTickCount() % TICK_INTERVAL != 0) {
                return;
            }
            EventEngine engine = EventEngine.current();
            if (engine == null) {
                return;
            }
            long now = engine.now();
            List<EventView> views = new ArrayList<>();
            for (EventInstance instance : engine.live()) {
                views.add(instance.view(now));
            }
            pipeline.tick(views);
        } catch (RuntimeException | LinkageError e) {
            warnOnce("tick", e);
        }
    }

    /** How many reminders {@code player} holds (the privacy export's {@code live.reminders} count). */
    public static int reminderCount(UUID player) {
        return player == null ? 0 : REMINDERS.count(player);
    }

    /** The {@code "link"} eraser: in-memory state only, nothing persisted to back up. */
    static NeroEventsData.StoreEraser eraser() {
        return new NeroEventsData.StoreEraser() {
            @Override
            public String name() {
                return "link";
            }

            @Override
            public void erase(MinecraftServer server, UUID player) {
                if (player == null) {
                    return;
                }
                REMINDERS.forget(player);
                DEDUP.forget(player);
                LIMITER.forget(player);
            }

            @Override
            public void backupNow(MinecraftServer server) {
                // Nothing on disk: reminders, request ids and rate-limit windows live in memory only.
            }
        };
    }

    /** Whether the link module holds anything for {@code player} (erasure-conformance probe). */
    public static boolean holdsAnyFor(UUID player) {
        return REMINDERS.holdsAnyFor(player) || DEDUP.holdsAnyFor(player) || LIMITER.holdsAnyFor(player);
    }

    /** Whether {@link #init()} registered the module in this process. */
    public static boolean isRegistered() {
        return registered;
    }

    static void clearAll() {
        REMINDERS.clear();
        DEDUP.clear();
        LIMITER.clear();
    }

    private static String modVersion() {
        try {
            return Services.PLATFORM.getModVersion();
        } catch (RuntimeException | LinkageError e) {
            return "unknown";
        }
    }

    /** A publisher that can never throw into the engine. */
    private static Consumer<LinkEvent> guarded(Consumer<LinkEvent> bus) {
        return event -> {
            try {
                bus.accept(event);
            } catch (RuntimeException | LinkageError e) {
                warnOnce("publish", e);
            }
        };
    }

    private static volatile boolean warned;

    private static void warnOnce(String where, Throwable e) {
        if (!warned) {
            warned = true;
            NeroEventsCommon.LOGGER.warn("[NeroEvents] Link module {} failed ({}); further failures are not logged.",
                    where, e.getClass().getName());
        }
    }
}
