# 发布内容与第三方资源

Prism、Motion、两个可选 KTX 模块、两个示例应用、共享示例编辑器模块及内部验证模块的项目源码和文档均采用 MIT 许可证。两个 Java 核心库各自生成一个 AAR，运行时仅依赖 Android 平台（空安全注解仅在 `compileOnly` 阶段使用）。两个 KTX 扩展分别生成 AAR，依赖对应的 Java 核心库和 Kotlin 标准库。[MIT 许可证](LICENSE)

## 模块与资源

| 模块 | 用途 | 随模块分发的绘制资源 |
| --- | --- | --- |
| `prism` | 玻璃材质与交互控件 | `prism/src/main/res/raw/` 下的五个 AGSL 文件 |
| `atelier` | 实色控件与交互动效 | 使用 Android Canvas 绘制表面、指示器和液滴 |
| `prism-ktx` | Prism 材质、组件和动效主题的 Kotlin 扩展 | 仅提供 Kotlin 函数 |
| `atelier-ktx` | Atelier 组件和动效主题的 Kotlin 扩展 | 仅提供 Kotlin 函数 |
| `lab-ui` | 两个示例应用共用的实时参数编辑器模块（不随核心库分发） | 仅使用 Android 标准视图绘制 |
| `studio` | Prism 示例「澄湖 Lab」 | 湖景照片 `alpine.jpg`、启动图标 `lake_mark.xml`，以及用 Canvas 绘制的图案和图标 |
| `atelier-lab` | Atelier 示例「律动 Lab」 | 启动图标 `sunrise.xml`，以及用 Canvas 绘制的场景和图标 |
| `kotlin-smoke` | 内部编译和互操作测试，供项目验证使用 | 无绘制资源 |

两个示例均使用 Android 系统字体。湖景照片仅用于「澄湖 Lab」示例。

## 湖景照片

「澄湖 Lab」使用 Unsplash 的湖景照片作为页面背景和局部预览图。根据 Unsplash License，直接出售照片前须对其作实质性修改，也不得汇集照片来建立类似或与 Unsplash 竞争的服务。[图片源文件](https://images.unsplash.com/photo-1470770841072-f978cf4d019e?w=2700&q=91&fit=max&fm=jpg) · [Unsplash License](https://unsplash.com/license)

- 文件路径为 `studio/src/main/res/drawable-nodpi/alpine.jpg`，尺寸为 2700 × 1800 像素。
- 仓库内文件的 SHA-256 为 `bb1a44a10fd20cd7905f47e843364b5276dda31f09e72e8b6255897b4ac93ebc`。
- JPEG 内嵌的 sRGB 色彩配置文件保留了版权标记 `Copyright (c) 1998 Hewlett-Packard Company`。

## 组件库的构建内容

为使 `prism` 与 `atelier` 各自成为自包含 AAR 且能在同一应用中同时引入，Prism 在构建期（`prepareMainControllers` / `prepareTestControllers`）从 `atelier/src/main/java/dev/spixed/atelier/` 显式生成以下 **24 个共享类**到 `dev.spixed.prism` 包（每个生成文件顶部均写入 `@Generated` 源路径与 SHA-256 注释，并生成 `SOURCE_MANIFEST` 清单，由 `:prism:verifySharedSources` 校验完整性）：

- **核心与主题（7）**：`ComponentTheme`、`MotionTheme`、`MotionSpec`、`PressMotion`、`ButtonLift`、`Spring`、`Track`
- **基础控件（5）**：`ChoiceRail`、`Dock`、`DropRail`、`LensButton`、`Level`
- **浮层与表单控件（12）**：`Overlay`、`Flyout`、`FormSheet`、`InputPrompt`、`OptionRow`、`EntryField`、`CodeField`、`Notice`、`ProgressRing`、`CardStack`、`CollapsingTitle`、`CollapsiblePane`

两个模块各自独立实现 `Pane`、`RailBase` 和 `DropPainter`。两库均从 `atelier/src/shared/res/` 打包返回、清空、折叠状态和验证码输入的中英文文案。[共享源码构建配置](prism/build.gradle)

两个示例应用直接通过 `implementation project(':lab-ui')` 共享编辑器界面与参数帮助（`dev.spixed.labui`），不再在构建期复制示例源码。编辑器与示例照片均只随示例应用分发。

Prism 在运行时计算玻璃轮廓和折射位移。[着色器目录](prism/src/main/res/raw/)

| 文件 | 用途 |
| --- | --- |
| `prism_optic.agsl` | 计算轮廓、折射和边缘光照 |
| `prism_pyramid.agsl` | 多级降采样和升采样 |
| `prism_focus.agsl` | 图片、顶栏和底栏的分轴渐变模糊 |
| `prism_grade.agsl` | 线性色彩处理 |
| `prism_drops.agsl` | 液滴轮廓融合 |

## 构建工具与依赖

构建目标为 Java 17，使用 Android SDK Platform 35、Build Tools 35.0.0、内置 Gradle Wrapper **8.13**（含官方 SHA-256 校验）和 Android Gradle Plugin 8.13.2。两个 KTX 模块和内部验证模块使用 Kotlin Android 插件。空安全注解仅通过 `compileOnly` 引入，JUnit 和 Robolectric 仅通过 `testImplementation` 引入。

| 依赖 | 作用域 | 用途 | 许可证 |
| --- | --- | --- | --- |
| `androidx.annotation:annotation:1.9.1` | `compileOnly` | 公开 Java API 的 `@NonNull` / `@Nullable` 契约注解（零运行时依赖） | [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) |
| `org.jetbrains.kotlin.android` 2.3.20 | 构建插件 | Kotlin Gradle 构建插件 | [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) |
| `org.jetbrains.kotlin:kotlin-stdlib:2.3.20` | KTX 运行时 | Kotlin 标准库 | [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) |
| `org.jetbrains:annotations:13.0` | KTX 传递依赖 | Kotlin 标准库的传递依赖 | [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) |
| `junit:junit:4.13.2` | `testImplementation` | 单元测试 | [Eclipse Public License 1.0](https://www.eclipse.org/legal/epl-v10.html) |
| `org.robolectric:robolectric:4.14.1` | `testImplementation` | 在 JVM 中测试 Android 组件 | [MIT License](https://opensource.org/licenses/MIT) |

湖景照片、注解与 Kotlin 工具/标准库、测试依赖各自适用上文列出的许可。
