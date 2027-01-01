#!/usr/bin/env python3
"""Generate NeroEvents' colony building for NeroColonies: the Watch Post (a mod building).

Run from the repository root:

    python3 tools/gen_colony_blueprints.py           # write the JSON, then check it
    python3 tools/gen_colony_blueprints.py --check   # check the shipped JSON only (fails on drift)

NeroColonies builds blueprints another mod ships under ``data/<modid>/nerocolonies/blueprints/``. NeroEvents ships one
chain there, levels I to III, with a duty file (NeroColonies 1.15.0 and later: a Lookout tells the colony's people when a
server event is coming or begins, and rings the bell). All of it is data: NeroEvents never depends on NeroColonies.

- Level I: 9 x 9, a lookout tower trimmed with salvaged plating over a small ops room with an Event Console.
- Level II: 15 x 13, a taller tower, a crew wing behind it and a listening dish on the wing's roof.
- Level III: 21 x 17, the tallest tower with a second gallery, a great dish on its own mast and a wall of slag.

Never placed: a War Beacon, a salvage crate, a crater pocket, or a beacon that is running. The Distress Beacon in the ops
room is a decoration, like any beacon set down by hand.

The rules checked (``check``): only ``neroevents:`` blocks from the safe list, Neroland Core's plain cubes, NeroColonies'
planning table and air; every property and value one the block has; NeroColonies' size limits; a full floor; a south
entrance; every floor cell reachable on foot; block light of at least 1 on every roofed standing cell; no floating block;
upgrades never shrink, keep every fitting in its place and have a rising bill; and display names in ``en_us``.

Coordinates are plot cells: x runs west -> east, z runs north -> south, y up. The FRONT is the +Z (south) side, where the
entrance is. Layer 0 is the floor. The plot of the chain is its top level's footprint; a lower level stands centred on X
and flush with the plot's south edge, as NeroColonies places an upgrade. Standard library only.
"""
import json
import math
import os
import sys
from collections import deque

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "common", "src", "main", "resources")

OWN = "neroevents"
MOD = "NeroEvents"
BUILDING = "watch_post"
DATA = os.path.join(RES, "data", OWN, "nerocolonies")
OUT_DIR = os.path.join(DATA, "blueprints")
LANG = os.path.join(RES, "assets", OWN, "lang", "en_us.json")
BLOCKSTATES = os.path.join(RES, "assets", OWN, "blockstates")
ITEMS = os.path.join(RES, "assets", OWN, "items")

AIR = "minecraft:air"
MAX_W, MAX_H = 32, 40          # NeroColonies' default maxBlueprintFootprint / maxBlueprintHeight
CLEAR_UP_TO = 3                # unset cells up to this layer are air (clears the level below on upgrade)
LEVELS = (1, 2, 3)
MAX_MORALE_BONUS = 10          # NeroColonies' MoraleBonusRules.MAX_BONUS


def ns(s):
    return OWN + ":" + s


def core(s):
    return "nerolandcore:" + s


def colony(s):
    return "nerocolonies:" + s


def rng(a, b):
    return range(min(a, b), max(a, b) + 1)


def block_id(state):
    return state.split("[")[0]


def props_of(state):
    if "[" not in state:
        return {}
    inner = state[state.index("[") + 1:-1]
    return dict(kv.split("=", 1) for kv in inner.split(",") if kv)


def bid_of(level):
    return "%s_%d" % (BUILDING, level)


SIDES = ("north", "east", "south", "west")
# Neroland Core's plain full cubes: no block entity, nothing that moves, spreads or ticks.
ALLOY = core("nero_alloy_block")
STARSTEEL = core("starsteel_block")
FERRO = core("ferronickel_block")
IRIDIUM = core("iridium_block")
GLASS = core("plasma_glass_block")      # a steady block light of 4
CRYSTAL = core("void_crystal_block")    # a steady block light of 6
CORE_BLOCKS = {"nero_alloy_block", "starsteel_block", "plasma_glass_block", "void_crystal_block", "ferronickel_block",
               "iridium_block"}

# --------------------------------------------------------------------------- blocks

