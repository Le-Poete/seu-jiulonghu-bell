"""Check two-block headroom and step-height connectivity inside the library."""
import json,numpy as np
from collections import deque
from districts import OZ,OX

def check(res,nav):
    state=json.loads((nav/'palette.json').read_bytes())
    h=np.load(nav/'surface.npy',mmap_mode='r')
    walk=np.load(nav/'field.npy')
    field=h[-OZ-143:-OZ+109,-OX-145:-OX+146,:].copy()
    j=json.loads((res/'jiulong.json').read_bytes())
    for p in j['loot']+j['loose']+json.loads((res/'interiors.json').read_bytes())+json.loads((res/'vault_sites.json').read_bytes())+json.loads((res/'laptop_sites.json').read_bytes()):
        if abs(p['x'])<140 and -141<p['z']<108 and 65<=p['y']<=79:
            field[143+p['z'],p['x']+145,p['y']-64]=1
    air=field==0
    floor=np.array([i>0 and not any(f in s.split('[')[0] for f in ['leaves','_wall','water','slab','pane','fence','bars']) for i,s in enumerate(state)])[field]
    ok=floor[:,:,:-2] & air[:,:,1:-1] & air[:,:,2:]
    sources=np.nonzero(ok[:,:,0] & (walk[-OZ-143:-OZ+109,-OX-145:-OX+146]!=0))
    a=np.zeros(ok.shape,bool)
    a[sources[0],sources[1],0]=1
    q=deque((int(r),int(c),0)for r,c in zip(*sources))
    while q:
        r,c,y=q.popleft()
        for i,k in ((r-1,c),(r+1,c),(r,c+1),(r,c-1)):
            if not (0<=i<len(ok) and 0<=k<ok.shape[1]):continue
            for dy in (0,1,-1):
                u=y+dy
                if 0<=u<14 and not a[i,k,u]and ok[i,k,u]:
                    if dy==1 and not air[r,c,y+3] or dy==-1 and not air[i,k,u+3]:continue
                    a[i,k,u]=1;q.append((i,k,u))
    total=0;missing=[]
    for p in j['loot']+j['loose']:
        # Other campuses have their own stair and loot adjacency audit.
        if p['y']<68 or not (-145<=p['x']<=145 and -143<=p['z']<=108):continue
        total+=1
        x,z=p['x'],p['z']
        if not a[143+z-2:143+z+3,145+x-2:145+x+3,10].any():missing.append([x,z])
    return dict(upstairs=total,missing=missing)
if __name__=='__main__':
    import sys
    from pathlib import Path
    d=Path(sys.argv[1])
    print(check(d/'res',d/'nav'))
