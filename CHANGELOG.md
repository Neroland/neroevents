# Changelog

All notable changes to **NeroEvents** are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.22.0] - 2027-01-01

### Added

- The **Watch Post** for NeroColonies 1.15.0 and later: a lookout tower in three levels, with an Event Console in its ops
  room. Its Lookout tells the colony's people when an event is coming or begins, and rings a bell.

### Changed

- Built against NeoForge 26.4.1.9-beta on Minecraft 26.4.1.

## [0.21.0] - 2027-01-01

### Added

- Events you take part in, supply pods, raids and stories count towards NeroTrophies' Trophy Seasons: four season
  challenges.

### Changed

- Needs Neroland Core 1.42.0.
- Crash reports leave out follow-up errors that another mod's failed start causes.

### Fixed

- For contributors: `tools/launch.py`, which the Run, Debug and Server tasks use, also starts on Python 3.8.

## [0.20.0] - 2026-12-28

### Changed

- Block textures have new, slightly brighter shading. Every block keeps its own colours.
  Cooled Crust, the Crater Pocket, the Event Console's screen and the War Objective's glowing ring are unchanged.
- The small lights on machines now glow rose red, NeroEvents' own colour, instead of cyan. Nothing else about a block changes.
- Requires Neroland Core 1.39.2.
- For contributors: block textures are finished by `tools/neroland_style.py` (`--check` fails on one that is not), which
  `tools/gen_event_assets.py` calls when it writes a block texture. That script now needs Pillow.
- For contributors: the Run, Debug and Server tasks in the workspace now build the Neroland mods they need before the game
  starts, through `tools/launch.py`, and the Fabric jars Gradle asks for whichever loader you start. They also cover
  Minecraft 26.4.1.

## [0.19.1] - 2026-12-26

### Fixed

- Storms slow NeroAgriculture's crops, as the wiki says. The released files left that part out.
- Crashes caused by another mod's broken mixin are no longer reported as NeroEvents's.

### Changed

- Requires Neroland Core 1.38.1.
- Dependencies: NeoForge 26.4.1.7-beta, NeroAgriculture 0.18.0.

## [0.19.0] - 2026-12-25

### Added

- Stories: events that follow one another, where how one chapter ends decides the next. Six come with the mod:
  Wreckfall, Salvage Run, Salvage Rush, Solar Wreck, Cinder Trail and Spoils of War. The last four need other
  Nero mods.
- Wreckfall, for one player or many: a wreck comes down, a scavenger crew follows it, and a beacon inside starts calling
  for help. Hold the beacon and a rescue pod lands on the spot. Lose it and the crew strips the wreck.
- Scavengers, a new enemy with three roles: the quick Scout, the Cutter with a torch and the slow, armoured Hauler.
  They have their own model, sounds, loot and spawn eggs.
- The Distress Beacon: scavengers keep coming to break it, a ring shows its health, and Neroland Core's Field Repair Kit
  mends it.
- A Stories tab on the Event Console, with every chapter and how well it went, and a story strip on the HUD that counts
  down to the next chapter.
- `/neroevents chain` commands to list, preview, start and stop stories.
- `maxConcurrentChains` in the config: how many stories may run at once (0 turns stories off).
- Two quests in the Event Log chapter for NeroQuests.
- The NeroLink module shows the running stories.
- Data packs can add their own stories, and two new event types: `neroevents:scavengers` and `neroevents:holdout`.
- The gallery and the demo-world exhibit show the scavengers and the Distress Beacon.

### Changed

- Pirate raids, alien invasions and the world boss are in the released files again. They need NeroCreatures.
- Storms, faction wars and colony protection now also work on Minecraft 1.21.3, 26.1 and 26.1.1, and on NeoForge 1.20.2
  and 1.20.3.
- Requires Neroland Core 1.38.0.
- Builds against NeroEconomy 0.15.0, Nerospace 2.21.1, NeroCreatures 0.14.0, NeroColonies 1.8.0, NeroAgriculture 0.18.0
  and NeroFactions 0.14.0.

### Fixed

- Supply pods, meteors and falling debris no longer have a white outline on Minecraft 26.3 and newer, and the
  see-through parts, such as the pod's glow and fading parachute, fade as they should.

## [0.18.0] - 2026-12-24

### Added

- A NeroEvents exhibit in Neroland Core's demo world (Singleplayer, Nero Mods Demo) on Minecraft 26.3 and newer: a
  debris crash, a meteor crater, the three supply pods, faction war beacons and the Event Console, each with a short
  sign. Nothing there belongs to a running event, and events that need a place keep away from the exhibits.

### Changed

- Requires Neroland Core 1.37.3.
- Builds against NeroEconomy 0.14.1, NeroColonies 1.7.1, NeroCreatures 0.13.1.
- Updated the Neroland build plugins to 0.6.1.

## [0.17.2] - 2026-12-24

### Fixed

- Forge 26.4 and 26.4.1: the game no longer crashes on launch with "missing corresponding provider registration" for
  one of this mod's particles.
- The two sides of the gallery's war beacons have clearly different colours.

### Changed

- Crash reports name two tags differently (`mc_side` and `build`), because Sentry reserves the old names. They carry
  the same values as before.
- Rewritten store page description: shorter, current, with a first-hour guide.

## [0.17.1] - 2026-12-24

### Fixed

- Forge: opening the creative inventory on a server that does not run NeroEvents could crash the game with
  "Registry Object not present: neroevents:meteor_slag". The NeroEvents tab now leaves out items the server does not
  have.

### Changed

- Requires Neroland Core 1.37.1.
- Dependencies: NeoForge 26.4.1.5-beta, Forge 1.20.6-50.2.17, 1.21.1-52.1.22, 1.21.11-61.2.6, 26.1.2-64.1.8,
  26.2-65.1.10, 26.3-66.1.13 and 26.4.1-68.0.2, Fabric API 0.170.0 for 26.3 and 0.170.1 for 26.4.1, NeroEconomy 0.14.0,
  Nerospace 2.21.0, NeroCreatures 0.13.0, NeroColonies 1.7.0, NeroAgriculture 0.17.0, NeroFactions 0.13.0.

## [0.17.0] - 2026-12-20

### Added

- Minecraft 26.4.1 on NeoForge, Fabric and Forge.

### Changed

- The Minecraft 26.4 builds now declare 26.4 only; 26.4.1 has its own builds.
- Requires Neroland Core 1.37.0.
- Updated NeoForge for 26.4 to 26.4.0.34-beta and Forge for 26.4 to 26.4-67.0.8.

## [0.16.2] - 2026-12-17

### Added

- Gallery images in `art/gallery/`, taken by the new `captureGallery` Gradle task (a Fabric 26.4 client game test that
  builds the gallery scene and saves 1920x1080 screenshots; see `art/gallery/README.md`).

## [0.16.1] - 2026-12-17

### Fixed

- Forge 1.21 and newer: the storm sky and fog did not show. Forge reads mixin configs only from the jar manifest, which did not name them, so these mixins never ran there. The jar now lists them (Neroland convention plugins 0.6.0).

## [0.16.0] - 2026-12-16

### Added

- `eventsDisabled` now takes plain event names as well as full ids. `eventsDisabled=meteor_shower` turns off meteor
  showers; the name of a kind of event turns off every event of that kind (`supply_drop` stops every supply drop), and
  a full id or path (`core/meteor_shower`) still turns off just that one. Entries are no longer case-sensitive.
