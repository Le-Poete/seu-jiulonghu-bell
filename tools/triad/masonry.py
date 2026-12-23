"""Integer building primitives. Public coordinates are X, Z, Y. Bounds are inclusive."""
from districts33 import *
import math
AIR='air'
SL='smooth_stone_slab[type=bottom,waterlogged=false]'
TOP='spruce_slab[type=top,waterlogged=false]'
TILE='deepslate_tiles'
BLACK='polished_blackstone_bricks'
ST='polished_andesite'
WHITE='smooth_quartz'
TRIM='smooth_sandstone'
CAP='chiseled_quartz_block'
PILLAR='quartz_pillar[axis=y]'
SUN='ochre_froglight'
WOOD='dark_oak_planks'
GILT='waxed_cut_copper'
GLASS='light_blue_stained_glass'
GREEN='waxed_oxidized_cut_copper'
POST='stripped_spruce_log[axis=y]'
OAK='oak_leaves[distance=7,persistent=true,waterlogged=false]'
DARK='dark_oak_leaves[distance=7,persistent=true,waterlogged=false]'
CHERRY='cherry_leaves[distance=7,persistent=true,waterlogged=false]'
def stair(f='south'):
    return 'polished_andesite_stairs[facing='+f+',half=bottom,shape=straight,waterlogged=false]'
class Site:
    def __init__(self,v,states,area):
        self.v=v
        self.states=states
        self.palette={s:i for i,s in enumerate(states)}
        self.area=area
    def val(self,t):
        if t not in self.palette:
            assert len(self.states)<256,t
            self.palette[t]=len(self.states)
            self.states.append(t)
        return self.palette[t]
    def box(self,x,z,X2,Z2,y,h,t):
        assert x<=X2 and z<=Z2 and 64<=y<=h<=211 and inside(x,z,self.area)and inside(X2,Z2,self.area)and inside(x,Z2,self.area),(x,z,X2,Z2,y,h)
        self.v[z-Z:Z2-Z+1,x-X:X2-X+1,y-48:h-47]=self.val(t)
    def floor(self,a,b,c,d,y,t):self.box(a,b,c,d,y,y,t)
    def at(self,x,z,y,t):self.box(x,z,x,z,y,y,t)
    def col(self,x,z,y,h,t):self.box(x,z,x,z,y,h,t)
    def edge(self,a,b,c,d,y,h,t):
        for x in [a,c]:self.box(x,b,x,d,y,h,t)
        for z in [b,d]:self.box(a,z,c,z,y,h,t)
    def circle(self,x,z,r,y,t,thick=None):
        for a in range(-r,r+1):
            b=int(math.sqrt((r+.33)**2-a*a))
            if thick and abs(a)<r-thick+.33:
                c=int(math.sqrt((r+.33-thick)**2-a*a))
                if b<=c:continue
                self.floor(x+a,z-b,x+a,z-c-1,y,t)
                self.floor(x+a,z+c+1,x+a,z+b,y,t)
            else:self.floor(x+a,z-b,x+a,z+b,y,t)
    def lights(self,x,z,u,v,y,step=7,mat=SUN):
        for a in range(x,u+1,step):
            for b in range(z,v+1,step):self.at(a,b,y,mat)
    def bench(self,x,z):
        self.floor(x-2,z,x+2,z,65,TOP)
        for a in (x-2,x+2):self.at(a,z,65,POST)
    def lamp(self,x,z):
        self.at(x,z,65,'chiseled_deepslate')
        self.col(x,z,66,68,'oak_fence')
        self.at(x,z,69,SUN)
        self.at(x,z,70,'polished_blackstone_slab[type=bottom,waterlogged=false]')
    def tree(self,x,z,t=OAK,h=8):
        self.floor(x-1,z-1,x+1,z+1,64,'rooted_dirt')
        for y,r in [(h-3,2),(h-2,3),(h-1,3),(h,2),(h+1,1)]:
            self.circle(x,z,r,y+64,t)
        self.col(x,z,65,64+h-2,'oak_log[axis=y]')
    def stairway(self,x,z,w,y,height,dir=1):
        # Ascend from (x,z), lowest tread at y. Top landing follows the run.
        for i in range(height):
            zz=z+i*dir
            if i:self.box(x,zz,x+w-1,zz,y,y+i-1,ST)
            self.floor(x,zz,x+w-1,zz,y+i,stair('south' if dir==1 else 'north'))
            self.box(x,zz,x+w-1,zz,y+i+1,y+i+4,AIR)
    def display(self,x,z,mat='amethyst_block'):
        self.at(x,z,65,BLACK)
        self.at(x,z,66,mat)
        self.at(x,z,67,'glass')
        self.at(x,z,68,SL)
    def desk(self,x,z,w=5):
        self.floor(x,z,x+w-1,z,65,TOP)
        for a in [x,x+w-1]:self.at(a,z,65,'spruce_planks')
        self.at(x,z,66,'lantern')
