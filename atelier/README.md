# Atelier（`dev.spixed.atelier`）

Atelier 是面向 Android Views 的实色动效组件库（最低支持 **Android 12 / API 31**，运行时仅依赖 Android 平台）。提供可拖动按钮、分段与侧栏导航、弹性滑杆、液滴选择器、三档停靠面板、锚点菜单、分组表单、卡片选项行、输入框、分段控制码、卡片堆叠与短提示。

> 本页为 `:atelier` 模块快速入口；「律动 Lab」示例应用说明已移至 [atelier-lab/README.md](../atelier-lab/README.md) 与 [Lab 示例操作指南](../docs/demo-guide.md)。

## 构建

从仓库根目录使用内置 Gradle 8.13 Wrapper：

```sh
./gradlew :atelier:assembleRelease :atelier-lab:assembleDebug
./gradlew :atelier:testDebugUnitTest :atelier-lab:testDebugUnitTest :atelier:lintRelease :atelier-lab:lintRelease
```

| 产物 | 路径 |
| --- | --- |
| Atelier 组件库 AAR | `atelier/build/outputs/aar/atelier-release.aar` |
| 律动 Lab 示例 APK | `atelier-lab/build/outputs/apk/debug/atelier-lab-debug.apk` |

## 接入方式

在 `minSdk >= 31` 的模块中引入：

```groovy
dependencies {
    // 同工程模块依赖
    implementation project(':atelier')
    // 或使用本地 AAR：implementation files('libs/atelier-release.aar')
}
```

需要 Kotlin DSL 时请改用 `implementation project(':atelier-ktx')`（详见 [Atelier KTX](../atelier-ktx/README.md) 与 [Kotlin 调用约定](../docs/getting-started.md#4-kotlin-调用与类型约定)）。

## 快速示例

### Java：创建分段选择器

```java
float dp = getResources().getDisplayMetrics().density;
FrameLayout parent = new FrameLayout(this);
parent.setClipChildren(false);
parent.setBackgroundColor(0xfff6f4ee);

String[] scenes = {"潮汐", "山谷", "星轨"};
ChoiceRail modes = new ChoiceRail(this, scenes);
modes.colors(0xffe6e3de, 0xffe6e3de, 0);
modes.palette(0xff24232b, 0xfff6f4ee, 0xff24232b, 0xff54344b);
setTitle(scenes[modes.selected()]);
modes.onChange(index -> setTitle(scenes[index]));

FrameLayout.LayoutParams slot = new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
slot.leftMargin = slot.rightMargin = Math.round(dp * 24);
parent.addView(modes, slot);
setContentView(parent);
```

### Kotlin + KTX：组合主题、选择栏与滑杆

```kotlin
fun playbackControls(context: Context): LinearLayout {
    val feel = motionTheme {
        scale(MotionTheme.Role.DRAG) { omega -> minOf(32.0, omega) }
        override(MotionTheme.Role.SELECT, MotionSpec(18.0, .8))
    }
    val ui = componentTheme {
        set(ComponentTheme.Key.RAIL_HEIGHT, 60f)
        set(ComponentTheme.Key.THUMB_RADIUS, 14f)
        motion(feel)
    }
    val scenes = arrayOf("潮汐", "山谷", "星轨")
    return LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        clipChildren = false
        addView(ChoiceRail(context, *scenes).apply { applyTheme(ui) })
        addView(Level(context).apply {
            applyTheme(ui)
            deferToScroll(true)
            progress = 60
        })
    }
}
```

## 进一步阅读

- 全部控件 API 与交互细节：[Motion 控件与交互指南](../docs/motion-components.md)
- `ComponentTheme` / `MotionTheme` 用法与约束：[主题与调参指南](../docs/theming.md)
- 默认值、范围与弹簧数学推导（唯一参数规范）：[DESIGN.md](../DESIGN.md#92-组件默认规格componentthemekey)
- 律动 Lab 示例应用与预设功能：[atelier-lab/README.md](../atelier-lab/README.md) · [docs/demo-guide.md](../docs/demo-guide.md)
- 返回、清空、验证码提示、输入进度和缺位错误的中英文资源见 [src/shared/res/](src/shared/res/)

## 许可证与测试依赖

源码与文档采用 MIT 许可证（[LICENSE](../LICENSE)）。编译期使用 `androidx.annotation:annotation`（不打入运行时 AAR），单元测试引入 JUnit 4.13.2 与 Robolectric 4.14.1，详见 [ORIGIN.md](../ORIGIN.md)。
