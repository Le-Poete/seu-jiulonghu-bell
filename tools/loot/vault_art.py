"""Original articulated campus containers. Run with Python 3.12 and Pillow.

Each model shares its own 256x256 padded atlas across all stages. All faces and
decals are drawn here. The five blocks face north in stage zero; the same hinge
is rotated progressively in the next three stages. Use --check to verify files.
"""
import argparse
from itertools import product
import io
import json
import math
from pathlib import Path
from random import Random

from PIL import Image, ImageDraw

ASSETS = Path(__file__).resolve().parents[2] / "res/assets/seuraid"
NAMES = {
    "dispatch": ("机要文件箱", "Confidential Dispatch Case"),
    "strongbox": ("校级保密柜", "University Strongbox"),
    "suitcase": ("毕业行李箱", "Graduate's Suitcase"),
    "instrument": ("科研仪器箱", "Research Instrument Case"),
    "locker13": ("第十三号柜", "Locker No. 13"),
}
ANGLES = (0, 16, 43, 84)
DARK, INK, NIGHT, NAVY = "101825", "182539", "21334d", "253b61"
GOLD, SUN, EDGE, BRONZE = "edb549", "ffe395", "fff0b6", "a46328"
MILK, PAPER, TAUPE = "fff4d4", "eddfbe", "bca783"
STEEL, SILVER, WHITE, IRON = "718998", "b1c2c6", "e4ebea", "40505d"
BLUE, OCEAN, SKY = "194a85", "216caf", "78cee8"
RUBY, CORAL, PLUM = "aa353b", "f96a4c", "6e2d3b"
COAL, STONE, SMOKE = "212936", "394650", "556675"
YELLOW, ORANGE = "ffd64b", "ed8a23"
TEAL, MINT = "24766f", "62cfc0"
FONT = {
    "0":"75557", "1":"26227", "2":"71747", "3":"71717", "4":"55711",
    "5":"74717", "6":"74757", "7":"71111", "8":"75757", "9":"75717",
    "A":"25755", "E":"74647", "F":"74644", "I":"72227", "J":"11152",
    "K":"55655", "L":"44447", "M":"57755", "N":"57555", "S":"74317",
    "T":"72222", "U":"55557", "X":"55255", "-":"00700", " ":"00000",
}


def rgb(c, shift=0):
    return tuple(max(0, min(255, int(c[i:i+2], 16)+shift)) for i in (0, 2, 4))


