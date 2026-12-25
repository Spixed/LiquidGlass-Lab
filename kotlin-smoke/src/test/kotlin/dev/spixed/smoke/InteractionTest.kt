package dev.spixed.smoke

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Looper
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.TextView
import dev.spixed.atelier.CardStack as SolidCards
import dev.spixed.atelier.ChoiceRail as SolidRail
import dev.spixed.atelier.CollapsingTitle as SolidTitle
import dev.spixed.atelier.ComponentTheme as SolidTheme
import dev.spixed.atelier.Dock as SolidDock
import dev.spixed.atelier.DropRail as SolidDrops
import dev.spixed.atelier.EntryField as SolidField
import dev.spixed.atelier.Flyout as SolidMenu
import dev.spixed.atelier.FormSheet as SolidSheet
import dev.spixed.atelier.LensButton as SolidButton
import dev.spixed.atelier.Level as SolidLevel
import dev.spixed.atelier.Notice as SolidNotice
import dev.spixed.atelier.OptionRow as SolidRow
import dev.spixed.atelier.Overlay as SolidOverlay
import dev.spixed.atelier.ProgressRing as SolidRing
import dev.spixed.atelier.ktx.componentTheme as solidTheme
import dev.spixed.atelier.ktx.confirmSheet
import dev.spixed.atelier.ktx.edgeDrawer
import dev.spixed.atelier.ktx.edgeHandle
import dev.spixed.atelier.ktx.radialMenu
import dev.spixed.atelier.ktx.swipePager
import dev.spixed.prism.CardStack
import dev.spixed.prism.ChoiceRail
import dev.spixed.prism.CollapsingTitle
import dev.spixed.prism.ComponentTheme
import dev.spixed.prism.Dock
import dev.spixed.prism.DropRail
import dev.spixed.prism.EntryField
import dev.spixed.prism.Flyout
import dev.spixed.prism.FormSheet
import dev.spixed.prism.LensButton
import dev.spixed.prism.Level
import dev.spixed.prism.Notice
import dev.spixed.prism.OptionRow
import dev.spixed.prism.Overlay
import dev.spixed.prism.ProgressRing
import dev.spixed.prism.ktx.componentTheme
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class InteractionTest {
    private lateinit var activity: Activity
    private lateinit var host: FrameLayout
    private lateinit var anchor: View
    private val blue = 0xff1879e9.toInt()
    private val solid = solidTheme { set(SolidTheme.Key.OPTION_HEIGHT, 60f) }
    private val glass = componentTheme { set(ComponentTheme.Key.OPTION_HEIGHT, 60f) }

    @Before fun attach() {
        ShadowChoreographer.setPaused(true)
        activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        host = FrameLayout(activity)
        anchor = View(activity)
        host.addView(anchor, 48, 48)
        activity.setContentView(host)
        frames(4)
    }

    private fun frames(count: Int) {
        repeat(count) {
            ShadowSystemClock.advanceBy(Duration.ofMillis(16))
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    @Test fun atelierGestureBuildersConfigureTheJavaViews() {
        var page = -1
        val pager = activity.swipePager(solid) {
            repeat(2) { addView(View(context)) }
            onPageChange { page = it }
        }
        pager.setPage(1, false)
        assertEquals(1, page)
        val handle = activity.edgeHandle(right = true, fraction = .3f, theme = solid)
        val menu = host.radialMenu(solid) {
            item("Start", null) { pager.setPage(0, true) }
            item("End", null) { pager.setPage(1, true) }
        }
        handle.onSwipeIn { menu.show(handle) }
        assertEquals(.3f, handle.fraction(), 0f)
        val drawer = host.edgeDrawer(handle.isRight, solid) {
            rail().addView(TextView(context))
            content().addView(pager)
        }
        assertTrue(drawer.isRight)
        assertSame(drawer.content(), pager.parent)
        val sheet = host.confirmSheet("Reset", "Return to start?", solid) {
            buttons("Cancel", "Reset")
            destructive(true)
            onConfirm { pager.setPage(0, true) }
        }
        sheet.show()
        assertSame(host, sheet.parent)
        sheet.dismiss()
        frames(70)
        assertNull(sheet.parent)
    }

    @Test fun menusRestoreAnchorsAndInvokeSamCallbacks() {
        var closures = 0
        val menu = SolidMenu(host, solid, Color.WHITE, Color.BLACK, blue)
            .item("项目", null, true) { fail("Dismissal should not select a row") }
        val overlay: SolidOverlay = menu
        overlay.onClosed { closures++ }
        menu.show(anchor)
        frames(80)
        assertTrue(menu.surface().isShown)
        assertTrue(SolidOverlay.dismissTop(host))
        menu.dismiss()
        frames(100)
        assertEquals(1, closures)
        assertFalse(SolidOverlay.dismissTop(host))

        val flyout = Flyout(host, glass, Color.WHITE, Color.BLACK, blue)
            .item("项目", ColorDrawable(blue), false) { fail("Unexpected selection") }
        val glassOverlay: Overlay = flyout
        glassOverlay.onClosed { closures++ }
        flyout.show(anchor)
        frames(80)
        assertTrue(flyout.surface().isShown)
        flyout.dismiss()
        frames(100)
        assertEquals(2, closures)
        assertEquals(1f, anchor.alpha, 0f)
        assertFalse(Overlay.dismissTop(host))
    }

    @Test fun motionFormGroupsAndInlineEntry() {
        val sheet = SolidSheet(host, solid, "标题", Color.WHITE, Color.BLACK, blue)
        sheet.title("选项")
        sheet.fitContent(true)
        val field = SolidField(activity).apply {
            applyTheme(solid)
            palette(Color.WHITE, Color.BLACK, blue)
            search(true)
            input().setText("a")
        }
        sheet.content().addView(field)
        sheet.group("单选")
        val a = sheet.option("A", SolidRow.Kind.RADIO, true) {}
        val b = sheet.option("B", SolidRow.Kind.RADIO, false) {}
        sheet.group("更多", "完成", sheet::dismiss)
        val other = sheet.option("C", SolidRow.Kind.RADIO, true) {}
        sheet.option("勾选", SolidRow.Kind.CHECK, false) {}
        sheet.option("启用", SolidRow.Kind.SWITCH, true) {}
        val done = sheet.option("完成", SolidRow.Kind.ACTION, false, sheet::dismiss)
        var closed = false
        sheet.onClosed { closed = true }
        sheet.show()
        frames(75)
        b.performClick()
        assertTrue(sheet.surface().isShown && b.isChecked && other.isChecked && !a.isChecked)
        assertEquals("a", field.input().text.toString())
        done.performClick()
        frames(110)
        assertTrue(closed)
    }

    @Test fun prismFormActionsAndBack() {
        val sheet = FormSheet(host, glass, "标题", Color.WHITE, Color.BLACK, blue)
        sheet.title("分组")
        sheet.fitContent(true)
        val field = EntryField(activity).apply {
            applyTheme(glass)
            palette(Color.WHITE, Color.BLACK, blue)
            search(true)
            input().hint = "名称"
        }
        sheet.content().addView(field)
        sheet.group("单选")
        val a = sheet.option("A", OptionRow.Kind.RADIO, true) {}
        val b = sheet.option("B", OptionRow.Kind.RADIO, false) {}
        sheet.group("更多", "完成", sheet::dismiss)
        val check = sheet.option("勾选", OptionRow.Kind.CHECK, false) {}
        sheet.option("启用", OptionRow.Kind.SWITCH, true) {}
        sheet.option("完成", OptionRow.Kind.ACTION, false, sheet::dismiss)
        var closed = false
        sheet.onClosed { closed = true }
        sheet.show()
        frames(75)
        b.performClick()
        check.performClick()
        assertTrue(sheet.surface().isShown && !a.isChecked && b.isChecked && check.isChecked)
        assertTrue(Overlay.dismissTop(host))
        frames(110)
        assertTrue(closed)
    }

    @Test fun switchesAcceptProgressDrawablesAndBooleanProperties() {
        val ring = SolidRing(32, blue)
        assertTrue(ring.setLevel(4000))
        val row = SolidRow(activity, "项目", SolidRow.Kind.SWITCH).icon(ring)
        row.applyTheme(solid)
        row.palette(Color.BLACK, blue)
        row.setChecked(true)
        row.toggle()
        assertEquals(SolidRow.Kind.SWITCH, row.kind())
        assertFalse(row.isChecked)
        val glassRing = ProgressRing(32, blue)
        assertTrue(glassRing.setLevel(7500))
        val option = OptionRow(activity, "项目", OptionRow.Kind.SWITCH).icon(glassRing)
        option.applyTheme(glass)
        option.palette(Color.BLACK, blue)
        option.setChecked(false)
        option.toggle()
        assertEquals(OptionRow.Kind.SWITCH, option.kind())
        assertTrue(option.isChecked)
    }

    @Test fun noticesAreNonModalAndDismissIndependently() {
        val short = SolidNotice(activity)
        short.applyTheme(solid)
        short.palette(Color.BLACK, Color.WHITE)
        short.show(host, "消息", 0)
        frames(30)
        assertSame(host, short.parent)
        assertFalse(SolidOverlay.dismissTop(host))
        short.dismiss()
        frames(80)
        assertNull(short.parent)
        val message = Notice(activity)
        message.applyTheme(glass)
        message.palette(Color.BLACK, Color.WHITE)
        message.show(host, "消息", 0)
        frames(30)
        assertSame(host, message.parent)
        assertFalse(Overlay.dismissTop(host))
        message.dismiss()
        frames(80)
        assertNull(message.parent)
    }

    @Test fun cardSelectionAndCollapseUseKotlinNumbers() {
        val one = SolidCards(activity)
        val two = CardStack(activity)
        one.applyTheme(solid)
        two.applyTheme(glass)
        val changes = mutableListOf<Int>()
        one.onChange { changes.add(it) }
        two.onChange { changes.add(it) }
        for (stack in listOf(one, two)) repeat(2) { stack.addView(TextView(activity)) }
        one.select(0, false)
        two.select(0, false)
        for (stack in listOf(one, two)) {
            assertTrue(stack.performAccessibilityAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, null))
            assertFalse(stack.performAccessibilityAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, null))
        }
        assertEquals(listOf(1, 1), changes)
        assertEquals(1, one.selected())
        assertEquals(1, two.selected())
        assertThrows(IndexOutOfBoundsException::class.java) { one.select(-1, true) }
        assertThrows(IndexOutOfBoundsException::class.java) { two.select(2, true) }
        val first = SolidTitle(activity)
        val second = CollapsingTitle(activity)
        assertEquals(.5f, first.collapse(.5f), 0f)
        assertEquals(.5f, second.collapse(.5f), 0f)
        assertEquals(0f, first.collapse(-1f), 0f)
        assertEquals(1f, second.collapse(2f), 0f)
    }

    @Test fun verticalRailsAndTimedGesturesRunInAnAttachedWindow() {
        val labels = arrayOf("前", "后")
        val first = SolidRail(activity, *labels).apply { setVertical(true) }
        val second = ChoiceRail(activity, *labels).apply { setVertical(true) }
        assertTrue(first.isVertical && second.isVertical)
        val slider = SolidLevel(activity)
        val level = Level(activity)
        val dots = SolidDrops(activity)
        val drops = DropRail(activity)
        val solidButton = SolidButton(activity)
        val glassButton = LensButton(activity)
        for (item in listOf(slider, level, dots, drops, solidButton, glassButton)) host.addView(item, 250, 60)
        frames(4)
        slider.animateDragTo(80, 240L)
        level.animateDragTo(80, 240)
        dots.glideTo(2, 300L)
        drops.glideTo(2, 300)
        solidButton.animateDrag(.2f, -.1f, 200L)
        glassButton.animateDrag(.2f, -.1f, 200)
        SolidDock(activity).maxWidth(320f)
        Dock(activity).maxWidth(320f)
        frames(80)
        assertEquals(80, slider.progress)
        assertEquals(80, level.progress)
        assertEquals(2, dots.selected())
        assertEquals(2, drops.selected())
    }
}
