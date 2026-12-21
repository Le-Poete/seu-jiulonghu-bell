"""Rebuild in-game guidance from a *folded* Y65 walking grid.

Call rebuild(res, field, x0, z0, warp, terrain=None) after applying the point
transform.  field[z-z0, x-x0] is 0 for blocked, 1 for walkable, 2 for pavement.
The old, decimated lines are never used to infer walkability.  Requires NumPy,
SciPy and the same Java 25 JDK as rebuild.py.
"""
from pathlib import Path
import json
import subprocess
import tempfile

import numpy as np
from scipy import ndimage

PAIRS = ((0, 1), (2, 3), (4, 5), (6, 5))
HUBS = ((-50, 540), (-472, 38))


def _read(p):
    return json.loads(p.read_bytes())


def _write(p, obj):
    p.write_text(json.dumps(obj, ensure_ascii=False, separators=(",", ":")) + "\n",
                 encoding="utf8", newline="\n")


def _xz(pin):
    return pin["x"], pin["z"]


def collision_grid(res, plan, field, x0, z0):
    """Exclude furniture, loot and temporary containers even before syncSites."""
    walk = np.asarray(field)
    if walk.ndim != 2 or not walk.size:
        raise ValueError("Expected [z, x] ground mask")
    walk = np.where(walk > 0, 1 + (walk == 2).astype(np.uint8), 0)
    h, w = walk.shape
    extras = list(plan["loot"])
    for name in ("laptop_sites", "vault_sites", "interiors", "container_sites"):
        path = Path(res) / (name + ".json")
        if path.is_file():
            data = _read(path)
            extras.extend(data["sites"] if isinstance(data, dict) else data)
    for p in extras:
        i, j = p["x"] - x0, p["z"] - z0
        if 65 <= p["y"] <= 66 and 0 <= i < w and 0 <= j < h:
            walk[j, i] = 0
    return walk


def connectivity(plan, field, x0, z0, warp):
    """Find the component of the first spawn point and audit task triggers."""
    h, w = field.shape
    labels, _ = ndimage.label(field > 0)
    x, z = _xz(plan["ends"][0])
    if not (0 <= x-x0 < w and 0 <= z-z0 < h and labels[z-z0, x-x0]):
        raise ValueError(f"First departure point is blocked at {x}, {z}")
    open_area = labels == labels[z-z0, x-x0]
    issues = []

    def check(name, x, z, radius, y=65):
        i, j = x-x0, z-z0
        i0, j0 = max(0, i-radius), max(0, j-radius)
        i1, j1 = min(w, i+radius+1), min(h, j+radius+1)
        if i0 < i1 and j0 < j1:
            v, u = np.nonzero(open_area[j0:j1, i0:i1])
            if ((u+i0-i)**2 + (v+j0-j)**2 + (y-65)**2 <= radius**2).any():
                return
        issues.append({"id": name, "x": int(x), "z": int(z)})

    for key, radius in (("ends", 0), ("rooms", 14), ("boss", 3), ("roads", 3), ("stops", 6)):
        for n, pin in enumerate(plan[key]):
            check(f"{key}[{n}] {pin['name']}", *_xz(pin), radius, pin["y"])
            if key == "stops":
                check(f"arrival[{n}]", pin["x"], pin["z"]+2, 0)
    check("stage", *_xz(plan["stage"]), 9)
    check("stadium", *warp(1900, -246), 39)
    for j, hub in enumerate(HUBS):
        check(f"hub[{j}]", *warp(*hub), 0)
    for i, pin in enumerate(((-68, 536), (-32, 536), (-50, 557),
                             (-472, 29), (-472, 18), (-472, 7))):
        check(f"pad[{i}]", *warp(*pin), 1)
    return open_area, issues


