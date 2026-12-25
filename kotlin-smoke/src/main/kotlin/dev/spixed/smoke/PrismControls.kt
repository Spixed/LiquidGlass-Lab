package dev.spixed.smoke

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.util.AttributeSet
import android.widget.TextView
import dev.spixed.prism.BarTone
import dev.spixed.prism.BottomFade
import dev.spixed.prism.ChoiceRail
import dev.spixed.prism.ComponentTheme
import dev.spixed.prism.Dock
import dev.spixed.prism.DropRail
import dev.spixed.prism.GlassStyle
import dev.spixed.prism.LensButton
import dev.spixed.prism.Level
import dev.spixed.prism.MotionSpec
import dev.spixed.prism.MotionTheme
import dev.spixed.prism.Pane
import dev.spixed.prism.Stage
import dev.spixed.prism.TopFade
import dev.spixed.prism.ktx.componentTheme
import dev.spixed.prism.ktx.motionTheme

internal fun glassComponents(): ComponentTheme = componentTheme {
    set(ComponentTheme.Key.RAIL_HEIGHT, 68f)
    set(ComponentTheme.Key.OUTER_CORNER, 24f)
    set(ComponentTheme.Key.LENS_CORNER, 20f)
    set(ComponentTheme.Key.MIDDLE, 320f)
    color(ComponentTheme.Color.TOP_DAY, 0x70D5FAFA)
    color(ComponentTheme.Color.TOP_NIGHT, 0x88213441.toInt())
    pressEase(ComponentTheme.Ease(.3f, 0f, .2f, 1f))
    toneEase(ComponentTheme.Ease(.25f, .5f, .6f, 1f))
    motion(motionTheme {
        scale(1.1)
        scale(MotionTheme.Role.DRAG) { minOf(32.0, it) }
        override(MotionTheme.Role.SELECT, 18.0, .8)
        override(MotionTheme.Role.EXPAND, MotionSpec(17.0, .88))
        strength(.9)
    })
}

internal fun glassControls(context: Context, frame: Bitmap): Stage {
    val ui = glassComponents()
    val motion = ui.motion()
    val tuning = dslTuning()
    val style = GlassStyle(60, false, true, false)
    val stage = Stage(context).apply { cacheSource(true) }
    val source = Pane(context).apply {
        applyTheme(ui)
        picture(frame)
        corners(12f)
        sourceTint(0x22000000)
        material(style.forRole(GlassStyle.Role.CARD, tuning))
    }
    stage.addView(source)
    val label = TextView(context)
    stage.addView(label)
    val button = LensButton(context).apply {
        applyTheme(ui)
        setMotionTheme(motion)
        material(buttonOptics(tuning))
        travel(12f, 8f)
        dragWithin(24f, 16f)
        sceneSnapshot(frame)
        sceneSnapshot(null)
    }
    stage.addView(button)
    button.underlay(label)

    val rail = ChoiceRail(context, *arrayOf("附近", "收藏")).apply {
        applyTheme(ui)
        setHeightDp(68f)
        setMotionTheme(motion)
        material(style.forRole(GlassStyle.Role.NAVIGATION, tuning))
        palette(Color.BLACK, Color.BLUE, style.raised(true, tuning))
        selectionColor(0x22000000)
        icon(0, ColorDrawable(Color.BLUE))
    }
    val sections = ChoiceRail(context, "相册", "位置")
    rail.onChange { sections.select(it, false) }
    val level = Level(context).apply {
        applyTheme(ui)
        setMotionTheme(motion)
        deferToScroll(true)
        clearDetent()
        detent(60)
        palette(Color.BLUE, Color.GRAY)
        setProgress(style.percent(), false)
    }
    val drops = DropRail(context, 5).apply {
        applyTheme(ui)
        setMotionTheme(motion)
        palette(Color.BLUE, Color.GRAY)
        select(2, false)
        onChange { level.progress = it * 25 }
    }
    val top = TopFade(context).apply {
        applyTheme(ui)
        radius(4f)
        ramp(.7f)
        tint(ui.color(ComponentTheme.Color.TOP_DAY))
        tone(0f)
    }
    val bottom = BottomFade(context).apply {
        applyTheme(ui)
        radius(3f)
        ramp(.65f)
        style(style.immersive(), 0f)
    }
    lateinit var tone: BarTone
    tone = BarTone(style.dark(), {
        top.tone(tone.surfaceFraction())
        bottom.style(style.immersive(), tone.surfaceFraction())
    }, {
        rail.material(style.forRole(GlassStyle.Role.NAVIGATION, tone.contentFraction(), tuning))
    })
    tone.applyTheme(ui)
    source.setOnScrollChangeListener { view, _, _, _, _ ->
        tone.sample(view, Rect(0, 0, view.width, top.height))
        rail.onContentScrolled()
    }
    val sheet = Dock(context).apply {
        applyTheme(ui)
        setMotionTheme(motion)
        surface().material(style.forRole(GlassStyle.Role.SHEET, tuning))
        bottomInset(0)
        scrim(0x55000000)
        onSlide { level.isEnabled = it > 0 }
        onClosed { tone.finish() }
    }
    button.setOnClickListener { if (sheet.isOpen()) sheet.close() else sheet.show(Dock.Stop.MIDDLE) }
    listOf(top, bottom, rail, sections, level, drops, sheet).forEach { stage.addView(it) }
    return stage
}

// The XML overloads require an AttributeSet with android:entries on each ChoiceRail.
internal fun xmlControls(context: Context, attrs: AttributeSet) = listOf(
    ChoiceRail(context, attrs), Stage(context, attrs), Pane(context, attrs), LensButton(context, attrs),
    Level(context, attrs), TopFade(context, attrs), BottomFade(context, attrs),
    dev.spixed.atelier.ChoiceRail(context, attrs)
)
