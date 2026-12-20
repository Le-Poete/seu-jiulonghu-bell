"""Generate the 2.1.1 laptop assets and append its catalog entries. Requires Pillow.

Run from any directory with python tools/loot/laptop_art.py. Legacy entries
are preserved byte for byte, including the CSV's original BOM and newlines.
"""
import csv
import io
import json
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / 'res'
ASSETS = RES / 'assets' / 'seuraid'
GUIDE = ROOT / 'docs' / '物资图鉴.csv'
PAGES = (
    # ID, name, tier, value, width, height, story
    # For API cards, price is the legacy 2.1 reference. CampusLab values each roll.
    (280, '大模型 API 试用额度', 1, 65, 1, 1, '1万至不足900万 Token。为了省额度，师兄删掉了“你好”。'),
    (281, '大模型 API 标准额度', 2, 195, 1, 1, '900万至不足2000万 Token。合上电脑前，有人把余额留给了组员。'),
    (282, '大模型 API 科研额度', 3, 520, 1, 1, '2000万至不足4500万 Token。经费报销单上写着“再试最后一次”。'),
    (283, '大模型 API 集群额度', 4, 1300, 1, 1, '4500万至1亿 Token。凌晨两点，机房里整排风扇同时转了起来。'),
    (284, 'Steam《梅园末班车》', 1, 82, 1, 1, '驾驶模拟。全寝室还差一个成就，准点到站。'),
    (285, 'Steam《九曲观星台》', 2, 235, 1, 1, '双人解谜。一个人读星图，另一个人捞湖里的倒影。'),
    (286, 'Steam《百团夜航》', 3, 560, 1, 1, '像素冒险。片尾滚了三分钟，全是社团同学的名字。'),
    (287, 'CATIA 工程程序', 4, 2470, 1, 2, '最近打开的装配体叫“校车_能转弯了_终版7”。'),
    (288, '有限元分析程序', 3, 950, 1, 2, '屏幕上最红的地方，是宿舍上铺挂书包的那根栏杆。'),
    (289, '电路仿真程序', 3, 760, 1, 2, '仿真通过。实物还在等东门快递。'),
    (290, '校园 GPU 加速卡', 4, 3620, 2, 2, '散热片上夹着便签，答辩前请勿拔卡。'),
    (291, '千禧年纪念藏品·七星奖章', 5, 0, 1, 2, '第七颗星亮起时，研讨室里只剩一把空椅子和半条大列巴。'),
)
LEGACY_TOKENS = {280: 4_000_000, 281: 12_000_000, 282: 32_000_000, 283: 80_000_000}


def encoded(value):
    return json.dumps(value, ensure_ascii=False, separators=(',', ':')).encode('utf-8')


def guide_fields(num):
    """Source, alternate source and note columns shared with sim20."""
    if num in LEGACY_TOKENS:
        note = (f'额外掉落，不可放入安全箱。表价对应旧卡 {LEGACY_TOKENS[num] // 10_000}万 Token。'
                '新卡额度随机，每400万 Token 折65币，按实际额度四舍五入，最低1币。')
    elif num == 290:
        note = '额外掉落，用于升级科研工作站'
    elif num == 291:
        return '候车厅', '', '完成千禧年七题后自动寄达，不可出售'
    elif 284 <= num <= 286:
        return '宿舍笔记本', '教学笔记本', '宿舍更常见'
    elif 287 <= num <= 289:
        return '教学笔记本', '宿舍笔记本', '教学区更常见'
    else:
        raise ValueError(num)
    return '教学笔记本', '宿舍笔记本', note


