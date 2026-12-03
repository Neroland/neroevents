package za.co.neroland.neroevents.link;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import org.jetbrains.annotations.Nullable;

import za.co.neroland.nerolandcore.link.LinkActionHandler;
import za.co.neroland.nerolandcore.link.LinkActionResult;

import za.co.neroland.neroevents.NeroEventsCommon;
import za.co.neroland.neroevents.compat.CompatServer;
import za.co.neroland.neroevents.console.ConsoleIntents;
import za.co.neroland.neroevents.event.EventEngine;
import za.co.neroland.neroevents.event.EventInstance;
import za.co.neroland.neroevents.event.EventPhase;
import za.co.neroland.neroevents.event.VoteTally;
import za.co.neroland.neroevents.reward.RewardCrates;

/**
 * The companion app's three actions, and nothing else: {@code vote}, {@code claim_rewards}, {@code remind}. No action
 * starts, cancels, skips or reweights an event, changes a zone or touches the privacy commands.
 *
 * <h2>Pipeline (every call, in order)</h2>
 * <ol>
 *   <li>a player id and a known action ({@code VALIDATION});</li>
 *   <li>the action's switch ({@code linkAction<Name>Enabled}: {@code ACTION_DISABLED});</li>
 *   <li>a {@code requestId} longer than 64 characters: {@code VALIDATION}; a replayed one returns the first result
 *       with nothing applied twice;</li>
 *   <li>the per-player rate limit ({@code VALIDATION "rate limited, retry in <s>s"}; refused calls are not
 *       counted);</li>
 *   <li>parameters, then the same engine or crate call the console and the commands use; the result is remembered
 *       for the request id.</li>
 * </ol>
 *
 * <p>Messages are fixed text; logs carry the action id and exception class only.
 */
final class EventsLinkActions implements LinkActionHandler {

    private final EventsLinkReminders reminders;
    private final LinkRequestDedup dedup;
    private final LinkRateLimiter limiter;

    EventsLinkActions(EventsLinkReminders reminders, LinkRequestDedup dedup, LinkRateLimiter limiter) {
        this.reminders = reminders;
        this.dedup = dedup;
        this.limiter = limiter;
    }

    @Override
    public String moduleId() {
        return EventsLinkModule.MODULE_ID;
    }

    @Override
    public List<String> actionIds() {
        return EventsLinkModule.ACTIONS;
    }

    /** Only {@code remind} works offline: a vote and a claim need the player in the game (the bridge answers 409). */
    @Override
    public boolean allowOffline(String actionId) {
        return EventsLinkModule.ACTION_REMIND.equals(actionId);
    }

    @Override
    public LinkActionResult execute(UUID playerId, String actionId, JsonObject params) {
        try {
            return run(playerId, actionId, params);
        } catch (RuntimeException | LinkageError e) {
            NeroEventsCommon.LOGGER.warn("[NeroEvents] Link action {} failed ({}).",
                    actionId != null && EventsLinkModule.ACTIONS.contains(actionId) ? actionId : "?",
                    e.getClass().getName());
            return LinkActionResult.error(LinkActionResult.Error.INTERNAL, "Something went wrong; nothing was changed.");
        }
    }

    private LinkActionResult run(@Nullable UUID player, @Nullable String actionId, @Nullable JsonObject params) {
        if (player == null || actionId == null || !EventsLinkModule.ACTIONS.contains(actionId)) {
            return validation("Unknown action.");
        }
        EventsLinkSettings settings = EventsLinkSettings.fromConfig();
        boolean enabled = switch (actionId) {
            case EventsLinkModule.ACTION_VOTE -> settings.voteEnabled();
            case EventsLinkModule.ACTION_CLAIM -> settings.claimEnabled();
            default -> settings.remindEnabled();
        };
        if (!enabled) {
            return LinkActionResult.error(LinkActionResult.Error.ACTION_DISABLED,
                    "This action is switched off on this server.");
        }
        JsonElement rawId = params == null ? null : params.get("requestId");
        String requestId = null;
        if (rawId != null && !rawId.isJsonNull()) {
            if (!rawId.isJsonPrimitive() || rawId.getAsString().length() > LinkRequestDedup.MAX_REQUEST_ID) {
                return validation("Bad request id.");
            }
            requestId = rawId.getAsString();
        }
        long now = System.currentTimeMillis();
        LinkActionResult replay = dedup.lookup(player, actionId, requestId, now);
        if (replay != null) {
            return replay;
        }
        long wait = limiter.tryAcquire(player, actionId, now);
        if (wait > 0L) {
            long seconds = Math.max(1L, (wait + 999L) / 1000L);
            return validation("rate limited, retry in " + seconds + "s");
        }
        MinecraftServer server = CompatServer.current();
        EventEngine engine = EventEngine.current();
        if (server == null || engine == null) {
            return LinkActionResult.error(LinkActionResult.Error.INTERNAL, "The server is not running events yet.");
        }
        LinkActionResult result = switch (actionId) {
            case EventsLinkModule.ACTION_VOTE -> vote(server, engine, player, params);
            case EventsLinkModule.ACTION_CLAIM -> claim(server, engine, player);
            default -> remind(engine, player, params, settings);
        };
        dedup.remember(player, actionId, requestId, result, now);
        return result;
    }

    // --- vote --------------------------------------------------------------------------------------

