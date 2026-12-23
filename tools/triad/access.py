"""Walk the decoded 3.3 map in XYZ, including all deployed loot as obstacles."""
from collections import Counter, deque
import json
from pathlib import Path
import sys

import numpy as np


def read(path):
    return json.loads(path.read_bytes())


def xyz(p):
    return p['x'], p['y'], p['z']


DIRS = ((1, 0), (-1, 0), (0, 1), (0, -1))
# Bounds, floor count and a walkable sample on each storey.
BUILDINGS = [
    ('基一楼', (-671, -6, -628, 10), 3, (-650, 3)),
    ('蔡翘楼', (-617, -7, -565, 10), 5, (-591, 4)),
    ('基二楼', (-554, -6, -519, 10), 3, (-535, 1)),
    ('标本陈列室', (-666, 27, -605, 40), 2, (-635, 33)),
    ('医务站', (-580, 27, -519, 40), 2, (-545, 34)),
]
# Check each bridge independently, so a working detour cannot hide a sealed end.
BRIDGES = [(-629, 2, -616, 2), (-566, 2, -553, 2), (-646, 9, -646, 28),
           (-538, 9, -538, 28), (-606, 33, -579, 33)]


class Walk:
    def __init__(self, blocks, states, plot, sites, issues):
        self.issues = issues
        self.bounds = a, b, c, d = plot['bounds']
        # World Y64..Y99 contains every player floor, plus overhead clearance.
        v = blocks[b+512:d+513, a+704:c+705, 16:52].astype(np.int32)
        self.sites = []
        for kind, rows in sites.items():
            for i, p in enumerate(rows):
                x, y, z = xyz(p)
                if not self.inside(x, z):
                    continue
                self.sites.append((kind, i, x, y, z))
                tall = kind == 'vault' and p['kind'] in ('strongbox', 'locker13')
                if not (65 <= y <= 95):
                    issues.append([kind, i, 'height', x, y, z])
                    continue
                column = v[z-b, x-a]
                here = column[y-64]
                if not column[y-65] or (here and not (
                        kind == 'loot' and here > 0 and states[here].startswith('seuraid:'))):
                    issues.append([kind, i, 'occupied or unsupported', x, y, z])
                if tall and column[y-63]:
                    issues.append([kind, i, 'vault clearance', x, y, z])
                # One sentinel for all dynamic objects, never considered a floor.
                column[y-64:y-63+int(tall)] = -1
        self.v = v
        floor = np.zeros(len(states)+1, dtype=bool)
        stairs = np.zeros(len(states)+1, dtype=np.int8)
        for i, state in enumerate(states):
            t = state.split('[')[0]
            floor[i] = (t not in ('air', 'water', 'lantern', 'flower_pot', 'iron_bars')
                        and not t.endswith(('_leaves', '_fence', '_slab', '_wall', '_pane'))
                        and not t.startswith('seuraid:'))
            if t.endswith('_stairs'):
                stairs[i] = 1 if 'facing=south' in state else -1 if 'facing=north' in state else 0
                floor[i] = bool(stairs[i]) and 'half=bottom' in state and 'shape=straight' in state
        can = floor[v[:, :, :-2]] & (v[:, :, 1:-1] == 0) & (v[:, :, 2:] == 0)
        self.nodes = {(x+a, y+65, z+b): int(stairs[v[z, x, y]])
                      for z, x, y in zip(*[axis.tolist() for axis in np.nonzero(can)])
                      if self.inside(x+a, z+b)}
        self.gates = [(x, 65, z) for x, z in plot['gates']]
        self.dist = self.flood(self.gates[0])

    def inside(self, x, z):
        a, b, c, d = self.bounds
        return a <= x <= c and b <= z <= d and not (x <= -683 and z >= 40)

    def step(self, p, q):
        # Cardinal, reversible steps only. No jumping or walking up the back
        # of stairs. A rising player also needs clearance above the lower foot.
        if p not in self.nodes or q not in self.nodes:
            return False
        if abs(p[0]-q[0]) + abs(p[2]-q[2]) != 1:
            return False
        if p[1] == q[1]:
            dz = q[2] - p[2]
            return self.nodes[p] in (0, dz) and self.nodes[q] in (0, -dz)
        lo, hi = (p, q) if p[1] < q[1] else (q, p)
        a, b, _, _ = self.bounds
        dz = hi[2] - lo[2]
        return (hi[1] == lo[1]+1 and dz != 0 and self.nodes[hi] == dz
                and self.nodes[lo] in (0, dz) and not self.v[lo[2]-b, lo[0]-a, lo[1]+2-64])

    def flood(self, start, bounds=None, flat=False):
        if start not in self.nodes:
            return {}
        a, b, c, d = bounds or self.bounds
        dist = {start: 0}
        queue = deque([start])
        while queue:
            p = x, y, z = queue.popleft()
            for dx, dz in DIRS:
                if not (a <= x+dx <= c and b <= z+dz <= d):
                    continue
                for dy in ((0,) if flat else (0, 1, -1)):
                    q = x+dx, y+dy, z+dz
                    if q not in dist and self.step(p, q):
                        dist[q] = dist[p]+1
                        queue.append(q)
        return dist

    def reach(self, name, p, dist=None):
        steps = (self.dist if dist is None else dist).get(p)
        if steps is None:
            self.issues.append([name, 'unreachable', *p])
        return dict(name=name, xyz=p, steps=steps)

    def search_points(self):
        result = []
        for kind, i, x, y, z in self.sites:
            # Require an immediately adjacent standing position. Nothing is
            # accepted through a wall, through the ceiling or across a desk.
            options = [(x+dx, max(65,y-dy), z+dz) for dx, dz in DIRS for dy in range(3)]
            valid = [p for p in options if p in self.dist]
            if not valid:
                self.issues.append([kind, i, 'no approach', x, y, z])
            stand = min(valid, key=self.dist.get, default=None)
            result.append(dict(kind=kind, index=i, xyz=[x, y, z], stand=stand))
        return result

    def stairs(self, name, x, y, z, width, height, direction, inside):
        clear = 0
        for u in range(x, x+width):
            line = ([(u, y, z-direction)] +
                    [(u, y+i+1, z+i*direction) for i in range(height)] +
                    [(u, y+height, z+height*direction)])
            for p, q in zip(line, line[1:]):
                if p not in inside or q not in inside or not self.step(p, q) or not self.step(q, p):
                    self.issues.append([name, 'blocked stair', p, q])
                    break
            else:
                clear += 1
        return dict(name=name, first=[x, y, z], rise=height, width=width, clear=clear)


