"""Spatially varying seam removal with exact translations for gameplay islands."""
import json
import numpy as np
from scipy import ndimage as nd
from anvil import X0,Z0,W,H
import points
OX,OZ=-816,-688
NX,NZ=1920,1504
OPS=[(-50,540),(-68,536),(-32,536),(-50,557),(-472,38),(-472,29),(-472,18),(-472,7)]
# The lake and the teaching blocks retain extra depth. Large tracts of forest,
# practice fields, the outer ring road and the plaza lose the most space.
AX=[(X0,OX),(-1360,-693),(-1060,-536),(-876,-467),(-623,-307),(-540,-285),(-415,-208),(-205,-136),(-96,-91),(0,0),(96,91),(235,146),(607,233),(954,431),(1108,476),(1380,641),(1680,807),(2020,942),(2303,1103)]
AZ=[(Z0,OZ),(-1200,-560),(-950,-431),(-820,-396),(-543,-276),(-260,-186),(-150,-139),(-89,-85),(0,0),(94,90),(252,163),(419,221),(560,270),(715,309),(1000,459),(1150,539),(1410,594),(1514,659),(1823,815)]

def masks(src):
    protected=np.zeros((H,W),bool)
    def block(x,z,w,h):
        protected[z-Z0-h:z-Z0+h+1,x-X0-w:x-X0+w+1]=True
    groups=points._read(src)
    radii={'boss':(11,11),'rooms':(10,8),'stage':(17,14),'ends':(10,9),
           'stops':(8,5),'roads':(5,5),'enemies':(1,1),'signs':(2,2)}
    for group,rows in points._groups(groups):
        for p in rows:
            if p['y']<48 or group=='enemies' and p['kind']=='route':continue
            block(p['x'],p['z'],*radii.get(group,(2,2)))
    block(-50,542,23,21)
    block(-472,22,6,23)
    block(1900,-246,8,8)
    block(0,202,5,5)
    # Library staircase and the two gallery levels
    block(0,-5,72,82)
    return protected

def bend(rows,cols,across):
    # Slide the two clusters on opposite sides of the reading hall inward.
    # A change of direction at the lake forms a diagonal seam across the lawn.
    if across:
        offset=np.interp(rows,[-1504,-1150,-930,-700,-472,-220,40,258,550,825,1090,1470,1823],
                         [0,-9,-22,14,57,45,0,0,-25,8,20,-6,0])
        drift=np.interp(cols,[-1664,-1300,-600,-370,-95,96,280,690,990,1700,2303],
                             [0,.45,1,.97,0,0,-.62,-.92,-.63,-.12,0])
        return offset*drift
    offset=np.interp(rows,[-816,-680,-480,-290,-160,-60,75,144,317,458,625,781,955,1103],
                          [0,-6,-32,-15,0,0,0,-7,-44,-22,-52,-38,-4,0])
    drift=np.interp(cols,[-1504,-990,-290,95,280,600,980,1350,1823],
                         [0,.77,.75,1,.35,-.2,-.28,.08,0])
    return offset*drift