HULL = ns("hull_plating")
SCORCHED = ns("scorched_panel")
SLAG = ns("meteor_slag")
CRUST = ns("cooled_crust")
STRUT = ns("bent_strut")
CONSOLE = ns("event_console")
BEACON = ns("distress_beacon")
TABLE = colony("planning_table")
FIXTURES = {CONSOLE, BEACON, TABLE}

LIGHTS = {CRYSTAL: 6, GLASS: 4, CONSOLE: 3}
# Floors a light may be set into, and the light itself.
FLOORS = (STARSTEEL, FERRO)
FLOOR_LIGHT = GLASS

# Every NeroEvents or NeroColonies block the building may place, with the properties it may set and their values.
SAFE = {
    HULL: {}, SCORCHED: {}, SLAG: {}, CRUST: {}, TABLE: {},
    STRUT: {"facing": SIDES},
    CONSOLE: {"active": ("false",), "facing": SIDES},
    BEACON: {"active": ("false",), "damage": ("0",)},
}

# --------------------------------------------------------------------------- the chain

CX, CZ = 10, 12                # the tower's middle
# Each level's footprint in plot cells: (x0, z0, x1, z1). Centred on X, flush with the south edge.
FOOTPRINTS = {1: (6, 8, 14, 16), 2: (3, 4, 17, 16), 3: (0, 0, 20, 16)}
HEIGHT = {1: 18, 2: 22, 3: 29}
CABIN = {1: 9, 2: 13, 3: 20}   # the floor of the lookout cabin

NAMES = {1: "Watch Post I", 2: "Watch Post II", 3: "Watch Post III"}
STAGE = {1: "settled", 2: "growing", 3: "thriving"}
CATEGORY = "defence"
PRIORITY = 70
ROLES = ()
CAPACITY = {"housing": 0, "storage": 0, "jobs": 0}
MORALE_BONUS = {}
DUTY = {"kind": "watch"}
EXTRA_FILES = {}


class B:
    """A voxel grid of one level, set in plot coordinates. Unset cells at or below CLEAR_UP_TO are air."""

    def __init__(self, level):
        self.level = level
        self.x0, self.z0, self.x1, self.z1 = FOOTPRINTS[level]
        self.w = self.x1 - self.x0 + 1
        self.d = self.z1 - self.z0 + 1
        self.h = HEIGHT[level]
        self.c = {}

    def set(self, px, y, pz, s):
        x, z = px - self.x0, pz - self.z0
        if not (0 <= x < self.w and 0 <= z < self.d and 0 <= y < self.h):
            raise SystemExit("%s: plot cell (%d,%d,%d) outside %dx%dx%d"
                             % (bid_of(self.level), px, y, pz, self.w, self.h, self.d))
        self.c[(x, y, z)] = s

    def get(self, px, y, pz):
        return self.c.get((px - self.x0, y, pz - self.z0), AIR)

    def box(self, x0, x1, y0, y1, z0, z1, s):
        """Fills a box; ``s`` is a state, or a function of (x, y, z) that may answer None to leave the cell."""
        for x in rng(x0, x1):
            for y in rng(y0, y1):
                for z in rng(z0, z1):
                    v = s(x, y, z) if callable(s) else s
                    if v is not None:
                        self.set(x, y, z, v)

    def walls(self, x0, x1, y0, y1, z0, z1, s):
        """The four walls of a room, in the same terms as :meth:`box`."""
        def edge(x, y, z):
            if x in (x0, x1) or z in (z0, z1):
                return s(x, y, z) if callable(s) else s
            return None
        self.box(x0, x1, y0, y1, z0, z1, edge)


def strut(side):
    return "%s[facing=%s]" % (STRUT, side)


def deck(b, y, r, s):
    """A flat slab round the tower's middle with its corners cut."""
    b.box(CX - r, CX + r, y, y, CZ - r, CZ + r,
          lambda x, yy, z: s if abs(x - CX) + abs(z - CZ) < 2 * r or r < 3 else None)


