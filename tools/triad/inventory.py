"""Offline building inventory of the Jiulonghu folded campus, in world X/Z.

python inventory.py VOLUME RES OUT [--built] [--modules MODULE_DIR]
VOLUME holds blocks.npy (z,x,y from -704,-512,48) and its states.json list.
RES holds jiulong.json.  No Minecraft instance or world files are changed.
"""
import argparse
import csv
import json
from collections import Counter, defaultdict
from pathlib import Path
import numpy as np
from scipy import ndimage as nd

X0, Z0, GROUND = -704, -512, 16  # array index 16 = world y64
BOXES = {
    'S': (254, 443, 418, 546),
    'D': (-688, -12, -507, 47),
}
BEFORE = {'S': '梅园南', 'D': '橘园北'}
AFTER = {'S': '四牌楼', 'D': '丁家桥'}
POINTS = ('rooms', 'stops', 'ends', 'boss', 'roads', 'loot', 'loose', 'enemies')
LABELS = ('任务房', '校车站', '出入口', '首领', '拓印', '搜刮点', '露天物资', '敌人点')
DORM_AREAS = (
    ('橘园北', -700, -20, -504, 116),
    ('橘园南', -677, 230, -520, 353),
    ('梅园南', 246, 440, 570, 550),
    ('梅园', 422, 362, 576, 426),
    ('桃园', 512, -455, 838, -210),
    ('桃园', 646, -210, 833, -110),
    ('兰园', 130, -500, 313, -390),
)
# Assumed neighbourhoods for unnamed structures. Do not assign formal building
# names based on proximity. Names from the scenario file are kept separately.
AREAS = (
    ('橘园周边', -676, 116, -520, 231),
    ('桃园周边', 395, -411, 600, -208),
    ('焦廷标馆周边', 462, -208, 638, -48),
    ('南工南路', -159, 470, -78, 504),
    ('图书馆周边', -120, -160, 120, -141),
    ('北门', 30, -460, 108, -399),
    ('东门', 775, 67, 830, 186),
    ('南门', -111, 504, 109, 570),
    ('钟山书院周边', -508, -260, -302, -20),
    ('纪忠楼周边', -495, -16, -276, 160),
    ('九曲桥周边', -284, -110, -140, 127),
    ('图书馆周边', -140, -140, 136, 110),
    ('大草坪', -260, 173, 203, 322),
    ('体育馆周边', 492, -98, 776, 209),
    ('教学区', 164, -200, 463, 155),
    ('东门周边', 588, 216, 795, 303),
    ('梅园周边', 261, 211, 585, 452),
    ('工科楼群周边', -396, 262, 168, 458),
    ('东北片区', 281, -500, 875, -201),
    ('北区', -395, -500, 281, -225),
    ('西南片区', -676, 159, -301, 500),
)
TAGS = ('置换', '代表', '保留', '保护', '新建', '跨界')


def zone(x, z, areas, default='中区'):
    return next((name for name, a, b, c, d in areas if a <= x <= c and b <= z <= d), default)


def write_csv(path, headings, records):
    # For opening directly in Excel on Chinese Windows installations.
    with path.open('w', encoding='utf-8-sig', newline='') as f:
        w = csv.writer(f)
        w.writerow(headings)
        w.writerows(records)


def components(mask, minimum):
    # 8-neighbouring columns also cover diagonal real building footprints.
    ids, _ = nd.label(mask, np.ones((3, 3), bool))
    counts = np.bincount(ids.ravel())
    ids[counts[ids] < minimum] = 0
    return ids


def masks(v, names):
    # Structural projection ignoring foliage, pavement, plants and trees.
    structural = np.array([n not in {'air', 'cave_air', 'void_air', 'water', 'grass_block',
                                     'dirt', 'grass', 'moss_block', 'lily_pad'}
                           and not n.endswith(('_leaves', '_log', '_flower')) for n in names])
    heights = np.zeros(v.shape[:2], dtype=np.int16)
    for z in range(0, len(v), 48):
        above = structural[v[z:z+48, :, GROUND+1:]]
        heights[z:z+48] = np.where(above.any(2), above.shape[2]-above[:, :, ::-1].argmax(2), 0)
    top = np.take_along_axis(v, heights[:, :, None]+GROUND, axis=2)[:, :, 0]
    sites = np.zeros(heights.shape, np.uint8)
    for k, (a, b, c, d) in enumerate(BOXES.values(), 1):
        sites[b-Z0:d-Z0+1, a-X0:c-X0+1] = k
    sites[40-Z0:48-Z0, -688-X0:-682-X0] = 0   # street corner
    return heights, top, sites


def signature(mask, roof, height):
    """Normalised contour, dimensions, area, height and material distribution."""
    h, w = mask.shape
    shape = tuple(np.linspace(0, dim-1, 20).round().astype(int) for dim in mask.shape)
    small = mask[np.ix_(*shape)]
    if h > w:
        small = small.T
    sizes = np.array([max(w, h), min(w, h), mask.sum(), height], dtype=float)
    return small, sizes, roof


def similarity(a, b):
    ma, sa, ca = a
    mb, sb, cb = b
    shape = max(np.logical_and(ma, m).sum() / max(np.logical_or(ma, m).sum(), 1)
                for m in (mb, mb[::-1], mb[:, ::-1], mb[::-1, ::-1]))
    size = (np.minimum(sa, sb) / np.maximum(sa, sb)).mean()
    return round(float(100*(.38*shape + .37*size + .25*np.minimum(ca, cb).sum())), 1)


