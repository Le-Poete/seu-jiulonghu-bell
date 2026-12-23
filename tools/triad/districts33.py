"""Y64 surface modules for the independent folded campus 3.3 branch."""
import sys,json,zipfile,io,hashlib
from pathlib import Path as P
import numpy as np
from scipy import ndimage as nd
HERE=P(__file__).resolve().parent
sys.path.insert(0,str(HERE.parent/'fold'))
from anvil import coords,sections,PAL,DATA,name,nt,ROOT,REG

X,Z=-704,-512
H,W=1152,1600
S=(254,443,418,546)
D=(-688,-12,-507,47)
DOORS={'四牌楼':[(336,443),(418,446),(418,487),(275,546),(254,487)],
       '丁家桥':[(-507,7),(-507,31),(-594,47),(-675,47),(-510,47)]}
def read(f):return json.loads(P(f).read_bytes())
def write(f,d):P(f).write_text(json.dumps(d,ensure_ascii=False,separators=(',',':'))+'\n',encoding='utf8')
def inside(x,z,box):
    a,b,c,d=box
    return a<=x<=c and b<=z<=d and not(box==D and x<=-683 and z>=40)
def cutout(box):
    a,b,c,d=box
    return np.s_[b-Z:d+1-Z,a-X:c+1-X]
def mask(box):
    a,b,c,d=box
    m=np.ones((d-b+1,c-a+1),bool)
    if box==D:m[-8:,:6]=False
    return m

def unpack(stock,out):
    """Read only the specified 3.2 map, never the player's saves."""
    out.mkdir(parents=True,exist_ok=True)
    with zipfile.ZipFile(stock) as p:
        assert json.loads(p.read('modrinth.index.json'))['versionId']=='3.2.0-alpha.2'
        assert p.read(ROOT+'bell-fold.world')==b'fold-2'
        with zipfile.ZipFile(io.BytesIO(p.read('overrides/mods/seu-raid-3.2-alpha.2.jar')))as jar:
            for n in jar.namelist():
                if n.startswith(('data/','assets/')) or '/' not in n and n.endswith('.json'):
                    target=out/'res'/n
                    if not target.resolve().is_relative_to((out/'res').resolve()):raise ValueError(n)
                    target.parent.mkdir(parents=True,exist_ok=True)
                    target.write_bytes(jar.read(n))
    return decode(stock,out/'before')