def cabin(b, y, roof):
    """A lookout cabin: a deck, a ring of glass between plated posts, and with ``roof`` a wide hat of meteor stone."""
    deck(b, y, 3, STARSTEEL)
    for x in rng(CX - 3, CX + 3):
        for z in rng(CZ - 3, CZ + 3):
            dx, dz = abs(x - CX), abs(z - CZ)
            if max(dx, dz) != 3 or dx + dz == 6:
                continue
            post = dx + dz == 5
            for up in (1, 2):
                b.set(x, y + up, z, HULL if post else GLASS)
    if roof:
        b.box(CX, CX, y + 1, y + 2, CZ, CZ, CRYSTAL)
        deck(b, y + 3, 4, SLAG)
        deck(b, y + 4, 2, SLAG)
        b.box(CX, CX, y + 5, y + 7, CZ, CZ, STARSTEEL)
        b.set(CX, y + 8, CZ, CRYSTAL)
    else:
        deck(b, y + 3, 3, ALLOY)


def tower(b, top):
    """The tower: an ops room at the foot, a slim shaft with a light strip up each side and a buttress at each corner."""
    b.walls(7, 13, 1, 3, 9, 15, lambda x, y, z: ALLOY if x in (7, 13) and z in (9, 15) else SLAG if y == 1 else
            GLASS if y == 2 and (x in (9, 11) and z == 15 or z in (11, 13) and x != CX) else HULL if y == 3 else FERRO)
    deck(b, 4, 3, ALLOY)
    for x in (7, 13):
        for z in (9, 15):
            b.set(x, 4, z, ALLOY)
    b.box(CX, CX, 1, 2, 15, 15, AIR)
    b.set(CX, 3, 15, CRYSTAL)
    for y in rng(5, top - 1):
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                side = abs(dx) + abs(dz) == 1
                b.set(CX + dx, y, CZ + dz, CRYSTAL if side and y == 5 else GLASS if side and y % 4 != 0 else
                      ALLOY if side else STARSTEEL)
        for dx in (-2, 2):
            for dz in (-2, 2):
                b.set(CX + dx, y, CZ + dz, FERRO)
        if y % 4 == 0:                                     # a collar ties the buttresses to the shaft
            b.walls(CX - 2, CX + 2, y, y, CZ - 2, CZ + 2, ALLOY)
    cabin(b, top, True)


def ops_room(b):
    """The fittings, which keep their place in every level."""
    b.set(CX, 1, 10, CONSOLE + "[active=false,facing=south]")
    b.set(8, 1, 10, BEACON + "[active=false,damage=0]")
    b.set(12, 1, 12, TABLE)


def wing(b):
    """The crew wing behind the tower, with a flat plated roof and struts holding up its corners."""
    b.walls(4, 16, 1, 3, 4, 9, lambda x, y, z: None if z == 9 and 7 <= x <= 13 else ALLOY if x in (4, 16) and z in (4, 9)
            else SLAG if y == 1 else GLASS if y == 2 and (x + z) % 2 == 0 and 4 < z < 9 or
            y == 2 and z == 4 and x % 3 == 1 else HULL if y == 3 else FERRO)
    b.box(4, 16, 4, 4, 4, 8, lambda x, y, z: ALLOY if x in (4, 16) or z == 4 else STARSTEEL)
    for x in (4, 5, 6, 14, 15, 16):
        b.set(x, 4, 9, ALLOY)
    for x in (7, 13):                                      # skylights
        b.set(x, 4, 8, GLASS)
    b.box(CX, CX, 1, 2, 9, 9, AIR)                         # the way through; the console stands one step south of it
    b.box(9, 9, 1, 2, 9, 9, AIR)
    for x in (6, 14):                                      # bunks
        b.box(x, x, 1, 1, 5, 6, IRIDIUM)


def dish(b, x, y, z, r):
    """A dish that looks south: a shallow bowl of bright metal with a crystal at its focus."""
    for dx in rng(-r, r):
        for dy in rng(-r, r):
            far = math.hypot(dx, dy)
            if far > r + 0.4:
                continue
            b.set(x + dx, y + dy, z + (0 if far < r * 0.55 else 1), IRIDIUM if far > r - 0.6 else STARSTEEL)
    b.set(x, y, z + 1, FERRO)
    b.set(x, y, z + 2, CRYSTAL)