def get_records(ids, heights, top, names, sites, built, parent=None, parent_ids=None):
    groups, samples = {}, {}
    for i, slices in enumerate(nd.find_objects(ids), 1):
        if not slices:
            continue
        sz, sx = slices
        mask = ids[slices] == i
        ys, xs = np.nonzero(mask)
        x1, z1 = sx.start+X0, sz.start+Z0
        x2, z2 = sx.stop+X0-1, sz.stop+Z0-1
        x, z = int(round(xs.mean()))+x1, int(round(ys.mean()))+z1
        nearest = np.argmin((xs+x1-x)**2 + (ys+z1-z)**2)
        h = int(heights[slices][mask].max())
        tops = np.bincount(top[slices][mask], minlength=len(names))
        material = names[tops.argmax()]
        hits = set(sites[slices][mask].tolist())
        sectors = [key for j, key in enumerate(BOXES, 1) if j in hits]
        sector = sectors[0] if len(hits) == 1 and sectors else ('!' if sectors else '')
        dorm = zone(x, z, DORM_AREAS, '')
        district = (AFTER if built else BEFORE).get(sector, dorm or zone(x, z, AREAS))
        status = ('跨界' if sector == '!' else ('新建' if built else '置换') if sector else '保留')
        ref = parent[int(parent_ids[sz.start+ys[0], sx.start+xs[0]])]['id'] if parent else ''
        row = dict(group=ref, sector=sector, district=district, status=status,
                   bounds=[x1, z1, x2, z2], x=int(xs[nearest])+x1, z=int(ys[nearest])+z1,
                   width=x2-x1+1, depth=z2-z1+1, height=h, area=int(mask.sum()),
                   material=material, type='', links=[], mate='', score=None)
        if parent:
            if dorm and not (built and sector) and h >= 43:
                dark = sum(tops[j] for j, m in enumerate(names) if 'deepslate' in m or 'blackstone' in m)
                style = '深瓦' if dark > row['area']*.45 else '浅顶'
                thickness = row['area']/max(row['width'], row['depth'])
                shape = '窄条' if thickness < 9 else ('中条' if thickness < 15 else '宽体')
                row['type'] = ('高层' if h >= 70 else style) + shape
            else:
                row['type'] = '其他上部单元'
        groups[i] = row
        samples[i] = signature(mask, tops/tops.sum(), h)
    # Number unaffected buildings first so local replacements do not change IDs.
    counts = Counter()
    for r in groups.values():
        prefix = ('U' if parent else '') + (r['sector'].replace('!', 'X') or 'B')
        counts[prefix] += 1
        r['id'] = prefix + str(counts[prefix]).zfill(3)
    return groups, samples


def profile(data, labels, plan, sectors):
    position_counts = defaultdict(Counter)
    impact = {key: dict.fromkeys(POINTS, 0) for key in BOXES}
    for k in POINTS:
        for p in plan.get(k, ()):
            x, z = p['x']-X0, p['z']-Z0
            if p.get('y', 65) <= 64 or not (0 <= z < len(labels) and 0 <= x < labels.shape[1]):
                continue
            i = labels[z, x]
            if i:
                position_counts[i][k] += 1
                if k in POINTS[:5] and p['name']:
                    data[i]['links'].append(p['name'])
            site = sectors[z, x]
            if site:
                impact[tuple(BOXES)[site-1]][k] += 1
    for i, r in data.items():
        r.update({k: position_counts[i][k] for k in POINTS})
        r['links'] = list(dict.fromkeys(r['links']))
        if r['links'] and r['status'] == '保留':
            r['status'] = '保护'
        x, z = r['x'], r['z']
        if r['stops'] and r['area'] < 120:
            r['type'] = '校车亭'
        elif r['rooms'] and r['area'] == 221 and r['height'] <= 7:
            r['type'] = '独立任务房'
        elif r['district'] == '大草坪':
            r['type'] = '停摆钟' if r['height'] > 30 else '草坪舞台'
        elif r['district'] in ['北门', '东门', '南门'] or (r['area'] < 450 and r['district'] == '九曲桥周边'):
            r['type'] = '门楼或桥体'
        elif r['status'] == '新建':
            r['type'] = '新校区建筑体'
        elif zone(x, z, DORM_AREAS, '') and r['height'] >= 43:
            r['type'] = '宿舍区楼体'
        else:
            r['type'] = '建筑体' if r['area'] >= 450 else '附属构筑物'
    return impact


def match_buildings(data, samples):
    # Never use a candidate as another candidate's retained example.
    by_kind = defaultdict(list)
    for i, r in data.items():
        if r['status'] in {'保留', '保护'}:
            by_kind[r['type']].append(i)
    for i, r in data.items():
        pairs = ((similarity(samples[i], samples[j]), j)
                 for j in by_kind[r['type']] if j != i)
        score, j = max(pairs, default=(0, 0))
        if score >= 85 or r['status'] == '置换':
            r['mate'], r['score'] = (data[j]['id'], score) if j else ('', None)


