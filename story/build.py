"""Compile hand-authored story lines for Bell.Quest and check their game data.

Run: python -B work/v20/story/build.py
Use --check to compare without writing. The optional path audit is separate.
Header   @ID prefix|faction|category[|prerequisite|first number]
Entry    speaker|title|goal[:target][:amount]|coins|story
Choice   append |other faction|answer 0|answer 1|reply 0|reply 1
Simple goals use amount, indexed goals use target, rooms and groups use both.
All objectives are confirmed on extraction by Bell's server-side journal.
"""
import json
from pathlib import Path
from collections import Counter
import sys

HOME=Path(__file__).resolve().parent
RES=HOME.parent/'res'
FILES=('main','factions','campus','hidden','boss','history')
ROLES=('周砚','唐栩','林禾','许师傅','小满','沈苇','阿秤','第九席')
GUILDS=('校卫队','科研联合组','校医院','后勤保障组','学生自治会','校史档案组','地下交易网络','未知组织')
INDEXED={'event':6,'boss':4,'exit':7,'operation':2,'route':4}
SCALED={'visit':60,'guard':60,'group':8}
SIMPLE={'search','loose','bus','kill','value','road','collect','quiet','streak','speed','later','campus'}
GROUP_KINDS=(('food','market'),('study','exam'),('dorm',),('tech','code'),('club',),('sport',),('parcel',),('archive',))
RANGES={'road':(1,4),'campus':(1,3),'speed':(650,1200),'later':(20,1200),'bus':(1,1),'quiet':(1,1),
        'visit':(2,30),'guard':(2,30),'group':(1,3),'streak':(2,6),'collect':(1,96)}
EXPECTED=(24,72,36,16,16,16)
SOURCES=('教一','田径场','社团库房','快递','草地音乐节','夜读')

def require(test,*args):
    if not test: raise ValueError(' '.join(str(item) for item in args))

def load(name):
    return json.loads((RES/name).read_text(encoding='utf-8'))

def parse(encoded):
    key,*nums=encoded.split(':')
    nums=list(map(int,nums))
    if key in SIMPLE:
        amount,=nums
        target=0
    elif key in INDEXED:
        target,=nums
        amount=1
        require(0<=target<INDEXED[key],encoded)
    else:
        target,amount=nums
        require(key in SCALED and 0<=target<SCALED[key],encoded)
    low,high=RANGES.get(key,(1,10000))
    require(low<=amount<=high,encoded)
    return key,target,amount

def read():
    rows=[]
    for category,fname in enumerate(FILES):
        prev=None
        for no,line in enumerate((HOME/(fname+'.story')).read_text(encoding='utf8').splitlines(),1):
            line=line.strip()
            if not line or line[0]=='#': continue
            try:
                if line.startswith('@'):
                    prefix,f,c,*rest=line[1:].split('|')
                    faction=int(f)
                    require(int(c)==category and -1<=faction<=7,line)
                    prev,index=rest if rest else ('','1')
                    index=int(index)
                    continue
                require(prev is not None,'缺少章节头')
                who,title,encoded,coins,text,*decision=line.split('|')
                ident=f'{prefix}{index:02}'
                goal,target,amount=parse(encoded)
                item=dict(id=ident,title=title,text=text,speaker=who,category=category,
                          faction=faction,prev=prev,goal=goal,target=target,amount=amount,reward=int(coins))
                require(who in ROLES and 1<len(title)<=12 and 14<=len(text)<=80,item)
                require(100<=item['reward']<=1200,ident)
                if category==1: require(who==ROLES[faction],ident)
                if decision:
                    other,a,b,r0,r1=decision
                    other=int(other)
                    require(0<=other<=7 and other!=max(0,faction) and a!=b,decision)
                    require(all(0<len(z)<=10 for z in (a,b)) and all(0<len(z)<=20 for z in (r0,r1)),decision)
                    item.update(choice=[a,b],other=other,reply=[r0,r1])
                rows.append(item)
                prev=ident
                index+=1
            except Exception as err:
                raise ValueError(f'{fname}.story 第{no}行 {line}') from err
    return rows