def catalog():
    src = RES / 'prizes.json'
    raw = src.read_bytes()
    old = json.loads(raw)
    assert [r['id'] for r in old] == list(range(len(old)))
    assert [row[0] for row in PAGES] == list(range(280, 292))
    style = {p['t']: (p['tier'], p['color']) for p in old[:280]}
    rows, labels = [], []
    for num, name, t, price, w, h, story in PAGES:
        group = '纪念收藏' if num == 291 else '数码电子'
        tier, color = style[t]
        rows.append(dict(id=num, name=name, story=story, t=t, price=price,
                         base='prismarine_shard', color=color, tier=tier,
                         group=group, food=0, width=w, height=h))
        labels.append([num, name, group, tier, f'{w}×{h}', w*h, price, price/(w*h),
                       '', '', *guide_fields(num), story])

    # Refuse to overwrite another author's data on an ID collision.
    if len(old) == 280:
        end = raw.rindex(b']')
        raw = raw[:end] + b',' + encoded(rows)[1:-1] + raw[end:]
    elif old[280:292] != rows:
        raise ValueError('Unexpected prize IDs 280–291')
    assert json.loads(raw)[280:292] == rows

    guide = GUIDE.read_bytes()
    text = io.StringIO(newline='')
    csv.writer(text).writerows(labels)
    suffix = text.getvalue().encode('utf-8')
    records = list(csv.reader(io.StringIO(guide.decode('utf-8-sig'))))
    if len(records) == 281 and records[-1][0] == '279':
        assert guide.endswith(b'\n')
        guide += suffix
    elif records[281:293] != list(csv.reader(io.StringIO(text.getvalue()))):
        raise ValueError('Unexpected guide entries 280–291')
    return {src: raw, GUIDE: guide}


# Original pixel artwork, shared navy outlines, enamel and warm metal accents.
INK, SHADOW, STEEL, SKY = '#101c36', '#243a5b', '#52759a', '#9fc9e0'
WHITE, CREAM, GOLD, BRONZE = '#f6ffff', '#ffedb4', '#ffbd49', '#bc6935'
JADE, CYAN, BLUE, PINK = '#63ebba', '#81faff', '#348fdc', '#ff7978'


def api_card(d, rank):
    accent, edge, body = [
        (JADE, '#228788', '#185563'),
        (CYAN, '#3291df', '#254377'),
        ('#efb6ff', '#aa6ce5', '#52318b'),
        (CREAM, '#ec953a', '#9a4928'),
    ][rank]
    d.polygon([(2, 2), (10, 2), (14, 6), (14, 13), (13, 14), (2, 14),
               (1, 13), (1, 3)], fill=INK)
    d.polygon([(2, 3), (10, 3), (13, 6), (13, 12), (2, 12)], fill=body)
    d.line([(2, 11), (2, 3), (10, 3), (13, 6)], fill=accent)
    d.line([(3, 4), (9, 4), (12, 7)], fill=edge)
    d.rectangle((3, 10, 12, 13), fill=INK)
    for x in range(4, 13, 2):
        d.line([(x, 11), (x, 13)], fill=BRONZE)
        d.line([(x, 11), (x, 12)], fill=GOLD)
    # Luminous pips double as rank cues for colour-blind players.
    for j in range(rank + 1):
        x = 7 - rank + 2*j
        d.line([(x, 7), (x, 9)], fill=accent)
        d.point((x, 6), fill=WHITE)
    if rank == 3:
        sparkle(d, 13, 3)


def sparkle(d, x, y):
    d.line([(x-1, y), (x+1, y)], fill=GOLD)
    d.line([(x, y-1), (x, y+1)], fill=WHITE)


def game_case(d, game):
    d.rectangle((2, 1, 13, 14), fill=INK)
    d.line([(3, 2), (3, 13)], fill=STEEL)
    d.point((3, 2), fill=SKY)
    d.rectangle((5, 2, 12, 11), fill=['#e96c52', '#413782', '#244e93'][game])
    d.line([(5, 13), (8, 13)], fill=[GOLD, '#b0a4ff', CYAN][game])
    d.point((12, 13), fill=WHITE)
    if game == 0:  # A bus beneath a sunset.
        d.rectangle((5, 4, 12, 9), fill=GOLD)
        d.rectangle((8, 3, 10, 5), fill=CREAM)
        d.rectangle((5, 7, 12, 11), fill=SHADOW)
        d.rectangle((6, 5, 11, 10), fill=INK)
        d.rectangle((7, 5, 10, 5), fill=WHITE)
        d.rectangle((7, 6, 10, 7), fill='#46aece')
        d.rectangle((6, 8, 11, 9), fill=PINK)
        for x in (6, 11):
            d.point((x, 9), fill=CREAM)
    elif game == 1:  # The lake's reflection completes the constellation.
        d.rectangle((5, 8, 12, 11), fill='#2764ad')
        d.line([(5, 6), (7, 4), (10, 6), (12, 3)], fill='#8792fc')
        d.point([(5, 6), (7, 4), (10, 6), (12, 3)], fill=WHITE)
        d.line([(5, 8), (8, 8)], fill=CYAN)
        d.line([(8, 10), (11, 10)], fill=SKY)
        sparkle(d, 10, 5)
    else:  # A sail at night, with lanterns crossing the water.
        d.polygon([(6, 8), (9, 4), (9, 8)], fill=CREAM)
        d.polygon([(10, 5), (12, 8), (10, 8)], fill=PINK)
        d.line([(5, 9), (12, 9)], fill=INK)
        d.line([(7, 10), (10, 10)], fill=BRONZE)
        d.line([(6, 11), (9, 11)], fill=CYAN)
        d.point([(6, 4), (8, 3), (12, 5)], fill=GOLD)
    d.point((3, 12), fill=WHITE)


