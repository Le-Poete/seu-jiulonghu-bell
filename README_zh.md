# 九龙湖 · 铃响之前　3.1 Alpha 1 社团维护

3.1 Alpha 1 新增[典藏寻访与公寓陈列](docs/wiki/05-物资与交易/15-典藏寻访.md)。在候车厅输入 `/jl`，点书架进入典藏馆。新档默认开启典藏寻访，旧档可在候车厅切换。

3.0 Alpha 1 在 2.2 基础上开放 [校园创作工坊](docs/wiki/07-社团版本与试玩/06-校园创作工坊.md)。在候车厅输入 `/jl dev`。新委托和荣誉在游戏里编辑，原始任务仍沿用原稿流程。专服准备与可选 WorldEdit 见[安装说明](tools/studio/server_zh.md)。

本卷面向离线单人和独立新档。正式实例使用 Java 25、Minecraft 26.3、NeoForge 26.3.0.119。以发给玩家的 3.1 Alpha 1 mrpack 为底包。保留一份只读副本，每次改版在新的实例中测试。

## 第十三号柜

[箱柜、封存和陈列](docs/wiki/05-物资与交易/14-第十三号柜.md)的掉落率、时间与奖励见 production/Vaults.java。前四类可导航，隐藏点位请留给玩家自己探索。物资 292 至 316 可入册。317 为局内封存凭证，只在成功撤离时兑换一次，禁止放入掉落池。五种微缩模型的原版进度在 res/data/seuraid/advancement/found 下。

保留 res/vault_sites.json 点位顺序。对局存档通过点位序号和箱子序号保留剩余物资，调整已有点位请先结束旧对局。使用 Python 3.12 和 Pillow 校验资源。点位工具还需要 nbtlib、NumPy、SciPy 和一份原始校园发行包。

```powershell
python -B tools/loot/vault_art.py --check
python -B tools/loot/vault_items.py --check
python -B tools/loot/vault_sites.py ".\SEU_Bell_3.1-alpha.1_26.3.mrpack" --check
```

运行 python -B tools/loot/viewer/build.py 可从模型和贴图重新生成单文件展台。切换到 tools/loot/viewer 后运行 node test.cjs 可用 Playwright 离线核验。截图保存在当前目录。

## 笔记本和工作站

- 用 2.0、2.1、2.1.1 或 2.2 原始整合包运行 rebuild.py 可重编 3.0 Alpha 1。单改基础来信的 team_update.py 只接收 3.0 Alpha 1。
- [玩法说明](docs/wiki/05-物资与交易/13-亮屏的笔记本.md)列出了公开规则。课题、刷新数、额外掉落率和 GPU 速度见 production/CampusLab.java。Token 抽取与估价见 production/TokenCurve.java。独立回归可用 javac -encoding utf8 -d build production/TokenCurve.java QA/src/TokenCurveTest.java 和 java -cp build seu.TokenCurveTest。修改额度或名称后需同步更新说明与物品故事。
- 候选桌面由 tools/loot/laptop_sites.py 配合 2.0 原始发行包生成，使用 --check 只核验。桌面与普通物资点均须保持顺序。修改点位后请勿直接替换正在出击的世界。2.1 沿用 schema 20，新增 lab 字段。升级前完整备份。
- 先运行旧物资生成脚本，再用 tools/loot/laptop_art.py 生成 280 到 291 的数据、模型和贴图。tools/compute_honors.py 生成第十一组成就。QA/src/TestClient.java 只供独立测试，不能编入发行 JAR。

## 只改来信、任务和奖励

1. 将维护包解压到可写目录，保持目录结构。使用 Python 3.12，以下命令均在解压目录运行。
2. 阅读 [创作手册](story/创作手册.md)。六份 story 原稿按 UTF-8 保存，避免改变任务编号、前置、回信有无和先后顺序。
3. 运行下方命令。最后一项为自拟的修订号。脚本校验数量、掉落表、房间、物品和任务结构，将新文件写到输入包旁边，不覆盖底包或已有修订版。

```powershell
python -B story/build.py
python -B story/build.py --check
python -B team_update.py ".\SEU_Bell_3.1-alpha.1_26.3.mrpack" club01
```

脚本只修改内置模组的 quests.json 及整合包修订号。已有玩家的任务依据 ID 保存。变更已完成任务不会补发奖励。路线审计使用 terrain 中的地表掩码，实际改造地形后需重算。

## 维护核心模组

