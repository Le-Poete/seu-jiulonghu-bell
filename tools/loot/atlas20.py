"""Assemble the standalone 2.0 atlas. All game data comes from the packaged resources."""
from pathlib import Path
from collections import Counter
import math,json,re
here=Path(__file__).resolve().parent
work=here.parents[1]
base=work/'res'
def load(file):return json.loads(file.read_bytes())
def encode(o):return json.dumps(o,ensure_ascii=False,separators=(',',':')).replace('</','<\\/')
def game(name):return load(base/(name+'.json'))
previous=load(work/'terrain/routes.json')
src=load(work/'terrain/map-source.json')
d=game('jiulong');items=game('prizes');tasks=game('quests')
assert len(tasks)==180 and len(d['loot'])==850 and len(d['loose'])==750 and len(d['rooms'])==60
assert previous['rooms']==d['rooms'][:35]
java=(work/'production/Bell.java').read_text('utf-8-sig')
def array(tag):return json.loads('['+java.split(tag+'={',1)[1].split('}',1)[0]+']')
groups=array('poolNames');models=array('LABELS');factions=array('factions')
legend=['食堂','自习','校园','工科','社团','运动','快递','馆藏','宿舍','珍藏','医护','考场','机房','商超']
kinds=dict(zip('food study campus tech club sport parcel archive dorm rare aid exam code market'.split(),legend))
site_names=dict(zip('path yard desk stall bench shelter room ring start stage'.split(),'路边 庭院草坪 桌面 摊位 长椅旁 校车站 房间 接应区 出发餐 舞台'.split()))
features=[[]for _ in range(5)]
for ob in src['features']:
 t=ob['tags'];points=ob['xz']
 if len(points)<2:continue
 if t.get('natural')=='water':g=1
 elif 'building' in t:g=4
 elif 'leisure' in t or 'natural' in t or 'landuse' in t:g=0
 elif 'highway' in t:g=2 if t['highway'] in ['footway','cycleway','steps','path'] else 3
 else:continue
 features[g].append('M'+' '.join(f'{round(x)},{round(z)}'for x,z in points)+('Z'if g in [0,1,4] else ''))
layers=[''.join(x) for x in features]
route_names=['橘园 ↔ 东门','南门 ↔ 北门','钟山书院 ↔ 梅园','兰园 ↔ 梅园','穹顶来信','九曲回潮']
paths=previous['path']
distances=[round(sum(math.dist(a,b) for a,b in zip(path,path[1:])))for path in paths]
for i,r in enumerate(d['paths']):assert (r[0],r[-1])==(paths[i][0],paths[i][-1])
nodes={};places=[]
def add(code,group,p,name,info='',extra='',mark=''):
 assert code not in nodes
 o=[code,group,name,p['x'],p['y'],p['z'],info,extra,mark]
 nodes[code]=o;places.append(o)
for i,p in enumerate(d['ends']):add('z'+str(i),'ends',p,p['name'],'以当局指引为准，进入接应区停留 10 秒。')
for i,p in enumerate(d['stops']):add('s'+str(i),'stops',p,p['name'],'校车每两分钟一班。需当局一卡通，每局限乘一次。')
for i,p in enumerate(d['boss']):add('b'+str(i),'boss',p,p['name'],['李文正图书馆','纪忠楼','九曲桥','体育馆'][i])
for i,p in enumerate(d['roads']):add('h'+str(i),'roads',p,p['name']+'路碑',f'校史拓印 · 第 {i+1} 站，右键雕纹书架。')
for i,p in enumerate(d['rooms']):add('r'+str(i),'rooms',p,p['name'],('二层 · ' if p['y']==75 else '')+kinds[p['kind']]+' · 到访或潜行委托在中心 15 格内计时。',p['kind'],'new' if i>=35 else '')
actrule=['前 8 分钟内到达指定教室。','到达田径场后疾跑 12 秒。','进入社团库房。','携带快递取件码到站。','倒计时剩余 12 至 3 分钟时登台。','在阅览室内停留 8 秒。']
for i,p in enumerate(previous['events']):
 add('e'+str(i),'event',p,p['name'],actrule[i],['教一 · 早八阶梯教室','桃园田径场','大活 · 社团库房','东门 · 末班快递','草地音乐节','李文正 · 夜读阅览室'][i])
