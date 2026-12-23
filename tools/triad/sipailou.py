"""An original folded courtyard, facing the Meiyuan approach."""
from masonry import *

def portico(s,x,z,width,height,offsets):
    # Ionic colonnade, fluted shafts, scrolls, a relief in a raised pediment.
    for dx in offsets:
        a=x+dx
        for y,t in ((65,ST),(66,WHITE),(height-1,WHITE),(height,CAP)):
            s.floor(a-1,z-1,a+1,z+1,y,t)
        s.col(a,z,67,height-2,PILLAR)
        for da in (-1,1):
            s.col(a+da,z,67,height-2,TRIM)
            s.at(a+da,z-1,height-1,CAP)
        s.col(a,z-1,67,height-2,PILLAR)
    s.floor(x-width,z-2,x+width,z+6,height+1,WHITE)
    s.box(x-width,z-1,x+width,z+4,height+2,height+3,TRIM)
    s.floor(x-width-1,z-2,x+width+1,z+5,height+4,WHITE)
    for dx in range(-width,width+1):
        top=height+5+(width-abs(dx))//3
        s.box(x+dx,z-1,x+dx,z+5,height+5,top,TRIM)
        s.floor(x+dx,z-2,x+dx,z+5,top,WHITE)
        if dx%2==0:s.at(x+dx,z-2,height+3,CAP)
    s.at(x,z-2,height+6,'gold_block')
    for dx in (-2,-1,1,2):s.at(x+dx,z-2,height+6-abs(dx)//2,GILT)

def hall(s):
    x,z=336,514
    # Recessed vestibule and twin side wings.
    s.floor(306,490,366,538,64,'spruce_planks')
    s.edge(306,490,366,538,65,84,TRIM)
    for y,t in [(65,ST),(66,'polished_diorite'),(74,WHITE),(82,WHITE),(84,WHITE),(85,TILE)]:
        s.edge(305,489,367,539,y,y,t)
    for a in (306,366):
        for b in range(494,538,6):
            for y in (67,76):
                s.box(a,b-1,a,b+1,y,y+4,GLASS)
                s.col(a,b,y,y+4,WHITE)
                s.at(a,b,y+5,CAP)
            s.col(a,b-3,67,81,PILLAR)
        s.box(a-1,511,a+1,515,65,70,AIR)
    for b in (490,538):
        for a in range(311,365,5):
            for y in (67,76):s.box(a-1,b,a+1,b,y,y+4,GLASS)
            s.col(a-2,b,67,81,PILLAR)
    for a in [326,336,346]:
        s.box(a-3,489,a+3,490,65,72,WOOD)
        s.box(a-2,489,a+2,490,65,70,AIR)
        s.floor(a-2,489,a+2,490,71,SUN)
    for a in (315,357):s.box(a-2,538,a+2,539,65,69,AIR)
    s.floor(305,489,367,539,85,TILE)
    s.floor(307,491,365,537,86,'polished_deepslate')
    s.lights(311,495,362,536,85)
    for b in [494,505,520,532]:
        for a in (308,364):s.col(a,b,65,84,PILLAR)
    portico(s,x,484,21,79,[-18,-12,-6,6,12,18])
    # Copper shell with an open oculus and illuminated drum.
    for y in range(85,114):
        r=22 if y<=93 else max(4,round(22*math.sqrt(max(0,1-((y-93)/21)**2))))
        if y in (85,86):s.circle(x,z,21,y,AIR)
        if y<94:
            s.circle(x,z,r,y,TRIM if y not in (86,92,93) else WHITE,2)
            if 87<=y<=91:
                for a in range(20):
                    u=math.tau*a/20
                    for dx in (-.048,0,.048):
                        for q in (20.5,21,21.7,22):
                            s.at(x+round(q*math.cos(u+dx)),z+round(q*math.sin(u+dx)),y,GLASS if y<91 else SUN)
            continue
        material=GREEN if y>95 else 'dark_prismarine'
        s.circle(x,z,r,y,material,3 if y<112 else 5)
        for a in range(12):
            u=math.tau*a/12
            s.at(x+round(r*math.cos(u)),z+round(r*math.sin(u)),y,'warped_planks')
    s.circle(x,z,7,114,GREEN)
    for y in range(115,119):s.circle(x,z,3,y,SUN if y<118 else 'dark_prismarine',1)
    for y in range(119,123):s.circle(x,z,123-y,y,GREEN)
    s.col(x,z,123,125,GILT)
    s.at(x,z,126,'gold_block')
    s.circle(x,z,7,113,GREEN,4)
    # Two public stair runs up to a U-shaped gallery.
    s.floor(307,491,365,500,74,'spruce_planks')
    for x0 in (307,358):
        s.floor(x0,498,x0+7,531,74,'spruce_planks')
        s.stairway(x0+2,512,4,65,10,-1)
        a=x0+7 if x0==307 else x0
        s.floor(a,501,a,531,75,WOOD)
        s.lights(x0+2,514,x0+6,528,74,6)
    s.floor(314,500,358,500,75,WOOD)
    for a in [315,323,331,341,349,357]:
        s.col(a,499,65,73,PILLAR)
        s.at(a,500,76,'lantern')
    for a in (316,325,333,339,347,356):
        for b in (493,500,511,523,528):
            s.at(a,b,64,SUN)
    for a in (316,323,330,342,349,356):
        s.floor(a-1,498,a+1,498,75,'red_wool')
        s.floor(a-1,497,a+1,497,75,TOP)
    s.floor(334,490,338,529,64,'red_wool')
    for b in range(503,525,3):
        for a,c in ((317,323),(326,331),(341,346),(349,355)):
            s.floor(a,b,c,b,65,'red_wool')
            s.floor(a,b-1,c,b-1,65,TOP)
            for edge in (a,c):s.at(edge,b,65,WOOD)
    s.floor(316,528,356,534,65,WOOD)
    s.floor(332,527,340,527,65,stair())
    s.box(317,535,355,535,65,81,'red_wool')
    for a in range(317,355,3):s.col(a,534,66,81,'red_terracotta')
    s.box(328,533,344,533,69,78,WHITE)
    s.box(329,532,343,532,70,77,'blue_terracotta')
    for i in range(4):
        for j in (-1,1):s.at(336+i*j,531,76-i,GILT)
    s.box(335,530,337,530,66,67,'stripped_spruce_log')
    s.at(336,530,68,CAP)
    for a in (320,352):
        s.col(a,530,66,68,BLACK)
        s.at(a,530,69,SUN)
    s.col(x,z,88,113,'oak_fence')
    s.circle(x,z,5,87,GILT,1)
    for i in range(8):
        a,b=x+round(5*math.cos(i*math.pi/4)),z+round(5*math.sin(i*math.pi/4))
        s.col(a,b,85,86,SUN)
        for j in range(6):s.at(x+round(j*math.cos(i*math.pi/4)),z+round(j*math.sin(i*math.pi/4)),87,GILT)

def library(s):
    s.floor(375,494,410,534,64,'oak_planks')
    s.edge(375,494,410,534,65,82,'bricks')
    for y in (65,73,81,82):
        s.edge(374,493,411,535,y,y,TRIM)
    for a in (375,410):
        for b in range(498,533,5):
            for y in (67,75):s.box(a,b-1,a,b+1,y,y+4,GLASS)
            s.col(a,b-2,66,80,TRIM)
        s.box(a-1,512,a+1,515,65,69,AIR)
    for b in (494,534):
        for a in range(378,410,5):
            for y in (67,75):s.box(a-1,b,a+1,b,y,y+4,GLASS)
            s.col(a-2,b,66,80,TRIM)
        s.box(390,b-1,396,b+1,65,70,AIR)
    for y in range(83,91):
        i=y-83
        s.floor(373+i*2,492+i*2,412-i*2,536-i*2,y,'deepslate_bricks')
    s.box(387,504,398,524,83,90,GLASS)
    portico(s,393,489,14,77,[-11,-5,5,11])
    s.floor(376,495,409,533,73,'spruce_planks')
    s.floor(388,506,397,522,73,AIR)
    s.edge(387,505,398,523,74,74,WOOD)
    for y in (65,74):
        for a in (378,383,402,407):
            for b,d in ((502,510),(517,525)):
                s.box(a,b,a,d,y,y+3,'bookshelf')
                for k in (b,d):s.col(a,k,y,y+3,POST)
        for b in (509,519):s.at(393,b,83,SUN)
        s.lights(378,497,409,532,y+8,6)
    s.floor(388,506,397,522,73,AIR)
    s.stairway(378,530,4,65,9,-1)
    s.box(378,520,381,530,74,78,AIR)
    s.desk(390,501,7)
    for b in (507,511,517,521):
        s.desk(390,b,6)
        for a in (391,394):s.at(a,b+1,65,SL)
    for a in (385,399):s.display(a,529,'chiseled_bookshelf')
    for x in (384,398):
        for b in (498,527):
            s.floor(x,b,x+3,b,74,TOP)
            s.at(x,b,75,'lantern')
    s.lights(377,498,405,532,83)

def pine(s,x,z):
    s.circle(x,z,6,64,'rooted_dirt')
    s.circle(x,z,7,64,TRIM,1)
    s.box(x-1,z-1,x+1,z+1,65,75,'dark_oak_log[axis=y]')
    for i in range(6):
        angle=i*2.4
        for k in range(10):
            a,b=x+round(k*math.cos(angle)),z+round(k*math.sin(angle))
            s.col(a,b,70+i+k//2,72+i+k//2,POST)
        for dy,r in enumerate((4,5,4,2)):s.circle(a,b,r,75+i+dy,DARK)
    for y in range(76,85):s.circle(x,z,max(2,(85-y)//2+1),y,DARK)

def meian(s):
    s.floor(264,498,297,527,64,'spruce_planks')
    s.edge(264,498,297,527,65,71,'bricks')
    for z in (498,527):
        for a in range(267,297,5):
            s.box(a-1,z,a+1,z,67,69,'light_gray_stained_glass')
            s.col(a-2,z,65,71,POST)
        s.box(278,z,283,z,65,69,AIR)
    for a in (264,297):
        s.box(a,510,a,513,65,69,AIR)
        for b in (502,507,517,522):s.box(a,b,a,b+2,67,69,GLASS)
    for i in range(10):
        s.floor(261+i,493+i*2,300-i,530-i*2,72+i,TILE)
        s.floor(261+i,493+i*2,300-i,493+i*2,72+i,'polished_deepslate')
    for x in (264,271,276,285,290,297):
        s.col(x,495,65,71,POST)
        s.at(x,494,70,SUN)
    s.lights(267,501,296,526,72,7)
    s.box(267,519,275,522,65,66,BLACK)
    s.floor(267,518,275,518,66,WHITE)
    for a in (268,270,271,273,274):s.at(a,518,67,BLACK)
    for b in (504,509,514):
        s.bench(271,b)
        s.bench(290,b)
    for a in (278,282,286,290):s.at(a,525,65,'note_block')
    pine(s,279,470)

def build(v,states):
    s=Site(v,states,S)
    # Warm stone inlays distinguish this block from Jiulonghu's grey avenues.
    for z in range(445,545,5):s.floor(255,z,417,z,64,'polished_diorite')
    for a in range(256,418,6):s.floor(a,444,a,545,64,'polished_diorite')
    for a in (327,345):s.floor(a,443,a,481,64,BLACK)
    for b in (484,488):s.floor(254,b,418,b,64,ST)
    for b in (451,464,477):
        for a in (308,319,353,364):s.tree(a,b,OAK,10)
    for a in (266,291,378,391,404):
        s.tree(a,452,CHERRY if a in (266,391) else DARK)
        s.bench(a,458)
        s.lamp(a+4,458)
    for a in (310,321,329,343,351,362):
        s.box(a-1,444,a+1,447,65,73,TRIM)
        s.floor(a-1,444,a+1,447,65,ST)
        s.floor(a-2,443,a+2,448,74,WHITE)
        s.floor(a-1,444,a+1,447,75,WOOD)
    for a,b in ((310,329),(343,362)):
        s.box(a,445,b,446,65,69,'bricks')
        s.floor(a,445,b,446,70,TRIM)
        s.box(a+4,445,a+6,446,65,68,AIR)
    s.box(329,445,343,446,73,75,TRIM)
    s.floor(328,444,344,447,76,WHITE)
    for a in range(331,343,2):s.at(a,444,74,BLACK)
    # An inlaid spring leaves two open paths on the axis.
    for y,t,r in [(64,ST,6),(64,'prismarine',5),(64,'light_blue_stained_glass',4)]:
        s.circle(336,466,r,y,t)
    s.circle(336,466,5,65,SL,1)
    s.col(336,466,65,67,'sea_lantern')
    s.at(336,466,68,GILT)
    for a in (325,347):
        for b in (456,470,479):s.lamp(a,b)
    # Roofed oral-history gallery, aligned with the library.
    for a in range(375,413,6):
        for z in (466,476):s.col(a,z,65,71,PILLAR)
        s.at(a,471,71,SUN)
    s.floor(373,465,413,477,72,TRIM)
    for i in range(4):s.floor(373+i,465+i*2,413-i,477-i*2,73+i,TILE)
    for a in (379,387,395,403):s.display(a,471,'chiseled_quartz_block')
    hall(s);library(s);meian(s)
    for b in (495,508,523,538):
        for a in (259,301,370,415):s.lamp(a,b)
    for a in (266,286,295):s.tree(a,538,CHERRY)
    return s
