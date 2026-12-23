"""Side letters and the campus index, installed only into the assembled 3.3 resources.

Building dates: https://splgwh.seu.edu.cn/25035/list.htm
Campus history: https://djqxq.seu.edu.cn/4638/list.htm
All correspondence and the misdated lending slip are fiction.
"""
import json
from pathlib import Path

# A trace goal references a guaranteed physical case by its current loot index.
# A visit or guard goal references a room and a duration in seconds.
CHAPTERS = [
    ("还书日期是明天", "小满", 4, "visit", 60, 5, 200,
     "大礼堂建成于一九三一年。今晚它从梅园后面冒出来了。去红毯尽头听一会儿，空台上有人念你的借书证号。"),
    ("迟到的掌声", "小满", 4, "guard", 69, 6, 240,
     "掌声总比琴声早一拍。从礼堂两侧上二楼，在看台蹲下。上回我听清了四个字，像是「梅庵见面」。"),
    ("第四小节", "沈苇", 5, "visit", 62, 4, 220,
     "梅庵为纪念李瑞清而建。琴谱第四小节夹着一张借书单。请去琴谱室辨认背面的印章，墨还没干。"),
    ("退回原馆", "沈苇", 5, "trace", (387, 497), 1, 300,
     "章上写着孟芳。图书馆一九二三年就落成了，归还台的抽屉里却有张明天才用得上的催还单。把抽屉搜到底。"),
    ("松针做的书签", "沈苇", 5, "guard", 63, 5, 240,
     "催还单里裹着一根松针。去六朝松下蹲一会儿。树影合拢时，纸背会多出「南京铁道医学院」七个字。"),
    ("转接丁家桥", "林禾", 2, "visit", 64, 6, 250,
     "一九五八年，南京铁道医学院这个名字启用了。你去蔡翘楼值班室听听，电话另一头有人一直在报旧学号。"),
    ("示教室点名", "林禾", 2, "trace", (-654, 4), 1, 300,
     "我按学号找到了基一楼的点名册。搜完示教室里标记的容器，看看那个连着缺了七堂课的人叫什么。"),
    ("隔窗对表", "林禾", 2, "guard", 66, 7, 280,
     "缺席栏里写的是你。基二楼观察室有扇怪窗，蹲下去就看得见另一个你正站在玻璃对面，慢了整整一天。"),
    ("明天的馆藏", "林禾", 2, "visit", 67, 5, 250,
     "标本陈列室有个空展柜，展签写着「二〇〇〇年四月，南京铁道医学院与东南大学合并」。听一听柜子里的翻页声。"),
    ("谁替我值的班", "林禾", 2, "trace", (-561, 35), 1, 300,
     "我值班时总爱把书夹在急救箱后面。搜完医务站标记的箱子。借阅人的名字，能不能替我再确认一次？"),
    ("隔着一天的交班", "小满", 4, "guard", 70, 6, 320,
     "书背上有两个人的签名，笔迹一模一样。上到二层玻璃连廊，蹲下等昨天的你从楼下走过。别叫住他。"),
    ("借给下一场雨", "沈苇", 5, "visit", 36, 6, 500,
     "李文正图书馆的夜间还书处只剩一个空格。借书人签过两次名，一次是借走，一次是等你回来。最后一笔由你填。"),
]
HINTS = [
    "从梅园南面穿过校门，沿红毯走向演奏席。按 J 在校史栏追踪《还书日期是明天》。每封信都要安全带回。",
    "大礼堂东边的柱廊通往归还台。受托搜指定容器时，跟着蓝色微光，等全部物品显现。",
    "大礼堂西侧，琴谱室靠近水岸。搜索结束后可以从侧门返回礼堂。",
    "从梅庵往北走到松下。树东边通往四牌楼西廊，出击时先看本局的撤离安排。",
    "从橘园北站向北，沿青色地砖走到值班室。楼上连廊可通往两侧教学楼。",
    "蔡翘楼西边，示教室位于一楼。楼南侧的地面通道直通院外。",
    "蔡翘楼东边，从观察室沿楼上玻璃通道向南可到医务站。",
    "南排西侧的玻璃展柜。可由基一楼沿二层连廊向南进入。",
    "南排东侧。走楼上连廊可到西边的标本陈列室。",
    "礼堂内两侧各有一段楼梯。登上二层，沿木栏走到看台中间。楼下无法完成这封信。",
    "从标本陈列室或医务站上二层，走到南面横跨两楼的玻璃廊中央。任务要在楼上完成。",
]


def read(path):
    return json.loads(path.read_bytes())


def write(path, data):
    path.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf8")


def install(res):
    res = Path(res)
    plan = read(res / "jiulong.json")
    rooms = plan["rooms"]
    if len(rooms) < 71 or "大礼堂" not in rooms[60]["name"] or "连廊" not in rooms[70]["name"]:
        raise ValueError("先装入三校区房间")
    path = res / "quests.json"
    ids = [f"triad{i:02d}" for i in range(1, len(CHAPTERS) + 1)]
    quests = [q for q in read(path) if q["id"] not in ids]
    locked = {a["source"] for a in read(res / "container_sites.json")["sites"] if a["lockedRoom"]}
    prev = ""
    for key, (title, speaker, faction, goal, target, amount, reward, text) in zip(ids, CHAPTERS, strict=True):
        if goal == "trace":
            matches = [i for i, a in enumerate(plan["loot"]) if
                       (a["x"], a["z"]) == target and a["y"] == 65 and f"loot:{i}" not in locked]
            if len(matches) != 1:
                raise ValueError(f"{title} 找不到唯一可搜查点 {target}")
            target = matches[0]
        q = dict(id=key, title=title, text=text, speaker=speaker, category=5,
                 faction=faction, prev=prev, goal=goal, target=target, amount=amount, reward=reward)
        if key == ids[-1]:
            q.update(choice=["落款写今天", "再借给明天"], other=4,
                     reply=["归还章落下，礼堂的掌声终于赶上了琴声。", "你翻开扉页，明天的你已经写下了谢谢。"])
        quests.append(q)
        prev = key
    write(path, quests)

    folder = res / "data/seuraid/modonomicon/books/guide/entries/map"
    template = read(folder / "page00.json")
    for n, (room, hint) in enumerate(zip(rooms[60:71], HINTS, strict=True), 47):
        dest = folder / f"page{n}.json"
        if dest.exists() and read(dest)["name"] != room["name"]:
            raise ValueError(f"地图手册编号 {n} 已占用")
        title = room["name"]
        pos = "位置  X {x}   Z {z}   /   Y {y}".format(**room)
        page = dict(template["pages"][0], id=f"seuraid:map/text{n}", title=title,
                    text=pos + "\n\n" + hint)
        write(dest, dict(template, id=f"seuraid:map/page{n}", x=n % 6, y=n // 6,
                         sort_number=n, name=title, description=pos, pages=[page]))
    memory = res / "data/seuraid/advancement/memory"
    badge = read(memory / "a11.json")
    badge["parent"] = "seuraid:memory/a00"
    badge["display"].update(title="终于同一天", icon={"id": "minecraft:written_book"},
                            description="完成《还书日期是明天》十二封来信，在候车厅给沈苇回信。")
    write(memory / "overdue.json", badge)
    return ids