bonus_names=array('bonusNames');bonus_rooms=array('bonusRooms')
for i,(n,r) in enumerate(zip(bonus_names,bonus_rooms)):
 p=d['rooms'][r]
 add('e'+str(i+6),'event',p,n,['潜行辨认 4 秒。','附近停留 6 秒。','先搜两箱，再停留 3 秒。','蹲下等待 5 秒。'][i%4],p['name'])
ops=re.findall(r'new Pin\((-?\d+),(\d+),(-?\d+),"([^"]+)",""\)',java.split('Pin[][] sites=')[1].split(';')[0])
assert len(ops)==8
for i,(x,y,z,n) in enumerate(ops):
 k=i//4;add(f'o{k}_{i%4}','special',dict(x=int(x),y=int(y),z=int(z)),n,route_names[k+4]+(' · 行动起点' if i%4==0 else ' · 校准顺序以当局提示为准' if k==0 else f' · 第 {i%4} 张样片'))
for i,p in enumerate(d['loot']):
 add(f'c{i}','hidden' if p['name'] else 'case',p,models[d['models'][i]],kinds[p['kind']]+'物资池',p['kind'],str(d['models'][i]))
for i,p in enumerate(d['loose']):
 add(f'l{i}','loose',p,site_names[p['name']]+'散物',kinds[p['kind']]+' · 每局随机刷新。',p['kind'],p['name'])
assert sum(p[1]=='hidden'for p in places)==177
groupsites=[['food','market'],['study','exam'],['dorm'],['tech','code'],['club'],['sport'],['parcel'],['archive']]
questdata=[]
for q in tasks:
 n,t,g=q['amount'],q['target'],q['goal'];keys=[];route=None;theme=[]
 if g in ('visit','guard'):keys=['r'+str(t)];hint=nodes[keys[0]][2]+(' · 潜行 'if g=='guard' else ' · 停留 ')+str(n)+' 秒'
 elif g in ('exit','boss','event'):
  keys=[{'exit':'z','event':'e','boss':'b'}[g]+str(t)];hint={'exit':'从此处撤离','boss':'完成挑战','event':'完成活动'}[g]+' · '+nodes[keys[0]][2]
 elif g=='road':keys=['h'+str(j) for j in range(n)];hint=f'依次拓印 {n} 处路碑'
 elif g=='bus':keys=['s'+str(j)for j in range(8)];hint='用一卡通乘坐校车'
 elif g=='campus':keys=['e'+str(j)for j in range(18)];hint=f'完成 {n} 个活动，以当局安排为准'
 elif g=='operation':keys=[f'o{t}_{j}' for j in range(4)];route=t+4;hint='专场行动 · '+route_names[route]+'，获得奖品'
 elif g=='route':
  route=t;keys=['z'+str(j) for j in [(0,1),(2,3),(4,5),(6,5)][t]];hint='普通路线 · '+route_names[t]+'，从另一端撤离'
 elif g=='group':
  theme=groupsites[t];hint=f'新带出 {groups[t]} × {n} · 仅标出建议搜寻区'
 else:
  hint={'search':f'搜完 {n} 个不同容器','loose':f'捡起 {n} 件散物','kill':f'驱散 {n} 只异怪','value':f'当局新物资估值达到 {n} 币',
        'collect':f'拾光册累计点亮 {n} 件','quiet':'全程不击杀','streak':f'连续撤离 {n} 次','speed':f'开局 {n//60} 分 {n%60} 秒内撤离','later':f'最后 {n} 秒内撤离'}[g]
 assert all(k in nodes for k in keys)
 questdata.append(dict(id=q['id'],name=q['title'],author=q['speaker'],faction=factions[q['faction']] if q['faction']>=0 else '',cat=q['category'],goal=g,keys=keys,route=route,theme=theme,info=hint))
bundle=dict(base=layers,paths=paths,routes=route_names,dist=distances,pins=places,quests=questdata,models=models,scatter=site_names,kinds=kinds,factions=factions)
template=(here/'atlas20.template').read_text('utf8')
assert template.count('@@DATA@@')==1
page=template.replace('@@DATA@@',encode(bundle))
assert src['source'] in page and src['licence'] in page
(here/'校园地图.html').write_text(page,encoding='utf8')
print('Complete',len(places),'sites,',len(tasks),'tasks,',len(page),'characters.',distances)
