# 九龙湖 · 铃响之前

[![十九款校园容器](art/containers/lineup.png)](art/containers/README.md)

[5K 原图](art/containers/lineup-5k.png) · [分类桶模型与离线预览](art/containers/campus_bin/README.md)

3.3 Alpha 1 [三校区](tools/triad/guide.md)在梅园南侧接入四牌楼、橘园北侧接入丁家桥。新增十二封校史来信、两处条件撤离点和可单独导出的建筑组团。[开发手册](tools/triad/README.md) · [组团编辑](tools/triad/modules.md) · [测试记录](QA/三校区-3.3A1.md)

3.2 Alpha 2 [紧凑校园](tools/fold/guide.md)使用独立存档。保留大草坪，移除其他成片林地和草地。四条穿校线长约 1,056 至 1,412 格。[制作方法](tools/fold/README.md) · [测试与限制](QA/折叠校园-3.2A2.md)

3.1 Alpha 1 新增[典藏寻访与公寓陈列](docs/wiki/05-物资与交易/15-典藏寻访.md)。在候车厅输入 `/jl`，点书架进入典藏馆。新档默认开启典藏寻访，旧档可在候车厅切换。

3.0 Alpha 1 在 2.2 基础上开放 [校园创作工坊](docs/wiki/07-社团版本与试玩/06-校园创作工坊.md)。在候车厅输入 `/jl dev`。新委托和荣誉在游戏里编辑，原始任务仍沿用原稿流程。专服准备与可选 WorldEdit 见[安装说明](tools/studio/server_zh.md)。

东南大学九龙湖校区的 Minecraft 离线单人搜打撤项目。第一卷《第七个夜晚》包含 180 封委托。3.1 版的典藏馆收录 126 件藏品，整合包共有 142 项原版进度。

[社团 Wiki](docs/wiki/00-首页.md) · [游玩说明](player.txt) · [维护手册](README_zh.md) · [3.1 测试记录](QA/典藏寻访-3.1.md) · [首测记录](QA/测试记录.md)

## 从哪里开始

| 想改什么 | 文件 |
| --- | --- |
| 任务、台词、回信和奖励 | [写信手册](story/创作手册.md)、[六份任务原稿](story/) |
| 物资、占格、价格 | [物资表](res/prizes.json)、[战利品表](res/data/seuraid/loot_table/) |
| 笔记本与算力工作站 | [玩法](docs/wiki/05-物资与交易/13-亮屏的笔记本.md)、[抽取曲线](production/TokenCurve.java)、[实现](production/CampusLab.java)、[刷新位置](res/laptop_sites.json) |
| 高级容器与展柜 | [玩法与掉落](docs/wiki/05-物资与交易/14-第十三号柜.md)、[开合和结算](production/Vaults.java)、[候选点位](res/vault_sites.json)、[建模](tools/loot/vault_art.py) |
| 对局判定、成长和公寓 | [Bell.java](production/Bell.java) |
| 行囊和委托界面 | [CargoPanel.java](production/CargoPanel.java)、[Letters.java](production/Letters.java) |
| 房间、搜刮点与室内陈设 | [点位](res/jiulong.json)、[陈设](res/interiors.json) |
| 模组版本和默认配置 | [版本清单](docs/模组版本.csv)、[发行配置快照](pack/) |
| 典藏寻访 | [物资目录](res/catalog.json)、[点位](res/container_sites.json)、[联络人](res/contacts_economy.json)、[模拟报告](docs/redesign/sim31_report.md) |

## 在本地核对内容

在仓库根目录使用 Python 3.12。第一条命令核对原稿、任务依赖与掉落来源，第二条生成离线地图。两条命令均无需安装游戏。

```powershell
python -B story/build.py --check
python -B tools/loot/atlas20.py
```

修改 `.story` 后先运行 `python -B story/build.py`，再运行上面的校验命令。提交时请一并保留生成的 `res/quests.json`。Wiki 是首测时的文档快照，文字修改不会自动改变游戏规则。

## 构建整合包

**3.3 三校区** 请按[三校区开发手册](tools/triad/README.md)使用 3.2 Alpha 2 紧凑校园底包。构建时会把 12 封校史来信追加到原有的 180 封委托中。

### 3.0 创作工坊

使用 Java 25、Minecraft 26.3、NeoForge 26.3.0.119。请在仓库外准备同版社团底包 `SEU_Bell_3.0-alpha.1_26.3.mrpack`。只更新任务时使用第一条命令。重编核心时使用第二条，还需要 JDK 25 和本机编译类路径。详见[维护手册](README_zh.md)。

```powershell
python -B team_update.py "..\SEU_Bell_3.0-alpha.1_26.3.mrpack" story01
python -B rebuild.py "..\SEU_Bell_3.0-alpha.1_26.3.mrpack" "..\classpath.txt" core01
```

两个脚本均在底包旁生成新文件，并沿用底包中的校园存档、配置与外部模组清单。`pack/` 用作版本对照，脚本不会自动将此处的修改写入新包。仓库不含世界存档、游戏客户端、外部模组 JAR 和本机类路径。

## 协作

提交修改时请注明委托或物资编号、改动原因和复测步骤。使用独立的测试世界。公开分发前请核对地图、模组和素材授权。

地理数据 © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright)，采用 [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/)。本项目为非官方校园作品。
