# Colony Watch Post

The **Watch Post** is a building for [NeroColonies](https://www.curseforge.com/minecraft/mc-mods/nerocolonies). Its
Lookout keeps an eye on the server's events and warns the colony. It needs NeroColonies 1.15.0 or later. Without
NeroColonies nothing changes: the building is only data, and NeroEvents gets no new block or item from it.

![The three levels of the Watch Post](https://raw.githubusercontent.com/Neroland/neroevents/main/art/colony/neroevents_watch_post.png)

## The building

| Level | Size (W x D x H) | Colony stage | What is new |
| --- | --- | --- | --- |
| Watch Post I | 9 x 9 x 18 | Settled | A lookout tower over an ops room with an [Event Console](Console.md), a planning table and a Distress Beacon |
| Watch Post II | 15 x 13 x 22 | Growing | A taller tower, a crew wing and a listening dish |
| Watch Post III | 21 x 17 x 29 | Thriving | The tallest tower with a second gallery, a great dish on its own mast and a wall of meteor slag |

![Inside the Watch Post](https://raw.githubusercontent.com/Neroland/neroevents/main/art/colony/neroevents_watch_post_inside.png)

The colony builds it when everything on the bill is in storage. What events leave behind goes into it:

- **Meteor Slag** and **Cooled Crust** from the craters of a [meteor shower](Event-Meteor-Shower.md);
- **Wreck Plating**, **Scorched Panels** and **Bent Struts** from a [debris crash](Event-Debris-Crash.md). Mine them
  before the wreck crumbles;
- an **Event Console** and a **Distress Beacon**, which you craft, and metal and glass from Neroland Core.

A colony can have one Watch Post.

## The watch

While the post stands, the members of the colony who are online hear a bell and get a message about every public event in
the colony's world, once for each event: as soon as it is announced, or when it begins if nobody announced it. The message
names the event, says how many minutes are left and gives a word of advice. It never names a player or a place. Look at the
console for the rest.

The owner can switch the job off with `/nerocolonies jobs switch watch off`.

## Good to know

- The console in the ops room is an ordinary one. Anybody who may use blocks in the colony can vote and claim rewards
  there.
- The Distress Beacon in the ops room is a decoration, like any beacon you set down yourself. It calls nobody.
- The post brings no events and keeps none away. Colony land is protected as before, see [Protection and fair
  play](Protection-and-Fair-Play.md).
- NeroEvents stores nothing for the building.

## For pack makers

The files are in `data/neroevents/nerocolonies/blueprints/` and `data/neroevents/nerocolonies/duties/watch_post.json`.
A data pack can replace any of them.
