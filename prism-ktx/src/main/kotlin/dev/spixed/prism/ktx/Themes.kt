package dev.spixed.prism.ktx

import dev.spixed.prism.ComponentTheme
import dev.spixed.prism.GlassTuning
import dev.spixed.prism.MotionTheme

/**
 * 在当前线程上用 [block] 配置全新的动效构建器，例如 `motionTheme { scale(1.1) }`。
 * 返回新的不可变 [MotionTheme]，可跨线程读取。构建器仅供单线程使用。
 */
public fun motionTheme(block: MotionTheme.Builder.() -> Unit): MotionTheme =
    MotionTheme.builder().apply(block).build()

/**
 * 从 [base] 复制配置，默认使用库主题。在单个线程内执行 [block]，返回新的不可变
 * [ComponentTheme]，可跨线程读取。例如 `componentTheme { set(ComponentTheme.Key.RAIL_HEIGHT, 68f) }`。
 */
public fun componentTheme(
    base: ComponentTheme = ComponentTheme.defaults(),
    block: ComponentTheme.Builder.() -> Unit
): ComponentTheme = base.toBuilder().apply(block).build()

/**
 * 在新构建器上单线程执行 [block]，返回可并发读取的独立主题，保留其余配置。
 * 例如 `ui.with { set(ComponentTheme.Key.MIDDLE, 320f) }`。
 */
public fun ComponentTheme.with(block: ComponentTheme.Builder.() -> Unit): ComponentTheme =
    componentTheme(this, block)

/**
 * 在单个线程内用 [block] 配置全新的材质构建器，返回不可变的 [GlassTuning]。
 * 并发读取时，[block] 注册的 scale、warp 函数也须线程安全，它们在材质求值时执行。
 * 例如 `glassTuning { scale(GlassTuning.Group.RADIUS, 1.15f) }`。
 */
public fun glassTuning(block: GlassTuning.Builder.() -> Unit): GlassTuning =
    GlassTuning.builder().apply(block).build()
