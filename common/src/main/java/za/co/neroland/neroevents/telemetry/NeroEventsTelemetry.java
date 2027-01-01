package za.co.neroland.neroevents.telemetry;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

import org.apache.logging.log4j.LogManager;

import io.sentry.Breadcrumb;
import io.sentry.IScopes;
import io.sentry.ITransaction;
import io.sentry.Scope;
import io.sentry.Scopes;
import io.sentry.SentryClient;
import io.sentry.SentryEvent;
import io.sentry.SentryLevel;
import io.sentry.SentryOptions;
import io.sentry.SpanStatus;
import io.sentry.UncaughtExceptionHandlerIntegration;
import io.sentry.protocol.Message;
import io.sentry.protocol.SentryException;
import io.sentry.protocol.SentryStackFrame;
import io.sentry.protocol.SentryStackTrace;

import za.co.neroland.nerolandcore.telemetry.RegistrationKnockOn;

import za.co.neroland.neroevents.NeroEventsCommon;
import za.co.neroland.neroevents.config.NeroEventsConfig;
import za.co.neroland.neroevents.platform.Services;

/**
 * Crash/error reporting for NeroEvents via Sentry (EU ingest), built to satisfy both the
 * CurseForge moderation rule (external analytics must be disclosed and opt-out-able) and
 * POPIA/GDPR data-minimisation:
 *
 * <ul>
 *   <li><b>Opt-out:</b> gated on {@code telemetryEnabled} in {@link NeroEventsConfig} (default ON,
 *       disclosed). Set it false to stop reporting (takes effect on restart).</li>
 *   <li><b>NeroEvents errors only:</b> {@code beforeSend} drops any event whose stack trace does
 *       not touch {@code za.co.neroland.neroevents}.</li>
 *   <li><b>No personal data:</b> {@code sendDefaultPii=false} (no IP), no server/host name, no user
 *       identity, no player names/UUIDs, and OS-account
 *       names are scrubbed from file paths. Remaining payload: stack trace,
 *       mod/MC/loader/OS/Java versions.</li>
 *   <li><b>Bounded volume:</b> per-session de-duplication plus a hard cap of
 *       {@value #MAX_EVENTS_PER_SESSION} events per game session.</li>
 * </ul>
 *
 * <p>{@link #init()} is called once per loader at bootstrap (from {@code NeroEventsCommon.init()},
 * right after the config schema is registered) and reads loader facts through
 * {@link Services#PLATFORM}.
 */
public final class NeroEventsTelemetry {

    /** Sentry DSN — a public client key (write-only ingest), safe to ship in the jar. */
   private static final String DSN = "https://529fa2f26311e4272792f89427cb21b6@o4511183823241216.ingest.de.sentry.io/4512279060349008";

    /** Stack traces must contain this package for an event to be sent. */
    private static final String PACKAGE_MARKER = "za.co.neroland.neroevents";

    /** Hard cap on events per game session (data minimisation + noise control). */
    private static final int MAX_EVENTS_PER_SESSION = 10;

    /** Cap on how many mod ids are attached as crash context (payload bound). */
    private static final int MAX_MODS_REPORTED = 300;

    /** Masks OS-account names in Windows/macOS/Linux home-directory paths. */
    private static final Pattern USER_PATH =
            Pattern.compile("(?i)(?:[A-Z]:)?[/\\\\](?:Users|home)[/\\\\][^/\\\\\\s:;,'\"]+");

    /** Masks anything shaped like a UUID (player, account or entity ids) in messages and values. */
    private static final Pattern UUID_RE =
            Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private static volatile boolean active;
    private static final AtomicInteger eventsSent = new AtomicInteger();
    private static final Set<String> seenFingerprints = ConcurrentHashMap.newKeySet();
    private static SentryLogAppender appender;
    /**
     * NeroEvents' own Sentry scopes and client, never the global {@code Sentry} hub: every Nero mod
     * bundles the same Sentry jar, and a global {@code Sentry.init} by any of them would replace the
     * others' client. {@code null} until {@link #start()} succeeds.
     */
    private static volatile IScopes scopes;
    /** Process lifetime; a field so ecj does not flag it as a leaked resource. */
    private static UncaughtExceptionHandlerIntegration uncaughtHandler;

