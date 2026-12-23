"""Build a dependency-free turntable from the same cubes and UVs as the game."""
import base64,json
from pathlib import Path
here=Path(__file__).resolve().parent
assets=here/'product/assets/seuraid'
def read(name):
    return json.loads((assets/'models/block'/f'{name}.json').read_bytes())['elements']
faces={'north':[6,2,4],'south':[3,7,1],'east':[7,6,5],'west':[2,3,0],'up':[2,6,3],'down':[1,5,0]}
def corner(e,i):
    x,y,z=[e['to' if i&bit else 'from'][d]for d,bit in enumerate((4,2,1))]
    return [round(8-x,4),round(y-8,4),round(8-z,4)]
def uv(e,f):
    x,y,r,b=e['faces'][f]['uv']
    return [round(v*16)for v in (x,y,r-x,b-y)]
def build():
    geo=[]
    for a,b in zip(read('campus_bin'),read('campus_bin_checked'),strict=True):
        for side,idx in faces.items():
            geo.append([[corner(a,i)for i in idx],uv(a,side),uv(b,side),
                       round(a['from'][2]-b['from'][2],4),list(faces).index(side)])
    s=(here/'viewer.template.html').read_text(encoding='utf8')
    s=s.replace('__GEOMETRY__',json.dumps(geo,separators=(',',':')))
    s=s.replace('__TEXTURE__',base64.b64encode((assets/'textures/block/campus_bin.png').read_bytes()).decode())
    (here/'campus_bin.html').write_text(s,encoding='utf8',newline='\n')
if __name__=='__main__':build()