- `/neroevents list` now shows events turned off through `eventsDisabled` as disabled.
- The Configuration wiki page lists every event's name and kind, with an example.

### Changed

- Dependencies: NeoForge 26.4.0.34-beta, Forge 26.3-66.1.12, Forge 26.4-67.0.6, Neroland Core 1.35.2, NeroEconomy
  0.13.2, Nerospace 2.19.3, NeroCreatures 0.12.6, NeroColonies 1.5.2, NeroAgriculture 0.16.1, NeroFactions 0.12.3.

## [0.15.1] - 2026-12-14

### Changed

- Build: Gradle 9.9.4 and the Neroland convention plugins 0.5.0 (Stonecutter 0.10.1, Fabric Loom 1.20.2,
  ForgeGradle 7.0.42).
- Dependencies: NeoForge 26.4.0.31-beta, Forge 26.2-65.1.8, Forge 26.4-67.0.4, Fabric API 0.155.5+26.1.2, Fabric API
  0.161.2+26.2, Fabric API 0.169.4+26.3, Fabric API 0.169.4+26.4, Neroland Core 1.35.1, NeroEconomy 0.13.1, nerospace
  2.19.0, NeroCreatures 0.12.5, NeroColonies 1.5.0, NeroAgriculture 0.16.0, Sentry 8.68.0.
- CI: every GitHub Action now follows its latest major tag, so fixes and minor updates arrive without a change here.
- Tooling: markdownlint 0.42.2 for the local Gradle helper server.

## [0.15.0] - 2026-12-11

### Changed

- Meteor showers come less often: the Meteor Shower's weight drops from 8 to 4 and the Meteor Storm's from 6 to 3, and
  both wait at least 3 hours between showers (was 90 minutes).
- Meteor showers cover a larger area: the Meteor Shower now spreads over 256 blocks around its centre (was 160) and
  the Meteor Storm over 320 (was 192). Meteors are placed evenly over that area on a spiral, each turned away from the
  last, instead of at random spots that could clump together. A meteor whose landing spot is not loaded is moved
  closer to the centre before it is given up.
- Dimensions are named the way players say them in every announcement and command reply: "the Overworld",
  "the Nether", "the End", "Cindara", instead of ids such as `minecraft:overworld`. A modded dimension without a name
  of its own is named from its id (`mymod:crystal_caves` reads "Crystal Caves").
- Dependencies: NeoForge 26.4.0.19-beta.

## [0.14.4] - 2026-12-11

### Changed

- Display name: Hull Plating is now **Wreck Plating**, to keep item names distinct across the Neroland mods.
  Only the English name changes: the id `neroevents:hull_plating`, its loot, tags and wreck layouts stay the
  same, so existing wrecks and placed blocks keep working. The Scorched Panel tooltip, the gallery label and the
  wiki use the new name.
- Dependencies: Neroland Core 1.32.1, NeroAgriculture 0.14.3, NeroColonies 1.3.4, NeroCreatures 0.12.3,
  NeroFactions 0.12.2, Nerospace 2.15.2.
- Build: the main development target is now Minecraft 26.4 (settings plugin 0.4.0); older lines are backports.

## [0.14.3] - 2026-12-11

### Fixed

- NeoForge 26.4: the game no longer crashes at startup on current NeoForge 26.4 builds. NeoForge renamed its HUD
  layer classes (gui layers became hud layers) during the 26.4 beta, and the event HUD overlay was registered through
  the old name.

### Changed

- Dependencies: NeoForge 26.4.0.16-beta, Forge 26.4-67.0.2, NeroAgriculture 0.14.2, NeroColonies 1.3.2,
  NeroCreatures 0.12.1, NeroEconomy 0.12.1, NeroFactions 0.12.1.

## [0.14.2] - 2026-12-10

### Fixed

- Minecraft 26.4: creating or loading a world no longer stops on "Preparing for world creation". Minecraft 26.4
  accepts only its own command argument types, and this mod's commands used Brigadier's text and number arguments,
  which crashed the command setup. They now use Neroland Core's `CommandArguments`, which picks the right type for
  each Minecraft version; the commands work as before.
  Tab completion goes through `CommandArguments.suggest` too, since 26.4 also rejects Brigadier's own suggestion
  providers.

### Changed

- Dependencies: Neroland Core 1.32.0, NeroEconomy 0.12.0, NeroSpace 2.14.0, NeroCreatures 0.12.0, NeroColonies 1.3.0, NeroAgriculture 0.14.1, NeroFactions 0.12.0.

## [0.14.1] - 2026-12-10

### Fixed

- The event HUD update, sent every second, no longer borrows a pooled scratch buffer from Netty for each line of
  text. Some Netty 4.2 builds (seen on Forge 1.21.11) fail that allocation with "Free list is empty", which dropped
  the player's connection. The bytes on the wire are unchanged.
- Crash reporting could crash the game: when another mod logged an error whose exception chain loops back on
  itself, the log listener followed the loop until the stack overflowed and the log call threw. It now walks each
  chain once, stops after 64 exceptions, and never lets its own failure reach the code that was logging.

### Changed

- Dependencies: Neroland Core 1.31.1.

## [0.14.0] - 2026-12-08

### Added

- Minecraft 26.4 on NeoForge, Fabric and Forge.
- The code is updated for the Minecraft 26.4 API (block sound sets, menu slot sections, the new screen, command permission and client registry calls).
- Create compatibility (data only): the War Objective (war beacon) and the Salvage Crate are in Create's
  `create:non_movable` block tag (`data/create/tags/block/non_movable.json`), so a Create contraption cannot carry an
  event block away from the position its event recorded. No dependency on Create; the tag is only read when Create is
  installed (Create for Minecraft 1.20.1 on Forge and Fabric, 1.21.1 on NeoForge). Wiki page `Create-Compatibility.md`.

### Changed

- Dependencies: Forge 26.4-67.0.0, NeoForge 26.4.0.4-beta, Fabric API 0.169.3+26.4, Neroland Core 1.31.0, Forge 26.2-65.1.7, Forge 26.3-66.1.11, JEI 29.54.0.123 (26.1.2), JEI 31.25.0.136
  (26.3), NeroAgriculture 0.12.0, NeroColonies 1.2.0, NeroCreatures 0.11.0, NeroEconomy 0.11.0, Nerospace 2.13.0, the
  Neroland convention plugins 0.3.0.

## [0.12.1] - 2026-12-03

### Changed

- Build: the Gradle scripts use neroland-gradle 0.2.0. Maven Central dependencies are fetched through Google's
  mirror first, so release builds stall less often when Maven Central is slow (`-Pneroland.centralMirror=false`
  turns the mirror off).
- Build: the shared plugins now know which JEI Fabric artifacts exist for each Minecraft line, so the
  `jei_fabric_<mc>=false` overrides in `gradle.properties` are gone.
- The GitHub wiki copy of each page now opens with a link to the same page on nerolandmc.net (wiki publish workflow only; the mod is unchanged).

## [0.12.0] - 2026-12-03

### Added

