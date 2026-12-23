"""Procedural pixel-art UV tiles for one recycling station. No input bitmaps."""
from random import Random
from pathlib import Path
from struct import pack
import zlib
from math import cos,sin,pi,floor
def rgb(hex,shift=0):
    return tuple(max(0,min(255,int(hex[i:i+2],16)+shift)) for i in (0,2,4))
INK='111d2a'; DEEP='081321'; STEEL='516779'; SLATE='293f53'; LIT='8298a5'
ICE='f4f7ee'; PORC='e1e4d9'; BLUE='1869a5'; SKY='65d4ed'
ORANGE='e39a31'; BRASS='f7bc4b'; YELLOW='ffe19b'; GOLD='cf8e32'
ALL={}
class Tile:
    def __init__(self,key,w,h,base,noise=2,gradient=0):
        ALL[key]=self;self.w=w;self.h=h
        rng=Random(key)
        self.p=[[rgb(base,round(gradient*(.5-j/h))+rng.randint(-noise,noise))for i in range(w)]for j in range(h)]
    def r(self,x,y,w,h,c):
        assert 0<=x<=x+w<=self.w and 0<=y<=y+h<=self.h,(x,y,w,h,c)
        for j in range(y,y+h):self.p[j][x:x+w]=[rgb(c) if isinstance(c,str) else c]*w
    def dot(self,x,y,c):self.r(x,y,1,1,c)
    def edge(self,hi,lo,n=0):
        w,h=self.w-2*n,self.h-2*n
        self.r(n,n,w,1,hi);self.r(n,n,1,h,hi)
        self.r(n,n+h-1,w,1,lo);self.r(n+w-1,n,1,h,lo)
    def mark(self,x,y,s,c):
        for k,ch in enumerate(s):
            grid={'S':'74617','E':'74647','U':'55557','1':'26227','9':'75717','0':'75557','2':'71747','-':'00700',' ':'00000','J':'71157','L':'44447','H':'55755','A':'25755','B':'65656'}[ch]
            for j,line in enumerate(grid):
                for i in range(3):
                    if int(line)&(4>>i):self.dot(x+k*4+i,y+j,c)
    def screw(self,x,y):
        self.r(x,y,2,2,INK);self.r(x,y,1,1,'c3d0ce');self.dot(x+1,y+1,STEEL)
    def polygon(self,vertices,c):
        for j in range(self.h):
            line=[]
            for k,(x,y) in enumerate(vertices):
                u,v=vertices[k-1]
                if min(y,v)<=j+.5<max(y,v):line.append(round(x+(j+.5-y)*(u-x)/(v-y)))
            line.sort()
            for x,u in zip(line[::2],line[1::2]):self.r(x,j,u-x,1,c)