def software(d, kit):
    # Folded blueprint, visualised as an assembly, stress map or trace.
    d.polygon([(2, 1), (10, 1), (14, 5), (14, 14), (2, 14)], fill=INK)
    d.polygon([(3, 2), (10, 2), (13, 5), (13, 13), (3, 13)],
              fill=['#2265ab', '#306184', '#186169'][kit])
    d.line([(3, 3), (3, 2), (9, 2)], fill=SKY)
    d.line([(10, 2), (10, 5), (13, 5)], fill=INK)
    d.polygon([(11, 3), (11, 4), (12, 4)], fill=WHITE)
    if kit == 0:
        d.polygon([(4, 7), (8, 5), (12, 7), (12, 10), (8, 12), (4, 10)],
                  fill=BRONZE, outline=CREAM)
        d.polygon([(4, 7), (8, 5), (12, 7), (8, 9)], fill=GOLD, outline=CREAM)
        d.line([(8, 9), (8, 12)], fill=WHITE)
        d.line([(7, 7), (9, 7)], fill=INK)
    elif kit == 1:
        d.polygon([(4, 6), (8, 6), (12, 8), (12, 11), (8, 9), (4, 10)],
                  fill=JADE, outline=CYAN)
        for i, color in enumerate((BLUE, CYAN, JADE, GOLD, PINK)):
            x, y = 4 + 2*i, [6, 6, 6, 7, 8][i]
            d.line([(x, y), (x, y+3)], fill=color)
            d.point((x, y), fill=WHITE)
    else:
        d.line([(4, 9), (6, 9), (6, 6), (8, 6), (8, 11), (10, 11),
                (10, 8), (12, 8)], fill=JADE)
        d.point([(4, 9), (12, 8)], fill=CREAM)
    d.line([(4, 13), (7, 13)], fill=WHITE)
    d.point([(10, 13), (12, 13)], fill=GOLD)


def gpu(d):
    d.rectangle((0, 3, 2, 12), fill=INK)
    d.line([(1, 4), (1, 11)], fill=SKY)
    d.rectangle((2, 3, 15, 11), fill=INK)
    d.rectangle((3, 4, 14, 10), fill=STEEL)
    d.line([(4, 4), (13, 4)], fill=SKY)
    d.line([(4, 10), (13, 10)], fill=SHADOW)
    d.rectangle((4, 12, 12, 13), fill=INK)
    for x in (5, 6, 7, 8, 10, 11):
        d.point((x, 12), fill=GOLD)
    for x in (6, 12):
        d.ellipse((x-3, 4, x+2, 10), fill=INK)
        for u, v in ((-1, 0), (0, 1), (1, 0), (0, -1)):
            d.line([(x+u, 7+v), (x+2*u-v, 7+2*v+u)], fill=STEEL)
        d.point((x, 7), fill=CYAN)
    d.line([(3, 3), (6, 3)], fill=JADE)