class Tile:
    def __init__(self, w, h, c, speckle=0):
        self.w, self.h = w, h
        self.im = Image.new("RGB", (w, h), rgb(c))
        self.pen = ImageDraw.Draw(self.im)
        if speckle:
            rng = Random(w*97+h*17)
            for y in range(h):
                shade = int(3 - 6*y/h)
                for x in range(w):
                    self.im.putpixel((x, y), rgb(c, shade+rng.randint(-speckle, speckle)))

    def r(self, x, y, w, h, c):
        self.pen.rectangle((x, y, x+w-1, y+h-1), fill=rgb(c))

    def edge(self, x, y, w, h, lit, shade):
        self.r(x, y, w, 1, lit)
        self.r(x, y, 1, h, lit)
        self.r(x, y+h-1, w, 1, shade)
        self.r(x+w-1, y, 1, h, shade)

    def line(self, coords, c, width=1):
        self.pen.line(coords, fill=rgb(c), width=width)

    def oval(self, x, y, rx, ry, c):
        self.pen.ellipse((x-rx, y-ry, x+rx, y+ry), fill=rgb(c))

    def text(self, x, y, label, c, k=1):
        for ch in label:
            for dy, mask in enumerate(FONT[ch]):
                for dx in range(3):
                    if int(mask) & (4 >> dx):
                        self.r(x+dx*k, y+dy*k, k, k, c)
            x += 4*k

    def rivets(self, x, y, w, h):
        for i in (x, x+w):
            for j in (y, y+h):
                self.r(i, j, 2, 2, DARK)
                self.r(i, j, 2, 1, SILVER)
                self.r(i, j, 1, 1, WHITE)

    def stripes(self, x, y, w, h):
        for i, j in product(range(w), range(h)):
            self.r(x+i, y+j, 1, 1, (YELLOW if j<h-1 else ORANGE) if (i+j)%9 < 5 else DARK)

    def barcode(self, x, y, w, h):
        self.r(x, y, w, h, PAPER)
        for i in range(1, w-1):
            if i%4==1 or i%7==4 or i%5==3:
                self.r(x+i, y+1, 1, h-2, INK)

    def hall(self, x, y, c, b):
        # A small columned hall with a flag and a stepped copper dome.
        self.r(x+10, y, 1, 3, c)
        self.r(x+11, y, 3, 1, c)
        for row, span in enumerate((5, 9, 11, 11, 15)):
            self.r(x+10-span//2, y+3+row, span, 1, c)
        self.r(x, y+8, 21, 1, b)
        self.r(x, y+9, 21, 1, c)
        for i in (0, 3, 6, 13, 16, 19):
            self.r(x+i, y+10, 2, 5, c)
        self.r(x+9, y+11, 3, 4, b)
        self.r(x, y+15, 21, 1, b)
        self.r(x, y+16, 21, 1, c)
        self.r(x+8, y+5, 1, 2, EDGE)


class Assembly:
    def __init__(self):
        self.parts = []
        self.swatches = {}
        self.hinge = None

    def box(self, x, y, z, X, Y, Z, c, **overrides):
        assert x<X and y<Y and z<Z
        faces = {}
        for d in ("north", "east", "south", "west", "up", "down"):
            tile = overrides.get(d, c)
            if tile is None:
                continue
            if isinstance(tile, str):
                if tile not in self.swatches:
                    self.swatches[tile] = Tile(8, 8, tile, 2)
                tile = self.swatches[tile]
            faces[d] = tile
        self.parts.append(([x, y, z], [X, Y, Z], faces, self.hinge))

    def atlas(self):
        # Leave a two-pixel matching gutter around every face to limit mip bleed.
        tiles = list(dict.fromkeys(t for _, _, faces, _ in self.parts for t in faces.values()))
        tiles.sort(key=lambda t:(-t.h,-t.w))
        im = Image.new("RGB", (256, 256), tiles[0].im.getpixel((1, 1)))
        x = y = row = 0
        for t in tiles:
            w, h = 4*((t.w+7)//4), 4*((t.h+7)//4)
            if x+w>256:
                x = 0
                y += row
                row = 0
            assert y+h<=256, (y, h)
            row = max(row, h)
            for i in range(-2,t.w+2):
                for j in range(-2,t.h+2):
                    im.putpixel((x+i+2,y+j+2),t.im.getpixel((min(t.w-1,max(0,i)),min(t.h-1,max(0,j)))))
            t.uv = [n/16 for n in (x+2,y+2,x+2+t.w,y+2+t.h)]
            x += w
        stream = io.BytesIO()
        im.save(stream,"PNG")
        return stream.getvalue()

    def model(self, name, stage):
        elements = []
        for lo, hi, tiles, hinge in self.parts:
            faces = {}
            for side, t in tiles.items():
                faces[side] = dict(uv=t.uv, texture="#case")
                if side in ("up", "down"):
                    faces[side]["rotation"] = 180
            part = {"from":lo,"to":hi,"faces":faces}
            if hinge and stage:
                axis, origin = hinge
                part["rotation"] = dict(origin=origin, axis=axis, angle=ANGLES[stage])
            elements.append(part)
        out = dict(parent="minecraft:block/block",ambientocclusion=False,
                   textures=dict(case="seuraid:block/"+name,particle="#case"),elements=elements)
        if name in ("strongbox", "locker13"):
            out["display"] = dict(gui=dict(rotation=[25,208,0],translation=[0,-3.2,0],scale=[.48]*3))
        return out


def handle(b, y, z, outer, grip):
    for x in (4.5,10.3):
        b(x,y,z,x+1.2,y+1.5,z+1.25,outer,up=SUN if outer==GOLD else SILVER)
    b(5,y+.25,z-.48,11,y+1.3,z+.28,grip,up=STEEL,north=grip)


def dispatch(m):
    b = m.box
    shell, lip = "154077", "347ac7"
    top = Tile(56,40,shell,5)
    top.edge(0,0,56,40,lip,NAVY)
    top.edge(2,2,52,36,GOLD,BRONZE)
    top.edge(4,4,48,32,BLUE,lip)
    top.hall(18,8,GOLD,SUN)
    top.text(23,27,"SEU",SUN)
    for x in (7,43):
        top.r(x,17,6,1,BRONZE)
        top.r(x+2,16,2,3,GOLD)
    front = Tile(56,20,BLUE,4)
    front.edge(0,0,56,20,lip,NAVY)
    front.r(0,2,56,1,NAVY)
    front.r(0,17,56,2,NAVY)
    front.rivets(3,4,48,10)
    side = Tile(40,20,BLUE,4)
    side.edge(0,0,40,20,lip,NAVY)
    side.r(0,17,40,2,NAVY)
    side.rivets(5,4,28,10)
    side.r(12,6,16,7,NIGHT)
    side.text(13,7,"1902",GOLD)
    pocket = Tile(54,36,"193056",3)
    pocket.edge(1,1,52,34,GOLD,BRONZE)
    pocket.r(7,7,30,20,TAUPE)
    pocket.r(9,8,29,20,PAPER)
    for row in range(4):
        pocket.r(12,11+row*2,15-row,1,TAUPE)
    pocket.r(29,10,17,12,OCEAN)
    pocket.text(32,12,"SEU",MILK)
    pocket.r(4,18,46,14,BLUE)
    pocket.edge(4,18,46,14,SKY,NAVY)
    for i in range(6,49,3):
        pocket.r(i,20,2,1,STEEL)
    pocket.r(24,18,6,6,BRONZE)
    pocket.r(25,18,4,5,GOLD)
    pocket.r(26,21,2,1,SUN)
    letter=Tile(34,24,MILK,3)
    letter.edge(0,0,34,24,WHITE,TAUPE)
    letter.line([(1,1),(16,14),(32,1)],TAUPE)
    letter.line([(2,21),(12,11)],PAPER)
    letter.line([(31,21),(21,11)],PAPER)
    letter.oval(16,13,4,4,PLUM)
    letter.oval(16,12,4,4,RUBY)
    letter.oval(16,12,2,2,CORAL)
    letter.r(15,11,3,3,RUBY)
    b(1,.35,3.5,15,5.65,13,NAVY,north=front,east=side,west=side,south=front)
    b(1.7,.1,4,14.3,.38,12.5,INK)
    b(1,5.65,3.5,15,6,13,BRONZE,up=GOLD)
    b(1.6,5.96,4.1,14.4,6.02,12.4,NIGHT,up=INK)
    b(2,6.02,5,12,6.28,12,TAUPE,up=PAPER)
    b(7.4,6.29,5.7,13.9,6.47,11.6,OCEAN,up=SKY)
    b(3,6.47,4.8,11.5,6.65,10.8,PAPER,up=letter)
    for x in (1,13.8):
        for z in (3.4,11.9):
            b(x-.09,0,z,x+1.29,1,z+1.2,BRONZE,up=SUN,north=GOLD)
    for x in (2.7,11.7):
        b(x,3.15,3,x+1.6,5.9,3.52,BRONZE,north=GOLD,up=SUN)
        b(x+.35,3.54,2.88,x+1.25,4.46,3.15,NIGHT,north=INK)
    handle(b,2.5,2.35,GOLD,NIGHT)
    m.hinge = ("x",[8,6.7,13])
    b(1,6.7,3.5,15,8.6,13,BLUE,up=top,down=pocket,north=shell)
    for x in (1,13.8):
        for z in (3.4,11.9):
            b(x-.09,7.4,z,x+1.29,8.74,z+1.2,BRONZE,up=SUN,north=GOLD)
    for x in (2.7,11.7):
        b(x,5.9,3.05,x+1.6,7.8,3.55,BRONZE,north=GOLD,up=SUN)
        b(x+.35,5.0,2.78,x+1.25,6.63,3.06,GOLD,north=SUN)
    # Raised lip covers the closed seam but clears the stationery on opening.
    b(.98,6,3.43,15.02,6.7,4.08,NAVY,north=GOLD)
    for x in (1,14.5):
        b(x,6,4.08,x+.5,6.7,13,NAVY)
    b(1.5,6,12.5,14.5,6.7,13,NAVY)


def strongbox(m):
    b = m.box
    body, shade, warm, bright = "dcd1b6","8b8271","c3af8c","fff1ca"
    shell = Tile(46,104,body,5)
    shell.edge(0,0,46,104,MILK,shade)
    shell.edge(3,4,40,96,shade,MILK)
    shell.edge(4,5,38,94,warm,bright)
    shell.rivets(6,7,32,88)
    for j in range(5):
        shell.r(12,78+j*3,22,2,bright)
        shell.r(12,78+j*3,22,1,shade)
    shell.r(14,13,18,9,shade)
    shell.r(15,14,16,7,NAVY)
    shell.text(16,15,"1902",SUN)
    door = Tile(50,96,body,4)
    door.edge(0,0,50,96,bright,shade)
    door.edge(2,2,46,92,warm,MILK)
    door.edge(4,4,42,88,BRONZE,GOLD)
    door.edge(5,5,40,86,bright,warm)
    for x in (6,40):
        for y in (6,86):
            door.r(x,y,4,4,BRONZE)
            door.r(x+1,y+1,2,2,GOLD)
    door.oval(25,24,16,16,warm)
    door.oval(25,23,16,16,BRONZE)
    door.oval(25,23,15,15,SUN)
    door.oval(25,23,14,14,"a97127")
    door.oval(25,23,13,13,"f7c864")
    door.hall(15,13,"916024","af6922")
    door.text(20,31,"SEU","885325")
    door.r(22,44,7,1,BRONZE)
    door.r(24,43,3,3,GOLD)
    door.r(10,73,30,1,BRONZE)
    door.r(10,74,30,1,bright)
    door.r(14,79,22,8,BRONZE)
    door.r(15,80,20,6,INK)
    door.text(17,80,"1902",SUN)
    door.rivets(7,42,34,25)
    dial=Tile(24,24,"925d2a")
    dial.oval(11,11,11,11,NIGHT)
    for i in range(24):
        th=math.pi*i/12
        c = SUN if i%3==0 else SILVER
        dial.r(11+round(9*math.cos(th)),11+round(9*math.sin(th)),1,1,c)
    dial.oval(11,11,7,7,BRONZE)
    dial.oval(11,11,6,6,GOLD)
    dial.oval(11,11,5,5,"ecc569")
    dial.r(10,4,2,6,INK)
    dial.oval(11,11,2,2,BRONZE)
    dial.oval(11,10,1,1,SUN)
    security=Tile(48,96,IRON,6)
    security.edge(1,1,46,94,STEEL,INK)
    security.edge(4,5,40,86,INK,STEEL)
    for y in (20,49,78):
        security.r(0,y,48,6,INK)
        security.r(0,y+1,48,3,STEEL)
        security.r(0,y+1,48,1,SILVER)
    for x in (12,30):
        security.r(x,12,6,76,INK)
        security.r(x+1,13,4,74,STEEL)
        security.r(x+1,13,1,74,SILVER)
    security.oval(24,51,11,11,INK)
    security.oval(24,51,10,10,STEEL)
    security.oval(24,51,7,7,IRON)
    security.oval(24,51,3,3,GOLD)
    security.rivets(6,8,34,77)
    b(1.3,0,3.0,14.7,1.7,14.5,INK,north=IRON)
    b(1,1.7,3.4,15,2.9,14.5,warm,north=body,up=shade)
    b(1,2.9,13,15,27.2,14.5,shade,north=NIGHT)
    for x in (1,14):
        b(x,2.9,3.55,x+1,27.2,13,shade,east=shell if x==14 else IRON,
          west=shell if x==1 else IRON,north=warm)
    b(1,27.2,3.4,15,29,14.5,body,north=bright,up=PAPER)
    b(1.3,28.2,2.2,14.7,28.9,3.41,body,up=bright,north=BRONZE)
    b(1.3,.7,2.2,14.7,1.8,3.0,IRON,north=BRONZE,up=GOLD)
    for y in (3,10,18):
        b(2,y,4,14,y+.5,13,IRON,north=BRONZE,up=STEEL)
        b(2,y+.5,4,14,y+.65,4.4,GOLD)
    # Fixed wardrobe interior. Numbered ledgers, foil bullion and two archive boxes.
    for j,color in enumerate((RUBY,NAVY,TEAL,BRONZE,NIGHT,RUBY)):
        x=2.45+j*1.85
        h=6.35+j%3*.78
        b(x,18.65,5,x+1.7,18.65+h,10,color,up=PAPER)
        b(x+.12,18.98,4.96,x+1.58,19.28,5,GOLD)
        b(x+.22,19+h-2.2,4.96,x+1.48,19+h-1,5,PAPER)
    for i,j in ((0,0),(1,0),(2,0),(.5,1),(1.5,1),(1,2)):
        x,y=2.7+i*3.45,10.65+j*1.38
        b(x,y,6,x+3.2,y+1.3,11.8,BRONZE,north=GOLD,up=SUN)
    for x in (2.3,8.3):
        b(x,3.65,4.55,x+5.4,8.55,12,NIGHT,north=BLUE,up=OCEAN)
        b(x+1.3,5.2,4.33,x+4.1,6.8,4.55,GOLD,north=PAPER)
    for y in (4,22):
        b(1.03,y,2.25,1.9,y+3.2,3.55,BRONZE,up=SUN,north=GOLD)
    m.hinge=("y",[1.9,0,2.8])
    b(1.88,2,1.86,14.45,28,3.38,warm,north=door,south=security,up=bright)
    # Brass rim of an octagonal combination wheel. The pointer is hand-painted.
    b(7.7,11.6,1.05,12.4,16.3,1.9,BRONZE,north=GOLD,up=SUN)
    b(8.25,11.12,1.04,11.85,16.77,1.83,BRONZE,north=GOLD,up=SUN)
    b(7.22,12.15,1.03,12.88,15.75,1.81,BRONZE,north=GOLD)
    b(7.8,11.7,.87,12.3,16.2,1.05,BRONZE,north=dial)
    b(4.18,12.05,1.22,6.13,15.8,1.9,BRONZE,north=NIGHT,up=GOLD)
    for y in (12.16,14.9):
        b(4.7,y,.64,5.5,y+.7,1.3,GOLD,up=SUN)
    b(4.57,11.9,.71,5.63,15.88,1.09,BRONZE,north=GOLD,up=SUN)
    for y in (5,14,24):
        b(14.4,y,2.08,14.82,y+1.2,3.15,STEEL,up=SILVER)


def suitcase(m):
    b=m.box
    red, ox, light = "b34438", "682b32", "ee7955"
    hide, leather, trim = "552e2b","824332","c17943"
    top=Tile(56,40,red,6)
    top.edge(0,0,56,40,light,ox)
    for y in (5,12,19,26,33):
        top.r(2,y,52,1,ox)
        top.r(2,y+1,52,1,light)
    # A night ferry on the lake and a warm postcard of the old bridge.
    top.r(14,5,19,15,MILK)
    top.r(15,6,17,12,OCEAN)
    top.oval(27,10,3,3,SUN)
    top.r(15,14,17,4,SKY)
    top.line([(15,12),(18,15),(23,13),(27,15),(31,11)],NAVY)
    top.r(22,13,1,4,MILK)
    top.r(20,16,6,1,RUBY)
    top.r(20,17,5,1,INK)
    top.oval(35,25,7,7,MILK)
    top.oval(35,25,6,6,TEAL)
    top.oval(35,25,4,4,MINT)
    top.r(31,23,9,4,TEAL)
    top.text(34,23,"J",MILK)
    top.r(14,24,13,10,MILK)
    top.r(15,25,11,7,CORAL)
    top.oval(20,31,5,4,PLUM)
    top.r(15,30,11,2,PLUM)
    top.r(15,32,11,3,MILK)
    top.oval(20,31,2,2,SUN)
    top.r(14,33,13,2,MILK)
    top.r(34,7,8,8,YELLOW)
    top.line([(35,10),(37,12),(40,8)],PLUM)
    wall=Tile(56,17,red,5)
    wall.r(2,14,52,1,ox)
    wall.r(3,15,50,1,light)
    wall.rivets(2,3,50,6)
    flank=Tile(36,16,red,6)
    flank.oval(12,8,6,6,PAPER)
    flank.oval(12,8,5,5,BLUE)
    flank.line([(8,9),(11,9),(14,5),(14,8),(16,8)],MILK)
    flank.barcode(20,2,13,7)
    inside=Tile(54,36,"a55444",4)
    for x in range(2,52,5):
        inside.r(x,0,2,36,leather)
    inside.r(5,4,44,26,"d99468")
    inside.line([(5,4),(49,29)],hide,2)
    inside.line([(5,29),(49,4)],hide,2)
    inside.r(25,14,5,5,GOLD)
    inside.r(26,15,3,3,hide)
    inside.r(3,31,48,1,GOLD)
    inside.r(39,29,4,5,SUN)
    photo=Tile(22,20,MILK)
    photo.r(1,1,20,15,SKY)
    photo.oval(16,6,3,3,SUN)
    photo.r(1,11,20,5,TEAL)
    for x in (5,11,17):
        photo.r(x-1,8,3,4,trim)
        photo.r(x-2,11,5,5,NAVY)
        photo.r(x-2,6,5,2,INK)
        photo.r(x-3,5,7,1,INK)
        photo.r(x-1,11,3,1,RUBY)
    photo.r(13,17,7,1,TAUPE)
    for x in (1.4,13):
        for z in (4,10.7):
            b(x,0,z,x+1.6,1.4,z+2,COAL,north=STONE)
    b(1,1,3.6,15,5.25,12.8,red,north=wall,east=flank,west=flank,up=ox)
    for x in (2.95,11.75):
        b(x,.9,3.46,x+1.3,5.23,12.94,hide,north=leather)
        b(x-.12,3.5,3.15,x+1.42,5.33,3.55,BRONZE,north=GOLD)
    handle(b,2,2.5,GOLD,hide)
    b(1.4,5.25,4,14.6,5.45,12.4,hide)
    for x,c in ((1.8,OCEAN),(5.95,MILK),(10.1,TEAL)):
        b(x,5.45,4.1,x+4,6,12,c)
        b(x+.16,6,4.6,x+3.84,6.25,11.6,c)
    b(3.35,6.26,6,8.85,6.43,11,PAPER,up=photo)
    b(9.4,6.31,4.8,13.5,6.41,8.3,RUBY,up=RUBY)
    m.hinge=("x",[8,6.48,12.8])
    b(1,6.48,3.6,15,8.75,12.8,red,up=top,down=inside)
    b(1,5.25,3.57,15,6.48,3.99,hide,north=trim)
    b(1,5.25,12.45,15,6.48,12.81,hide)
    for x in (1,14.6):
        b(x,5.25,4,x+.4,6.48,12.45,hide)
    for x in (2.95,11.75):
        b(x,6.47,3.46,x+1.3,8.92,12.95,hide,up=leather,north=leather)
        b(x+.05,4.75,3.07,x+1.25,7.11,3.52,GOLD,north=SUN)
    for x in (.95,13.78):
        for z in (3.49,11.57):
            b(x,7.74,z,x+1.27,8.88,z+1.33,leather,up=trim,north=hide)
    ticket=Tile(13,16,MILK)
    ticket.r(0,0,13,3,OCEAN)
    ticket.text(1,4,"SEU",RUBY)
    ticket.barcode(0,10,13,6)
    b(9.03,5.26,2.92,9.34,7.4,3.61,hide,north=trim)
    b(7.54,2.4,2.58,10.79,6.4,2.92,TAUPE,north=ticket)


def instrument(m):
    b=m.box
    shell="252e39"
    top=Tile(56,44,COAL,5)
    top.edge(1,1,54,42,SMOKE,DARK)
    top.edge(3,3,50,38,DARK,STONE)
    top.stripes(7,4,42,4)
    top.stripes(7,36,42,4)
    top.r(11,9,34,26,DARK)
    top.edge(11,9,34,26,INK,SMOKE)
    # Atom hazard mark. Three tilted electron orbits on a graphite inset.
    for a in range(3):
        theta=math.pi*a/3
        orbit=[]
        for i in range(65):
            th=math.pi*i/32
            dx,dz=13*math.cos(th),5*math.sin(th)
            orbit.append((28+round(dx*math.cos(theta)-dz*math.sin(theta)),
                          22+round(dx*math.sin(theta)+dz*math.cos(theta))))
        top.line(orbit,YELLOW)
    top.oval(28,22,2,2,ORANGE)
    top.oval(28,22,1,1,SUN)
    top.rivets(4,10,45,22)
    lid=Tile(54,39,STONE,3)
    for x in range(2,51,5):
        for y in range(2,36,5):
            lid.r(x,y,4,4,COAL)
            lid.r(x+1,y+1,2,2,DARK)
            lid.r(x,y+4,3,1,SMOKE)
    lid.r(14,10,26,16,INK)
    lid.edge(14,10,26,16,STEEL,DARK)
    lid.text(17,12,"A-17",YELLOW)
    lid.barcode(17,19,20,5)
    panel = Tile(44,20,COAL,5)
    panel.edge(0,0,44,20,STONE,DARK)
    panel.stripes(6,9,32,4)
    panel.rivets(8,4,25,10)
    front=Tile(56,20,shell,6)
    front.r(2,2,52,1,SMOKE)
    front.r(4,3,48,1,DARK)
    front.r(2,16,52,3,DARK)
    front.stripes(17,5,22,3)
    front.rivets(4,9,46,3)
    board=Tile(28,29,"256661",5)
    for y in (2,5,8,11,14,17):
        board.line([(1,y),(5,y),(9,y+3),(19,y+3),(25,y)],GOLD)
    for j in range(12):
        board.r(9+j,6,1,17,SILVER if j%2==0 else TEAL)
        board.r(6,9+j,17,1,SILVER if j%2==0 else TEAL)
    board.r(7,7,15,15,INK)
    board.r(9,9,11,11,STEEL)
    board.r(10,10,9,9,SILVER)
    board.r(3,26,22,3,BRONZE)
    for j in range(3,25,2):
        board.r(j,26,1,3,SUN)
    board.rivets(1,1,23,21)
    meter=Tile(14,25,ORANGE,4)
    meter.r(2,3,10,8,COAL)
    meter.line([(3,7),(5,7),(6,5),(7,9),(8,7),(10,7)],MINT)
    meter.oval(6,16,4,4,STONE)
    meter.oval(6,16,2,2,COAL)
    meter.r(6,13,1,3,WHITE)
    meter.r(3,21,2,2,RUBY)
    meter.r(8,21,2,2,DARK)
    b(1,.38,3,15,5.18,13.6,shell,north=front,south=front,west=panel,east=panel,up=DARK)
    b(1.1,5.18,3.1,14.9,5.52,13.5,ORANGE,up=STONE)
    b(1.95,5.52,4.45,9.4,5.69,12.28,INK,up=DARK)
    b(2.15,5.69,4.64,9.15,5.9,11.89,TEAL,up=board)
    b(10.08,5.52,4.85,14.16,5.69,11.92,INK,up=DARK)
    b(10.3,5.69,5.15,13.8,5.98,11.4,ORANGE,up=meter)
    for x in (.72,13.63):
        for z in (2.77,12.22):
            b(x,0,z,x+1.65,1.56,z+1.63,STONE,north=SMOKE,up=STEEL)
            b(x+.08,1.56,z+.07,x+1.55,5.25,z+1.55,DARK,north=STONE)
    for x in (3.3,10.6):
        b(x,2.2,2.56,x+2.1,5.17,3.1,DARK,north=SMOKE)
        b(x+.26,2.66,2.34,x+1.84,4.3,2.75,BRONZE,north=ORANGE)
    handle(b,1.32,1.96,IRON,DARK)
    m.hinge=("x",[8,6.1,13.15])
    b(1,6.1,3,15,8.54,13.6,STONE,north=COAL,up=top,down=lid)
    b(.99,5.52,2.99,15.01,6.1,3.45,COAL)
    b(.99,5.52,13.24,15.01,6.1,13.61,COAL)
    for x in (1,14.6):
        b(x,5.52,3.45,x+.4,6.1,13.24,COAL)
    for x in (.72,13.63):
        for z in (2.77,12.22):
            b(x,6.38,z,x+1.65,8.81,z+1.63,STONE,north=SMOKE,up=STEEL)
    for x in (3.3,10.6):
        b(x+.03,4.42,2.44,x+2.07,7.82,3.04,BRONZE,north=YELLOW,up=SUN)
        b(x+.37,5.5,2.23,x+1.73,6.32,2.56,INK,north=COAL)
    for x in (2.26,3.55,11.74,13.08):
        b(x,8.54,5.4,x+.69,8.95,11.4,DARK,up=SMOKE)


def locker13(m):
    b=m.box
    enamel,edge,shade,dent="598685","90b2aa","385958","253f43"
    side=Tile(44,108,enamel,5)
    side.edge(1,2,42,104,edge,shade)
    side.edge(3,5,38,98,shade,edge)
    for x in (10,31):
        side.r(x,14,3,81,shade)
        side.r(x,14,1,81,edge)
    side.rivets(5,7,31,92)
    face=Tile(44,108,enamel,5)
    face.edge(0,0,44,108,edge,shade)
    face.edge(2,2,40,104,shade,edge)
    face.rivets(4,4,34,98)
    for i in range(19):
        x=5+i*17%35
        y=3+i*37%102
        face.r(x,y,1+i%3,1,edge if i%2==0 else shade)
    for i in range(9):
        x=4+i*11%35
        y=97+i*7%8
        face.r(x,y,2+i%2,1,shade)
        face.r(x+1,y,1,2,"9b6642")
    face.r(5,45,9,16,dent)
    face.r(6,46,7,14,shade)
    face.r(7,47,5,12,INK)
    plate=Tile(20,14,TAUPE,4)
    plate.edge(0,0,20,14,PAPER,shade)
    plate.r(1,1,18,12,PAPER)
    plate.text(3,2,"13",NIGHT,2)
    back=Tile(44,108,shade,4)
    back.edge(1,1,42,106,dent,enamel)
    for y in (23,26,29,32,85,88,91):
        back.r(9,y,26,1,DARK)
    back.r(7,39,30,23,TAUPE)
    back.r(8,40,28,21,PAPER)
    for i in range(6):
        back.r(9,43+i*3,26,1,TAUPE)
    for i in range(6):
        back.r(9+i*5,43,1,16,TAUPE)
    back.r(12,41,12,1,IRON)
    back.line([(11,40),(30,60)],RUBY)
    back.line([(10,58),(32,43)],RUBY)
    back.r(14,38,12,3,STEEL)
    # The grade photo: starry night, school hall, five silhouettes and a vacant spot.
    photo=Tile(38,28,MILK,2)
    photo.r(2,2,34,21,"483853")
    photo.oval(29,8,4,4,"db6e70")
    photo.hall(5,5,"978395",TAUPE)
    for i in (5,10,15,25,30):
        photo.r(i,17,3,4,INK)
        photo.r(i-1,20,5,3,DARK)
        photo.r(i-1,16,5,1,INK)
    photo.r(18,22,6,1,RUBY)
    photo.r(4,24,17,1,TAUPE)
    photo.r(24,24,10,2,RUBY)
    b(1.5,.6,3.4,14.5,2.6,14.6,shade,north=enamel,up=dent)
    b(1.5,2.6,13.6,14.5,29,14.6,shade,north="151424")
    for x in (1.5,13.75):
        b(x,2.6,3.4,x+.75,29,13.6,shade,north=edge,east=side if x>8 else dent,west=side if x<8 else dent)
        for z in (2.65,12.7):
            b(x+.04,0,z,x+.71,1.15,z+1.8,shade)
    b(1.4,29,2.25,14.6,30,14.65,enamel,north=edge,up=edge)
    b(1.5,1,2.4,14.5,2.24,3.4,shade,north=dent)
    for y in (7.3,24.45):
        b(2.25,y,4.4,13.75,y+.5,13.6,dent,north=shade,up=shade)
    for y in (3,4.4,5.8):
        b(3.5,y,5,11,y+1.36,12,INK,north=PLUM if y==4.4 else NIGHT,up=NAVY)
    b(2.25,22.75,7.38,13.75,23.22,7.86,STEEL,up=SILVER)
    b(7.87,19.4,7.52,8.21,22.8,7.73,BRONZE)
    b(3.25,12.48,7.37,12.75,19.48,7.63,TAUPE,north=photo)
    b(7.3,19.14,7.16,8.75,20,7.42,IRON,north=STEEL)
    for y in (5.5,14,24):
        b(1.45,y,2.4,2.38,y+1.7,3.53,IRON,north=STEEL)
    m.hinge=("y",[2.36,0,2.84])
    b(2.28,2.55,2.18,13.86,28.77,3.37,shade,north=face,south=back,up=edge)
    b(5.52,23.9,1.94,10.52,27.4,2.18,shade,north=plate,up=edge)
    for y in (18.52,19.58,20.64,21.70,6.04,7.10,8.16):
        b(4.87,y,2.06,11.45,y+.6,2.19,dent,north=DARK)
        b(4.8,y+.31,1.77,11.52,y+.87,2.11,shade,north=enamel,up=edge)
    b(10.8,13.8,1.81,12.26,17.35,2.20,IRON,north=STEEL,up=SILVER)
    b(11.13,12.77,1.15,11.96,16.1,1.85,shade,north=SILVER)
    b(10.81,12.19,.92,12.28,13.62,1.81,BRONZE,north=GOLD)
    b(11.32,12.52,.86,11.77,13.11,.94,INK)


def corners(part):
    rot=part.get("rotation")
    for xyz in product(*zip(part["from"],part["to"])):
        if not rot:
            yield xyz
            continue
        ox,oy,oz=rot["origin"]
        a=math.radians(rot["angle"])
        c,s=math.cos(a), math.sin(a)
        x,y,z=xyz[0]-ox,xyz[1]-oy,xyz[2]-oz
        if rot["axis"]=="x":
            yield x+ox,y*c-z*s+oy,z*c+y*s+oz
        else:
            yield x*c+z*s+ox,y+oy,z*c-x*s+oz


def bounds(model):
    vertices = [point for part in model["elements"] for point in corners(part)]
    lo=tuple(map(min,zip(*vertices)))
    hi=tuple(map(max,zip(*vertices)))
    assert all(-16<=n<=32 for n in (*lo,*hi))
    assert hi[2]<=16.01 and lo[0]>=-.01 and hi[0]<=16.01 and lo[1]>=-.01
    return tuple(round(n,2) for n in lo+hi)


def encoded(data):
    return json.dumps(data,ensure_ascii=False,separators=(",",":")).encode()


def generate():
    files={}
    for draw in (dispatch,strongbox,suitcase,instrument,locker13):
        name=draw.__name__
        key="seuraid:block/"+name
        m=Assembly()
        draw(m)
        files[f"textures/block/{name}.png"]=m.atlas()
        states={}
        for stage in range(4):
            suffix=f"_{stage}" if stage else ""
            model=m.model(name,stage)
            box=bounds(model)
            if stage in (0,3):
                print(name,stage,len(model["elements"]),box)
            if name in ("strongbox","locker13") and stage:
                assert box[2]<0
            else:
                assert box[2]>=0
            files[f"models/block/{name}{suffix}.json"]=encoded(model)
            for i,d in enumerate(("north","east","south","west")):
                states[f"facing={d},stage={stage}"]=dict(model=key+suffix,y=i*90)
        files[f"blockstates/{name}.json"]=encoded(dict(variants=states))
        files[f"items/{name}.json"]=encoded(dict(model=dict(type="minecraft:model",model=key)))
    for i,locale in enumerate(("zh_cn","en_us")):
        name=f"lang/{locale}.json"
        words=json.loads((ASSETS/name).read_bytes())
        for id_,labels in NAMES.items():
            words[f"block.seuraid.{id_}"]=labels[i]
        files[name]=encoded(words)
    return files


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check",action="store_true")
    args=parser.parse_args()
    files=generate()
    for name,data in files.items():
        path=ASSETS/name
        if args.check:
            if not path.is_file() or path.read_bytes()!=data:
                raise ValueError(f"Resource requires regeneration: {name}")
        else:
            path.parent.mkdir(parents=True,exist_ok=True)
            path.write_bytes(data)
    print("Checked" if args.check else "Generated",len(files),"resources")


if __name__=="__main__":
    main()
