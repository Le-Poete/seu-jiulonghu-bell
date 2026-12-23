"""Generate the editable project, standalone Java models and model-only preview pack."""
from pathlib import Path
import base64, json, uuid, zipfile
import paint
DIR=Path(__file__).resolve().parent
OUT=DIR/'product'
ASSETS=OUT/'assets'/'seuraid'
ATLAS=ASSETS/'textures/block/campus_bin.png'
FACES=('north','south','east','west','up','down')
DISPLAY=dict(gui=dict(rotation=[27,211,0],translation=[0,0,0],scale=[.69]*3),
    ground=dict(translation=[0,3,0],scale=[.32]*3),
    fixed=dict(rotation=[0,0,0],translation=[0,0,0],scale=[1]*3),
    firstperson_righthand=dict(rotation=[0,135,0],translation=[0,0,0],scale=[.37]*3),
    thirdperson_righthand=dict(rotation=[75,45,0],translation=[0,2.5,0],scale=[.36]*3))
def dump(p,data):
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_text(json.dumps(data,ensure_ascii=False,separators=(',',':'))+'\n',encoding='utf8',newline='\n')
def uid(s):return str(uuid.uuid5(uuid.NAMESPACE_DNS,'seu-campus-bin-'+s))
def build_form():
    parts=[]
    def part(label,lo,hi,base,act='',**faces):
        assert all(l<h for l,h in zip(lo,hi)),label
        assert not set(faces).difference(FACES)
        parts.append(dict(name=label,group=group,lo=lo,hi=hi,act=act,
                          mats={f:faces.get(f,base) for f in FACES}))
    group='01 · 防滑底座'
    for x in (1.8,11.8):
        for z in (4.75,11.65):part('橡胶脚垫',[x,0,z],[x+2.4,.4,z+1.35],'deep')
    part('踢脚',[1.25,.4,4.22],[14.75,1.18,13.3],'ink',north='slate',up='slate')
    part('通风条',[3.1,.5,4.18],[12.9,1.04,4.22],'ink',north='grate')
    part('底框',[.92,1.18,3.72],[15.08,1.45,13.55],'steel',up='bright',north='slate')
    group='02 · 钢架与背板'
    part('后检修板',[1.67,1.45,12.72],[14.33,13.88,13.4],'shadow',south='louvre')
    for y in [2.2,8.85,12.68]:
        part('背梁',[1.67,y,13.4],[14.33,y+.24,13.57],'steel',up='bright')
    for x in [1,14.33]:
        part('外侧立柱',[x,1.45,4.2],[x+.67,13.90,13.45],'slate',north='steel')
        part('包边',[x-.08,1.45,3.58],[x+.75,13.90,4.2],'porcelain',north='highlight')
    part('中间立柱',[7.64,1.45,4.58],[8.36,13.88,12.72],'shadow',north='ink')
    part('正面门缝',[7.76,1.45,3.65],[8.24,9.91,4.58],'ink',north='slate')
    part('上分隔',[7.64,9.91,3.7],[8.36,13.88,4.58],'steel',north='porcelain')
    group='03 · 木纹侧格栅'
    for x,s in [(.8,'west'),(15.,'east')]:
        # All signs are separate so paint, frame, and emblems remain editable.
        for j in range(5):
            z=4.61+j*1.68
            part('防腐木 %d'%(j+1),[x,2.12,z],[x+.2,11.18,z+1.45],'rust',up='clay',**{s:'oak'})
        part('侧百叶',[x,11.62,4.61],[x+.2,13.31,12.78],'ink',**{s:'vents'})
        a=x-.2 if x<1 else x+.2
        part('穹顶铭牌',[a,5.19,6.14],[a+.2,10.27,11.22],'ink',**{s:'badge'})
    group='04 · 雨棚与光伏板'
    part('挡雨内檐',[.88,13.9,3.14],[15.12,14.22,13.57],'shadow',north='ink')
    part('雨棚本体',[.50,14.22,2.25],[15.50,15.28,13.75],'slate',up='steel',north='trim')
    part('檐口折边',[.72,15.28,2.49],[15.28,15.61,13.51],'steel',up='bright',north='bright')
    part('顶面密封条',[1.08,15.61,2.83],[14.92,15.8,13.17],'ink')
    part('太阳能板',[1.43,15.8,3.16],[14.57,15.96,12.84],'shadow',up='solar')
    part('感应灯',[6.85,14.035,2.46],[9.15,14.22,2.92],'gold','light',down='ivory')
    group='05 · 双投口'
    for x0,x1,rail,edge in [(1.75,7.63,'amber','gold'),(8.37,14.25,'cobalt','aqua')]:
        part('内衬',[x0,10.28,7.24],[x1,13.90,7.56],'shadow',north='flap')
        part('内檐阴影',[x0,13.49,4.11],[x1,13.90,7.24],'deep')
        part('回弹板',[x0+.31,10.57,6.95],[x1-.31,13.18,7.24],'ink',north='flap')
        part('投放沿',[x0,9.95,3.28],[x1,10.28,7.24],rail,up=edge)
        for a in [x0,x1-.21]:
            part('内壁',[a,10.28,4.11],[a+.21,13.49,7.24],'shadow')
            part('投口包边',[a,10.28,3.57],[a+.21,13.49,4.11],rail)
        part('标识上沿',[x0,13.49,3.57],[x1,13.81,4.11],rail,down=edge)
    for x in [1.76,8.36]:part('悬挑横梁',[x,9.64,4.39],[x+5.88,9.95,10.2],'ink',north='steel')
    group='06 · 可回收物'
    part('回收桶',[8.38,1.48,4.34],[14.19,9.61,12.48],'darkblue')
    part('蓝色门板',[8.34,1.51,3.65],[14.17,9.58,4.34],'darkblue',north='return',up='cobalt')
    part('蓝色拉手',[10.07,8.39,3.47],[12.43,8.85,3.65],'steel',north='grip',up='bright')
    group='07 · 其他垃圾抽屉'
    # The entire carrier slides by 3.2 model units without leaving a single block.
    def sled(name,lo,hi,base,**f):part(name,lo,hi,base,'slide',**f)
    sled('米白门板',[1.83,1.51,3.65],[7.6,9.58,4.34],'porcelain',north='refuse',up='highlight')
    sled('银色拉手',[3.56,8.39,3.47],[5.92,8.85,3.65],'steel',north='grip',up='bright')
    sled('内胆底',[1.99,1.64,4.34],[7.46,2.05,12.34],'ink')
    for a in (1.99,7.21):
        sled('内胆侧壁',[a,2.05,4.34],[a+.25,9.1,12.34],'slate')
        u=a-.065 if a<5 else a+.25
        sled('导轨',[u,3.38,4.34],[u+.065,3.82,12.34],'steel',up='bright')
        sled('压袋圈',[a-.075,9.10,4.34],[a+.325,9.40,12.34],'ink',up='lead')
    sled('桶体背板',[2.24,2.05,12.08],[7.21,9.10,12.34],'ink')
    group='08 · 内胆与废纸'
    sled('束口袋',[2.26,6.66,4.35],[7.19,8.33,11.84],'bag')
    sled('袋褶',[2.26,8.33,4.35],[3.63,8.86,10.78],'lead')
    sled('废纸团',[5.39,8.33,4.49],[6.98,9.15,5.93],'paper',up='ivory')
    sled('折页',[5.7,9.15,4.85],[6.7,9.41,5.6],'ivory')
    sled('空罐',[2.44,8.86,4.72],[3.52,9.54,6.1],'teal',up='can',north='can')
    sled('旧借书单',[3.69,8.33,4.51],[5.31,9.27,6.28],'paper',up='letter')
    group='09 · 搜刮状态'
    part('锁槽',[7.65,7.93,3.39],[8.35,9.52,3.65],'ink')
    part('黄铜锁扣',[7.68,8.20,3.17],[8.32,9.27,3.39],'bronze','latch',north='live',up='gold')
    return parts

