# 快速上手与集成指南

本文涵盖环境准备、Gradle Wrapper 构建命令、Java / Kotlin 接入方式、KTX 依赖组合及跨语言类型约定。

## 1. 环境要求与构建

| 项目 | 版本 / 要求 |
| --- | --- |
| JDK | JDK 17（编译目标 Java 17 / JVM 17） |
| Gradle | **8.13**（仓库自带 Wrapper，已校验 SHA-256，无需手动安装） |
| Android SDK | `compileSdk 35`、Build Tools `35.0.0`，需配置 `ANDROID_HOME` |
| AGP / Kotlin | AGP `8.13.2`、Kotlin `2.3.20` |
| 最低系统版本 | `atelier` / `atelier-ktx`：**API 31**（Android 12）；`prism` / `prism-ktx`：**API 33**（Android 13） |

首次构建会从 Google Maven、Maven Central 与 Gradle 插件仓库解析依赖。从仓库根目录执行：

```sh
# Linux / macOS（Windows 请将 ./gradlew 替换为 gradlew.bat）
./gradlew :studio:assembleDebug :prism:assembleRelease
./gradlew :atelier-lab:assembleDebug :atelier:assembleRelease
./gradlew :prism-ktx:assembleRelease :atelier-ktx:assembleRelease
./gradlew check testDebugUnitTest lintRelease
```

### 常见构建产物路径

构建产物统一位于各模块的 `build/` 目录，不纳入版本控制：

| 产物 | 路径 | 说明 |
| --- | --- | --- |
| Prism 核心库 | `prism/build/outputs/aar/prism-release.aar` | 仅依赖 Android 平台（运行时无第三方库） |
| Atelier 核心库 | `atelier/build/outputs/aar/atelier-release.aar` | 仅依赖 Android 平台（运行时无第三方库） |
| Prism KTX | `prism-ktx/build/outputs/aar/prism-ktx-release.aar` | 可选 Kotlin DSL 扩展 |
| Atelier KTX | `atelier-ktx/build/outputs/aar/atelier-ktx-release.aar` | 可选 Kotlin DSL 扩展 |
| 澄湖 Lab 示例 | `studio/build/outputs/apk/debug/studio-debug.apk` | 应用 ID `dev.spixed.lakestudio.lab`，可直接安装体验 |
| 律动 Lab 示例 | `atelier-lab/build/outputs/apk/debug/atelier-lab-debug.apk` | 应用 ID `dev.spixed.atelier.lab`，可直接安装体验 |

> [!TIP]
> 在 Android Studio 中打开仓库根目录后，默认使用项目自带的 Gradle Wrapper（8.13）即可。

---

## 2. 依赖配置矩阵

两个核心库均可单独引入，也可在同一应用中同时引入（同时引入时 `minSdk` 至少为 33）。KTX 模块通过 `api` 传递对应核心库。

| 使用场景 | 同工程 Gradle 依赖 | 手动引入本地 AAR（放入 `libs/`） |
| --- | --- | --- |
| 仅 Prism（Java / Kotlin） | `implementation project(':prism')` | `prism-release.aar` |
| Prism + Kotlin DSL | `implementation project(':prism-ktx')` | `prism-release.aar`、`prism-ktx-release.aar` |
| 仅 Atelier（Java / Kotlin） | `implementation project(':atelier')` | `atelier-release.aar` |
| Atelier + Kotlin DSL | `implementation project(':atelier-ktx')` | `atelier-release.aar`、`atelier-ktx-release.aar` |

手动引用本地 AAR 示例：

```groovy
dependencies {
    implementation files('libs/prism-release.aar', 'libs/prism-ktx-release.aar')
}
```

> 使用预编译 KTX AAR 时，推荐消费项目的 Kotlin 编译器与本项目（2.3.20）保持一致。若关闭了自动标准库依赖，请显式添加匹配的 `org.jetbrains.kotlin:kotlin-stdlib`。

---

## 3. Java 最小接入示例

### Prism（液态玻璃按钮）

`Stage` 的第一个子视图充当背景采样源，后续控件取样其在当前窗口中的对应区域：

```java
Stage stage = new Stage(this);
ImageView photoView = new ImageView(this);
photoView.setImageBitmap(photo);
photoView.setScaleType(ImageView.ScaleType.CENTER_CROP);
stage.addView(photoView, new FrameLayout.LayoutParams(-1, -1));

LensButton button = new LensButton(this);
GlassStyle glass = new GlassStyle(60, getResources().getConfiguration().isNightModeActive(), true, false);
button.material(glass.forRole(GlassStyle.Role.BUTTON));

TextView title = new TextView(this);
title.setText("轻拖");
title.setGravity(Gravity.CENTER);
title.setTextColor(0xff0d3538);
button.addView(title, new FrameLayout.LayoutParams(-1, -1));

float density = getResources().getDisplayMetrics().density;
stage.addView(button, new FrameLayout.LayoutParams(
        Math.round(152 * density), Math.round(56 * density), Gravity.CENTER));
setContentView(stage);
```

### Motion（实色分段选择器）

