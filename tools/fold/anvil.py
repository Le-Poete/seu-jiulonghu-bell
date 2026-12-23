"""26.3 Anvil codec for the Jiulonghu flat campus. Preserve original underground by chunk."""
import io,zlib,zipfile,struct,json,re,hashlib
from pathlib import Path
import nbtlib as nt
import numpy as np
ROOT='overrides/saves/SEU_Bell/'
REG=ROOT+'dimensions/minecraft/overworld/region/'
X0,Z0=-1664,-1504
W,H=3968,3328
SEC=b'\1\0\1Y'
BIOME=b'\x0a\0\x06biomes'
PAL=b'\x09\0\x07palette\x0a'
DATA=b'\x0c\0\x04data'
def sections(y):return SEC+bytes([y%256])+BIOME
def raw(r,i):
    p=int.from_bytes(r[4*i:4*i+3])<<12
    if p:
        assert r[p+4]==2
        return zlib.decompress(r[p+5:p+4+int.from_bytes(r[p:p+4])])
def tag(t):
    s=io.BytesIO();t.write(s);return s.getvalue()
def props(v):
    parts=v.split('[')
    o=nt.Compound({'id':nt.String(('' if ':' in v else 'minecraft:')+parts[0])})
    if len(parts)>1:o['properties']=nt.Compound({k:nt.String(x) for k,x in (p.split('=') for p in parts[1][:-1].split(','))})
    return o
def name(o):
    v=str(o['id']).removeprefix('minecraft:')
    if 'properties' in o:v+='['+','.join(k+'='+str(x)for k,x in sorted(o['properties'].items()))+']'
    return v
def coords(pack):
    for n in pack.namelist():
        if not n.startswith(REG) or not n.endswith('.mca'):continue
        rx,rz=map(int,n.split('/')[-1].split('.')[1:3])
        r=pack.read(n)
        for i in range(1024):
            x=rx*512+(i&31)*16
            z=rz*512+(i>>5)*16
            if X0<=x<X0+W and Z0<=z<Z0+H:
                yield x,z,raw(r,i)
