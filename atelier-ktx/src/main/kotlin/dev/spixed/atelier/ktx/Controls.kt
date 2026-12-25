package dev.spixed.atelier.ktx

import android.content.Context
import android.widget.FrameLayout
import dev.spixed.atelier.ComponentTheme
import dev.spixed.atelier.ConfirmSheet
import dev.spixed.atelier.EdgeDrawer
import dev.spixed.atelier.EdgeHandle
import dev.spixed.atelier.RadialMenu
import dev.spixed.atelier.SwipePager

/** 创建并配置确认浮层。调用 show() 时挂载到接收者。 */
public fun FrameLayout.confirmSheet(
    title: CharSequence,
    body: CharSequence,
    theme: ComponentTheme = ComponentTheme.defaults(),
    block: ConfirmSheet.() -> Unit = {}
): ConfirmSheet = ConfirmSheet(this, theme, title, body).apply(block)

/** 在 block 中按顺序 addView 添加页面。 */
public fun Context.swipePager(
    theme: ComponentTheme = ComponentTheme.defaults(),
    block: SwipePager.() -> Unit
): SwipePager = SwipePager(this).apply { applyTheme(theme) }.apply(block)

/** 将返回的把手以 WRAP_CONTENT 加入全屏 FrameLayout。 */
public fun Context.edgeHandle(
    right: Boolean = false,
    fraction: Float = .5f,
    theme: ComponentTheme = ComponentTheme.defaults(),
    block: EdgeHandle.() -> Unit = {}
): EdgeHandle = EdgeHandle(this).apply {
    applyTheme(theme)
    dock(right, fraction)
}.apply(block)

/** 按从上到下的顺序添加扇区。可在把手的 onSwipeIn 中调用 show(handle)。 */
public fun FrameLayout.radialMenu(
    theme: ComponentTheme = ComponentTheme.defaults(),
    block: RadialMenu.() -> Unit
): RadialMenu = RadialMenu(this, theme).apply(block)

/** 在 rail() 和 content() 中分别添加分类与内容，调用 show() 展开。 */
public fun FrameLayout.edgeDrawer(
    right: Boolean = false,
    theme: ComponentTheme = ComponentTheme.defaults(),
    block: EdgeDrawer.() -> Unit
): EdgeDrawer = EdgeDrawer(this, theme, right).apply(block)
