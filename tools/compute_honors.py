"""The hidden Millennium research tab. The server grants each mark explicitly."""
from pathlib import Path
import json

dest=Path(__file__).resolve().parents[1]/'res/data/seuraid/advancement/millennium'
rows=[
 ('千禧年七大难题','把机房里的那页草稿翻过来。','bookshelf'),
 ('黎曼猜想','第一份课题归档。工作站多出六张便签。','spyglass'),
 ('只需要大列巴就能解决吗？！！','庞加莱猜想已有答案。那一格有人替你填上了。','bread'),
 ('P 与 NP 问题','机房的时钟转了十二圈，验收只用了一秒。','comparator'),
 ('霍奇猜想','一个人在黑板前，粉笔越写越短。','amethyst_shard'),
 ('伯奇与斯温纳顿-戴尔猜想','第五格里的草稿一直叠到窗台。','prismarine_crystals'),
 ('纳维–斯托克斯方程','夜雨敲着机房的玻璃。最后一行随着水声落下。','water_bucket'),
 ('杨–米尔斯理论和质量缺口','屏幕暗下去之前，结果终于传回来了。','end_crystal'),
 ('成功——瘫坐眩晕','七题归档。天亮了，去梅园吃早饭吧。','nether_star')]
dest.mkdir(parents=True,exist_ok=True)
for i,(title,description,icon) in enumerate(rows):
 display=dict(title=title,description=description,announce_to_chat=False,show_toast=i>0,
              icon={'id':'minecraft:'+icon},frame='challenge' if i==8 else 'goal' if i in (1,2) else 'task',hidden=i==8)
 value={'criteria':{'mark':{'trigger':'minecraft:impossible'}},'display':display}
 if i==0:display['background']='minecraft:gui/advancements/backgrounds/adventure'
 else:value['parent']='seuraid:millennium/a00' if i<=7 else 'seuraid:millennium/a01'
 (dest/f'a0{i}.json').write_bytes((json.dumps(value,ensure_ascii=False,indent=1)+'\n').encode())

qa=Path(__file__).resolve().parents[1]/'QA/进度触发对照.json'
base=[v for v in json.loads(qa.read_bytes()) if not v[0].startswith('millennium/')]
for i,(name,description,_) in enumerate(rows):
    condition='s.lab.finale' if i==8 else f's.lab.solved({max(0,i-1)})'
    base.append([f'millennium/a0{i}',condition,name,description])
qa.write_bytes(json.dumps(base,ensure_ascii=False,indent=1).encode())
