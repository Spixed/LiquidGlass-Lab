# LiquidGlass Lab

面向 Android Views 的两套独立 Java 核心库（运行时零第三方依赖），各配一个可选的 Kotlin DSL 扩展（KTX）与可独立安装的 Lab 示例应用。

| 库 | 最低系统 | 包名 | 示例应用（独立 `.lab` ID） | 渲染方式 |
| --- | --- | --- | --- | --- |
| **`prism`** | Android 13（API 33） | `dev.spixed.prism` | [澄湖 Lab](studio/README.md) `dev.spixed.lakestudio.lab` | `RenderNode` + AGSL 实时背景采样、折射、漫射模糊、按压光斑与自适应明暗取色（需硬件加速） |
| **`atelier`** | Android 12（API 31） | `dev.spixed.atelier` | [律动 Lab](atelier-lab/README.md) `dev.spixed.atelier.lab` | Canvas 实色填充、压边与路径形变，与 `prism` 共享同一套触摸、弹簧与主题控制器 |

两套核心库均打包为自包含 AAR，可单独引入，也可在同一应用中共存（共存时 `minSdk ≥ 33`）。公开 Java API 已标注 `@NonNull` / `@Nullable`，Kotlin 可直接获得空安全类型推断。

---

## 3 分钟快速开始

需要 JDK 17 与 Android SDK Platform 35（配置 `ANDROID_HOME`）。仓库内置 **Gradle 8.13 Wrapper**（已固定 SHA-256 校验和），在根目录直接执行：

```sh
# Linux / macOS（Windows 使用 gradlew.bat）
./gradlew :studio:assembleDebug :atelier-lab:assembleDebug
./gradlew :prism:assembleRelease :atelier:assembleRelease :prism-ktx:assembleRelease :atelier-ktx:assembleRelease
./gradlew check testDebugUnitTest lintRelease
```

主要构建产物（均位于各模块 `build/` 目录，不入库）：
- 示例 APK：`studio/build/outputs/apk/debug/studio-debug.apk`、`atelier-lab/build/outputs/apk/debug/atelier-lab-debug.apk`
- 核心 AAR：`prism/build/outputs/aar/prism-release.aar`、`atelier/build/outputs/aar/atelier-release.aar`
- KTX AAR：`prism-ktx/build/outputs/aar/prism-ktx-release.aar`、`atelier-ktx/build/outputs/aar/atelier-ktx-release.aar`

### 最小代码片段（Prism + Kotlin KTX）

```kotlin
val glass = GlassStyle(60, resources.configuration.isNightModeActive, true, false)
val ui = componentTheme {
    set(ComponentTheme.Key.RAIL_HEIGHT, 68f)
    motion(motionTheme {
        scale(1.1)
        override(MotionTheme.Role.SELECT, 18.0, .8)
    })
}
val tabs = ChoiceRail(this, "附近", "收藏").apply {
    applyTheme(ui)
    material(glass.forRole(GlassStyle.Role.SEGMENTS))
}
stage.addView(tabs, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
```

完整 Java / Kotlin 接入、本地 AAR 配置与类型约定见 [快速上手与集成指南](docs/getting-started.md)。

---

## 文档导航

> `DESIGN.md` 是全部默认数值、公式、范围与验收边界的**唯一事实来源**；其余文档只做任务导向说明，不重复维护参数表。

| 文档 | 内容 |
| --- | --- |
| [docs/getting-started.md](docs/getting-started.md) | 环境要求、`./gradlew` 构建、依赖矩阵、Java / Kotlin 接入与空安全约定 |
| [docs/prism-material.md](docs/prism-material.md) | `Stage`、`Pane`、`GlassStyle`、`Optics`、`GlassTuning`、`TopFade` / `BottomFade` / `BarTone` 与双库差异 |
| [docs/motion-components.md](docs/motion-components.md) | `ChoiceRail`、`Level`、`DropRail`、`LensButton`、`Dock`、菜单/表单/卡片/提示等全部控件用法 |
| [docs/theming.md](docs/theming.md) | `MotionTheme`、`ComponentTheme`、`isPrismOnly()` 元数据、构造期约束与线程模型 |
| [docs/recipes.md](docs/recipes.md) | 滚动自适应底栏、`Pane.underlay`、`PixelCopy` 面板快照、菜单衔接表单与自定义光学曲线 |
| [docs/demo-guide.md](docs/demo-guide.md) | 澄湖 Lab 与律动 Lab 操作说明、调参编辑器与个人预设管理 |
| [DESIGN.md](DESIGN.md) | 完整数学模型、曲线与弹簧推导、全部 `ComponentTheme.Key` / `Color` 默认值与自动化验证边界 |
| [ORIGIN.md](ORIGIN.md) | 模块清单、共享源生成机制、第三方资源与许可证详情 |

### 模块入口

- 核心库：[Atelier 模块](atelier/README.md) · [Prism KTX](prism-ktx/README.md) · [Atelier KTX](atelier-ktx/README.md)
- 示例应用：[澄湖 Lab（studio）](studio/README.md) · [律动 Lab（atelier-lab）](atelier-lab/README.md) · 共享编辑器模块 `lab-ui`
- 互操作验证：`kotlin-smoke`（[源码](kotlin-smoke/src/main/kotlin/dev/spixed/smoke/) · [测试](kotlin-smoke/src/test/kotlin/dev/spixed/smoke/)）

---

## 架构与验证边界

- **共享交互控制器**：`atelier/src/main/java/dev/spixed/atelier/` 维护 24 个共享控件与主题类；`prism` 在构建期按分组清单生成到 `dev.spixed.prism`（带 `@Generated` 头注释与 SHA-256 `SOURCE_MANIFEST`），并由 `:prism:verifySharedSources` 校验零漂移。修改手势或主题模型时只需编辑 `atelier`。
- **共享示例编辑器**：两个 Lab 示例共同依赖真实库模块 `:lab-ui`（不进入核心库 AAR），通过 `ThemeBinding` 隔离 `atelier` 与 `prism` 的具体类型。
- **验证边界**：单元测试覆盖手势打断、弹簧数值、着色器绑定、RenderNode 录制、Kotlin 互操作与示例交互流程；真实设备的 GPU 合成、帧率与线性马达触觉仍需真机验收（见 [DESIGN.md 第 10.3 节](DESIGN.md#103-视觉回归与实机验收边界)）。

## 许可证

项目源码与文档采用 MIT 许可证。「澄湖」示例照片适用 Unsplash License。[MIT 许可证](LICENSE) · [第三方资源与依赖](ORIGIN.md)
