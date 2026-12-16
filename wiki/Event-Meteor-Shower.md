# Meteor shower

Meteors fall over a wide area for a few minutes. Each one digs a small crater with a hot crater pocket in
the middle.

| | |
| --- | --- |
| Severity | **HAZARD** (amber warning triangle) |
| Needs | Neroland Core only (the space variant needs a mod that adds space dimensions, such as Nerospace) |
| Can damage | **Terrain**: craters replace the ground where meteors land |
| Location | Announced by dimension only |

## What to do

Keep clear while it falls, then go mining in the craters. Break a **crater pocket** for loot; each one
you open counts as taking part, and when the shower ends everyone who took part shares its rewards —
see [Rewards](Rewards.md). The craters and their meteor ore stay after the event.

## What it changes

Each impact digs a crater of meteor rock (radius 2 to 4) with some embedded meteor ore and a crater
pocket. A crater **never** lands:

- in a protected area — exclusion zones, near world spawn, in a NeroColonies colony or an Open Parties
  and Claims claim, near Neroland security or colony blocks, or in an area that cannot be checked
  because it is not loaded (see [Protection and fair play](Protection-and-Fair-Play.md));
- within `craterBlockEntityMarginBlocks` (4) blocks of any block entity — a chest, a machine, a sign —
  while `craterAvoidsBlockEntities` is on;
- when `meteorBlockDamage` is off or `destructiveEventsEnabled` is off.

In those cases the meteor lands softly: no crater, only the pocket. A few craters per chunk and per
shower at most; further meteors land softly too.

Embedded Meteor Ore is a Neroland Core block (`nerolandcore:embedded_meteor_ore`) since Core 1.25.0. Craters still
place it, and blocks from older worlds load as the Core block. Without NeroEvents, Core's Ore Reclaimer turns it into
Deepslate Iron Ore.

## Where the meteors land

The first meteor lands on the event's centre; the rest are spread evenly over the whole event area on a
spiral, each one turned away from the last, so a shower covers its area instead of clumping in one spot.
A meteor whose landing spot is not loaded is moved closer to the centre (up to four times) before it is
given up.

## The two meteor events

| Event | Where | Area | How often |
| --- | --- | --- | --- |
| Meteor Shower (`neroevents:core/meteor_shower`) | The Overworld. | 256 blocks around the centre | Weight 4, at most once every 3 hours |
| Meteor Storm (`neroevents:core/meteor_shower_space`) | Space dimensions (dimension types in `neroland:space/dimensions`), with more meteors and more ore. | 320 blocks | Weight 3, at most once every 3 hours |

## Switches

- `eventsDisabled=meteor_shower` — no meteor showers at all, on any world. Use `meteor_shower_space` or
  `core/meteor_shower` to turn off only one of the two. See
  [Turning off single events](Configuration.md#turning-off-single-events).
- `meteorBlockDamage=false` — meteors still fall but every impact is a soft landing, so roofs stay whole.
- `destructiveEventsEnabled=false` — no meteor events, and no other event that can change blocks either.
- `craterAvoidsBlockEntities`, `craterBlockEntityMarginBlocks` — keep craters away from block entities.
- On your own screen, the *Impact flash* switch in [HUD settings](HUD-Settings.md) turns the bright
  impact flash off.

## See also

- [How events work](Events.md)
- [Writing your own events](Writing-Your-Own-Events.md) — the meteor-shower payload settings
