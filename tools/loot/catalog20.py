"""Rebuild 2.0 items + NeoForge 26.3 loot from the immutable 1.6 resources."""
from pathlib import Path
import json,sys,collections,random,math
here=Path(__file__).resolve().parent
out=here.parents[1]/'res'
work=here.parents[1]
source=work/'terrain/res'
sys.path.insert(0,str(work/'deps'))
def load(p):return json.loads(p.read_bytes())
def put(p,obj):
 assert p.resolve().is_relative_to(out.resolve())
 p.parent.mkdir(exist_ok=True,parents=True)
 p.write_text(json.dumps(obj,ensure_ascii=False,separators=(',',':')),encoding='utf-8')
bands=[(10,40),(35,100),(90,280),(220,700),(600,1800),(1500,5000)]
def value(i,t,area,existing=None):
 if i==32:return 0
 lo,hi=bands[t]
 rng=random.Random(19020606+i)
 # Compact objects command a premium. At either extreme, keep room for variation.
 where=max(.08,min(.92,rng.uniform(.22,.94)-.097*(area-1)))
 if existing is not None:where=.7*max(0,min(1,(existing/area-lo)/(hi-lo)))+.3*where
 if i in (120,123,155,279):where=max(where,.82)
 quantum=[1,1,5,5,10,10][t]
 return min(hi*area,max(lo*area,round((lo+(hi-lo)*where)*area/quantum)*quantum))
def read():
 items=load(source/'prizes.json')
 assert len(items)==124
 tiers={p['t']:(p['color'],p['tier']) for p in items}
 for p in items:
  p['price']=value(p['id'],p['t'],p['width']*p['height'],p['price'])
 styles={}
 for row in (here/'items.txt').read_text('utf8').splitlines():
  if not row:continue
  if row.startswith('# '):g=row[2:];continue
  name,data,story=row.split('|');t,size,style,*amt=data.split();t=int(t);w,h=map(int,size)
  i=len(items);styles[i]=style;color,tier=tiers[t]
  items.append(dict(id=i,name=name,story=story,t=t,price=value(i,t,w*h),base='prismarine_shard',color=color,tier=tier,group=g,food=int(amt[0]) if amt else 0,width=w,height=h))
 assert len({p['name'] for p in items})==len(items)==280
 assert len({p['group'] for p in items})==10
 assert all(3<=p['food']<=8 and p['group']=='医疗用品' for p in items[124:140])
 for i,p in enumerate(items):
  assert p['id']==i and 1<=min(p['width'],p['height'])<=max(p['width'],p['height'])<=3 and p['width']*p['height']<=6
  lo,hi=bands[p['t']]
  assert lo<=p['price']/p['width']/p['height']<=hi or i==32 and p['price']==0
 return items,styles
def text(t,c):return dict(text=t,color=c,italic=False)
def entry(p,w):
 i=p['id']
 price=str(p['price'])+' 校园币' if i!=32 else '仅限当局'
 title=f"{p['group']} · {p['width']}×{p['height']} · {p['tier']}  · {price}"
 lore=[text(title,'#ebc771'),text(p['story'],'#92b9cb')]
 if 124<=i<140:lore.append(text(f"治疗 {p['food']} 点生命",'#70e5a1'))
 cs={'minecraft:custom_data':{'seu':i},'minecraft:item_model':f'seuraid:p{i:03d}','minecraft:custom_name':text(p['name'],p['color']),'minecraft:lore':lore}
 if p['t']>=4:cs['minecraft:enchantment_glint_override']=True
 return dict(type='minecraft:item',name='minecraft:'+p['base'],weight=w,modifier=dict(type='minecraft:set_components',components=cs))
