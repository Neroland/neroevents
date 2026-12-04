# Create Compatibility

Since 0.13.0, NeroEvents ships optional data for [Create](https://github.com/Creators-of-Create/Create): a block tag
that tells Create's contraptions (mechanical pistons, bearings, gantries, rope pulleys, carts and the like) which
NeroEvents blocks they must leave where they are.

It is **data only**. NeroEvents has no dependency on Create, adds no block, item or recipe for it, and changes nothing
when Create is not installed: the tag lives in Create's own namespace and is only read by Create.

## Which Create versions

Create ships for Minecraft 1.20.1 (Forge, and Create Fabric) and Minecraft 1.21.1 (NeoForge). The tag is in every
NeroEvents build, so it takes effect wherever Create itself is installed; on every other Minecraft line it is simply
unused.

## Blocks a contraption will not move

A contraption lifts a block out of the world and puts it back somewhere else with a copy of its saved data. Some
NeroEvents blocks are placed by a running event, and the event remembers them by position: a Faction War records where
each of its objectives stands, and a Debris Crash records its salvage crates and wreck cells, and credits each player
once per crate. A moved copy would no longer match those records. These blocks are in `create:non_movable`, so Create
will not move them:

| Block | Why it stays put |
| --- | --- |
| War Objective (war beacon) | The war tracks each objective by position, captures it there and removes it there when the war ends; a moved one would be left behind or never captured. |
| Salvage Crate | The crash records its crates and wreck cells by position and credits each player once per crate position; a moved crate could be credited again, escape its wreck's decay, and crates are for players, not automation. |

Everything else moves with a contraption as normal: the Event Console only shows the events running in the world, and
the meteor and wreck rubble blocks are plain blocks. Supply pods are entities, not blocks, and are not affected.

## Moving one anyway

You don't: event blocks belong to their event. A war objective goes away when its war ends, and a salvage crate is
opened where it landed.

## For pack makers

The tag file is `data/create/tags/block/non_movable.json` with `"replace": false`, so a data pack can add to it.
Removing a NeroEvents block from it is not supported: the reasons above still apply.
