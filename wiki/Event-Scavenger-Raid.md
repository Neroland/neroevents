# Scavenger raid

A crew of scavengers comes for a fresh wreck. They are part of the [Wreckfall](Stories.md#wreckfall) story.

![A Scout, a Cutter and a Hauler](https://raw.githubusercontent.com/Neroland/neroevents/main/art/gallery/neroevents_gallery_11_scavengers.png)

| | |
| --- | --- |
| Severity | **COMBAT** (red crossed blades) |
| Needs | Neroland Core only |
| Can damage | Players in the fight. A crew that strips a wreck removes that wreck's own blocks, and nothing else |
| Location | Shown: the console and your screen point the way |

## The crew

| Scavenger | Health | Hits for | What to expect |
| --- | --- | --- | --- |
| Scout | 18 | 3 | Fast and light. Runs straight at you |
| Cutter | 24 | 4 | Carries a cutting torch that sets you alight, and goes for beacons and wrecks |
| Hauler | 44 | 6 | Slow, armoured and hard to push. Comes from the second wave on |

## What to do

Three waves come, each with four scavengers and two more for every player there (24 at most). Beat at least half of
them and the raid is won. Damage you deal counts as taking part; standing nearby does not. On Peaceful the event is
skipped.

## Picked Clean

When a story goes badly, one small crew comes back to take the wreck apart, block by block, and leaves when nothing is
left or after three minutes. They only touch blocks a wreck placed, never yours. You can still drive them off.

## Switches

- `eventsDisabled=scavengers` stops the raid.
- `maxConcurrentRaids=0` stops every raid.
- Its numbers are in the event's data file: see [Writing your own events](Writing-Your-Own-Events.md).

Operators can start one with `/neroevents start neroevents:core/scavengers`. The creative tab has a Scavenger Spawn Egg.

## See also

- [Stories](Stories.md)
- [Distress Beacon](Event-Distress-Beacon.md)
