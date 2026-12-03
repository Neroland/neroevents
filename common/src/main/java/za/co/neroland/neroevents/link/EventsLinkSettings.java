package za.co.neroland.neroevents.link;

import za.co.neroland.neroevents.config.NeroEventsConfig;

/**
 * The link module's server switches, read once per use from {@code config/neroevents.properties} (tests build one
 * directly).
 *
 * @param pushEnabled            {@code pushNotificationsEnabled}: false publishes no notification to anyone
 * @param pushResolved           {@code linkPushResolvedToContributors}: "it ended and you earned something"
 * @param voteEnabled            {@code linkActionVoteEnabled}
 * @param claimEnabled           {@code linkActionClaimEnabled}
 * @param remindEnabled          {@code linkActionRemindEnabled}
 * @param remindLeadTicks        {@code linkRemindLeadTicks}: how long before the start the "starts soon" note goes
 * @param maxReminders           {@code linkMaxRemindersPerPlayer}
 * @param historyDefaultLimit    {@code linkHistoryDefaultLimit}
 */
public record EventsLinkSettings(boolean pushEnabled, boolean pushResolved, boolean voteEnabled, boolean claimEnabled,
        boolean remindEnabled, int remindLeadTicks, int maxReminders, int historyDefaultLimit) {

    /** The shipped defaults. */
    public static EventsLinkSettings defaults() {
        return new EventsLinkSettings(true, true, true, true, true, 2400, 16, 50);
    }

    /** The live values. */
    public static EventsLinkSettings fromConfig() {
        return new EventsLinkSettings(NeroEventsConfig.isPushNotificationsEnabled(),
                NeroEventsConfig.LINK_PUSH_RESOLVED_TO_CONTRIBUTORS.get(),
                NeroEventsConfig.LINK_ACTION_VOTE_ENABLED.get(), NeroEventsConfig.LINK_ACTION_CLAIM_ENABLED.get(),
                NeroEventsConfig.LINK_ACTION_REMIND_ENABLED.get(), NeroEventsConfig.LINK_REMIND_LEAD_TICKS.get(),
                NeroEventsConfig.LINK_MAX_REMINDERS_PER_PLAYER.get(), NeroEventsConfig.LINK_HISTORY_DEFAULT_LIMIT.get());
    }
}
