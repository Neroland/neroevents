# NeroEvents

**A meteor streaks over your base, a crater opens on the horizon, and everyone online starts running. NeroEvents is a Minecraft server events mod that gives your world shared moments, with loot for everyone who joins in.**

![A burning meteor about to strike, with a fresh crater on the ground](https://raw.githubusercontent.com/Neroland/neroevents/main/art/gallery/neroevents_gallery_04_meteor_strike.png)

Events arrive on their own, with a countdown so you can get ready. There is nothing to set up. Busy servers see more of them, brand new servers get a calm start, and solo worlds have their own pace.

## Why you'll want it

- ☄️ **Meteor showers worth chasing.** Craters stay behind with rare ore and a hot pocket of loot in the middle.
- 📖 **Events that tell a story.** In Wreckfall a wreck comes down, scavengers follow it, and a beacon inside calls for help. Hold it and a rescue pod lands right there. Lose it and they strip the wreck. It works alone or with the whole server.
- 📦 **Supply drops.** A pod drifts down under its canopy. The first player to open it claims the drop, and everyone who opens it shares the rewards.
- 🛰️ **Wrecks to salvage.** Space debris crashes down and leaves crates full of materials.
- 🏆 **Fair rewards.** You are paid for what you do, not for standing nearby, and late helpers still get a share. Items wait safely in your reward crate.
- 🏠 **Your base stays safe.** Craters keep away from chests, machines and world spawn, and from areas the server has marked off. Block damage can be switched off.
- 🗳️ **Players can have a say.** Turn on voting and the server decides whether an event goes ahead.
- 🔧 **A beacon worth defending.** A ring shows its health. Fight off the crews and mend it with a Field Repair Kit.
- 🧭 **Always know what is going on.** A small countdown and banner show what is coming. Hide them with H.

![Supply pods that have landed, with their beacons lit](https://raw.githubusercontent.com/Neroland/neroevents/main/art/gallery/neroevents_gallery_02_supply_pods.png)

![Three scavengers beside a wreck: a Scout, a Cutter and a Hauler](https://raw.githubusercontent.com/Neroland/neroevents/main/art/gallery/neroevents_gallery_11_scavengers.png)

## Your first hour

1. Just play. In a solo world the first supply drop is planned about 8 minutes in and lands about 5 minutes later. Operators can call one with `/neroevents start neroevents:core/supply_drop`.
2. Follow the direction in the message, find the pod and open it.
3. Type `/neroevents claim` to collect what you earned.
4. Visit craters and wrecks for Salvage Plating, Salvage Conduits and meteor materials.
5. Craft an Event Console from them with a glass pane and redstone. It shows live and upcoming events, stories, votes and your rewards.
6. Ready for a fight? Operators can start the whole story with `/neroevents chain start neroevents:core/wreckfall`.

## Even better together

All optional. Supply drops, meteor showers, wrecks and the Wreckfall story work without them.

- [Nerospace](https://www.curseforge.com/minecraft/mc-mods/nerospace): solar storms in space, dust storms on Greenxertz, ion squalls on Cindara and blizzards on Glacira.
- [NeroCreatures](https://www.curseforge.com/minecraft/mc-mods/nerocreatures): pirate raids, alien invasions and a world boss.
- [NeroFactions](https://www.curseforge.com/minecraft/mc-mods/nerofactions): faction wars over a ring of beacons.
- [NeroEconomy](https://www.curseforge.com/minecraft/mc-mods/neroeconomy): events pay credits, and market shocks move prices for a while.
- [NeroColonies](https://www.curseforge.com/minecraft/mc-mods/nerocolonies): colony land is protected from craters and wrecks. Colonies can also build a Watch Post that tells everybody when an event is coming.
- [NeroQuests](https://www.curseforge.com/minecraft/mc-mods/neroquests): the Event Log chapter, with a Supply Beacon that lets you call your own drop.

## Good to know

- **Minecraft versions:** 1.20 to 26.4.1. NeoForge from 1.20.2, Forge on every version except 1.20.5, and Fabric on all of them.
- **Required:** [Neroland Core](https://www.curseforge.com/minecraft/mc-mods/neroland-core). On Fabric you also need [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api).
- **Servers:** install it on the server and on every client. Every event can be tuned or turned off in `config/neroevents.properties`.
- **Showcase:** operators in creative can see it all with `/neroevents gallery`. Use a test world.
- **Pack makers:** you can add your own events and stories with a data pack.
- **Modpacks:** yes, on any platform, no need to ask. Use the official files and credit *NeroEvents by Neroland* with links to this page and the [GitHub repository](https://github.com/Neroland/neroevents).

## Links

- [Mod page](https://nerolandmc.net/mods/neroevents/)
- [Wiki](https://github.com/Neroland/neroevents/wiki)
- [Discord](https://discord.gg/ArPXvYUzJG) for help, chat and sneak peeks
- [Issues](https://github.com/Neroland/neroevents/issues) and [changelog](https://github.com/Neroland/neroevents/blob/main/CHANGELOG.md)
- [NeroLink companion app](https://nerolandmc.net/nerolink/): see what is live and coming up, set reminders, and claim rewards while you are in the game.

**Privacy:** if NeroEvents itself causes an error, it sends an anonymous crash report to servers in the EU. It holds the error, the mod, loader, game, Java and system versions, and your list of installed mods, never your name, player ID or world data. Reports are on by default. Turn them off with `telemetryEnabled=false` in `config/neroevents.properties`, then restart. The world save keeps your recent reward history (7 days) and unclaimed rewards (14 days) under your player ID, never your name. Use `/neroevents privacy export` or `/neroevents privacy optout`, or erase it all with `/neroland data eraseme`. Full details: [PRIVACY.md](https://github.com/Neroland/neroevents/blob/main/PRIVACY.md).

---

*Created by Neroland. The project logo was made with the help of AI image tools; in-game art is generated by the project's own tooling and refined by hand.*