def identifier(v):return v['modifier']['components']['minecraft:custom_data']['seu']
def create():
 items,styles=read()
 # This generator owns 0–279. Later catalogs (e.g. laptop_art.py) append
 # their own items without entering the 2.0 container pools.
 catalog=out/'prizes.json'
 extra=load(catalog)[len(items):] if catalog.exists() else []
 assert all(p['id']==i for i,p in enumerate(extra,len(items)))
 put(catalog,items+extra)
 # Fixed, reusable weighted themes. Preserve the separate one-pass and exhibit rolls.
 themes={
  'aid':(0,0,0,0,2,3),'food':(2,2,2,8,3),'market':(2,2,3,3,8,0),
  'dorm':(3,3,3,2,0,5),'campus':(3,3,4,8,0,7),'study':(4,4,4,5,8),
  'exam':(4,4,4,8,3,5),'tech':(6,6,6,5,5,0),'code':(5,5,5,6,4),
  'club':(7,7,7,5,8,9),'sport':(7,7,7,0,2,9),'parcel':(8,8,3,5,6,9),
  'archive':(9,9,4,4,8),'rare':(9,8,7,6,5,4,3,2,0)
 }
 boundaries=(124,140,156,172,188,204,220,236,252,266,280)
 collected=set();stats={};patch=out/'assets'/'seuraid'
 for k,blocks in themes.items():
  loot=load(source/'data'/'seuraid'/'loot_table'/(k+'.json'));pools=loot['pools']
  assert len(pools)==5
  for pool in pools:
   pool['entries']=[entry(items[identifier(v)],v['weight']) if 'modifier' in v else v for v in pool['entries']]
  base=pools[0]['entries']
  # Approximately half of the main rolls use new themes. Healing is concentrated at aid cases.
  new={}
  for group,n in collections.Counter(blocks).items():
   for i in range(boundaries[group],boundaries[group+1]):
    t=items[i]['t']
    wt=([28,51,50,22,6,1] if k=='rare' else [75,44,18,6,2,1])[t]
    new[i]=wt*n
  factor=sum(a['weight'] for a in base)*(1.5 if k=='aid' else .93)/sum(new.values())
  for v in base:v['weight']*=10
  base.extend(entry(items[i],max(1,round(wt*factor*10))) for i,wt in sorted(new.items()))
  if k=='aid':
   pools.append(dict(rolls=1,entries=[entry(items[i],[30,17,7,3,1][items[i]['t']]) for i in range(124,140)]))
  # Anomalies are intentionally a separately weighted bonus, never a replacement for the card.
  freq={'rare':.21,'archive':.078,'code':.055,'tech':.055,'exam':.033,'club':.04}.get(k,.017)
  pools.append(dict(rolls=1,condition=dict(type='minecraft:random_chance',chance=freq),
                    entries=[entry(items[i],{2:30,3:14,4:4,5:1}[items[i]['t']]) for i in range(140,156)]))
  assert identifier(pools[1]['entries'][0])==32
  ids=set();expect=0
  for pool in pools:
   p=pool.get('condition',{}).get('chance',1);rolls=pool['rolls']
   if type(rolls) is dict:rolls=(rolls['min']+rolls['max'])/2
   assert p>0 and rolls>0
   total=sum(v['weight'] for v in pool['entries'])
   for v in pool['entries']:
    if 'modifier' not in v:continue
    i=identifier(v);assert i not in (115,116,*range(118,124)) and v['weight']>0
    ids.add(i);expect+=p*rolls*v['weight']/total*items[i]['price']
  stats[k]=dict(new=len([i for i in ids if i>=124]),expected=round(expect),anomaly=freq)
  collected|=ids
  put(out/'data'/'seuraid'/'loot_table'/(k+'.json'),loot)
 assert set(range(124,280))<=collected
 for i in styles:
  key=f'p{i:03d}'
  put(patch/'items'/(key+'.json'),dict(model=dict(type='minecraft:model',model='seuraid:item/'+key)))
  put(patch/'models'/'item'/(key+'.json'),dict(parent='minecraft:item/generated',textures={'layer0':'seuraid:item/'+key}))
 print('Catalog',len(items),collections.Counter(p['group'] for p in items),collections.Counter(p['t'] for p in items))
 print('Pools',stats)
 return items,styles
if __name__=='__main__':create()
