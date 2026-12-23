"""Blender 4.4. Meshes are read directly from the exported Java block models."""
import bpy,sys,json,math
from mathutils import Vector
from pathlib import Path
main=Path(__file__).resolve().parent
out=main/'product'
root=out/'assets/seuraid'
argv=sys.argv[sys.argv.index('--')+1:] if '--'in sys.argv else []
fast='draft' in argv
bpy.ops.wm.read_factory_settings(use_empty=True)
scene=bpy.context.scene
scene.unit_settings.system='METRIC'
scene.render.engine='CYCLES'
scene.render.image_settings.file_format='PNG'
scene.render.image_settings.color_mode='RGB'
scene.render.resolution_percentage=100
scene.cycles.samples=10 if fast else 42
scene.cycles.use_denoising=True
scene.cycles.max_bounces=5
scene.cycles.diffuse_bounces=3
scene.cycles.glossy_bounces=2
scene.cycles.adaptive_threshold=.045
scene.cycles.use_adaptive_sampling=True
scene.render.film_transparent=False
scene.view_settings.view_transform='AgX'
scene.view_settings.look='AgX - Medium High Contrast'
scene.view_settings.exposure=0.2
pref=bpy.context.preferences.addons['cycles'].preferences
try:
    pref.compute_device_type='OPTIX'
    pref.refresh_devices()
    for d in pref.devices:d.use=d.type=='OPTIX'
    if any(d.use for d in pref.devices):scene.cycles.device='GPU'
except Exception:pass
world=bpy.data.worlds.new('Softbox')
world.use_nodes=True
world.node_tree.nodes['Background'].inputs[0].default_value=(.69,.81,.99,1)
world.node_tree.nodes['Background'].inputs[1].default_value=.45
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
        node=nt.nodes.new('ShaderNodeTexImage')
        node.location=(-480,300);node.image=tex;node.interpolation='Closest'
        nt.links.new(node.outputs['Color'],p.inputs['Base Color'])
    return m
atlas=bpy.data.images.load(str(root/'textures/block/campus_bin.png'))
atlas.pack()
mats={'coat':shader('Powder coat',(1,1,1),.62,.05,atlas),
      'wood':shader('Oak',(1,1,1),.78,0,atlas),
      'metal':shader('Satin steel',(1,1,1),.49,.35,atlas),
      'cell':shader('Solar glass',(1,1,1),.32,.17,atlas)}
background=shader('Chalk',(.53,.625,.666),.93)
def look(obj,at=(0,0,.49)):
    obj.rotation_euler=(Vector(at)-obj.location).to_track_quat('-Z','Y').to_euler()
def lamp(name,pos,size,w,color):
    l=bpy.data.lights.new(name,'AREA');l.energy=w;l.shape='DISK';l.size=size;l.color=color
    o=bpy.data.objects.new(name,l);scene.collection.objects.link(o);o.location=pos;look(o)
lamp('Daylight',(-1.85,-2.1,3.1),2.1,153,(1,.927,.84))
lamp('Soft fill',(2.4,-1.2,1.87),2.2,69,(.85,.935,1.0))
lamp('Edge',(0.25,1.45,2.5),1.6,108,(1,.94,.82))
cam=bpy.data.cameras.new('Orthographic')
cam.type='ORTHO'
camera=bpy.data.objects.new('View',cam);scene.collection.objects.link(camera)
scene.camera=camera
bpy.ops.mesh.primitive_plane_add(size=300,location=(0,0,-.00025))
floor=bpy.context.active_object;floor.name='Studio floor';floor.data.materials.append(background)
data=json.loads((main/'parts.json').read_bytes())['parts']
# Minecraft face UV: top left, top right, lower right, lower left.
sides={'north':[6,2,0,4],'south':[3,7,5,1],'east':[7,6,4,5],
       'west':[2,3,1,0],'up':[2,6,7,3],'down':[1,5,4,0]}
def create(state):
    name='campus_bin'+('_checked' if state else '')
    doc=json.loads((root/'models/block'/(name+'.json')).read_bytes())
    coll=bpy.data.collections.new('已搜查' if state else '未搜查')
    scene.collection.children.link(coll)
    parent=bpy.data.objects.new(name,None);coll.objects.link(parent)
    parent.empty_display_size=.10
    clusters={}
    for i,(el,p)in enumerate(zip(doc['elements'],data,strict=True)):
        if p['group'] not in clusters:
            node=bpy.data.objects.new(p['group'],None);coll.objects.link(node);node.parent=parent
            node.empty_display_size=.06
            clusters[p['group']]=node
        verts=[]
        for j in range(8):
            x,y,z=[el['to' if j&bit else 'from'][k]for k,bit in enumerate((4,2,1))]
            verts.append(((8-x)/16,(z-8)/16,y/16))
        me=bpy.data.meshes.new(p['name']);me.from_pydata(verts,[],[list(reversed(s))for s in sides.values()])
        me.update()
        uv=me.uv_layers.new(name='UVMap')
        for n,(side,ids)in enumerate(sides.items()):
            poly=me.polygons[n]
            u,v,a,b=el['faces'][side]['uv']
            corners=[(u,16-v),(a,16-v),(a,16-b),(u,16-b)]
            for li in poly.loop_indices:
                c=corners[ids.index(me.loops[li].vertex_index)]
                uv.data[li].uv=(c[0]/16,c[1]/16)
            assert poly.center.dot(poly.normal)-sum(Vector(verts[q]).dot(poly.normal)for q in range(8))/8>0,side
        ob=bpy.data.objects.new('%02d '%i+p['name'],me);coll.objects.link(ob)
        ob.parent=clusters[p['group']]
        typ='wood' if '防腐木' in p['name'] else 'cell' if '太阳能板' in p['name'] else 'metal' if any(n in p['name']for n in ['包边','拉手','黄铜','折边','钢架','立柱']) else 'coat'
        me.materials.append(mats[typ])
    if not fast:
        bpy.ops.object.select_all(action='DESELECT')
        for ob in coll.objects:ob.select_set(True)
        bpy.context.view_layer.objects.active=parent
        bpy.ops.export_scene.gltf(filepath=str(out/(name+'.glb')),use_selection=True,
                                  export_format='GLB',export_animations=False,export_yup=True)
    return parent
objs=[create(0),create(1)]
def shot(n,x,y,z,span,width,height,offset=0):
    camera.location=(x,y,z+.48);look(camera,(0,0,.48+offset));cam.ortho_scale=span
    scene.render.resolution_x=width
    scene.render.resolution_y=height
    scene.render.filepath=str(main/(n+'.png'))
    bpy.ops.render.render(write_still=True)
def arrange(x,y):
    objs[0].location=(x,0,0);objs[1].location=(y,0,0)
arrange(0,50)
if fast:
    shot('proof',1.53,-2.9,1.25,1.65,840,840)
    arrange(50,0)
    shot('proof_open',-1.52,-2.85,1.47,1.65,840,840)
else:
    shot('hero',1.53,-2.9,1.22,1.68,1850,1850)
    arrange(50,0)
    shot('opened',-1.37,-2.8,1.55,1.71,1750,1750)
    arrange(-.73,.73)
    for ob in objs:ob.rotation_euler.z=.475
    shot('pair',0,-3,1.15,3.06,2400,1420)
    bpy.ops.object.select_all(action='DESELECT')
    bpy.context.view_layer.objects.active=objs[0]
    bpy.ops.wm.save_as_mainfile(filepath=str(out/'campus_bin.blend'),compress=True)
