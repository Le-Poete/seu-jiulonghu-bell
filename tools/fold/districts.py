"""Assemble rigid neighbourhoods. No rescaling, stretching or shifting floors separately."""
import json, numpy as np
from scipy import ndimage as nd
from mesh import OX as X,OZ as Z
OX,OZ=-704,-512
NX,NZ=1600,1152
def lawn(v,states):
    lab,_=nd.label(np.array([s.startswith('grass_block')for s in states])[v[:,:,0]])
    ids=[lab[z-Z,x-X] for x,z in [(-220,220),(-70,230),(60,220),(175,220),(130,275)]]
    mask=np.isin(lab,ids)
    assert 0 not in ids and mask.sum()==50575
    return mask

# Each window selects a set of complete buildings by their centre in Alpha 1.
# The final pair is a translation, not a size. Central grounds stay in place.
def shift(x,z):
    if z<-395:
        if x< -500:return (238,453)
        if x<0:return (2,48)
        if x<180 and z<-500:return (-361,137)
        if x<235:return (-258,45)
        if x<413:
            if z<-510:return (-304,147)
            return (-317,176)
        if x<503 and z<-459:return (-605,115)
        if x<700 and z<-465:return (-375,101)
        if x>700 and z<-478:return (-405,107)
    if x<-435 and z<-258:return (130,163)
    if x<-350 and z<-185:return (93,145)
    if x< -490 and z>395:
        if z>=620:return (153,-225)
        return (-14,-265)
    if x< -493 and z>248:return (18,-277)
    if -490<x<-450 and z>460:return (140,-90)
    if -450<=x<-280 and z>390:return (5,-34)
    if -280<=x<180 and z>491:return (0,-111)
    if 185<x<274 and 374<z<490:return (-233,-62)
    if 180<x<430 and z>=505:return (-90,-128)
    if 470<=x<595 and 236<=z<275:return (119,-7)
    if x>=465 and z>=225:
        if x>800 and z>345:return (-395,-42)
        if x>=685 and 225<=z<322:return (-216,-16)
        return (-227,-66)
    if x>=837 and z>=60:return (-160,-32)
    if x>844 and z<0:return (-269,620)
    if x>417 and z<-205:return (-27,3)
    if x>=469 and z<225:return (-30,-8)
    return (0,0)

def features(vol,states,m):
    plants=np.array([s.split('[')[0].endswith(('leaves','_log'))and not s.startswith('stripped') for s in states])
    v=vol[4]
    hard=np.zeros(m.keep.shape,bool)
    for y,a in vol.items():
        if y>=5:hard|=((a!=0)&~plants[a]).any(2)
    hard|=(~plants[v[:,:,9:]]&(v[:,:,9:]!=0)).any(2)
    # Spires and roof overhangs are part of their building.
    building=hard
    lab,n=nd.label(nd.maximum_filter(building,5))
    return (np.bincount(lab.ravel())[lab]>155)&building

