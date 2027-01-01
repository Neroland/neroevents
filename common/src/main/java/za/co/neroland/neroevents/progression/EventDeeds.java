package za.co.neroland.neroevents.progression;

import java.util.List;
import java.util.UUID;

import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;

import za.co.neroland.nerolandcore.deed.Deed;
import za.co.neroland.nerolandcore.deed.Deeds;

import za.co.neroland.neroevents.NeroEventsCommon;

/**
 * What NeroEvents tells Neroland Core's deeds each time a player does it, so that another mod (NeroTrophies' Trophy
 * Seasons) can count it. Nothing is stored here and no player is logged. The ids are a public contract: never rename one.
 */
public final class EventDeeds {

    /** Took part in an event (once an event, at the first credit). */
    public static final Identifier EVENT_JOINED = id("event_joined");
    /** Was the first to open a supply pod. */
    public static final Identifier SUPPLY_CLAIMED = id("supply_claimed");
    /** Was credited in a raid or an invasion that was beaten back. */
    public static final Identifier RAID_REPELLED = id("raid_repelled");
    /** Met the contribution floor on a world boss that fell. */
    public static final Identifier BOSS_BEATEN = id("boss_beaten");
    /** Was in a storm's dimension when the storm ran its course. */
    public static final Identifier STORM_SURVIVED = id("storm_survived");
    /** Was credited on the winning side of a faction war. */
    public static final Identifier WAR_WON = id("war_won");
    /** Was credited in the last chapter of a story. */
    public static final Identifier STORY_FINISHED = id("story_finished");

    public static final List<Identifier> ALL = List.of(EVENT_JOINED, SUPPLY_CLAIMED, RAID_REPELLED, BOSS_BEATEN,
            STORM_SURVIVED, WAR_WON, STORY_FINISHED);

    private EventDeeds() {
    }

    /** {@code player}, who may be offline, did {@code deed} once. */
    public static void report(MinecraftServer server, UUID player, Identifier deed) {
        Deeds.report(server, player, deed, 1, Deed.UNTIMED);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(NeroEventsCommon.MOD_ID, path);
    }
}
