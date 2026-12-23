"""Install the two neighbourhoods after all shells have been built."""
from masonry import *
from collections import Counter
import mesh,route,points,library
from build import make_field
def pin(x,z,name,kind,y=65):return dict(x=x,y=y,z=z,name=name,kind=kind)
ROOMS=[
 (336,520,'大礼堂 · 演奏席','club'),(393,499,'孟芳 · 归还台','archive'),
 (281,516,'梅庵 · 琴谱室','club'),(276,472,'六朝松 · 年轮','archive'),
 (-591,4,'蔡翘楼 · 值班室','aid'),(-650,3,'基一楼 · 示教室','study'),
 (-535,1,'基二楼 · 观察室','tech'),(-635,33,'丁家桥 · 标本陈列室','study'),
 (-545,34,'丁家桥 · 医务站','aid'),(336,496,'大礼堂 · 二层看台','club',75),
 (-593,33,'丁家桥 · 空中连廊','tech',72)]
EXITS=[pin(302,469,'四牌楼 · 西廊','annex'),pin(-679,32,'丁家桥 · 西门','annex')]
TYPES=('satchel','first_aid','folio','parcel','cooler','toolbox','duffel','relic','drawer','locker','flight','crate')
def install(v,states,res):
    plan=read(res/'jiulong.json')
    assert [len(plan[k])for k in ('rooms','loot','models','loose')]==[60,850,850,750]
    plan['rooms'].extend(pin(*p)for p in ROOMS)
    for a in plan['rooms'][60:]:
        plan['signs'].append(pin(a['x'],a['z'],a['name'],'blue',a['y']+3))
    for x,z,t in [(336,449,'四牌楼  ·  大礼堂'),(418,487,'孟芳图书馆  ←  大礼堂'),
                  (-513,17,'丁家桥  ·  蔡翘楼'),(-594,44,'丁家桥  ·  连廊')]:
        plan['signs'].append(pin(x,z,t,'gold',69))
    for e,area in zip(EXITS,[S,D]):
        a,b=e['x'],e['z']
        site=Site(v,states,area)
        site.circle(a,b,4,64,'yellow_concrete',1)
        for u in [-3,3]:
            for t in [-3,3]:site.at(a+u,b+t,64,'ochre_froglight')
        plan['signs'].append(pin(a,b,e['name']+' · 条件撤离','gold',69))
    # Preserve the old indices. Physical Lootr NBT follows the first 602 pins in world.py.
    sites=read(res/'container_sites.json')
    def add(p,model,i=None):
        x,y,z=p['x'],p['y'],p['z']
        assert v[z-Z,x-X,y-48]==0 and v[z-Z,x-X,y-49],(p,states[v[z-Z,x-X,y-48]])
        if i is not None:
            plan['loot'][i]=p;plan['models'][i]=model
            t='seuraid:'+TYPES[model]+'[checked=false,facing=south,open=false]'
            Site(v,states,D).at(x,z,y,t)
            return i
        i=len(plan['loot'])
        plan['loot'].append(p);plan['models'].append(model)
        return i
    for i,(x,z,model,kind)in enumerate([
        (-605,0,2,'archive'),(-588,-5,8,'aid'),(-530,-3,7,'rare'),(-524,5,5,'tech'),
        (-662,7,0,'study'),(-660,38,9,'study'),(-544,29,1,'aid'),(-534,38,9,'aid')],459):
        add(pin(x,z,'',kind),model,i)
    def alias(k,i,t,room):
        loc=plan[k][i]
        sites['sites'].append(dict(id='triad_'+k+'_'+str(i),x=loc['x'],y=loc['y'],z=loc['z'],
            face='south',family=t,roomId='corridor',roomName=plan['rooms'][room]['name'],
            lockedRoom=False,mandatory=False,source=k+':'+str(i)))
    # Labels, room assignments and physical models agree in both search systems.
    groups=[
      (60,'club',[(332,493,8),(348,493,2),(319,497,10),(356,526,10),(312,522,6),(360,536,11)]),
      (60,'archive',[(309,528,2),(322,536,0),(347,536,7),(362,495,8)]),
      (61,'archive',[(387,497,8),(401,497,2),(380,507,0),(405,515,2),(389,530,7),(398,524,8),(403,531,2),(396,503,0)]),
      (62,'club',[(267,501,8),(288,501,0),(294,514,2),(273,524,10),(285,520,2),(269,516,0)]),
      (63,'archive',[(271,476,2),(284,478,0),(290,467,3),(265,463,6)]),
      (61,'study',[(381,474,0),(392,468,2),(409,473,3),(365,460,4)]),
      (64,'aid',[(-615,7,1),(-600,5,8),(-584,8,9),(-571,-5,1)]),
      (65,'study',[(-668,-3,8),(-654,4,2),(-639,-4,0),(-632,8,5)]),
      (66,'tech',[(-551,7,5),(-543,6,8),(-534,-4,2),(-521,-4,5)]),
      (67,'archive',[(-650,36,2),(-640,31,5),(-623,30,8),(-609,38,9)]),
      (68,'aid',[(-574,38,1),(-561,35,1),(-550,29,9),(-532,31,1),(-521,37,8)]),
      (64,'campus',[(-633,17,4),(-562,23,3),(-518,20,0)])]
    for room,t,rows in groups:
        for x,z,m in rows:
            i=add(pin(x,z,'展存' if m==7 else '', 'rare' if m==7 else t),m)
            fam={0:'wardrobe',1:'med_case',2:'drawer',5:'toolbox',8:'drawer',9:'wardrobe',10:'flight'}.get(m)
            if fam and i%3!=0:alias('loot',i,fam,room)
    # A reward on every usable upper floor, with commensurate value for the detour.
    for x,z,y,m,t in [
        (311,524,75,10,'club'),(361,520,75,2,'archive'),(326,493,75,6,'club'),
        (380,515,74,2,'archive'),(406,528,74,7,'rare'),(404,498,74,8,'study'),
        (-640,5,72,8,'study'),(-635,1,79,5,'tech'),
        (-602,4,72,1,'aid'),(-586,0,79,2,'archive'),(-595,5,86,5,'tech'),
        (-572,0,93,7,'rare'),(-526,5,72,1,'aid'),(-537,1,79,5,'tech'),
        (-627,35,72,2,'study'),(-529,32,72,1,'aid')]:
        add(pin(x,z,'楼上珍藏' if m==7 else '',t,y),m)
    # Desk items are placed on an actual surface. Unrolled items stay empty.
    drop=[
        (-602,-4,'desk','aid',67),(-606,5,'path','tech',65),
        (-655,-3,'desk','study',66),(-641,7,'path','study',65),
        (315,494,'path','club',65),(343,498,'path','archive',65),(362,521,'path','food',65),
        (313,536,'yard','club',65),(352,524,'bench','club',66),(330,518,'bench','archive',66),
        (391,501,'desk','archive',66),(394,511,'desk','study',66),(392,521,'desk','archive',66),
        (387,520,'path','archive',65),(401,515,'path','study',65),(390,528,'yard','archive',65),
        (273,504,'bench','club',66),(292,509,'bench','study',66),(286,525,'desk','club',66),
        (282,477,'yard','archive',65),(267,471,'yard','archive',65),(380,458,'bench','food',66),
        (353,470,'yard','club',65),(289,458,'bench','archive',66),(403,462,'path','food',65),
        (-604,7,'desk','tech',66),(-575,7,'desk','aid',66),(-586,-2,'path','study',65),
        (-636,7,'desk','study',66),(-541,-3,'desk','tech',66),(-527,-3,'desk','tech',66),
        (-529,38,'bench','aid',66),(-554,29,'bench','aid',66),(-568,30,'path','aid',65),
        (-638,38,'desk','study',66),(-624,29,'desk','archive',66),(-641,23,'yard','food',65),
        (-614,23,'bench','campus',66),(-536,17,'path','aid',65),(-522,23,'bench','food',66)]
    for j,(x,z,k,t,y)in enumerate(drop):
        point=pin(x,z,k,t,y)
        if j<4:plan['loose'][230+j]=point
        else:
            i=len(plan['loose']);plan['loose'].append(point)
            if j%2==0:alias('loose',i,'loose_hi' if j%10==0 else 'loose_std',61 if x>0 else 64)
    for p in sites['sites']:
        kind,num=p['source'].split(':')
        if kind not in ('loot','loose'):continue
        src=plan[kind][int(num)]
        if inside(src['x'],src['z'],D) and (p['x'],p['z'])!=(src['x'],src['z']):
            for k in ('x','y','z'):p[k]=src[k]
            p['roomName']='丁家桥'
            if kind=='loot':p['family']={'460':'drawer','462':'toolbox'}.get(num,'wardrobe')
    sites['summary']['byFamily']=dict(Counter(p['family']for p in sites['sites']))
    sites['summary']['totalSites']=len(sites['sites'])
    write(res/'container_sites.json',sites)
    for kind,new in [('laptop',[(395,501,61,'class'),(392,507,61,'class'),(391,517,61,'class'),
                     (-605,7,64,'class'),(-571,7,64,'class'),(-651,7,65,'class'),(-545,7,66,'class')]),
                     ('vault',[(358,498,60,'instrument'),(408,528,61,'strongbox'),(293,522,62,'dispatch'),
                     (-578,-3,64,'strongbox'),(-658,29,67,'instrument'),(-552,37,68,'suitcase')])]:
        f=res/(kind+'_sites.json')
        d=read(f)
        for x,z,r,k in new:
            q=pin(x,z,plan['rooms'][r]['name'],k,66 if kind=='laptop' else 65)
            q['face']='south'
            if kind=='laptop':q['desk']=False
            d.append(q)
        write(f,d)
    # Re-home the three old waves and refresh exterior waves during pathfinding.
    for j,(x,z)in enumerate([(-647,18),(-593,20),(-534,18),(-631,34),(-548,33)]):
        e=pin(x,z,'','dingjiaqiao')
        if j<3:plan['enemies'][64+j]=e
        else:plan['enemies'].append(e)
    for x,z in [(321,474),(356,472),(377,482),(395,514),(280,514),(337,510),(369,529)]:
        plan['enemies'].append(pin(x,z,'','sipailou'))
    for k,pts in [('loot',plan['loot']),('loose',plan['loose']),('enemies',plan['enemies']),
                  ('laptops',read(res/'laptop_sites.json')),('vault',read(res/'vault_sites.json'))]:
        for p in pts:
            x,z,y=p['x'],p['z'],p['y']
            if not (inside(x,z,S)or inside(x,z,D)):continue
            col=v[z-Z,x-X]
            here=states[col[y-48]]
            assert col[y-49] and (here=='air' or k=='loot' and here.startswith('seuraid:')),(k,p,here,states[col[y-49]])
            if k=='vault' and p['kind']in ('strongbox','locker13'):assert not col[y-47]
    write(res/'jiulong.json',plan)
    points.verify(res)

