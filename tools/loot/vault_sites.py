"""Read the 2.1.1 release in place and select floor/desk sites for the five vaults.

    python -B tools/loot/vault_sites.py [SEU_Bell_2.1.1_26.3.mrpack] [--check]

Requires nbtlib, numpy and scipy. No changes to the save or to the input pack.
Face points out of the case, towards a clear two-block approach in the room.
"""

import argparse
from collections import Counter
from functools import lru_cache
from itertools import product
import json
from pathlib import Path
import random
from zipfile import ZipFile

import numpy as np

from laptop_sites import (AIR, DESK, FLOOR_Y, RES, ROOT, TERRAIN, cell, paths,
                          pos, reachable, read_blocks)


DEFAULT_PACK = ROOT.parents[1] / "outputs/SEU_Bell_2.1.1_26.3.mrpack"
OUTPUT = RES / "vault_sites.json"
DIRECTIONS = {"south": (0, 1), "north": (0, -1), "east": (1, 0), "west": (-1, 0)}
FLOORS = {"minecraft:birch_planks", "minecraft:smooth_stone", "minecraft:polished_diorite"}
ROOFS = {"minecraft:smooth_stone_slab", "minecraft:light_gray_concrete",
         "minecraft:polished_andesite", "minecraft:orange_terracotta",
         "minecraft:smooth_quartz", "minecraft:sea_lantern", "minecraft:smooth_stone"}
LOCKERS = (3, 4, 5, 26, 27)  # Ji Zhong, Teaching Building 1 and Teaching Building 8
LABS = (23, 24, 25, 28, 32, 52, 53, 59)
TALL = {"strongbox", "locker13"}
ORDER = ("dispatch", "strongbox", "suitcase", "instrument", "locker13")


def read(name):
    return json.loads((RES / (name + ".json")).read_bytes())


