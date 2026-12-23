"""Check the two Java/Blockbench states, moving clearance, UVs, GLBs and pack contents."""
import io, base64, json, itertools, zipfile
from model import DIR,OUT,ASSETS,ATLAS,build_form,at_stage,FACES,write_pack
def doc(p):return json.loads(p.read_bytes())
parts=build_form()
assert len(parts)==79
for p,q in itertools.combinations(parts,2):
    # All moving parts have the same velocity. For moving-vs-static pairs,
    # test the swept volume over the full throw, including both end stops.
    def start(a):return at_stage(a,int(p['act']!=q['act']))['lo']
    depth=[min(u,v)-max(a,b) for a,b,u,v in zip(start(p),start(q),p['hi'],q['hi'])]
    assert min(depth)<=1e-6,(p['name'],q['name'],depth)
for k,name in enumerate(('campus_bin','campus_bin_checked')):
    bb=doc(OUT/(name+'.bbmodel'))
    java=doc(ASSETS/'models/block'/(name+'.json'))
    assert doc(ASSETS/'items'/(name+'.json'))['model']['model']=='seuraid:block/'+name
    assert java['textures']['bin']=='seuraid:block/campus_bin'
    assert base64.b64decode(bb['textures'][0]['source'].split(',')[1])==ATLAS.read_bytes()
    assert bb['meta']['model_format']=='java_block'
    assert bb['resolution']=={'width':256,'height':256}
    ids=[i for g in bb['outliner']for i in g['children']]
    assert len(bb['outliner'])==9 and len(ids)==len(set(ids))==len(parts)
    assert set(ids)=={e['uuid']for e in bb['elements']}
    for b,j,p in zip(bb['elements'],java['elements'],parts,strict=True):
        cur=at_stage(p,k)
        assert b['from']==j['from']==cur['lo'] and b['to']==j['to']==cur['hi']
        assert all(0<=a<t<=16 for a,t in zip(j['from'],j['to']))
        for f in FACES:
            assert b['faces'][f]['texture']==0 and j['faces'][f]['texture']=='#bin'
            u,v,x,y=b['faces'][f]['uv']
            assert 0<=u<x<=256 and 0<=v<y<=256
            assert [m/16 for m in (u,v,x,y)]==j['faces'][f]['uv']
    glb=OUT/(name+'.glb')
    if glb.exists():
        data=glb.read_bytes()
        assert data[:4]==b'glTF' and int.from_bytes(data[8:12],'little')==len(data)
        g=json.loads(data[20:20+int.from_bytes(data[12:16],'little')])
        assert len(g['meshes'])==len(parts)
        assert all('bufferView'in i for i in g['images'])and g['images']
        assert all('uri'not in b for b in g['buffers'])
        assert all('TEXCOORD_0'in m['primitives'][0]['attributes'] for m in g['meshes'])
        print(name,'GLB OK')
    print(name,'Java and BB OK')
pack=DIR/'BinPreview.zip'
if not pack.exists():
    pack=io.BytesIO()
    write_pack(pack)
with zipfile.ZipFile(pack)as z:
    assert not z.testzip() and len(z.namelist())==6
    for file in z.namelist():assert z.read(file)==(OUT/file).read_bytes()
print('Pack, geometry and travel OK')