- NeroLink companion-app module (`neroevents`, schema 1), registered as the last step of start-up and guarded so a
  missing or broken bridge never affects events. Sections: `schedule`, `events`, `active`, `upcoming`, `history`,
  `wiki` (the same for everyone, built from what the Event Console shows; a location only for a public event, never a
  raid or invasion target) and `me` (the requester's own rewards, crate counts, opt-out flag, own vote, reminders and
  events they take part in). Actions: `vote` and `claim_rewards` (online only, through the same engine and crate calls
  as the console and commands) and `remind` (works offline). Each action has a switch, a per-player rate limit and
  request-id replay protection.
- Live topic `neroevents.events`: lifecycle broadcasts carry ids and counts only. Notifications, off until a player
  turns them on in the app: "starts soon", "started" and "called off" for events the player asked to be reminded
  about, and "it ended and you earned something". The text is the event's name, place and timing only.
- Config keys `linkModuleEnabled`, `linkPushResolvedToContributors`, `linkActionVoteEnabled`,
  `linkActionClaimEnabled`, `linkActionRemindEnabled`, `linkRemindLeadTicks`, `linkMaxRemindersPerPlayer` and
  `linkHistoryDefaultLimit`. `pushNotificationsEnabled=false` now stops every event notification.
- The wiki is bundled into the jar so the app can show it.

### Changed

- Privacy: reminders, recent request ids and rate-limit windows for app actions are kept in memory only, dropped when
  the server stops and erased by the new `link` erasure step; the privacy export counts a player's reminders.
  PRIVACY.md and the wiki describe what the app receives.

## [0.11.3] - 2026-12-03

### Fixed