    private static LinkActionResult vote(MinecraftServer server, EventEngine engine, UUID player,
            @Nullable JsonObject params) {
        if (server.getPlayerList().getPlayer(player) == null) {
            return LinkActionResult.error(LinkActionResult.Error.PLAYER_OFFLINE_REQUIRED,
                    "Join the server to vote.");
        }
        UUID instanceId = uuidParam(params, "instanceId");
        if (instanceId == null) {
            return validation("Missing or bad instanceId.");
        }
        String choice = stringParam(params, "choice");
        if (!"yes".equals(choice) && !"no".equals(choice)) {
            return validation("choice must be \"yes\" or \"no\".");
        }
        boolean yes = "yes".equals(choice);
        EventInstance target = find(engine.live(), instanceId);
        EventInstance recent = target == null ? find(engine.recent(), instanceId) : null;
        boolean cancelled = recent != null && recent.phase() == EventPhase.CANCELLED;
        Optional<ConsoleIntents.Deny> deny = ConsoleIntents.checkVote(target != null,
                target == null ? null : target.phase(), target != null && target.votes().open(), cancelled,
                engine.effectiveConsent());
        if (deny.isPresent() || target == null) {
            return validation(voteRefusal(deny.orElse(ConsoleIntents.Deny.VOTE_CLOSED)));
        }
        // The same engine path as /neroevents vote and the console.
        VoteTally.CastResult result = engine.vote(target, player, yes);
        if (result == VoteTally.CastResult.CLOSED) {
            return validation(voteRefusal(ConsoleIntents.Deny.VOTE_CLOSED));
        }
        JsonObject state = new JsonObject();
        state.addProperty("instanceId", target.id().toString());
        state.addProperty("choice", yes ? "yes" : "no");
        state.addProperty("result", result.name());
        state.addProperty("yes", Math.max(0, target.votes().yes()));
        state.addProperty("no", Math.max(0, target.votes().no()));
        return LinkActionResult.ok(state);
    }

    /** Fixed text for a refused vote. */
    static String voteRefusal(ConsoleIntents.Deny deny) {
        return switch (deny) {
            case VOTING_OFF -> "This server does not ask for votes.";
            case CANCELLED_BY_ADMIN -> "That event was called off.";
            case EVENT_OVER -> "That event is over.";
            default -> "Voting on that event is closed.";
        };
    }

    // --- claim_rewards -----------------------------------------------------------------------------

    private static LinkActionResult claim(MinecraftServer server, EventEngine engine, UUID player) {
        ServerPlayer online = server.getPlayerList().getPlayer(player);
        if (online == null) {
            return LinkActionResult.error(LinkActionResult.Error.PLAYER_OFFLINE_REQUIRED,
                    "Join the server to claim your rewards.");
        }
        RewardCrates crates = engine.crates().orElse(null);
        if (crates == null) {
            return LinkActionResult.error(LinkActionResult.Error.ACTION_DISABLED,
                    "Reward crates are not available on this server.");
        }
        // The same crate path as /neroevents claim and the console.
        RewardCrates.ClaimResult result = crates.claim(online);
        if (result.status() == RewardCrates.Status.NOT_ONLINE) {
            return LinkActionResult.error(LinkActionResult.Error.PLAYER_OFFLINE_REQUIRED,
                    "Join the server to claim your rewards.");
        }
        JsonObject state = new JsonObject();
        state.addProperty("status", result.status().name());
        state.addProperty("stacksGiven", Math.max(0, result.stacksGiven()));
        state.addProperty("stacksRemaining", Math.max(0, result.stacksRemaining()));
        state.addProperty("xpGiven", Math.max(0L, result.xpGiven()));
        return LinkActionResult.ok(state);
    }

    // --- remind --------------------------------------------------------------------------------------

    private LinkActionResult remind(EventEngine engine, UUID player, @Nullable JsonObject params,
            EventsLinkSettings settings) {
        UUID instanceId = uuidParam(params, "instanceId");
        if (instanceId == null) {
            return validation("Missing or bad instanceId.");
        }
        boolean enabled = true;
        JsonElement raw = params == null ? null : params.get("enabled");
        if (raw != null && !raw.isJsonNull()) {
            if (!raw.isJsonPrimitive() || !raw.getAsJsonPrimitive().isBoolean()) {
                return validation("enabled must be true or false.");
            }
            enabled = raw.getAsBoolean();
        }
        if (enabled) {
            EventInstance target = find(engine.live(), instanceId);
            if (target == null || !target.phase().upcoming()) {
                return validation("You can only ask about an event that has not started yet.");
            }
        }
        EventsLinkReminders.Result result = reminders.set(player, instanceId, enabled, settings.maxReminders());
        if (result == EventsLinkReminders.Result.FULL) {
            return validation("You already have " + Math.min(EventsLinkReminders.HARD_CAP, settings.maxReminders())
                    + " reminders.");
        }
        JsonObject state = new JsonObject();
        state.addProperty("instanceId", instanceId.toString());
        state.addProperty("enabled", enabled);
        state.addProperty("reminders", reminders.count(player));
        return LinkActionResult.ok(state);
    }

    // --- shared --------------------------------------------------------------------------------------

    private static @Nullable EventInstance find(List<EventInstance> instances, UUID id) {
        for (EventInstance instance : instances) {
            if (instance.id().equals(id)) {
                return instance;
            }
        }
        return null;
    }

    static @Nullable UUID uuidParam(@Nullable JsonObject params, String key) {
        String value = stringParam(params, key);
        if (value == null || value.length() != 36) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    static @Nullable String stringParam(@Nullable JsonObject params, String key) {
        JsonElement raw = params == null ? null : params.get(key);
        if (raw == null || !raw.isJsonPrimitive() || !raw.getAsJsonPrimitive().isString()) {
            return null;
        }
        return raw.getAsString();
    }

    private static LinkActionResult validation(String message) {
        return LinkActionResult.error(LinkActionResult.Error.VALIDATION, message);
    }
}
