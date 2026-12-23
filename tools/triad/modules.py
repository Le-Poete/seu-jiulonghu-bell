"""Export and stitch the surface groups produced by districts33.divide."""
import argparse
import hashlib
from io import BytesIO
import json
from pathlib import Path
import zipfile

import numpy as np


INDEX = '分区索引.json'
GATES = '地块.json'
LAYER = '分区.npy'
ROADS = {'gray_concrete', 'polished_deepslate', 'black_concrete', 'yellow_concrete', 'water'}


def require(condition, message):
    if not condition:
        raise ValueError(message)


def read(path):
    return json.loads(path.read_bytes())


class Campus:
    def __init__(self, source, layout):
        self.source, self.layout = Path(source), Path(layout)
        # Private copy-on-write mapping. Even a failed merge cannot alter the input.
        self.blocks = np.load(self.source / 'blocks.npy', mmap_mode='c', allow_pickle=False)
        self.states = np.asarray(read(self.source / 'states.json'))
        self.ids = np.load(self.layout / LAYER, allow_pickle=False)
        index = read(self.layout / INDEX)
        require(index['origin'] == [-704, 64, -512] and index['shared'] == 0, '坐标原点或共享层不符')
        self.x0, self.y0, self.z0 = index['origin']
        require(self.blocks.shape == (1152, 1600, 192) and self.ids.shape == self.blocks.shape[:2],
                '底图或分区尺寸不符')
        require(self.ids.dtype.kind in 'ui' and self.blocks.dtype.kind == 'u', '分区或方块类型不符')
        require(self.states.ndim == 1 and self.states[0] == 'air' and
                self.blocks.max() < len(self.states), '底图方块表不符')
        self.groups = {g['id']: g for g in index['groups']}
        ids, counts = np.unique(self.ids, return_counts=True)
        require(len(self.groups) == len(index['groups']) and 0 not in self.groups and
                set(ids) == set(self.groups) | {0}, '分区编号与索引不符')
        for n, count in zip(ids, counts):
            if n:
                require(self.groups[n]['columns'] == count, f'{n} 分区列数不符')
        self.gates = {}
        for plot in read(self.layout / GATES):
            group, = [g for g in self.groups.values() if g['bounds'] == plot['bounds']]
            require(group['name'] == plot['name'] and group['columns'] == plot['columns'],
                    f"{plot['name']} 地块信息不符")
            self.gates[group['id']] = plot['gates']
        self.road = np.array([s.split('[')[0] in ROADS for s in self.states])
        self.container = np.array([s.startswith('seuraid:') for s in self.states])

    def tile(self, n):
        require(n in self.groups, f'未知组团 {n}')
        group = self.groups[n]
        x, z, x1, z1 = group['bounds']
        require(self.x0 <= x <= x1 < self.x0 + self.ids.shape[1] and
                self.z0 <= z <= z1 < self.z0 + self.ids.shape[0], f'{n} 边界越界')
        area = np.s_[z-self.z0:z1-self.z0+1, x-self.x0:x1-self.x0+1]
        mask = self.ids[area] == n
        require(mask.sum() == group['columns'], f'{n} 边界与掩膜不符')
        surface = self.blocks[area][:, :, self.y0 - 48:]
        volume = surface[mask]  # row-major Z, X, retaining Y as the last dimension
        pad = np.pad(mask, 1)
        interior = pad[1:-1, :-2] & pad[1:-1, 2:] & pad[:-2, 1:-1] & pad[2:, 1:-1]
        gates = np.asarray(self.gates.get(n, []), dtype=np.int32).reshape(-1, 2)
        for gx, gz in gates:
            require(x <= gx <= x1 and z <= gz <= z1 and mask[gz-z, gx-x], f'{n} 出入口不在组团中')
            interior[max(0, gz-z-2):gz-z+3, max(0, gx-x-2):gx-x+3] = False
        locked = ~interior[mask] | self.road[volume[:, 0]] | self.container[volume].any(1)
        meta = dict(id=np.int32(n), name=group['name'], bounds=np.int32(group['bounds']),
                    y0=np.int32(self.y0), mask=mask, locked=locked, gates=gates,
                    states=self.states, original=hashlib.sha256(volume.tobytes()).hexdigest())
        return meta, volume, surface

    def export(self, output, ids=None):
        chosen = list(ids) if ids is not None else sorted(self.groups)
        require(chosen and len(set(chosen)) == len(chosen) and set(chosen) <= set(self.groups),
                '导出编号为空、重复或不存在')
        require(output.suffix.lower() == '.zip', '请指定新的 .zip 文件')
        output.parent.mkdir(parents=True, exist_ok=True)
        with zipfile.ZipFile(output, 'x') as archive:
            for name in (INDEX, GATES, LAYER):
                archive.write(self.layout / name, name, compress_type=zipfile.ZIP_DEFLATED)
            for n in chosen:
                meta, volume, _ = self.tile(n)
                buffer = BytesIO()
                np.savez_compressed(buffer, **meta, volume=volume)
                archive.writestr(f'{n:03d}.npz', buffer.getvalue())
        print(f'导出 {len(chosen)} 个组团，{output.stat().st_size:,} 字节')

    def stitch(self, files, output=None):
        seen = set()
        changes = columns = 0
        for filename, payload in modules(files):
            with np.load(BytesIO(payload), allow_pickle=False) as part:
                n = int(part['id'].item())
                require(n not in seen, f'{filename} 重复导入组团 {n}')
                seen.add(n)
                meta, original, surface = self.tile(n)
                require(set(part.files) == set(meta) | {'volume'}, f'{filename} 文件结构不符')
                for key, expected in meta.items():
                    require(np.array_equal(part[key], expected), f'{filename} {key} 不匹配，请检查版本或重新导出')
                edited = part['volume']
                require(edited.dtype == original.dtype and edited.shape == original.shape and
                        edited.max() < len(self.states), f'{filename} 方块类型、尺寸或索引不符')
                delta = edited != original
                require(not delta[meta['locked']].any(), f'{filename} 修改了锁定列')
                require(not self.container[edited[delta]].any(), f'{filename} 不能直接创建未登记的搜刮容器')
                require(not ((original[:, 0] != 0) & (edited[:, 0] == 0)).any(),
                        f'{filename} 不能删除原地面')
                # Always use the authoritative mask rather than the imported coordinates.
                surface[meta['mask']] = edited
                changes += int(delta.sum())
                columns += len(edited)
        require(seen, '输入没有组团')
        if output is None:
            require(seen == set(self.groups), f'往返验证缺少组团 {sorted(set(self.groups)-seen)}')
            source = np.load(self.source / 'blocks.npy', mmap_mode='r', allow_pickle=False)
            require(changes == 0 and np.array_equal(self.blocks, source), '往返结果与源图不同')
            print(f'往返一致，{len(seen)} 个组团，{columns:,} 列，含共享层和地下的全图逐格相同')
        else:
            output.mkdir(parents=True, exist_ok=False)
            with (output / 'blocks.npy').open('xb') as f:
                np.save(f, self.blocks, allow_pickle=False)
            with (output / 'states.json').open('xb') as f:
                f.write((self.source / 'states.json').read_bytes())
            print(f'拼回 {len(seen)} 个组团，改动 {changes:,} 格，写入 {output}')