def at_stage(p,k):
    p=dict(p,lo=p['lo'][:],hi=p['hi'][:],mats=p['mats'].copy())
    if p['act']=='slide':
        for key in ('lo','hi'):p[key][2]=round(p[key][2]-k*3.18,4)
    if k==1:
        if p['act']=='latch':p['mats'].update(north='spent',up='steel',east='slate',west='slate',down='slate')
        if p['act']=='light':p['mats']={f:'ash' for f in FACES}
    return p

def export(k,tiles,parts):
    name='campus_bin'+('_checked' if k else '')
    path='seuraid:block/'+name
    java=dict(parent='minecraft:block/block',ambientocclusion=False,display=DISPLAY,
        textures={'bin':'seuraid:block/campus_bin','particle':'#bin'},elements=[])
    src='data:image/png;base64,'+base64.b64encode(ATLAS.read_bytes()).decode()
    texture=dict(path='',relative_path='',name=ATLAS.name,folder='block',namespace='seuraid',id='0',
                 mode='bitmap',width=256,height=256,uv_width=256,uv_height=256,
                 visible=True,saved=False,uuid=uid('atlas'),source=src)
    project=dict(meta=dict(format_version='4.10',model_format='java_block',box_uv=False),
                 name=name,model_identifier=name,ambientocclusion=False,visible_box=[1,1,0],
                 resolution=dict(width=256,height=256),elements=[],outliner=[],textures=[texture],display=DISPLAY)
    groups={}
    for i,b in enumerate(parts):
        p=at_stage(b,k)
        assert all(0<=a<c<=16 for a,c in zip(p['lo'],p['hi']))
        bf={f:dict(uv=tiles[p['mats'][f]].uv,texture=0)for f in FACES}
        jf={f:dict(uv=[u/16 for u in bf[f]['uv']],texture='#bin')for f in FACES}
        cube={'from':p['lo'],'to':p['hi']}
        java['elements'].append(dict(cube,faces=jf))
        key=uid('cube%d'%i)
        bb=dict(cube,name=p['name'],faces=bf,type='cube',uuid=key,autouv=0,box_uv=False,
                origin=[8,8,8],color=i%8,export=True,locked=False,visibility=True)
        project['elements'].append(bb)
        bucket=groups.setdefault(p['group'],dict(name=p['group'],origin=[8,8,8],uuid=uid(p['group']),isOpen=False,children=[]))
        bucket['children'].append(key)
    project['outliner']=list(groups.values())
    dump(OUT/f'{name}.bbmodel',project)
    dump(ASSETS/f'models/block/{name}.json',java)
    dump(ASSETS/f'items/{name}.json',dict(model=dict(type='minecraft:model',model=path)))
    return java

def generate():
    ATLAS.parent.mkdir(parents=True,exist_ok=True)
    tiles=paint.build(ATLAS)
    parts=build_form()
    dump(DIR/'parts.json',dict(parts=parts,uv={k:v.uv for k,v in tiles.items()}))
    for k in (0,1):export(k,tiles,parts)
    dump(OUT/'pack.mcmeta',dict(pack=dict(min_format=[97,1],max_format=[97,1],description='九龙湖 · 分类垃圾桶 | 独立模型预览')))
    write_pack(DIR/'BinPreview.zip')
    print(len(parts),'cubes',len(set(p['group'] for p in parts)),'groups')

def write_pack(file):
    with zipfile.ZipFile(file,'w',zipfile.ZIP_DEFLATED)as p:
        p.write(OUT/'pack.mcmeta','pack.mcmeta')
        for f in sorted(ASSETS.rglob('*')):
            if f.is_file():p.write(f,f.relative_to(OUT).as_posix())
if __name__=='__main__':generate()
