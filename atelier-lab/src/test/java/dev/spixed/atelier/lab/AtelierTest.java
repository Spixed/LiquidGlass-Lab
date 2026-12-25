package dev.spixed.atelier.lab;

import static org.junit.Assert.*;
import dev.spixed.atelier.ComponentTheme;
import dev.spixed.atelier.MotionTheme;
import static org.robolectric.Shadows.shadowOf;

import dev.spixed.atelier.FormSheet;
import dev.spixed.atelier.Flyout;
import dev.spixed.atelier.OptionRow;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Bundle;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;

import dev.spixed.atelier.ChoiceRail;
import dev.spixed.atelier.CodeField;
import dev.spixed.atelier.Dock;
import dev.spixed.atelier.Level;
import dev.spixed.atelier.DropRail;
import dev.spixed.atelier.EntryField;
import dev.spixed.atelier.InputPrompt;
import dev.spixed.atelier.ConfirmSheet;
import dev.spixed.atelier.EdgeDrawer;
import dev.spixed.atelier.EdgeHandle;
import dev.spixed.atelier.SwipePager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.shadows.ShadowSystemClock;
import org.robolectric.util.ReflectionHelpers;

import java.time.Duration;
import java.util.function.Predicate;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {31, 33})
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AtelierTest {
    private ActivityController<AtelierActivity> controller;
    private ViewGroup root;

    @Before public void init() {
        ShadowChoreographer.setPaused(true);
        controller = Robolectric.buildActivity(AtelierActivity.class).setup().visible();
        root = controller.get().findViewById(android.R.id.content);
        advance(4);
    }

    @After public void close() { controller.pause().stop().destroy(); }

    private void advance(int frames) {
        for (int i = 0; i < frames; i++) {
            ShadowSystemClock.advanceBy(Duration.ofMillis(16));
            shadowOf(Looper.getMainLooper()).idle();
        }
    }

    private View find(View view, Predicate<View> fits) {
        if (fits.test(view)) return view;
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = find(group.getChildAt(i), fits);
                if (child != null) return child;
            }
        }
        return null;
    }

    private TextView label(String name) {
        TextView view = (TextView) find(root, v -> v instanceof TextView text && name.contentEquals(text.getText()));
        assertNotNull(name, view);
        return view;
    }

    private int pixel(View v) {
        Bitmap bitmap = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(bitmap));
        return bitmap.getPixel(v.getWidth() / 2, v.getHeight() / 2);
    }

    @Test public void capsuleHasItsOwnSolidColorOnEveryPress() {
        ChoiceRail picker = (ChoiceRail) label("潮汐").getParent();
        View pill = picker.getChildAt(0);
        int idle = pixel(pill);
        assertEquals(255, idle >>> 24);
        for (int round = 0; round < 3; round++) {
            long start = SystemClock.uptimeMillis();
            for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
                MotionEvent e = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, 24, 20, 0);
                assertTrue(picker.dispatchTouchEvent(e));
                e.recycle();
                advance(48);
                if (action == MotionEvent.ACTION_DOWN) {
                    assertEquals(255, pixel(pill) >>> 24);
                    assertNotEquals(idle, pixel(pill));
                    assertTrue(pill.getScaleY() > 1.1);
                } else assertEquals(idle, pixel(pill));
            }
        }
    }

    @Test public void bayStartsWithCompactNavigationAndLegiblePressedLabels() {
        ChoiceRail rail = (ChoiceRail) label("画布").getParent();
        assertEquals(52, rail.componentTheme().get(ComponentTheme.Key.RAIL_HEIGHT), 0);
        assertEquals(.91, rail.componentTheme().motion().spec(MotionTheme.Role.SELECT).zeta(), .001);
        assertTrue(android.graphics.Color.luminance(pixel(rail)) > .8f);
        int idle = pixel(rail.getChildAt(0));
        long now = SystemClock.uptimeMillis();
        rail.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 30, 22, 0));
        advance(45);
        int pressed = pixel(rail.getChildAt(0));
        assertNotEquals(idle, pressed);
        assertTrue(Ink.contrast(pressed, label("画布").getCurrentTextColor()) >= 4.5f);
        rail.dispatchTouchEvent(MotionEvent.obtain(now, now + 750, MotionEvent.ACTION_CANCEL, 30, 22, 0));
    }

    private View described(String name) {
        View found = find(root, v -> name.contentEquals(String.valueOf(v.getContentDescription())));
        assertNotNull(name, found);
        return found;
    }

    private void dynamics() {
        label("风格").performClick();
        label("动效").performClick();
        advance(4);
    }

    @Test public void movingMaskRecolorsOnlyTheCoveredPartOfALabelAndCanLeaveItsBounds() {
        for (String name : new String[]{"潮汐", "画布"}) {
            TextView label = label(name);
            ChoiceRail rail = (ChoiceRail) label.getParent();
            assertFalse(((ViewGroup) rail.getParent()).getClipChildren());
            View lens = rail.getChildAt(0);
            rail.palette(0xff000000, 0xffffffff, 0xff113366, 0xff224477);
            // Fill the glyph layer to test both sides independently of the installed font.
            label.setBackgroundColor(0xff000000);
            int center = label.getLeft() + label.getWidth() / 2;
            lens.setTranslationX(center - lens.getLeft());
            Bitmap pixels = Bitmap.createBitmap(rail.getWidth(), rail.getHeight(), Bitmap.Config.ARGB_8888);
            rail.draw(new Canvas(pixels));
            int y = rail.getHeight() / 2;
            assertEquals(0xff000000, pixels.getPixel(center - 4, y));
            assertEquals(0xffffffff, pixels.getPixel(center + 4, y));
        }
    }

    @Test public void halfwayBetweenStopsTheDropHasAirOnBothSides() {
        DropRail rail = (DropRail) find(root, v -> v instanceof DropRail);
        float density = rail.getResources().getDisplayMetrics().density;
        float gap = Math.min(rail.getWidth() / 6f, 46 * density);
        float origin = rail.getWidth() / 2f;
        long now = SystemClock.uptimeMillis();
        int y = rail.getHeight() / 2;
        rail.dispatchTouchEvent(MotionEvent.obtain(now, now, 0, origin, y, 0));
        rail.dispatchTouchEvent(MotionEvent.obtain(now, now + 100, 2, origin + gap / 2, y, 0));
        Bitmap pixels = Bitmap.createBitmap(rail.getWidth(), rail.getHeight(), Bitmap.Config.ARGB_8888);
        rail.draw(new Canvas(pixels));
        for (float part : new float[]{.2f, .8f}) {
            assertEquals(0, pixels.getPixel(Math.round(origin + gap * part), y) >>> 24);
        }
        assertEquals(255, pixels.getPixel(Math.round(origin + gap * .5f), y) >>> 24);
    }

    @Test public void adhesionColorsTheNearEdgeFirstFromEitherDirection() {
        DropRail rail = (DropRail) find(root, v -> v instanceof DropRail);
        int active = 0xff1144aa;
        float dp = rail.getResources().getDisplayMetrics().density;
        float gap = Math.min(rail.getWidth() / 6f, 46 * dp);
        float radius = Math.min(11 * dp, gap * .265f);
        float origin = rail.getWidth() / 2f;
        int y = rail.getHeight() / 2;
        Bitmap bitmap = Bitmap.createBitmap(rail.getWidth(), rail.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        long now = SystemClock.uptimeMillis();
        for (int idle : new int[]{0xffcccccc, 0x88cccccc}) {
            rail.palette(active, idle);
            for (int direction : new int[]{-1, 1}) {
                float stop = origin + direction * gap;
                int near = (int) (stop - direction * .34f * radius);
                int far = (int) (stop + direction * .34f * radius);
                rail.dispatchTouchEvent(MotionEvent.obtain(now, now, 0, origin, y, 0));
                bitmap.eraseColor(0);
                rail.draw(canvas);
                int untouched = bitmap.getPixel(far, y);
                for (float distance : new float[]{1.45f, .9f}) {
                    float x = stop - direction * distance * radius;
                    rail.dispatchTouchEvent(MotionEvent.obtain(now, now + 100, 2, x, y, 0));
                    bitmap.eraseColor(0);
                    rail.draw(canvas);
                    assertEquals(active, bitmap.getPixel(near, y));
                    int expected = distance > 1 ? untouched : active;
                    int actual = bitmap.getPixel(far, y);
                    assertEquals(expected >>> 24, actual >>> 24);
                    // Gradient and solid paints can round premultiplied channels differently.
                    for (int shift = 0; shift < 24; shift += 8) {
                        assertEquals((expected >> shift) & 255, (actual >> shift) & 255, 1);
                    }
                    if (distance > 1) {
                        int center = bitmap.getPixel((int) stop, y);
                        assertNotEquals(active, center);
                        assertNotEquals(untouched, center);
                    }
                }
                rail.dispatchTouchEvent(MotionEvent.obtain(now, now + 200, 3, origin, y, 0));
                advance(80);
            }
        }
    }

    @Test public void paletteAndThemePersistThroughNavigationAndRecreation() {
        label("山谷").performClick();
        ((Level) find(root, v -> v instanceof Level)).setProgress(37);
        label("风格").performClick();
        described("上一组配色").performClick();
        described("上一组配色").performClick();
        advance(20);
        label("鸢尾紫");
        find(root, v -> "切换深色".contentEquals(String.valueOf(v.getContentDescription()))).performClick();
        android.os.Bundle state = new android.os.Bundle();
        controller.pause().saveInstanceState(state).stop().destroy();
        controller = Robolectric.buildActivity(AtelierActivity.class).setup(state).visible();
        advance(4);
        root = controller.get().findViewById(android.R.id.content);
        assertEquals(2, (int) ReflectionHelpers.getField(controller.get(), "color"));
        assertTrue((boolean) ReflectionHelpers.getField(controller.get(), "dark"));
        label("画布").performClick();
        assertTrue(label("山谷").isSelected());
        label("37%");
    }

    @Test @Config(qualifiers = "h800dp")
    public void dockReversesItsRevealAtTheSameFingerPosition() {
        label("弹力").performClick();
        ((View) label("打开停靠面板").getParent()).performClick();
        advance(80);
        Dock dock = (Dock) find(root, v -> v instanceof Dock);
        View card = find(dock, v -> v instanceof Poster);
        View done = (View) label("完成").getParent();
        View grip = dock.getChildAt(dock.getChildCount() - 1);
        int distance = Math.round(dock.surface().getTranslationY() + dock.surface().getHeight() - dock.getHeight());
        int padding = dock.surface().getPaddingTop() + dock.surface().getPaddingBottom();
        int start = distance - (dock.surface().getHeight() - padding - card.getBottom());
        float partial = start + 30 * dock.getResources().getDisplayMetrics().density;
        long now = SystemClock.uptimeMillis();
        grip.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 12, 0, 0));
        for (float delta : new float[]{partial, distance, partial, 0}) {
            grip.dispatchTouchEvent(MotionEvent.obtain(now, now + 40, MotionEvent.ACTION_MOVE, 12, -delta, 0));
            if (delta == partial) {
                assertEquals(.5f, card.getAlpha(), .03f);
                assertFalse(done.isShown());
            } else {
                assertEquals(delta == distance, done.isEnabled());
                assertEquals(delta == distance, card.isShown());
            }
        }
        grip.dispatchTouchEvent(MotionEvent.obtain(now, now + 80, MotionEvent.ACTION_CANCEL, 12, 0, 0));
        advance(80);
        assertFalse(card.isShown());
    }

    @Test @Config(sdk = 31)
    public void legacyBackClosesDockThenReturnsToCanvasThenExits() {
        ChoiceRail nav = (ChoiceRail) label("画布").getParent();
        label("弹力").performClick();
        ((View) label("打开停靠面板").getParent()).performClick();
        advance(80);
        assertNotNull(find(root, v -> v instanceof Dock));

        AtelierActivity activity = controller.get();
        activity.onBackPressed();
        advance(90);
        assertNull(find(root, v -> v instanceof Dock));
        assertEquals(1, nav.selected());
        assertFalse(activity.isFinishing());

        activity.onBackPressed();
        advance(80);
        assertEquals(0, nav.selected());
        assertFalse(activity.isFinishing());
        activity.onBackPressed();
        assertTrue(activity.isFinishing());
    }

    @Test public void playgroundConnectsDrawerAndConfirmationToThePager() {
        label("弹力").performClick();
        advance(4);
        SwipePager pager = (SwipePager) find(root, v -> v instanceof SwipePager);
        EdgeHandle handle = (EdgeHandle) find(root, v -> v instanceof EdgeHandle);
        assertNotNull(pager);
        assertTrue(handle.performClick());
        advance(75);
        EdgeDrawer drawer = (EdgeDrawer) find(root, v -> v instanceof EdgeDrawer);
        assertTrue(drawer.isRight());
        drawer.rail().getChildAt(2).performClick();
        assertEquals(2, pager.page());
        label("波浪").performClick();
        assertTrue(((OptionRow) label("波浪")).isChecked());
        drawer.dismiss();
        advance(75);
        label("重置演示").performClick();
        advance(75);
        assertNotNull(find(root, v -> v instanceof ConfirmSheet));
        ((View) label("重置").getParent()).performClick();
        advance(75);
        assertEquals(0, pager.page());
        label("画布").performClick();
        assertNull(handle.getParent());
    }

    @Test public void dockCanBeOpenedAgainAfterClosing() {
        label("弹力").performClick();
        for (int i = 0; i < 2; i++) {
            ((View) label("打开停靠面板").getParent()).performClick();
            advance(80);
            Dock dock = (Dock) find(root, v -> v instanceof Dock);
            assertEquals(Dock.Stop.MIDDLE, dock.destination());
            View card = find(dock, v -> v instanceof Poster);
            View done = (View) label("完成").getParent();
            assertFalse(card.isShown());
            assertFalse(done.isShown());
            assertFalse(done.isEnabled());
            ((View) label("展开").getParent()).performClick();
            boolean cardFaded = false;
            boolean buttonFaded = false;
            for (int frame = 0; frame < 80; frame++) {
                advance(1);
                assertTrue(card.getAlpha() >= done.getAlpha());
                cardFaded |= card.getAlpha() > 0 && card.getAlpha() < 1;
                buttonFaded |= done.getAlpha() > 0 && done.getAlpha() < 1;
            }
            assertTrue(cardFaded && buttonFaded);
            assertTrue(done.isEnabled() && done.isShown());
            assertEquals(Dock.Stop.HIGH, dock.destination());
            ((View) label("紧凑").getParent()).performClick();
            advance(80);
            assertFalse(card.isShown());
            assertFalse(done.isShown());
            assertFalse(label("拖动顶部把手，试试不同的停靠高度。").isShown());
            ((View) label("展开").getParent()).performClick();
            advance(80);
            done.performClick();
            advance(90);
            assertNull(find(root, v -> v instanceof Dock));
        }
    }

    private Level field(String name) {
        Level level = (Level) find(root, v -> v instanceof Level && name.equals(v.getContentDescription()));
        assertNotNull(name, level);
        return level;
    }

    @Test public void presetsAndEditorControlBothNavigationAndSpringMotion() {
        label("山谷").performClick();
        dynamics();
        advance(4);
        ChoiceRail nav = (ChoiceRail) label("画布").getParent();
        int i = 0;
        for (String name : new String[]{"轻快", "柔缓", "稳重", "弹性"}) {
            label(name).performClick();
            advance(4);
            double speed = new double[]{1.24, .74, .94, 1.08}[i++];
            assertEquals(speed * 20, nav.componentTheme().motion().spec(MotionTheme.Role.PRESS).omega(), .001);
            assertTrue(label(name).isSelected());
            assertEquals(2, nav.selected());
        }
        label("自定义").performClick();
        field("栏高").setProgress(84 - 36);
        advance(4);
        float dp = nav.getResources().getDisplayMetrics().density;
        assertEquals(Math.round(84 * dp), nav.getHeight());
        int gap = ((ViewGroup.MarginLayoutParams) nav.getLayoutParams()).bottomMargin;
        View workspace = ReflectionHelpers.getField(controller.get(), "workspace");
        assertEquals(gap + nav.getHeight() + Math.round(8 * dp), workspace.getPaddingBottom());
        label("弹簧").performClick();
        field("整体速度").setProgress(50);
        field("按压 · ω").setProgress(40);
        assertEquals(26, nav.componentTheme().motion().spec(MotionTheme.Role.PRESS).omega(), .001);
        label("面板").performClick();
        field("紧凑高度").setProgress(236);
        assertEquals(281, nav.componentTheme().get(ComponentTheme.Key.LOW), 0);
        label("画布").performClick();
        assertTrue(label("山谷").isSelected());
        dynamics();
        label("恢复本页默认").performClick();
        assertEquals(112, nav.componentTheme().get(ComponentTheme.Key.LOW), 0);
        assertEquals(84, nav.componentTheme().get(ComponentTheme.Key.RAIL_HEIGHT), 0);
        label("选择栏").performClick();
        label("恢复本页默认").performClick();
        assertEquals(52, nav.componentTheme().get(ComponentTheme.Key.RAIL_HEIGHT), 0);
        assertEquals(26, nav.componentTheme().motion().spec(MotionTheme.Role.PRESS).omega(), .001);
    }

    @Test public void stalePresetAndSpringIndicesStillOpenTheSavedEditor() {
        AtelierActivity host = controller.get();
        var preferences = host.getSharedPreferences("lab-controls", 0);
        preferences.edit().putInt("preset", 99).putInt("base/preset", 99)
                .putFloat("PRESS.w", 31).putFloat("base/PRESS.w", 29)
                .putString("base/paletteName", "海岸").putInt("base/THUMB", 0xff123456).apply();
        Bundle saved = new Bundle();
        saved.putBoolean("editing", true);
        saved.putString("labGroup", "弹簧");
        saved.putInt("labPart", 99);
        AtelierLab lab = new AtelierLab(host, saved, () -> { });
        View panel = lab.motionPanel(false, 0xff222222, 0xff225588, null, null, kind -> assertEquals("按钮", kind));
        assertNotNull(find(panel, v -> "按压 · ω".equals(v.getContentDescription())));
        assertNotNull(find(panel, v -> v instanceof TextView label
                && "恢复本页时使用组件默认值。".contentEquals(label.getText())));
        assertEquals(31, lab.theme().motion().spec(MotionTheme.Role.PRESS).omega(), 0);
        View reset = find(panel, v -> v instanceof TextView label && "恢复本页默认".contentEquals(label.getText()));
        assertNotNull(reset);
        reset.performClick();
        assertEquals(MotionTheme.Role.PRESS.base, lab.theme().motion().spec(MotionTheme.Role.PRESS));
        assertFalse(preferences.contains("preset"));
        assertFalse(preferences.contains("base/preset"));
        assertEquals("海岸", lab.namedPreset(true));
        assertEquals(0xff123456, preferences.getInt("base/THUMB", 0));
    }

    @Test public void savedSliderThemeSurvivesColdStartAndReset() {
        dynamics();
        label("自定义").performClick();
        label("滑杆").performClick();
        field("轨道厚度").setProgress(28);
        label("已自动保存");
        controller.pause().stop().destroy();
        controller = Robolectric.buildActivity(AtelierActivity.class).setup().visible();
        advance(4);
        root = controller.get().findViewById(android.R.id.content);
        ChoiceRail nav = (ChoiceRail) label("画布").getParent();
        assertEquals(15, nav.componentTheme().get(ComponentTheme.Key.TRACK_WIDTH), 0);
        dynamics();
        label("自定义").performClick();
        label("滑杆").performClick();
        label("恢复本页默认").performClick();
        assertEquals(6, nav.componentTheme().get(ComponentTheme.Key.TRACK_WIDTH), 0);
        assertTrue(label("明快").isSelected());
    }

    private void touch(View view, int action, float x) {
        long now = SystemClock.uptimeMillis();
        MotionEvent e = MotionEvent.obtain(now, now, action, x, view.getHeight() / 2f, 0);
        assertTrue(view.dispatchTouchEvent(e));
        e.recycle();
    }

    @Test public void draggingPalettesSplitsTheActualSceneAndOnlyReleaseCommits() {
        label("风格").performClick();
        advance(5);
        View rail = described("配色选择");
        float margin = rail.getResources().getDisplayMetrics().density * 18;
        float end = rail.getWidth() - margin;
        float half = end - (end - margin) / 8;
        touch(rail, MotionEvent.ACTION_DOWN, end);
        touch(rail, MotionEvent.ACTION_MOVE, half);
        label("晴空蓝 · 晴湾");
        View poster = find(root, v -> v instanceof Poster);
        int w = poster.getWidth(), h = poster.getHeight();
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        poster.draw(new Canvas(b));
        assertEquals(Ink.SETS[3].paper(), b.getPixel(w / 2 - 3, h / 10));
        assertEquals(Ink.SETS[4].paper(), b.getPixel(w / 2 + 3, h / 10));
        touch(rail, MotionEvent.ACTION_CANCEL, half);
        advance(20);
        label("晴湾");
        touch(rail, MotionEvent.ACTION_DOWN, end);
        touch(rail, MotionEvent.ACTION_MOVE, margin);
        assertEquals(Ink.BAY, controller.get().getPreferences(0).getInt("color", Ink.BAY));
        touch(rail, MotionEvent.ACTION_UP, margin);
        assertEquals(0, controller.get().getPreferences(0).getInt("color", -1));
        described("上一组配色").performClick();
        assertEquals(Ink.BAY, controller.get().getPreferences(0).getInt("color", -1));
    }

    @Test public void customPalettePreservesManualSwatchesAcrossSuggestionsAndRestart() {
        label("风格").performClick();
        label("自定义配色").performClick();
        EditText code = (EditText) described("强调色 RRGGBB");
        code.setText("#FF9");
        assertFalse(label("应用").isEnabled());
        code.setText("#286582");
        label("暖光").performClick();
        code.setText("FFCCAA");
        label("深色").performClick();
        android.os.Bundle state = new android.os.Bundle();
        controller.pause().saveInstanceState(state).stop().destroy();
        controller = Robolectric.buildActivity(AtelierActivity.class).setup(state).visible();
        root = controller.get().findViewById(android.R.id.content);
        advance(5);
        ((View) label("互补搭配").getParent()).performClick();
        assertNull(Ink.load(controller.get().getPreferences(0)));
        label("应用").performClick();
        Ink custom = Ink.load(controller.get().getPreferences(0));
        assertEquals(0xff286582, custom.mid());
        assertEquals(0xffffccaa, custom.sun());
        assertEquals(Ink.SETS[Ink.BAY].deep(), custom.deep());
        assertNotEquals(Ink.SETS[Ink.BAY].bright(), custom.bright());
        label("自定义配色").performClick();
        field("色相").setProgress(18);
        label("取消").performClick();
        controller.pause().stop().destroy();
        controller = Robolectric.buildActivity(AtelierActivity.class).setup().visible();
        root = controller.get().findViewById(android.R.id.content);
        advance(5);
        label("自选");
        assertEquals(custom, Ink.load(controller.get().getPreferences(0)));
        assertEquals(Ink.CUSTOM, controller.get().getPreferences(0).getInt("color", -1));
    }

    @Test public void presetAndAccessoryChangesAreIndependentAndResetIsLocal() {
        label("风格").performClick();
        label("展开").performClick();
        ((EditText) described("拇指 AARRGGBB")).setText("FFAB5430");
        label("动效").performClick();
        assertTrue(label("明快").isSelected());
        label("柔缓").performClick();
        label("自定义").performClick();
        label("滑杆").performClick();
        field("轨道厚度").setProgress(32);
        label("圆钮").performClick();
        field("拇指半径").setProgress(12);
        label("恢复本页默认").performClick();
        var prefs = controller.get().getSharedPreferences("lab-controls", 0);
        assertEquals(17, prefs.getFloat("TRACK_WIDTH", 0), 0);
        assertFalse(prefs.contains("THUMB_RADIUS"));
        label("明快").performClick();
        assertEquals(0xffab5430, prefs.getInt("THUMB", 0));
        assertEquals(6, prefs.getFloat("TRACK_WIDTH", 0), 0);
        label("配色").performClick();
        label("恢复本页默认").performClick();
        assertFalse(prefs.contains("THUMB"));
        label("动效").performClick();
        assertTrue(label("明快").isSelected());
    }

    @Test @Config(qualifiers = "w360dp" + "-h800dp-mdpi")
    public void phoneKeepsPreviewFixedAndStopsPlaybackForDirectManipulation() {
        dynamics();
        ChoiceRail demo = (ChoiceRail) described("交互预览");
        advance(110);
        assertEquals(1, demo.selected());
        View slot = ReflectionHelpers.getField(controller.get(), "sampleSlot");
        float y = demo.getTop() + demo.getHeight() / 2f;
        long now = SystemClock.uptimeMillis();
        slot.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 30, y, 0));
        slot.dispatchTouchEvent(MotionEvent.obtain(now, now + 40, MotionEvent.ACTION_UP, 30, y, 0));
        advance(150);
        assertEquals("三秒后自动恢复", label("播放").getStateDescription());
        int ring = label("播放").getCompoundDrawables()[0].getLevel();
        assertTrue(ring > 0 && ring < 3000);
        assertEquals(0, demo.selected());
        advance(41);
        assertEquals(1, demo.selected());
        label("暂停").performClick();
        advance(205);
        label("播放");
        assertEquals(1, demo.selected());
        label("自定义").performClick();
        advance(8);
        demo = (ChoiceRail) described("交互预览");
        int[] before = new int[2], after = new int[2];
        demo.getLocationInWindow(before);
        ScrollView scroll = ReflectionHelpers.getField(controller.get(), "scroll");
        scroll.scrollTo(0, 2000);
        advance(6);
        assertTrue(scroll.getScrollY() > 0);
        demo.getLocationInWindow(after);
        assertArrayEquals(before, after);
        View nav = (View) label("画布").getParent();
        scroll.getLocationInWindow(before);
        nav.getLocationInWindow(after);
        assertTrue(before[1] + scroll.getHeight() < after[1]);
    }

    @Test @Config(qualifiers = "w800dp" + "-h360dp-land-mdpi")
    public void landscapeUsesSeparateColumns() { checkColumns(); }

    @Test @Config(qualifiers = "w1024dp" + "-h768dp-land-mdpi")
    public void tabletUsesSeparateColumns() { checkColumns(); }

    @Test @Config(qualifiers = "w600dp" + "-h320dp-land-mdpi")
    public void shortWindowFitsDockActionsAndKeepsTheMiddleStopDistinct() {
        checkColumns();
        checkWideDock();
    }

    @Test @Config(qualifiers = "w1024dp" + "-h768dp-land-mdpi")
    public void tabletDoesNotClipCenteredDockContent() { checkWideDock(); }

    private void checkWideDock() {
        label("弹力").performClick();
        ((View) label("打开停靠面板").getParent()).performClick();
        advance(85);
        Dock dock = (Dock) find(root, v -> v instanceof Dock);
        float y = dock.surface().getY();
        assertTrue(dock.surface().getWidth() < root.getWidth());
        assertEquals(root.getWidth(), 2 * dock.surface().getLeft() + dock.surface().getWidth(), 1);
        View picture = find(dock, v -> v instanceof Poster);
        View done = (View) label("完成").getParent();
        assertFalse(picture.isShown());
        assertFalse(done.isEnabled());
        ((View) label("展开").getParent()).performClick();
        advance(85);
        assertTrue(dock.surface().getY() < y);
        assertTrue(picture.isShown());
        assertTrue(done.isEnabled());
        int[] left = new int[2], right = new int[2];
        done.getLocationInWindow(left);
        picture.getLocationInWindow(right);
        assertTrue(left[0] + done.getWidth() <= right[0]);
        assertTrue(left[1] + done.getHeight() <= root.getHeight());
        assertTrue(right[1] + picture.getHeight() <= root.getHeight());
        android.graphics.Rect visible = new android.graphics.Rect();
        for (View child : new View[]{picture, done}) {
            assertTrue(child.getGlobalVisibleRect(visible));
            assertEquals(child.getHeight(), visible.height());
            assertEquals(child.getWidth(), visible.width());
        }
    }

    private void checkColumns() {
        ChoiceRail sidebar = (ChoiceRail) label("画布").getParent();
        assertTrue(sidebar.isVertical());
        for (int page : new int[]{1, 0, 2}) {
            long now = SystemClock.uptimeMillis();
            float y = sidebar.getHeight() * (page + .5f) / 3;
            for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
                MotionEvent event = MotionEvent.obtain(now, now, action, sidebar.getWidth() / 2f, y, 0);
                assertTrue(sidebar.dispatchTouchEvent(event));
                event.recycle();
            }
            advance(8);
            assertEquals(page, sidebar.selected());
            assertEquals(page, (int) ReflectionHelpers.getField(controller.get(), "page"));
            ScrollView left = ReflectionHelpers.getField(controller.get(), "leading");
            ScrollView right = ReflectionHelpers.getField(controller.get(), "scroll");
            assertTrue(left.isShown() && right.isShown());
            assertTrue(left.getRight() <= right.getLeft());
            assertTrue(left.getWidth() >= 250 && right.getWidth() >= 250);
            assertEquals(0, left.getScrollY());
            assertTrue(sidebar.isShown());
            assertTrue(sidebar.getRight() <= left.getLeft());
            assertSame(sidebar, label("画布").getParent());
        }
    }

    @Test public void paletteTravelAndStyleToggleKeepTheirMovingViews() {
        label("风格").performClick();
        advance(44);
        View palette = described("配色选择");
        touch(palette, MotionEvent.ACTION_DOWN, 18);
        touch(palette, MotionEvent.ACTION_UP, 18);
        advance(9);
        float between = ReflectionHelpers.getField(palette, "position");
        assertTrue(between > 0 && between < 4);
        advance(44);
        assertEquals(0f, (float) ReflectionHelpers.getField(palette, "position"), 0f);
        ChoiceRail style = (ChoiceRail) label("动效").getParent();
        View indicator = style.getChildAt(0);
        for (String name : new String[]{"动效", "配色", "动效"}) {
            float start = indicator.getTranslationX();
            label(name).performClick();
            advance(4);
            assertSame(style, label(name).getParent());
            float x = indicator.getTranslationX();
            advance(48);
            float end = indicator.getTranslationX();
            assertTrue(x > Math.min(start, end) && x < Math.max(start, end));
        }
    }

    @Test public void onlyBayHasAPaleBarAndBothNavigationModesRoundTrip() {
        label("风格").performClick();
        advance(45);
        ChoiceRail nav = (ChoiceRail) label("画布").getParent();
        for (int i = Ink.BAY - 1; i >= 0; i--) {
            described("上一组配色").performClick();
            advance(30);
            assertEquals(Ink.SETS[i].deep(), pixel(nav));
            assertEquals(Ink.SETS[i].paper(), pixel(nav.getChildAt(0)));
        }
        label("编辑导航").performClick();
        ((EditText) described("栏背景 RRGGBB")).setText("7C2B4F");
        ((EditText) described("选中浮层 RRGGBB")).setText("FFE26C");
        assertEquals(0xff7c2b4f, pixel(nav));
        assertEquals(0xffffe26c, pixel(nav.getChildAt(0)));
        described("切换深色").performClick();
        assertNotEquals(0xff7c2b4f, pixel(nav));
        ((EditText) described("栏背景 RRGGBB")).setText("091E34");
        saveAs("定制导航");
        described("下一组配色").performClick();
        advance(50);
        chooseSaved("配色", "定制导航", false);
        assertEquals(0xff091e34, pixel(nav));
        described("切换浅色").performClick();
        assertEquals(0xff7c2b4f, pixel(nav));
        ((EditText) described("栏背景 RRGGBB")).setText("A12D67");
        label("恢复本页默认").performClick();
        assertEquals(0xff7c2b4f, pixel(nav));
    }

    @Test @Config(qualifiers = "w800dp" + "-h360dp-land-mdpi")
    public void heightAndIconsUpdateTheLiveSideRail() {
        dynamics();
        ChoiceRail rail = (ChoiceRail) label("画布").getParent();
        assertTrue(rail.isVertical());
        label("自定义").performClick();
        field("栏高").setProgress(34);
        advance(5);
        assertEquals(70, rail.getWidth());
        assertEquals(rail.getWidth(), Math.round(rail.componentTheme().get(ComponentTheme.Key.RAIL_HEIGHT)));
        assertTrue(rail.getHeight() > rail.getWidth());
    }

    @Test public void editorAppliesDetailPagesAndRestoresOnlyTheActivePart() {
        dynamics();
        label("自定义").performClick();
        label("手势").performClick();
        advance(4);
        assertTrue(described("交互预览") instanceof SwipePager);
        field("把手触区宽度").setProgress(14);
        AtelierLab lab = ReflectionHelpers.getField(controller.get(), "lab");
        assertEquals(30, lab.theme().get(ComponentTheme.Key.HANDLE_TOUCH_WIDTH), 0);
        label("选项行").performClick();
        field("选项行高").setProgress(30);
        advance(3);
        OptionRow option = (OptionRow) described("交互预览");
        assertEquals(70, option.getMinHeight());
        label("间距").performClick();
        field("选项图标").setProgress(16);
        assertEquals(28, option.getCompoundDrawablesRelative()[0].getBounds().width());
        label("恢复本页默认").performClick();
        assertEquals(20, option.getCompoundDrawablesRelative()[0].getBounds().width());
        assertEquals(70, option.getMinHeight());
        label("卡片").performClick();
        field("主卡比例").setProgress(20);
        dev.spixed.atelier.CardStack cards = (dev.spixed.atelier.CardStack) described("交互预览");
        assertEquals(.9f, cards.getChildAt(1).getScaleX(), .001f);
        android.graphics.drawable.GradientDrawable face =
                (android.graphics.drawable.GradientDrawable) cards.getChildAt(1).getBackground();
        assertEquals(0xff, face.getColor().getDefaultColor() >>> 24);
        label("输入框").performClick();
        field("输入框高度").setProgress(28);
        assertEquals(68, described("交互预览").getMinimumHeight());
        label("表单").performClick();
        label("打开表单").performClick();
        advance(60);
        assertEquals(70, ((OptionRow) form().content().getChildAt(1)).getMinHeight());
    }

    @Test public void feedbackAndEntryColorsBelongToTheSavedPalette() {
        label("风格").performClick();
        advance(6);
        label("展开").performClick();
        ((android.widget.EditText) described("输入文字 AARRGGBB")).setText("#FF394270");
        ((android.widget.EditText) described("提示底色 AARRGGBB")).setText("#FF21242F");
        AtelierLab lab = ReflectionHelpers.getField(controller.get(), "lab");
        assertEquals(0xff21242f, lab.snapshot(true).getInt("NOTICE_SURFACE"));
        assertFalse(lab.snapshot(false).containsKey("FIELD_TEXT_COLOR"));
        label("另存为预设").performClick();
        advance(60);
        dev.spixed.atelier.EntryField field = (dev.spixed.atelier.EntryField) form().content().getChildAt(0);
        assertEquals(0xff394270, field.input().getCurrentTextColor());
    }

    @Test @Config(qualifiers = "w360dp" + "-h800dp-mdpi")
    public void keyboardKeepsThePreviewInputAttachedAndTheAlbumPromptAcceptsEdits() {
        dynamics();
        label("自定义").performClick();
        label("输入框").performClick();
        advance(6);
        EntryField field = (EntryField) described("交互预览");
        assertTrue(field.input().requestFocus());
        field.input().setText("湖");
        java.util.concurrent.atomic.AtomicInteger detaches = new java.util.concurrent.atomic.AtomicInteger();
        field.input().addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) { }
            @Override public void onViewDetachedFromWindow(View view) { detaches.incrementAndGet(); }
        });
        android.view.WindowInsets keyboard = new android.view.WindowInsets.Builder()
                .setInsets(android.view.WindowInsets.Type.ime(), android.graphics.Insets.of(0, 0, 0, 320)).build();
        root.getChildAt(0).dispatchApplyWindowInsets(keyboard);
        advance(6);
        assertSame(field.input(), root.findFocus());
        assertEquals(0, detaches.get());
        field.input().append("畔");
        assertEquals("湖畔", field.input().getText().toString());
        root.getChildAt(0).dispatchApplyWindowInsets(new android.view.WindowInsets.Builder().build());
        advance(5);
        label("表单").performClick();
        TextView open = label("新建相册");
        open.performClick();
        advance(60);
        InputPrompt prompt = (InputPrompt) find(root, view -> view instanceof InputPrompt);
        assertSame(prompt.input(), root.findFocus());
        assertEquals("新建相册", prompt.input().getText().toString());
        assertEquals(0, prompt.input().getSelectionStart());
        assertEquals(4, prompt.input().getSelectionEnd());
        prompt.input().setText("湖畔");
        label("添加到常用相册").performClick();
        prompt.input().onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        advance(90);
        assertNull(prompt.getParent());
        assertEquals("★ 湖畔", open.getText().toString());
    }

    @Test @Config(qualifiers = "w360dp" + "-h800dp-mdpi")
    public void bayFormShowsRadioCardsAndAnEditableControlCode() {
        checkSampleForm(false);
    }

    @Test @Config(qualifiers = "w360dp" + "-h800dp-mdpi")
    public void darkBayFormInPortrait() {
        described("切换深色").performClick();
        advance(6);
        checkSampleForm(true);
    }

    @Test @Config(qualifiers = "w800dp" + "-h360dp-land-mdpi")
    public void darkBayFormKeepsCardContrastAndCodeEntryInLandscape() {
        described("切换深色").performClick();
        advance(6);
        checkSampleForm(true);
    }

    private void checkSampleForm(boolean dark) {
        dynamics();
        label("自定义").performClick();
        label("表单").performClick();
        label("筛选").performClick();
        advance(70);
        OptionRow all = (OptionRow) label("所有内容");
        OptionRow some = (OptionRow) label("部分内容");
        OptionRow photos = (OptionRow) label("图片");
        OptionRow videos = (OptionRow) label("视频");
        assertTrue(all.isCard() && some.isCard() && photos.isCard() && videos.isCard());
        assertEquals(all.getBottom(), some.getTop());
        assertEquals(photos.getBottom(), videos.getTop());
        assertTrue(photos.getTop() > some.getBottom());
        int selected = pixel(all), normal = pixel(some);
        assertNotEquals(selected, normal);
        assertTrue(Ink.contrast(selected, all.getCurrentTextColor()) >= 4.5f);
        assertTrue(Ink.contrast(normal, some.getCurrentTextColor()) >= 4.5f);
        assertEquals(dark, android.graphics.Color.luminance(normal) < .18f);
        some.setPressed(true);
        advance(60);
        assertTrue(Ink.contrast(pixel(some), some.getCurrentTextColor()) >= 4.5f);
        some.setPressed(false);
        some.performClick();
        advance(70);
        assertEquals(normal, pixel(all));
        assertEquals(selected, pixel(some));
        photos.performClick();
        assertFalse(photos.isChecked());
        ((ViewGroup) label("内容来源").getParent()).getChildAt(1).performClick();
        assertTrue(all.isChecked() && !some.isChecked() && !photos.isChecked());
        ((ViewGroup) label("文件类型").getParent()).getChildAt(1).performClick();
        assertTrue(photos.isChecked() && videos.isChecked());
        form().dismiss();
        advance(80);
        label("打开表单").performClick();
        advance(70);
        assertTrue(((OptionRow) label("按名称")).isCard());
        assertFalse(((OptionRow) label("显示说明")).isCard());
        CodeField code = (CodeField) find(form(), v -> v instanceof CodeField);
        assertNotNull(code);
        assertTrue(code.requestFocus());
        code.setCode("123 45");
        advance(70);
        assertTrue(code.isFocused());
        code.setCode("123 450");
        assertNotNull(code.getError());
        code.setCode("123 456");
        assertNull(code.getError());
        label("清空").performClick();
        assertEquals("", code.code());
    }

    @Test public void previewMenuAndPlaybackSettingsUseLocalOverlays() {
        dynamics();
        described("演示设置").performClick();
        advance(48);
        FormSheet sheet = form();
        View check = find(sheet, v -> v instanceof OptionRow row && "液滴".contentEquals(row.getText()));
        check.performClick();
        assertFalse(((OptionRow) check).isChecked());
        label("全选").performClick();
        assertTrue(((OptionRow) check).isChecked());
        sheet.dismiss();
        advance(100);
        View anchor = described("切换参数分类");
        anchor.performClick();
        advance(60);
        Flyout menu = (Flyout) find(root, v -> v instanceof Flyout);
        assertNotNull(menu);
        View target = find(menu, v -> v instanceof OptionRow item && "按钮".contentEquals(item.getText()));
        target.performClick();
        advance(100);
        assertNull(menu.getParent());
        assertTrue(described("交互预览") instanceof dev.spixed.atelier.LensButton);
    }

    @Test public void previewIncludesSixControlsAndFocusesTheEditedComponent() {
        dynamics();
        assertTrue(described("交互预览") instanceof ChoiceRail);
        assertTrue(described("预览导航") instanceof ChoiceRail);
        assertTrue(described("预览滑杆") instanceof Level);
        assertTrue(described("预览液滴") instanceof DropRail);
        assertTrue(label("按住拖动").isShown());
        ((View) label("停靠面板").getParent()).performClick();
        advance(72);
        Dock sheet = (Dock) find(root, v -> v instanceof Dock);
        assertTrue(sheet.isShown());
        sheet.close();
        advance(80);
        label("自定义").performClick();
        label("导航").performClick();
        assertSame(described("交互预览"), label("画面").getParent());
        label("分段").performClick();
        assertSame(described("交互预览"), label("设备").getParent());
        label("液滴").performClick();
        assertTrue(described("交互预览") instanceof DropRail);
        label("收起参数").performClick();
        assertTrue(described("预览导航").isShown());
        assertTrue(label("切换响应").isShown());
    }

    private FormSheet form() {
        FormSheet sheet = (FormSheet) find(root, v -> v instanceof FormSheet);
        assertNotNull(sheet);
        return sheet;
    }

    private void saveAs(String name) {
        label("另存为预设").performClick();
        advance(45);
        FormSheet save = form();
        ((EditText) described("预设名称")).setText(name);
        label("保存").performClick();
        advance(100);
        assertNull(save.getParent());
    }

    private void chooseSaved(String kind, String name, boolean delete) {
        described("管理我的" + kind).performClick();
        advance(45);
        FormSheet list = form();
        if (delete) {
            described("删除预设「" + name + "」").performClick();
            label("删除").performClick();
        } else {
            View row = find(list, v -> v instanceof OptionRow item && name.contentEquals(item.getText()));
            assertNotNull(name, row);
            row.performClick();
        }
        advance(100);
        assertNull(list.getParent());
    }

    @Test public void searchFiltersOnlyPersonalPresetsAndClearingRestoresAll() {
        dynamics();
        saveAs("Trial");
        assertNotNull(find(root, v -> v instanceof dev.spixed.atelier.Notice));
        saveAs("轻柔");
        described("管理我的动效").performClick();
        advance(45);
        assertNull(find(root, v -> v instanceof dev.spixed.atelier.Notice));
        EditText search = (EditText) described("搜索动效预设");
        search.setText("TRI");
        assertTrue(label("Trial").isShown());
        assertFalse(label("轻柔").isShown());
        search.setText("其他");
        assertTrue(label("没有匹配的预设").isShown());
        described(root.getResources().getString(dev.spixed.atelier.R.string.liquidglass_field_clear)).performClick();
        assertTrue(label("Trial").isShown());
        assertTrue(label("轻柔").isShown());
    }

    @Test public void namedMotionPresetsSurviveRestartAndKeepAPageLocalBaseline() {
        dynamics();
        label("自定义").performClick();
        field("栏高").setProgress(36);
        saveAs("办公");
        field("栏高").setProgress(26);
        saveAs("旅行");
        label("稳重").performClick();
        chooseSaved("动效", "办公", false);
        assertEquals(36, field("栏高").getProgress());
        field("栏高").setProgress(20);
        controller.pause().stop().destroy();
        controller = Robolectric.buildActivity(AtelierActivity.class).setup().visible();
        root = controller.get().findViewById(android.R.id.content);
        advance(5);
        dynamics();
        label("自定义").performClick();
        assertEquals(20, field("栏高").getProgress());
        label("恢复本页默认").performClick();
        assertEquals(36, field("栏高").getProgress());
        chooseSaved("动效", "办公", true);
        assertEquals(36, field("栏高").getProgress());
        label("恢复本页默认").performClick();
        assertEquals(16, field("栏高").getProgress());
        chooseSaved("动效", "旅行", false);
        assertEquals(26, field("栏高").getProgress());
        chooseSaved("动效", "旅行", true);
        described("管理我的动效").performClick();
        advance(50);
        assertTrue(label("保存当前动效").isShown());
        form().dismiss();
        advance(100);
        label("明快").performClick();
        assertTrue(label("明快").isSelected());
    }

    @Test public void personalPresetsCannotReplaceBuiltinOrExistingEntries() {
        dynamics();
        saveAs("轻触");
        label("弹性").performClick();
        label("另存为预设").performClick();
        advance(40);
        FormSheet save = form();
        EditText input = (EditText) described("预设名称");
        for (String name : new String[]{"  ", "明快", " 轻触 "}) {
            input.setText(name);
            label("保存").performClick();
            assertNotNull(input.getError());
            assertTrue(save.isShown());
        }
        save.dismiss();
        advance(100);
        chooseSaved("动效", "轻触", false);
        ChoiceRail nav = (ChoiceRail) label("画布").getParent();
        assertEquals(8, nav.componentTheme().get(ComponentTheme.Key.SWELL), 0);
    }

    @Test public void namedPalettesIncludeAccessoryColorsAndLeaveDynamicsAlone() {
        label("风格").performClick();
        label("展开").performClick();
        ((EditText) described("拇指 AARRGGBB")).setText("FF1277AA");
        saveAs("湖边");
        described("上一组配色").performClick();
        advance(20);
        saveAs("山上");
        described("管理我的配色").performClick();
        advance(50);
        dev.spixed.atelier.CardStack stack = (dev.spixed.atelier.CardStack) described("左右滑动预览配色，轻点应用");
        assertEquals("山上", stack.getStateDescription());
        assertTrue(stack.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, null));
        advance(48);
        assertEquals("湖边", stack.getStateDescription());
        stack.performClick();
        advance(90);
        ((EditText) described("拇指 AARRGGBB")).setText("FFEEDD22");
        label("恢复本页默认").performClick();
        assertEquals("#FF1277AA", ((EditText) described("拇指 AARRGGBB")).getText().toString());
        assertEquals(Ink.SETS[Ink.BAY].paper(), Ink.load(controller.get().getPreferences(0)).paper());
        chooseSaved("配色", "山上", true);
        label("动效").performClick();
        assertTrue(label("明快").isSelected());
    }

    @Test public void resetSwatchesUsesTheSelectedPaletteAndLeavesTheDraftCancellable() {
        label("风格").performClick();
        described("上一组配色").performClick();
        advance(24);
        label("自定义配色").performClick();
        ((EditText) described("强调色 RRGGBB")).setText("235689");
        label("应用").performClick();
        label("自定义配色").performClick();
        label("恢复本页默认").performClick();
        assertEquals(ColorMixer.code(Ink.SETS[3].mid()), ((EditText) described("强调色 RRGGBB")).getText().toString());
        label("取消").performClick();
        saveAs("北风");
        label("自定义配色").performClick();
        ((EditText) described("强调色 RRGGBB")).setText("888888");
        label("应用").performClick();
        label("自定义配色").performClick();
        label("恢复本页默认").performClick();
        label("应用").performClick();
        Ink result = Ink.load(controller.get().getPreferences(0));
        assertEquals(0xff235689, result.mid());
        assertEquals(Ink.SETS[3].paper(), result.paper());
    }

    @Test public void editorLivesInSharedLabUiModuleWithoutDuplicateGeneration() {
        assertTrue(dev.spixed.labui.LabControls.class.isAssignableFrom(AtelierLab.class));
        assertFalse(new java.io.File("src/main/java/dev/spixed/atelier/LabControls.java").exists());
        assertFalse(new java.io.File("src/main/java/dev/spixed/atelier/ParameterHelp.java").exists());
        assertFalse(new java.io.File("build/generated/editor").exists());
    }
}