- HUD: in single player the event countdown no longer keeps running while the game is paused, and the event
  messages no longer vanish after a long pause. The local countdown between two server updates now stops while
  the game is paused and carries on where it was when you return (#14).

## [0.11.2] - 2026-12-02

### Changed

- Build: the Gradle scripts now apply the shared Neroland convention plugins (`za.co.neroland.*` from
  neroland-gradle) and keep only what NeroEvents does differently. The NeoForge and Fabric jars are unchanged.

### Fixed

- Build: a comment-only root `build.gradle.kts` is back so Dependabot's Gradle updates work again; Gradle never
  evaluates it.
- Forge: the `forge` dependency in `mods.toml` is floored at the Forge build the jar compiles against, instead of
  the major version only.
- Forge: the bundled Sentry SDK is 8.64.0, the version the code compiles against (was 8.45.0).
- Forge 1.20.x: the mixin config is now named in the jar manifest and gets its refmap, as on the other loaders.

## [0.11.1]

### Changed

- Build: every Gradle script is now Kotlin DSL (`settings.gradle.kts`, `stonecutter.gradle.kts` and each loader's
  `build.gradle.kts`). The conversion is one to one: the jars, their contents and the build tasks are unchanged. The
  unused root `build.gradle` is gone.

## [0.11.0] - 2026-11-27

### Added

- Builds for Minecraft 1.21.3, 26.1 and 26.1.1 on Fabric, Forge and NeoForge, and for NeoForge 1.20.2 and 1.20.3, matching
  Neroland Core's cells. They need Neroland Core 1.25.0 or newer. The Nerospace, NeroColonies and NeroFactions integrations
  are not in these builds yet, and NeroEconomy has no build for these lines either, so its paid features stay off there.

### Changed

- Embedded Meteor Ore moved to Neroland Core 1.25.0 as `nerolandcore:embedded_meteor_ore`. Meteor craters still place it
  and its drops are unchanged; old worlds load `neroevents:embedded_meteor_ore` as the Core block. Needs Neroland Core
  1.25.0 or newer.
- A landed supply pod can now be broken by a player (an axe or pickaxe takes three hits). It spills what it still
  holds plus a little salvage from the new loot table `neroevents:entities/supply_pod` (data-pack replaceable).
  Breaking it counts as opening it, so an unopened pod is claimed by whoever breaks it. Explosions, projectiles,
  fire and mobs still cannot hurt it, a falling pod cannot be broken, and nothing is recorded about who broke it.

## [0.10.1]

- Fabric supports Minecraft 1.20 through 1.20.6. Forge supports 1.20 through 1.20.4 and 1.20.6. NeoForge supports 1.20.4 through 1.20.6, with the Forge jar for legacy NeoForge 1.20.1.
- Use the matching Neroland Core build. The NeoForge 1.20.5 build requires Core 1.24.0 or newer. Other 1.20.x builds require Core 1.23.0 or newer. Both require Core below 2.0.

## [0.10.0] - 2026-11-22

### Added

- NeroEvents' privacy export is now part of Neroland Core's combined export (`/neroland data exportme`). It is the same
  document `/neroevents privacy export` writes, built in memory: no file, no cooldown, nothing logged.

### Changed

- Requires Neroland Core **1.20.1**.

### Fixed

- Crash reports could be silently dropped when another mod (any Nero mod included) started Sentry after NeroEvents:
  all of them share one bundled Sentry, and each global `Sentry.init` replaced the previous client. NeroEvents now
  reports through a client of its own and never touches the global hub.

## [0.9.2] - 2026-11-26

### Added

- Two player milestones for other mods to read: `neroevents:storm_survived` (you were online in a storm's dimension when it ran its course; a stopped, cancelled or restart-interrupted storm credits nobody) and `neroevents:war_victor` (you were a credited participant on the winning side of a faction war). NeroTrophies can award the Storm Survivor and War Victor trophies from them. Only the player's UUID goes into Core's progression store; nothing is logged.

## [0.9.1] - 2026-11-21

### Changed

- Transitioning to stable versions: the alpha/beta label is dropped from the version number, so this release is **0.9.1** (previously 0.9.1-beta.1). Nothing else changes with the version label.

## [0.9.1-beta.1] - 2026-11-16

### Added

- Map layers through Neroland Core's map API: live events at their public location (with their radius), and faction war beacons with the side holding each, under the same rule as the event console, so raids, invasions and events without a public location never appear. An active storm shows as a badge on its dimension. Shown by a map mod that reads Core's map registry; nothing changes without one.

### Dependencies

- Updated Neroland Core from 1.17.0 to 1.19.0 (1.19.0 adds the map API).
- Updated NeroEconomy from 0.5.0-beta.1 to 0.5.1-beta.1.
- Updated NeroColonies from 0.6.1-beta.1 to 0.8.0-beta.1.
- Updated NeroFactions from 0.7.0-beta.1 to 0.7.0-beta.2.
- Updated Nerospace from 2.0.0-beta.1 to 2.2.0.
- Updated NeroCreatures from 0.3.0-alpha.1 to 0.4.1-alpha.2.
- Updated NeroAgriculture from 0.5.0-beta.1 to 0.7.0-beta.2.
- Updated Fabric Loader from 0.19.5 to 0.20.1.
- Updated Fabric API (Minecraft 1.21.1) from 0.116.17+1.21.1 to 0.116.18+1.21.1.
- Updated Fabric API (Minecraft 26.3) from 0.162.0+26.3 to 0.166.2+26.3.
- Updated NeoForge (Minecraft 1.21.1) from 21.1.265 to 21.1.266.
- Updated NeoForge (Minecraft 26.1.2) from 26.1.2.116 to 26.1.2.126.
- Updated NeoForge (Minecraft 26.2) from 26.2.0.90 to 26.2.0.93.
- Updated NeoForge (Minecraft 26.3) from 26.3.0.76 to 26.3.0.103.
- Updated Forge (Minecraft 1.21.1) from 1.21.1-52.1.20 to 1.21.1-52.1.21.
- Updated Forge (Minecraft 1.21.11) from 1.21.11-61.2.4 to 1.21.11-61.2.5.
- Updated Forge (Minecraft 26.1.2) from 26.1.2-64.1.4 to 26.1.2-64.1.6.
- Updated Forge (Minecraft 26.2) from 26.2-65.1.4 to 26.2-65.1.6.
- Updated Forge (Minecraft 26.3) from 26.3-66.0.11 to 26.3-66.1.8.
- Updated JEI (Minecraft 26.1.2) from 29.47.0.109 to 29.53.0.115.
- Updated JEI (Minecraft 26.2) from 30.42.0.236 to 30.48.0.244.
- Updated JEI (Minecraft 26.3) from 31.12.0.65 to 31.17.0.113.
- Updated the EMI port for Minecraft 26.3 to build+62 on Fabric and NeoForge.
- Updated Open Parties and Claims (Minecraft 26.1.2) from 0.32.7 to 0.33.0.
- Updated Open Parties and Claims (Minecraft 26.2) from 0.32.7 to 0.33.0.
- Updated Open Parties and Claims (Minecraft 26.3) from 0.32.8 to 0.33.0.
- Updated Stonecutter from 0.9.8 to 0.10.
- Updated the Gradle distribution from 9.8.1 to 9.9.1.
- Updated the Sentry Java SDK from 8.60.0 to 8.64.0.

## [0.9.0-beta.1] - 2026-11-14

### Changed

- **Faction wars use NeroFactions' public API** and need NeroFactions **0.7.0-beta.1** or later (the
  optional dependency's version floor is raised to match). The NeroFactions integration is now built into the
  jar by default, so faction wars run whenever NeroFactions is installed.
- **Winning a faction war pays NeroFactions event reputation.** Winners get the war's `reputation_win`
  (within `rewardReputationMaxDeltaPerEvent`) once per war, and a chat line says how much NeroFactions
  actually applied, or that nothing was gained when today's event-reputation limit is reached. Losers still
  lose `reputation_loss`.

### Fixed

- A faction war that has been decided remembers it across a save, so it can never pay out twice.

## [0.8.0-beta.1] - 2026-11-09

Craft your own Event Console, and event salvage is now worth keeping. Requires Neroland Core 1.17.0.

### Added

- **The Event Console can be crafted.** Four Salvage Plating, two Salvage Conduits, one Neroland meteor
  material (Nero alloy, starsteel or void crystal dust, or plasma glass), a glass pane and redstone. It unlocks
  in the recipe book when you first pick up plating or a conduit.
- **Salvage has a use.** Salvage Plating smelts or blasts into a starsteel nugget; plating, conduits and core
  fragments are NeroEconomy commodities when NeroEconomy is installed.
- The Event Console has the Neroland machine highlight in inventories.
- Recipe-book unlocks are generated by `tools/gen_recipe_unlocks.py` (run it again after adding a recipe;
  `--check` verifies).

### Changed

- The wiki's Event Console page lists where every NeroEvents item comes from.

## [0.7.0-beta.1] - 2026-11-02

Move event messages anywhere on screen. Requires Neroland Core 1.17.0.

### Added

- **Move event messages from anywhere.** A new key, **J** ("Move event messages" under *Controls*),
  opens *Where event messages appear* from anywhere in a world, with no Event Console needed. Fabric
  players can now open it too (Fabric has no mod-list config button).
- **Free placement.** Drag the countdown, the banner or the objectives anywhere and they stay where you
  let go. Dropping one on one of the nine dots still snaps it exactly there. The label under the picture
  reads "near Top right" when a message is not exactly on a dot.
- **Arrow keys** nudge the selected message one pixel at a time (hold Shift for ten).

### Changed

- Positions are saved as a share of the screen, so they stay put when the window is resized or the GUI
  scale changes, and a message is never pushed off the edge. Settings files from earlier versions load
  unchanged (every message stays on its anchor).
- *Reset to default* now also clears any free placement.

### Fixed

- When the countdown and the objectives shared a bottom-row spot, the objectives were drawn below the
  countdown and ran off the screen; they now stack above it.
- On Minecraft 26.3, holding Shift while nudging a message with the arrow keys still moved it one pixel at a
  time. Shift+arrow now moves it ten pixels, as on every other version.

## [0.6.0-beta.1] - 2026-10-30

NeroEvents for Minecraft 1.21.x, next to 26.x. Requires Neroland Core 1.17.0.

### Added

- **Minecraft 1.21.x builds.** NeroEvents now also ships for Minecraft 1.21.1, 1.21.4, 1.21.5, 1.21.8,
  1.21.10 and 1.21.11 on NeoForge, Fabric and Forge, next to the 26.x builds. The 1.21.8 build also runs
  on 1.21.7 and the 1.21.10 build on 1.21.9. The 1.21.x builds need Java 21.
- **Storms with Nerospace.** Solar storms, dust storms, ion squalls and cryo blizzards are now in the
  build and run when Nerospace 2.0.1 or later is installed.
- Open Parties and Claims claims are protected on the 1.21.x builds too.
- On Minecraft 1.21.1 – 1.21.10 storms do not tint the sky and fog (those versions have no hook for it);
  their particles, sounds and effects work as on newer versions.

### Changed

- Now requires Neroland Core 1.17.0 or later.
- The optional NeroEconomy support (market shocks) now needs NeroEconomy 0.5.0-beta.1 or later.
- NeroColonies protection now needs NeroColonies 0.6.1-beta.1 or later, and works on the 1.21.x builds too.
- **NeroEvents now has its own creative tab.** The Event Console, the war beacon and the event blocks and
  salvage items moved out of Neroland Core's tab into a dedicated NeroEvents tab, in the same order. The
  Supply Beacon stays out of every tab (it is a quest reward).

## [0.5.0-beta.2] - 2026-10-19

NeroEvents for single-player worlds. Requires Neroland Core 1.15.0.

### Added

- **Single-player pacing.** In a world that is not open to LAN (one player online), the first event
  comes after about 8 minutes of play (`singlePlayerFirstEventMinutes`), the fresh-world calm lasts 30
  minutes instead of 48 hours (`singlePlayerCalmWindowMinutes`), events are not slowed by the 0–1 player
  band (`singlePlayerIntervalMultiplier`) and per-event cooldowns are halved
  (`singlePlayerCooldownMultiplier`). `singlePlayerPacing=false` restores server pacing. Opening the world
  to LAN with someone joined switches back to server behaviour on the next scheduler pass.
- **Solo raids.** Pirate raids now fire for one player, with waves scaled by the raid's `solo_scale`
  (0.25–1.0, default 0.6). The world boss, alien invasion and major supply drop stay group events.
- **Stand-off from players.** Events never anchor within `anchorMinPlayerDistanceBlocks` (24) of a
  player; the protection rules still apply as before.
- Single-player wording on the Event Console (title, tabs, Mine and Privacy), in reward and privacy
  messages and on the Supply Beacon; voting stays hidden. `/neroevents status` shows the single-player
  pacing and `/neroevents preview` the first-event wait.
- Event state is saved when the world closes, so a quit mid-event resumes on reload.
- Wiki: *Getting started* gains "Playing alone"; single-player notes on Configuration, Consent and
  voting, Pirate raid, World boss, Faction war, Rewards, Protection and fair play, Privacy and Gallery.

### Changed

- Faction wars are skipped in single-player with the reason `single_player`.
- The Supply Beacon's refusal messages no longer mention "the server" (they read correctly in
  single-player), and the console's export reply says to ask the host for the file.

## [0.5.0-beta.1] - 2026-10-18

The first playable NeroEvents: a server-wide event engine with consent voting, protection rules and
kill switches, contribution-weighted rewards with a reward crate, the Event Console and on-screen event
messages, and the first events. Requires Neroland Core 1.15.0.

**In this build:** supply drops, meteor showers and debris crashes run on any server with Neroland Core;
market shocks run with NeroEconomy; NeroColonies colonies and Open Parties and Claims claims are
protected. Storms (Nerospace), raids, invasions and the world boss (NeroCreatures), the storm crop
modifier (NeroAgriculture) and faction wars (NeroFactions) are written and tested but **compiled out**
(`nerospace_compat`, `nerocreatures_compat`, `neroagriculture_compat` and `nerofactions_compat` are
`false` until those mods' releases can be resolved by the build), so they do not appear yet. The
NeroLink companion-app module is not in this build.

### Added

#### Event engine

- **Event engine.** Event definitions are data-pack JSON under `data/<namespace>/neroevents/events/`,
  loaded and re-read on `/reload` on every loader. A bad file is skipped with one warning naming the
  key; an out-of-range optional field falls back to its default with a warning; the server always
  starts. Each event runs through scheduled → announced → (voting) → active → resolved → cleaned up,
  or is skipped / cancelled with a reason, and survives a server restart in the same phase with the
  same timers (participation does not survive; nobody is stored).
- **Scheduler**: a weighted roll every `schedulerIntervalTicks` with population bands, per-event
  cooldowns, a minimum gap between automatic events, a calm window on fresh servers, a cap on events
  at once, one world boss and one invasion at a time (never two bosses in one dimension), and kill
  switches (`destructiveEventsEnabled`, `combatEventsEnabled`, `economyEventsEnabled`,
  `eventsDisabled`). Per-tick cost is measured and shown in `/neroevents status`.
- **Consent modes** `off` (default), `vote` and `admin` (`consentMode`), with vote quorum and
  majority settings. Single-player is always off. Votes are kept in memory only and erased per player.
- **Protection contract**: every event effect asks an ordered list of protection rules and any one
  refusal wins — exclusion zones (config `eventExclusionZones` and `/neroevents zones`), world spawn
  (`protectSpawnRadiusBlocks`), the Nerospace station dimension, and a guard around Neroland security
  and colony blocks (`protectedBlockNamespaces`, loaded chunks only; an unloaded chunk refuses). A
  failing rule refuses and shows in `/neroevents status`.
- **Placement** near where players are, from per-area player counts only (never a position), checked
  against protection before an event is placed.
- `neroevents:debug_marker`, an operator test event that changes nothing and runs the whole lifecycle
  (`/neroevents start neroevents:debug_marker`).
- Engine config keys (scheduler, consent, kill switches, protection, placement) in
  `config/neroevents.properties`; wiki pages *How events work*, *Commands* and *Configuration*.
- An event definition can have its own what-to-do line (`event.<namespace>.<path with dots>.todo`); the
  console and the HUD banner use it before the event type's line.
- Own network channel `neroevents:main` behind a `platform/NetworkPlatform` seam (one implementation
  per loader, registered via `META-INF/services`) and the `network/EventNetwork` payload registry.
  NeroEvents never adds to Neroland Core's network registry.
- `menu/MenuOpener` — the single guarded door for every GUI open (a refused open is logged and
  reported instead of crashing the server thread).
- `data/NeroEventsData` — NeroEvents' composite eraser, registered with Core's shared per-player erasure
  hook early in common init. Every player-keyed store (reward history, crate, opt-outs, exports and
  everything kept in memory) registers here and reads its saved data through Core's `SavedDataRecovery`.

#### Participation, rewards and privacy

- **Participation tracking**, in memory only and per event: damage dealt to an event's creatures
  (projectiles count for their owner), containers/pods opened (once each), objectives captured and waves
  survived (only after helping in another way). Fixed weights per kind (config `contribution*`), a
  credit floor so one stray hit is not participation, and a fade for players who leave the area or log
  off. Real online players only — never proximity, never fake players.
- **Budgeted rewards**: each event's credits, XP, items and (with NeroFactions) reputation are split
  by contribution in whole-number arithmetic (exact and repeatable), with a minimum share for anyone
  who did at least 1 % of the work and optional top-rank bonuses. Every payout is clamped by the event's
  budget, the lines' value and a world-wide daily budget (`rewardBudgetPerDay`, UTC day, in value units);
  a world boss's own drops count against it. Credits are paid through NeroEconomy as the declared
  `event_reward` source (skipped, with one log line per event, without NeroEconomy). Paid once per event
  per player, even across reconnects.
- **Reward crate**: items (and XP for offline players) wait in a per-player crate — never on the
  ground — and are claimed with `/neroevents claim`; 27 stacks at most, unclaimed rewards kept 14 days.
- **Reward history** (`neroevents:rewards`, 7 days) behind `/neroevents rewards`, and an aggregate
  event history (`neroevents:history`, counts and totals only, 200 events) with the daily budget counter.
- **Consent policy**: votes of players who left are dropped at decision time; voting closes early once
  every online player has voted (`voteEarlyCloseEnabled`; the event still starts at the countdown's
  end). A definition with no countdown warns at load and in `/neroevents preview`.
- **Privacy commands** `/neroevents privacy optout | optin | status | export`: opting out keeps you
  paid but stores no reward history under your id; the export writes your own data (and nobody else's)
  to `neroevents/exports/<uuid>.json` for 7 days. Retention keys with a 90-day hard cap
  (`privacyRetentionHardCapDays`), purged at world load and hourly. Every player-keyed store is erased by
  `/neroland data eraseme` and its backup refreshed; erasure forfeits unclaimed crate items.
- **Supply Beacon** (`neroevents:supply_beacon`): the *Supply Run* quest reward now hands over a real
  one-use item (into the inventory only; a full inventory retries at next login). Using it requests a
  supply drop at the holder's position under every event rule and is kept, with a reason, when refused.
- The quest contract now fires: `first_participation` on a player's first credit, `raid_repelled` and
  `boss_contributor` from the resolver, `boss_defeated` (scope = the boss event's id), and
  `supply_claimed` through the supply-drop helper. Ids unchanged.

#### Events

- **Supply drop** (`neroevents:supply_drop`, plus a major variant and the beacon-called drop): a pod
  falls where it can see the sky; the first player to open it claims the drop, later openers still get
  a loot share. The Supply Beacon now calls a real drop. The pod breaks no blocks.
- **Meteor shower** (`neroevents:meteor_shower`, plus a space variant): meteors over an area for a few
  minutes, each digging a small crater with a crater pocket to break for loot and credit. Craters never
  land in protected areas or near block entities (`craterAvoidsBlockEntities`,
  `craterBlockEntityMarginBlocks`); `meteorBlockDamage=false` turns every impact into a soft landing.
- **Debris crash** (`neroevents:debris_crash`): a wreck with salvage crates. A crate cannot be broken
  while it holds loot (an actionbar line says so). Wrecks rust away after `wreckLingerDays` real days
  (`0` = never) and become rubble after twice that; at most `wreckRecordsMax` wrecks are tracked.
- **Storms** (with Nerospace): `neroevents:solar_storm` over any space dimension and
  `neroevents:planetary_storm` (dust storm, ion squall or cryo blizzard by world). Players out in the
  open get the storm's effects (`stormEffectsEnabled`); solar storms and ion squalls drain energy
  storages under open sky, never below a fifth of their capacity (`stormDrain*` keys). Sky tint, fog,
  particles and ambient sound on the client. With NeroAgriculture, crops grow more slowly during a storm.
  One storm per dimension; storms change no blocks and pay nothing.
- **Pirate raid** and **alien invasion** (with NeroCreatures): waves scaled by the number of players
  online; damage dealt and waves survived count as participation. NeroEvents never breaks blocks for a
  raid (`raidBlockDamage` is reserved and stays `false`); the creatures follow the server's normal mob
  rules (`mobGriefing`, claim mob protection).
- **World boss** *The Cinder Tyrant* (with NeroCreatures): damage dealers share the reward; an unfought
  boss escapes.
- **Market shock** (with NeroEconomy): a temporary price move on one good, forecast in chat.
- **Faction war** (with NeroFactions; off in this build, see below): the two factions with the most members online
  (`warMinMembersOnline`) contest a ring of unbreakable war beacons; capturing and holding score points,
  the winning side's fighters gain reputation with their own faction and the losing side's lose some
  (capped by `rewardReputationMaxDeltaPerEvent`). Players in both factions or neither stay neutral. The
  `neroevents:war_resolved` channel fires per faction. The `neroevents:war_beacon` block (in Neroland
  Core's creative tab) is always registered, so worlds keep it with the integration off.
- **Sibling protection**: NeroColonies colonies and Open Parties and Claims claims refuse destructive
  event effects. FTB Chunks and Flan are not integrated (use `eventExclusionZones`).
- Optional sibling integrations are chosen at build time and detected at runtime; each only adds its
  events or protection when the sibling is installed. Operator `/neroevents status` lists them, shows
  when market shocks are paused, and everyone's `/neroevents status` lists active storms.
- Config keys for these events (`supplyBeaconDefinition`, `meteorBlockDamage`, `craterAvoidsBlockEntities`,
  `craterBlockEntityMarginBlocks`, `wreckLingerDays`, `wreckRecordsMax`, the `stormDrain*` keys,
  `stormEffectsEnabled`, `raidBlockDamage`, `warMinMembersOnline`).

#### Event Console, HUD and effects

- **Event Console** (`neroevents:event_console`, in Neroland Core's creative tab): anyone can place and
  use one. "What's happening on this server" in five tabs — **Live** (running events, what to do, time
  left, players taking part), **Soon** (announced events, with big YES / NO buttons and the tally as
  numbers while a vote is open), **Past** (the last events in plain sentences), **Mine** (your reward
  crate with a CLAIM button, and your recent rewards) and **Privacy** (what is kept about you, with
  Export, Opt out / Opt in and Erase, which opens the chat with Core's erase command). Every severity
  has a colour, a symbol and a word; every greyed-out button says why; every action answers in the
  footer. Operators get a cancel cross on each event (asks first). The block's screen takes the colour
  and symbol of the most urgent event. Voting, claiming and the privacy actions go through the same
  code as `/neroevents vote`, `claim` and `privacy`; the console's export answer never shows the file
  name (it carries your id).
- **Event HUD**: a countdown pill while an event is announced or being voted on, a banner when it
  starts, wave and beacon lines during raids, invasions and wars, a world marker toward a public event
  while you are inside its area (never for raid targets), and the storm shelter line and screen-edge
  vignette. **H** hides it until the next change.
- **HUD settings** ("Where event messages appear", from the console's gear, or the mod list's config
  button on NeoForge and Forge): drag each message to one of nine spots, six show/hide switches, a
  0.75× / 1.0× / 1.25× scale and Reset. Saved on your computer only
  (`config/neroevents-hud.properties`); nothing is sent to a server. The *Impact flash* switch turns the
  meteor impact flash off on your screen (the embers and dust still show).
- Two server-to-client packets (the console snapshot and the HUD state) and five client-to-server
  console requests on `neroevents:main`. They carry counts and numbers only — no player names or ids,
  an opaque key instead of the event id, and a location only for events that make theirs public and are
  not raid or invasion targets. Every request is checked on the server against the open console.
- Three server-to-client packets on `neroevents:main`: the storm in a dimension, a player's storm
  exposure, and the meteor impact flash.
- **Effects**: meteors trail smoke and embers (off beyond 96 blocks; with more than 20 meteors in view
  every second one trails at half rate) and debris trails smoke; a meteor impact shows a bright flash,
  a cone of embers and ground dust (no screen shake; a soft landing has no flash); debris kicks up dust
  where it lands; a landing supply pod throws up dust, then sends a gold beacon ring up every second, and
  an open pod gives off reward sparks. Five new particle types (`meteor_smoke`, `meteor_ember`,
  `impact_flash`, `beacon_ring`, `reward_spark`) share one 800-particle cap.
- **Sounds**: an announcement and an event starting play a cue for its severity to everyone online
  (INFO a rising chime pair, REWARD a level-up, HAZARD a beacon drop then a low note, COMBAT a raid horn,
  WAR a low horn with a bell); a vote opening clicks; a falling pod hums until it lands; opening a pod,
  meteors whooshing past (every second in flight), the war beacon ticking while it is contested (higher
  as the capture fills) and its capture all play at their own ranges. Subtitles for every NeroEvents
  sound.
- The NeroEvents logo now shows in the mod list on all three loaders.
- `/nsevgallery capture` warns in chat when other players are in the world, since their names and skins
  can appear in the screenshots; the wiki asks you to check every capture before it is published.

#### Commands

- **Commands** `/neroevents list | status | vote | preview | start | cancel | skip | reweight | zones`
  plus `claim`, `rewards`, `privacy` and `budget` (see the wiki's Commands page).
- `/neroevents budget` (operators); `/neroevents preview` shows the reward budget and value; operator
  `/neroevents status` shows today's remaining budget and store sizes.
- `/neroevents gallery` and `/neroevents gallery clear` (operators, creative mode, for a test world): every
  block, both console states, empty pods, a war beacon and hanging meteors and debris laid out for
  screenshots. The client-only `/nsevgallery capture [time]` re-shoots it into `screenshots/neroevents/`
  with the HUD hidden; `/nsevrender` reports the payload renderers' draw counts, their time and the frame
  time.
- **Gallery showcase: every event in action.** `/neroevents gallery` now also builds one station per event
  type north of the exhibits: a pod landing every 20 s, a meteor striking a real (loot-free) crater every
  5 s, debris crashing onto a wreck, a wreck yard with all four layouts and both decay stages, three war
  beacons with one being captured and recaptured, a labelled raid/invasion bay and boss arena (no creature
  is spawned, so nothing there drops loot or ends a fight), four storm posts with a storm preview on your
  screen, and a market board. Stations whose real event needs another mod say so on their label. A **demo
  HUD and Event Console** cycle through every severity for the operator who built it only; it is held in
  memory only, never saved or logged, and steps aside the moment a real event is announced or running.
  Nothing in the gallery pays, credits, records, opens a gate or calls another mod, and the whole footprint
  is checked against the protection rules before anything is built (a refusal names the rule). Building a
  gallery anywhere ends your own earlier demo. New forms: `gallery exhibits`, `gallery events`,
  `gallery stress` (the renderer-budget scene: 40 more meteors, 10 pods and an ion storm preview),
  `gallery storm <storm>` and `gallery cue <station>`. `/nsevgallery capture` now shoots every station,
  every storm preview, every demo HUD scene and every console tab; `/nsevgallery capture stress` shoots the
  budget scene and saves the `/nsevrender` numbers to `screenshots/neroevents/stress_budget.txt`. **Use a
  test world**, and check every capture for other players' names before you publish it. See the wiki's
  Gallery page.

#### Companion app

- `pushNotificationsEnabled` kill switch (default `true`): `false` sends no companion-app notification or
  stored alert about events to anyone. It has no effect in this build, which has no NeroLink module.

#### Documentation and tests

- `EVENT-DEFINITIONS.md` — the event definition JSON schema (every field, default and validation rule)
  with one complete example per payload type, so server owners can write events without code.
- `USING-CORE.md` (every Neroland Core API used) and `USING-NEROLINK.md` (the planned companion-app
  contract, marked as not yet implemented).
- Wiki: *Getting started*, *The Event Console*, *HUD settings*, *How events work*, one page per event
  type, *Consent and voting*, *Rewards*, *Protection and fair play*, *Writing your own events*,
  *NeroLink app and notifications*, *Commands*, *Configuration* and *Privacy*.
- `PRIVACY.md` describes every store, its retention, the opt-out, the export and erasure.
- Plain-JVM JUnit 5 tests (`common/src/test/java`, run by every NeoForge cell build) for the engine
  (definitions, conditions, bands, weighted selection, caps, lifecycle, anchors, protection, resumable
  records, the public event view, signals, command syntax and the wiki's Commands page), participation
  and rewards (contribution table, split, valuation, daily budget, resolver, ledger, crate, history,
  vote policy), privacy (opt-out, retention, export, erasure conformance through Core's harness, a
  log-line guard), every event (supply drop, craters, meteor shower, wreck layouts, placement and decay,
  storm variants, exposure and drain, waves, the boss, raid targets, market shock, war sides, scoring and
  the war payload), the protection sources, the event pool under each combination of installed
  siblings, the quest contract, the Supply Beacon, the console and HUD layouts, severity colours and
  contrast (WCAG AA), packet data minimisation and round trips, and telemetry scrubbing.

### Changed

- The NeroQuests contract now fires: `first_participation` on a player's first credit, `supply_claimed`
  through the supply drop, `raid_repelled` and `boss_contributor` from the resolver, `event_resolved` and
  `boss_defeated` (scope = the boss event's id). Ids unchanged. The *Supply Run* reward hands over the
  real Supply Beacon item.
- `economy/EventEconomy` is now `economy/EventsEconomy` and gains a UUID payout for offline participants.
- Common init follows the numbered Neroland order (seams, config, telemetry, reserved registries,
  erasure, compat, network, quest hooks, reserved companion module).
- Optional NeroEconomy floor raised to **0.4.0-beta.1** (the version compiled against) in every loader
  manifest; the runtime API-version check is gone (the manifest floor guarantees the API, and a link
  failure still leaves paid events and credit rewards off).
- Each jar now declares only its own Minecraft line (for example `[26.2,26.3)` on NeoForge/Forge,
  `>=26.2 <26.3` on Fabric), the same per-cell cap as Neroland Core, so a jar can no longer load on a
  newer Minecraft it was not built for.
- Error reports now replace anything shaped like a UUID in messages and breadcrumbs with `<uuid>`.
- CI: a guard (every push to `main` and every pull request) fails if `wiki/` or any tracked file
  references private planning material, case-insensitively; the wiki sync runs only after it passes.
  Dependabot targets `main`; workflow action pins match Neroland Core's, and the build workflow's header
  lists the current loader pins.
- `.gitignore` now ignores run logs and crash reports inside the per-version nodes.
- The Supply Beacon's tooltip, its announcement and the wiki now say plainly that a called drop lands
  where you stand and that everyone online is told its direction and rough distance; `PRIVACY.md`
  lists it as the one location disclosure a player chooses.
- Meteor `ore_blocks` entries that are not plain solid blocks (fluids, block entities, see-through
  blocks) are now warned and ignored; a crater lays meteor ore instead.
- A meteor's protection pre-check now reaches one block higher above the impact, so blocks attached
  beside the crater rim are covered too.
- Wiki and docs no longer say raid creatures "never break blocks": NeroEvents never breaks blocks for
  a raid, and the creatures follow the server's normal mob rules (`mobGriefing`, claim mob protection).
- CI: the private-reference guard also matches citations of the release checklist document, and two
  Modrinth workflow comments no longer cite it.

### Fixed

- Event Console: a client flooding requests faster than the console's rate limit is now answered
  "too fast" at most once per interval instead of with a full snapshot per packet.
- **Breaking the Event Console now drops it.** It had no loot table, so it vanished when mined; it now
  drops itself (unless destroyed by an explosion) and mines at pickaxe speed.

- **Block and loot drops work as intended on Minecraft 26.3** (NeoForge, Fabric and Forge). Minecraft
  26.3 changed the loot-table file format and silently ignores the old one, so conditions and drop
  modifiers (explosion survival, door/slab block-state checks, drop counts, random chances) were skipped.
  The 26.3 builds now ship every loot table in the new format. 26.1.2 and 26.2 were not affected.
- Telemetry: handled-error reports now use Sentry's `captureException(Throwable, ScopeCallback)`, so
  their tags and per-source/operation fingerprint actually reach the event (tags set inside `withScope`
  were dropped). Scrubbing now also removes this machine's home directory and account name, and scrubs
  stack-frame file names.
- PRIVACY.md now discloses breadcrumbs, the per-launch session id and sampled timing data, and says the
  opt-out takes effect on restart.

### Not in this release

These were considered for 0.5.0 and left out on purpose:

- **Event chains and storylines** (one event leading to the next), **dynamic difficulty**, **real-calendar
  seasonal events**, **player-summoned events** other than the Supply Beacon's supply drop, and a
  **spectator map** of events.
- **The NeroLink companion-app module and push notifications.** No section, action or notification is
  sent to the app; `pushNotificationsEnabled` exists but has nothing to switch yet. The planned contract
  is in `USING-NEROLINK.md`.
- **Raid targeting of colonies, stations and installations.** Raids and invasions target populated
  areas only.
- **FTB Chunks and Flan** claim protection (use `eventExclusionZones`). NeroSecurity has no public
  area query yet, so its installations are protected only by the block-namespace guard
  (`protectedBlockNamespaces`).
- **Storms, raids, invasions, the world boss and the storm crop modifier** are off by default in this
  build until the Nerospace, NeroCreatures and NeroAgriculture artifacts can be resolved by the build
  (their `*_compat` flags).
- **Faction wars** ship behind `nerofactions_compat=false` until NeroFactions is published. The
  `neroevents:war_beacon` block is always registered, so worlds keep it either way.
- **Entry fees**: `EventsEconomy.chargeEntry` exists, but no shipped event charges one.

### Known limitations and placeholders

- Wrecks are built from layer tables in data (`data/neroevents/neroevents/wrecks/`), not structure files.
- The market-shock forecast names the good in a follow-up chat line, not in the announcement itself. A
  shock the market never confirms ends as a failure; after two in a row, market shocks pause until the
  server restarts.
- The faction-war score is an objective line on the HUD and console ("Red 34 · Blue 21"), not a chat
  message; a war beacon shows capture progress with its ground ring, not a percentage. A war beacon
  placed from the creative tab has no war and cannot be broken (remove it with `/setblock`).
- The ion squall's dry lightning is the vanilla sky flash. Storm drain affects energy storages only.
  Storm state is re-sent to everyone in the dimension every 10 seconds, so a player who joins mid-storm
  sees it within 10 seconds. If the sky/fog hook is missing on a Minecraft version, storms simply do not
  tint the sky (particles and sound still play).
- Cryo blizzards only chill at weak and moderate strength; only a full-strength blizzard deals frost
  damage (not to players wearing leather).
- A full salvage crate cannot be broken in survival. A reward stack's value is its count times
  `rewardItemDefaultValue` unless the definition gives one; a loot table's rolls repeat the whole table
  before the value cap applies.
- Participation is never saved: a restart during an event loses everyone's progress toward its
  rewards, and an event that was paying out when the server stopped finishes without rewards. Opted-out
  players' temporary crate is cleared on restart.
- After a hard crash, the day's reward spend may be under-counted by the last unsaved events (nobody is
  paid twice).
- Colony protection refuses when a dimension cannot be checked; an unloaded chunk in the way of a
  destructive effect refuses it.
- Fabric has no mod-list config button for the HUD settings (no Mod Menu dependency): use the console's
  gear.
- The console's **Erase** opens the chat with `/neroland data eraseme` typed in; Neroland Core performs
  and confirms the erasure.
- `/nsevgallery capture` cannot hide other players: check every capture for other players' names before
  publishing it.
- `raidBlockDamage` and the raid payload's `block_damage` are reserved: NeroEvents never breaks blocks for a
  raid. Spawned creatures are ordinary mobs and follow `mobGriefing` and your claim mod's mob protection.

## [0.4.0-alpha.1] - 2026-10-11

NeroQuests quest pack and the progression seams it reads. Requires Neroland Core 1.15.0. Still no
blocks, items or events: the chapter's quests become completable as event content lands.

### Added

- **NeroQuests quest pack** — chapter `neroevents:event_log` "Event Log", 7 quests (4 personal, 3 server
  "world log") — that appears in the quest book when NeroQuests is installed; inert otherwise, no
  dependency in any form. Nothing opens its gates or fires its channels yet, so every quest stays open
  until the event scheduler, participation tracking and supply drops ship. `supply_run` reads the
  `supply_claimed` record for now and moves to `collect_item` once a drop item exists.
- **Record gates** (player scope, no `requires`, never checked for access):
  `neroevents:first_participation`, `supply_claimed`, `raid_repelled`, `boss_contributor`, and the hook
  gate `neroevents:hook/supply_beacon`.
- `progression/EventMilestones` — one `record...(server, uuid)` per gate (offline-capable) and one
  `fire...()` per world channel: `neroevents:event_resolved` (scope = event type id, value = world
  resolved count, threshold = rung) and `neroevents:boss_defeated` (scope = boss event type id, falling).
  Scopes are event types, never participants, positions or regions. The future resolve step calls these.
- `progression/QuestHooks` — listens on Core's progression events for `hook/supply_beacon`, wired once
  from common init with login delivery from the server tick on every loader. The Supply Beacon item does
  not exist yet, so the current effect is a chat notice (`message.neroevents.supply_beacon_pending`,
  once per login) and the gate is left open as a pending claim; `setSupplyBeaconDelivery` installs the
  real hand-over later, which closes the gate to re-arm it.
- Wiki page *NeroQuests integration*.

### Changed

- Neroland Core floor raised to **1.15.0** (offline-capable `ProgressionGates.open/close/isOpen` and
  sourced `ThresholdEvents.fire`). `MarketShockRequests` now fires with `neroevents` as its source.
- Privacy: the new record gates are player-scope rows in Core's progression store (covered by Core's
  PRIVACY.md and its shared erasure hook). `QuestHooks` keeps two process-local UUID sets for login
  detection and the once-per-login notice; nothing is logged or broadcast.

## [0.3.0-alpha.1] - 2026-10-11

Optional NeroEconomy seams. No blocks, items or recipes yet.

### Added

- **NeroEconomy seams** (NeroEconomy stays optional; NeroEvents builds, loads and runs without it):
  - `economy/MarketShockRequests` asks NeroEconomy for a temporary price multiplier on an item or tag
    through Neroland Core's threshold channel `neroevents:market_shock_request`, validating the request
    first. Needs only Core.
  - `economy/EconomySignals` hears NeroEconomy's world signals (sector index, market shocks, Reserve,
    House stock) and hands them to hooks the event system can register. Needs only Core; does nothing
    until a hook exists.
  - `economy/EventEconomy` charges event entry fees (`event_entry`) and pays budgeted event rewards
    (`event_reward`), returning an outcome with a player-facing message.
- Wiki page *NeroEconomy integration*.

### Changed

- NeroEconomy is declared as an optional dependency on every loader (Fabric `suggests`, NeoForge
  `optional`, Forge `mandatory = false`, floor `0.3.0-beta.1`) and compiled `compileOnly`.
- Neroland Core (floor 1.13.0) is now a required dependency, and NeroEvents ships anonymous, opt-out
  crash reporting (see PRIVACY.md).

## [0.2.0-alpha.1] - 2026-09-24

EMI compatibility. No gameplay, id, tag or config change.

### Added

- **EMI support.** NeroEvents adds no recipes of its own, so nothing needed a plugin. The build now
  compiles against the community EMI Unofficial Port (Unstable), the only EMI build for Minecraft 26.x,
  and dev clients load it with `-PwithEmi` (default runs stay JEI-only). EMI stays optional.

## [0.1.0-alpha.1] - 2026-09-20

Minecraft **26.3** support. No gameplay, id, tag or config change.

### Added

- **Minecraft 26.3** as a new Stonecutter node on every loader — NeoForge `26.3.0.7-beta`,
  Forge `26.3-66.0.2` and Fabric (fabric-api `0.161.0+26.3`, NeoForm `26.3-1`) — built alongside
  26.1.2 and 26.2, so every release now ships **nine** loader × version jars.

### Changed

- VS Code run/debug configurations (`.vscode/launch.json`, `.vscode/tasks.json`) gain the three
  26.3 cells; the "Build all" task now builds all nine.
- CI (`multiloader.yml`, `publish.yml`) builds, attaches and publishes the 26.3 jars.
- JEI pins moved to the newest published builds on each Minecraft version: `29.40.0.101` (26.1.2), `30.35.0.223` (26.2) and `31.3.0.18` (26.3). Compile-time API only — JEI remains a soft dependency and the shipped jar gains no hard requirement.

### 26.3 port notes

- Build: the shared `common/` Java source is now preprocessed by Stonecutter for every non-active node (`stonecutterProcessCommon`), so common code can carry `//? if >=26.3 {` blocks, and `common/src/main/resources-<mc>` overlay folders are merged over the shared resources for matching nodes (`mergeCommonResources`). The active node still compiles the raw `common/` folder.
- Build plugins aligned with Neroland Core: ModDevGradle `2.0.147` (the older 2.0.141 cannot set up NeoForge 26.3), ForgeGradle `7.0.40`, Stonecutter `0.9.8`.