def design(level):
    """One level of the post, in plot coordinates."""
    b = B(level)
    x0, z0, x1, z1 = FOOTPRINTS[level]
    for x in rng(x0, x1):
        for z in rng(z0, z1):
            room = 8 <= x <= 12 and 10 <= z <= 14 or level > 1 and 5 <= x <= 15 and 5 <= z <= 9
            path = abs(x - CX) <= 1 and z >= 15
            b.set(x, 0, z, STARSTEEL if room else SCORCHED if path else FERRO if (x * 7 + z * 3) % 5 > 1 else SLAG)
    if level == 1:                                         # lamps in the ground under the cabin's wide hat
        for x in (x0, x1):
            for z in (z0, z1):
                b.set(x, 0, z, CRYSTAL)
    else:
        wing(b)
    tower(b, CABIN[level])
    ops_room(b)
    if level > 1:
        b.box(9, 10, 1, 2, 9, 9, AIR)
    if level > 1:
        b.box(15, 15, 5, 7, 6, 6, lambda x, y, z: CRYSTAL if y == 5 else FERRO)
        dish(b, 15, 9, 5, 2)
        b.set(4, 5, 4, CRYSTAL)
        b.set(5, 5, 6, strut("east"))
    if level >= 3:
        cabin(b, 12, False)
        for y in (13, 14):                                 # the shaft runs on through the gallery
            b.box(CX - 1, CX + 1, y, y, CZ - 1, CZ + 1, lambda x, yy, z: GLASS if x == CX or z == CZ else STARSTEEL)
        b.box(16, 18, 1, 12, 1, 3, lambda x, y, z: FERRO if x != 17 and z != 2 else ALLOY if y % 4 == 0 else
              GLASS if y % 4 == 2 and z == 3 else STARSTEEL)
        dish(b, 16, 17, 2, 4)
        b.box(17, 17, 13, 16, 2, 2, lambda x, y, z: CRYSTAL if y == 13 else FERRO)
        for x in rng(0, 20):                               # the slag wall, open to the south
            for z in rng(0, 16):
                if x in (0, 20) or z == 0 or z == 16 and abs(x - CX) > 4:
                    post = x in (0, 20) and z % 4 == 0 or z in (0, 16) and x % 5 == 0
                    b.set(x, 1, z, CRUST if (x + z) % 3 == 0 else SLAG)
                    if post:
                        b.set(x, 2, z, HULL)
                        b.set(x, 3, z, CRYSTAL if x in (0, 20) and z in (0, 16) or x in (5, 15) and z == 16 else SCORCHED)
        for x, side in ((2, "east"), (18, "west")):        # wreckage waiting to be cut up
            b.set(x, 1, 13, HULL)
            b.set(x, 1, 12, SCORCHED)
            b.set(x, 2, 13, strut(side))
    return b


def check_data():
    """Nothing beside the blueprints and the duty."""
    return []


# --------------------------------------------------------------------------- materials

def materials_for(states, lower_states):
    """The bill. Fittings are priced for what this level adds over the level below, one item each. Lights and glass one for
    one; bulk building blocks at 45 % (rounded up), as NeroColonies prices its own. Largest first."""
    def tally(cells):
        out = {}
        for s in cells:
            bid = block_id(s)
            if bid == AIR:
                continue
            out[bid] = out.get(bid, 0) + 1
        return out
    counts = tally(states)
    before = tally(lower_states)
    out = []
    for bid, n in counts.items():
        if bid in FIXTURES:
            cnt = n - before.get(bid, 0)
        elif bid in LIGHTS:
            cnt = n
        else:
            cnt = max(1, int(math.ceil(n * 0.45)))
        if cnt > 0:
            out.append((bid, cnt))
    out.sort(key=lambda t: (-t[1], t[0]))
    return [{"item": bid, "count": cnt} for (bid, cnt) in out]


# --------------------------------------------------------------------------- emit

POOL = "#ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789$%&+=-~<>/|!?:;@,'`()[]{}"


def cells(b):
    grid = dict(b.c)
    for x in range(b.w):
        for z in range(b.d):
            for y in range(1, CLEAR_UP_TO + 1):
                grid.setdefault((x, y, z), AIR)
    return grid


