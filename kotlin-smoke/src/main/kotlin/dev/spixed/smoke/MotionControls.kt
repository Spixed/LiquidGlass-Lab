package dev.spixed.smoke

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.util.AttributeSet
import dev.spixed.atelier.ChoiceRail
import dev.spixed.atelier.ComponentTheme
import dev.spixed.atelier.Dock
import dev.spixed.atelier.DropRail
import dev.spixed.atelier.LensButton
import dev.spixed.atelier.Level
import dev.spixed.atelier.MotionSpec
import dev.spixed.atelier.MotionTheme
import dev.spixed.atelier.Pane
import dev.spixed.atelier.ktx.componentTheme
import dev.spixed.atelier.ktx.motionTheme
import dev.spixed.atelier.ktx.with
import java.util.function.DoubleUnaryOperator

internal fun builderMotion(): MotionTheme = MotionTheme.builder()
    .scale(DoubleUnaryOperator { it * 1.1 })
    .scale(MotionTheme.Role.DRAG, DoubleUnaryOperator { minOf(32.0, it) })
    .override(MotionTheme.Role.SELECT, 18.0, .8)
    .override(MotionTheme.Role.EXPAND, MotionSpec(17.0, .88))
    .strength(.9)
    .build()

internal fun dslMotion(): MotionTheme = motionTheme {
    scale(1.1)
    scale(MotionTheme.Role.DRAG) { omega: Double -> minOf(32.0, omega) }
    override(MotionTheme.Role.SELECT, 18.0, .8)
    override(MotionTheme.Role.EXPAND, MotionSpec(17.0, .88))
    strength(.9)
}

internal fun solidControls(context: Context, attrs: AttributeSet? = null): Pane {
    val motion = dslMotion()
    val spec: MotionSpec = motion.spec(MotionTheme.Role.DRAG)
    val omega: Double = spec.omega()
    val zeta: Double = spec.zeta()
    check(omega.isFinite() && zeta.isFinite())

    val base = componentTheme { motion(motion) }
    val ui = base.with { set(ComponentTheme.Key.RAIL_HEIGHT, 68f) }
    val blue = Color.parseColor("#FF2154BC")
    val pane = Pane(context, attrs).apply {
        applyTheme(ui)
        colors(Color.WHITE, blue, Color.GRAY)
        corners(16f)
    }
    val rail = ChoiceRail(context, "附近", "收藏").apply {
        applyTheme(ui)
        setHeightDp(68f)
        setMotionTheme(motion)
        palette(Color.BLACK, Color.WHITE, blue, blue)
        icon(0, ColorDrawable(blue))
    }
    val sections = ChoiceRail(context, *arrayOf("照片", "相册"))
    rail.onChange { sections.select(it, false) }
    val level = Level(context, attrs).apply {
        applyTheme(ui)
        setMotionTheme(motion)
        deferToScroll(true)
        palette(blue, Color.GRAY)
        clearDetent()
        detent(60)
        setProgress(40, false)
    }
    val drops = DropRail(context, 5).apply {
        applyTheme(ui)
        setMotionTheme(motion)
        palette(blue, Color.GRAY)
        select(2, false)
        onChange { level.progress = it * 25 }
    }
    val sheet = Dock(context).apply {
        applyTheme(ui)
        setMotionTheme(motion)
        bottomInset(0)
        surface().colors(Color.WHITE, blue, Color.GRAY)
        scrim(0x55000000)
        onSlide { level.isEnabled = it > 0 }
        onClosed { level.isEnabled = true }
    }
    val button = LensButton(context, attrs).apply {
        applyTheme(ui)
        setMotionTheme(motion)
        travel(12f, 16f)
        dragWithin(20f, 12f)
        setOnClickListener { if (sheet.isOpen()) sheet.close() else sheet.show(Dock.Stop.MIDDLE) }
    }
    listOf(rail, sections, level, drops, button, sheet).forEach { pane.addView(it) }
    return pane
}
