# 九龙湖 · 本机创作服

给社团开发者的 Minecraft Java 26.3、NeoForge 26.3.0.119 测试环境。运行前准备 Java 25、Python 3.11 或更新版，以及社团发布的 3.0 创作版整合包。Windows 下脚本优先查看 JAVA_HOME，再检查 Minecraft 启动器自带的 Java 25 和系统路径。

## 首次安装

把脚本和可信的整合包放在同一目录，在此目录打开终端。以下命令的 `python` 可以换成电脑上对应 Python 可执行文件的路径。

```powershell
python studio_server.py setup SEU_Bell_3.0-alpha.1_26.3.mrpack
```

安装器在当前目录新建 `SEU_Studio`，从 [NeoForge 官方仓库](https://maven.neoforged.net/releases/net/neoforged/neoforge/26.3.0.119/)、Minecraft 官方服务器下载地址和整合包指定的 Modrinth 地址下载对应版本，并核对哈希。可以加 `--mods "已有客户端的mods目录"` 复用符合校验的文件。首次安装需要联网。

脚本将校园地图复制到独立的 `SEU_Studio/SEU_Bell`，导入校园核心与 14 个外部模组，跳过 Sodium 和 Xaero 世界地图。启动预检在 Minecraft 首次协议提示处停止。服务器所有者应自行阅读并决定是否同意 [Minecraft EULA](https://www.minecraft.net/eula)。只有本人同意时，才由本人在 `SEU_Studio/eula.txt` 把 `eula=false` 改为 `eula=true`。脚本不会代办此操作。手动流程见 [NeoForge 官方服务器指南](https://docs.neoforged.net/user/docs/server/)。

## 检查与启动

```powershell
python studio_server.py check
python studio_server.py run
```

启动后等控制台提示就绪。客户端导入同一版本整合包，以已登录的正版账号连接本机地址 `127.0.0.1:25586`。在服务器控制台执行 `whitelist add 玩家名` 把自己的账号加入白名单。停止服务器时使用 `stop`，等到服务进程完整退出。

创作服仅绑定本机回环地址，保留账号验证、白名单和关闭远程控制的设置。其他电脑不能直接加入。此版本没有设置公网端口、局域网共享或校内远程部署。

## 编辑和发布

- 拥有 Gamemaster 等级 2 及以上的成员可以使用 `/jl dev`。只授予项目编辑权限时，将玩家的标准 UUID 写入 `SEU_Studio/SEU_Bell/bell-studio/editors.txt`，使用 UTF-8 无 BOM 文本，每行一人，约 5 秒刷新。白名单与编辑名单分别生效。
- 只给实际需要管理服务器的成员授予 OP。发布与回退需 Admin 等级 3 及以上。可在专服控制台使用 `op 玩家名` 授予该服默认的完整 OP 权限，请限项目负责人使用。编辑名单不自动授予其他模组权限。
- 停服后完整备份 `SEU_Bell`，其中包含草稿、玩家信息与编辑历史。发布给玩家的工坊内容使用 `SEU_Bell/bell-studio/published.json`。不要把开发者 UUID、草稿、服务器设置、玩家进度或整个开发目录公开。
- 建筑与地形直接保存在地图区块中。工坊内容文件不会搬运 WorldEdit 施工产生的地形，施工前单独备份世界。

## 可选的 WorldEdit

需要大范围施工时，在首次安装命令末尾加 `--worldedit`。脚本将按锁定哈希获取 [WorldEdit 7.4.6 的 26.3 NeoForge 版本](https://modrinth.com/plugin/worldedit/version/ByRNkO83)。该版本使用 Gamemaster 等级 2 权限。普通工坊编辑者无需安装或开启此选项。WorldEdit 的方块撤销与工坊点位撤销独立。

## 排查

| 现象 | 处理 |
| --- | --- |
| 提示已有目录 | 已安装的目录用 `check` 和 `run`。需要另做测试时给每条命令追加 `--dir 另一个新目录`。不同实例不要同时占用相同端口。 |
| 预检日志以找不到服务器线程结束 | 首次未同意协议时，此版 NeoForge 会在输出官方 EULA 提示后退出。脚本会核查提示与协议文件。其他错误看 `studio-init.log` 和 `logs/latest.log`。 |
| 白名单拒绝、无法登录 | 确认客户端账号在线，控制台输入 `whitelist list` 核对成员。 |
| 提示模组清单有差异 | `studio-lock.json` 记录本次安装的模组。若要换包，请在新目录验证，旧档先备份。 |
| 内存不足 | 停服后调整 `user_jvm_args.txt` 中的最大堆内存，默认 4 GiB。服务器与客户端会各自占用内存。 |

## 给同学导出单人版本

把干净的 3.0 Alpha 1 mrpack 和本工具放在同一个目录。完成发布后运行下方命令。输出文件使用当前发布序号命名，直接导入新实例。

```powershell
python club_pack.py SEU_Bell_3.0-alpha.1_26.3.mrpack SEU_Studio/SEU_Bell/bell-studio/published.json
```

这只会加入发布的工坊内容，不会携带玩家数据和开发名单。输出目录需支持硬链接。使用 WorldEdit 或其他建筑工具改动的区块请另行准备并校对。已有玩家存档的迁移需单独测试。