def find_examples(groups, units):
    # Keep a designated example for each dorm roof type + width class.
    # Prefer facilities serving existing quests, then the median sized plan.
    parents = {r['id']: r for r in groups.values()}
    sets = defaultdict(list)
    for r in units.values():
        group = parents[r['group']]
        group.setdefault('units', []).append(r['id'])
        if r['type'] != '其他上部单元' and group['status'] in ('保留', '保护'):
            sets[r['type']].append(r)
    for typ, rs in sets.items():
        median = np.median([r['area'] for r in rs])
        def priority(r):
            g = parents[r['group']]
            return g['rooms'], g['loot'] + g['loose'], -abs(r['area']-median)
        example = max(rs, key=priority)
        example['status'] = '代表'
        base = parents[example['group']]
        base['status'] = '代表'
        base.setdefault('types', []).append(typ)
    return {typ: next(r['id'] for r in rs if r['status'] == '代表') for typ, rs in sets.items()}



def relate(folder, groups, units, labels, high, plan):
    matrix = np.load(folder/'分区.npy')
    index = json.loads((folder/'分区索引.json').read_bytes())
    if matrix.shape != labels.shape or index['origin'] != [X0, 64, Z0] or index.get('shared') != 0:
        raise ValueError('Module grid and world coordinates do not match')
    if np.unique(matrix).tolist() != [0] + [g['id'] for g in index['groups']]:
        raise ValueError('Module ID list mismatch')
    links = defaultdict(list)
    for point in plan['rooms']:
        col, row = point['x']-X0, point['z']-Z0
        if 0 <= col < matrix.shape[1] and 0 <= row < matrix.shape[0]:
            module = matrix[row, col]
            links[module].append(point['name'])
            if not module and labels[row, col]:
                groups[labels[row, col]].setdefault('publicRooms', []).append(point['name'])
    members = defaultdict(list)
    for parent, mask in ((groups, labels), (units, high)):
        for i, slices in enumerate(nd.find_objects(mask), 1):
            if not slices:
                continue
            record = parent[i]
            regions = matrix[slices][mask[slices] == i]
            ids, sizes = np.unique(regions, return_counts=True)
            record['shared'] = int((regions == 0).sum())
            record['modules'] = {f'M{j:03d}': int(n) for j, n in zip(ids, sizes) if j}
            if parent is groups:
                for j in ids:
                    members[j].append(record)
    rows = []
    for g in index['groups']:
        j = g['id']
        x1, z1, x2, z2 = g['bounds']
        ys, xs = np.nonzero(matrix[z1-Z0:z2-Z0+1, x1-X0:x2-X0+1] == j)
        if len(xs) != g['columns']:
            raise ValueError(f'Wrong bounds in module {j}')
        k = np.argmin((xs-xs.mean())**2 + (ys-ys.mean())**2)
        x, z = x1+int(xs[k]), z1+int(ys[k])
        district = zone(x, z, DORM_AREAS + AREAS)
        if members[j]:
            district = Counter(r['district'] for r in members[j]).most_common(1)[0][0]
        match = next((name for name, box in BOXES.items() if list(box) == g['bounds']), '')
        rows.append(dict(id=f'M{j:03d}', district=district, type='建筑组团',
                         status=('置换' if match and district == BEFORE[match] else '新建' if match
                                 else '保护' if links[j] else '保留'), x=x, z=z,
                         width=x2-x1+1, depth=z2-z1+1, bounds=g['bounds'], area=len(xs),
                         links=links[j], members=[r['id'] for r in members[j]],
                         publicRooms=[name for r in members[j] for name in r.get('publicRooms', [])]))
    return matrix, rows


def task_index(plan, labels, groups, sites, matrix):
    tasks = []
    for number, point in enumerate(plan['rooms']):
        x, z, name = point['x'], point['z'], point['name']
        col, row = x-X0, z-Z0
        if not (0 <= col < labels.shape[1] and 0 <= row < labels.shape[0]):
            raise ValueError(f'Point outside index {name} ({x}, {z})')
        g = groups.get(labels[row, col])
        # The pine tree lies outside the structural projection by design.
        # Other unassociated future locations must be reviewed independently.
        status = '室外' if name.startswith('六朝松') else '室内' if g else '待核对'
        site = sites[row, col]
        district = AFTER[tuple(BOXES)[site-1]] if site else g['district'] if g else zone(x, z, AREAS)
        key = int(matrix[row, col]) if matrix is not None else None
        r = dict(id=f'R{number:02d}', district=district, type=name, status=status, x=x, z=z,
                 y=point['y'], width=30, depth=30, group=g['id'] if g else '',
                 module=f'M{key:03d}' if key else '公共层' if key == 0 else '',
                 annex=bool(site), links=[])
        tasks.append(r)
        if g:
            g.setdefault('taskKeys', []).append(r['id'])
    # A single connected projection can contain several named wings.
    landmarks = [(336, 445, '老校门'), (393, 471, '口述史长廊'), (336, 520, '大礼堂'),
                 (393, 499, '孟芳图书馆'), (281, 516, '梅庵'), (-591, 4, '蔡翘楼与医学教学楼群')]
    for x, z, name in landmarks:
        g = groups.get(labels[z-Z0, x-X0])
        if g and g['status'] == '新建':
            g['type'] = name
    return tasks

