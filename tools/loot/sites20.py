"""Read the real staged Anvil chunks. Append sites without touching the save."""
from catalog20 import *
from functools import lru_cache
import io,zlib,nbtlib
import numpy as np
from scipy import ndimage as nd
region=work/'stage/saves/SEU_Bell/dimensions/minecraft/overworld/region'
@lru_cache(12)
def mca(x,z):return (region/f'r.{x}.{z}.mca').read_bytes()
@lru_cache(1800)
def chunk(x,z):
 data=mca(x>>5,z>>5);o=4*((x&31)+32*(z&31));p=(int.from_bytes(data[o:o+3])<<12)
 if not p:return {}
 n=int.from_bytes(data[p:p+4]);assert data[p+4]==2
 f=nbtlib.File.parse(io.BytesIO(zlib.decompress(data[p+5:p+4+n])))
 result={}
 for sect in f['sections']:
  sy=int(sect['Y'])
  if sy<4:continue
  state=sect['block_states']
  ids=[str(v['id']).removeprefix('minecraft:') for v in state['palette']]
  bits=max(4,(len(ids)-1).bit_length())
  result[sy]=(ids,state.get('data'),bits,64//bits,(1<<bits)-1)
 return result
def block(x,y,z):
 sec=chunk(x>>4,z>>4).get(y>>4)
 if sec is None:return 'none'
 names,data,bits,n,mask=sec
 if data is None:return names[0]
 q=(x&15)+((z&15)<<4)+((y&15)<<8)
 return names[(int(data[q//n])>>(q%n*bits))&mask]
def pt(x,y,z,name='',kind=''):return dict(x=int(x),y=int(y),z=int(z),name=name,kind=kind)
def pos(a):return (a['x'],a['y'],a['z'])
roomspec=[
 (0,'李文正 · 旧刊修复室','archive'),(1,'李文正 · 夜间还书处','study'),
 (3,'纪忠 · 试卷装订室','exam'),(4,'纪忠 · 黑板报工坊','study'),
 (6,'梅园 · 糕点试制间','food'),(8,'梅园 · 针线角','dorm'),
 (9,'桃园 · 早班备餐室','food'),(11,'桃园 · 单车维修间','tech'),
 (12,'橘园 · 到货理货间','market'),(14,'橘园 · 遗落物登记室','campus'),
 (15,'兰园 · 晾晒间','dorm'),(16,'兰园 · 晚间讨论室','study'),
 (17,'焦廷标馆 · 录音间','club'),(18,'大活 · 海报仓','club'),
 (19,'东门 · 退件复核室','parcel'),(20,'体育馆 · 队医室','aid'),
 (22,'游泳馆 · 计时台','sport'),(23,'计算机楼 · 存储实验室','code'),
 (25,'电工电子 · 焊接工坊','tech'),(26,'教一 · 讲义校对室','exam'),
 (27,'教八 · 晒图室','study'),(29,'人文 · 口述史工作室','archive'),
 (30,'钟山 · 印谱室','archive'),(31,'校医院 · 夜间值班室','aid'),
 (32,'信息 · 光纤实验室','code')]
themes={
 'archive':('bookshelf','dark_oak_planks','blue_stained_glass'),
 'study':('birch_planks','bookshelf','light_blue_stained_glass'),
 'exam':('oak_planks','green_concrete','white_stained_glass'),
 'food':('orange_terracotta','smooth_quartz','yellow_stained_glass'),
 'campus':('light_blue_concrete','birch_planks','cyan_stained_glass'),
 'dorm':('white_wool','pink_terracotta','pink_stained_glass'),
 'market':('hay_block','yellow_terracotta','orange_stained_glass'),
 'parcel':('stripped_oak_wood','brown_terracotta','yellow_stained_glass'),
 'tech':('cut_copper','iron_block','light_gray_stained_glass'),
 'code':('cyan_terracotta','black_concrete','cyan_stained_glass'),
 'club':('purple_terracotta','black_wool','magenta_stained_glass'),
 'aid':('white_concrete','red_terracotta','white_stained_glass'),
 'sport':('red_terracotta','iron_block','red_stained_glass')}
forms={'food':[4,4,11],'study':[0,2,8],'campus':[0,8,11,10],'tech':[5,5,10],
       'club':[10,6],'sport':[6,9],'parcel':[3,3,11],'archive':[2,8,7],
       'dorm':[0,6,9],'rare':[7,7,2,10],'aid':[1,1,1,4],'exam':[8,0,2],'code':[5,10],'market':[3,4,11]}
def make():
 rng=random.Random(20060901)
 m=load(source/'jiulong.json');assert (len(m['loot']),len(m['loose']),len(m['rooms']))==(602,452,35)
 deco=[];reserved={pos(v) for k in ['loot','loose','rooms','stops','roads','ends','boss','enemies','signs'] for v in m[k]}|{pos(m['stage'])}
 field=np.load(work/'terrain/field.npy')
 def connected(f):
  lab,_=nd.label(f);return lab==lab[1536+202,2048]
 floor=connected(field>0);free=floor.copy()
 def off(x,z,r):
  x+=2048;z+=1536
  free[max(0,z-r):z+r+1,max(0,x-r):x+r+1]=False
 for k,r in [('rooms',12),('stops',9),('roads',5),('boss',22),('ends',9),('enemies',3),('signs',4),('loot',3),('loose',3)]:
  for q in m[k]:off(q['x'],q['z'],r)
 off(m['stage']['x'],m['stage']['z'],22)
 paths=[np.loadtxt(work/'terrain'/f'path{i}.txt',dtype=int).tolist() for i in range(4)]
 special=load(source/'specialpaths.json')
 lines=set()
 for path in paths+special:
  for (x,z),(xx,zz) in zip(path,path[1:]):
   n=max(abs(xx-x),abs(zz-z),1)
   for j in range(n):
    u,v=round(x+(xx-x)*j/n),round(z+(zz-z)*j/n);lines.add((u,v));off(u,v,2)
 ok=nd.minimum_filter(free,size=(11,13),mode='constant')
 def reserve(q):
  c=pos(q);assert c not in reserved and block(*c)=='air',(q,block(*c));reserved.add(c)
 def box(x,z,k,hidden=False):
  q=pt(x,65,z,'藏品' if hidden else '',k);reserve(q)
  m['loot'].append(q);m['models'].append(rng.choice(forms[k]))
 def loose(x,z,k,label):
  q=pt(x,65,z,label,k);reserve(q);m['loose'].append(q)
 def interior(x,z,n,k):
  room=pt(x,65,z,n,k);reserve(room);m['rooms'].append(room)
  for sign in (-1,1):
   marker=pt(x,68,z+sign*4,n,'gold' if sign==1 else 'blue')
   reserve(marker);m['signs'].append(marker)
  base,top,glass=themes[k]
  def place(dx,dy,dz,label,mat):
   q=pt(x+dx,65+dy,z+dz,label,'minecraft:'+mat);reserve(q);deco.append(q)
  # Four open entries and two crossing three-block aisles. No interactive storage blocks.
  for j in (-1,1):
   for f in (-1,1):
    for u in (2,3,4):
     place(j*u,0,f*4,'worktop',base)
     place(j*u,1,f*4,'partition',top if u==4 or f<0 else glass)
    place(j*5,0,f*3,'column','stripped_spruce_wood')
    place(j*5,1,f*3,'column',glass)
    place(j*5,2,f*3,'lamp','ochre_froglight' if k in ('club','food','dorm','market','parcel','campus') else 'sea_lantern')
    place(j*5,0,f*2,'sideboard',top)
   box(x+4*j,z-3,'rare' if j==1 else k,True)
   box(x+4*j,z+2,k)
   box(x+2*j,z+3,'campus' if j==1 else k)
   loose(x+2*j,z-3,k,'room');loose(x+4*j,z-1,k,'room')
  off(x,z,10)
 solid={'smooth_stone','oak_planks','spruce_planks','polished_andesite','light_gray_concrete','birch_planks','white_concrete','stone','smooth_quartz','gray_concrete','stone_bricks','polished_diorite','quartz_block','quartz_bricks','light_gray_terracotta','polished_granite'}
 def roof(x,z):
  for y in range(69,112):
   b=block(x,y,z)
   if b not in ('air','none','water') and not any(q in b for q in ('leaves','log','lamp','fence')):return y
  return -1
 def room(x,z):
  if not free[1536+z-5:1536+z+6,2048+x-6:2048+x+7].all():return False
  if block(x,64,z) not in solid or roof(x,z)<0:return False
  if any(roof(x+dx,z+dz)<0 for dx in (-4,4) for dz in (-3,3)):return False
  for dx in range(-5,6):
   for dz in range(-4,5):
    if any(block(x+dx,y,z+dz)!='air' for y in range(65,69)):return False
  return True
 for j,(idx,n,k) in enumerate(roomspec):
  q=m['rooms'][idx];x,z=q['x'],q['z'];rad=138
  zz,xx=np.nonzero(ok[z+1536-rad:z+1536+rad+1:3,x+2048-rad:x+2048+rad+1:3])
  xx=xx*3-rad;zz=zz*3-rad
  for ix in np.argsort(xx*xx+zz*zz):
   u,v=x+int(xx[ix]),z+int(zz[ix])
   if room(u,v):
    interior(u,v,n,k);print(n,u,v,'roof',roof(u,v),'floor',block(u,64,v),flush=True);break
  else:raise ValueError('no roofed site near '+n)
 suitable=nd.minimum_filter(free,size=3,mode='constant')
 def slot(x,z,sky):
  if not suitable[z+1536,x+2048] or not free[z+1536,x+2048]:return False
  if block(x,64,z) in ('air','water','none','short_grass') or any(block(x,y,z)!='air' for y in (65,66,67)):return False
  if sky and any(block(x,y,z) not in ('air','none') for y in range(68,320)):return False
  return True
 # Distribute additions across all four travel corridors, offset from the walking line.
 for j,path in enumerate(paths):
  for isbox,num in [(True,[25,25,24,24][j]),(False,[50,50,49,49][j])]:
   for ix in range(num):
    center=round((ix+.5)*len(path)/num)
    offsets=[(a,b) for a in range(-21,22,3) for b in range(-21,22,3) if 30<=a*a+b*b<=500]
    rng.shuffle(offsets)
    for skip in (0,12,-12,24,-24,36,-36,57,-57,98,-98,155,-155):
     x,z=path[(center+skip)%len(path)]
     for dx,dz in offsets:
      u=x+dx;v=z+dz
      if not slot(u,v,not isbox):continue
      if isbox:
       k=rng.choice(['campus','aid','parcel','food','tech','sport','archive','market','club','code','exam','study','dorm','rare'])
       box(u,v,k,ix%6==2);off(u,v,7)
      else:
       loose(u,v,rng.choice(['campus','study','food','sport','club','parcel','archive','tech']),'yard');off(u,v,6)
      break
     else:continue
     break
    else:raise ValueError(('no site',j,isbox,ix,center))
 assert len(m['models'])==len(m['loot'])==850 and len(m['loose'])==750 and len(m['rooms'])==60
 boxes=m['loot'][602:];drops=m['loose'][452:];newrooms=m['rooms'][35:]
 assert not {(a['x'],a['z']) for a in boxes+drops+deco}&lines
 walk=floor.copy()
 for q in boxes+deco:walk[q['z']+1536,q['x']+2048]=False
 live=connected(walk)
 for q in boxes+drops+newrooms:
  x,y,z=pos(q)
  assert block(x,y,z)==block(x,y+1,z)=='air'
  assert floor[z+1536,x+2048] and block(x,y-1,z) not in ['none','air','water']
  assert any(live[z+1536+b,x+2048+a] and block(x+a,y,z+b)==block(x+a,y+1,z+b)=='air' for a,b in ((1,0),(0,1),(-1,0),(0,-1))),q
 for q in drops+newrooms:assert live[q['z']+1536,q['x']+2048]
 for q in m['loot'][:602]+m['loose'][:452]+m['rooms'][:35]+m['ends']+m['stops']:
  x,y,z=pos(q)
  if y==65:
   a=slice(z+1535,z+1538),slice(x+2047,x+2050)
   assert not floor[a].any() or live[a].any(),q
 print('validated',len(boxes),'containers',len(drops),'outdoor+room candidates',len(newrooms),'interiors',len(deco),'decor blocks',len(lines),'protected waypoints')
 print('content',collections.Counter(q['kind'] for q in m['loot']),'hidden',sum(bool(q['name']) for q in m['loot']))
 put(out/'jiulong.json',m);put(out/'interiors.json',deco)
if __name__=='__main__':make()
