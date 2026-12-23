# 建筑组团协作

在仓库根目录使用 Python 3.12 和 NumPy。下面假定 `build/triad/after` 内有同版的 `blocks.npy`、`states.json`，`build/triad/modules` 内有 `分区.npy`、`分区索引.json` 和 `地块.json`。复核拆除前的底图时把 `after` 换为 `before`。

## 导出与核对

```powershell
python tools/triad/modules.py export build/triad/after build/triad/modules groups.zip
python tools/triad/modules.py verify build/triad/after build/triad/modules groups.zip
```

`verify` 把全部组团在内存中拼回，逐格核对全图，包含共享层和地下。对原始导出包运行一次即可。只给某位同学分发指定组团时，另起一个文件名，在导出命令末尾加 `--ids 102 103`。组团编号以包内 `分区索引.json` 为准。

## 编辑

解压对应的 `编号.npz`，仅改 `volume`。每行是一列方块，依次对应 Y64 至 Y239。世界坐标由掩膜按 Z、X 顺序给出。下例给四牌楼内一处未锁定的平地换铺装。

```python
import numpy as np

with np.load("102.npz", allow_pickle=False) as f:
    part = dict(f)
x0, z0, x1, z1 = part["bounds"]
dz, dx = np.nonzero(part["mask"])
x, z = dx + x0, dz + z0
v = part["volume"]
palette = list(part["states"])
free = ~part["locked"] & (v[:, 0] == palette.index("smooth_stone")) & (v[:, 1:4] == 0).all(1)
if not free.any():
    raise ValueError("本组团没有符合条件的平地")
row = np.flatnonzero(free)[0]
print(int(x[row]), 64, int(z[row]))
v[row, 0] = palette.index("stone_bricks")
np.savez_compressed("courtyard.npz", **part)
```

0 号共享层留在底图。工具锁定一格接缝、道路与水面、门口周围五格见方以及已有搜刮容器列。保留原方块表和地基，新增容器、任务、路径需在地图构建时另行登记。

## 拼回

```powershell
python tools/triad/modules.py join build/triad/after build/triad/modules build/triad/joined courtyard.npz 103.npz
```

可混用 NPZ 和 ZIP，每个组团只提交一次。只传有改动的文件也可以。工具会核对源组团内容和边界，遇到同一区域已被改动时需从最新底图重新导出。输出目录必须为新目录，内含一份完整的方块数组和方块表。该目录用于后续重新寻路和打包，不能直接放入游戏存档。

## 从组团生成独立试玩包

完成一次 [3.3 构建](README.md) 后，可以直接提交改过的组团。工具在新目录中完成拼接、校验、重新寻路和打包，无需手动执行 join。

```powershell
python -B tools/triad/reassemble.py SEU_Bell_3.2-alpha.2_Fold_26.3.mrpack cp.txt build/triad build/club-test courtyard.npz 103.npz
```

这个命令适合在当前方块表中调整铺装、建筑和装饰。变更任务、地块边界、楼梯或刷新点时，请同时维护构建脚本里的相应配置和测试，再完整构建。对局内的交互点编辑请使用 /jl dev。