def medal(d):
    d.polygon([(3, 0), (12, 0), (12, 4), (8, 8), (7, 8), (3, 4)], fill=INK)
    d.polygon([(4, 1), (11, 1), (11, 4), (8, 7), (7, 7), (4, 4)], fill='#bb384b')
    d.line([(5, 1), (5, 3), (7, 5)], fill=GOLD)
    d.line([(10, 1), (10, 3), (8, 5)], fill=GOLD)
    d.ellipse((2, 4, 13, 15), fill=BRONZE, outline=INK)
    d.ellipse((3, 5, 12, 13), fill=GOLD)
    d.ellipse((4, 6, 11, 12), fill='#17396b', outline=CREAM)
    d.line([(7, 8), (8, 8), (7, 10)], fill=WHITE)
    d.point([(7, 6), (9, 7), (10, 9), (9, 11), (6, 11), (5, 9), (6, 7)], fill=GOLD)
    sparkle(d, 12, 5)


def icon(num):
    im = Image.new('RGBA', (16, 16))
    d = ImageDraw.Draw(im)
    if num in LEGACY_TOKENS:
        api_card(d, num - 280)
    elif num <= 286:
        game_case(d, num - 284)
    elif num <= 289:
        software(d, num - 287)
    elif num == 290:
        gpu(d)
    else:
        medal(d)
    return im


def campus(d):
    # Tiny lakeside campus at dusk. Keep the library spire and bridge
    # legible from a distance, with a terminal prompt in the lower corner.
    for y, color in ((3, '#145caa'), (9, '#2e90d1'), (14, '#5cd6ed'),
                     (17, '#f6d784'), (21, '#2481b3'), (24, '#11578f')):
        d.rectangle((66, y, 117, 31), fill=color)
    d.ellipse((102, 8, 111, 17), fill=CREAM)
    d.line([(69, 11), (77, 11)], fill=CYAN)
    d.line([(74, 10), (79, 10)], fill=WHITE)
    d.line([(94, 6), (102, 6)], fill=CYAN)
    d.polygon([(66, 17), (72, 14), (76, 18), (85, 15), (100, 17),
               (105, 19), (117, 14), (117, 21), (66, 21)], fill='#327996')
    d.rectangle((66, 19, 117, 21), fill=SHADOW)
    d.rectangle((73, 15, 97, 20), fill=CREAM)
    d.rectangle((78, 12, 92, 20), fill=WHITE)
    d.rectangle((83, 9, 87, 20), fill=GOLD)
    d.line([(85, 6), (85, 9)], fill=WHITE)
    for x in range(74, 97, 2):
        d.line([(x, 14 if 78 < x < 92 else 16), (x, 19)], fill=SHADOW)
    d.line([(72, 15), (77, 15)], fill=GOLD)
    d.line([(93, 15), (98, 15)], fill=GOLD)
    d.line([(81, 12), (85, 10), (89, 12)], fill=INK)
    d.line([(100, 20), (104, 18), (109, 18), (113, 20)], fill=GOLD)
    for x in range(103, 111, 3):
        d.line([(x, 19), (x, 22)], fill=CREAM)
    for x, y, n in ((84, 23, 9), (79, 25, 10), (97, 23, 5), (109, 25, 4),
                     (105, 24, 5), (68, 22, 5), (91, 26, 7)):
        d.line([(x, y), (x+n, y)], fill=GOLD if x > 100 else SKY)
    d.rectangle((66, 27, 117, 31), fill=INK)
    d.line([(69, 28), (70, 29), (69, 30)], fill=CYAN)
    d.line([(72, 30), (74, 30)], fill=WHITE)
    d.line([(112, 29), (115, 29)], fill=JADE)
    d.point([(69, 5), (73, 7), (88, 4), (109, 6), (115, 10)], fill=CREAM)


