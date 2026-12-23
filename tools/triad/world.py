"""Write touched chunks only. Compare the decoded release with the working model."""
from districts33 import *
from anvil import raw,props,tag,encode_section
from collections import defaultdict
import zlib,gzip,build
VERSION='3.3.0-alpha.1'
STEM='SEU_Bell_3.3-alpha.1_Triad'
JAR='overrides/mods/seu-raid-3.3-alpha.1.jar'
def encode(old,v,states,res):
    original=read(res.parent/'before-plan.json')
    final=read(res/'jiulong.json')
    mapping={}
    todo=set()
    for box in S,D:
        a,b,c,d=box
        for i in range(a//16,c//16+1):
            for j in range(b//16,d//16+1):todo.add((i,j))
    before=np.load(res.parent/'before/blocks.npy',mmap_mode='r')
    for offset in range(0,H,16):
        diff=np.any(before[offset:offset+16]!=v[offset:offset+16],axis=(0,2))
        for col in np.flatnonzero(diff.reshape(-1,16).any(1)):
            todo.add((int(col)+X//16,(offset+Z)//16))
    for i in range(602):
        src=original['loot'][i];dst=final['loot'][i]
        if src!=dst:mapping[src['x'],src['y'],src['z']]=dst
    assert len(mapping)==8
    regions={}
    def region(x,z):
        f=REG+f'r.{x//32}.{z//32}.mca'
        if f not in regions:regions[f]=old.read(f)
        return f,regions[f],(x%32)+(z%32)*32
    palette=[tag(props(t))for t in states]
    changes=defaultdict(dict)
    entities=defaultdict(list)
    found=set();objs={}
    for x,z in sorted(todo):
        f,r,i=region(x,z)
        chunk=nt.File.parse(io.BytesIO(raw(r,i)))
        for e in chunk['block_entities']:
            pos=tuple(int(e[k])for k in ('x','y','z'))
            if pos in mapping:
                found.add(pos)
                p=mapping[pos]
                for k in 'xyz':e[k]=nt.Int(p[k])
                e['LootTable']=nt.String('seuraid:'+p['kind'])
            entities[int(e['x'])//16,int(e['z'])//16].append(e)
        objs[x,z]=chunk
    assert found==set(mapping) and set(entities)<=todo
    for (x,z),chunk in objs.items():
        f,r,i=region(x,z)
        chunk['block_entities']=nt.List[nt.Compound](entities[x,z])
        chunk['isLightOn']=nt.Byte(0)
        chunk['Heightmaps']=nt.Compound()
        for section in chunk['sections']:
            y=int(section['Y'])
            if not 4<=y<15:continue
            data=v[z*16-Z:z*16-Z+16,x*16-X:x*16-X+16,16*y-48:16*y-32]
            buf=encode_section(y,data,{y:PAL},palette)
            section['block_states']=nt.Compound.parse(io.BytesIO(buf))
        payload=b'\x02'+zlib.compress(tag(chunk),6)
        changes[f][i]=len(payload).to_bytes(4)+payload
    for f,delta in changes.items():
        r=regions[f]
        buf=bytearray(r[:8192])
        for i in range(1024):
            start=int.from_bytes(r[4*i:4*i+3])<<12
            if not start:continue
            record=delta.get(i,r[start:start+4096*r[4*i+3]])
            n=(len(record)+4095)//4096
            assert 0<n<256
            buf[4*i:4*i+4]=((len(buf)//4096)*256+n).to_bytes(4)
            buf+=record+bytes(n*4096-len(record))
        regions[f]=bytes(buf)
    print('updated chunks',len(todo),'moved Lootr NBT',len(found),flush=True)
    return regions

def pack(stock,out,cp,v,states):
    build.version=VERSION
    jar=build.make_jar(cp,out)
    dest=out/(STEM+'_26.3.mrpack')
    with zipfile.ZipFile(stock)as old,zipfile.ZipFile(dest,'w',zipfile.ZIP_DEFLATED,6)as new:
        regions=encode(old,v,states,out/'res')
        for n in old.namelist():
            b=regions[n]if n in regions else old.read(n)
            if n=='modrinth.index.json':
                meta=json.loads(b)
                meta.update(name='九龙湖 · 铃响之前 | 三校区',versionId=VERSION,
                            summary='梅园尽头的大礼堂与橘园北的蔡翘楼。单人搜打撤，三校区委托与条件撤离。')
                b=json.dumps(meta,ensure_ascii=False,indent=2).encode()
            elif n.startswith('overrides/mods/seu-raid-'):n,b=JAR,jar
            elif n==ROOT+'level.dat':
                data=nt.File.parse(io.BytesIO(gzip.decompress(b)))
                data['Data']['LevelName']=nt.String('九龙湖 · 铃响之前  |  3.3 三校区')
                b=gzip.compress(tag(data),mtime=0)
            elif n==ROOT+'bell-fold.world':b=b'fold-3'
            elif n==ROOT+'游玩说明.txt':b=(HERE/'guide.md').read_bytes()
            new.writestr(n,b)
    with zipfile.ZipFile(dest)as p,zipfile.ZipFile(out/(STEM+'_world.zip'),'w',zipfile.ZIP_DEFLATED,6)as w:
        assert p.testzip()is None
        for n in p.namelist():
            if n.startswith(ROOT):w.writestr('SEU_Bell_Triad/'+n[len(ROOT):],p.read(n))
        with zipfile.ZipFile(io.BytesIO(p.read(JAR)))as jar:
            assert jar.testzip()is None and VERSION.encode()in jar.read('META-INF/neoforge.mods.toml')
            assert not any('TestTriad' in n for n in jar.namelist())
            for f in (out/'res').glob('*.json'):assert jar.read(f.name)==f.read_bytes()
        stored=set()
        for x,z,b in coords(p):
            if not b or b'block_entities\x0a'not in b:continue
            for e in nt.File.parse(io.BytesIO(b))['block_entities']:
                a,h,c=tuple(int(e[k])for k in 'xyz')
                assert a//16==x//16 and c//16==z//16
                stored.add((a,h,c,str(e['LootTable'])))
        assert len(stored)==602 and stored=={(p['x'],p['y'],p['z'],'seuraid:'+p['kind']) for p in read(out/'res/jiulong.json')['loot'][:602]}
    back,names=decode(dest,out/'after')
    trans=np.array([states.index(s) for s in names],np.uint8)
    for i in range(0,len(v),24):
        assert np.array_equal(trans[back[i:i+24]],v[i:i+24]),i
    print('Verified all 7200 surface chunks and 602 original sites',dest,flush=True)
    return dest
