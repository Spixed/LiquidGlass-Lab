# 澄湖 Lab（Studio）

「澄湖 Lab」是 `prism` 液态玻璃材质库的完整 Java 示例应用（应用 ID `dev.spixed.lakestudio.lab`，最低支持 Android 13 / API 33）。

## 构建与安装

从仓库根目录运行：

```sh
./gradlew :studio:assembleDebug :studio:testDebugUnitTest
```

生成的安装包位于 `studio/build/outputs/apk/debug/studio-debug.apk`。

## 模块结构

本模块复用 `:lab-ui` 的实时参数编辑器，自身源码位于 `src/main/java/dev/spixed/lakestudio/`：

| 文件 | 职责 |
| --- | --- |
| `StudioActivity.java` | Activity 生命周期、滚动联动、`BarTone` 明暗采样与状态管理 |
| `StudioLab.java` / `StudioThemeBinding.java` | 光学 13 通道编辑、`GlassTuning` 组装、五套玻璃预设与 `Prism` 适配 |
| `StudioEditorPanel.java` / `StudioPreview.java` / `StudioPresets.java` | 玻璃编辑面板、交互预览、轮播设置与个人主题管理 |
| `StudioUi.java` | 玻璃卡片、按钮、照片视口与通用布局工厂 |
| `StudioPages.java` | 探索页、动效页（含原图渐变对比与菜单/表单衔接）与材质页构建 |
| `StudioDockHelper.java` | 构建三档面板，为三档面板、表单与输入浮层提供 `PixelCopy` 快照和超时回退 |
| `Landscape.java` / `Symbol.java` | 动态湖景/网格/条纹背景与矢量图标绘制 |

## 相关文档

- 示例操作与预设详解：[Lab 示例操作指南](../docs/demo-guide.md)
- Prism 材质与渲染指南：[docs/prism-material.md](../docs/prism-material.md)
- 滚动底栏与快照组合示例：[docs/recipes.md](../docs/recipes.md)
- 设计规范与数学推导：[DESIGN.md](../DESIGN.md)