def navigation(v,states,res,nav):
    info=read(res/'fold.json')
    mapped=dict(zip(mesh.OPS,info['sites']));mapped[1900,-246]=info['track']
    report=route.rebuild(res,make_field(v[:,:,16:32],states),X,Z,lambda x,z:mapped[x,z],nav)
    assert not report['issues'] and not report['access']['missing'],report
    info['lengths']=[round(d)for d in report['main']]
    write(res/'fold.json',info)
    plan=read(res/'jiulong.json')
    walk=np.load(nav/'field.npy')
    for x,z in sum(DOORS.values(),[]):assert walk[z-Z,x-X],(x,z)
    grid=np.fromfile(nav/'map.bin',dtype=np.uint8).reshape(walk.shape)
    trips=[(route._xz(a),route._xz(b))for a in plan['ends']for b in EXITS]
    lines=route._solve(grid,trips,X,Z)
    write(res/'triad_paths.json',[route._anchors(p,grid,X,Z,7)for p in lines])
    plan['ends']+=EXITS
    write(res/'jiulong.json',plan)
    write(nav/'palette.json',states);np.save(nav/'surface.npy',v[:,:,16:32])
    upper=library.check(res,nav)
    assert not upper['missing'] and upper['upstairs']==20
    points.verify(res)
    report.update(annex=[round(route._length(p))for p in lines],library=upper)
    write(nav/'report.json',report)
    write(res/'triad.json',dict(schema=1,markers=['fold-3'],annex=[7,8],rooms=list(range(60,71))))
    print('recalculated',report,flush=True)
    return report