def assemble(m,building,grass,debug=False):
    h,w=building.shape
    zz,xx=np.ogrid[Z:Z+h,X:X+w]
    rect=lambda l,t,r,b:(xx>=l)&(xx<=r)&(zz>=t)&(zz<=b)
    core=rect(-283,-125,165,161)|rect(-284,157,201,274)|nd.maximum_filter(grass,11)
    core|=rect(-110,222,110,340)|rect(-273,78,-131,92)
    # Keep the original centreline and the physical sports field.
    sports=rect(861,-316,953,-192)
    solid=core|m.keep|building|sports
    lab,n=nd.label(nd.maximum_filter(solid,5),np.ones((3,3)))
    owner=np.zeros((NZ,NX),np.int32)
    owner_src=np.zeros((h,w),np.int32)
    dzs=np.zeros(n+1,np.int32);dxs=dzs.copy()
    jobs=[]
    for i,(j,k) in enumerate(nd.find_objects(lab),1):
        z,x=np.nonzero((lab[j,k]==i)&solid[j,k])
        if not len(x):continue
        x+=k.start;z+=j.start
        cx=(x.min()+x.max())//2+X;cz=(z.min()+z.max())//2+Z
        rigid=core[z,x].any()
        if rigid:dx,dz=0,0
        else:dx,dz=shift(cx,cz)
        primary=building[z,x].any() or rigid or sports[z,x].any()
        if (cz<-245 and -100<cx<65 and not rigid) or (205<cx<465 and cz>145 and not primary):
            dx,dz=0,0
        jobs.append((0 if rigid else 1 if primary else 2,i,x,z,dx,dz,cx,cz))
    jobs.sort(key=lambda j:(j[0],-len(j[2])))
    for priority,i,x,z,dx,dz,cx,cz in jobs:
        a=x+X+dx-OX;b=z+Z+dz-OZ
        if priority==0:
            assert not owner[b,a].any()
        offx=offz=0
        pad=5 if priority<=1 else 3
        x0,x1=int(a.min()),int(a.max());z0,z1=int(b.min()),int(b.max())
        clip=lambda t,u:(t>=13 and u<NX-13)
        if not (clip(x0,x1)and z0>=13 and z1<NZ-13 and not owner[b,a].any()):
            # Translate whole outlying groups at the former woodlot edges to
            # the nearest free site. Never separate a desk and its electronics.
            shape=np.zeros((z1-z0+1,x1-x0+1),bool)
            shape[b-z0,a-x0]=True
            for radius in (12,48,96,185,300):
                l=max(16,x0-radius);r=min(NX-16,x1+radius+1)
                t=max(16,z0-radius);d=min(NZ-16,z1+radius+1)
                if r-l<shape.shape[1] or d-t<shape.shape[0]:continue
                from scipy.signal import fftconvolve
                collision=fftconvolve((owner[t:d,l:r]!=0).astype('f'),shape[::-1,::-1].astype('f'),mode='valid')
                v,u=np.where(collision<.5)
                if not len(u):continue
                u=u+l-x0;v=v+t-z0
                ix=np.argmin(u*u+v*v)
                offx,offz=int(u[ix]),int(v[ix])
                break
            else:raise ValueError((cx,cz))
            if debug and (priority<=1 and len(x)>80 and max(abs(offx),abs(offz))>10 or max(abs(offx),abs(offz))>100):
                print('offset',i,'big' if priority<=1 else 'site',cx,cz,x1-x0,z1-z0,'change',offx,offz)
        a+=offx;b+=offz
        assert not owner[b,a].any()
        owner_src[z,x]=i
        # Additional margin around relocated loot clusters; consecutive pieces
        # of the same neighbourhood retain the exact pre-cut alignment.
        if pad>0:
            for u in range(-pad,pad+1):
                for v in range(-pad,pad+1):
                    v0,u0=b+v,a+u
                    idx=owner[v0,u0]==0
                    owner[v0[idx],u0[idx]]=-1
        owner[b,a]=i
        dxs[i]=dx+offx;dzs[i]=dz+offz
    owner[owner<0]=0
    return owner,owner_src,dxs,dzs

class Cut:
    def __init__(self,base,cache):
        self.base=base
        with np.load(cache/'cut.npz')as m:
            self.owner,self.dx,self.dz=m['src'],m['dx'],m['dz']
    def __call__(self,x,z):
        a,b=self.base(x,z)
        k=self.owner[b-Z,a-X]
        return int(a+self.dx[k]),int(b+self.dz[k])

