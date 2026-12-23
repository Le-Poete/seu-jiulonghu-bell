"""Build the experimental folded campus in an independent, empty work directory."""
import io,sys,gzip,json,tempfile,shutil,subprocess,zipfile,hashlib
from pathlib import Path as P
import numpy as np
import nbtlib as nt
from anvil import ROOT,REG,decode,tag,make_regions
import mesh,points,route,scenery
from districts import OX,OZ
import districts
base=P(__file__).resolve().parents[2]
version='3.2.0-alpha.2'
stem='SEU_Bell_3.2-alpha.2_Fold'
jarname='overrides/mods/seu-raid-3.2-alpha.2.jar'

def make_field(v,states):
    def walk(t):
        t=t.split('[')[0]
        if t in ['water','air','lava','bubble_column'] or t.endswith(('slab','stairs','trapdoor','pane','fence','leaves','wall')):return 0
        return 1 if t in ('grass_block','moss_block','dirt') else 2
    return np.array([walk(t) for t in states],np.uint8)[v[:,:,0]]*(v[:,:,1:3]==0).all(2)

def prepare(stock,build):
    src=base/'res'
    cache=build/'cache'
    if not (cache/'source').exists() or (cache/'source').read_text()!=hashlib.sha256(stock.read_bytes()).hexdigest():
        decode(stock,cache)
    mesh.layout(src,cache)
    warp=mesh.Mesh(cache)
    res=build/'res'
    shutil.copytree(src,res,dirs_exist_ok=True)
    result=points.transform(src,res,warp)
    print('anchors',result,flush=True)
    assert not result['collisions']
    states,layers=json.loads((cache/'states.json').read_bytes())
    vol={y:warp.fold(np.load(cache/f'v{y}.npy',mmap_mode='r'))for y in layers}
    # The southern outer margin extends one chunk beyond the 3.1 region.
    # Carry forward a complete grass column from its intact last row.
    edge=warp.iz>=mesh.H-16
    for y in (3,4):
        sample=np.load(cache/f'v{y}.npy',mmap_mode='r')[-17,-mesh.X0]
        vol[y][edge]=sample
    assert np.all(vol[3][:,:,0])
    footprint=districts.features(vol,states,warp)
    scenery.install(vol,states,warp,res)
    signs=json.loads((res/'jiulong.json').read_bytes())['signs'][-3:]
    vol,warp=districts.build(vol,states,warp,cache,footprint)
    result=points.transform(src,res,warp)
    print('relocated pins',str(result)[:450],flush=True)
    info=dict(folded=True,sites=[warp(*p) for p in mesh.OPS],track=warp(1900,-246))
    assert not result['collisions']
    plan=json.loads((res/'jiulong.json').read_bytes())
    plan['signs'].extend(signs)
    (res/'jiulong.json').write_text(json.dumps(plan,ensure_ascii=False,separators=(',',':')),encoding='utf8')
    for p in plan['loot'][:602]:
        assert states[vol[4][p['z']-OZ,p['x']-OX,p['y']-64]].startswith('seuraid:')
    for group,dz,key in [('boss',6,'amethyst_block'),('stops',0,'gold_block')]:
        for p in plan[group]:
            assert states[vol[4][p['z']+dz-OZ,p['x']-OX,2]]==key
    report=route.rebuild(res,make_field(vol[4],states),OX,OZ,warp,build/'nav')
    print('paths',report,flush=True)
    assert not report['issues'] and not report['access']['missing']
    info['lengths']=[round(d) for d in report['main']]
    (res/'fold.json').write_text(json.dumps(info))
    points.verify(res)
    np.save(build/'nav/surface.npy',vol[4])
    (build/'nav/palette.json').write_text(json.dumps(states))
    from library import check
    upper=check(res,build/'nav')
    print(upper,flush=True)
    assert not upper['missing'] and upper['upstairs']==20
    make_regions(stock,build/'region',cache,vol,states,warp,OX,OZ)

