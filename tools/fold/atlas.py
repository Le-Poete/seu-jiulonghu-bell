"""Draw a standalone offline comparison directly from the source and packed block grids."""
import io,base64,json,sys
from pathlib import Path as P
import numpy as np
from PIL import Image
import mesh
root=P(__file__).resolve().parents[2]
folder=P(sys.argv[1])
read=lambda path:json.loads(path.read_bytes())
def layer(original):
    if original:
        states=read(folder/'cache/states.json')[0]
        a=np.load(folder/'cache/v4.npy',mmap_mode='r')
        res=root/'res';x,z=mesh.X0,mesh.Z0
    else:
        states=read(folder/'nav/palette.json')
        a=np.load(folder/'nav/surface.npy',mmap_mode='r')
        res=folder/'res';x,z=mesh.OX,mesh.OZ
    st=[s.split('[')[0] for s in states]
    green=np.array([s.endswith(('grass_block','moss_block','dirt','_leaves','_log')) for s in st])
    asphalt=np.array([s in ('gray_concrete','light_gray_concrete','smooth_basalt','polished_deepslate')for s in st])
    tree=np.array([s.endswith(('_leaves','_log'))for s in st])
    v=np.zeros(a.shape[:2],np.uint8)
    v[green[a[:,:,0]]]=1
    v[asphalt[a[:,:,0]]]=2
    v[a[:,:,0]==0]=3
    if original:v[-16:]=1
    v[a[:,:,10]!=0]=4
    v[tree[a[:,:,7]]|tree[a[:,:,9]]]=5
    v[(a[:,:,2]!=0)&~tree[a[:,:,2]]]=6
    im=Image.fromarray(v)
    im.putpalette(bytes.fromhex('f3efdf dce5cd bdcbc4 7bb6c6 b4bcc1 a3be93 768998'))
    f=io.BytesIO()
    im.save(f,format='PNG',optimize=True)
    data=read(res/'jiulong.json')
    def pin(p):return [p['x'],p['z'],p['name']]
    marks=[pin(p)for p in data['ends']]
    for i,label in ((0,'图书馆'),(3,'纪忠楼'),(9,'桃园'),(20,'体育馆'),(26,'教学区')):
        marks.append(pin(data['rooms'][i])[:2]+[label])
    extra=[[-475,24,'九曲桥'],[-40,510,'大草坪']]if original else [[-206,87,'折影桥'],[4,226,'停摆钟'],[375,261,'穿林道']]
    return dict(x=x,z=z,w=v.shape[1],h=v.shape[0],marks=marks+extra,
              stops=[pin(p)for p in data['stops']],paths=data['paths'],
              rooms=[pin(p)for p in data['rooms']],img=base64.b64encode(f.getvalue()).decode())
page=(root/'tools/fold/map.html').read_text(encoding='utf8')
data=[layer(True),layer(False)]
data[0]['lengths']=[3490,3093,3360,2436]
data[1]['lengths']=read(folder/'res/fold.json')['lengths']
(folder/'atlas.html').write_text(page.replace('/*DATA*/',json.dumps(data,ensure_ascii=False,separators=(',',':'))),encoding='utf8')