def build(vol,states,m,cache,building):
    """Discard unused source columns, edge each block, join its streets."""
    v=vol[4]
    gr=lawn(v,states)
    owner,src,dx,dz=assemble(m,building,gr)
    assert (src[m.keep]>0).all()
    np.savez(cache/'cut.npz',src=src,dx=dx,dz=dz)
    ids={s:i for i,s in enumerate(states)}
    def mat(s):
        if s not in ids:
            ids[s]=len(states);states.append(s)
        return ids[s]
    # Work in the destination grid. Only a narrow, genuine source-side
    # border accompanies each group. Farmland, lawns and forest never enter
    # the gaps. The outside of the new waterfront is at lake level Y63.
    r,c=np.indices(owner.shape,dtype=np.int32)
    x=c+OX;z=r+OZ
    dist,near=nd.distance_transform_edt(owner==0,return_indices=True)
    group=owner[tuple(near)]
    u=np.clip(x-dx[group]-X,0,v.shape[1]-1)
    t=np.clip(z-dz[group]-Z,0,v.shape[0]-1)
    backed=owner>0
    margin=(src[t,u]==0)&(dist<4.25)
    original=margin|backed
    assert np.array_equal(src[t[backed],u[backed]],owner[backed])
    assert np.sum(gr[t,u]&backed)==50575
    deck=nd.distance_transform_edt(np.pad(dist<49,53))[53:-53,53:-53]>34
    deck|=dist<=12
    # Piers have squared corners. Cut water channels leading to open water
    # only. Interior pavement is shared by adjacent buildings.
    deck=nd.binary_fill_holes(deck)
    from scipy.ndimage import maximum_filter
    deck=maximum_filter(deck,3)
    new={}
    for y,a in vol.items():
        b=np.zeros((NZ,NX,16),np.uint16)
        if y==3:
            b[:,:,:11]=mat('stone')
            b[:,:,11:13]=mat('dirt')
            b[:,:,13:]=mat('water[level=0]')
            b[deck,13:]=mat('dirt')
        b[original]=a[t[original],u[original]]
        new[y]=b
    # Keep the exact soil, paving, stage and angled paths of the great lawn.
    yard=gr[t,u]&backed
    keep_lawn=nd.maximum_filter(yard,7)
    a=new[4];floor=a[:,:,0]
    rim=nd.distance_transform_edt(deck)
    coast=(rim>0)&(rim<2.5)&~original
    planted=np.array([s.split('[')[0].endswith(('_leaves','_log')) and not s.startswith('stripped') for s in states])
    # Keep furniture, potted plants and the old colonnades around the clock.
    retain=(m.keep[t,u]&backed)|keep_lawn
    # Never leave half a canopy floating at a cut. Keep low hedges, complete
    # lawn foliage and isolated courtyard specimens rooted on their own pad.
    logs=np.array([s.split('[')[0].endswith('_log') and not s.startswith('stripped') for s in states])
    roots=retain&logs[a[:,:,1]]&logs[a[:,:,2]]&logs[a[:,:,3]]
    canopy=nd.maximum_filter(roots,11)
    allowed=keep_lawn|canopy
    for y in sorted(new):
        if y<4:continue
        foliage=planted[new[y]]
        foliage&=~allowed[:,:,None]
        if y==4:foliage[:,:,:4]&=~retain[:,:,None]
        new[y][foliage]=0
    paving=deck&(~original|np.isin(floor,[mat('grass_block[snowy=false]'),mat('moss_block'),mat('dirt')]))&~yard
    palette=['smooth_stone','stone_bricks','polished_andesite','polished_diorite',
             'light_gray_concrete','andesite','polished_deepslate','gray_concrete',
             'waxed_oxidized_cut_copper','sea_lantern','yellow_terracotta','smooth_quartz']
    q=[mat(s)for s in palette]
    # Paving follows building footprints, never the shape of a lone pickup.
    facade=backed&building[t,u]
    setback=nd.distance_transform_cdt(~facade,metric='chessboard')
    # Clear fragments of former asphalt on cut edges. Preserve the ring
    # around the lawn and the athletic field in their local coordinates.
    old_road=nd.maximum_filter(original&(floor==q[7]),7)
    reserved=keep_lawn|((x>=-305)&(x<=218)&(z>=118)&(z<=356))
    reserved|=(u+X>=861)&(u+X<=953)&(t+Z>=-316)&(t+Z<=-192)&original
    dry=deck&~reserved&~coast&(setback>1)
    paving|=dry&old_road&np.isin(floor,[q[7],q[4],mat('white_concrete'),q[10],mat('yellow_concrete')])
    paving|=dry&(floor==mat('coarse_dirt'))
    # Cooler western walkways and warm sandstone forecourts east of the lake.
    tint=np.where(x<-285,mat('polished_tuff'),np.where(x>211,mat('smooth_sandstone'),q[2]))
    lines=((x%12==0)|(z%12==0))
    pavers=np.where(lines,tint,q[0])
    pavers=np.where(((x%48==1)|(z%48==1))&~lines,q[2],pavers)
    pavers=np.where((x%12==0)&(z%12==0),q[3],pavers)
    pavers=np.where((setback<5)&(setback>0),q[1],pavers)
    pavers=np.where(setback==5,q[2],pavers)
    pavers=np.where((setback==6)&((x+z)%8==0),q[9],pavers)
    floor[paving]=pavers[paving]
    floor[coast]=q[6]
    floor[coast&((x+z)%15==0)]=q[9]
    # Protective quay lip. Retain original entry pads, loot and boss floors.
    a[(rim>=1)&(rim<1.42)&~original,1]=q[8]
    # Join the major arteries with narrow paving strips. These change only
    # streets, never the interior of any building or its loot.
    strips=[(-389,163,-286,163),(206,163,784,163),(-1,338,-1,539),(190,-207,190,152),
            (21,-430,21,-130),(-301,-220,-301,228),(-508,105,-508,332),
            (-458,-130,190,-130),(-288,-184,377,-184),(382,-380,382,-182),
            (-116,-385,-116,-131),(-289,-363,390,-363),(391,-323,816,-323),
            (591,-320,591,-99),(647,-313,647,-113),(464,-91,464,210),
            (459,28,783,28),(-675,119,-307,119),(-402,-26,-402,160),
            (-395,252,-308,252),(-306,346,95,346),(263,287,541,287),
            (405,182,405,425),(249,427,576,427),(143,402,143,479)]
    streets=np.zeros_like(deck)
    for x1,z1,x2,z2 in strips:
        along=(x>=x1-4)&(x<=x2+4)&(z>=z1-4)&(z<=z2+4)&paving&~coast&(setback>4)&~keep_lawn&~retain
        streets|=along
    # Cut pavement to whole cross-sections. End a service lane in a
    # zebra crossing before a plaza, never in a wall or a missing half-lane.
    can_drive=(paving|((floor==q[0])&~retain))&~coast&(setback>4)&~keep_lawn
    can_drive&=~a[:,:,1:4].any(2)
    asphalt=np.zeros_like(deck)
    for x1,z1,x2,z2 in strips:
        horiz=z1==z2
        i0,i1=(x1-OX,x2-OX) if horiz else (z1-OZ,z2-OZ)
        j=z1-OZ if horiz else x1-OX
        access,road,tile=(v if horiz else v.T for v in (can_drive,asphalt,floor))
        lane=slice(j-4,j+5)
        full=access[lane,i0:i1+1].all(0)
        ends=np.flatnonzero(np.diff(np.r_[False,full,False]))+i0
        for left,right in ends.reshape(-1,2):
            if right-left<23:continue
            prev=road[lane,left:right].copy()
            road[lane,left:right]=True
            surface=tile[lane,left:right]
            surface[:]=q[7]
            surface[[0,-1],:]=q[3]
            surface[4,6:-6:9]=q[10]
            surface[4,7:-6:9]=q[10]
            surface[4,8:-6:9]=q[10]
            surface[1:8:2,1:4]=surface[1:8:2,-4:-1]=q[11]
            surface[prev]=q[7]
    # Keep individual street trees in small stone-edged beds, with at least
    # 23 blocks of separation. They never share a canopy or block a doorway.
    safe=(~original)&~streets&(dist>=3)&(dist<7)&(rim>5)&(a[:,:,1]==0)&~keep_lawn
    occupied=np.maximum.reduce([new[y].any(2) if y>4 else a[:,:,1:].any(2)for y in [4,5]])
    clear=nd.maximum_filter(occupied,7)==0
    ok=nd.minimum_filter(safe,3)&clear
    trees=0
    log=mat('oak_log[axis=y]')
    leaf=mat('oak_leaves[distance=7,persistent=true,waterlogged=false]')
    bush=mat('azalea_leaves[persistent=true]')
    for j in range(12,NZ-18,28):
        for i in range(12,NX-18,28):
            zs,xs=np.where(ok[j:j+7,i:i+7])
            if not len(zs):continue
            vj,vi=int(j+zs[len(zs)//2]),int(i+xs[len(zs)//2])
            trees+=1
            floor[vj-1:vj+2,vi-1:vi+2]=q[2]
            floor[vj,vi]=mat('rooted_dirt')
            a[vj,vi,1:6]=log
            a[vj,vi-1,1]=a[vj,vi+1,1]=bush
            for h in (4,5,6,7):
                for f in range(-2,3):
                    for g in range(-2,3):
                        if abs(f)+abs(g)<= (1 if h==7 else 2) and (h>5 or f or g):
                            a[vj+f,vi+g,h]=leaf
    # Covered benches and lights mark long crossings. Leave all source pads
    # and a clear buffer around the entrances and the playable street lanes.
    free=nd.minimum_filter(deck&~original&~streets&(rim>5)&~keep_lawn&~a[:,:,1:10].any(2),7)
    lane=nd.distance_transform_cdt(~streets,metric='chessboard')
    free&=((lane>=4)&(lane<=10))|(dist>=14)
    lamps=shelters=0
    beam=mat('polished_blackstone_bricks')
    plank=mat('spruce_slab[type=bottom,waterlogged=false]')
    strut=mat('stripped_spruce_log[axis=y]')
    for j in range(10,NZ-31,34):
        for i in range(10,NX-31,34):
            ys,xs=np.where(free[j:j+14,i:i+14])
            if not len(xs):continue
            k=len(xs)//2
            y0,x0=j+ys[k],i+xs[k]
            turn=lane[y0,x0-3]<lane[y0-3,x0] or lane[y0,x0+3]<lane[y0+3,x0]
            def at(along,across=0):
                return (y0+along,x0+across) if turn else (y0+across,x0+along)
            theme=((i//34)*3+(j//34)*7)%5
            if theme in (1,2,4):
                lamps+=1
                post=a[y0,x0]
                post[1:6]=beam
                post[2:5]=mat('dark_prismarine')
                post[5]=q[9]
                post[6]=q[8]
                if theme==2:
                    for d in (-1,1):
                        a[at(d)][1]=q[6]
                        a[at(d)][2]=bush
                elif theme==4:
                    for d in (-2,-1,1,2):a[at(d)][1]=plank
                continue
            shelters+=1
            for d in range(-2,3):
                block=a[at(d)]
                block[0]=q[6]
                if abs(d)==2:
                    block[1:5]=strut
                    block[1]=beam
                    block[4]=q[9]
                else:
                    block[1]=plank
                for g in range(-1,2):
                    a[at(d,g)][5]=q[8] if g==0 else q[6]
    assert (floor==mat('grass_block[snowy=false]')).sum()==50575
    assert all(np.array_equal(new[y][yard],vol[y][gr]) for y in vol)
    report=dict(grass=int(yard.sum()),trees=trees,lamps=lamps,shelters=shelters,relocated=int(np.sum((dx!=0)|(dz!=0))),
                land=int(deck.sum()),retained=int(backed.sum()),size=[NX,NZ])
    print('districts',report,flush=True)
    (cache.parent/'streets.json').write_text(json.dumps(report))
    return new,Cut(m,cache)
