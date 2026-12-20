"""Generate or --check laptop_sites.json against the unmodified 2.0 mrpack.

    python tools/loot/laptop_sites.py [path/to/SEU_Bell_2.0_26.3.mrpack] [--check]

Requires nbtlib, numpy and scipy. Only the JSON is written. Positions identify
the laptop's air block. A true desk flag requests a permanent extension of an
existing dorm desk. Interior sideboards are installed by Bell before laptops.
"""

import argparse
from collections import Counter
from functools import lru_cache
import io
import json
from pathlib import Path
from zipfile import ZipFile
import zlib

import nbtlib
import numpy as np
from scipy.ndimage import label


ROOT = Path(__file__).resolve().parents[2]
TERRAIN = ROOT / "terrain"
RES = ROOT / "res"
OUTPUT = RES / "laptop_sites.json"
DEFAULT_PACK = ROOT.parents[1] / "outputs/SEU_Bell_2.0_26.3.mrpack"
REGION = "overrides/saves/SEU_Bell/dimensions/minecraft/overworld/region"
DESK = "mcwfurnitures:oak_desk"
AIR = "minecraft:air"
FLOOR_Y = 65


def pos(pin):
    return pin["x"], pin["y"], pin["z"]


def read_blocks(pack):
    """Read only the relevant sections from 26.3 Anvil chunks in the ZIP."""
    @lru_cache(4)
    def region(rx, rz):
        return pack.read(f"{REGION}/r.{rx}.{rz}.mca")

    @lru_cache(256)
    def section(cx, sy, cz):
        data = region(cx >> 5, cz >> 5)
        index = 4 * ((cx & 31) + 32 * (cz & 31))
        offset = int.from_bytes(data[index:index + 3], "big") * 4096
        if not offset or data[offset + 4] != 2:
            raise ValueError(f"Missing or unsupported chunk at {cx}, {cz}")
        end = offset + 4 + int.from_bytes(data[offset:offset + 4], "big")
        chunk = nbtlib.File.parse(io.BytesIO(zlib.decompress(data[offset + 5:end])))
        states = next(s["block_states"] for s in chunk["sections"] if s["Y"] == sy)
        palette = [(str(b["id"]), str(b.get("properties", {}).get("facing", "")))
                   for b in states["palette"]]
        return palette, states.get("data"), max(4, (len(palette) - 1).bit_length())

    def block(x, y, z):
        palette, words, bits = section(x >> 4, y >> 4, z >> 4)
        if words is None:
            return palette[0]
        index = (x & 15) + 16 * (z & 15) + 256 * (y & 15)
        word, slot = divmod(index, 64 // bits)
        return palette[(int(words[word]) >> (slot * bits)) & ((1 << bits) - 1)]

    return block


def paths():
    routes = [np.loadtxt(TERRAIN / f"path{i}.txt", dtype=int).tolist() for i in range(4)]
    routes += json.loads((RES / "specialpaths.json").read_bytes())
    for route in routes:
        yield tuple(route[-1])
        for (x, z), (u, v) in zip(route, route[1:]):
            steps = max(abs(u - x), abs(v - z))
            for j in range(steps):
                yield round(x + (u - x) * j / steps), round(z + (v - z) * j / steps)


def cell(x, z):
    return z + 1536, x + 2048


def reachable(walk):
    regions, _ = label(walk)
    spawn = regions[cell(0, 202)]
    if not spawn:
        raise ValueError("Campus access point is blocked")
    return regions == spawn


def generate(block):
    campus = json.loads((RES / "jiulong.json").read_bytes())
    decor = {pos(d): d for d in json.loads((RES / "interiors.json").read_bytes())}
    pins = ("loot", "loose", "rooms", "stops", "roads", "ends", "boss", "enemies", "signs")
    reserved = {pos(p) for key in pins for p in campus[key]} | {pos(campus["stage"])}
    protected = set(paths())
    walk = np.load(TERRAIN / "field.npy") > 0
    for x, y, z in [*decor, *map(pos, campus["loot"])]:
        if y in (FLOOR_Y, FLOOR_Y + 1):
            walk[cell(x, z)] = False
    before = reachable(walk)

    def free(x, y, z):
        return ((x, y, z) not in reserved and (x, y, z) not in decor
                and block(x, y, z)[0] == AIR)

    # First pass: only full, existing desk surfaces in furnished rooms. In
    # dorms the lantern occupies the desk, so extend it away from the aisle.
    candidates = []
    for room in campus["rooms"]:
        rx, ry, rz = pos(room)
        dorm = room["kind"] == "dorm"
        if ry != FLOOR_Y or room["kind"] not in {"exam", "study", "archive", "code", "tech", "dorm"}:
            continue
        for x in range(rx - 6, rx + 7):
            for z in range(rz - 4, rz + 5):
                for y in (ry + 1, ry + 2):
                    base = (x, y - 1, z)
                    surface = decor.get(base, {}).get("name")
                    if (x, z) in protected or base in reserved:
                        continue
                    if not (free(x, y, z) and free(x, y + 1, z)):
                        continue
                    desk = False
                    if surface == "sideboard" and free(x, y - 1, z + 1):
                        if block(*base)[0] != AIR:
                            raise ValueError(f"Sideboard collision at {base}")
                    elif surface is None and block(*base) == (DESK, "south"):
                        pass
                    elif dorm and y == ry + 1 and abs(x - rx) == 5 and free(*base):
                        anchor = x + (1 if x < rx else -1)
                        if (block(anchor, ry, z) != (DESK, "south")
                                or block(x, ry - 1, z)[0] != "minecraft:birch_planks"
                                or not before[cell(x, z)]):
                            continue
                        desk = True
                        walk[cell(x, z)] = False
                    else:
                        continue
                    candidates.append(dict(x=x, y=y, z=z, name=room["name"],
                                           kind="dorm" if dorm else "class",
                                           face="south", desk=desk))

    # Recheck the entire campus with every proposed dorm extension in place.
    after = reachable(walk)
    if np.any(before & walk & ~after):
        raise ValueError("Extensions cut off a walkable area")
    extensions = {pos(p) for p in candidates if p["desk"]}

    def approach(x, y, z):
        """Stand facing the screen, beside a chair or one step up in a lecture hall."""
        z += 1
        if not (free(x, y - 1, z) and free(x, y, z)) or (x, y, z) in extensions:
            return False
        if y == FLOOR_Y + 1:
            return after[cell(x, z)]
        return (block(x, y - 2, z)[0] == "minecraft:oak_planks"
                and after[cell(x, z + 1)] and free(x, y + 1, z + 1))

    sites = []
    for site in candidates:
        x, y, z = pos(site)
        if not any(approach(x + dx, y, z) for dx in (0, -1, 1)):
            if site["desk"]:
                raise ValueError(f"Unreachable extension at {site}")
            continue
        # A three-block table is a single workstation even if two tiles are free.
        if any(p["z"] == z and p["y"] == y and abs(p["x"] - x) <= 2 for p in sites):
            continue
        sites.append(site)
    if not sites or len(set(map(pos, sites))) != len(sites):
        raise ValueError("Missing or duplicate laptops")
    print(len(sites), "sites in", len({s["name"] for s in sites}), "rooms")
    print(Counter(s["kind"] for s in sites), "extensions:", len(extensions),
          "sideboards:", sum((s["x"], s["y"] - 1, s["z"]) in decor for s in sites))
    return sites


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("pack", nargs="?", type=Path, default=DEFAULT_PACK)
    parser.add_argument("--check", action="store_true", help="compare without writing")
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
