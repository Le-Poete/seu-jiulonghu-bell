"""End-to-end validator for SEU Bell v2/3.1 data schemas, Java Record contracts,
60-room remapping, and legacy story compatibility.

Run:
    python -B tools/loot/verify_v2.py
"""
from __future__ import annotations

import json
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "res"
V2_JAVA = ROOT / "production/v2"


def check_cmd(cmd: list[str]):
    res = subprocess.run(cmd, cwd=ROOT, capture_output=True, text=True, encoding="utf-8")
    if res.returncode != 0:
        raise AssertionError(f"Command failed: {cmd}\n{res.stdout}\n{res.stderr}")
    print("[PASS]", " ".join(cmd))


def check_java_record_fields(java_file: Path, record_name: str, json_keys: set[str], optional: set[str] = set()):
    src = java_file.read_text(encoding="utf-8")
    m = re.search(rf"record\s+{record_name}\s*\(([^)]+)\)", src, re.S)
    assert m, f"Missing record {record_name} in {java_file.name}"
    raw_params = m.group(1)
    # Remove generics like Map<String, Double> before splitting by comma
    cleaned = re.sub(r"<[^>]+>", "", raw_params)
    java_fields = set()
    for part in cleaned.split(","):
        toks = part.strip().split()
        if toks:
            java_fields.add(toks[-1])
    missing_in_java = json_keys - java_fields - optional
    assert not missing_in_java, f"{java_file.name}:{record_name} missing JSON fields: {missing_in_java}"


def main():
    # 1. Run repo built-in & new schema checkers
    check_cmd([sys.executable, "-B", "story/build.py", "--check"])
    check_cmd([sys.executable, "-B", "tools/loot/build_catalog_v2.py", "--check"])
    check_cmd([sys.executable, "-B", "tools/loot/remap60.py", "--check"])

    # 2. Load JSON schemas
    catalog = json.loads((RES / "catalog.json").read_text(encoding="utf-8"))
    containers = json.loads((RES / "containers.json").read_text(encoding="utf-8"))
    keyrooms = json.loads((RES / "keycard_rooms.json").read_text(encoding="utf-8"))
    contacts = json.loads((RES / "contacts_economy.json").read_text(encoding="utf-8"))
    sites = json.loads((RES / "container_sites.json").read_text(encoding="utf-8"))

    # 3. Verify JSON <-> Java Record contract parity (prevents Gson silent null mismatches)
    all_item_keys = set().union(*(it.keys() for it in catalog["items"]))
    check_java_record_fields(V2_JAVA / "ItemCatalog.java", "ItemDef", all_item_keys)
    check_java_record_fields(V2_JAVA / "ItemCatalog.java", "SeriesDef", set(next(iter(catalog["series"].values())).keys()))
    check_java_record_fields(V2_JAVA / "ItemCatalog.java", "SetDef", set(catalog["sets"][0].keys()))
    all_leg_keys = set().union(*(r.keys() for r in catalog["legacyMigration"]))
    check_java_record_fields(V2_JAVA / "ItemCatalog.java", "LegacyRule", all_leg_keys)

    all_fam_keys = set().union(*(f.keys() for f in containers["families"]))
    check_java_record_fields(
        V2_JAVA / "ContainerCore.java", "FamilyDef", all_fam_keys,
        optional={"carryPulseTicks", "darknessTicks"},
    )
    check_java_record_fields(V2_JAVA / "ContainerCore.java", "KeycardRoomDef", set(keyrooms["rooms"][0].keys()))
    check_java_record_fields(V2_JAVA / "ContactEconomy.java", "ContactDef", set(contacts["contacts"][0].keys()))
    check_java_record_fields(V2_JAVA / "ContactEconomy.java", "ExchangeOffer", set(contacts["contacts"][0]["exchanges"][0].keys()))
    print("[PASS] JSON <-> Java Record schema parity verified across all 5 v2 modules")

    # 4. Cross-referential & gameplay invariant assertions
    item_map = {x["key"]: x for x in catalog["items"]}
    fam_ids = {f["id"] for f in containers["families"]}

    # Every site family exists in containers.json
    for s in sites["sites"]:
        assert s["family"] in fam_ids, f"Unknown family in site {s['id']}: {s['family']}"

    # Every keycard room references a valid KEYCARD with matching roomId and durability
    for kr in keyrooms["rooms"]:
        kc = item_map[kr["keycardKey"]]
        assert kc["domain"] == "KEYCARD"
        assert kc["extra"]["roomId"] == kr["roomId"]
        assert kc["extra"]["maxUses"] == kr["maxUses"]
        # Confirm room actually contains locked containers in container_sites.json
        room_sites = [s for s in sites["sites"] if s["roomId"] == kr["roomId"] and s["lockedRoom"]]
        assert len(room_sites) >= 3, f"Locked room {kr['roomId']} has too few containers"

    # Every collection set has >= 3 collectible members
    for st in catalog["sets"]:
        members = [x for x in catalog["items"] if x["setId"] == st["id"]]
        assert len(members) >= 3, f"Set {st['id']} has too few members: {len(members)}"

    # Confirm consumables NEVER enter collectibles & every legacy ID 0..317 is migrated
    for it in catalog["items"]:
        if it["domain"] == "CONSUMABLE":
            assert it["displayMode"] == "none"
            assert it["series"] == ""
    assert [r["legacyId"] for r in catalog["legacyMigration"]] == list(range(318))

    # Confirm every contact has at least 2 valid exchanges and 1 storyUnlock
    assert len(contacts["contacts"]) == 8
    for c in contacts["contacts"]:
        assert len(c["exchanges"]) >= 2
        assert c["storyUnlock"]["rank"] == 3
        for ex in c["exchanges"]:
            assert ex["itemKey"] in item_map
            assert ex["cashFallback"] >= max(ex["valuePoints"],item_map[ex["itemKey"]]["price"])

    ids = json.loads((RES/"gallery_ids.json").read_bytes())
    assert len(ids) == len(set(ids)) == 167
    assert all(item_map[k]["domain"] == "COLLECTIBLE" for k in ids[:125])
    assert all(item_map[k]["domain"] != "COLLECTIBLE" for k in ids[125:])
    assert {x["key"] for x in catalog["items"] if x["legacyId"] is None} <= set(ids)
    assert len({(p["x"], p["y"], p["z"]) for p in sites["sites"]}) == len(sites["sites"])
    for i,k in enumerate(ids[:125],1):
        assert k.startswith(f"c{i:03d}_"), "Keep published collection IDs stable"
    for k in ids:
        item = item_map[k]
        legacy = item["legacyId"]
        icon = "gallery/"+k if legacy is None or (item.get("extra") or {}).get("maxUses") else f"p{legacy:03d}"
        assert (RES / "assets/seuraid/items" / (icon+".json")).is_file(), icon

    print("[PASS] All cross-schema, room, keycard, set, migration, and rebuild invariants verified!")


if __name__ == "__main__":
    main()
