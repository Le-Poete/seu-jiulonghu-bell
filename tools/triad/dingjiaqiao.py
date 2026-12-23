"""Dingjiaqiao. Compact original layout with a usable bridge circuit."""
from masonry import *
TEAL='cyan_terracotta'
WINDOW='cyan_stained_glass'
MILK='white_concrete'
BRICK='bricks'
RAIL='waxed_exposed_copper_grate'
COLD='sea_lantern'

def building(s,a,b,c,d,floors,facade,main=False):
    cx=(a+c)//2
    cz=(b+d)//2
    s.floor(a,b,c,d,64,'polished_diorite')
    for j in range(floors):
        y=65+j*7
        s.edge(a,b,c,d,y,y+5,facade)
        s.floor(a-1,b-1,c+1,d+1,y+6,WHITE if j<floors-1 else ST)
        for z in (b,d):
            for x in range(a+3,c-1,5):
                s.box(x-1,z,x+1,z,y+1,y+4,WINDOW if main else GLASS)
                s.col(x,z,y+1,y+4,ST)
                s.floor(x-1,z,x+1,z,y,TEAL if main else TRIM)
                s.col(x-2,z-1 if z==b else z+1,y,y+5,WHITE if main else TRIM)
        for x in (a,c):
            for z in [b+3,d-3]:s.box(x,z-1,x,z+1,y+1,y+4,GLASS)
            if j==0:
                s.box(x-1,cz-2,x+1,cz+2,y,y+3,AIR)
        s.lights(a+3,b+3,c-2,d-2,y+6,6,COLD)
        # Upper stories have distinct lab bays, desks and archive walls.
        for x in range(a+14,c-8,12):
            if abs(x-cx)<5:continue
            s.box(x,b+1,x,cz-4,y,y+5,TEAL)
            if j:
                s.box(x-6,b+2,x-2,b+3,y,y,'polished_diorite')
                s.box(x-4,b+2,x-4,b+2,y+1,y+2,'blue_stained_glass')
                s.box(x-6,d-2,x-1,d-2,y,y+2,('bookshelf','iron_block','spruce_planks')[j%3])
                s.at(x-5,b+3,y+1,COLD)
        if not j:
            for z in [b,d]:s.box(cx-3,z-1,cx+3,z+1,y,y+4,AIR)
            for x in (cx-5,cx+5):
                s.col(x,d+1,y,y+4,TEAL)
                s.at(x,d+2,y+3,SUN)
            s.floor(cx-6,d+1,cx+6,d+3,y+5,TEAL)
            s.floor(cx-3,d+1,cx+3,d+2,y+5,COLD)
    roof=64+7*floors
    s.edge(a-1,b-1,c+1,d+1,roof+1,roof+1,WHITE)
    for x in (a+4,c-6):
        s.box(x,b+3,x+3,b+7,roof+1,roof+2,'iron_block')
        s.floor(x+1,b+4,x+2,b+6,roof+3,RAIL)
    # Alternating parallel stair runs with a landing at each end.
    for j in range(floors-1):
        k=a+3+4*(j%2)
        y=65+j*7
        s.stairway(k,cz-3 if j%2==0 else cz+3,3,y,7,1 if j%2==0 else -1)
        for z in range(cz-3,cz+4):s.at(k+3,z,y+7,TEAL)
    if main:
        # The stair tower has an illuminated pulse pattern, visible from Meiyuan road.
        s.box(cx-9,d+1,cx+9,d+2,72,roof+4,TEAL)
        for x in (cx-10,cx+10):
            s.box(x,d+1,x,d+2,71,roof+4,WHITE)
        for x in range(-8,9):
            t=roof-4
            up={-4:1,-3:2,-2:0,-1:-2,0:4,1:1,2:-1,3:1}.get(x,0)
            s.col(cx+x,d+3,t+min(up,0),t+max(up,0),COLD)
        for z in (d+1,d+2):
            s.floor(cx-11,z,cx+11,z,roof+5,WHITE)
        s.box(cx-4,b+3,cx+4,b+11,roof+1,roof+4,MILK)
        s.floor(cx-5,b+2,cx+5,b+12,roof+5,ST)
        s.col(cx,b+5,roof+6,roof+11,'oak_fence')
        s.at(cx,b+5,roof+12,'red_wool')
        s.box(cx-5,d+1,cx+5,d+2,72,75,WINDOW)

