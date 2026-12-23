"""Make the studio scene open on both models with a project-relative render path."""
import bpy
from pathlib import Path
def setup():
    for im in bpy.data.images:
        if im.name.startswith('campus_bin'):
            assert im.packed_file
            im.filepath_raw='//assets/seuraid/textures/block/campus_bin.png'
    scene=bpy.context.scene
    scene.render.filepath='//pair.png'
    for area in bpy.context.screen.areas:
        if area.type!='VIEW_3D':continue
        v=area.spaces.active
        v.overlay.show_overlays=False
        v.shading.type='SOLID'
        v.shading.color_type='TEXTURE'
        v.shading.light='STUDIO'
        v.shading.show_cavity=True
        v.shading.cavity_type='WORLD'
        v.region_3d.view_perspective='ORTHO'
        v.region_3d.view_rotation=scene.camera.rotation_euler.to_quaternion()
        v.region_3d.view_distance=2.37
        v.region_3d.view_location=(0,0,.5)
        v.clip_start=.005
    scene.cycles.device='CPU'
if __name__=='__main__':
    setup()
    bpy.context.preferences.filepaths.save_version=0
    bpy.ops.wm.save_as_mainfile(filepath=str(Path(__file__).parent/'product/campus_bin.blend'),compress=True)
