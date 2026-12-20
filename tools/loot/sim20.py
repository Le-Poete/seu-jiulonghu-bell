"""Offline reproducible loot and packing experiment. No client or save access."""
from catalog20 import *
from functools import lru_cache
from collections import Counter,defaultdict
from itertools import accumulate
from statistics import mean
from scipy.spatial import cKDTree
import csv
import numpy as np

actual=out.parent/'production/Bell.java'
if not actual.exists():actual=out.parent/'Bell.java'
java=actual.read_text('utf-8-sig')
def java_list(tag):
 return json.loads('['+java.split(tag+'={',1)[1].split('}',1)[0]+']')
data=load(out/'jiulong.json');catalog=load(out/'prizes.json')
weights=[p['width']*p['height'] for p in catalog]
prices=[p['price'] for p in catalog]
quality=[(-p['price']/weights[i],-p['price'],i) for i,p in enumerate(catalog)]
model_names=java_list('LABELS');pack_names=java_list('packNames')
grids=list(zip(java_list('COL'),java_list('ROW')))
assert grids==[(3,3),(6,3),(9,3),(9,4),(9,5),(9,6)]
assert all(max(q['width'],q['height'])<=3 and
           (weights[i]<=6 or i==317 and weights[i]==9 and q['price']==0)
           for i,q in enumerate(catalog))
model_theme=Counter((id_,p['kind']) for id_,p in zip(data['models'],data['loot']))
model_count=Counter(data['models'])
tabs={};prob={}
for src in (out/'data/seuraid/loot_table').glob('*.json'):
 key=src.stem;tab=load(src);pools=[];absent=[1.0]*len(catalog)
 for p in tab['pools']:
  roll=p['rolls'];a,b=(roll['min'],roll['max']) if type(roll)==dict else (roll,roll)
  chance=p.get('condition',{}).get('chance',1)
  assert 0<chance<=1 and 0<a<=b
  if 'modifier' not in p['entries'][0]:
   assert all('modifier' not in v for v in p['entries']);continue
  w=Counter()
  for v in p['entries']:
   i=identifier(v);assert entry(catalog[i],v['weight'])==v
   w[i]+=v['weight']
  total=sum(w.values());assert min(w.values())>0
  for i,v in w.items():
   absent[i]*=1-chance*(1-mean((1-v/total)**n for n in range(a,b+1)))
  pools.append((chance,a,b,list(w),list(accumulate(w.values()))))
 tabs[key]=pools;prob[key]=[1-x for x in absent]
assert set(tabs)=={v['kind'] for v in data['loot']}
assert all(any(p[i]>0 for p in prob.values()) for i in range(124,280))
pool=json.loads(java.split('int[][] POOL=')[1].split(';')[0].replace('{','[').replace('}',']'))
assert 'q<610?' in java and 'q<915?' in java and 'q<993?' in java and 'case "path"->30' in java
rates=dict(start=1,desk=.54,shelter=.56,stage=.56,path=.30,bench=.38,yard=.38,ring=.38)
groups={'food':0,'market':0,'aid':0,'study':1,'exam':1,'tech':3,'code':3,'club':4,'sport':5,'parcel':6,'archive':7}
def write_csv(fn,rows):
 assert fn.parent==here
 with fn.open('w',encoding='utf-8-sig',newline='') as f:csv.writer(f).writerows(rows)