def validate(rows):
    count=Counter(q['category'] for q in rows)
    require(tuple(count[i] for i in range(6))==EXPECTED,count)
    index={}
    for q in rows:
        who=q['id']
        require(who not in index and (q['prev']=='' or q['prev'] in index),'前置或重复',q)
        index[who]=q
    for k in ('title','text'):
        c=Counter(q[k] for q in rows)
        require(max(c.values())==1,'重复',k,[t for t,num in c.items() if num>1])
    for prefix,qty in [('m',24),('h',16),('t',16)]+[(f'f{i}_',9) for i in range(8)]+[(f'a{i}_',3) for i in range(12)]+[(f'b{i}_',4) for i in range(4)]:
        chain=[index[f'{prefix}{i+1:02}'] for i in range(qty)]
        for j,q in enumerate(chain):
            if j and (prefix not in ('h','t') or j%4):
                require(q['prev']==chain[j-1]['id'],'断链',q)
    require((index['m01']['goal'],index['m01']['amount'])==('search',1),'首局')
    require((index['m02']['goal'],index['m02']['target'])==('visit',5),'钥匙')
    require((index['f3_01']['goal'],index['f3_01']['amount'])==('loose',1),'保障入门')
    require(all(q['goal'] in {'search','loose','group','visit','guard','collect'} for q in rows if q['category']==0),'主线不得依赖随机稀有物、限时或首领')
    require(all(sum(q['category']==1 and q['faction']==i for q in rows)==9 for i in range(8)),'势力数量')
    for name,size in [('boss',4),('event',6),('operation',2),('group',8)]:
        require({q['target'] for q in rows if q['goal']==name}==set(range(size)),name)
    require({q['goal'] for q in rows}==SIMPLE|set(INDEXED)|set(SCALED),'目标覆盖率')
    m=load('jiulong.json')
    prizes=load('prizes.json')
    require(all(p['id']==i for i,p in enumerate(prizes)),'藏品编号顺序发生变化')
    require('失物招领' in m['rooms'][5]['name'] and len(m['ends'])==7 and len(m['stops'])==8,'坐标表变化')
    require([r['name'] for r in m['roads']]==['三江','两江','南高','南工'],'路碑顺序变化')
    require([r['name'] for r in m['boss']]==['闭馆管理员','期末周之王','九龙湖水灵','跑操大魔王'],'首领顺序变化')
    require(len(m['paths'])==4,'路线数量变化')
    for tag,expected in zip(SOURCES,(26,-1,18,19,-1,1)):
        if tag=='田径场': continue
        if tag=='草地音乐节':
            require(m['stage']['name']==tag,'草坪舞台丢失')
            continue
        # byRoom() uses the first matching label. Added rooms can share a school building.
        require(next((j for j,a in enumerate(m['rooms']) if tag in a['name']),-1)==expected,'活动地点改变',tag)
    for p in m['ends']:
        nearby=lambda t:[a for a in m[t] if sum((a[k]-p[k])**2 for k in 'xyz')<=15*15]
        require(any(a['name']=='start' for a in nearby('loose')) and len(nearby('loot'))>=1,'起点无固定散物或容器',p)
    for q in rows:
        if q['goal'] in ('visit','guard'):
            loc=m['rooms'][q['target']]
            require(any(sum((a[k]-loc[k])**2 for k in 'xyz')<=15*15 for a in m['loot']),'房间未绑定搜刮点',loc)
    # Check actual loot tables for each location used by groupSite(), not just item IDs.
    sources=Counter(a['kind'] for a in m['loot'])
    def ids(kind):
        tab=load(f'data/seuraid/loot_table/{kind}.json')
        return {e.get('modifier',{}).get('components',{}).get('minecraft:custom_data',{}).get('seu',-1)
                for p in tab['pools'] for e in p['entries'] if e.get('weight',1)>0}
    for i,kinds in enumerate(GROUP_KINDS):
        pool=set(range(12*i,12*i+12))-{32}
        needed=max(q['amount'] for q in rows if q['goal']=='group' and q['target']==i)
        for kind in kinds:
            require(sources[kind]>=needed and pool<=ids(kind),'物资组来源不完整',i,kind,pool-ids(kind))
        require(min(prizes[x]['width']*prizes[x]['height'] for x in pool)*needed<=9,'物资组最少占用超出初始背包',i)
    require({32,76}<=set().union(*(ids(k) for k in sources)),'缺少乘车卡或取件码')
    print('任务数量',len(rows),'分类',list(count.values()),'文字最长',max(len(q['text']) for q in rows),
          '选择',sum('choice' in q for q in rows),'总奖励',sum(q['reward'] for q in rows))
    print('目标',dict(Counter(q['goal'] for q in rows)))
    print('地点',len({q['target'] for q in rows if q['goal'] in ['visit','guard']}),'任务可用来源点',[sum(sources[k] for k in kinds) for kinds in GROUP_KINDS])
    return index

if __name__=='__main__':
    rows=read()
    validate(rows)
    dest=RES/'quests.json'
    if '--check' not in sys.argv:
        dest.write_text(json.dumps(rows,ensure_ascii=False,indent=1)+'\n',encoding='utf8')
    require(load('quests.json')==rows,'目标 JSON 和手写稿不同')
    print('OK',str(dest))