def laptop_model(texture):
    parts = []
    ink, navy, steel, gold, indicator = [(8*i, 88, 8*i+8, 96) for i in range(5)]

    def box(low, high, default, tilt=False, **sides):
        faces = {}
        for side in ('north', 'east', 'south', 'west', 'up', 'down'):
            uv = sides.get(side, default)
            assert all(0 <= i <= 128 for i in uv)
            faces[side] = dict(texture='#case', uv=[i/8 for i in uv])
        obj = {'from': low, 'to': high, 'faces': faces}
        if tilt:
            # Top edge tilts away from a player standing north of the desk.
            obj['rotation'] = dict(origin=[8, 1, 11.5], axis='x', angle=22.5)
        parts.append(obj)

    box([1, 0, 3], [15, 1, 13], navy, up=(0, 0, 56, 40),
        down=(64, 80, 120, 120), north=(0, 44, 56, 48),
        east=(0, 60, 40, 64), west=(0, 68, 40, 72), south=(0, 52, 56, 56))
    for x in (1.75, 12.25):
        box([x, 1, 10.75], [x+2, 1.6, 12.25], navy, up=steel, north=ink)
    box([1, 1, 11], [15, 10, 12], (0, 76, 56, 80), tilt=True,
        north=(64, 0, 120, 36), south=(64, 40, 120, 76), up=steel, down=ink,
        east=navy, west=navy)
    # Raised display latch and visible activity indicator on the leading edge.
    box([7, 9.9, 10.86], [9, 10.15, 11.4], navy, tilt=True, up=gold)
    box([2.25, .35, 2.93], [3, .6, 3], indicator)

    return dict(parent='minecraft:block/block', ambientocclusion=False,
                textures={'case': texture, 'particle': texture}, elements=parts)


def png(im):
    data = io.BytesIO()
    im.save(data, 'PNG')
    return data.getvalue()


def assets():
    files = catalog()

    def put(path, value):
        files[ASSETS / path] = value if isinstance(value, bytes) else encoded(value)

    for num, *_ in PAGES:
        key = f'p{num}'
        model = 'seuraid:item/' + key
        put(f'items/{key}.json', dict(model=dict(type='minecraft:model', model=model)))
        put(f'models/item/{key}.json', dict(parent='minecraft:item/generated', textures={'layer0': model}))
        put(f'textures/item/{key}.png', png(icon(num)))

    variants = {}
    for lit, name in ((True, 'laptop'), (False, 'laptop_sleep')):
        key = 'seuraid:block/' + name
        put(f'textures/block/{name}.png', png(laptop_texture(lit)))
        put(f'models/block/{name}.json', laptop_model(key))
        for i, direction in enumerate(('north', 'east', 'south', 'west')):
            variants[f'facing={direction},lit={str(lit).lower()}'] = dict(model=key, y=90*i)
    put('blockstates/laptop.json', dict(variants=variants))
    put('items/laptop.json', dict(model=dict(type='minecraft:model', model='seuraid:block/laptop')))
    for locale, name in (('zh_cn', '笔记本电脑'), ('en_us', 'Laptop')):
        path = ASSETS / 'lang' / (locale + '.json')
        raw = path.read_bytes()
        key = 'block.seuraid.laptop'
        if key not in json.loads(raw):
            end = raw.rindex(b'}')
            raw = raw[:end] + b',' + encoded({key: name})[1:-1] + raw[end:]
        assert key in json.loads(raw)
        files[path] = raw
    return files


def main():
    output = assets()
    changed = 0
    for path, data in output.items():
        assert path == GUIDE or path.resolve().is_relative_to(RES.resolve())
        if not path.exists() or path.read_bytes() != data:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(data)
            changed += 1
    print(f'Laptop assets checked: {len(output)}, changed: {changed}')


