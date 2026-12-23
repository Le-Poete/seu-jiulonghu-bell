# 校园分类桶

![未搜查和已搜查](pair.png)

[下载离线预览](campus_bin.html?raw=1) · [Blender 工程](product/campus_bin.blend) · [实机对比](in-game.png) · [像素贴图](product/assets/seuraid/textures/block/campus_bin.png)

保存 HTML 到本地后用浏览器打开。拖动旋转，滚轮缩放，点击底部按钮查看抽屉行程。两套游戏模型均为静态外观，尚未接入地图刷新、搜索与掉落。

| 状态 | Blockbench | GLB | Java 模型 |
| --- | --- | --- | --- |
| 未搜查 | [金色锁扣](product/campus_bin.bbmodel) | [收起](product/campus_bin.glb) | [campus_bin](product/assets/seuraid/models/block/campus_bin.json) |
| 已搜查 | [灰色锁扣](product/campus_bin_checked.bbmodel) | [拉出](product/campus_bin_checked.glb) | [campus_bin_checked](product/assets/seuraid/models/block/campus_bin_checked.json) |

两份工程各含 79 个长方体和 9 个分组，共用 256 × 256 贴图。模型正面朝北，抽屉和内胆分别在第 07、08 组，沿 Z 轴一起移动 −3.18 个模型单位。

## 游戏预览

将本目录的 `product` 文件夹复制到 Minecraft Java 26.3 测试实例的 `resourcepacks`，也可使用下方命令生成的 `BinPreview.zip`。启用其中一个资源包后，在允许命令的测试世界中运行以下指令。

```mcfunction
/give @s minecraft:paper[minecraft:item_model="seuraid:campus_bin"]
/give @s minecraft:paper[minecraft:item_model="seuraid:campus_bin_checked"]
```

## 从源文件生成

先保存手工修改。以下命令在本目录运行，会重新生成同名文件。使用 Python 3.12 标准库和 Blender 4.4。

```powershell
python -B model.py
python -B viewer.py
blender --background --factory-startup --python-exit-code 1 --python studio.py
blender --background --factory-startup product/campus_bin.blend --python-exit-code 1 --python portable.py
python -B check.py
```
