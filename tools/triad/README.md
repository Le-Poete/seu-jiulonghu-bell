# 三校区开发手册

[游玩指南](guide.md) · [组团编辑](modules.md) · [验收记录](../../QA/三校区-3.3A1.md)

本版读取 3.2 Alpha 2 紧凑校园，在新目录组装单独的 3.3 Alpha 1 世界。原图含 © OpenStreetMap contributors 的数据，保留原作者说明及 [ODbL 来源](https://www.openstreetmap.org/copyright)。新校区布局和室内按游戏尺度创作。地标资料参考[四牌楼校区](https://seuaa.seu.edu.cn/2023/1228/c51495a477423/pagem.htm)、[大礼堂](https://zcc.seu.edu.cn/2009/1031/c4631a43224/page.htm)及[医学院楼宇名称](https://med.seu.edu.cn/34335/list.htm)。

## 构建

在仓库根目录运行。需要 Java 25 JDK、Python 3.12、NumPy、SciPy、Pillow 和 nbtlib。cp.txt 与 [3.2 构建环境](../fold/README.md) 一致，填写本机 26.3、NeoForge 26.3.0.119 和模组编译类路径。请给每版分配单独的构建目录。

```powershell
python -B tools/triad/release.py SEU_Bell_3.2-alpha.2_Fold_26.3.mrpack cp.txt build/triad
python -B tools/triad/modules.py export build/triad/after build/triad/modules groups.zip
python -B tools/triad/modules.py verify build/triad/after build/triad/modules groups.zip
```

联机协作编辑以源文件或组团为单位。实际发行仍为离线单人。用 [工坊](../studio/club_pack.py) 打包局内编辑内容时，选择同版本干净底包与同版存档的 bell-studio/published.json。

## 五步流水线

1. inventory.py 从实际区块读取楼体轮廓、顶面用材和上部单元。inventory 目录保存拆前清单，built 保存新图清单。HTML 双击即可查看。编号基于各版各自的轮廓，跨版本请核对坐标和组团号。
2. districts33.py 保存原楼体并留出 M102、M103。只改动选区内 Y64 及以上，其他区域和地下候车厅、公寓原样保留。对超出边界的连接、现有路标和主线点位进行断言。
3. 共用层 0 保留穿校路和活动路线。施工边界依据相连的结构列、组团距离和保留带划分。三处旧任务中心落在共享层，详见组团对照表。门口和边界的锁定规则见 modules.py。
4. sipailou.py 和 dingjiaqiao.py 依次建造。masonry.py 的内部函数采用 X、Z、Y 参数顺序。blocks.npy 的下标顺序为 Z、X、Y，原点对应 X −704、Z −512、Y 48。方块索引为 uint8。配套 states.json 按同一份数据解码，不能混用不同版本的调色板。
5. play.py 安装搜刮、交互、敌人和路线。story.py 追加委托、手册与进度。world.py 写入改动区块、迁移 Lootr 方块实体并逐格回读。access.py 检查多层通路。源码根目录的 3.1 原稿仍作为旧版本来源，3.3 实际资源仅在构建时合成。

## 常用文件

| 要修改的内容 | 入口 |
|---|---|
| 地标、灯光、立面、楼层 | sipailou.py、dingjiaqiao.py |
| 掩膜、固定门口 | districts33.py 的 S、D、DOORS、mask 和 inside |
| 区域任务、标牌和搜刮 | play.py 的 ROOMS、EXITS、install |
| 校史来信、调查物和结局 | story.py 的 CHAPTERS、HINTS |
| 条件出口选择与委托判定 | production/Bell.java |
| 单人客户端回归 | QA/src/TestTriad.java、QA/src/TestLetters33.java |

新增建筑时同步维护 access.py 中的楼层样本、楼梯、通廊和期望数量。移走已有容器还要同步来源索引、关联容器与方块实体。地图从发布包导入干净实例，客户端测试类只在隔离测试目录编译。