def to_doc(level, b, lower_states):
    W, D = b.w, b.d
    grid = cells(b)
    states = sorted(set(grid.values()), key=lambda s: (s != AIR, s))
    palette = {}
    pool = [ch for ch in POOL if ch != "."]
    for s in states:
        palette[s] = "_" if s == AIR else pool.pop(0)
    layers = []
    for y in range(b.h):
        rows = []
        for z in range(D):
            rows.append("".join(palette[grid[(x, y, z)]] if (x, y, z) in grid else "." for x in range(W)))
        layers.append(rows)
    doc = {"name": "blueprint.%s.%s" % (OWN, bid_of(level)), "category": CATEGORY, "stage": STAGE[level],
           "priority": PRIORITY + level, "max": 1, "level": level}
    if level < 3:
        doc["upgrade_to"] = "%s:%s" % (OWN, bid_of(level + 1))
    doc["unlocks"] = []
    doc["roles"] = list(ROLES)
    doc["capacity"] = dict(CAPACITY)
    doc["palette"] = {ch: s for s, ch in sorted(palette.items(), key=lambda kv: kv[1])}
    doc["layers"] = layers
    doc["materials"] = materials_for(grid.values(), lower_states)
    doc["rotate"] = True
    return doc


def dumps(doc):
    lines = ["{"]
    keys = list(doc.keys())
    for i, k in enumerate(keys):
        v = doc[k]
        comma = "," if i < len(keys) - 1 else ""
        if k == "palette":
            lines.append('  "palette": {')
            items = list(v.items())
            for j, (ch, s) in enumerate(items):
                lines.append("    %s: %s%s" % (json.dumps(ch), json.dumps(s), "," if j < len(items) - 1 else ""))
            lines.append("  }" + comma)
        elif k == "layers":
            lines.append('  "layers": [')
            for j, layer in enumerate(v):
                lines.append("    [")
                for r, row in enumerate(layer):
                    lines.append("      %s%s" % (json.dumps(row), "," if r < len(layer) - 1 else ""))
                lines.append("    ]" + ("," if j < len(v) - 1 else ""))
            lines.append("  ]" + comma)
        elif k == "materials":
            lines.append('  %s: [' % json.dumps(k))
            for j, m in enumerate(v):
                lines.append("    %s%s" % (json.dumps(m), "," if j < len(v) - 1 else ""))
            lines.append("  ]" + comma)
        else:
            lines.append("  %s: %s%s" % (json.dumps(k), json.dumps(v), comma))
    lines.append("}")
    return "\n".join(lines) + "\n"


def listed(key, rows):
    """A list with one short line for each entry."""
    lines = ['  %s: [' % json.dumps(key)]
    for i, row in enumerate(rows):
        lines.append("    %s%s" % (json.dumps(row), "," if i < len(rows) - 1 else ""))
    lines.append("  ]")
    return "\n".join(lines)


def duty_text():
    """The job the building gives (NeroColonies 1.15.0 and later)."""
    parts = [listed("buildings", ["%s:%s" % (OWN, bid_of(level)) for level in LEVELS]),
             '  "kind": %s' % json.dumps(DUTY["kind"])]
    for key, value in DUTY.items():
        if key == "kind":
            continue
        parts.append(listed(key, value) if isinstance(value, list) else "  %s: %s" % (json.dumps(key), json.dumps(value)))
    return "{\n" + ",\n".join(parts) + "\n}\n"


def morale_text():
    rows = [{"building": "%s:%s" % (OWN, bid_of(level)), "bonus": MORALE_BONUS[level]} for level in LEVELS]
    return "{\n" + listed("buildings", rows) + "\n}\n"


def data_files():
    """Every data file beside the blueprints: path under the mod's NeroColonies folder, then its text."""
    out = {os.path.join(DATA, "duties", BUILDING + ".json"): duty_text()}
    if MORALE_BONUS:
        out[os.path.join(DATA, "morale", BUILDING + ".json")] = morale_text()
    out.update(EXTRA_FILES)
    return out


# --------------------------------------------------------------------------- checks

ALLOWED_NS = (OWN, "nerolandcore", "nerocolonies")
MOD_AIR = {"minecraft:air", "minecraft:cave_air", "minecraft:void_air"}
STAGES = ("settled", "growing", "thriving")
STEP = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}


def grid_of(doc):
    pal = doc["palette"]
    g = {}
    for y, layer in enumerate(doc["layers"]):
        for z, row in enumerate(layer):
            for x, ch in enumerate(row):
                if ch in pal:
                    g[(x, y, z)] = pal[ch]
    return g


def dims(doc):
    L = doc["layers"]
    return len(L[0][0]), len(L[0]), len(L)


def passable(s):
    return s is None or block_id(s) in MOD_AIR