def write_tables(out, groups, units, impact, examples, built, modules, tasks):
    def shape(r):
        return (r['id'], r['district'], r['type'], r['status'], *r['bounds'],
                r['width'], r['depth'], r['height'], r['area'], r['material'],
                r['mate'], r['score'],
                '、'.join(r.get('modules', {})), r.get('shared', ''))
    basic = ('编号', '片区', '类别', '处理', '西 X', '北 Z', '东 X', '南 Z',
             '宽', '深', '最高离地', '投影格数', '主要顶面材料', '相似保留对象', '形态相似度百分比', '所在组团', '公共层格数')
    write_csv(out/'全校建筑清单.csv', [*basic, '上部单元编号', '代表类型', *LABELS, '关联名称'],
              (shape(r) + ('、'.join(r.get('units', [])), '、'.join(r.get('types', [])),
                           *(r[k] for k in POINTS), '、'.join(r['links'])) for r in groups.values()))
    write_csv(out/'上部单元.csv', [*basic, '下部所属建筑体', '同类代表'],
              (shape(r) + (r['group'], examples.get(r['type'], '')) for r in units.values()))
    write_csv(out/'地块影响.csv', ('范围', '西 X', '北 Z', '东 X', '南 Z', '建筑体', '上部单元', '任务点', *LABELS[1:]),
              (((AFTER if built else BEFORE)[key], *box,
                sum(r['sector'] == key for r in groups.values()),
                sum(r['sector'] == key for r in units.values()),
                *(impact[key][k] for k in POINTS)) for key, box in BOXES.items()))
    if modules:
        write_csv(out/'组团对照.csv', ('组团编号','片区','西 X','北 Z','东 X','南 Z','列数','涉及建筑体','任务房','建筑内中心落在公共层的任务房'),
                  ((r['id'], r['district'], *r['bounds'], r['area'], '、'.join(r['members']),
                   '、'.join(r['links']), '、'.join(r['publicRooms'])) for r in modules))
    if tasks:
        write_csv(out/'全校任务点.csv', ('任务编号','片区','任务点','类别','X','Y','Z','建筑体','组团'),
                  ((r['id'], r['district'], r['type'], r['status'], r['x'], r['y'], r['z'],
                    r['group'], r['module']) for r in tasks))
    counts = dict(phase=('建成后' if built else '置换前'), groups=len(groups), units=len(units),
                  status=dict(Counter(r['status'] for r in groups.values())),
                  rooms=len(tasks) if tasks else sum(r['rooms'] for r in groups.values()),
                  examples=examples, impact=impact, modules=len(modules),
                  sharedRooms=[name for r in groups.values() for name in r.get('publicRooms', [])])
    if tasks:
        counts['roomKinds'] = dict(Counter(r['status'] for r in tasks))
        counts['outdoor'] = [r['type'] for r in tasks if r['status'] == '室外']
    all_data = dict(summary=counts, tasks=tasks, modules=modules, groups=list(groups.values()), units=list(units.values()))
    (out/'inventory.json').write_text(json.dumps(all_data, ensure_ascii=False, indent=1), encoding='utf-8')
    print(json.dumps(counts, ensure_ascii=False))
    return all_data


def survey(volume, res, out, built=False, modules=None):
    volume, res, out = map(Path, (volume, res, out))
    v = np.load(volume/'blocks.npy', mmap_mode='r')
    names = [a.split('[')[0].removeprefix('minecraft:') for a in json.loads((volume/'states.json').read_bytes())]
    plan = json.loads((res/'jiulong.json').read_bytes())
    if v.shape[:2] != (1152, 1600) or names[0] != 'air':
        raise ValueError('Expected 1600 × 1152 Jiulonghu layout with air index 0')
    out.mkdir(parents=True, exist_ok=True)
    h, top, sites = masks(v, names)
    labels = components(h >= 5, 35)
    high = components(h >= 36, 70)
    groups, signatures = get_records(labels, h, top, names, sites, built)
    units, upper_signatures = get_records(high, h, top, names, sites, built, groups, labels)
    impact = profile(groups, labels, plan, sites)
    match_buildings(groups, signatures)
    match_buildings(units, upper_signatures)
    examples = find_examples(groups, units)
    matrix, rows = None, []
    if modules:
        matrix, rows = relate(Path(modules), groups, units, labels, high, plan)
    tasks = task_index(plan, labels, groups, sites, matrix) if built else []
    data = write_tables(out, groups, units, impact, examples, built, rows, tasks)
    write_map(out, data, labels, high, names, v[:, :, GROUND], plan, matrix)
    return data



def runs(a):
    """Encode occupied map spans. Rows can be replayed into an HTML canvas."""
    lines = []
    for z, row in enumerate(a):
        edges = np.flatnonzero(np.diff(np.r_[0, row, 0]))
        for start, end in zip(edges, edges[1:]):
            if row[start]:
                lines.extend((int(row[start]), int(start), z, int(end-start)))
    return lines


def write_map(out, data, labels, high, names, base, plan, matrix=None):
    def category(n):
        if n in ('air', 'water', 'lily_pad'):
            return 0
        if n in ('grass_block', 'moss_block', 'green_concrete', 'green_terracotta'):
            return 2
        if n in ('gray_concrete', 'polished_deepslate', 'smooth_basalt', 'black_concrete', 'stone_bricks'):
            return 3
        if n.endswith(('planks', '_wood')):
            return 4
        return 1
    land = np.array([category(m) for m in names], np.uint8)[base]

    def renumber(mask):
        # Labels with small components omitted are non-contiguous. Use the
        # same numeric order as get_records (ndimage enumeration).
        unique, remap = np.unique(mask, return_inverse=True)
        assert unique[0] == 0
        return remap.reshape(mask.shape)

    data['spans'] = [runs(land), runs(renumber(labels)), runs(renumber(high))]
    if matrix is not None:
        data['spans'].append(runs(matrix))
    data['paths'] = plan['paths']
    source = json.dumps(data, separators=(',', ':'), ensure_ascii=False).replace('<', r'\u003c')
    (out/'建筑索引.html').write_text(HTML.replace('@@DATA@@', source), encoding='utf-8')


