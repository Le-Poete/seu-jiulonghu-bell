# 3.2 Alpha 2 紧凑校园

[试玩说明](guide.md)　·　[测试与限制](../../QA/折叠校园-3.2A2.md)

本分支保留 3.1 的原始地图坐标。发行时从 3.1 Alpha 1 干净底包生成一套独立的新世界和匹配的 JAR。不要用仓库根目录的 rebuild.py 构建折叠版。3.1 的实例、存档和工坊点位请保留在原处。

## 复现

从仓库根目录执行。使用 Java 25 JDK、Python 3.12、NumPy、SciPy、nbtlib 和 Pillow。cp.txt 与根目录构建工具使用相同格式，内含当前机器可用的 Minecraft 26.3、NeoForge 26.3.0.119 和配套模组编译类路径。输出采用新的独立目录，建议预留 8 GB 磁盘和 8 GB 空闲内存。

```powershell
python -B tools/fold/build.py SEU_Bell_3.1-alpha.1_26.3.mrpack cp.txt build/cut
```

输出目录包含整合包和世界压缩包。地图存档在整合包内已配齐。nav 目录另有逐格路径、可行走矩阵、距离、坐标原点及物资点位检查。原地图及其来源说明由底包提供。制作流程沿用原地图数据署名与许可。

需要生成前后对照时，另取版本 143ad67 按其说明构建上一版至 build/fold32。然后在新版仓库执行下列命令，生成交互路线图 atlas.html 和同比例并排图 compare.html。两图使用各自的 nav/surface.npy 和方块表。整合包构建可跳过此步骤。

```powershell
python -B tools/fold/atlas.py build/cut build/fold32
```

## 调整空间

- 在 mesh.py 的 AX 和 AZ 修改分段压缩幅度。在 bend 调整街区的偏斜和错位。在 masks 中把机关注明为整体平移区。每个受保护的地表列必须独立、完整保留。
- anvil.py 按 26.3 Anvil 格式重写区块。Y 低于 48 的原区块数据留在同一坐标，保留地下候车厅和公寓。scenery.py 负责大草坪停摆钟和折影桥。新增景观时避开保护区。
- districts.py 保持大草坪、桥和图书馆的坐标。以楼体和关联点位组成相连区域，按 shift 整体移动。落点被占用时，在附近找能容纳完整区域和边距的位置。新边界外延伸为水面。streets.json 统计新地块和街道设施。
- points.py 将原始物品索引和关联数据变换到新坐标，更新地图手册。route.py 重建所有步行线和沿路巡逻点。library.py 检查二楼。build.py 把计算结果存入发行资源 fold.json，供游戏读取。
- 修改游戏内委托原稿后，按原有流程更新 res/quests.json 并重新执行上方构建命令。对局中创建的工坊任务可从 3.2 Alpha 2 世界的 bell-studio/published.json 通过 tools/studio/club_pack.py 打入干净 3.2 Alpha 2 整合包。若只收到单独的发布文件，请向作者核对坐标版本。

## 现场复测

地图改动后请另建全新的测试世界。QA/src/TestFold.java 仅用于测试实例，使用同包临时测试入口挂接到 Bell 构造函数。该测试会主动出击、跳转、取景和结算。QA/src/TestGallery.java 和 QA/src/TestStudio.java 同样只用于一次性测试世界。发行包不包含这些入口。