def stand_fn(g, W, D):
    def stand(x, y, z):
        if not (0 <= x < W and 0 <= z < D) or y < 1:
            return False
        if not passable(g.get((x, y, z))) or not passable(g.get((x, y + 1, z))):
            return False
        below = g.get((x, y - 1, z))
        return below is not None and block_id(below) not in MOD_AIR
    return stand


def standing_cells(doc, g):
    W, D, Hh = dims(doc)
    stand = stand_fn(g, W, D)
    return [(x, y, z) for x in range(W) for z in range(D) for y in range(1, Hh) if stand(x, y, z)]


def walk(doc):
    """Cells a walker reaches from the south edge, stepping up or down one block. Every block is in the way."""
    g = grid_of(doc)
    W, D, _ = dims(doc)
    stand = stand_fn(g, W, D)
    seen = set()
    q = deque()
    for x in range(W):
        if stand(x, 1, D - 1):
            seen.add((x, 1, D - 1))
            q.append((x, 1, D - 1))
    while q:
        x, y, z = q.popleft()
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            for dy in (0, 1, -1):
                n = (x + dx, y + dy, z + dz)
                if n in seen:
                    continue
                if dy == 1 and not passable(g.get((x, y + 2, z))):
                    continue
                if stand(*n):
                    seen.add(n)
                    q.append(n)
    return seen, g


def light_at(lights, x, y, z):
    """Block light at a cell: the brightest light less its Manhattan distance (occlusion ignored; walls
    are thin)."""
    best = 0
    for (lx, ly, lz), lv in lights:
        best = max(best, lv - abs(lx - x) - abs(ly - y) - abs(lz - z))
    return best


def lights_of(g):
    return [(p, LIGHTS[block_id(s)]) for p, s in g.items() if block_id(s) in LIGHTS]


def dark_cells(doc, g):
    """Every roofed cell a mob could stand on, reachable or not, whose feet get no block light."""
    W, D, Hh = dims(doc)
    stand = stand_fn(g, W, D)
    lights = lights_of(g)
    out = []
    for x in range(W):
        for z in range(D):
            for y in range(1, Hh - 1):
                if not stand(x, y, z):
                    continue
                roofed = any(g.get((x, yy, z)) is not None and block_id(g[(x, yy, z)]) not in MOD_AIR
                             for yy in range(y + 2, Hh))
                if roofed and light_at(lights, x, y, z) < 1:
                    out.append((x, y, z))
    return out


def light_up(level, b, lower_states):
    """Sets lights into the floor until no roofed standing cell is dark, each time under the open cell nearest the
    darkest one (never under a fitting)."""
    for _ in range(200):
        doc = to_doc(level, b, lower_states)
        g = grid_of(doc)
        dark = dark_cells(doc, g)
        if not dark:
            return doc
        lights = lights_of(g)
        x, y, z = min(dark, key=lambda c: (light_at(lights, *c), c))
        spots = [(abs(fx - x) + abs(fz - z), fx, fz) for fx in range(1, b.w - 1) for fz in range(1, b.d - 1)
                 if b.c.get((fx, 1, fz), AIR) == AIR and b.c.get((fx, 0, fz)) in FLOORS]
        if not spots:
            break
        _, fx, fz = min(spots)
        b.c[(fx, 0, fz)] = FLOOR_LIGHT
    raise SystemExit("%s: could not light every roofed cell" % bid_of(level))


def item_known(item):
    nsp, name = item.split(":", 1)
    if nsp == OWN:
        return os.path.exists(os.path.join(ITEMS, name + ".json"))
    return nsp == "nerolandcore" and name in CORE_BLOCKS or nsp == "nerocolonies" and item in SAFE