def make_jar(cp,build):
    out=io.BytesIO()
    with tempfile.TemporaryDirectory() as td:
        root=base/'production'
        files=sorted(root.rglob('*.java'))
        subprocess.run(['javac','-J-Duser.language=en','-proc:none','-encoding','utf8','-cp',cp.read_text(encoding='utf-8-sig').strip(),'-d',td,*map(str,files)],check=True)
        with zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED,6)as jar:
            s=(root/'neoforge.mods.toml').read_text(encoding='utf8').replace('3.1.0-alpha.1',version).replace('九龙湖典藏寻访','折叠校园、九龙湖典藏寻访')
            jar.writestr('META-INF/neoforge.mods.toml',s.encode())
            for f in files:jar.write(f,'META-INF/sources/seu/'+f.relative_to(root).as_posix())
            for d in (P(td),build/'res'):
                for p in sorted(d.rglob('*')):
                    if not p.is_file():continue
                    if p.suffix=='.json':json.loads(p.read_bytes())
                    jar.write(p,p.relative_to(d).as_posix())
    return out.getvalue()

def package(stock,cp,build):
    main=make_jar(cp,build)
    dest=build/(stem+'_26.3.mrpack')
    warp=districts.Cut(mesh.Mesh(build/'cache'),build/'cache')
    with zipfile.ZipFile(stock)as old,zipfile.ZipFile(dest,'w',zipfile.ZIP_DEFLATED,6)as pack:
        for key in old.namelist():
            if key.startswith(REG) or key==ROOT+'游玩说明.txt':continue
            obj=old.read(key)
            if key=='modrinth.index.json':
                m=json.loads(obj)
                assert m['versionId']=='3.1.0-alpha.1'
                m.update(name='九龙湖 · 铃响之前 | 折叠校园',versionId=version,summary='保留大草坪，去掉外围林地和空草场。四条穿校线，十八条步行导航。')
                obj=json.dumps(m,ensure_ascii=False,indent=2).encode()
            if key==ROOT+'data/minecraft/world_gen_settings.dat':
                t=nt.File.parse(io.BytesIO(gzip.decompress(obj)))
                layers=t['data']['dimensions']['minecraft:overworld']['generator']['settings']['layers']
                assert str(layers[-1]['block'])=='minecraft:grass_block'
                layers[-1]['block']=nt.String('minecraft:water')
                obj=gzip.compress(tag(t),mtime=0)
            if key==ROOT+'level.dat':
                t=nt.File.parse(io.BytesIO(gzip.decompress(obj)))
                t['Data']['LevelName']=nt.String('九龙湖 · 铃响之前  |  3.2 折叠校园 · 紧凑版')
                x,z=warp(0,202)
                t['Data']['spawn']['pos']=nt.IntArray([x,65,z])
                obj=gzip.compress(tag(t),mtime=0)
            if key.startswith('overrides/mods/seu-raid-'):
                key=jarname;obj=main
            pack.writestr(key,obj)
        for p in sorted((build/'region').glob('r.*.*.mca')):pack.write(p,REG+p.name)
        pack.writestr(ROOT+'bell-fold.world',b'fold-2')
        pack.writestr(ROOT+'游玩说明.txt',(base/'tools/fold/guide.md').read_bytes())
    with zipfile.ZipFile(dest)as p,zipfile.ZipFile(build/(stem+'_world.zip'),'w',zipfile.ZIP_DEFLATED,6)as world:
        assert p.testzip()is None
        for key in p.namelist():
            if key.startswith(ROOT):world.writestr('SEU_Bell_Fold/'+key[len(ROOT):],p.read(key))
    print(dest,dest.stat().st_size)
if __name__=='__main__':
    stock,cp,out=[P(a).resolve()for a in sys.argv[1:4]]
    assert out!=base and out!=base/'res'
    out.mkdir(parents=True,exist_ok=True)
    if '--package-only' not in sys.argv:prepare(stock,out)
    if '--terrain-only' not in sys.argv:package(stock,cp,out)