def tiles():
    ALL.clear()
    colors={'ink':INK,'deep':DEEP,'steel':STEEL,'shadow':'172737','slate':SLATE,
      'bright':LIT,'porcelain':PORC,'highlight':ICE,'gold':BRASS,'bronze':GOLD,'amber':ORANGE,
      'orange':'bb6523','ivory':'fffae6','cobalt':BLUE,'darkblue':'144271','aqua':SKY,
      'pipe':'7890a0','ash':'52616b','bag':'1a2631','lead':'414f59',
      'paper':'ecd9af','teal':'297777','clay':'a06136','rust':'754027'}
    for n,c in colors.items():Tile(n,8,8,c,2,4)
    # Two coated service panels. Front orientation matches a north facing block.
    for recycle in (True,False):
        t=Tile('return' if recycle else 'refuse',36,46,'176db5' if recycle else 'eeeadd',3,18)
        t.edge('5098d5' if recycle else 'fffef2','0f4b80' if recycle else 'a1a99e')
        icon='f2fffc' if recycle else '243b50'
        if recycle:
            # Three rotating bent arrows separated by negative space.
            for n in range(3):
                a=n*2*pi/3
                vs=[(-5,-9),(-2,-14),(2,-14),(7,-6),(10,-8),(8,0),(0,-3),(3,-4),(0,-10),(-2,-7)]
                t.polygon([(18+dx*cos(a)-dy*sin(a),22+dx*sin(a)+dy*cos(a))for dx,dy in vs],icon)
        else:
            t.r(8,14,20,3,icon);t.r(14,11,8,3,icon);t.r(16,13,4,1,'e8e7d9')
            t.r(10,18,16,3,icon);t.r(11,21,14,9,icon);t.r(12,30,12,2,icon)
            for x in (14,17,20):t.r(x,20,2,9,'e9e7d8')
        t.r(10,36,16,1,'93d6f4' if recycle else '848e92')
        t.r(10,38,10,1,'81bbdd' if recycle else 'a5aaa6')
        t.r(22,38,4,1,'81bbdd' if recycle else 'a5aaa6')
        for x in (3,31):t.screw(x,42)
        t.r(12,3,12,3,'0e3759' if recycle else 'b2b8b3')
        t.r(13,3,10,2,INK);t.r(13,5,10,1,'70b0da' if recycle else 'fffbf2')
    t=Tile('solar',72,42,'172b45',3,8)
    t.edge('49647b','07172b')
    for i in range(8):
        for j in range(4):
            x,y=1+9*i,1+10*j
            t.r(x,y,8,9,'365675')
            t.r(x,y+1,8,7,'1c3654' if (i+j)%3 else '1e3957')
            t.r(x+1,y,6,9,'203f62' if (i+j)%3 else '234367')
            t.r(x+3,y,1,9,'365773')
            for k in [2,6]:t.r(x+1,y+k,6,1,'2c4e6d')
    t.r(1,20,70,1,'536b78');t.r(36,1,1,40,'456176')
    # Campus casting for the side cheek, with the auditorium dome.
    t=Tile('badge',32,32,'1b334d',3,10)
    t.edge('6e8696','101926')
    for x in (2,28):
        for y in (2,28):t.screw(x,y)
    for j,w in enumerate([2,2,6,10,12,14,16,16]):
        t.r(16-w//2,4+j,w,1,BRASS if j<7 else GOLD)
    for x in (12,15,19):t.r(x,9,1,3,YELLOW)
    t.r(5,13,22,2,YELLOW)
    for x in (7,11,15,19,23):t.r(x,15,2,5,BRASS)
    t.r(5,20,22,1,'f9d28c');t.mark(10,23,'SEU',ICE)
    t=Tile('oak',10,52,'b57542',5,24)
    t.edge('e4ad70','77432a')
    for x,y,l,c in [(2,5,19,'c7884c'),(7,16,25,'ac6739'),(5,38,9,'c58752'),(4,4,9,'af683a'),(3,31,10,'ae693d')]:
        t.r(x,y,1,l,c)
    t=Tile('vents',38,10,'1d3444',2,10)
    for i in range(8):
        x=4+i*4;t.r(x,2,2,6,DEEP);t.r(x,8,2,1,'607583')
    t=Tile('louvre',64,60,SLATE,3,14)
    t.edge('536877','121c28')
    for j in [8,13,18,23,28]:
        t.r(9,j,46,3,INK);t.r(9,j,46,1,DEEP);t.r(10,j+3,44,1,'546b7f')
    for a in (3,59):
        for b in (3,55):t.screw(a,b)
    t.r(23,41,18,9,INK);t.mark(24,43,'1902',PORC)
    t=Tile('grip',20,6,STEEL,1,6);t.edge('adc0c5',INK)
    t.r(2,2,16,2,'142334')
    t=Tile('trim',104,9,'23384d',2,0);t.edge('637887','16212c')
    t.mark(46,2,'SEU',ICE)
    for x in (4,94):t.r(x,3,6,3,YELLOW)
    for c,p in [('live',BRASS),('spent','758591')]:
        t=Tile(c,10,12,p,2,12);t.edge('ffe599' if c=='live' else 'a9b6b9','a36725' if c=='live' else '3e4d57')
        t.r(4,4,2,4,INK);t.r(3,4,4,2,INK)
    t=Tile('letter',16,14,'f7f0d9',0,10)
    t.r(2,2,6,2,'aa5151')
    for j in (5,7,9):t.r(2,j,12 if j!=9 else 6,1,'6f8a9f')
    t.r(2,12,12,1,'4b90a4')
    t=Tile('flap',32,16,'142538',2,-14)
    t.edge('060f1c','3a5060');t.r(3,12,26,1,'223649')
    t=Tile('grate',52,6,INK,2,10)
    for i in range(2,51,3):t.r(i,1,1,4,'536674')
    t=Tile('can',8,10,'3ea4af',2,8);t.r(0,0,8,1,'d4e4da');t.r(0,9,8,1,'d4e4da');t.r(3,3,2,4,'f2f6e5')
    return ALL
def png(path,w,h,data):
    def chunk(name,buf):return pack('>I',len(buf))+name+buf+pack('>I',zlib.crc32(name+buf))
    raw=b''.join(b'\x00'+bytes(a for pix in row for a in pix)for row in data)
    path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',pack('>IIBBBBB',w,h,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b''))
def build(path):
    atlas=[[rgb('253344')]*256 for j in range(256)]
    x=y=h=0
    for key,t in sorted(tiles().items(),key=lambda p:-p[1].h):
        w=t.w+4
        if x+w>256:x=0;y+=h;h=0
        h=max(h,t.h+4)
        assert y+h<=256
        for b in range(-2,t.h+2):
            row=t.p[min(t.h-1,max(b,0))]
            atlas[y+b+2][x:x+w]=[row[0]]*2+row+[row[-1]]*2
        t.uv=[x+2,y+2,x+2+t.w,y+2+t.h]
        x+=w
    png(path,256,256,atlas)
    return ALL