def laptop_texture(lit):
    # Four pixels per model unit. All UV islands share the same orientation.
    im = Image.new('RGB', (128, 128), INK)
    d = ImageDraw.Draw(im)
    # Keyboard deck. Towards the player is the TOP of this UV island.
    d.rectangle((0, 0, 55, 39), fill='#557396', outline=SHADOW)
    d.rectangle((1, 1, 54, 38), fill='#adc4d2', outline=SKY)
    d.line([(1, 2), (54, 2)], fill=WHITE)
    d.rectangle((18, 3, 37, 12), fill='#708eae', outline=STEEL)
    d.rectangle((19, 4, 36, 11), fill='#9cb5ca')
    d.line([(19, 4), (36, 4)], fill=SKY)
    d.line([(28, 4), (28, 5)], fill=STEEL)
    for y in (5, 7, 9):
        d.line([(6, y), (12, y)], fill=STEEL)
    # Lab asset sticker and a student's small yellow star.
    d.rectangle((42, 4, 50, 10), fill=WHITE, outline=STEEL)
    d.rectangle((43, 5, 49, 6), fill=BLUE)
    d.point([(x, 8) for x in (43, 44, 46, 47, 49)], fill=INK)
    sparkle(d, 40, 10)
    d.rectangle((3, 14, 52, 35), fill=SHADOW)
    for row in range(5):
        y = 15 + 4*row
        for col in range(12):
            x = 4 + 4*col
            if row == 0 and 3 <= col < 9:
                continue
            color = INK
            if (col, row) in ((1, 2), (2, 2), (3, 2), (2, 3)):
                color = '#2466a6'
            if (col, row) in ((11, 2), (0, 4)):
                color = '#a55e28'
            d.rectangle((x, y, x+2, y+2), fill=color)
            d.point((x+1, y+1), fill=GOLD if color == '#a55e28' else SKY)
        if row == 0:
            d.rectangle((16, y, 38, y+2), fill=INK)
            d.line([(19, y), (35, y)], fill=STEEL)
    d.line([(5, 36), (50, 36)], fill=STEEL)
    d.line([(26, 37), (29, 37)], fill=JADE if lit else SHADOW)
    # Front bezel and active/sleeping screen.
    d.rectangle((64, 0, 119, 35), fill=INK, outline=SHADOW)
    d.line([(65, 0), (118, 0)], fill=STEEL)
    d.point((91, 1), fill=SKY)
    d.line([(89, 33), (94, 33)], fill=GOLD)
    d.point((116, 33), fill=JADE if lit else BRONZE)
    if lit:
        campus(d)
    else:
        d.rectangle((66, 3, 117, 31), fill='#131e31')
        d.polygon([(67, 3), (87, 3), (66, 24), (66, 4)], fill='#1b2a42')
        d.line([(92, 3), (66, 29)], fill='#1b2a42')
        d.line([(89, 17), (91, 19), (95, 15)], fill='#506683')
    # Brushed lid. A stylised blue and gold campus gate on a shield.
    d.rectangle((64, 40, 119, 75), fill='#355478', outline=INK)
    d.line([(65, 41), (118, 41)], fill=SKY)
    d.line([(65, 42), (118, 42)], fill=STEEL)
    for y in range(45, 73, 3):
        d.line([(66, y), (117, y)], fill='#39597f')
    d.polygon([(85, 50), (98, 50), (98, 59), (92, 64), (91, 64), (85, 59)],
              fill=SHADOW, outline=GOLD)
    d.polygon([(87, 55), (91, 52), (92, 52), (96, 55)], fill=CREAM)
    for x in (88, 90, 93, 95):
        d.line([(x, 56), (x, 58)], fill=GOLD)
    d.line([(87, 59), (96, 59)], fill=CREAM)
    d.line([(90, 61), (93, 61)], fill=CYAN)
    d.rectangle((108, 67, 115, 71), fill=WHITE)
    d.line([(109, 70), (114, 70)], fill=BLUE)
    # Deck and lid edge strips, ports, vents, hinge colours, underside.
    for y in (44, 52, 60, 68, 76):
        d.rectangle((0, y, 55, y+3), fill=SHADOW)
        d.line([(0, y), (55, y)], fill=SKY if y != 76 else STEEL)
        d.line([(0, y+3), (55, y+3)], fill=INK)
    d.line([(23, 45), (32, 45)], fill=STEEL)
    d.line([(5, 46), (7, 46)], fill=JADE if lit else BRONZE)
    for y in (53, 61, 69):
        for x in range(11, 30, 2):
            d.line([(x, y), (x, y+1)], fill=INK)
        d.rectangle((3, y, 7, y+1), fill=INK)
        d.line([(4, y+1), (6, y+1)], fill=BLUE)
        d.point((35, y+1), fill=GOLD)
    d.rectangle((64, 80, 119, 119), fill='#334760', outline=SHADOW)
    for x in (67, 106):
        for y in (83, 114):
            d.rectangle((x, y, x+10, y+2), fill=INK)
    for x in range(78, 106, 2):
        d.line([(x, 101), (x, 109)], fill=INK)
    for x, shade in enumerate((INK, SHADOW, STEEL, GOLD, JADE if lit else BRONZE)):
        d.rectangle((x*8, 88, x*8+7, 95), fill=shade)
    return im


if __name__ == '__main__':
    main()
