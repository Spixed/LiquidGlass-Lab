# Prism KTX

`dev.spixed.prism.ktx` 提供材质、动效和组件主题的 Kotlin DSL。所有函数直接调用 Prism 的 Java 构建器，返回 Prism 的主题对象。参数校验、默认值和光学计算由核心库提供。[快速上手与 Kotlin 约定](../docs/getting-started.md) · [主题与调参指南](../docs/theming.md)

## 接入

同一工程的应用模块使用 `implementation project(':prism-ktx')`。本模块通过 `api project(':prism')` 引入玻璃控件库。使用本地文件时，执行 `./gradlew :prism:assembleRelease :prism-ktx:assembleRelease`（Windows 用 `gradlew.bat`），复制两个模块 `build/outputs/aar/` 中的文件，再添加以下依赖。

```groovy
dependencies {
    implementation files('libs/prism-release.aar', 'libs/prism-ktx-release.aar')
}
```

构建配置为 Kotlin 2.3.20、Gradle 8.13、AGP 8.13.2、JVM 17、`compileSdk 35`、`minSdk 33`。Kotlin Gradle 插件默认添加匹配的 Kotlin 标准库。

## 为按钮组合动效和材质

`motionTheme` 与 `glassTuning` 从各自的默认配置开始。`componentTheme` 接受可选的组件主题 `base`。`with` 复制接收者的配置，并将修改应用到新主题。

```kotlin
import dev.spixed.prism.ComponentTheme
import dev.spixed.prism.GlassStyle
import dev.spixed.prism.GlassTuning
import dev.spixed.prism.LensButton
import dev.spixed.prism.ktx.componentTheme
import dev.spixed.prism.ktx.glassTuning
import dev.spixed.prism.ktx.motionTheme
import dev.spixed.prism.ktx.with

fun styleButton(button: LensButton, glass: GlassStyle) {
    val ui = componentTheme(button.componentTheme()) {
        motion(motionTheme { strength(.9) })
    }
    val tuning = glassTuning {
        override(GlassTuning.Param.LIGHT_ANGLE, 210f)
        scale(GlassTuning.Group.RADIUS, 1.15f)
        color(GlassTuning.Color.PRIMARY, 0xFFD2F5F9.toInt())
    }
    button.applyTheme(ui.with { set(ComponentTheme.Key.PRESS_GROWTH, 12f) })
    button.material(glass.forRole(GlassStyle.Role.BUTTON, tuning))
}
```

配置块在调用线程同步执行，构建器由单个线程使用。主题构建后可跨线程读取。动效变换在构建时求值，材质的 `scale`、`warp` 函数会在使用材质时求值，请使用线程安全的纯函数。控件更新放在主线程。

源码和文档采用 MIT 许可证。[函数与 KDoc](src/main/kotlin/dev/spixed/prism/ktx/Themes.kt) · [许可证](../LICENSE) · [依赖说明](../ORIGIN.md)
