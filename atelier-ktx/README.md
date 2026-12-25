# Atelier KTX

`dev.spixed.atelier.ktx` 提供三个 Kotlin 函数，配置动作和控件时直接调用 Atelier 的 Java 构建器。默认值、参数校验和返回类型均由 Atelier 提供。[Atelier 控件](../atelier/README.md) · [Kotlin 调用约定](../docs/getting-started.md#4-kotlin-调用与类型约定)

## 接入

同一工程的应用模块使用 `implementation project(':atelier-ktx')`。本模块通过 `api project(':atelier')` 引入实色控件库。使用本地文件时，执行 `./gradlew :atelier:assembleRelease :atelier-ktx:assembleRelease`（Windows 用 `gradlew.bat`），复制两个模块 `build/outputs/aar/` 中的文件，再添加以下依赖。

```groovy
dependencies {
    implementation files('libs/atelier-release.aar', 'libs/atelier-ktx-release.aar')
}
```

构建配置为 Kotlin 2.3.20、Gradle 8.13、AGP 8.13.2、JVM 17、`compileSdk 35`、`minSdk 31`。Kotlin Gradle 插件默认添加匹配的 Kotlin 标准库。

## 从已有主题创建紧凑布局

`motionTheme` 从默认动效开始。`componentTheme` 可以接收已有主题作为 `base`，省略时采用 Motion 默认主题。`with` 从接收者复制配置，每次都生成独立的 `ComponentTheme`。

```kotlin
import dev.spixed.atelier.ComponentTheme
import dev.spixed.atelier.MotionTheme
import dev.spixed.atelier.ktx.componentTheme
import dev.spixed.atelier.ktx.motionTheme
import dev.spixed.atelier.ktx.with

fun compactTheme(base: ComponentTheme): ComponentTheme {
    val feel = motionTheme {
        scale(1.1)
        override(MotionTheme.Role.SELECT, 18.0, .8)
    }
    val themed = componentTheme(base) { motion(feel) }
    return themed.with {
        set(ComponentTheme.Key.RAIL_HEIGHT, 48f)
        set(ComponentTheme.Key.LABEL_SIZE, 12f)
    }
}
```

配置块在调用线程同步执行，构建器由单个线程使用。动效变换在构建时求值，构建完成的主题可跨线程读取。在主线程调用控件的 `applyTheme`。

源码和文档采用 MIT 许可证。[函数与 KDoc](src/main/kotlin/dev/spixed/atelier/ktx/Themes.kt) · [许可证](../LICENSE) · [依赖说明](../ORIGIN.md)