# Narrow corridors are allowed but disfavoured. Diagonal moves require both
# orthogonal neighbours to be clear. A zero-padded boundary prevents wraparound.
# Compile once per build, not once per query. No compiled tools ship in the jar.
_SOLVER = r"""
import java.io.*;
import java.util.*;

class GuidePaths {
    static int w;
    static byte[] f;
    static int[] g;
    static byte[] parent;
    static int[] steps;
    static int estimate(int a, int b) {
        int dx=Math.abs(a%w-b%w), dz=Math.abs(a/w-b/w);
        return Math.max(dx,dz)*10 + Math.min(dx,dz)*4;
    }
    record Node(int p, int g, int score) implements Comparable<Node> {
        public int compareTo(Node b) {
            if (score != b.score) return score - b.score;
            if (g != b.g) return b.g - g;
            return p - b.p;
        }
    }
    static void solve(int start, int target) {
        if(f[start]==0 || f[target]==0) throw new IllegalArgumentException("Blocked waypoint");
        Arrays.fill(g,Integer.MAX_VALUE);
        PriorityQueue<Node> q=new PriorityQueue<>();
        g[start]=0;
        q.add(new Node(start,0,estimate(start,target)));
        while(!q.isEmpty()){
            Node b=q.remove();
            int p=b.p;
            if(g[p]!=b.g) continue;
            if(p==target) break;
            for(int k=0;k<8;k++){
                int j=p+steps[k];
                if(f[j]==0) continue;
                if(k>=4 && (f[p+steps[k-4]]==0 || f[p+steps[(k-3)%4]]==0)) continue;
                int cost=b.g+(k>=4?14:10)+(f[j]<3?5:0)+(f[j]%3==1?1:0);
                if(cost<g[j]){
                    g[j]=cost;
                    parent[j]=(byte)k;
                    q.add(new Node(j,cost,cost+estimate(j,target)));
                }
            }
        }
        if(g[target]==Integer.MAX_VALUE) throw new IllegalStateException("Disconnected route");
        StringBuilder line=new StringBuilder();
        for(int j=target; j!=start; j-=steps[parent[j]]) line.append(j).append(' ');
        System.out.println(line.append(start));
    }
    public static void main(String[] args) throws IOException {
        w=Integer.parseInt(args[0]);
        f=System.in.readAllBytes();
        g=new int[f.length];
        parent=new byte[f.length];
        steps=new int[]{-1,-w,1,w,-1-w,1-w,1+w,-1+w};
        for(int i=1;i<args.length;i+=2)
            solve(Integer.parseInt(args[i]),Integer.parseInt(args[i+1]));
    }
}
"""