def check(bid, doc, lang, all_docs):
    problems = []
    pal = doc["palette"]
    W, D, Hh = dims(doc)
    if doc.get("stage") not in STAGES:
        problems.append("stage %r (settled, growing or thriving; never founding)" % doc.get("stage"))
    if not doc.get("materials"):
        problems.append("no materials")
    if doc.get("roles") != list(ROLES):
        problems.append("roles %r, not %r" % (doc.get("roles"), ROLES))
    if W > MAX_W or D > MAX_W or Hh > MAX_H:
        problems.append("size %dx%dx%d over %dx%dx%d" % (W, D, Hh, MAX_W, MAX_W, MAX_H))
    for k, s in pal.items():
        if len(k) != 1:
            problems.append("palette key %r" % k)
        b = block_id(s)
        if b in MOD_AIR:
            continue
        nsp, name = b.split(":", 1)
        if nsp not in ALLOWED_NS:
            problems.append("impure block %s" % b)
        elif nsp == OWN:
            if not (os.path.exists(os.path.join(BLOCKSTATES, name + ".json"))
                    and os.path.exists(os.path.join(ITEMS, name + ".json"))):
                problems.append("unknown %s block or block without an item: %s" % (MOD, b))
            elif b not in SAFE:
                problems.append("%s block %s is not safe for a colony to place" % (MOD, b))
            else:
                for p, v in props_of(s).items():
                    if p not in SAFE[b]:
                        problems.append("%s has no property %s" % (b, p))
                    elif v not in SAFE[b][p]:
                        problems.append("%s: %s=%s is not a value" % (b, p, v))
        elif nsp == "nerolandcore" and name not in CORE_BLOCKS:
            problems.append("unchecked Neroland Core block %s" % b)
        elif nsp == "nerocolonies" and b not in SAFE:
            problems.append("unchecked NeroColonies block %s" % b)
    for m in doc.get("materials", []):
        if m["item"].split(":", 1)[0] not in ALLOWED_NS:
            problems.append("impure material %s" % m["item"])
        elif not item_known(m["item"]):
            problems.append("unknown material %s" % m["item"])
        if m.get("count", 0) <= 0:
            problems.append("material %s with no count" % m["item"])
    if not any(m["item"].startswith(OWN + ":") for m in doc.get("materials", [])):
        problems.append("no %s material on the bill" % MOD)
    up = doc.get("upgrade_to")
    if up:
        if not up.startswith(OWN + ":"):
            problems.append("upgrade_to %s leaves the namespace" % up)
        target = all_docs.get(up.split(":", 1)[1])
        if target is None:
            problems.append("upgrade_to %s missing" % up)
        else:
            tw, td, _ = dims(target)
            if tw < W or td < D:
                problems.append("upgrade_to %s shrinks" % up)
    g = grid_of(doc)
    for x in range(W):
        for z in range(D):
            s = g.get((x, 0, z))
            if s is None or block_id(s) in MOD_AIR:
                problems.append("floor hole at %d,%d" % (x, z))
    for (x, y, z), s in g.items():
        if y == 0 or block_id(s) in MOD_AIR:
            continue
        if not any((g.get(p) is not None and block_id(g[p]) not in MOD_AIR) for p in (
                (x + a, y + b2, z + c2) for a in (-1, 0, 1) for b2 in (-1, 0, 1) for c2 in (-1, 0, 1)
                if (a, b2, c2) != (0, 0, 0))):
            problems.append("%s at %d,%d,%d floats" % (block_id(s), x, y, z))
    if not any(block_id(s) in LIGHTS for s in pal.values()):
        problems.append("no light")
    dark = dark_cells(doc, g)
    if dark:
        problems.append("%d roofed standing cells at block light 0, e.g. %d,%d,%d" % ((len(dark),) + dark[0]))
    seen, g = walk(doc)
    if not seen:
        problems.append("no south (+Z) entrance")
    cut_off = [c for c in standing_cells(doc, g) if c[1] == 1 and c not in seen]
    if cut_off:
        problems.append("%d floor cells cannot be reached on foot, e.g. %d,%d,%d" % ((len(cut_off),) + cut_off[0]))
    if doc["name"] not in lang:
        problems.append("display name %s missing from en_us" % doc["name"])
    return problems


def fittings(doc):
    return sum(1 for s in grid_of(doc).values() if block_id(s) in FIXTURES)


def fitting_cells(level, doc):
    """Every fitting of a level, in plot cells."""
    x0, z0 = FOOTPRINTS[level][:2]
    return {(x + x0, y, z + z0): s for (x, y, z), s in grid_of(doc).items() if block_id(s) in FIXTURES}