def decode(src,cache):
    cache.mkdir(exist_ok=True,parents=True)
    states={'air':0}
    lookup={}
    index=np.arange(4096,dtype=np.uint64)
    offs={k:(index//(64//k),index%(64//k)*k,((4095//(64//k))+1))for k in range(4,13)}
    volume={}
    entities=[];count=0; tops={}
    with zipfile.ZipFile(src) as pack:
        for x,z,s in coords(pack):
            if not s:continue
            count+=1
            if b'block_entities\x0a' in s:
                for b in nt.File.parse(io.BytesIO(s))['block_entities']:
                    entities.append(b)
            start=s.index(sections(3))
            for y in range(3,20):
                end=s.index(sections(y+1),start+1) if y<19 else s.index(b'\x04\x00\x0aLastUpdate',start)
                k=s.index(PAL,start,end)+len(PAL)
                d=s.find(DATA,k,end)
                key=s[k:d if d>=0 else end-2]
                start=end
                if key not in lookup:
                    stream=io.BytesIO(b'\x0a'+key)
                    pal=nt.List[nt.Compound].parse(stream)
                    lookup[key]=np.array([states.setdefault(name(a),len(states))for a in pal],np.uint16)
                lut=lookup[key]
                if len(lut)==1 and lut[0]==0:continue
                if y not in volume:volume[y]=np.zeros((H,W,16),np.uint16)
                if d>=0:
                    bits=max(4,(len(lut)-1).bit_length()); adr,shifts,n=offs[bits]
                    data=np.frombuffer(s,'>u8',count=n,offset=d+11)
                    a=lut[(data[adr]>>shifts)&((1<<bits)-1)].reshape((16,16,16)).transpose(1,2,0)
                else:a=lut[0]
                volume[y][z-Z0:z-Z0+16,x-X0:x-X0+16]=a
                tops[y]=tops.get(y,0)+1
    print('decoded',count,'chunks',len(states),'states',len(entities),'block entities',tops,flush=True)
    for y,v in volume.items():
        np.save(cache/('v%d.npy'%y),v)
    (cache/'states.json').write_text(json.dumps([list(states),sorted(volume)],ensure_ascii=False),encoding='utf8')
    (cache/'be').write_bytes(tag(nt.List[nt.Compound](entities)))
    (cache/'source').write_text(hashlib.sha256(src.read_bytes()).hexdigest())
if __name__=='__main__':
    import sys
    decode(*map(Path,sys.argv[1:]))


def encode_section(y,v,prefix,encoded):
    line=v.transpose(2,0,1).ravel()
    if not np.any(line):return prefix[y]+b'\x00\x00\x00\x01'+encoded[0]+b'\0\0'
    palette,ids=np.unique(line,return_inverse=True)
    st=prefix[y]+len(palette).to_bytes(4)+b''.join(encoded[i]for i in palette)
    if len(palette)>1:
        bits=max(4,(len(palette)-1).bit_length())
        n=64//bits
        buf=np.zeros(4095//n*n+n,dtype=np.uint64)
        buf[:4096]=ids
        dat=np.bitwise_or.reduce(buf.reshape(-1,n)<<(np.arange(n,dtype=np.uint64)*bits),axis=1)
        st+=DATA+len(dat).to_bytes(4)+dat.astype('>u8').tobytes()
    return st+b'\0\0'

def make_regions(src,folder,cache,vol,states,warp,ox,oz):
    # Keep the original Y<48 at every target coordinate, including the lobby.
    from collections import defaultdict
    be=defaultdict(list)
    for t in nt.List[nt.Compound].parse(io.BytesIO((cache/'be').read_bytes())):
        x,y,z=(int(t[k]) for k in ('x','y','z'))
        if y>=48:x,z=warp(x,z)
        t['x']=nt.Int(x);t['z']=nt.Int(z)
        be[x//16,z//16].append(t)
    assert sum(map(len,be.values()))==602
    encoded=[tag(props(s)) for s in states]
    with zipfile.ZipFile(src)as pack:
        ref=raw(pack.read(REG+'r.0.0.mca'),0)
        sep=ref.index(sections(3))
        tail=ref[ref.index(sections(max(vol)+1)):]
        bstart=tail.index(b'block_entities')+14
        assert tail[bstart:bstart+5]==bytes(5)
        prefix={y:ref[ref.index(sections(y)):ref.index(PAL,ref.index(sections(y)))+len(PAL)] for y in vol}
        h,w=vol[4].shape[:2]
        folder.mkdir(parents=True,exist_ok=True)
        count=0
        for rz in range(oz//512,(oz+h-1)//512+1):
            for rx in range(ox//512,(ox+w-1)//512+1):
                name=f'r.{rx}.{rz}.mca'
                old=pack.read(REG+name)
                out=bytearray(8192)
                for i in range(1024):
                    cx=rx*32+(i&31);cz=rz*32+(i>>5)
                    x=cx*16-ox;z=cz*16-oz
                    if not(0<=x<w and 0<=z<h):continue
                    before=raw(old,i)
                    head=before[:before.index(sections(3))]
                    entities=be.get((cx,cz))
                    after=tail if not entities else tail[:bstart]+tag(nt.List[nt.Compound](entities))+tail[bstart+5:]
                    middle=b''.join(encode_section(y,data[z:z+16,x:x+16],prefix,encoded)for y,data in sorted(vol.items()))
                    obj=head+middle+after
                    if i%137==0 or entities:
                        t=nt.File.parse(io.BytesIO(obj))
                        assert int(t['xPos'])==cx and int(t['zPos'])==cz and len(t['sections'])==24
                        assert len(t['block_entities'])==len(entities or [])
                    payload=b'\x02'+zlib.compress(obj,6)
                    n=(len(payload)+4099)//4096
                    out[i*4:i*4+4]=((len(out)//4096)*256+n).to_bytes(4)
                    out+=len(payload).to_bytes(4)+payload+bytes(n*4096-4-len(payload))
                    count+=1
                (folder/name).write_bytes(out)
    print('encoded',count,'chunks',flush=True)
