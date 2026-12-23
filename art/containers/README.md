# 校园容器

[![19 款容器](lineup.png)](lineup-5k.png)

从左到右，每款按游戏内尺寸展示一次。

| 展台 | 容器 |
| --- | --- |
| 后排 | 帆布书包、铁皮更衣柜、校级保密柜、第十三号柜、[校园分类桶](campus_bin/README.md)、木条周转箱 |
| 中排 | 讲台抽屉、校医急救箱、周年典藏匣、封条快递箱、工科工具箱、巡演器材箱 |
| 前排 | 线装档案盒、保温餐箱、机要文件箱、笔记本电脑、毕业生行李箱、科研仪器箱、训练提包 |

3.3 版已有 18 款可搜刮容器。分类桶是单独的美术样品，尚未接入游戏。

## 重新渲染

在仓库根目录用 Blender 4.4 运行以下命令，分别输出预览图和 5120 × 3000 原图到 `build/containers/`。

```powershell
blender --background --factory-startup --python-exit-code 1 --python art/containers/gallery.py -- lineup
blender --background --factory-startup --python-exit-code 1 --python art/containers/gallery.py -- lineup-5k full
```

[渲染脚本](gallery.py)读取仓库内的[方块状态](../../res/assets/seuraid/blockstates/)、[模型](../../res/assets/seuraid/models/block/)和[贴图](../../res/assets/seuraid/textures/block/)。普通容器用未搜查状态，高级容器用初始状态，笔记本亮屏。分类桶从本目录下的独立模型工程读取。调整 `compose()` 中的展台位置和角度即可重新排布。
