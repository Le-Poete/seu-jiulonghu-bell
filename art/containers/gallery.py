"""Render the actual item models for the Jiulonghu exhibition."""
import sys, json, math, bpy
from pathlib import Path
from mathutils import Matrix,Vector
D=Path(__file__).resolve().parent
ROOT=D.parents[1]
RES=ROOT/'res'
BIN=D/'campus_bin'
OUT=ROOT/'build/containers'
OUT.mkdir(parents=True,exist_ok=True)
args=sys.argv[sys.argv.index('--')+1:] if '--' in sys.argv else []
draft='full' not in args
cname=args[0] if args else 'album'
def opt(k,default):
    return next((arg.split('=')[1]for arg in args if arg.startswith(k+'=')),default)

def data():
    assets=RES/'assets/seuraid'
    models={}
    for path in sorted((assets/'blockstates').glob('*.json')):
        if path.stem in ('find','vault_top'):continue
        variants=json.loads(path.read_bytes())['variants']
        model=next(v for k,v in variants.items()if 'facing=north' in k and
                   any(t in k for t in ['stage=0','checked=false','lit=true']))
        assert model.get('y',0)==0
        assert model['model']=='seuraid:block/'+path.stem
        models[path.stem]=json.loads((assets/'models/block'/path.name).read_bytes())
    models['campus_bin']=json.loads((BIN/'product/assets/seuraid/models/block/campus_bin.json').read_bytes())
    return models

models=data()
bpy.ops.wm.read_factory_settings(use_empty=True)
scene=bpy.context.scene
scene.render.engine='CYCLES'
scene.cycles.samples=12 if draft else 56
scene.cycles.use_denoising=True
scene.cycles.max_bounces=5
scene.cycles.diffuse_bounces=3
scene.cycles.glossy_bounces=2
scene.cycles.adaptive_threshold=.07 if draft else .032
scene.cycles.use_adaptive_sampling=True
scene.render.image_settings.file_format='PNG'
scene.render.image_settings.color_mode='RGB'
scene.render.resolution_percentage=100
scene.view_settings.view_transform='AgX'
scene.view_settings.look='AgX - Medium High Contrast'
scene.view_settings.exposure=float(opt('ev',.12))
pref=bpy.context.preferences.addons['cycles'].preferences
try:
    pref.compute_device_type='OPTIX'
    pref.refresh_devices()
    for dev in pref.devices:dev.use=dev.type=='OPTIX'
    if any(d.use for d in pref.devices):scene.cycles.device='GPU'
except Exception:pass
world=bpy.data.worlds.new('Sky')
world.use_nodes=True
world.node_tree.nodes['Background'].inputs[0].default_value=(.70,.805,1.0,1)
world.node_tree.nodes['Background'].inputs[1].default_value=.37
scene.world=world
def shader(name,color,roughness=.56,metal=0,tex=None):
    m=bpy.data.materials.new(name);m.use_nodes=True
    nt=m.node_tree
    p=nt.nodes['Principled BSDF']
    p.inputs['Base Color'].default_value=(*color,1)
    p.inputs['Roughness'].default_value=roughness
    p.inputs['Metallic'].default_value=metal
    p.inputs['Specular IOR Level'].default_value=.22
    if tex:
        path=(BIN/'product' if tex=='seuraid:block/campus_bin' else RES)/('assets/'+tex.split(':')[0]+'/textures/'+tex.split(':')[1]+'.png')
        im=bpy.data.images.load(str(path),check_existing=True)
        if not im.packed_file:im.pack()
        node=nt.nodes.new('ShaderNodeTexImage');node.image=im;node.interpolation='Closest'
        nt.links.new(node.outputs['Color'],p.inputs['Base Color'])
        if 'laptop' in tex:
            nt.links.new(node.outputs['Color'],p.inputs['Emission Color'])
            p.inputs['Emission Strength'].default_value=.22
    return m
ma={}
def getmat(path,name,i):
    key=Path(path).stem
    rough,metal=.64,.04
    if key in ['pig_steel','pig_bronze','pig_silver','pig_gold','pig_yellow','pig_dark','pig_ink']:rough,metal=.45,.32
    if key in ['instrument','locker13','dispatch','strongbox']:rough,metal=.49,.15
    if key in ['pig_bark','pig_wood','pig_card','pig_grass']:rough,metal=.80,0
    if name=='campus_bin' and bininfo[i]['name'].find('太阳能板')!=-1:
        rough,metal=.35,.17;key+='glass'
    if key not in ma:ma[key]=shader(key,(1,1,1),rough,metal,path)
    return ma[key]
bininfo=json.loads((BIN/'parts.json').read_bytes())['parts']
sides={'north':[6,2,0,4],'south':[3,7,5,1],'east':[7,6,4,5],'west':[2,3,1,0],'up':[2,6,7,3],'down':[1,5,4,0]}
def default_uv(e,side):
    x,y,z=e['from'];X,Y,Z=e['to']
    return {'north':[16-X,16-Y,16-x,16-y],'south':[x,16-Y,X,16-y],
            'east':[16-Z,16-Y,16-z,16-y],'west':[z,16-Y,Z,16-y],
            'up':[x,z,X,Z],'down':[x,16-Z,X,16-z]}[side]
