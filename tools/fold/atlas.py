"""Draw the two folded campuses from independent build outputs, without web assets."""
import argparse
import base64
import io
import json
from pathlib import Path

import numpy as np
from PIL import Image


def read(path):
    return json.loads(path.read_bytes())


def raster(surface, palette):
    """Project the Y64 ground and nearby walls, canopy and second floor."""
    states = [s.split('[')[0] for s in palette]
    grass = np.array([s in ('grass_block', 'moss_block') for s in states])
    road = np.array([s in ('gray_concrete', 'light_gray_concrete', 'smooth_basalt',
                           'polished_deepslate') for s in states])
    trees = np.array([s.endswith(('_leaves', '_log')) for s in states])
    empty = np.array([s in ('air', 'water') for s in states])
    ground, wall = surface[:, :, 0], surface[:, :, 2]
    v = np.zeros(ground.shape, np.uint8)
    v[grass[ground]] = 1
    v[road[ground]] = 2
    v[empty[ground]] = 3
    v[~empty[surface[:, :, 10]]] = 4
    v[trees[surface[:, :, 7]] | trees[surface[:, :, 9]]] = 5
    v[~empty[wall] & ~trees[wall]] = 6
    im = Image.fromarray(v)
    im.putpalette(bytes.fromhex('f6f0df c7ddaa c0cbc5 81bdcd bac2ca 75a478 667f93'))
    buf = io.BytesIO()
    im.save(buf, format='PNG', optimize=True)
    return base64.b64encode(buf.getvalue()).decode('ascii')


def layer(folder):
    nav = folder / 'nav'
    report = read(nav / 'report.json')
    x, z = report['origin']
    h, w = report['shape']
    surface = np.load(nav / 'surface.npy', mmap_mode='r')
    if surface.shape[:2] != (h, w):
        raise ValueError(f'地图和寻路数据的尺寸不一致 {folder}')
    plan = read(folder / 'res/jiulong.json')

    def pin(p):
        return [p['x'], p['z'], p['name']]

    markers = []
    for room, label in ((0, '图书馆'), (3, '纪忠楼'), (9, '桃园'), (20, '体育馆'), (26, '教学区')):
        markers.append(pin(plan['rooms'][room])[:2] + [label])
    bridge = [p for p in plan['signs'] if '折影桥' in p['name']]
    if bridge:
        markers.append([round(sum(p[k] for p in bridge) / len(bridge)) for k in ('x', 'z')] + ['折影桥'])
    clock = next((p for p in plan['signs'] if '上课铃还差' in p['name']), None)
    markers.append((pin(clock)[:2] if clock else [4, 226]) + ['大草坪'])
    gates = [pin(p) for p in plan['ends']]
    endpoints = {(a, b): name for a, b, name in gates}
    route_names = [' ⇄ '.join(endpoints[tuple(p)] for p in (line[0], line[-1]))
                   for line in plan['paths']]
    lengths = report['main']
    if len(route_names) != len(lengths) or not all(d > 0 for d in lengths):
        raise ValueError(f'缺少路线长度 {folder}')
    return dict(x=x, z=z, w=w, h=h, gates=gates, marks=markers,
                stops=[pin(p) for p in plan['stops']], paths=plan['paths'],
                names=route_names, lengths=lengths, rooms=[pin(p) for p in plan['rooms']],
                img=raster(surface, read(nav / 'palette.json')))


def main():
    parser = argparse.ArgumentParser(description='比较两个折叠校园构建目录，输出新版的 atlas.html')
    parser.add_argument('new', type=Path)
    parser.add_argument('previous', type=Path)
    args = parser.parse_args()
    data = [layer(args.previous), layer(args.new)]
    if data[0]['names'] != data[1]['names']:
        raise ValueError('新旧版本的穿校路线顺序不一致')
    page = Path(__file__).with_name('map.html').read_text(encoding='utf8')
    encoded = json.dumps(data, ensure_ascii=False, separators=(',', ':')).replace('<', r'\u003c')
    output = args.new / 'atlas.html'
    output.write_text(page.replace('/*DATA*/', encoded), encoding='utf8')
    print(output)
    # A side-by-side print view uses the same scale and the same origin.
    picture = Path(__file__).with_name('compare.html').read_text(encoding='utf8')
    (args.new / 'compare.html').write_text(picture.replace('/*DATA*/', encoded), encoding='utf8')


if __name__ == '__main__':
    main()
