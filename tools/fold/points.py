"""Move the Bell 3.1 resource pins without changing any persistent site indices.

Call transform(original_res, copied_res, warp) before rebuilding pedestrian
routes. The transformed route samples preserve the original endpoint order,
but cannot certify walkability across a join.
"""
import json
from functools import cache
from operator import index
from pathlib import Path

TABLES = ("jiulong", "interiors", "laptop_sites", "vault_sites",
          "container_sites", "keycard_rooms", "specialpaths")
BOOK = Path("data/seuraid/modonomicon/books/guide/entries/map")


def _read(root):
    return {k: json.loads((root / (k + ".json")).read_bytes()) for k in TABLES}


def _encode(name, data):
    # Retain the individual 3.1 formats so a zero offset is byte-for-byte stable.
    if name in ("laptop_sites", "vault_sites"):
        rows = ("  " + json.dumps(p, ensure_ascii=False) for p in data)
        return ("[\n" + ",\n".join(rows) + "\n]\n").encode()
    if name in ("container_sites", "keycard_rooms"):
        text = json.dumps(data, indent=2, ensure_ascii=False) + "\n"
        return text.replace("\n", "\r\n").encode()
    return json.dumps(data, ensure_ascii=False, separators=(",", ":")).encode()


def _groups(data):
    plan = data["jiulong"]
    for k, rows in plan.items():
        if k == "stage":
            yield k, [rows]
        elif k not in ("models", "paths"):
            yield k, rows
    for k in ("interiors", "laptop_sites", "vault_sites"):
        yield k, data[k]


def _xyz(pin):
    return pin["x"], pin["y"], pin["z"]


def _links(data):
    """Yield the physical pin and each reference to it, never match by name."""
    plan = data["jiulong"]
    sources = dict(loot=plan["loot"], loose=plan["loose"],
                   laptop=data["laptop_sites"], vault=data["vault_sites"])
    for site in data["container_sites"]["sites"]:
        kind, i = site["source"].split(":")
        pin = sources[kind][int(i)]
        if _xyz(pin) != _xyz(site):
            raise ValueError(f"Container {site['id']} does not match {site['source']}")
        yield pin, site
    for room in data["keycard_rooms"]["rooms"]:
        pin = plan["rooms"][room["roomIndex"]]
        if _xyz(pin) != tuple(room["center"]):
            raise ValueError(f"Room {room['roomId']} has a stale centre")
        yield pin, room


def _label(pin):
    return "位置  X {x}   Z {z}   /   Y {y}".format(**pin)


def _book_pages(src, plan):
    # Modonomicon's x/y fields index the *book layout*. Only embedded world
    # positions in descriptions and body text should move.
    by_label = {(_label(p), p["name"]): p for k in ("rooms", "stops", "boss")
                for p in plan[k]}
    for page in sorted((src / BOOK).glob("page*.json")):
        raw = page.read_bytes()
        meta = json.loads(raw)
        old = meta["description"]
        pin = by_label[old, meta["name"]]
        yield page.relative_to(src), raw, old.encode(), pin


def _collisions(data):
    cells = {}
    hits = []
    for group, rows in _groups(data):
        for i, pin in enumerate(rows):
            x, y, z = _xyz(pin)
            heights = [y]
            if group == "vault_sites" and pin["kind"] in ("locker13", "strongbox"):
                heights.append(y + 1)
            if group == "laptop_sites" and pin["desk"]:
                heights.append(y - 1)
            for h in heights:
                cell = x, h, z
                name = f"{group}[{i}]"
                if cell in cells:
                    hits.append((cell, cells[cell], name))
                cells[cell] = name
    return hits


def verify(root):
    """Run again after route regeneration, including the new patrol points."""
    root = Path(root)
    data = _read(root)
    list(_links(data))
    list(_book_pages(root, data["jiulong"]))
    hits = _collisions(data)
    if hits:
        raise ValueError(f"{len(hits)} overlapping pins including {hits[:5]}")


def transform(src, dst, warp):
    """Apply an integer XZ map to a *copy* of res. Return counts and overlaps.

    The caller handles the world itself and should run verify(dst) after
    replacing paths and patrols. Only horizontal translation is assumed
    within each intact building. Basement signs and all Y values stay put.
    """
    src, dst = Path(src).resolve(), Path(dst).resolve()
    if src == dst:
        raise ValueError("Use a separate copy of res for the folded map")
    data = _read(src)
    plan = data["jiulong"]
    links = list(_links(data))
    pages = list(_book_pages(src, plan))

    @cache
    def move(x, z):
        a, b = warp(x, z)
        return index(a), index(b)

    counts = {}
    for kind, rows in _groups(data):
        counts[kind] = len(rows)
        for pin in rows:
            if kind == "signs" and pin["y"] < 50:
                continue
            pin["x"], pin["z"] = move(pin["x"], pin["z"])

    for pin, ref in links:
        if "center" in ref:
            ref["center"] = list(_xyz(pin))
        else:
            ref["x"], ref["y"], ref["z"] = _xyz(pin)
    for routes in (plan["paths"], data["specialpaths"]):
        for path in routes:
            for point in path:
                point[:] = move(*point)

    for name, values in data.items():
        (dst / (name + ".json")).write_bytes(_encode(name, values))
    for page, raw, old, pin in pages:
        (dst / page).write_bytes(raw.replace(old, _label(pin).encode()))
    return dict(counts=counts, book_pages=len(pages), references=len(links),
                collisions=_collisions(data))