def check_chain(docs):
    """The top level fills the plot; each level keeps every fitting of the one below in its place (an upgrade never
    replaces a block entity) and has a higher bill."""
    problems = []
    for level in LEVELS[1:]:
        doc, below = docs[bid_of(level)], docs[bid_of(level - 1)]
        here = fitting_cells(level, doc)
        for cell, state in fitting_cells(level - 1, below).items():
            if here.get(cell) != state:
                problems.append("%s: %s at plot cell %r moved or changed" % (bid_of(level), block_id(state), cell))
        if sum(m["count"] for m in doc["materials"]) <= sum(m["count"] for m in below["materials"]):
            problems.append("%s: the bill does not rise" % bid_of(level))
        a, b = FOOTPRINTS[level - 1], FOOTPRINTS[level]
        if a[3] != b[3] or a[0] + a[2] != b[0] + b[2]:
            problems.append("%s: not centred on the level below and flush with its south edge" % bid_of(level))
    return problems


def check_morale():
    if not MORALE_BONUS:
        return []
    bonuses = [MORALE_BONUS[level] for level in LEVELS]
    if any(not 1 <= v <= MAX_MORALE_BONUS for v in bonuses) or any(b <= a for a, b in zip(bonuses, bonuses[1:])):
        return ["morale: bonuses %r must rise per level, 1 to %d" % (bonuses, MAX_MORALE_BONUS)]
    return []


def load_lang():
    with open(LANG, encoding="utf-8") as f:
        return json.load(f)


def summary(docs):
    print("%-20s %-8s %-9s %-8s %5s %s" % ("id", "cat", "stage", "WxDxH", "bill", "fittings"))
    for bid in sorted(docs):
        d = docs[bid]
        W, D, Hh = dims(d)
        print("%-20s %-8s %-9s %-8s %5d %d" % (
            bid, d["category"], d["stage"], "%dx%dx%d" % (W, D, Hh), sum(x["count"] for x in d["materials"]),
            fittings(d)))


def build():
    docs = {}
    lower_states = []
    for level in LEVELS:
        doc = light_up(level, design(level), lower_states)
        docs[bid_of(level)] = doc
        lower_states = list(grid_of(doc).values())
    return docs


def main(argv):
    check_only = "--check" in argv
    docs = build()
    texts = {os.path.join(OUT_DIR, bid + ".json"): dumps(doc) for bid, doc in docs.items()}
    extra = data_files()
    drift = 0
    if check_only:
        for path, text in sorted(list(texts.items()) + list(extra.items())):
            if not os.path.exists(path) or open(path, encoding="utf-8").read() != text:
                print("DRIFT %s" % os.path.relpath(path, ROOT))
                drift += 1
        if os.path.isdir(OUT_DIR):
            for f in sorted(os.listdir(OUT_DIR)):
                if f.endswith(".json") and os.path.join(OUT_DIR, f) not in texts:
                    print("DRIFT %s (no longer generated)" % os.path.relpath(os.path.join(OUT_DIR, f), ROOT))
                    drift += 1
    else:
        os.makedirs(OUT_DIR, exist_ok=True)
        for path in extra:
            os.makedirs(os.path.dirname(path), exist_ok=True)
        for f in os.listdir(OUT_DIR):
            if f.endswith(".json") and os.path.join(OUT_DIR, f) not in texts:
                os.remove(os.path.join(OUT_DIR, f))
        for path, text in list(texts.items()) + list(extra.items()):
            with open(path, "w", encoding="utf-8", newline="\n") as f:
                f.write(text)
        print("wrote %d blueprints and %d data files" % (len(docs), len(extra)))
    for path in list(texts) + list(extra):
        if os.path.exists(path):
            with open(path, encoding="utf-8") as f:
                json.load(f)
    lang = load_lang()
    names = {"blueprint.%s.%s" % (OWN, bid_of(level)): NAMES[level] for level in LEVELS}
    missing = 0
    for k, v in sorted(names.items()):
        if lang.get(k) != v:
            print("LANG en_us needs %s: %s"
                  % (json.dumps(k), json.dumps(v)))
            missing += 1
    summary(docs)
    failed = drift + missing
    for bid in sorted(docs):
        for p in check(bid, docs[bid], lang, docs):
            print("ERROR %s: %s" % (bid, p))
            failed += 1
    for p in check_chain(docs) + check_morale() + check_data():
        print("ERROR %s" % p)
        failed += 1
    print("%d blueprints, %d problems" % (len(docs), failed))
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