def link(s,x,z,a,b):
    # Public level Y72. Both ends open into the floor of the building.
    s.floor(x,z,a,b,71,TEAL)
    s.floor(x,z,a,b,76,WHITE)
    if a-x>b-z:
        for row in (z,b):
            s.box(x,row,a,row,72,75,GLASS)
            for j in range(x,a+1,4):s.col(j,row,72,75,TEAL)
        for j in (x,a):s.box(j,z+1,j,b-1,72,75,AIR)
    else:
        for col in (x,a):
            s.box(col,z,col,b,72,75,GLASS)
            for j in range(z,b+1,4):s.col(col,j,72,75,TEAL)
        s.box(x+1,z,a-1,b,72,75,AIR)
    s.lights(x+1,z+1,a-1,b-1,76,5,COLD)

def build(v,states):
    s=Site(v,states,D)
    # Continuous lower loop and a narrow covered level above.
    for b in (15,24,43):s.floor(-682,b,-507,b,64,'polished_diorite')
    for a in (-676,-595,-513):s.floor(a,-11,a,46,64,'polished_diorite')
    s.floor(-681,19,-507,20,64,TEAL)
    s.floor(-596,11,-593,47,64,TEAL)
    for a in range(-681,-509,9):
        s.at(a,19,64,COLD)
        s.at(a,20,64,COLD)
    building(s,-671,-6,-628,10,3,BRICK)
    building(s,-617,-7,-565,10,5,'polished_diorite',True)
    building(s,-554,-6,-519,10,3,BRICK)
    building(s,-666,27,-605,40,2,TRIM)
    building(s,-580,27,-519,40,2,TRIM)
    link(s,-628,-1,-617,5)
    link(s,-565,-1,-554,5)
    link(s,-649,10,-643,27)
    link(s,-541,10,-535,27)
    link(s,-605,30,-580,36)
    # Curtain-wall stairs do not occupy the ground shortcut.
    for x in (-645,-537):
        for z in (15,23):
            s.col(x-3,z,65,70,ST)
            s.col(x+3,z,65,70,ST)
    # The stations below are open on multiple sides for retreat and flanking.
    for a in (-656,-637,-546,-528):
        for z in (-3,7):
            s.desk(a,z,6)
            s.box(a+2,z,a+3,z,66,67,'light_blue_stained_glass')
            s.at(a+4,z,66,'flower_pot')
    for x in (-603,-581,-575):
        s.box(x,-5,x+3,-4,65,66,TEAL)
        s.box(x,-5,x+2,-5,67,68,'bookshelf')
        s.at(x+3,-5,67,SUN)
    for x in (-606,-577):
        s.desk(x,7,7)
        s.at(x+4,7,66,BLACK)
        s.at(x+5,7,66,'blue_terracotta')
    for x in (-653,-642,-628,-616):
        for z in (29,38):
            s.floor(x,z,x+4,z,65,'iron_block')
            s.floor(x+1,z,x+3,z,66,GLASS)
            s.at(x+2,z,66,'amethyst_block' if z==29 else 'emerald_block')
            s.at(x+2,z,67,COLD)
    for x in (-566,-555,-541,-531):
        for z in (29,38):
            s.floor(x,z,x+3,z,65,'white_wool')
            s.at(x,z,66,SL)
            s.col(x+4,z,65,67,ST)
            s.at(x+4,z,68,'pearlescent_froglight')
    for a in (-679,-662,-632,-615,-568,-552,-524,-513):
        s.lamp(a,16)
        s.bench(a,23)
    for a in (-678,-623,-560,-512):
        s.tree(a,-4,CHERRY if a in (-678,-512) else OAK)
    for a in (-673,-599,-516):
        s.lamp(a,42)
    return s