def directory():
 from PIL import Image
 from laptop_art import guide_fields
 from vault_items import guide_fields as vault_fields
 iconroot=out/'assets/seuraid'
 old=load(source/'prizes.json')
 assert all(all(v[q]==catalog[i][q] for q in v if q!='price') for i,v in enumerate(old))
 hints=defaultdict(list)
 for i,name in zip((109,110,116,71),data['boss']):hints[i].append(name['name']+'首通')
 for i,name in zip((22,70,59,80,58,95),java_list('events')):hints[i].append(name)
 if 'bonusNames={' in java:
  for i,n in zip(java_list('bonusItem'),java_list('bonusNames')):hints[i].append(n)
 if 'exchangeID={' in java:
  for i,n in zip(java_list('exchangeID'),java_list('factions')):hints[i].append(n+'兑换')
 hints[115].append('按三江、两江、南高、南工的顺序完成拓印')
 for i,n in enumerate(['穹顶来信，超过90秒回到主盘并接应','穹顶来信，90秒内回主盘且接应时潜行不足5秒','穹顶来信，90秒内回主盘且接应时累计潜行5秒','九曲回潮，第一张样片原地潜行封存并带出','九曲回潮，第二张样片原地潜行封存并带出','九曲回潮，三张样片全部收集并带出'],118):hints[i].append(n)
 for i in range(96,115):hints[i].append('四区首领随机奖励')
 rows=[['编号','物资','品类','品质','宽×高','格数','回收价（校园币）','每格价值（校园币）','恢复饥饿点','恢复生命点','优先搜寻','其他获取途径','说明','物品故事']]
 used=set()
 for i,p in enumerate(catalog):
  key=f'p{i:03d}'
  assert load(iconroot/'items'/(key+'.json'))['model']['model']=='seuraid:item/'+key
  assert load(iconroot/'models/item'/(key+'.json'))['textures']['layer0']=='seuraid:item/'+key
  with Image.open(iconroot/'textures/item'/(key+'.png')) as im:
   assert im.getbbox() and im.size==(16,16)
   if i>=124:
    assert im.tobytes() not in used;used.add(im.tobytes())
  ranking=sorted([(sum(n*prob[k][i] for (m,k),n in model_theme.items() if m==idx)/model_count[idx],name)
                  for idx,name in enumerate(model_names)],reverse=True)
  choose=[name for pr,name in ranking[:2] if pr>0]
  extras=list(hints[i])
  if any(i in v for v in pool):extras.append('地面散物')
  if i in (0,2,3,6):extras.append('出发点')
  if not choose and extras:choose.append(extras.pop(0))
  med=124<=i<=139
  note='仅限当局乘车一次，不能带出' if i==32 else '专场奖品，不可带入或保护' if 118<=i<=123 else '包扎间隔8秒' if med else '计入异常样本' if 140<=i<=155 else '周年展品' if 96<=i<=115 else ''
  if 280<=i<=317:
   main,other,note=guide_fields(i) if i<292 else vault_fields(i)
   choose,extras=[main],[other] if other else []
  assert choose,i
  rows.append([i,p['name'],p['group'],p['tier'],f"{p['width']}×{p['height']}",weights[i],prices[i],round(prices[i]/weights[i],2),p['food'] if not med and p['food'] else '',p['food'] if med else '','、'.join(choose),'、'.join(extras),note,p['story']])
 write_csv(here/'物资图鉴.csv',rows)
 print('Validated',len(rows)-1,'items,',len(used),'unique new textures,',len(tabs),'loot tables.',flush=True)
@lru_cache(None)
def possibilities(w,h,cols,rows):
 masks=[]
 for y in range(rows):
  for x in range(cols):
   for dx,dy in dict.fromkeys([(w,h),(h,w)]):
    if x+dx<=cols and y+dy<=rows:
     bits=sum(((1<<dx)-1)<<(x+cols*j) for j in range(y,y+dy))
     assert bits.bit_count()==dx*dy and bits.bit_length()<=cols*rows
     masks.append(bits)
 return tuple(masks)
placements=[[possibilities(p['width'],p['height'],*grid) for p in catalog] for grid in grids]
def pack(ids,t):
 occ=value=0;cols,rows=grids[t];cap=cols*rows;free=cap;available=placements[t]
 for i in ids:
  if weights[i]>free:continue
  for b in available[i]:
   if not (occ&b):
    occ|=b;free-=weights[i];value+=prices[i];break
  if not free:break
 assert occ.bit_count()==cap-free
 return value,cap-free
def sample(rng,cases,spots,n):
 acc=[];loose=0
 for case in rng.sample(cases,n):
  for ch,a,b,keys,counts in tabs[case['kind']]:
   if ch==1 or rng.random()<ch:
    acc+=rng.choices(keys,cum_weights=counts,k=rng.randint(a,b))
 for spot in rng.sample(spots,n*2):
  if rng.random()>=rates.get(spot['name'],.45):continue
  loose+=1
  if spot['name']=='start':acc.append(rng.choice([0,2,3,6]));continue
  q=rng.randrange(1000)
  k=(rng.randrange(4) if q<610 else rng.randrange(4,8) if q<915 else rng.randrange(8,10) if q<993 else rng.randrange(10,12))
  acc.append(pool[groups.get(spot['kind'],2)][k])
 card=32 in acc
 return [i for i in acc if i!=32],card,loose
