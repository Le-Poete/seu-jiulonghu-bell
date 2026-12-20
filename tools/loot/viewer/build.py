"""Generate the local viewer from the current production resource pack."""
from pathlib import Path
import base64
import json

HERE = Path(__file__).resolve().parent
BASE = HERE.parents[2]/"res/assets/seuraid"
DEST = HERE/"九龙湖_藏品展台_2.2.html"
names = json.loads((BASE/"lang/zh_cn.json").read_bytes())


def model(name):
    states = json.loads((BASE/f"blockstates/{name}.json").read_bytes())["variants"]
    parts, hinges, angles = [], [], []
    for stage in range(4):
        k = states[f"facing=north,stage={stage}"]["model"].split(":")[1]
        data = json.loads((BASE/f"models/{k}.json").read_bytes())
        assert data["textures"]["case"] == "seuraid:block/"+name
        geometry = data["elements"]
        hinge = [part.pop("rotation",None) for part in geometry]
        if not stage:
            assert not any(hinge)
            parts = geometry
            angles.append(0)
            continue
        assert geometry == parts
        active = {q.pop("angle") for q in hinge if q}
        assert len(active) == 1
        angles.append(active.pop())
        if stage == 1:
            hinges = hinge
        assert hinge == hinges
    for p,h in zip(parts,hinges):
        if h:
            p["hinge"] = h
        for f in p["faces"].values():
            assert f.pop("texture") == "#case" and f.get('rotation',0) in (0,180)
    texture = (BASE/f"textures/block/{name}.png").read_bytes()
    print(name,len(parts),angles)
    return dict(key=name,name=names["block.seuraid."+name],parts=parts,steps=angles,
                texture="data:image/png;base64,"+base64.b64encode(texture).decode())

vaults = [model(k) for k in ("dispatch","strongbox","suitcase","instrument","locker13")]
page = (HERE/"viewer.template").read_text("utf8")
payload = json.dumps(vaults,ensure_ascii=False,separators=(",",":"))
assert "</script" not in payload.lower()
DEST.write_bytes(page.replace("__VAULTS__",payload).encode())
print(DEST,DEST.stat().st_size)
