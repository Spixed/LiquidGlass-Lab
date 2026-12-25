package dev.spixed.smoke

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.SeekBar
import android.widget.TextView
import dev.spixed.atelier.ChoiceRail as SolidRail
import dev.spixed.atelier.ComponentTheme as SolidTheme
import dev.spixed.atelier.Dock as SolidDock
import dev.spixed.atelier.DropRail as SolidDrops
import dev.spixed.atelier.LensButton as SolidButton
import dev.spixed.atelier.Level as SolidLevel
import dev.spixed.atelier.Pane as SolidPane
import dev.spixed.prism.BarTone
import dev.spixed.prism.ChoiceRail
import dev.spixed.prism.ComponentTheme
import dev.spixed.prism.Dock
import dev.spixed.prism.DropRail
import dev.spixed.prism.LensButton
import dev.spixed.prism.Level
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ControlsTest {
    private val context get() = RuntimeEnvironment.getApplication()

    private inline fun <reified T : View> ViewGroup.childrenOfType(): List<T> =
        (0 until childCount).map { getChildAt(it) }.filterIsInstance<T>()

    @Test fun motionControlsDispatchKotlinCallbacks() {
        val pane = solidControls(context)
        val (tabs, sections) = pane.childrenOfType<SolidRail>()
        assertEquals(68f, tabs.componentTheme()[SolidTheme.Key.RAIL_HEIGHT], 0f)
        tabs.childrenOfType<TextView>().last().performClick()
        assertEquals(1, tabs.selected())
        assertEquals(1, sections.selected())

        val drops = pane.childrenOfType<SolidDrops>().single()
        assertTrue(drops.performAccessibilityAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, null))
        assertEquals(3, drops.selected())
        assertEquals(75, pane.childrenOfType<SolidLevel>().single().progress)
        val dock = pane.childrenOfType<SolidDock>().single()
        val button = pane.childrenOfType<SolidButton>().single()
        button.performClick()
        assertEquals(SolidDock.Stop.MIDDLE, dock.destination())
        button.performClick()
        assertFalse(dock.isOpen())
    }

    @Test fun prismControlsUseInheritedMethodsAndKotlinCallbacks() {
        val stage = glassControls(context, Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888))
        val (tabs, sections) = stage.childrenOfType<ChoiceRail>()
        assertEquals(68f, tabs.componentTheme()[ComponentTheme.Key.RAIL_HEIGHT], 0f)
        tabs.childrenOfType<TextView>().last().performClick()
        assertEquals(1, tabs.selected())
        assertEquals(1, sections.selected())
        val drops = stage.childrenOfType<DropRail>().single()
        assertTrue(drops.performAccessibilityAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD, null))
        assertEquals(1, drops.selected())
        assertEquals(25, stage.childrenOfType<Level>().single().progress)

        val button = stage.childrenOfType<LensButton>().single()
        assertEquals(buttonOptics(dslTuning()), button.material())
        val dock = stage.childrenOfType<Dock>().single()
        button.performClick()
        assertEquals(Dock.Stop.MIDDLE, dock.destination())
        button.performClick()
        assertFalse(dock.isOpen())
    }

    @Test fun xmlAndDefaultConstructorsResolveForBothLibraries() {
        val attrs = Robolectric.buildAttributeSet()
            .addAttribute(android.R.attr.entries, "@android:array/emailAddressTypes").build()
        val views = xmlControls(context, attrs)
        assertEquals(0, views.filterIsInstance<ChoiceRail>().single().selected())
        assertEquals(0, views.filterIsInstance<SolidRail>().single().selected())
        assertEquals(0, SolidDrops(context).selected())
        assertEquals(0, DropRail(context).selected())
        val pane = SolidPane(context)
        pane.addView(SolidLevel(context))
        pane.addView(SolidButton(context))
        assertEquals(2, pane.childCount)
    }

    @Test fun levelAcceptsTheAndroidListenerAndCanClearIt() {
        val changes = mutableListOf<Int>()
        val listener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                assertFalse(fromUser)
                changes.add(progress)
            }

            override fun onStartTrackingTouch(bar: SeekBar) = Unit
            override fun onStopTrackingTouch(bar: SeekBar) = Unit
        }
        val solid = SolidLevel(context)
        val glass = Level(context)
        solid.setOnSeekBarChangeListener(listener)
        glass.setOnSeekBarChangeListener(listener)
        solid.progress = 42
        glass.setProgress(72, false)
        solid.setOnSeekBarChangeListener(null)
        glass.setOnSeekBarChangeListener(null)
        solid.progress = 18
        glass.progress = 24
        assertEquals(listOf(42, 72), changes)
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun barToneExposesBothColorChannels() {
        val black = View(context).apply {
            layout(0, 0, 100, 50)
            setBackgroundColor(Color.BLACK)
        }
        val tone = BarTone(false)
        assertTrue(tone.sample(black, Rect(0, 0, black.width, black.height)))
        tone.finish()
        assertTrue(tone.darkSurface() && tone.lightText())
        assertEquals(1f, tone.surfaceFraction(), 0f)
        assertEquals(1f, tone.contentFraction(), 0f)
        assertEquals(Color.BLACK, tone.surfaceColor(Color.WHITE, Color.BLACK))
        assertEquals(Color.WHITE, tone.contentColor(Color.BLACK, Color.WHITE))
    }
}
