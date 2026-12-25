# 律动 Lab（Atelier）

「律动 Lab」是 `atelier` 实色动效库的完整 Java 示例应用（应用 ID `dev.spixed.atelier.lab`，最低支持 Android 12 / API 31）。

## 构建与安装

从仓库根目录运行：

```sh
./gradlew :atelier-lab:assembleDebug :atelier-lab:testDebugUnitTest
```

生成的安装包位于 `atelier-lab/build/outputs/apk/debug/atelier-lab-debug.apk`。

## 模块结构

本模块复用 `:lab-ui` 的实时参数编辑器，自身源码位于 `src/main/java/dev/spixed/atelier/lab/`：

| 文件 | 职责 |
| --- | --- |
| `AtelierActivity.java` | Activity 生命周期、状态保存与宽/窄屏布局协调 |
| `AtelierLab.java` / `AtelierThemeBinding.java` | 律动动效预设定义、`EditorConfig` 与 `Motion` 主题适配 |
| `AtelierUi.java` | 调色板运行时计算与通用控件构建 |
| `AtelierPages.java` / `PaletteSection.java` | 画布页、弹力页、切换响应卡片与配色页构建 |
| `AtelierDock.java` | 三档停靠面板及其宽屏分栏、滑动渐显编排 |
| `MotionPreviewController.java` | 六控件交互预览轮播、触摸中断与 3 秒倒计时恢复 |
| `PresetBook.java` | 个人配色 / 动效预设的保存、搜索、卡片预览与删除 |
| `Ink.java` / `ColorMixer.java` / `PaletteRail.java` / `Poster.java` / `Mark.java` | 配色模型、HSV 调色器、分屏对比条与 Canvas 矢量插画/图标 |
| `:lab-ui` 中的 `ResponsePlot.java` | 两个示例共用的切换响应曲线 |

## 相关文档

- 示例操作与预设详解：[Lab 示例操作指南](../docs/demo-guide.md)
- Atelier 控件接入文档：[atelier/README.md](../atelier/README.md)
- 设计规范与数学推导：[DESIGN.md](../DESIGN.md)