```java
float dp = getResources().getDisplayMetrics().density;
FrameLayout parent = new FrameLayout(this);
parent.setClipChildren(false);
parent.setBackgroundColor(0xfff6f4ee);

String[] scenes = {"潮汐", "山谷", "星轨"};
ChoiceRail modes = new ChoiceRail(this, scenes);
modes.colors(0xffe6e3de, 0xffe6e3de, 0);
modes.palette(0xff24232b, 0xfff6f4ee, 0xff24232b, 0xff54344b);
modes.onChange(index -> setTitle(scenes[index]));

FrameLayout.LayoutParams slot = new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
slot.leftMargin = slot.rightMargin = Math.round(dp * 24);
parent.addView(modes, slot);
setContentView(parent);
```

---

## 4. Kotlin 调用与类型约定

Kotlin 可以直接调用 Java 核心库，也可以引入 KTX 使用接收者 lambda 配置主题（[Prism KTX](../prism-ktx/README.md) · [Atelier KTX](../atelier-ktx/README.md)）。

### 使用 KTX 配置 Prism 分段栏

```kotlin
import android.content.Context
import dev.spixed.prism.ChoiceRail
import dev.spixed.prism.ComponentTheme
import dev.spixed.prism.GlassStyle
import dev.spixed.prism.GlassTuning
import dev.spixed.prism.MotionTheme
import dev.spixed.prism.ktx.componentTheme
import dev.spixed.prism.ktx.glassTuning
import dev.spixed.prism.ktx.motionTheme

fun makeThemedTabs(context: Context): ChoiceRail {
    val feel = motionTheme {
        scale(1.1)
        override(MotionTheme.Role.SELECT, 18.0, .8)
        strength(.9)
    }
    val ui = componentTheme {
        set(ComponentTheme.Key.RAIL_HEIGHT, 68f)
        set(ComponentTheme.Key.LABEL_SIZE, 15f)
        motion(feel)
    }
    val tuning = glassTuning {
        curve(GlassTuning.CurveId.RADIUS_SMALL_LIQUID, 6f, 2f, -.4f)
        warp(GlassTuning.Group.RADIUS) { t -> t * t }
        color(GlassTuning.Color.PRIMARY, 0xFFD2F5F9.toInt())
    }
    val glass = GlassStyle(60, context.resources.configuration.isNightModeActive, true, false)
    return ChoiceRail(context, "附近", "收藏").apply {
        applyTheme(ui)
        material(glass.forRole(GlassStyle.Role.SEGMENTS, tuning))
    }
}
```

### Kotlin 与 Java 的类型约定

- **空安全契约**：两个核心库的公开 Java API 均已标注 `androidx.annotation.NonNull` / `androidx.annotation.Nullable`（编译期注解，不增加运行时依赖）。Kotlin 编译器可直接识别非空与可空类型，例如 `Optics.clear(0).profile()` 为 `Optics.Profile?`，而 `ComponentTheme.defaults()`、`Pane.material()` 为非空类型。
- **数值类型**：`float` 实参写作 `68f`、`210f`（`Int` 需显式 `.toFloat()`）；`MotionSpec` 频率/阻尼及 `GlassTuning.Builder.exponent` 使用 `Double`（如 `18.0`、`.8`）。
- **颜色字面量**：大于 `0x7FFFFFFF` 的 ARGB 字面量在 Kotlin 中推断为 `Long`，传给 `Int` 颜色参数时使用 `0xFFE1F7FA.toInt()` 或 `Color.parseColor("#FFE1F7FA")`。`GlassTuning.Color.PRIMARY.argb` 本身已是 `Int`。
- **SAM 重载消歧**：`scale` 同时接受数值和 Java 函数接口，必要时可显式写 `GlassTuning.ScaleFunction { t, base -> base + t }` 或 `java.util.function.DoubleUnaryOperator { t -> t * t }`。
- **可变参数与 Record**：`ChoiceRail` 支持逐个传参或 `*names` 展开 `Array<String>`。Java record 直接调用 `glass.percent()`、`glass.dark()`、`optics.profile()?.depth()`。
- **同时引入两套库**：`atelier-ktx` 与 `prism-ktx` 含有同名 DSL 函数，混用时可用 `import dev.spixed.atelier.ktx.componentTheme as solidTheme` 区分。

### Kotlin 互操作验证

`:kotlin-smoke` 模块直接从 Kotlin 调用两套核心库与 KTX，覆盖主题等价性、空安全契约、菜单/表单、输入框、卡片步进、纵向导航和定时拖动：

```sh
./gradlew :kotlin-smoke:compileDebugKotlin :kotlin-smoke:testDebugUnitTest
```

---

## 下一步阅读

- 了解 Prism 材质与光学模型：[Prism 材质与渲染指南](prism-material.md)
- 了解 Motion 控件与交互行为：[Motion 控件指南](motion-components.md)
- 定制尺寸、颜色与弹簧：[主题与调参指南](theming.md)
- 复制典型页面组合方案：[实用组合示例（Recipes）](recipes.md)
- 体验两个示例应用：[Lab 示例操作指南](demo-guide.md)