HTML = r"""<!DOCTYPE html>
<html lang="zh-CN"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>建筑索引 · 铃响之前</title>
<style>
*{box-sizing:border-box}body{margin:0;background:#f6f7f4;color:#19394b;font:15px/1.6 "Microsoft YaHei UI","PingFang SC",sans-serif}main{max-width:2000px;margin:auto;padding:22px 2.5vw}
header,.row,.tab,.legend{display:flex;gap:8px;align-items:center;flex-wrap:wrap}header,.row{justify-content:space-between}header{margin:0 0 16px}
h1{margin:0;font-size:23px;letter-spacing:.04em}h1 span{font-weight:400;color:#64808f;font-size:14px;letter-spacing:0}
button,select,input{font:inherit;border-radius:6px;border:1px solid #bbced4;background:#fff;color:inherit;padding:6px 11px;cursor:pointer}
input{cursor:text;min-width:0;width:100%}button[aria-pressed=true]{background:#143e56;color:white;border-color:#143e56}button:hover{border-color:#143e56}
section{display:grid;grid-template-columns:minmax(0,1fr) clamp(312px,25vw,420px);gap:20px}
figure{margin:0;position:relative;overflow:hidden;background:#dfedf0;border-radius:9px;min-width:0;height:clamp(555px,calc(100vh - 173px),1024px)}
canvas{display:block;position:absolute;inset:0;touch-action:none;cursor:grab}canvas:active{cursor:grabbing}
nav{position:absolute;bottom:14px;right:14px;display:flex;gap:5px}nav button{font-size:14px;border:0;color:#204457;background:#fff;box-shadow:0 1px 5px #0b2b4217;min-width:38px}
aside{display:flex;flex-direction:column;gap:10px;min-height:0;min-width:0;height:clamp(555px,calc(100vh - 173px),1024px)}
.search{display:grid;grid-template-columns:1fr auto;gap:7px}
#info{padding:11px 13px;background:#e7edec;border-radius:8px;font-size:14px}
#info b{font-size:16px}#info button{padding:0 4px;background:none;font-size:13px;border:0;text-decoration:underline;color:#005979}
#list{overflow:auto;flex:1;min-height:140px;scrollbar-width:thin}
#list button{display:block;text-align:left;width:100%;border:0;border-bottom:1px solid #dfe5e5;padding:10px;background:transparent;border-radius:0;font-size:14px}
#list button:hover{background:#e9eeee}#list button.mark{background:#dae6ea;color:#0e3449}
#list small{display:block;color:#58707b;margin:1px 0 0;font-size:13px}i{width:9px;height:9px;display:inline-block;background:var(--k);border-radius:2px;margin-right:6px}
#list b{font:600 14px/1.5 Consolas,monospace;letter-spacing:.02em;margin-right:7px}
.legend,.foot{font-size:13px;color:#4b6370}.legend{gap:16px;margin:10px 0}details{font-size:13px;color:#466574;margin:6px 0 0}summary{cursor:pointer}details p{margin:6px 0}a{color:#1e5875}
@media(max-width:920px){section{grid-template-columns:1fr;gap:14px}figure{height:min(68vw,65vh)}aside{height:490px}main{padding:16px 3vw}header{margin-bottom:10px}h1{font-size:21px}.tab{font-size:13px}.tab button{padding:5px 10px}.legend{gap:10px}nav{bottom:8px;right:8px}nav button{padding:4px 7px;font-size:13px;min-width:29px}}
</style>
<main>
<header><h1>建筑索引　<span id="phase"></span></h1><div class="tab"><button id="group"></button><button id="upper"></button><button id="module" hidden></button><button id="tasks" hidden></button><button id="path" aria-pressed="false">穿校路线</button></div></header>
<section>
<figure><canvas id="map" aria-label="全校平面分布图，可点击建筑查看编号和关联，滚轮缩放、拖动平移"></canvas><nav><button id="plus" aria-label="放大">＋</button><button id="minus" aria-label="缩小">−</button><button id="home">全校</button></nav></figure>
<aside><div class="search"><input id="query" type="search" placeholder="编号、片区、任务房" aria-label="搜索"><select id="kind" aria-label="筛选处理状态"></select></div>
<div id="info"></div><div class="row foot"><span id="count"></span><a id="csv">打开 CSV</a></div><div id="list"></div></aside>
</section>
<div class="legend" id="legend"></div>
<details><summary>统计口径</summary>
<p>底图西北角为 X −704、Z −512，地表为 Y 64。清单收录离地至少 5 格、平面投影连续至少 35 格的地上建筑及构筑物。按八邻域相连，含独立任务房、门楼、桥体与站亭，忽略植被、贴地小物件和地下大厅。建筑体可能包含多个相连楼栋。</p>
<p>上部单元按离地至少 36 格、连续至少 70 格另测，便于区分被低层跨廊相连的条楼。该层与建筑体重叠，数量不相加。候选范围不会自动触发拆除。片区按坐标推定，任务房等名称与计数只关联落在投影内的点位。框内全部点位见 <a href="地块影响.csv">地块影响.csv</a>。</p>
<p>按宿舍片区、高度、屋顶色系和投影面积除以最长边估算的有效进深分型。进深小于 9 格为窄条，9 至不足 15 格为中条，15 格及以上为宽体。每型优先保留有任务房、物资的代表。对同类保留体按轮廓 38%、尺寸与高度 37%、顶面材料 25% 加权估算形态相似度，低于 85 分通常省略，拟置换对象始终展示最近匹配。分数只衡量外形，不能据此判断内部完全相同。</p>
<p id="moduleNote" hidden>组团按施工分区的逐列掩码绘制，留白为公共层。矩形坐标仅为包围框，实际交界以分区.npy 为准。跨越边界的建筑体会列出每个涉及组团。橘园北地块扣除了西南角 6 × 8 格。</p>
</details>
</main>
<script>
const d=@@DATA@@, $=key=>document.getElementById(key), map=$('map'), ctx=map.getContext('2d');
const esc=x=>String(x).replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;');
const inks={'室内':'#1e6085','室外':'#ba541c','待核对':'#94255e','置换':'#c45933','新建':'#b25427','保护':'#356188','代表':'#087768','跨界':'#ba2856','保留':'#829ba7'};
const lands=['#dfedf0','#f7f6ef','#accb9a','#c0cdd0','#bf9e76'];
const all=[d.groups,d.units,d.modules,d.tasks], ix=new Map();
all.forEach((ar,l)=>ar.forEach((r,n)=>ix.set(r.id,{r,n,l})));
const cLayers=d.spans.map(()=>{let c=document.createElement('canvas');c.width=1600;c.height=1152;return c});
const pixels=all.map(()=>new Uint16Array(1600*1152));
d.spans.forEach((ar,j)=>{if(!j)return;for(let i=0;i<ar.length;i+=4){let o=ar[i+2]*1600+ar[i+1]; pixels[j-1].fill(ar[i],o,o+ar[i+3])}});
function paint(j,colors){
 const co=cLayers[j].getContext('2d'),ar=d.spans[j];co.clearRect(0,0,1600,1152);
 for(let i=0;i<ar.length;i+=4){co.fillStyle=colors[ar[i]];co.fillRect(ar[i+1],ar[i+2],ar[i+3],1)}
}
paint(0,lands);
let lvl=0,id='',found=[],routes=false,zoom=1,mx=800,mz=576,w,h,s,ox,oz,drag,used=[];
const color=status=>'<i style="--k:'+inks[status]+'"></i>';
const jump=k=>'<button data-jump="'+k+'">'+k+'</button>';
const dim=r=>r.id.startsWith('R')?'X '+r.x+'　Y '+r.y+'　Z '+r.z:r.width+' × '+r.depth+(r.height?'　高 '+r.height+' 格':'');
const inPage=r=>esc(r.type.startsWith(r.district+' · ')?r.type:r.district+' · '+r.type);
function labelText(r){return r.links.length?r.links.map(esc).join('、'):dim(r)}
function report(){
 const k=d.summary.roomKinds;
 if(!k)return '覆盖 '+d.summary.rooms+' 处任务房。';
 const ext=d.tasks.filter(r=>r.status==='室外').map(r=>jump(r.id)+esc(r.type)).join('、');
 return '全校 '+d.summary.rooms+' 处任务点，'+Object.entries(k).map(([t,n])=>t+' '+n+' 处').join('，')+'。'+(ext?'<div>室外任务　'+ext+'</div>':'');
}
function show(){
 const r=ix.get(id)?.r;
 if(!r){
  const title=['建筑体与构筑物','宿舍代表','施工分区','任务点'][lvl];
  let memo=lvl?Object.entries(d.summary.examples).map(([k,v])=>k+' '+jump(v)).join('　'):
   report()+'点击建筑或列表项查看坐标和关联，滚轮可缩放。';
  if(lvl===2)memo='着色范围按实际分区边界绘制。公共道路和固定层留白，选择组团可关联到具体建筑。';
  if(lvl===3)memo=report()+'四牌楼和丁家桥共有 '+d.tasks.filter(r=>r.annex).length+' 处。';
  $('info').innerHTML='<b>'+title+'</b><div>'+memo+'</div>';return;
 }
 if(lvl===3){
  $('info').innerHTML='<b>'+color(r.status)+r.id+'　'+r.status+'</b>　'+inPage(r)+'<div>'+dim(r)+'</div>'+
   (r.group?'建筑体 '+jump(r.group)+'　':'')+(r.module==='公共层'?'公共层':r.module?'组团 '+jump(r.module):'');
  return;
 }
 let extra=lvl?'所属建筑体 '+jump(r.group):'任务房 '+r.rooms+'　搜刮点 '+r.loot+'　散物 '+r.loose+'　敌人 '+r.enemies;
 if(lvl===2)extra='<div>涉及建筑体 '+(r.members.map(jump).join(' ')||'无')+'</div>';
 else if (r.modules){let codes=Object.keys(r.modules);extra+='<div>'+(codes.length?'组团 '+codes.map(jump).join(' '):'')+(r.shared?'　公共层 '+r.shared+' 格':'')+'</div>'}
 if(r.taskKeys?.length)extra+='<div>任务点 '+r.taskKeys.map(jump).join(' ')+'</div>';
 if(lvl===2&&d.tasks.length)extra+='<div>任务点 '+d.tasks.filter(t=>t.module===r.id).map(t=>jump(t.id)).join(' ')+'</div>';
 if(r.publicRooms?.length)extra+='<div>中心位于公共层　'+r.publicRooms.map(esc).join('、')+'</div>';
 if(r.units?.length)extra+='<div>上部单元 '+r.units.map(jump).join(' ')+'</div>';
 if(r.types)extra+='<div>代表 '+r.types.join('、')+'</div>';
 if(r.mate)extra+='<div>相似保留对象 '+jump(r.mate)+'　'+r.score.toFixed(1)+' 分</div>';
 const [x1,z1,x2,z2]=r.bounds;
 $('info').innerHTML='<b>'+color(r.status)+r.id+'　'+r.status+'</b>　'+inPage(r)+'<div>X '+x1+' ～ '+x2+'　Z '+z1+' ～ '+z2+'</div><div>'+dim(r)+'　投影 '+r.area+' 格</div>'+extra+
 (r.links.length?'<div>'+labelText(r)+'</div>':'');
}
function buttons(){
 $('group').setAttribute('aria-pressed',String(!lvl));$('upper').setAttribute('aria-pressed',String(lvl===1));$('module').setAttribute('aria-pressed',String(lvl===2));$('tasks').setAttribute('aria-pressed',String(lvl===3));
 let active=Object.keys(inks).filter(k=>all[lvl].some(r=>r.status===k));
 $('legend').innerHTML=active.map(k=>'<span>'+color(k)+k+' '+all[lvl].filter(r=>r.status===k).length+'</span>').join('');
 $('kind').innerHTML='<option value="">全部</option>'+active.map(k=>'<option>'+k+'</option>').join('');if(lvl===3)$('kind').innerHTML+='<option>新校区</option>';
 $('csv').href=['全校建筑清单.csv','上部单元.csv','组团对照.csv','全校任务点.csv'][lvl];
}
function filter(){
 let q=$('query').value.trim().toLowerCase(),k=$('kind').value;
 found=all[lvl].filter(r=>(!k||r.status===k||(k==='新校区'&&r.annex))&&(!q||[r.id,r.district,r.type,...r.links,...(r.publicRooms||[]),...(r.types||[]),...Object.keys(r.modules||{}),...(r.members||[])].join(' ').toLowerCase().includes(q)));
 const active=new Set(found);
 if(!active.has(ix.get(id)?.r))id='';
 if(lvl!==3)paint(lvl+1,['',...all[lvl].map(r=>active.has(r)?inks[r.status]:'#dce2e2')]);
 if(lvl===2){
  let co=cLayers[3].getContext('2d'),px=pixels[2];co.fillStyle='#f9faf4';
  for(let k=1600;k<px.length;k++)if(px[k]&&(px[k]!==px[k-1]||px[k]!==px[k-1600]))co.fillRect(k%1600,Math.floor(k/1600),1,1);
 }
 $('count').textContent=found.length+' / '+all[lvl].length;
 $('list').innerHTML=found.map(r=>'<button data-jump="'+r.id+'" id="line'+r.id+'">'+color(r.status)+'<b>'+r.id+'</b>'+inPage(r)+'<small>'+labelText(r)+'</small></button>').join('');
 refresh();
}
function refresh(){
 const old=$('list').querySelector('.mark');if(old)old.classList.remove('mark');
 if(id){const row=$('line'+id);row?.classList.add('mark');if(row){$('list').scrollTop+=row.getBoundingClientRect().top-$('list').getBoundingClientRect().top}}
 show();draw();
}
function draw(){
 if(!w||!h)return;
 const m=window.devicePixelRatio||1;s=Math.min(w/1600,h/1152)*zoom;
 ox=w/2-mx*s;oz=h/2-mz*s;
 ctx.setTransform(m,0,0,m,0,0);ctx.clearRect(0,0,w,h);
 ctx.save();ctx.translate(ox,oz);ctx.scale(s,s);ctx.imageSmoothingEnabled=s<1;
 ctx.drawImage(cLayers[0],0,0);if(lvl){ctx.globalAlpha=lvl===3 ? .28 : .12;ctx.drawImage(cLayers[1],0,0);ctx.globalAlpha=1}
 if(lvl!==3)ctx.drawImage(cLayers[lvl+1],0,0);
 if(routes)for(const path of d.paths){
  ctx.beginPath();for(let j=0;j<path.length;j++){let [x,z]=path[j];if(j)ctx.lineTo(x+704,z+512);else ctx.moveTo(x+704,z+512)}
  for(const [c,b] of [['#ffffffdf',5],['#163950',2]]){ctx.strokeStyle=c;ctx.lineWidth=b/s;ctx.stroke()}
 }
 if(id&&lvl!==3){
  let [x1,z1,x2,z2]=ix.get(id).r.bounds;
  for(const [c,b] of [['#fff',5],['#152c3c',2]]){
   ctx.strokeStyle=c;ctx.lineWidth=b/s;ctx.strokeRect(x1+701,z1+509,x2-x1+7,z2-z1+7)
  }
 }
 ctx.restore();ctx.font='bold 12px Consolas,monospace';ctx.textAlign='center';ctx.textBaseline='middle';
 used=[];
 if(lvl===3){
  for(const r of [...found].sort((a,b)=>Number(a.id===id)-Number(b.id===id))){
   const x=ox+(r.x+704.5)*s,y=oz+(r.z+512.5)*s;
   ctx.beginPath();ctx.arc(x,y,r.id===id?10:6,0,Math.PI*2);ctx.fillStyle=inks[r.status];ctx.fill();
   ctx.strokeStyle=r.id===id?'#112933':'#fff';ctx.lineWidth=2;ctx.stroke();
   used.unshift([x,y,r.id]);
   if(zoom>2.0||r.id===id){ctx.fillStyle='#fff';ctx.fillRect(x-15,y-26,30,16);ctx.fillStyle='#12374b';ctx.fillText(r.id,x,y-18);used.unshift([x,y-18,r.id])}
  }
  return;
 }
 const order=r=>r.id===id?0:r.status==='新建'||r.status==='置换'?1:r.status==='代表'?2:r.status==='保护'?3:4;
 for(const r of [...found].sort((a,b)=>order(a)-order(b))){
  if(zoom<1.8 && order(r)>2 && found.length>16)continue;
  let x=ox+(r.x+704.5)*s,y=oz+(r.z+512.5)*s;
  if(x<0||x>w||y<0||y>h||used.some(([a,b])=>Math.abs(a-x)<44&&Math.abs(b-y)<17))continue;
  ctx.fillStyle=r.id===id?'#122e41':order(r)<=2?'#742c10':'#fafcfb';
  if(order(r)===2)ctx.fillStyle='#064e49';ctx.fillRect(x-20,y-8,40,16);
  ctx.fillStyle=order(r)<=2?'#fff':'#133042';ctx.fillText(r.id,x,y+.5);used.push([x,y,r.id]);
 }
}
function choose(key,center=true){
 const hit=ix.get(key);
 if(!hit){id='';refresh();return}
 if(lvl!==hit.l||!found.includes(hit.r)){lvl=hit.l;buttons();$('query').value='';filter()}
 id=key;
 if(center){let r=hit.r;zoom=Math.min(9,Math.max(2.1,480/Math.max(r.width,r.depth)));mx=r.x+704;mz=r.z+512}
 refresh();
}
function focus(f,x=w/2,y=h/2){
 let next=Math.max(1,Math.min(15,zoom*f));
 if(next===1){mx=800;mz=576}
 else {mx+=(x-w/2)/s*(1-zoom/next);mz+=(y-h/2)/s*(1-zoom/next)}
 zoom=next;draw();
}
$('plus').onclick=()=>focus(1.55);$('minus').onclick=()=>focus(1/1.55);
$('home').onclick=()=>{zoom=1;mx=800;mz=576;id='';$('query').value='';$('kind').value='';filter()};
$('path').onclick=()=>{routes=!routes;$('path').setAttribute('aria-pressed',String(routes));draw()};
$('phase').textContent=d.summary.phase+' · 铃响之前';
$('group').textContent='建筑与构筑物 '+d.groups.length;$('upper').textContent='上部单元 '+d.units.length;
if(d.tasks.length){$('tasks').hidden=false;$('tasks').textContent='任务点 '+d.tasks.length;
 $('tasks').onclick=()=>{lvl=3;id='';buttons();$('kind').value='新校区';$('query').value='';mx=800;mz=576;zoom=1;filter()}}
if(d.modules.length){if(d.summary.sharedRooms.length)$('moduleNote').textContent+=' 任务房中心位于公共层的有 '+d.summary.sharedRooms.join('、')+'。';$('module').hidden=false;$('moduleNote').hidden=false;$('module').textContent='组团 '+d.modules.length;$('module').onclick=()=>{lvl=2;id='';buttons();$('query').value='';filter()}}
$('group').onclick=()=>{lvl=0;id='';buttons();$('query').value='';filter()};
$('upper').onclick=()=>{lvl=1;id='';buttons();$('query').value='';filter()};
$('kind').onchange=filter;$('query').oninput=filter;
document.querySelector('aside').onclick=e=>{const key=e.target.closest('[data-jump]')?.dataset.jump;if(key)choose(key)};
map.onwheel=e=>{e.preventDefault();focus(Math.exp(-e.deltaY*.0016),e.offsetX,e.offsetY)};
map.onpointerdown=e=>{map.setPointerCapture(e.pointerId);drag={x:e.offsetX,y:e.offsetY,mx,mz}};
map.onpointermove=e=>{if(!drag)return;mx=drag.mx-(e.offsetX-drag.x)/s;mz=drag.mz-(e.offsetY-drag.y)/s;draw()};
map.onpointerup=e=>{
 if(drag&&Math.hypot(drag.x-e.offsetX,drag.y-e.offsetY)<5){
  const x=Math.floor((e.offsetX-ox)/s),z=Math.floor((e.offsetY-oz)/s);
  const hit=used.find(([xx,yy])=>Math.abs(e.offsetX-xx)<(lvl===3?11:21)&&Math.abs(e.offsetY-yy)<9);
  if(hit)choose(hit[2],false);
  else if(x>=0&&x<1600&&z>=0&&z<1152)choose(all[lvl][pixels[lvl][z*1600+x]-1]?.id,false)
 }
 drag=null;
};
map.onpointercancel=()=>drag=null;
new ResizeObserver(()=>{w=map.parentElement.clientWidth;h=map.parentElement.clientHeight;const m=window.devicePixelRatio||1;map.width=w*m;map.height=h*m;map.style.width=w+'px';map.style.height=h+'px';draw()}).observe(map.parentElement);
buttons();filter();if(location.hash==='#annex'&&d.tasks.length)$('tasks').click();else if(ix.has(location.hash.slice(1)))choose(location.hash.slice(1));
</script></html>"""


if __name__ == '__main__':
    ap = argparse.ArgumentParser(description=__doc__)
    for arg in ('volume', 'res', 'out'):
        ap.add_argument(arg, type=Path)
    ap.add_argument('--built', action='store_true', help='mark replacement sites after reconstruction')
    ap.add_argument('--modules', type=Path, help='Include module boundaries and ID lookups')
    survey(**vars(ap.parse_args()))
