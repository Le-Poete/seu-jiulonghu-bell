"""Run: python -B tools/triad/release.py 3.2.mrpack cp.txt build/triad"""
from districts33 import *
import sipailou,dingjiaqiao,play,story,world,points,subprocess
def prepare(stock,out):
    v,states=unpack(stock,out)
    res=out/'res'
    plan=read(res/'jiulong.json')
    write(out/'before-plan.json',plan)
    original=np.load(out/'before/blocks.npy',mmap_mode='r')
    work=out/'modules'
    # The numbered building inventory precedes all demolition in the working copy.
    audit(out,'before',False)
    retire(v,states,res,work)
    ids=divide(v,states,work,plan)
    audit(out,'before',True)
    sipailou.build(v,states)
    dingjiaqiao.build(v,states)
    play.install(v,states,res)
    play.navigation(v,states,res,out/'nav')
    print('story',story.install(res),flush=True)
    points.verify(res)
    active=np.zeros((H,W),bool)
    for box in S,D:
        active[cutout(box)]=mask(box)
        assert np.unique(ids[cutout(box)][mask(box)]).size==1
    for i in range(0,H,16):
        changed=np.any(v[i:i+16]!=original[i:i+16],axis=2)
        assert not (changed & ~active[i:i+16]).any()
        assert np.array_equal(v[i:i+16,:,:16],original[i:i+16,:,:16])
    write(out/'try.json',states);np.save(out/'try.npy',v)
    return v,states

def audit(out,which,layers):
    before=which=='before'
    dest='inventory'if before else 'built'
    cmd=[sys.executable,'-B',str(HERE/'inventory.py'),out/which,out/'res',out/dest]
    if not before:cmd+=['--built']
    if layers:cmd+=['--modules',out/'modules']
    subprocess.run(cmd,check=True)

if __name__=='__main__':
    stock,cp,out=[P(p).resolve()for p in sys.argv[1:4]]
    assert out not in (HERE,HERE.parents[1],HERE.parents[1]/'res',stock.parent)
    out.mkdir(exist_ok=True,parents=True)
    if '--pack' in sys.argv:v,states=np.load(out/'try.npy'),read(out/'try.json')
    else:v,states=prepare(stock,out)
    world.pack(stock,out,cp,v,states)
    audit(out,'after',True)
    import access
    print('Walk verified',access.check(out)['counts'])