def limit(origin,knots,mask,n):
    # Components have a single displacement. Solve the minimum separation
    # constraints on every scanline, then diffuse the offsets into open space.
    h,w=mask.shape
    lbl,cnt=nd.label(mask,np.ones((3,3)))
    x=np.arange(w,dtype=np.int32)
    curve=np.interp(x+origin,*zip(*knots))-knots[0][1]
    base=x-curve
    bounds=nd.find_objects(lbl)
    ideal=np.array([0]+[base[(v[1].start+v[1].stop-1)//2] for v in bounds])
    offset=lambda y,x:bend(y+(Z0 if origin==X0 else OX),x+origin,origin==X0)
    ideal[1:]-=offset(np.array([(v[0].start+v[0].stop)//2 for v in bounds]),np.array([(v[1].start+v[1].stop)//2 for v in bounds]))
    distance={}
    for line in lbl:
        a=np.flatnonzero(line)
        if len(a)==0:continue
        left=np.flatnonzero(np.diff(a)>1)
        for i,j in zip(a[left],a[left+1]):
            p,q=line[i],line[j]
            if p==q:continue
            distance[p,q]=min(distance.get((p,q),w),max(0,int(j-i)-max(3,int((j-i)*.19))))
    u=np.array([p for p,q in distance]);v=np.array([q for p,q in distance]);d=np.array(list(distance.values()))
    lo=ideal.copy();hi=ideal.copy()
    for _ in range(cnt):
        old=lo.copy(),hi.copy()
        np.minimum.at(lo,v,lo[u]+d);np.minimum.at(lo,u,lo[v])
        np.maximum.at(hi,u,hi[v]-d);np.maximum.at(hi,v,hi[u])
        if np.array_equal(old[0],lo) and np.array_equal(old[1],hi):break
    s=np.rint((lo+hi)/2).astype(np.int32)
    assert ((s[v]-s[u]>=0)&(s[v]-s[u]<=d)).all()
    # Blend at a coarse spacing. Rigid islands then constrain their
    # surroundings by upper and lower bounds on the number of seams.
    y1,x1=np.nonzero(mask)
    delta=s[lbl[y1,x1]]-base[x1]+offset(y1,x1)
    hh,ww=(h+3)//4,(w+3)//4
    bins=y1//4*ww+x1//4
    accum=lambda values:np.bincount(bins,values,minlength=hh*ww).astype('f').reshape(hh,ww)
    diff=accum(delta)
    weight=accum(None)
    bias=np.zeros(mask.shape,'f')
    for sigma,coef in ((5,0.6),(1.7,0.4)):
        cell=nd.gaussian_filter(diff,sigma)/(.1+nd.gaussian_filter(weight,sigma))
        bias+=nd.zoom(cell,4,order=1)[:h,:w]*coef
    target=np.empty((h,w),np.int16)
    for start in range(0,h,128):
        r=slice(start,start+128)
        b=lbl[r]
        a=s[b]
        a[b==0]=-9999
        a[:,0]=0;a[:,-1]=w-n
        forward=np.maximum.accumulate(a,axis=1)
        back=np.maximum.accumulate((a-x)[:,::-1],axis=1)[:,::-1]+x
        low=np.maximum(forward,back)
        a[b==0]=9999;a[:,0]=0;a[:,-1]=w-n
        forward=np.minimum.accumulate(a[:,::-1],axis=1)[:,::-1]
        back=np.minimum.accumulate(a-x,axis=1)+x
        high=np.minimum(forward,back)
        assert np.all(low<=high)
        t=np.clip(np.rint(base+bias[r]-offset(np.arange(start,min(start+128,h))[:,None],x)).astype(np.int32),low,high)
        # Monotone contraction. One source column maps to one destination column.
        t=np.maximum.accumulate(t,axis=1)
        t=np.minimum.accumulate(t-x,axis=1)+x
        assert np.all(t[b>0]==a[b>0])
        target[r]=x-t
    print('islands',cnt,'max offset',round(abs(delta).max()),flush=True)
    return target

def inverse(axis,n,keep,values):
    h,w=axis.shape
    result=np.empty((h,n),np.int16)
    for i in range(h):
        q=axis[i]
        assert q[0]==0 and q[-1]==n-1
        # Prefer walls over empty air when a seam passes through a thin facade.
        a=np.flatnonzero(np.diff(q,prepend=-1))
        end=np.r_[a[1:],w]
        rank=(values[i]+keep[i]*100)*8192+4096-abs(np.arange(w)*2-(a+end-1)[q])
        best=np.maximum.reduceat(rank,a)
        idx=np.empty(n,np.int32)
        ok=rank==best[q]
        idx[q[ok]]=np.flatnonzero(ok)
        assert np.all(idx[q[keep[i]]]==np.flatnonzero(keep[i]))
        result[i]=idx
    return result

def layout(src,cache):
    keep=masks(src)
    vol=np.load(cache/'v4.npy',mmap_mode='r')
    states=json.loads((cache/'states.json').read_bytes())[0]
    def score(v):
        t=v.split('[')[0]
        if t=='air':return 0
        if 'leaves' in t or t.endswith('grass'):return 1
        if t.endswith('log'):return 3
        if 'slab' in t:return 2
        if 'glass' in t:return 6
        return 5
    cost=np.array(list(map(score,states)),np.int32)
    importance=cost[vol[:,:,1]]+cost[vol[:,:,3]]+cost[vol[:,:,9]]
    fx=limit(X0,AX,keep,NX)
    ix=inverse(fx,NX,keep,importance)
    slim=lambda v:np.take_along_axis(v,ix,axis=1).T.copy()
    kept=slim(keep)
    fz=limit(Z0,AZ,kept,NZ)
    iz=inverse(fz,NZ,kept,slim(importance)).T.copy()
    ix=np.take_along_axis(ix,iz,axis=0)
    # Every protected surface column survives, unchanged, with no overlaps.
    z,x=np.nonzero(keep)
    a=fx[z,x]
    b=fz[a,z]
    assert (ix[b,a]==x).all() and (iz[b,a]==z).all()
    np.savez(cache/'mesh.npz',fx=fx,fz=fz,ix=ix,iz=iz,keep=keep[iz,ix])

class Mesh:
    def __init__(self,cache):
        with np.load(cache/'mesh.npz')as m:self.__dict__.update(m)
    def __call__(self,x,z):
        a=int(self.fx[z-Z0,x-X0])
        return a+OX,int(self.fz[a,z-Z0])+OZ
    def fold(self,v):
        return v[self.iz,self.ix]
if __name__=='__main__':
    import sys
    from pathlib import Path
    layout(Path('res'),Path(sys.argv[1]))