production 下包含与发行 JAR 一致的二十五份 Java 源文件和模组声明。res 是完整资源根目录。修改 Java、图标、建筑点位或原生进度后，使用 rebuild.py 构建新核心。需要 JDK 25 的 javac 以及一份使用分号分隔的 Windows 编译类路径文件，内容依次包括 NeoForge 安装器生成的 26.3.0.119 patched 客户端、对应 NeoForge universal、运行库、原 16 个外部模组。不要把旧版核心或试装枪械模组放入类路径。游戏客户端与外部 JAR 不随维护包再次分发。

```powershell
python -B rebuild.py ".\SEU_Bell_3.1-alpha.1_26.3.mrpack" ".\classpath.txt" club02
```

rebuild.py 从原始包继承世界和 16 项外部依赖，更新核心模组、世界显示版本与游玩说明，并写入独立版本号。它会保留可直接编译的 Java 源码。若需修改校园地形，在独立的空白测试档编辑，在新版本中替换整份新档。不要把测试玩家、已开始的对局、world lock、日志或私人展柜一并分发。

## 内容和存档

- res/jiulong.json 是校区点位表。原始 602 个容器保持索引顺序，新增部分按附近区块首次加载生成。interiors.json 只在空气处放置陈设。修改前检查重叠、走廊净宽和可达性。
- res/prizes.json 与贴图、模型、物品定义和掉落表按物资编号关联。新增编号只在尾部追加。组任务沿用原有八个来源池，界面展示的十个物资品类独立于来源。保留 32 号一卡通、115 号金印、118 至 123 号行动奖品，以及 124 至 139 号医疗用品。
- 本卷的安全箱授权写在 caseRight。活动容量只预留，未实现限量核验。3×4 不得接入同名随机事件。
- 稀有物资的 bell_serial、bell_place、bell_raid 分别存放实例号、来源、局次。拾光册记录首次带出。展位实物在玩家持久数据中，独立于 bell-progress.json。全套世界目录需一起备份和恢复。bell-previous.json 只供排错，不能单独还原资产。
- res/data/seuraid/advancement 是原版进度。触发与结算在核心内。tools/honors.py 按当前版本生成 JSON 与触发代码片段。更改后将该代码片段同步到 production/Bell.java 的相应方法再编译。
- QA 目录内是独立测试源码和用例摘要。仅供开发参考，禁止并入发行核心。测试包含传送、设置任务状态、修改装备和自动退出，不能在玩家档运行。

## 发版前

每次用空档确认开信、回信、死亡、超时、重复结算、卡片消耗、满包展柜、进度页、暂停续玩与任务奖励。对 Java 改动需加测短途与长途路线、另存退出恢复、首领结算、珍贵物品编号。首次发给社员前使用独立目录，确认原地图署名仍在，公开分发前核对校图和各模组的授权。


## 校园与物资工具

- 在维护包根目录运行 python -B tools/loot/atlas20.py 会重建独立互动地图，写入 tools/loot/校园地图.html。内容调整后同步替换玩家指南旁的地图文件，保持文件名为九龙湖校园地图_2.0.html。
- 物资工具依赖 Python 3.12、NumPy、SciPy、Pillow 和 nbtlib。sim20.py 用于重新计算估值和图鉴，icons20.py 生成新增物资图标。catalog20.py 从旧版基表重建物资表，会覆盖现有修改，请只在副本中运行。
- sites20.py 需要先从 2.0 mrpack 拷贝 overrides/saves/SEU_Bell 至维护包根目录下的 stage/saves/SEU_Bell。它按 terrain 下保留的原始坐标和地表数据生成新房间与点位。不要将玩家存档用于制图。
- 维护包中保留的是 2.0 校园局部改造与规则，不含原始校园从零建造的工程。更新包生成器沿用完整 mrpack 内的校园地形。


## 典藏维护

`res/gallery_ids.json` 固定新增物品的存档编号。保留 0–317，318–442 为 125 件常规藏品，443–484 为新补给、门卡和零件。后续请保持次序，新增物品向后追加，并同步更新编号范围。图鉴第 126 项沿用原有奖章 291。点位见 `res/container_sites.json`，服内设置与回退仍使用原来的工坊流程。

在本地运行 `python -B tools/loot/verify_v2.py` 核对表格，`python -B tools/loot/test_sim31.py` 核对仿真规则。经济模拟结果见[抽样报告](docs/redesign/sim31_report.md)。通行卡回收价按剩余次数计算。联系人用点数抵扣后若需补差额，会在确认页标出。

构建示例使用 3.0 Alpha 1 原始底包、Java 25 和本地依赖清单。

```powershell
python -B rebuild.py ".\SEU_Bell_3.0-alpha.1_26.3.mrpack" ".\classpath.txt" 26.3
```