def decode(stock,folder):
    folder.mkdir(parents=True,exist_ok=True)
    key=hashlib.sha256(stock.read_bytes()).hexdigest()
    if (folder/'input').exists() and (folder/'input').read_text()==key:
        return np.load(folder/'blocks.npy'),read(folder/'states.json')
    lut={'air':0}
    idx=np.arange(4096,dtype=np.uint64)
    cache={}
    blocks=np.zeros((H,W,192),np.uint8)
    seen=set()
    with zipfile.ZipFile(stock)as p:
        for x,z,s in coords(p):
            if not s:continue
            assert X<=x<X+W and Z<=z<Z+H and (x,z) not in seen
            seen.add((x,z))
            start=s.index(sections(3))
            for y in range(3,15):
                end=s.index(sections(y+1),start+1)
                k=s.index(PAL,start,end)+len(PAL)
                d=s.find(DATA,k,end)
                table=s[k:d if d>=0 else end-2]
                start=end
                if table not in cache:
                    pal=nt.List[nt.Compound].parse(io.BytesIO(b'\x0a'+table))
                    cache[table]=np.array([lut.setdefault(name(a),len(lut)) for a in pal],np.uint8)
                ids=cache[table]
                if d>=0:
                    bits=max(4,(len(ids)-1).bit_length())
                    n=64//bits
                    raw=np.frombuffer(s,'>u8',count=4095//n+1,offset=d+11)
                    tile=ids[(raw[idx//n]>>(idx%n*bits))&((1<<bits)-1)].reshape(16,16,16).transpose(1,2,0)
                elif ids[0]:tile=ids[0]
                else:continue
                blocks[z-Z:z-Z+16,x-X:x-X+16,16*y-48:16*y-32]=tile
    assert len(seen)==7200 and blocks[:,:,0].all()
    np.save(folder/'blocks.npy',blocks)
    write(folder/'states.json',list(lut))
    (folder/'input').write_text(key)
    return blocks,list(lut)

def retire(v,states,res,out):
    """Keep every replaced block in a portable, coordinate-bounded layer."""
    out.mkdir(exist_ok=True,parents=True)
    plan=read(res/'jiulong.json')
    changes=[]
    for title,box in zip(DOORS,(S,D)):
        a,b,c,d=box
        footprint=mask(box)
        large=np.zeros((H,W),bool)
        large[cutout(box)]=footprint
        # Every vertical join must be open before demolition.
        edge=nd.binary_dilation(large)&~large
        for dz,dx in [(1,0),(0,1),(-1,0),(0,-1)]:
            m=edge & np.roll(large,(dz,dx),axis=(0,1))
            j,i=np.nonzero(m)
            assert not ((v[j,i,17:]!=0)&(v[j-dz,i-dx,17:]!=0)).any(),(title,dx,dz)
        local=v[cutout(box)]
        assert not np.any(local[:,:,16][footprint]==next(i for i,t in enumerate(states)if t.startswith('water')))
        pins={k:[i for i,p in enumerate(plan[k]) if p['y']>=64 and inside(p['x'],p['z'],box)]
              for k in ('loot','loose','enemies','signs','rooms','stops','boss','roads','ends')}
        assert not any(pins[k]for k in ('signs','rooms','stops','boss','roads','ends'))
        for path in plan['paths']+read(res/'specialpaths.json'):
            assert not any(inside(x,z,box) for x,z in path)
        np.savez_compressed(out/(title+'-拆前.npz'),bounds=box,mask=footprint,
                            states=np.array(states),volume=local[:,:,16:])
        changes.append(dict(name=title,bounds=box,columns=int(footprint.sum()),pins=pins,
                  blocks=int(np.count_nonzero(local[:,:,17:][footprint])),gates=DOORS[title]))
        local[:,:,17:][footprint]=0
        local[:,:,16][footprint]=states.index('smooth_stone')
    write(out/'地块.json',changes)
    return changes

def divide(v,states,out,plan):
    """Partition the full map. Roads and shared terrain are layer zero.
    Building regions grow only into non-road land, never split a connected shell.
    """
    fixed=np.zeros((H,W),bool)
    for box in (S,D):fixed[cutout(box)]=mask(box)
    for path in plan['paths']+read(out.parent/'res'/'specialpaths.json'):
        for (x,z),(a,b) in zip(path,path[1:]):
            n=max(abs(x-a),abs(z-b))+1
            j=np.rint(np.linspace(z-Z,b-Z,n)).astype(int)
            i=np.rint(np.linspace(x-X,a-X,n)).astype(int)
            assert not fixed[j,i].any()
    from inventory import masks,components
    heights,_,_=masks(v,[s.split("[")[0] for s in states])
    high=(components(heights>=5,35)>0)&~fixed
    # Neighbouring wings and courtyards within a few blocks belong together.
    ids,count=nd.label(nd.maximum_filter(high,5),np.ones((3,3)))
    cores=np.where(high,ids,0)
    large=np.bincount(cores.ravel())>=35
    cores[~large[cores]]=0
    dist,idx=nd.distance_transform_edt(cores==0,return_indices=True)
    layer=cores[tuple(idx)]
    surface=np.array([s.split('[')[0] in ('gray_concrete','polished_deepslate','black_concrete','water','yellow_concrete') for s in states])[v[:,:,16]]
    layer[(dist>4)|(surface&~high)]=0
    for path in plan['paths']+read(out.parent/'res'/'specialpaths.json'):
        for (x,z),(a,b) in zip(path,path[1:]):
            n=max(abs(x-a),abs(z-b))+1
            j=np.rint(np.linspace(z-Z,b-Z,n)).astype(int)
            i=np.rint(np.linspace(x-X,a-X,n)).astype(int)
            layer[j,i]=0
    for n,box in enumerate((S,D),1):layer[cutout(box)][mask(box)]=count+n
    shells=components(high,35)
    for i in np.unique(shells)[1:]:
        assert np.unique(layer[(shells==i)&(layer>0)]).size<=1
    _,ids=np.unique(layer,return_inverse=True)
    ids=ids.reshape(layer.shape).astype(np.uint16)
    names={int(ids[b-Z,a-X]):k for k,(a,b,c,d)in zip(DOORS,(S,D))}
    groups=[]
    for n,(rows,cols) in enumerate(nd.find_objects(ids),1):
        x,z=cols.start+X,rows.start+Z
        group=ids[rows,cols]==n
        rooms=[p['name']for p in plan['rooms']if ids[p['z']-Z,p['x']-X]==n]
        groups.append(dict(id=n,name=names.get(n,rooms[0] if rooms else '建筑组团 %03d'%n),
                     bounds=[x,z,cols.stop+X-1,rows.stop+Z-1],columns=int(group.sum()),rooms=rooms))
    write(out/'分区索引.json',dict(origin=[X,64,Z],shared=0,groups=groups))
    np.save(out/'分区.npy',ids)
    print('modules',len(groups),flush=True)
    return ids
if __name__=='__main__':
    stock,out=map(P,sys.argv[1:3])
    v,states=unpack(stock,out)
    print(retire(v,states,out/'res',out/'modules'))
    divide(v,states,out/'modules',read(out/'res'/'jiulong.json'))