def run(N=1200):
 assert N>=1000
 logs=defaultdict(list)
 for j,path in enumerate(data['paths']):
  tree=cKDTree(path)
  def near(tag):
   pts=data[tag]
   return [q for q,d in zip(pts,tree.query([(q['x'],q['z']) for q in pts])[0]) if d<=64]
  cases=near('loot');spots=near('loose');route=['橘园与东门','南门与北门','钟山书院与梅园','兰园与梅园'][j]
  print(route,'64-block corridor',len(cases),'cases',len(spots),'spots',flush=True)
  for n in (4,8,14):
   rng=random.Random(20261217+j*100+n)
   for _ in range(N):
    raw,card,loose=sample(rng,cases,spots,n)
    total=sum(prices[i] for i in raw);count=len(raw)
    ordered=sorted(raw,key=quality.__getitem__)
    for t in range(len(grids)):
     v,slots=pack(ordered,t)
     assert v<=total
     for label in [route,'四线等权']:logs[n,label,t].append([v,total,slots,count,card,loose])
 print('N per route and effort',N,'distinct loot rolls',12*N,'paired bag tests',12*N*6)
 rows=[['搜箱数','散物候选','穿校路线','背包','格数','轮数','带出P10','带出中位数','带出P90','带出均值','全部估值均值','价值带出率','平均占用率','平均候选物资件数','搜到一卡通概率','平均捡到散物数','带出价值达1500概率']]
 for (n,route,t),lines in sorted(logs.items()):
  v,total,slots,count,card,loose=np.array(lines).T;cap=math.prod(grids[t])
  pct=lambda x: f'{x*100:.1f}%'
  row=[n,2*n,route,pack_names[t],cap,len(lines),*[round(x) for x in np.percentile(v,[10,50,90])],round(v.mean()),round(total.mean()),pct(v.sum()/total.sum()),pct(slots.mean()/cap),round(count.mean(),2),pct(card.mean()),round(loose.mean(),2),pct((v>=1500).mean())]
  rows.append(row)
  if route=='四线等权':print(*row)
 write_csv(here/'行囊收益模拟.csv',rows)
 (here/'模拟口径.md').write_text(f'''# 物资容量与估值模拟

基于 2.0 的 280 项物资、14 张 Lootr 表、850 个容器和 750 个散物候选点。沿四条路线，选取距路径采样点水平距离不超过 64 格的候选点。每条路线分别随机不重复抽取 4、8、14 个容器，同时检查 8、16、28 个散物候选点。各组独立抽 {N} 轮，四条路线合计 {N*12} 组掉落。每组掉落给同一组 6 个空背包装填一次，共 {N*72} 次容量测试。固定种子为 20261217 加路线序号乘 100 再加箱数，序号从零起。

读取掉落池条件、权重与整数抽取次数，按标准难度模拟。地面物资沿用对局中不同点位的刷新率和品类权重。按格均价值降序选取，同值优先总价高者。用逐行、逐列、原方向优先的方式尝试放置，允许旋转 90 度，每件单独占据完整矩形。带出估值按成功撤离且全部回收计算。价值带出率是各组带出估值合计除以全部候选物资估值合计。四线等权行汇合四条路线的原始样本后重新计算百分位数。

这是有机会比较所有候选物资后再取舍的模拟，未求解理论最优，也没有模拟实际搜集顺序、楼层动线与时间限制。普通快捷栏补给和不可回收的一卡通不计带出估值。未计入安全箱、带入物、任务、专场、击杀、兑换、物资消耗、撤离奖励、失败损失和撤离成功率。达到 1500 币只表示满足估值条件，不能直接推导联合保管任务完成率。模拟没有运行游戏。
''',encoding='utf-8')
if __name__=='__main__':directory();run()