def xyz(v):return Vector(((8-v[0])/16,(v[2]-8)/16,v[1]/16))
def spawn(name,at,yaw):
    doc=models[name]
    coll=bpy.data.collections.new(name)
    scene.collection.children.link(coll)
    node=bpy.data.objects.new(name,None);coll.objects.link(node)
    node.location=at;node.rotation_euler.z=math.radians(yaw)
    for i,e in enumerate(doc['elements']):
        verts=[]
        for j in range(8):
            v=Vector([e['to' if j&bit else 'from'][k]for k,bit in enumerate((4,2,1))])
            if 'rotation'in e:
                rot=e['rotation'];o=Vector(rot['origin'])
                assert not rot.get('rescale',False)
                v=o+Matrix.Rotation(math.radians(rot['angle']),3,rot['axis'].upper())@(v-o)
            verts.append(xyz(v))
        me=bpy.data.meshes.new(name);me.from_pydata(verts,[],[list(reversed(s))for s in sides.values()]);me.update()
        uvl=me.uv_layers.new(name='UVMap')
        slots={}
        for n,(side,ids)in enumerate(sides.items()):
            face=e['faces'][side]
            poly=me.polygons[n]
            u,v,a,b=face.get('uv',default_uv(e,side))
            uv=[(u,16-v),(a,16-v),(a,16-b),(u,16-b)]
            step=face.get('rotation',0)//90
            for li in poly.loop_indices:
                h=uv[(ids.index(me.loops[li].vertex_index)+step)%4]
                uvl.data[li].uv=(h[0]/16,h[1]/16)
            path=face['texture']
            while path.startswith('#'):path=doc['textures'][path[1:]]
            mat=getmat(path,name,i)
            if mat not in slots:slots[mat]=len(slots);me.materials.append(mat)
            poly.material_index=slots[mat]
            assert poly.center.dot(poly.normal)-sum(Vector(verts[q]).dot(poly.normal)for q in range(8))/8>0,side
        ob=bpy.data.objects.new('%s %02d'%(name,i),me)
        coll.objects.link(ob);ob.parent=node
    return node
def look(obj,at):
    obj.rotation_euler=(Vector(at)-obj.location).to_track_quat('-Z','Y').to_euler()
def lamp(name,pos,size,w,color,at=(0,0,1)):
    l=bpy.data.lights.new(name,'AREA');l.energy=w;l.shape='DISK';l.size=size;l.color=color
    o=bpy.data.objects.new(name,l);scene.collection.objects.link(o);o.location=pos;look(o,at)
def box(name,pos,span,material,bevel=0):
    bpy.ops.mesh.primitive_cube_add(size=1,location=pos)
    o=bpy.context.object;o.name=name
    for p in o.data.vertices:
        for i,d in enumerate(span):p.co[i]*=d
    o.data.update()
    o.data.materials.append(material)
    if bevel:
        m=o.modifiers.new(name='Edge',type='BEVEL')
        m.width=bevel;m.segments=3;m.harden_normals=True
    return o

floor=shader('Mist',(.338,.43,.53),.86)
top=shader('Porcelain',(.72,.74,.736),.72)
stone=shader('Concrete',(.51,.575,.61),.65)
base=shader('Inky blue',(.022,.051,.087),.48,.25)
brass=shader('Brass',(.84,.488,.147),.40,.47)
def tier(n,w,y,z,dep):
    desk='tier %d'%n
    box(desk+' footing',(0,y,(z-.13)/2),(w-.19,dep-.16,z-.13),base,.028)
    box(desk+' gold',(0,y,z-.13),(w-.115,dep-.09,.025),brass,.007)
    box(desk+' edge',(0,y,z-.099),(w-.09,dep-.075,.05),base,.010)
    box(desk+' porcelain',(0,y,z-.04),(w,dep,.08),top,.015)
    if z>.38:
        box(desk+' side',(0,y,(z-.19)/2),(w-.06,dep-.06,z-.19),stone,.02)
def compose():
    rows=[
     (1.76,1.75,1.48,[('satchel',26),('locker',22),('strongbox',16),('locker13',-16),('campus_bin',-23),('crate',-26)]),
     (0,.935,1.48,[('drawer',24),('first_aid',21),('relic',16),('parcel',-19),('toolbox',-22),('flight',-26)]),
     (-1.76,.21,1.39,[('folio',27),('cooler',22),('dispatch',18),('laptop',-7),('suitcase',-18),('instrument',-22),('duffel',-24)])]
    seen=[]
    for i,(y,z,pitch,line)in enumerate(rows):
        tier(i,(len(line)-1)*pitch+1.72,y,z,1.76)
        for j,(name,angle)in enumerate(line):
            x=(j-(len(line)-1)/2)*pitch
            spawn(name,(x,y-(.047 if i else 0),z+.0003),angle)
            seen.append(name)
    assert len(seen)==len(set(seen)) and set(seen)==set(models)
    print('COMPLETE',len(seen),sum(len(v['elements'])for v in models.values()),seen)

bpy.ops.mesh.primitive_plane_add(size=400,location=(0,0,-.001))
bpy.context.object.data.materials.append(floor)
compose()
lamp('Daylight',(-5.9,-5.5,9.0),4.0,1590,(1,.923,.835))
lamp('Soft fill',(5.0,-4.9,5.6),5.8,525,(.81,.93,1.0))
lamp('Edge',(1.2,4.1,7.1),4.35,840,(1,.968,.863),(0,1.4,1.5))
cam=bpy.data.cameras.new('Orthographic')
cam.type='ORTHO'
camera=bpy.data.objects.new('View',cam);scene.collection.objects.link(camera)
scene.camera=camera
theta=math.radians(float(opt('angle',29.5)))
target=(0,0,float(opt('height',1.73)))
camera.location=Vector(target)+Vector((0,-math.cos(theta),math.sin(theta)))*20
look(camera,target)
cam.ortho_scale=float(opt('span',11.1))
scene.render.resolution_x=int(opt('width',1440 if draft else 5120))
scene.render.resolution_y=round(scene.render.resolution_x/float(opt('aspect',5120/3000)))
scene.render.filepath=str(OUT/(cname+'.png'))
bpy.ops.render.render(write_still=True)