def modules(files):
    for path in files:
        if path.suffix.lower() == '.npz':
            yield path.name, path.read_bytes()
        else:
            require(path.suffix.lower() == '.zip', f'{path} 需要 .zip 或 .npz')
            with zipfile.ZipFile(path) as archive:
                names = [m for m in archive.infolist() if m.filename.lower().endswith('.npz')]
                require(names, f'{path} 缺少组团')
                for m in names:
                    yield f'{path.name}/{m.filename}', archive.read(m)


def main():
    parser = argparse.ArgumentParser(description='三校区建筑组团导出、拼回与往返验证')
    sub = parser.add_subparsers(dest='command', required=True)
    for command in ('export', 'verify', 'join'):
        p = sub.add_parser(command)
        p.add_argument('source', type=Path, help='含 blocks.npy 和 states.json 的底图目录')
        p.add_argument('layout', type=Path, help='含分区掩膜、索引和地块信息的目录')
        if command == 'export':
            p.add_argument('output', type=Path, help='新 ZIP 文件')
            p.add_argument('--ids', nargs='+', type=int, help='仅导出所选编号')
        else:
            if command == 'join':
                p.add_argument('output', type=Path, help='新底图目录')
            p.add_argument('files', type=Path, nargs='+', help='组团 NPZ 或 ZIP')
    args = parser.parse_args()
    try:
        campus = Campus(args.source, args.layout)
        if args.command == 'export':
            campus.export(args.output, args.ids)
        else:
            campus.stitch(args.files, getattr(args, 'output', None))
    except (ValueError, KeyError, OSError, zipfile.BadZipFile) as error:
        parser.error(str(error))


if __name__ == '__main__':
    main()
