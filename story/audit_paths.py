"""Static walkability of 1.6's original four routes, without using a bus or shortcuts.

map.bin is the ground-floor traversability mask built in work/paths.py.
Distances are a conservative four-neighbour walk via one common witness tile.
The two reading rooms at Y75 are tested only for a 15-block proximity trigger.
"""
from array import array
from collections import deque
from pathlib import Path
import json
import math

HERE=Path(__file__).resolve().parent
V=HERE.parent
MAP=json.loads((V/'res/jiulong.json').read_text(encoding='utf8'))
G=(V/'terrain/map.bin').read_bytes()
W,H=4608,3584
assert len(G)==W*H
PAIRS=((0,1),(2,3),(4,5),(6,5))

def pos(x,z):
    assert 0<=x+2048<W and 0<=z+1536<H
    return (z+1536)*W+x+2048

def witnesses():
    for key in ('ends','stops','rooms','roads','boss'):
        for j,p in enumerate(MAP[key]):
            yield f'{key}{j}',p,{'rooms':15,'roads':3,'boss':3,'stops':7,'ends':0}[key]
    yield 'stadium',dict(x=1900,y=65,z=-246,name='桃园田径场'),75
    yield 'stage',MAP['stage'],10

def tile(p,radius):
    y=p['y']-65
    for bound in [0,1,3,radius]:
        if bound>radius: continue
        candidates=[]
        for dx in range(-bound,bound+1):
            for dz in range(-bound,bound+1):
                d=y*y+dx*dx+dz*dz
                i=pos(p['x']+dx,p['z']+dz)
                if d<=radius**2 and G[i]: candidates.append((d,i))
        if candidates: return min(candidates)[1]
    raise ValueError(f"No reachable tile for {p}")

def distances(start,points):
    # A border avoids row wrapping and negative array indices.
    f=bytearray(G)
    f[:W]=f[-W:]=bytes(W)
    f[::W]=f[W-1::W]=bytes(H)
    f[start]=0
    q=deque([start])
    d=array('H',[0])*len(f)
    seen=set(points)
    for i in seen: f[i]=253
    seen.discard(start)
    f[start]=0
    left=len(seen)
    while left and q:
        i=q.popleft()
        k=d[i]+1
        for j in (i-1,i+1,i-W,i+W):
            v=f[j]
            if not v: continue
            if v==253: left-=1
            f[j]=0
            d[j]=k
            q.append(j)
    assert left==0,left
    return {i:d[i] for i in seen|{start}}

def audit():
    pins=list(witnesses())
    point={k:tile(p,r) for k,p,r in pins}
    ds=[]
    for j in range(len(MAP['ends'])):
        ds.append(distances(point[f'ends{j}'],point.values()))
        print(f'已核对起点 {j}',flush=True)
    worst=[]
    for k,p,r in pins:
        i=point[k]
        steps,route=min((ds[a][i]+ds[b][i],j) for j,(a,b) in enumerate(PAIRS))
        worst.append((steps,k))
        print(f"{k:10s} {p['name']}  路线 {route}  {steps} 格  按4.1格/秒约 {math.ceil(steps/4.1)} 秒")
        # Travel includes the full walk across the campus. Budget 45 s for
        # room activities and extraction, and 130 s for bosses.
        assert steps/4.1+(130 if k.startswith("boss") else 45)<1200,(k,steps)
    for j,(a,b) in enumerate(PAIRS):
        print('直达',j,ds[a][point[f'ends{b}']])
    print('最远经停',max(worst))
    # The first two activities can coexist, one from each of two event pairs.
    # Prove at least one feasible pair for campus=2 on a regular route.
    d0=distances(point['rooms26'],[point['rooms18']])
    via=d0[point['rooms18']]
    ok=[]
    for a,b in PAIRS:
        for i,j in [(a,b),(b,a)]:
            eta=ds[i][point['rooms26']]
            total=eta+via+ds[j][point['rooms18']]
            if eta/4.1<470 and total/4.1<1130: ok.append((i,j,eta,total))
    assert ok,'早八与百团大战需同局可达'
    print('早八与百团大战可同局',ok)
    return 0

if __name__=='__main__':
    raise SystemExit(audit())