def generate(block):
    campus = read("jiulong")
    rooms = campus["rooms"]
    furniture = {pos(p): p["kind"] for p in read("interiors")}
    laptops = read("laptop_sites")
    pins = ("loot", "loose", "rooms", "stops", "roads", "ends", "boss", "enemies", "signs")
    reserved = {pos(p) for k in pins for p in campus[k]} | {pos(campus["stage"])}
    # Reserve the entire column of each site, including the eight desk extensions.
    protected = {(x, z) for x, y, z in reserved | set(furniture) if 64 <= y < 70}
    protected.update((p["x"], p["z"]) for p in laptops)
    corridors = {(x + a, z + b) for x, z in paths()
                 for a, b in product(range(-1, 2), repeat=2)}
    walk = np.load(TERRAIN / "field.npy") > 0
    for x, y, z in [*map(pos, campus["loot"]), *furniture]:
        if y in (FLOOR_Y, FLOOR_Y + 1):
            walk[cell(x, z)] = False
    for p in laptops:
        walk[cell(p["x"], p["z"])] = False
    before = reachable(walk)

    @lru_cache(None)
    def material(x, y, z):
        return furniture.get((x, y, z)) or block(x, y, z)[0]

    @lru_cache(None)
    def clear(x, z):
        return ((x, z) not in protected and before[cell(x, z)]
                and all(material(x, y, z) == AIR for y in (65, 66, 67)))

    def backing(x, z):
        return all(material(x, y, z) != AIR and "door" not in material(x, y, z)
                   and not material(x, y, z).startswith("seuraid:") for y in (65, 66))

    def approaches(x, z, face):
        a, b = DIRECTIONS[face]
        return [(x + j * a, z + j * b) for j in (1, 2)]

    def can_detour(x, z):
        """Reject even a dead-end corner that could trap someone behind a prop."""
        if not walk[cell(x, z)]:
            return True
        adjacent = {(x + a, z + b) for a, b in DIRECTIONS.values()
                    if walk[cell(x + a, z + b)]}
        if len(adjacent) < 2:
            return True
        fringe = [adjacent.pop()]
        seen = {(x, z), *fringe}
        while adjacent and fringe:
            u, v = fringe.pop()
            for a, b in DIRECTIONS.values():
                q = u + a, v + b
                if q in seen or max(abs(q[0] - x), abs(q[1] - z)) > 10:
                    continue
                if walk[cell(*q)]:
                    seen.add(q)
                    adjacent.discard(q)
                    fringe.append(q)
        return not adjacent

    def candidates(i, kind):
        room = rooms[i]
        rx, _, rz = pos(room)
        # Main doors and both three-wide cross aisles are out of bounds. The
        # second-generation rooms have a smaller 11 by 9 furniture footprint.
        w, h = (7, 5) if i < 35 else (5, 4)
        for dx, dz in product(range(-w, w + 1), range(-h, h + 1)):
            if min(abs(dx), abs(dz)) < 2:
                continue
            x, z = rx + dx, rz + dz
            if (x, z) in corridors or (x, z) in protected:
                continue
            on_desk = kind == "dispatch" and material(x, 65, z) == DESK
            if on_desk:
                if any(material(x, y, z) != AIR for y in (66, 67, 68)):
                    continue
            elif not clear(x, z) or material(x, 64, z) not in FLOORS:
                continue
            if not any(material(x, y, z) in ROOFS for y in range(69, 84)):
                continue
            if any("door" in material(x + a, 65, z + b)
                   for a, b in product(range(-1, 2), repeat=2)):
                continue
            for face, (a, b) in DIRECTIONS.items():
                if dx * a + dz * b >= 0:
                    continue
                if not all(clear(*p) for p in approaches(x, z, face)):
                    continue
                run = 0
                if backing(x - a, z - b):
                    run = sum(backing(x - a + j * b, z - b + j * a) for j in (-1, 0, 1))
                if kind in TALL and run < (2 if kind == "locker13" else 3):
                    continue
                # Fit the tall cabinet against a continuous wall. Put smaller
                # pieces on an available desk, by a bed/counter, or against a wall.
                adjacent = material(x - a, 65, z - b)
                anchor = 6 if on_desk else 5 if kind == "suitcase" and adjacent in (
                    "mcwfurnitures:oak_wardrobe", "minecraft:white_wool") else run
                if not anchor and adjacent == AIR:
                    continue
                yield anchor, dict(x=x, y=66 if on_desk else 65, z=z,
                                   name=room["name"], kind=kind, face=face)

    chosen, occupied = [], set()
    indices = [i for i, q in enumerate(rooms) if q["y"] == FLOOR_Y]
    dorms = [i for i in indices if rooms[i]["kind"] == "dorm"]
    # Each plan is independent of the game's per-raid draws. Keep the slot IDs
    # deterministic and the priority on the rarer props with stricter constraints.
    assignments = [
        ("locker13", LOCKERS),
        ("strongbox", [i for i in indices if i < 33 and i not in (*LOCKERS, *dorms)]),
        ("suitcase", dorms), ("instrument", LABS), ("dispatch", indices)
    ]
    rng = random.Random(20261222)
    for kind, targets in assignments:
        for room in targets:
            options = []
            for anchor, site in candidates(room, kind):
                x, _, z = pos(site)
                distance = min((max(abs(x - u), abs(z - v)) for u, v in occupied), default=99)
                if distance < 5 or not can_detour(x, z):
                    continue
                options.append((anchor + rng.random(), site))
            if not options:
                raise ValueError(f"No suitable {kind} position at {rooms[room]['name']}")
            site = max(options, key=lambda pair: pair[0])[1]
            x, _, z = pos(site)
            occupied.add((x, z))
            walk[cell(x, z)] = False
            chosen.append(site)
    # Worst case: all five pools are full at once, including every old box,
    # every laptop and all scenery. No loss of access to any other walkable tile.
    after = reachable(walk)
    cut = np.argwhere(before & walk & ~after)
    if cut.size:
        raise ValueError(f"Blocked paths: {[(x-2048,z-1536) for z,x in cut[:12]]}")
    if len(occupied) != len(chosen) or occupied & (protected | corridors):
        raise ValueError("Overlapping vault sites")
    for site in chosen:
        x, y, z = pos(site)
        if not all(after[cell(*p)] for p in approaches(x, z, site["face"])):
            raise ValueError(f"Unreachable front of {site}")
        if block(x, y - 1, z)[0] not in FLOORS | {DESK}:
            raise ValueError(f"Unsupported {site}")
        if any(block(x, y + d, z)[0] != AIR for d in range(3)):
            raise ValueError(f"Insufficient clearance at {site}")
    chosen.sort(key=lambda p: ORDER.index(p["kind"]))
    print(len(chosen), "sites in", len({p["name"] for p in chosen}), "rooms")
    print(Counter(p["kind"] for p in chosen), "desk sites", sum(p["y"] == 66 for p in chosen))
    print("Reachable ground cells before/after", int(before.sum()), int(after.sum()))
    return chosen


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("pack", nargs="?", type=Path, default=DEFAULT_PACK)
    parser.add_argument("--check", action="store_true", help="verify without writing")
    args = parser.parse_args()
    with ZipFile(args.pack) as pack:
        sites = generate(read_blocks(pack))
    if args.check:
        if json.loads(OUTPUT.read_bytes()) != sites:
            raise SystemExit(f"{OUTPUT} does not match the verified sites")
    else:
        rows = [json.dumps(s, ensure_ascii=False) for s in sites]
        OUTPUT.write_text("[\n  " + ",\n  ".join(rows) + "\n]\n", encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main()
