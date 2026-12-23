"""Rebuild a separate playable copy from one or more 3.3 building modules."""
from districts33 import *
from modules import Campus
import shutil
import play,world,access,release

def assemble(stock,cp,root,dest,edits):
    dest.mkdir(parents=True,exist_ok=False)
    # Use the included authoring tools' authoritative masks for all imports.
    base=Campus(root/'after',root/'modules')
    base.stitch(edits,dest/'model')
    shutil.copytree(root/'modules',dest/'modules')
    src,states=unpack(stock,dest)
    write(dest/'before-plan.json',read(dest/'res/jiulong.json'))
    assert read(dest/'before/states.json')==read(root/'before/states.json')
    assert (root/'before/input').read_bytes()==(dest/'before/input').read_bytes()
    shutil.copytree(root/'res',dest/'res',dirs_exist_ok=True)
    for s in base.states.tolist():
        if s not in states:states.append(s)
    if len(states)>256:raise ValueError('方块表超过 256 项')
    lut=np.array([states.index(s) for s in base.states.tolist()],np.uint8)
    edited=np.load(dest/'model/blocks.npy',mmap_mode='r')
    for z in range(0,H,32):src[z:z+32]=lut[edited[z:z+32]]
    res=dest/'res'
    plan=read(res/'jiulong.json')
    assert plan['ends'][7:]==play.EXITS
    plan['ends']=plan['ends'][:7]
    write(res/'jiulong.json',plan)
    play.navigation(src,states,res,dest/'nav')
    reference=np.load(root/'after/blocks.npy',mmap_mode='r')
    for key,items in [('loot',plan['loot']),('loose',plan['loose']),
                      ('vault',read(res/'vault_sites.json')),('laptop',read(res/'laptop_sites.json'))]:
        for i,p in enumerate(items):
            x,z,y=p['x']-X,p['z']-Z,p['y']-48
            old=base.blocks[z,x,y-1:y+2]
            if not np.array_equal(old,reference[z,x,y-1:y+2]):
                raise ValueError(f'改动影响 {key} {i} 的地基或容器，请复核点位')
    # Reuse the static audit on the joined model before creating a launcher import.
    provisional=dest/'after'
    provisional.mkdir()
    np.save(provisional/'blocks.npy',src)
    write(provisional/'states.json',states)
    access.check(dest)
    world.pack(stock,dest,cp,src,states)
    access.check(dest)
    release.audit(dest,'after',True)
if __name__=='__main__':
    stock,cp,source,dest,*packages=[P(s).resolve()for s in sys.argv[1:]]
    assemble(stock,cp,source,dest,packages)