def _solve(grid, queries, x0, z0):
    padded = np.pad(grid, 1)
    h, w = padded.shape
    args = []
    for pair in queries:
        for x, z in pair:
            i, j = x - x0 + 1, z - z0 + 1
            if not (0 < i < w-1 and 0 < j < h-1 and padded[j, i]):
                raise ValueError(f"Blocked guide endpoint {x}, {z}")
            args.append(str(j*w+i))
    with tempfile.TemporaryDirectory() as tmp:
        source = Path(tmp) / "GuidePaths.java"
        source.write_text(_SOLVER, encoding="utf8")
        run = subprocess.run(["java", "-Xmx1g", str(source), str(w), *args],
                             input=padded.tobytes(), stdout=subprocess.PIPE, check=True)
    results = []
    for pair, line in zip(queries, run.stdout.splitlines(), strict=True):
        v = np.fromstring(line, dtype=np.int64, sep=" ")[::-1]
        p = np.column_stack((v % w + x0-1, v // w + z0-1))
        if not np.array_equal(p[[0,-1]], pair) or len(p) < 2:
            raise ValueError(f"Guide endpoint mismatch for {pair}")
        x, z = p[:,0]-x0, p[:,1]-z0
        d = np.abs(np.diff(p, axis=0))
        if not ((d.max(axis=1)==1).all() and grid[z,x].all() and
                grid[z[1:],x[:-1]].all() and grid[z[:-1],x[1:]].all()):
            raise ValueError(f"Guide passes through an obstacle for {pair}")
        results.append(p)
    return results


def _anchors(points, grid, x0, z0, stride):
    """Keep every short guide segment clear, even near a one-block doorway."""
    def clear(start, stop):
        x, z = start
        dx, dz = stop[0]-x, stop[1]-z
        n = max(abs(dx), abs(dz))
        if not n:
            return False
        ox, oz = x-x0, z-z0
        for j in range(1, n+1):
            u, v = x-x0+round(dx*j/n), z-z0+round(dz*j/n)
            if not (grid[v,u] and grid[v,ox] and grid[oz,u]):
                return False
            ox, oz = u, v
        # Sweep the player's 0.6-wide hitbox along the entire shortcut.
        for j in range(n*10+1):
            u=x-x0+.5+dx*j/(n*10)
            v=z-z0+.5+dz*j/(n*10)
            a,b=int(u-.35),int(u+.35)
            r,s=int(v-.35),int(v+.35)
            if not (grid[r,a] and grid[r,b] and grid[s,a] and grid[s,b]):
                return False
        return True

    p = points.tolist()
    result = [p[0]]
    i = 0
    while i < len(p)-1:
        j = min(len(p)-1, i+stride)
        while j > i+1 and not clear(p[i], p[j]):
            j -= 1
        result.append(p[j])
        i = j
    return result


def _refresh_patrols(plan, lines):
    """Retain building encounters. Replace only the outdoor route waves."""
    fixed = [e for e in plan["enemies"] if e["kind"] != "route"]
    placed = []
    reserved = {_xz(p) for kind in ("loose", "rooms", "signs", "roads") for p in plan[kind]}
    reserved.add(_xz(plan["stage"]))
    avoid = [(*_xz(pin), r*r) for key, r in (("ends", 92), ("boss", 40), ("stops", 27))
             for pin in plan[key]]
    avoid.extend((*_xz(pin), 29*29) for pin in fixed)
    for line in lines:
        points = line.tolist()
        for i in range(150, len(points)-130, 125):
            for delta in (0, 10, -10, 20, -20, 30, -30):
                x, z = points[i+delta]
                if (x, z) in reserved:
                    continue
                if all((x-a)**2+(z-b)**2 >= d2 for a,b,d2 in avoid):
                    placed.append(dict(x=x, y=65, z=z, name="", kind="route"))
                    avoid.append((x, z, 60**2))
                    break
    plan["enemies"] = fixed + placed
    return len(placed)


def _length(line):
    delta = np.diff(line, axis=0)
    return float(np.hypot(delta[:,0], delta[:,1]).sum())


def _access(res, plan, area, x0, z0):
    """Find a connected standing tile within two blocks in XZ.

    A proximity check, not a raycast or a stair test. Count each physical
    source only once, rather than also counting its container_sites aliases.
    """
    h, w = area.shape
    visited, upper, missing = 0, 0, []
    offsets = [(i,j) for i in range(-2,3) for j in range(-2,3) if i*i+j*j <= 4]
    for key in ("loot", "loose", "laptop_sites", "vault_sites"):
        if key not in plan and not (res/(key+".json")).is_file():
            continue
        pins = plan[key] if key in plan else _read(res/(key+".json"))
        for k, pin in enumerate(pins):
            if pin["y"] > 67:
                upper += 1
                continue
            x, z = _xz(pin)
            visited += 1
            if not any(0 <= x-x0+i < w and 0 <= z-z0+j < h and area[z-z0+j,x-x0+i]
                       for i,j in offsets):
                missing.append({"id": f"{key}[{k}]", "x": x, "z": z})
    return {"checked": visited, "reachable": visited-len(missing),
            "upper": upper, "missing": missing}


def rebuild(res, field, x0, z0, warp, terrain=None):
    """Regenerate guides and return full walking distances in Minecraft blocks.

    main follows PAIRS. special is the 7 routes from each event centre, in
    Bell.guide order. A disconnected main or special destination fails the build.
    Other unreachable task/arrival points appear in issues for an explicit review.
    Optional terrain is a *new* output directory relative to the current caller.
    """
    res = Path(res)
    plan = _read(res/"jiulong.json")
    walk = collision_grid(res, plan, field, x0, z0)
    area, issues = connectivity(plan, walk, x0, z0, warp)
    if any(item["id"].startswith(("ends[", "hub[")) for item in issues):
        raise ValueError(f"Unreachable destination(s) on folded terrain: {issues}")
    walk[~area] = 0
    grid = walk.copy()
    grid[ndimage.minimum_filter(walk, 3, mode="constant") > 0] += 3

    ends = [_xz(p) for p in plan["ends"]]
    if len(ends) != 7 or len(set(ends)) != 7:
        raise ValueError("Expected seven distinct exits")
    regular = [(ends[a], ends[b]) for a,b in PAIRS]
    events = [(warp(*hub), end) for hub in HUBS for end in ends]
    lines = _solve(grid, regular+events, x0, z0)
    main, special = lines[:4], lines[4:]
    plan["paths"] = [_anchors(p, grid, x0, z0, 8) for p in main]
    guides = [_anchors(p, grid, x0, z0, 6) for p in special]
    report = {
        "main": [_length(p) for p in main],
        "special": [_length(p) for p in special],
        "issues": issues,
        "access": _access(res, plan, area, x0, z0),
        "patrols": _refresh_patrols(plan, main),
        "origin": [int(x0), int(z0)],
        "shape": list(grid.shape),
    }

    if terrain is not None:
        out = Path(terrain)
        out.mkdir(parents=True, exist_ok=True)
        np.save(out/"field.npy", walk)
        grid.tofile(out/"map.bin")
        for i, p in enumerate(main):
            np.savetxt(out/f"path{i}.txt", p, fmt="%d")
        for i, p in enumerate(special):
            np.savetxt(out/f"special{i}.txt", p, fmt="%d")
        access = report["access"]
        _write(out/"access.json", access)
        if len(access["missing"]) > 8:
            report["access"] = {**access, "missing": access["missing"][:8], "full": "access.json"}
        _write(out/"report.json", report)
    _write(res/"jiulong.json", plan)
    _write(res/"specialpaths.json", guides)
    return report
