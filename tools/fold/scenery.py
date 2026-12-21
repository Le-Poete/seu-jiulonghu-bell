"""An impossible clock and two walkable folds, built as real blocks."""
import math,random,json
from mesh import OX,OZ
from anvil import props,name

def install(vol,states,mesh,res):
    rng=random.Random(190206)
    ids={s:i for i,s in enumerate(states)}
    def mat(s):
        if s not in ids:
            assert s==name(props(s))
            ids[s]=len(states);states.append(s)
        return ids[s]
    def get(x,y,z):
        return states[vol[y//16][z-OZ,x-OX,y%16]].split('[')[0]
    def at(x,y,z,s):
        if y<81 and mesh.keep[z-OZ,x-OX]:return
        vol[y//16][z-OZ,x-OX,y%16]=mat(s)
    def line(a,b,t):
        n=max(1,max(abs(u-v)for u,v in zip(a,b)))
        for i in range(n+1):at(*(round(u+(v-u)*i/n)for u,v in zip(a,b)),t)
    brass='waxed_cut_copper';gold='gold_block';light='sea_lantern';navy='blue_terracotta'
    dark='polished_deepslate';ivory='smooth_quartz';blue='dark_prismarine'
    glass='light_blue_stained_glass';glow='ochre_froglight'
    # Lawn. The minute track has torn away from the left half of the dial.
    # Two faces remain readable approaching from either the gate or the library.
    cx,cy,cz=4,102,226
    def pos(i,j,d=0):
        right=i*3-j>11
        return (cx+i+(3 if right else 0),cy+j+(4 if right else 0),cz+d-(4 if right else 0))
    for i in range(-31,32):
        for j in range(-31,32):
            r=math.hypot(i,j);a=math.atan2(i,j)*6/math.pi
            q=abs(a-round(a))
            if 23.5<=r<=27.5:
                for d in range(-2,3):
                    s=dark if abs(d)<2 else blue
                    if r>=26.45:s=brass if abs(d)<2 else gold
                    if r<24.5:s=ivory if abs(d)<2 else glow
                    if q<.054:s=gold if d%2 else glow
                    at(*pos(i,j,d),s)
            if 18<=r<23.5:
                if r>=20:at(*pos(i,j),navy)
                if q<.065 or (q<.087 and round(a)%3==0)or (r>21.7 and abs(5*a-round(5*a))<.085):
                    for d in [-1,0,1]:at(*pos(i,j,d),gold if q<.08 else ivory)
            if 28.9<r<30.25 and .08<q<.37:at(*pos(i,j),glass if q>.12 else light)
            if r<3.1:
                for d in range(-4,5):at(cx+i,cy+j,cz+d,glow if abs(d)==4 else brass)
    for face in [-1,1]:
        for u,v,h in [(-2,20,3),(-13,-8,2)]:
            for dx in [-1,0,1]:
                for dz in [0,1]:
                    line((cx+dx,cy,cz+face*(h+dz)),(cx+u+dx,cy+v,cz+face*(h+dz)),glow if dx==0 else gold)
    for dx in (-5,5):
        line((cx+dx,cy-27,cz),(cx,69,cz),brass)
    for i in range(-3,4):
        for j in range(-3,4):
            if abs(i)+abs(j)<=3:at(cx+i,72+j,cz,glow if abs(i)+abs(j)<2 else gold)
    # Fragments of both engraved rings break into gold and cyan pixels.
    for i in range(104):
        a=rng.uniform(0,math.tau);r=rng.uniform(32,44)
        x=cx+round(math.cos(a)*r);y=cy+round(math.sin(a)*r);z=cz+rng.randrange(-8,9)
        if y<73:continue
        at(x,y,z,rng.choice([brass,glow,glass,light,blue,ivory]))
        if i%6==1:line((x,y+1,z),(x,y+3,z),glass)
    # A path straight through the split reflecting pool.
    for z in range(153,309):
        for x in range(-4,5):
            if get(x,65,z)!='air':continue
            at(x,64,z,(glow if z%8==0 else brass) if abs(x)==4 else
               (blue if abs(x)==3 else 'polished_diorite' if x or z%6 else gold))
    for x in [-6,6]:
        for z in (206,218,236,247,263,282,295):
            if get(x,65,z)=='air':
                at(x,65,z,blue);at(x,66,z,light);at(x,67,z,brass)
    # The new short bridge joins the library to the west-bank classroom.
    # Its reflected deck bends up overhead and reappears upside down.
    for x in range(-274,-132):
        mid=84+round(6*math.sin((x+264)/25))
        for j in range(-5,6):
            z=mid+j
            if get(x,65,z)!='air':continue
            if abs(j)==5:
                if x%9==0:
                    for y,s in [(64,dark),(65,blue),(66,light),(67,brass)]:at(x,y,z,s)
                continue
            s=('stripped_spruce_wood[axis=x]' if x%7 else 'dark_oak_planks') if abs(j)<4 else ivory
            if not j and x%5==0:s=glow
            at(x,64,z,s)
            if abs(j)==4:at(x,63,z,dark)
        u=x+207
        if abs(u)>54:continue
        top=75+round(math.sqrt(max(0,54*54-u*u))*.44)
        if 4<u<11 or -36<u<-32:continue
        for j in range(-4,5):
            z=mid-j+int(u/6)
            y=top+(5 if u>5 else 0)
            at(x,y,z,brass if abs(j)==4 else blue if abs(j)==3 else 'spruce_planks')
            at(x,y+1,z,ivory)
            if x%8==0 and abs(j)==4:
                at(x,y-1,z,dark);at(x,y-2,z,light);at(x,y-3,z,brass)
            if abs(j)==4 and x%8:
                at(x,y-1,z,glass)
    # An eastbound trail follows one edge of a row of dephased doorways.
    for z in range(150,385):
        x=289+round((z-150)*.78)
        for i in range(-6,7):
            a=x+i
            if mesh.keep[z-OZ,a-OX]:continue
            if not all(get(a,y,z).endswith(('_leaves','_log','air','short_grass')) for y in range(65,69)):continue
            for y in range(65,87):
                if get(a,y,z).endswith(('_leaves','_log','short_grass')):at(a,y,z,'air')
            at(a,64,z,('waxed_oxidized_cut_copper' if z%9 else light) if abs(i)>=5 else 'andesite' if abs(i)>1 else 'polished_diorite')
    for n,z in enumerate([173,194,237,252,270,288,327,347,369]):
        x=289+round((z-150)*.78)
        base=64 if n%3==0 else 68+n%4
        for h in range(15):
            shift=round(h*(n%3-1)*.33)
            for i in range(-10,11):
                if abs(i)>=9 or h>=13 or h==0 and base>=68:
                    for d in [-1,0,1]:
                        at(x+i+shift,base+h,z+d,blue if not d else glow if (abs(i)==9 or h==13) else dark)
    # Remove floating tree clumps after the cut. Keep vegetation planted
    # at the surface and decorative hedges anchored to a building or exhibit.
    import numpy as np
    from scipy import ndimage
    is_tree=np.array([s.split('[')[0].endswith(('_leaves','_log'))for s in states])
    tree=is_tree[vol[4][:,:,1:]]
    grounded=(tree[:,:,0] & (vol[4][:,:,0]!=0)) | mesh.keep
    labels,count=ndimage.label(tree,structure=np.ones((3,3,3),bool))
    safe=np.zeros(count+1,bool);safe[0]=True
    safe[labels[:,:,0][grounded]]=True
    safe[labels[mesh.keep]]=True
    safe[labels[:,:,14]]=True
    # Ignore indoor decorations planted on a solid shelf or pot.
    z,x,h=np.nonzero(tree)
    supported=vol[4][z,x,h]
    safe[labels[z[(supported>0)&~is_tree[supported]],x[(supported>0)&~is_tree[supported]],h[(supported>0)&~is_tree[supported]]]]=True
    vol[4][:,:,1:][~safe[labels]]=0
    plan=json.loads((res/'jiulong.json').read_bytes())
    plan['signs'].extend(dict(x=x,y=y,z=z,name=v,kind='gold')for x,y,z,v in
       [(4,68,226,'07  ∶  59    ·    上课铃还差一分钟'),(-268,69,83,'折影桥    →    李文正图书馆'),
        (-140,69,80,'纪忠楼    ←    折影桥'),(289,69,151,'穿林道    ↘    梅园'),(472,69,382,'教学区    ↖    穿林道')])
    (res/'jiulong.json').write_text(json.dumps(plan,ensure_ascii=False,separators=(',',':')),encoding='utf8')