def check(root):
    root = Path(root)
    blocks = np.load(root/'after/blocks.npy', mmap_mode='r', allow_pickle=False)
    states = read(root/'after/states.json')
    plots = read(root/'modules/地块.json')
    plan = read(root/'res/jiulong.json')
    sites = dict(loot=plan['loot'], loose=plan['loose'],
                 vault=read(root/'res/vault_sites.json'), laptop=read(root/'res/laptop_sites.json'))
    issues, rooms, searches, stairs, upper = [], [], [], [], []
    result = dict(issues=issues, rooms=rooms, searches=searches, stairs=stairs, upper=upper,
                  gates=[], exits=[], bridges=[])
    for plot in plots:
        walk = Walk(blocks, states, plot, sites, issues)
        result['gates'].extend(walk.reach(plot['name'], p) for p in walk.gates)
        for p in plan['rooms'][60:71]:
            if walk.inside(p['x'], p['z']):
                rooms.append(walk.reach(p['name'], xyz(p)))
        for p in plan['ends'][7:9]:
            if walk.inside(p['x'], p['z']):
                result['exits'].append(walk.reach(p['name'], xyz(p)))
        searches.extend(walk.search_points())
        if plot['name'] == '四牌楼':
            hall = walk.flood((336, 65, 520), (306, 490, 366, 538))
            library = walk.flood((393, 65, 499), (375, 494, 410, 534))
            upper.append(walk.reach('大礼堂看台', (336, 75, 496), hall))
            upper.append(walk.reach('孟芳二楼', (390, 74, 498), library))
            for x in (309, 360):
                stairs.append(walk.stairs('大礼堂', x, 65, 512, 4, 10, -1, hall))
            stairs.append(walk.stairs('孟芳', 378, 65, 530, 4, 9, -1, library))
        else:
            # First verify the five buildings within their own walls, without
            # borrowing another building's staircase. Then restrict to Y72.
            flat = walk.flood((-593, 72, 33), flat=True)
            result['skyway'] = []
            for name, bounds, floors, (x, z) in BUILDINGS:
                local = walk.flood((x, 65, z), bounds)
                result['skyway'].append(walk.reach(name, (x, 72, z), flat))
                a, b, _, d = bounds
                for i in range(floors-1):
                    dz = 1 if i % 2 == 0 else -1
                    y = 65+7*i
                    upper.append(walk.reach(name, (x, y+7, z), local))
                    stairs.append(walk.stairs(name, a+3+4*(i % 2), y,
                                             (b+d)//2-3*dz, 3, 7, dz, local))
            for x, z, x1, z1 in BRIDGES:
                line = [(x+i*int(x1>x), 72, z+i*int(z1>z))
                        for i in range(x1-x+z1-z+1)]
                for p, q in zip(line, line[1:]):
                    if p not in flat or q not in flat or not walk.step(p, q):
                        issues.append(['skyway', 'blocked bridge', p, q])
                        break
                result['bridges'].append([line[0], line[-1]])
    totals = Counter(p['kind'] for p in searches)
    result['counts'] = dict(rooms=len(rooms), exits=len(result['exits']), gates=len(result['gates']),
                            stairs=len(stairs), upper=len(upper), bridges=len(result['bridges']),
                            buildings=len(result.get('skyway', [])), **totals)
    expected = dict(rooms=11, exits=2, gates=10, stairs=13, upper=12, bridges=5, buildings=5,
                    loot=80, loose=40, vault=6, laptop=7)
    if result['counts'] != expected:
        issues.append(['unexpected counts', result['counts'], expected])
    output = root/'nav/upper.json'
    output.parent.mkdir(exist_ok=True)
    output.write_text(json.dumps(result, ensure_ascii=False, indent=2)+'\n', encoding='utf8')
    if issues:
        raise ValueError(f'{len(issues)} access issues, see {output}: {issues[:4]}')
    return result


if __name__ == '__main__':
    print(check(sys.argv[1])['counts'])