    private NeroEventsTelemetry() {
    }

    /**
     * Called once per loader at bootstrap. Starts reporting iff a real DSN is configured AND the
     * player has not opted out ({@code telemetryEnabled=true}, the default). Dev (IDE) runs ALSO
     * report — so the developer can test error reporting end to end — but they are tagged
     * {@code environment=development} / {@code build=development} so they are trivially filtered
     * out of production metrics.
     */
    public static void init() {
        if (!NeroEventsConfig.isTelemetryEnabled()) {
            return;
        }
        start();
    }

    /**
     * Fires a single synthetic Sentry event to confirm end-to-end reporting on a real (production)
     * jar. The exception originates in NeroEvents code so it passes the package-only
     * {@code beforeSend} filter; the per-session de-dup means repeat calls in one session collapse
     * to one event (restart to test again).
     *
     * @return {@code true} if telemetry is active and the event was dispatched
     */
    public static boolean sendTestEvent(String origin) {
        if (!active) {
            return false;
        }
        capture(new IllegalStateException(
                "NeroEvents Sentry test (" + origin + ") — synthetic event, safe to ignore"));
        return true;
    }

    private static synchronized void start() {
        if (active) {
            return;
        }
        String modVersion = Services.PLATFORM.getModVersion();
        boolean dev = Services.PLATFORM.isDevelopmentEnvironment();
        SentryOptions options = baseOptions(modVersion, dev ? "development" : environmentOf(modVersion));
        // Performance: sample a small fraction of traced operations. Timing data only — no
        // personal data in a transaction.
        options.setTracesSampleRate(0.05D);
        options.setBeforeSend((event, hint) -> ForeignMixinFailure.matches(event)
                || RegistrationKnockOn.matches(event.getThrowable()) ? null : filterAndScrub(event));
        IScopes own = isolatedScopes(options, "neroevents");
        scopes = own;
        own.configureScope(scope -> {
            scope.setTag("loader", Services.PLATFORM.getPlatformName().toLowerCase(Locale.ROOT));
            scope.setTag("mc_side", Services.PLATFORM.isClient() ? "client" : "dedicated_server");
            scope.setTag("build", dev ? "development" : "production");
            scope.setTag("mc_version", minecraftVersion());
            // Loaded-mod list (public manifest ids + versions only) for mod-conflict triage.
            try {
                List<String> mods = Services.PLATFORM.getLoadedModIds();
                if (mods != null && !mods.isEmpty()) {
                    if (mods.size() > MAX_MODS_REPORTED) {
                        mods = mods.subList(0, MAX_MODS_REPORTED);
                    }
                    scope.setTag("mod_count", Integer.toString(mods.size()));
                    java.util.Map<String, Object> modContext = new java.util.HashMap<>();
                    modContext.put("count", mods.size());
                    modContext.put("ids", mods);
                    scope.setContexts("loaded_mods", modContext);
                }
            } catch (RuntimeException | LinkageError e) {
                // Mod list not available this early — skip it; the rest of the report is unaffected.
            }
        });
        // Manual release-health session for this play session; closed on a clean JVM shutdown.
        own.startSession();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                own.endSession();
                own.flush(2000L);
            } catch (RuntimeException ignored) {
                // best-effort flush on shutdown
            }
        }, "neroevents-sentry-shutdown"));
        if (appender == null) {
            appender = new SentryLogAppender();
            appender.start();
            ((org.apache.logging.log4j.core.Logger) LogManager.getRootLogger()).addAppender(appender);
        }
        active = true;
        NeroEventsCommon.LOGGER.info(
                "[NeroEvents] Telemetry enabled (anonymous error reports, EU servers; opt out via "
                        + "telemetryEnabled=false in config/neroevents.properties).");
    }

    /**
     * NeroEvents' Sentry options. Nothing identifying is ever sent: no IP or identity, no server name.
     * The shutdown hook is ours and never closes the global hub, which may belong to another mod.
     * Release health is managed by hand (random per-launch session, not linked across sessions).
     */
    static SentryOptions baseOptions(String modVersion, String environment) {
        SentryOptions options = new SentryOptions();
        options.setDsn(DSN);
        options.setRelease("neroevents@" + modVersion);
        // Dev/IDE runs report under a dedicated environment so they never mix with real releases.
        options.setEnvironment(environment);
        // POPIA/GDPR: never store the sender's IP address or identity.
        options.setSendDefaultPii(false);
        // The machine's hostname is identifying; never attach it.
        options.setAttachServerName(false);
        options.setEnableUncaughtExceptionHandler(true);
        options.setEnableShutdownHook(false);
        options.setEnableAutoSessionTracking(false);
        return options;
    }

    /**
     * Scopes bound to a client of NeroEvents' own, independent of the global {@code Sentry} hub. The
     * options are activated here (what {@code Sentry.init} would otherwise do), and the
     * uncaught-exception handler chains to whichever handler was installed before it.
     */
    static IScopes isolatedScopes(SentryOptions options, String creator) {
        options.activate();
        Scopes own = new Scopes(new Scope(options), new Scope(options), new Scope(options), creator);
        own.bindClient(new SentryClient(options));
        if (options.isEnableUncaughtExceptionHandler()) {
            uncaughtHandler = new UncaughtExceptionHandlerIntegration();
            uncaughtHandler.register(own, options);
        }
        return own;
    }

    /**
     * Drops a lightweight, non-identifying breadcrumb onto the current scope — a trail of what the
     * mod was doing that rides along with the next error report. No-op when telemetry is off. The
     * message is scrubbed of OS-account paths exactly like every other payload, and must never be
     * given player names, UUIDs or any other player data.
     */
    public static void breadcrumb(String category, String message) {
        IScopes s = scopes;
        if (!active || s == null) {
            return;
        }
        Breadcrumb crumb = new Breadcrumb();
        crumb.setType("default");
        crumb.setCategory(category);
        crumb.setLevel(SentryLevel.INFO);
        crumb.setMessage(scrub(message));
        s.addBreadcrumb(crumb);
    }

    /**
     * Times a unit of work as a sampled Sentry transaction (performance tracing). Returns the body's
     * value. When telemetry is off the body simply runs untraced, so call sites stay branch-free.
     * Only timing + operation name are recorded — never personal data.
     */
    public static <T> T trace(String operation, String name, java.util.function.Supplier<T> body) {
        IScopes s = scopes;
        if (!active || s == null) {
            return body.get();
        }
        ITransaction tx = s.startTransaction(name, operation);
        try {
            return body.get();
        } catch (RuntimeException | Error e) {
            tx.setThrowable(e);
            tx.setStatus(SpanStatus.INTERNAL_ERROR);
            throw e;
        } finally {
            tx.finish();
        }
    }

    /** {@link #trace(String, String, java.util.function.Supplier)} for a body with no return value. */
    public static void trace(String operation, String name, Runnable body) {
        trace(operation, name, () -> {
            body.run();
            return null;
        });
    }

    /**
     * The running Minecraft version, read from the loader's mod list (where "minecraft" is always
     * present) so we stay off version-specific vanilla version APIs. "unknown" if unavailable.
     */
    private static String minecraftVersion() {
        try {
            for (String mod : Services.PLATFORM.getLoadedModIds()) {
                if (mod.startsWith("minecraft ")) {
                    return mod.substring("minecraft ".length());
                }
            }
        } catch (RuntimeException | LinkageError e) {
            // fall through to unknown
        }
        return "unknown";
    }

    /** Maps the mod version's release channel to a Sentry environment. */
    private static String environmentOf(String version) {
        String v = version.toLowerCase(Locale.ROOT);
        if (v.contains("-alpha")) {
            return "alpha";
        }
        if (v.contains("-beta")) {
            return "beta";
        }
        return "production";
    }

    static boolean isActive() {
        return active;
    }

    /** Most throwables {@link #touchesNeroEvents} inspects; a cause/suppressed graph can be cyclic or very wide. */
    static final int MAX_THROWABLES = 64;

    /**
     * True if any frame of the throwable (or its causes/suppressed) is this mod's code. Walks the graph
     * iteratively with an identity set, so a cycle (an exception suppressed by its own cause) can never recurse
     * without end.
     */
    static boolean touchesNeroEvents(Throwable root) {
        if (root == null) {
            return false;
        }
        java.util.Set<Throwable> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        java.util.ArrayDeque<Throwable> queue = new java.util.ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty() && seen.size() < MAX_THROWABLES) {
            Throwable t = queue.poll();
            if (!seen.add(t)) {
                continue;
            }
            for (StackTraceElement el : t.getStackTrace()) {
                if (el.getClassName().startsWith(PACKAGE_MARKER)) {
                    return true;
                }
            }
            Throwable cause = t.getCause();
            if (cause != null) {
                queue.add(cause);
            }
            for (Throwable sup : t.getSuppressed()) {
                if (sup != null) {
                    queue.add(sup);
                }
            }
        }
        return false;
    }

    /** Capture an exception already known to touch NeroEvents code. */
    static void capture(Throwable t) {
        IScopes s = scopes;
        if (!active || s == null || t == null) {
            return;
        }
        s.captureException(t);
    }

    /** Capture a handled exception if it is still clearly from NeroEvents code. */
    public static void captureHandledException(Throwable t) {
        if (t != null && touchesNeroEvents(t)) {
            capture(t);
        }
    }

    /**
     * Capture a handled exception with non-identifying labels for triage. {@code source} and
     * {@code operation} must be stable labels (a subsystem name plus a translation key or class name),
     * never player-authored text, a rendered title, a name or a UUID.
     *
     * <p>Uses the Sentry 8.x {@code captureException(Throwable, ScopeCallback)} overload: tags set
     * inside a plain {@code withScope(...)} wrapper never reach the event. The event is marked
     * {@link SentryLevel#WARNING} and fingerprinted by mod, source, operation and exception class, so
     * unrelated handled failures stay separate issues.
     */
    public static void captureHandledException(Throwable t, String source, String operation) {
        IScopes s = scopes;
        if (!active || s == null || t == null || !touchesNeroEvents(t)) {
            return;
        }
        String safeSource = source == null ? "unknown" : scrub(source);
        String safeOperation = operation == null ? "unknown" : scrub(operation);
        try {
            s.captureException(t, scope -> {
                scope.setLevel(SentryLevel.WARNING);
                scope.setTag("handled", "true");
                scope.setTag("source", safeSource);
                scope.setTag("operation", safeOperation);
                scope.setFingerprint(List.of(NeroEventsCommon.MOD_ID, safeSource, safeOperation,
                        t.getClass().getName()));
            });
        } catch (RuntimeException | LinkageError e) {
            NeroEventsCommon.LOGGER.debug("[NeroEvents] telemetry: failed to report a handled exception", e);
        }
    }

    /** Capture a (scrubbed, truncated) FATAL log line that names NeroEvents without a throwable. */
    static void captureMessage(String message) {
        IScopes s = scopes;
        if (!active || s == null) {
            return;
        }
        String scrubbed = scrub(message);
        if (scrubbed.length() > 4000) {
            scrubbed = scrubbed.substring(0, 4000) + "…[truncated]";
        }
        SentryEvent event = new SentryEvent();
        event.setLevel(SentryLevel.FATAL);
        Message msg = new Message();
        msg.setFormatted(scrubbed);
        event.setMessage(msg);
        s.captureEvent(event);
    }

    /**
     * The single privacy/noise gate every outgoing event passes through: keep only
     * NeroEvents-related events, de-duplicate, rate-limit, and scrub PII. Returning {@code null}
     * drops the event.
     */
    private static SentryEvent filterAndScrub(SentryEvent event) {
        if (!isNeroEventsRelated(event)) {
            return null;
        }
        String fingerprint = fingerprintOf(event);
        if (!seenFingerprints.add(fingerprint)) {
            return null; // already reported this session
        }
        if (eventsSent.incrementAndGet() > MAX_EVENTS_PER_SESSION) {
            return null;
        }
        // POPIA/GDPR scrubbing: no user identity, no hostname, no OS-account names in paths.
        event.setUser(null);
        event.setServerName(null);
        List<SentryException> scrubExceptions = event.getExceptions();
        if (scrubExceptions != null) {
            for (SentryException ex : scrubExceptions) {
                String value = ex.getValue();
                if (value != null) {
                    ex.setValue(scrub(value));
                }
                SentryStackTrace st = ex.getStacktrace();
                List<SentryStackFrame> frames = st == null ? null : st.getFrames();
                if (frames != null) {
                    for (SentryStackFrame frame : frames) {
                        frame.setAbsPath(null);
                        String filename = frame.getFilename();
                        if (filename != null) {
                            frame.setFilename(scrub(filename));
                        }
                    }
                }
            }
        }
        Message message = event.getMessage();
        if (message != null) {
            if (message.getFormatted() != null) {
                message.setFormatted(scrub(message.getFormatted()));
            }
            if (message.getMessage() != null) {
                message.setMessage(scrub(message.getMessage()));
            }
        }
        return event;
    }

    private static boolean isNeroEventsRelated(SentryEvent event) {
        Throwable t = event.getThrowable();
        if (t != null && touchesNeroEvents(t)) {
            return true;
        }
        List<SentryException> exceptions = event.getExceptions();
        if (exceptions != null) {
            for (SentryException ex : exceptions) {
                SentryStackTrace st = ex.getStacktrace();
                List<SentryStackFrame> frames = st == null ? null : st.getFrames();
                if (frames == null) {
                    continue;
                }
                for (SentryStackFrame frame : frames) {
                    String module = frame.getModule();
                    if (module != null && module.startsWith(PACKAGE_MARKER)) {
                        return true;
                    }
                }
            }
        }
        Message message = event.getMessage();
        String formatted = message == null ? null : message.getFormatted();
        return formatted != null && formatted.contains(PACKAGE_MARKER);
    }

    private static String fingerprintOf(SentryEvent event) {
        StringBuilder sb = new StringBuilder();
        List<SentryException> exceptions = event.getExceptions();
        Message message = event.getMessage();
        if (exceptions != null) {
            for (SentryException ex : exceptions) {
                sb.append(ex.getType()).append('|');
                SentryStackTrace st = ex.getStacktrace();
                List<SentryStackFrame> frames = st == null ? null : st.getFrames();
                if (frames != null) {
                    for (SentryStackFrame frame : frames) {
                        String module = frame.getModule();
                        if (module != null && module.startsWith(PACKAGE_MARKER)) {
                            sb.append(module).append(':').append(frame.getLineno()).append('|');
                        }
                    }
                }
            }
        } else if (message != null) {
            String formatted = message.getFormatted();
            if (formatted != null) {
                sb.append(formatted, 0, Math.min(200, formatted.length()));
            }
        }
        return sb.toString();
    }

    /**
     * Removes the OS account from a string: this JVM's actual home directory (both separator styles)
     * and account name first, then any remaining {@code /Users/<x>} / {@code /home/<x>} /
     * {@code C:\Users\<x>} path prefix; then anything shaped like a UUID becomes {@code <uuid>}. Never returns
     * {@code null} for a non-null input.
     */
    static String scrub(String text) {
        if (text == null) {
            return null;
        }
        String scrubbed = text;
        String home = System.getProperty("user.home");
        if (home != null && !home.isBlank()) {
            scrubbed = scrubbed.replace(home, "~");
            scrubbed = scrubbed.replace(home.replace('\\', '/'), "~");
        }
        String user = System.getProperty("user.name");
        if (user != null && !user.isBlank()) {
            scrubbed = scrubbed.replace(user, "[user]");
        }
        scrubbed = USER_PATH.matcher(scrubbed).replaceAll("/~");
        return UUID_RE.matcher(scrubbed).replaceAll("<uuid>");
    }
}
