package dev.spixed.lakestudio;

import static org.junit.Assert.*;
import dev.spixed.prism.ComponentTheme;
import dev.spixed.prism.GlassStyle;
import dev.spixed.prism.GlassTuning;
import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.PixelCopy;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ScrollView;
import android.widget.TextView;
import dev.spixed.prism.BarTone;
import dev.spixed.prism.BottomFade;
import dev.spixed.prism.ChoiceRail;
import dev.spixed.prism.Dock;
import dev.spixed.prism.DropRail;
import dev.spixed.prism.EntryField;
import dev.spixed.prism.FormSheet;
import dev.spixed.prism.InputPrompt;
import dev.spixed.prism.LensButton;
import dev.spixed.prism.Level;
import dev.spixed.prism.OptionRow;
import dev.spixed.prism.Pane;
import dev.spixed.prism.Stage;
import dev.spixed.prism.TopFade;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.shadows.ShadowSystemClock;
import org.robolectric.util.ReflectionHelpers;

import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "w400dp-h900dp-mdpi", shadows = StudioTest.Capture.class)
public class StudioTest {
    private Stage root;
    private ActivityController<StudioActivity> controller;

    @Before public void launch() throws Exception {
        Capture.requests = 0;
        Capture.delay = 16;
        Capture.destination = null;
        ShadowChoreographer.setPaused(true);
        controller = Robolectric.buildActivity(StudioActivity.class).setup();
        StudioActivity studio = controller.get();
        ExecutorService painter = ReflectionHelpers.getField(studio, "painter");
        painter.submit(() -> {}).get(20, TimeUnit.SECONDS);
        ViewGroup container = studio.findViewById(android.R.id.content);
        root = (Stage) container.getChildAt(0);
        tick(4);
        android.graphics.Bitmap photo = ReflectionHelpers.getField(studio, "lake");
        assertTrue(photo.getWidth() > photo.getHeight());
    }

    @After public void stop() { controller.pause().stop().destroy(); }

    private void tick(int frames) {
        for (int i = 0; i < frames; i++) {
            ShadowSystemClock.advanceBy(Duration.ofMillis(16));
            shadowOf(Looper.getMainLooper()).idle();
        }
    }

    private View find(View view, Predicate<View> match) {
        if (match.test(view)) return view;
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                View result = find(group.getChildAt(i), match);
                if (result != null) return result;
            }
        }
        return null;
    }

    private TextView title(String value) {
        TextView text = (TextView) find(root, v -> v instanceof TextView label && value.contentEquals(label.getText()));
        assertNotNull(value, text);
        return text;
    }

    // Robolectric's PixelCopy replays the window with an unavailable native RuntimeShader binding.
    @Implements(PixelCopy.class)
    public static class Capture {
        static int requests;
        static long delay;
        static Bitmap destination;

        @Implementation protected static void request(Window window, Rect rect, Bitmap target,
                PixelCopy.OnPixelCopyFinishedListener callback, Handler handler) {
            requests++;
            destination = target;
            handler.postDelayed(() -> callback.onPixelCopyFinished(PixelCopy.SUCCESS), delay);
        }
    }

    @Test
    public void buttonSettlesBeforeTheSheetGoesAway() {
        LensButton launcher = (LensButton) title("打开面板").getParent();
        tick(26);
        Dock prepared = ReflectionHelpers.getField(controller.get(), "preparedDock");
        assertNotNull(prepared);
        long now = SystemClock.uptimeMillis();
        launcher.dispatchTouchEvent(MotionEvent.obtain(now, now, 0, 50, 20, 0));
        tick(9);
        assertTrue(launcher.getScaleX() > 1);
        launcher.dispatchTouchEvent(MotionEvent.obtain(now, SystemClock.uptimeMillis(), 1, 50, 20, 0));
        tick(72);
        Dock dock = (Dock) root.getChildAt(1);
        assertSame(prepared, dock);
        assertTrue(dock.isOpen());
        assertEquals(1, Capture.requests);
        assertSame(Capture.destination, ReflectionHelpers.getField(dock.surface(), "snapshot"));
        assertEquals((root.getWidth() + 3) / 4, Capture.destination.getWidth());
        assertEquals((root.getHeight() + 3) / 4, Capture.destination.getHeight());
        assertEquals(1, launcher.getScaleX(), .001);
        assertTrue(launcher.isShown());
        dock.close();
        tick(88);
        assertEquals(1, root.getChildCount());
        assertSame(launcher, title("打开面板").getParent());
    }

    @Test
    public void lateCopyCannotReplaceTheFallbackOrReopenTheSheet() {
        Capture.delay = 2000;
        ((View) title("打开面板").getParent()).performClick();
        tick(12);
        Dock dock = (Dock) root.getChildAt(1);
        assertTrue(dock.isOpen());
        Bitmap fallback = ReflectionHelpers.getField(dock.surface(), "snapshot");
        assertNotNull(fallback);
        assertNotSame(Capture.destination, fallback);
        dock.close();
        tick(140);
        assertEquals(1, Capture.requests);
        assertEquals(1, root.getChildCount());
    }

    @Test
    public void modalGlassNeverReferencesThePageWhilePixelCopyIsPending() {
        Capture.delay = 48;
        title("材质").performClick();
        title("自定义").performClick();
        title("表单").performClick();
        tick(15);
        title("打开表单").performClick();
        FormSheet form = (FormSheet) root.getChildAt(1);
        Bitmap pending = ReflectionHelpers.getField(form.surface(), "snapshot");
        assertNotNull(pending);
        assertNotSame(Capture.destination, pending);
        tick(6);
        assertSame(Capture.destination, ReflectionHelpers.getField(form.surface(), "snapshot"));
        assertEquals((root.getWidth() + 3) / 4, Capture.destination.getWidth());
        form.dismiss();
        tick(90);
        assertNull(ReflectionHelpers.getField(form.surface(), "snapshot"));

        Capture.delay = 320;
        title("新建相册").performClick();
        InputPrompt prompt = (InputPrompt) root.getChildAt(1);
        assertSame(pending, ReflectionHelpers.getField(prompt.surface(), "snapshot"));
        assertSame(prompt.input(), root.findFocus());
        tick(9);
        Bitmap fallback = ReflectionHelpers.getField(prompt.surface(), "snapshot");
        assertNotSame(Capture.destination, fallback);
        assertEquals((root.getHeight() + 3) / 4, fallback.getHeight());
        tick(22);
        assertSame(fallback, ReflectionHelpers.getField(prompt.surface(), "snapshot"));
        assertEquals(2, Capture.requests);
        prompt.dismiss();
        tick(90);
        assertNull(ReflectionHelpers.getField(prompt.surface(), "snapshot"));
    }

    @Test public void captionIsBelowTheMovingLensAndIncludedInItsSource() {
        TextView caption = title("暂停");
        ViewGroup row = (ViewGroup) caption.getParent();
        LensButton play = (LensButton) row.getChildAt(1);
        assertSame(caption, row.getChildAt(0));
        assertSame(caption, ReflectionHelpers.getField(play, "caption"));
        long time = SystemClock.uptimeMillis();
        play.dispatchTouchEvent(MotionEvent.obtain(time, time, 0, 25, 25, 0));
        tick(18);
        play.dispatchTouchEvent(MotionEvent.obtain(time, time + 300, 2, 25, 325, 0));
        assertTrue(play.getY() + play.getHeight() > caption.getY());
        assertEquals(0, caption.getTranslationY(), 0);
        play.dispatchTouchEvent(MotionEvent.obtain(time, time + 400, 3, 25, 325, 0));
    }

    @Test public void titleHasAFeatheredLayerAboveTheScrollableScene() {
        ScrollView page = (ScrollView) find(root, v -> v instanceof ScrollView);
        TopFade mask = (TopFade) find(root, v -> v instanceof TopFade);
        assertEquals(0, page.getTop());
        assertEquals(0, mask.getAlpha(), 0);
        TextView subtitle = title("Prism 通透材质演示");
        TextView heading = title("Liquid Glass");
        assertEquals(1, subtitle.getAlpha(), 0);
        page.scrollTo(0, 70);
        tick(6);
        assertEquals(1, mask.getAlpha(), .001);
        assertEquals(0, subtitle.getAlpha(), 0);
        assertTrue(heading.getTranslationY() > 0);
        assertTrue(title("山间湖畔").getAlpha() < 1);
        Stage background = (Stage) mask.getParent();
        ViewGroup pages = (ViewGroup) background.getParent();
        assertSame(background, pages.getChildAt(0));
        assertSame(page.getParent(), background.getChildAt(0));
        assertTrue(background.getChildAt(1) instanceof BottomFade);
        View footer = background.getChildAt(1);
        View bar = (View) title("探索").getParent();
        assertSame(pages, bar.getParent());
        assertTrue(footer.getTop() < bar.getTop());
        assertEquals(page.getBottom(), footer.getBottom());
        assertEquals(page.getWidth(), footer.getWidth());
        assertTrue(mask.getBottom() > pages.getChildAt(1).getBottom());
        page.scrollTo(0, 0);
        assertEquals(0, mask.getAlpha(), 0);
        assertEquals(1, subtitle.getAlpha(), 0);
        assertEquals(0, heading.getTranslationY(), 0);
        assertEquals(1, title("山间湖畔").getAlpha(), 0);
    }

    @Test public void changingTheSceneSwitchesTopAndBottomInkIndependently() {
        StudioActivity studio = controller.get();
        Stage scene = ReflectionHelpers.getField(studio, "landscape");
        ChoiceRail tabs = (ChoiceRail) title("探索").getParent();
        TextView head = title("Liquid Glass");
        View upper = new View(studio);
        View lower = new View(studio);
        scene.addView(upper, scene.getWidth(), scene.getHeight() / 2);
        scene.addView(lower, new android.widget.FrameLayout.LayoutParams(-1, scene.getHeight() / 2,
                android.view.Gravity.BOTTOM));
        for (boolean darkAbove : new boolean[]{false, true, false}) {
            upper.setBackgroundColor(darkAbove ? 0xff222222 : 0xffeeeeee);
            lower.setBackgroundColor(darkAbove ? 0xffeeeeee : 0xff222222);
            tick(55);
            assertEquals(darkAbove, android.graphics.Color.luminance(head.getCurrentTextColor()) > .5);
            assertEquals(!darkAbove, android.graphics.Color.luminance(title("材质").getCurrentTextColor()) > .5);
            assertEquals(darkAbove ? 0xf7f7f7 : 0x000000, tabs.material().tint() & 0xffffff);
        }
    }

    @Test public void reversingBrightnessStartsFromTheDisplayedColor() {
        StudioActivity studio = controller.get();
        find(root, v -> "暂停背景".equals(v.getContentDescription())).performClick();
        tick(45);
        BarTone tone = ReflectionHelpers.getField(studio, "bottomTone");
        View sample = new View(studio);
        sample.layout(0, 0, 120, 64);
        Rect area = new Rect(0, 0, 120, 64);
        sample.setBackgroundColor(0xffffffff);
        tone.sample(sample, area);
        tone.finish();
        sample.setBackgroundColor(0xff111111);
        tone.sample(sample, area);
        tick(10);
        float partial = tone.surfaceFraction();
        assertTrue(partial > 0 && partial < 1);
        assertTrue(tone.contentFraction() > 0 && tone.contentFraction() < 1);
        int ink = title("探索").getCurrentTextColor();
        sample.setBackgroundColor(0xffffffff);
        tone.sample(sample, area);
        assertEquals(partial, tone.surfaceFraction(), .001);
        assertEquals(ink, title("探索").getCurrentTextColor());
        tick(8);
        assertTrue(tone.surfaceFraction() > 0 && tone.surfaceFraction() < partial);
        assertNotEquals(ink, title("探索").getCurrentTextColor());
        tick(30);
        assertEquals(0, tone.surfaceFraction(), 0);
        assertEquals(0, tone.contentFraction(), 0);
    }

    @Test public void stripesContinueAcrossTheToolbarInBothThemes() {
        View button = find(root, v -> "更换背景".equals(v.getContentDescription()));
        button.performClick();
        tick(40);
        int gridInk = title("Liquid Glass").getCurrentTextColor();
        button.performClick();
        tick(40);
        assertEquals(gridInk, title("Liquid Glass").getCurrentTextColor());
        Landscape sky = (Landscape) find(root, v -> v instanceof Landscape);
        Bitmap scene = Bitmap.createBitmap(sky.getWidth(), sky.getHeight(), Bitmap.Config.ARGB_8888);
        for (boolean dark : new boolean[]{false, true}) {
            sky.scene(null, dark, 2, 0);
            sky.draw(new android.graphics.Canvas(scene));
            int pitch = Math.round(28 * sky.getResources().getDisplayMetrics().density);
            for (int x = 10; x < scene.getWidth() - 10; x += 11) {
                assertEquals(scene.getPixel(x, 10), scene.getPixel(x, 10 + pitch * 6));
            }
        }
    }

    @Test public void movingGlassColorsThePartOfTheIconThatItCovers() {
        TextView label = title("探索");
        ChoiceRail bar = (ChoiceRail) label.getParent();
        Pane lens = (Pane) bar.getChildAt(0);
        bar.palette(0xff101010, 0xff20aaff, lens.material());
        label.setBackgroundColor(0xff101010);
        int center = label.getLeft() + label.getWidth() / 2;
        lens.setX(center);
        Bitmap bitmap = Bitmap.createBitmap(bar.getWidth(), bar.getHeight(), Bitmap.Config.ARGB_8888);
        bar.draw(new android.graphics.Canvas(bitmap));
        assertEquals(0xff101010, bitmap.getPixel(center - 4, bar.getHeight() / 2));
        assertEquals(0xff20aaff, bitmap.getPixel(center + 4, bar.getHeight() / 2));
    }

    @Test public void barOverlapsScrollingContentAndSurvivesNavigation() {
        ScrollView page = (ScrollView) find(root, v -> v instanceof ScrollView);
        ChoiceRail bar = (ChoiceRail) title("探索").getParent();
        assertTrue(page.getBottom() > bar.getTop());
        title("动效").performClick();
        tick(10);
        assertNotNull(find(root, v -> v instanceof DropRail));
        title("材质").performClick();
        tick(12);
        Level slider = field("玻璃透明度");
        slider.setProgress(42);
        title("42%");
        title("深色").performClick();
        tick(30);
        assertTrue(title("深色").isSelected());
        assertSame(bar, title("探索").getParent());
        title("42%");
    }

    private void touchOption(ChoiceRail bar, int target) {
        View label = bar.getChildAt(target + 1);
        float x = label.getLeft() + label.getWidth() * .5f;
        long start = SystemClock.uptimeMillis();
        for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
            MotionEvent event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, x, bar.getHeight() / 2f, 0);
            assertTrue(bar.dispatchTouchEvent(event));
            event.recycle();
            if (action == MotionEvent.ACTION_DOWN) {
                tick(12);
                assertTrue(bar.getChildAt(0).getScaleY() > 1.1f);
                assertEquals(1, label.getAlpha(), 0);
            }
        }
        tick(100);
        assertEquals(target, bar.selected());
        assertEquals(1, bar.getChildAt(0).getScaleY(), .005);
    }

    @Test public void reusingTabsAndChangingSettingsDoesNotConsumeLaterGestures() {
        ChoiceRail bar = (ChoiceRail) title("探索").getParent();
        for (int i : new int[]{0, 0, 1, 2, 1, 2}) touchOption(bar, i);
        assertSame(bar, title("探索").getParent());
        ChoiceRail scenes = (ChoiceRail) title("湖景").getParent();
        for (int i : new int[]{1, 0, 2, 2, 0}) touchOption(scenes, i);
        assertSame(scenes, title("湖景").getParent());
    }

    @Test public void motionPageOffersAnAnchoredMenuAndGroupedSceneOptions() {
        title("动效").performClick();
        tick(40);
        View button = (View) title("更多操作").getParent();
        button.performClick();
        tick(65);
        assertEquals(0, button.getAlpha(), 0);
        title("演示选项").performClick();
        tick(145);
        assertEquals(1, button.getAlpha(), 0);
        dev.spixed.prism.FormSheet form = (dev.spixed.prism.FormSheet) find(root, v -> v instanceof dev.spixed.prism.FormSheet);
        assertNotNull(form);
        title("条纹").performClick();
        assertEquals(2, (int) ReflectionHelpers.getField(controller.get(), "pattern"));
        assertFalse(title("湖景").isSelected());
        title("播放背景").performClick();
        assertFalse((boolean) ReflectionHelpers.getField(controller.get(), "playing"));
        form.dismiss();
        tick(110);
        assertNull(form.getParent());
    }

    @Test public void materialReadoutTracksTheRenderedSwatch() {
        title("材质").performClick();
        tick(10);
        Level slider = field("玻璃透明度");
        slider.setProgress(72);
        title("模糊半径 11 · 采样 1.00\n折射 0.215 · 厚度 0.712");
        Pane swatch = (Pane) title("桌面材质预设").getParent().getParent();
        assertEquals(1, swatch.material().profile().sampling(), .001);
        title("磨砂").performClick();
        assertEquals(0, swatch.material().profile().refraction(), 0);
        title("模糊半径 11 · 采样 1.00\n折射 0.000 · 厚度 0.000");
    }

    @Test public void comparisonReturnsToBlurOnReleaseOrCancel() {
        title("动效").performClick();
        tick(10);
        Pane sample = (Pane) find(root, v -> v instanceof Pane && "对比原图与渐变模糊".contentEquals(
                String.valueOf(v.getContentDescription())));
        for (int action : new int[]{MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL}) {
            long now = SystemClock.uptimeMillis();
            sample.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 12, 12, 0));
            tick(4);
            float first = sample.material().focusRamp();
            assertTrue(first > 0 && first < 5);
            if (action == MotionEvent.ACTION_UP) {
                tick(18);
                assertEquals(0, sample.material().focusRamp(), 0);
            }
            float before = sample.material().focusRamp();
            sample.dispatchTouchEvent(MotionEvent.obtain(now, now + 50, action, 12, 12, 0));
            assertEquals(before, sample.material().focusRamp(), .001);
            tick(5);
            assertTrue(sample.material().focusRamp() > before && sample.material().focusRamp() < 5);
            tick(23);
            assertEquals(5, sample.material().focusRamp(), 0);
        }
    }

    private Level field(String name) {
        Level level = (Level) find(root, v -> v instanceof Level && name.equals(v.getContentDescription()));
        assertNotNull(name, level);
        return level;
    }

    private View described(String name) {
        View view = find(root, v -> name.equals(v.getContentDescription()));
        assertNotNull(name, view);
        return view;
    }

    private android.widget.EditText input(String name) {
        return (android.widget.EditText) described(name);
    }

    @Test public void originalGlassIsNeutralAndExistingPresetIndicesSurviveRestart() throws Exception {
        Pane card = (Pane) title("湖畔时刻").getParent().getParent();
        assertEquals(0xf7f7f7, card.material().tint() & 0xffffff);
        assertEquals(0x19ffffff, card.material().profile().glaze());
        assertEquals(1.2f, card.material().saturation(), .001);
        assertEquals(0x256fff, ((Pane) described("暂停")).material().tint() & 0xffffff);
        title("材质").performClick();
        TextView original = title("原色");
        assertTrue(original.isSelected());
        ViewGroup presets = (ViewGroup) original.getParent();
        assertSame(original, presets.getChildAt(0));
        assertEquals(5, presets.getChildCount());
        title("清透").performClick();
        StudioLab lab = ReflectionHelpers.getField(controller.get(), "lab");
        assertEquals(0, lab.color("preset", -1));
        assertEquals(0xffc4edfa, lab.tuning().color(GlassTuning.Color.SURFACE));
        // Earlier Studio builds stored the selected index and live values without a baseline.
        var saved = controller.get().getSharedPreferences("lab-controls", 0);
        var edit = saved.edit();
        for (String key : saved.getAll().keySet()) if (key.startsWith("base/")) edit.remove(key);
        edit.apply();
        stop();
        launch();
        title("材质").performClick();
        assertTrue(title("清透").isSelected());
        title("原色").performClick();
        title("探索").performClick();
        assertEquals(0xf7f7f7, ((Pane) title("湖畔时刻").getParent().getParent()).material().tint() & 0xffffff);
    }

    @Test public void libraryProtectsBuiltInsAndRestoresNamedColorsAndNumbersIndependently() throws Exception {
        title("材质").performClick();
        title("自定义").performClick();
        field("固定遮罩").setProgress(129);
        title("玻璃色").performClick();
        input("主色 AARRGGBB").setText("#FF123456");
        title("配件色").performClick();
        input("菜单遮罩 AARRGGBB").setText("#28561234");
        title("另存为预设").performClick();
        tick(60);
        android.widget.EditText name = input("预设名称");
        name.setText("原色");
        title("保存").performClick();
        assertNotNull(name.getError());
        name.setText("湖面");
        title("保存").performClick();
        tick(100);
        title("琥珀").performClick();
        title("另存为预设").performClick();
        tick(60);
        input("预设名称").setText("湖面");
        title("保存").performClick();
        assertNotNull(input("预设名称").getError());
        input("预设名称").setText("日落");
        title("保存").performClick();
        tick(100);
        stop();
        launch();
        title("材质").performClick();
        assertEquals("日落", described("管理我的主题").getStateDescription());
        described("管理我的主题").performClick();
        tick(60);
        input("搜索主题预设").setText("山");
        assertTrue(title("没有匹配的预设").isShown());
        input("搜索主题预设").setText("湖");
        assertFalse(title("日落").isShown());
        assertTrue(title("湖面").isShown());
        title("湖面").performClick();
        tick(100);
        StudioLab lab = ReflectionHelpers.getField(controller.get(), "lab");
        assertEquals(129, lab.get("ALPHA", -1), 0);
        assertEquals(0xff123456, lab.tuning().color(GlassTuning.Color.PRIMARY));
        assertEquals(0x28561234, lab.theme().color(ComponentTheme.Color.FLYOUT_VEIL));
        assertEquals(0xff43c8ff, lab.navigationAccent(true));
        title("自定义").performClick();
        field("固定遮罩").setProgress(88);
        title("配件色").performClick();
        input("菜单遮罩 AARRGGBB").setText("#88561234");
        title("恢复本页默认").performClick();
        assertEquals(0x28561234, lab.theme().color(ComponentTheme.Color.FLYOUT_VEIL));
        assertEquals(88, lab.get("ALPHA", -1), 0);
        described("管理我的主题").performClick();
        tick(60);
        described("删除预设「湖面」").performClick();
        title("删除").performClick();
        tick(100);
        assertNull(lab.namedPreset(false));
        title("我的主题 (1)");
        assertEquals(88, lab.get("ALPHA", -1), 0);
        title("光学").performClick();
        title("恢复本页默认").performClick();
        assertFalse(lab.changed("ALPHA"));
        assertEquals(0xff123456, lab.tuning().color(GlassTuning.Color.PRIMARY));
    }

    @Test public void invalidSavedThemeDoesNotReplaceLiveValuesOrResetBaseline() throws Exception {
        var entry = new org.json.JSONObject().put("colors", new org.json.JSONObject())
                .put("numbers", new org.json.JSONObject().put("SATURATION", 10));
        controller.get().getSharedPreferences("theme-presets", 0).edit().putString("错误值", entry.toString()).apply();
        title("材质").performClick();
        title("柔雾").performClick();
        title("自定义").performClick();
        field("固定遮罩").setProgress(128);
        described("管理我的主题").performClick();
        tick(60);
        title("错误值").performClick();
        assertFalse(title("错误值（无法读取）").isEnabled());
        ((dev.spixed.prism.FormSheet) root.getChildAt(1)).dismiss();
        tick(100);
        StudioLab lab = ReflectionHelpers.getField(controller.get(), "lab");
        assertEquals(128, lab.get("ALPHA", -1), 0);
        assertNull(lab.namedPreset(false));
        title("恢复本页默认").performClick();
        assertTrue(title("柔雾").isSelected());
        assertEquals(.82f, lab.get("SATURATION", 0), .001);
    }

    @Test public void previewDropsAdvanceOneStopAndReverseAtTheEnds() {
        title("材质").performClick();
        title("自定义").performClick();
        title("液滴").performClick();
        DropRail dots = (DropRail) described("交互预览");
        assertEquals(2, dots.selected());
        tick(152);
        for (int next : new int[]{3, 4, 3, 2, 1, 0, 1}) {
            assertEquals(next, dots.selected());
            tick(132);
        }
    }

    @Test public void galleryPausesForGesturesAndFollowsTheChosenSpring() {
        title("材质").performClick();
        tick(100);
        ChoiceRail demo = (ChoiceRail) described("交互预览");
        assertEquals(1, demo.selected());
        StudioPreview gallery = (StudioPreview) find(root, v -> v instanceof StudioPreview);
        Rect bounds = new Rect();
        demo.getDrawingRect(bounds);
        gallery.offsetDescendantRectToMyCoords(demo, bounds);
        long now = SystemClock.uptimeMillis();
        for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
            MotionEvent event = MotionEvent.obtain(now, now, action, 30, bounds.centerY(), 0);
            assertTrue(gallery.dispatchTouchEvent(event));
            event.recycle();
        }
        tick(140);
        assertEquals("三秒后自动恢复", title("播放").getStateDescription());
        assertEquals(0, demo.selected());
        tick(60);
        assertEquals(1, demo.selected());
        described("演示设置").performClick();
        tick(60);
        title("分段与导航").performClick();
        ((dev.spixed.prism.FormSheet) root.getChildAt(1)).dismiss();
        tick(230);
        assertEquals(1, demo.selected());
        title("自定义").performClick();
        title("弹簧").performClick();
        title("调节场景  ·  按压   ▾").performClick();
        tick(65);
        title("导航拖动").performClick();
        tick(100);
        assertTrue(described("交互预览") instanceof ChoiceRail);
        field("导航拖动 · ω");
        assertNull(find(root, v -> "按压 · ω".equals(v.getContentDescription())));
    }

    @Test @Config(qualifiers = "w360dp" + "-h800dp-mdpi")
    public void translucentEditorOnPhone() { checkEditor(); }

    @Test @Config(qualifiers = "w800dp" + "-h360dp-land-mdpi")
    public void translucentEditorInLandscape() { checkEditor(); }

    @Test @Config(qualifiers = "w600dp" + "-h320dp-land-night-mdpi")
    public void translucentEditorInCompactDarkLandscape() { checkEditor(); }

    private void checkEditor() {
        title("材质").performClick();
        tick(10);
        StudioEditorPanel panel = (StudioEditorPanel) find(root, v -> v instanceof StudioEditorPanel);
        Pane glass = (Pane) panel.getChildAt(0);
        assertNull(panel.getChildAt(1).getBackground());
        assertTrue(glass.material().blur() > 0);
        assertTrue((glass.material().tint() >>> 24) < 200);
        assertTrue((glass.material().tint() >>> 24) > 0);
        assertTrue(described("交互预览") instanceof ChoiceRail);
        assertTrue(described("预览导航") instanceof ChoiceRail);
        assertTrue(described("预览液滴") instanceof DropRail);
        field("预览滑杆");
        title("按住拖动");
        title("停靠面板");
        title("自定义").performClick();
        tick(10);
        assertTrue(described("交互预览") instanceof Stage);
        View preview = described("交互预览");
        Rect before = new Rect();
        assertTrue(preview.getGlobalVisibleRect(before));
        assertEquals(preview.getHeight(), before.height());
        ChoiceRail navigation = (ChoiceRail) title("材质").getParent();
        ScrollView scroll = ReflectionHelpers.getField(controller.get(), "scroll");
        assertEquals(root.getWidth() >= 600, navigation.isVertical());
        if (navigation.isVertical()) {
            assertTrue(navigation.getRight() < before.left);
            assertTrue(before.right <= scroll.getLeft());
        } else {
            assertTrue(before.bottom <= scroll.getTop());
            assertTrue(scroll.getBottom() <= navigation.getTop());
        }
        assertTrue(glass.getHeight() <= root.getHeight() + 80);
        assertTrue(panel.getHeight() > glass.getHeight());
        field("固定遮罩").setProgress(255);
        assertTrue((glass.material().tint() >>> 24) < 200);
        scroll.scrollTo(0, panel.getHeight() / 2);
        tick(10);
        Rect visible = new Rect();
        assertTrue(glass.getGlobalVisibleRect(visible));
        assertTrue(visible.height() >= Math.min(scroll.getHeight(), panel.getHeight() / 2));
        Rect after = new Rect();
        assertTrue(preview.getGlobalVisibleRect(after));
        assertEquals(before, after);
        title("玻璃色").performClick();
        tick(8);
        assertTrue(input("主色 AARRGGBB").isShown());
        title("收起参数").performClick();
        tick(10);
        assertTrue(described("交互预览") instanceof ChoiceRail);
        assertTrue(described("预览导航") instanceof ChoiceRail);
    }

    @Test public void presetsAndEditorUpdateLiveOpticsAndViewportWithoutRebuildingThePage() {
        title("材质").performClick();
        tick(10);
        ChoiceRail tabs = (ChoiceRail) title("材质").getParent();
        Level transparency = field("玻璃透明度");
        transparency.setProgress(42);
        title("自定义").performClick();
        title("光影").performClick();
        int i = 0;
        for (String name : new String[]{"清透", "柔雾", "琥珀", "夜阑"}) {
            title(name).performClick();
            tick(3);
            int degrees = new int[]{320, 280, 30, 150}[i++];
            assertEquals(degrees, tabs.material().profile().angle(), 0);
            assertEquals(degrees, field("光源方向").getProgress());
            assertTrue(title(name).isSelected());
            assertEquals(42, transparency.getProgress());
            assertSame(tabs, title("材质").getParent());
        }
        ComponentTheme geometry = tabs.componentTheme();
        field("光源方向").setProgress(175);
        assertSame(geometry, tabs.componentTheme());
        Pane example = (Pane) title("拖动预览").getParent();
        assertEquals(175, example.material().profile().angle(), 0);
        assertEquals(175, tabs.material().profile().angle(), 0);
        title("选择栏").performClick();
        field("栏高").setProgress(80 - 36);
        tick(6);
        float density = tabs.getResources().getDisplayMetrics().density;
        assertEquals(Math.round(80 * density), tabs.getHeight());
        int gap = ((ViewGroup.MarginLayoutParams) tabs.getLayoutParams()).bottomMargin;
        int clearance = gap + tabs.getHeight() + Math.round(42 * density);
        View content = ReflectionHelpers.getField(controller.get(), "content");
        ScrollView scroll = (ScrollView) content.getParent();
        assertEquals(clearance + Math.round(8 * density), content.getPaddingBottom()
                + ((ViewGroup.MarginLayoutParams) scroll.getLayoutParams()).bottomMargin);
        assertEquals(clearance, find(root, v -> v instanceof BottomFade).getHeight());
        title("已自动保存");
        title("探索").performClick();
        tick(36);
        assertEquals(clearance - Math.round(42 * density) + Math.round(24 * density), content.getPaddingBottom());
        Dock panel = ReflectionHelpers.getField(controller.get(), "preparedDock");
        assertNotNull(panel);
        assertEquals(175, panel.surface().material().profile().angle(), 0);
        title("材质").performClick();
        title("恢复本页默认").performClick();
        tick(4);
        assertEquals(175, tabs.material().profile().angle(), 0);
        title("光学").performClick();
        title("光影").performClick();
        title("恢复本页默认").performClick();
        assertEquals(150, tabs.material().profile().angle(), 0);
        assertEquals(60, tabs.componentTheme().get(ComponentTheme.Key.RAIL_HEIGHT), 0);
        assertEquals(42, field("玻璃透明度").getProgress());
    }

    @Test public void editorKeepsStopAndThresholdOrdersAtSliderLimits() {
        title("材质").performClick();
        title("自定义").performClick();
        StudioLab lab = ReflectionHelpers.getField(controller.get(), "lab");
        title("面板").performClick();
        field("展开高度").setProgress(0);
        assertEquals(283, lab.theme().get(ComponentTheme.Key.HIGH), 0);
        field("最小面板高度").setProgress(340);
        assertEquals(283, lab.theme().get(ComponentTheme.Key.MIN_HEIGHT), 0);
        title("取色").performClick();
        field("恢复浅色阈值").setProgress(0);
        field("浅色文字阈值").setProgress(99);
        assertEquals(60, lab.theme().get(ComponentTheme.Key.INK_ENTER), 0);
        assertEquals(61, lab.theme().get(ComponentTheme.Key.LIGHT_RETURN), 0);
        title("曲线").performClick();
        field("明暗过渡 · X₁").setProgress(73);
        assertEquals(.73f, lab.theme().toneEase().x1(), .001);
        title("选择栏").performClick();
        field("栏高").setProgress(0);
        title("导航").performClick();
        for (String name : new String[]{"导航内边距", "导航字号", "图标大小"}) {
            Level value = field(name);
            value.setProgress(value.getMax());
        }
        tick(6);
        ChoiceRail tabs = (ChoiceRail) title("材质").getParent();
        assertTrue(tabs.getChildAt(0).getHeight() > 0);
        assertEquals(36, tabs.componentTheme().get(ComponentTheme.Key.RAIL_HEIGHT), 0);
        title("恢复本页默认").performClick();
    }

    @Test @Config(qualifiers = "w360dp" + "-h800dp-mdpi")
    public void keyboardKeepsThePreviewInputAttachedAndTheAlbumPromptAcceptsEdits() {
        title("材质").performClick();
        title("自定义").performClick();
        title("输入框").performClick();
        tick(6);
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
        root.dispatchApplyWindowInsets(keyboard);
        tick(6);
        assertSame(field.input(), root.findFocus());
        assertEquals(0, detaches.get());
        field.input().append("畔");
        assertEquals("湖畔", field.input().getText().toString());
        root.dispatchApplyWindowInsets(new android.view.WindowInsets.Builder().build());
        tick(5);
        title("表单").performClick();
        TextView open = title("新建相册");
        open.performClick();
        tick(60);
        InputPrompt prompt = (InputPrompt) find(root, view -> view instanceof InputPrompt);
        assertSame(prompt.input(), root.findFocus());
        assertEquals("新建相册", prompt.input().getText().toString());
        assertEquals(0, prompt.input().getSelectionStart());
        assertEquals(4, prompt.input().getSelectionEnd());
        prompt.input().setText("湖畔");
        title("添加到常用相册").performClick();
        prompt.input().onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        tick(90);
        assertNull(prompt.getParent());
        assertEquals("★ 湖畔", open.getText().toString());
    }

    private static void assertGlass(Pane pane) {
        assertNotNull(pane.material().profile());
        assertTrue(pane.material().profile().refraction() > .1f);
        assertTrue(pane.material().profile().depth() > 0);
        assertTrue(pane.material().shine() > 0);
        int alpha = pane.material().tint() >>> 24;
        assertTrue(alpha > 0 && alpha < 200);
    }

    @Test public void detailComponentsUseTranslucentRefractiveSurfaces() {
        title("材质").performClick();
        title("自定义").performClick();
        title("输入框").performClick();
        EntryField entry = (EntryField) described("交互预览");
        assertGlass(entry.surface());
        assertNull(entry.input().getBackground());
        title("卡片").performClick();
        ViewGroup stack = (ViewGroup) described("交互预览");
        assertEquals(3, stack.getChildCount());
        for (int i = 0; i < stack.getChildCount(); i++) assertGlass((Pane) stack.getChildAt(i));
        assertNotEquals(((Pane) stack.getChildAt(0)).material().tint(), ((Pane) stack.getChildAt(1)).material().tint());
        title("提示").performClick();
        title("显示短提示").performClick();
        assertGlass((dev.spixed.prism.Notice) root.getChildAt(1));
        title("表单").performClick();
        title("新建相册").performClick();
        InputPrompt prompt = (InputPrompt) root.getChildAt(1);
        assertGlass(prompt.surface());
        assertGlass(prompt.field().surface());
    }

    @Test public void menuPreviewUsesTheEditedPrismTheme() {
        title("材质").performClick();
        title("自定义").performClick();
        title("配件色").performClick();
        android.widget.EditText veil = (android.widget.EditText) find(root,
                v -> "菜单遮罩 AARRGGBB".equals(v.getContentDescription()));
        veil.setText("#30506070");
        title("菜单").performClick();
        field("菜单宽度").setProgress(52);
        title("展开菜单  ▾").performClick();
        tick(80);
        dev.spixed.prism.Flyout menu = (dev.spixed.prism.Flyout) find(root, v -> v instanceof dev.spixed.prism.Flyout);
        assertEquals(212, menu.surface().getWidth());
        assertGlass(menu.surface());
        assertEquals(0x30506070, menu.surface().componentTheme().color(ComponentTheme.Color.FLYOUT_VEIL));
        menu.dismiss();
        tick(100);
        assertNull(menu.getParent());
    }

    @Test public void sampleFormKeepsRadioAndSwitchBehaviorAndDismissesOnDone() {
        title("材质").performClick();
        title("自定义").performClick();
        title("表单").performClick();
        tick(15);
        Level padding = field("表单顶部留白");
        padding.setProgress(padding.getMax());
        title("打开表单").performClick();
        tick(80);
        Pane surface = ((dev.spixed.prism.FormSheet) root.getChildAt(1)).surface();
        assertGlass(surface);
        assertEquals(ComponentTheme.Key.FORM_TOP_PADDING.max, surface.componentTheme().get(ComponentTheme.Key.TOP_PADDING), 0);
        OptionRow name = (OptionRow) title("按名称");
        OptionRow time = (OptionRow) title("按时间");
        OptionRow details = (OptionRow) title("显示说明");
        assertTrue(name.isChecked());
        assertFalse(time.isChecked());
        assertTrue(details.isChecked());
        time.performClick();
        details.performClick();
        assertFalse(name.isChecked());
        assertTrue(time.isChecked());
        assertFalse(details.isChecked());
        title("完成").performClick();
        tick(100);
        assertNull(find(root, v -> v instanceof dev.spixed.prism.FormSheet));
        title("打开表单").performClick();
        assertTrue(((OptionRow) title("按名称")).isChecked());
        assertTrue(((OptionRow) title("显示说明")).isChecked());
    }

    @Test public void colorInputValidatesAndEveryGroupCanRebind() {
        title("材质").performClick();
        title("自定义").performClick();
        title("玻璃色").performClick();
        android.widget.EditText color = (android.widget.EditText) find(root,
                v -> "主色 AARRGGBB".equals(v.getContentDescription()));
        color.setText("#12");
        assertNotNull(color.getError());
        color.setText("#FF3456AB");
        assertNull(color.getError());
        StudioLab lab = ReflectionHelpers.getField(controller.get(), "lab");
        assertEquals(0xff3456ab, lab.tuning().color(dev.spixed.prism.GlassTuning.Color.PRIMARY));
        for (String name : new String[]{"滑杆", "液滴", "按钮", "面板", "弹簧", "曲线", "配件色",
                "菜单", "表单", "选项行", "输入框", "提示", "卡片", "渐隐", "取色"}) {
            title(name).performClick();
            tick(1);
            assertTrue(title(name).isSelected());
        }
        field("采样列数").setProgress(30);
        assertEquals(31, lab.theme().get(ComponentTheme.Key.COLUMNS), 0);
        title("恢复本页默认").performClick();
    }

    @Test public void opticalEditorWarpsPinsAndRestoresOnlyTheCurrentCategory() throws Exception {
        title("材质").performClick();
        title("自定义").performClick();
        tick(4);
        View panel = (View) title("主题预设").getParent().getParent();
        assertTrue(panel.getWidth() > .90f * root.getWidth());
        StudioLab lab = ReflectionHelpers.getField(controller.get(), "lab");
        GlassStyle style = new GlassStyle(50, false, true, false);
        GlassStyle.Role role = GlassStyle.Role.BUTTON;
        GlassTuning original = lab.tuning();
        float base = style.forRole(role, original).blur();
        title("进度").performClick();
        field("半径进度幂次").setProgress(35);
        field("遮罩进度幂次").setProgress(35);
        assertTrue(style.forRole(role, lab.tuning()).blur() > base);
        assertTrue((style.forRole(role, lab.tuning()).tint() >>> 24) > (style.forRole(role, original).tint() >>> 24));
        title("基础").performClick();
        field("固定半径").setProgress(36);
        field("固定遮罩").setProgress(123);
        assertEquals(18, style.forRole(role, lab.tuning()).blur(), 0);
        assertEquals(123, style.forRole(role, lab.tuning()).tint() >>> 24);
        find(root, v -> "解除固定 · 固定半径".equals(v.getContentDescription())).performClick();
        assertEquals(new GlassStyle(25, false, true, false).forRole(role).blur(), style.forRole(role, lab.tuning()).blur(), .0001);
        field("预览半径").setProgress(24);
        Pane sample = (Pane) title("桌面材质预设").getParent().getParent();
        assertEquals(24, sample.material().blur() * root.getResources().getDisplayMetrics().density, .001);
        title("选择栏").performClick();
        field("栏高").setProgress(44);
        stop();
        launch();
        title("材质").performClick();
        title("自定义").performClick();
        assertEquals(24, field("预览半径").getProgress());
        assertEquals(123, field("固定遮罩").getProgress());
        title("恢复本页默认").performClick();
        assertEquals("自动", field("固定遮罩").getStateDescription());
        title("进度").performClick();
        assertEquals(35, field("半径进度幂次").getProgress());
        assertEquals(35, field("遮罩进度幂次").getProgress());
        title("恢复本页默认").performClick();
        StudioLab restored = ReflectionHelpers.getField(controller.get(), "lab");
        assertEquals(80, restored.theme().get(ComponentTheme.Key.RAIL_HEIGHT), 0);
        assertEquals(style.forRole(role, original), style.forRole(role, restored.tuning()));
        assertEquals(style.swatch(1, original), style.swatch(1, restored.tuning()));
        assertFalse(restored.changed("PREVIEW_PIXELS"));
        assertFalse(restored.changed("ALPHA"));
    }

    @Test public void cancellingAnOpticalDragKeepsTheChannelAutomatic() {
        title("材质").performClick();
        title("自定义").performClick();
        tick(4);
        Level control = field("固定半径");
        StudioLab lab = ReflectionHelpers.getField(controller.get(), "lab");
        long now = SystemClock.uptimeMillis();
        control.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 30, 20, 0));
        control.dispatchTouchEvent(MotionEvent.obtain(now, now + 16, MotionEvent.ACTION_MOVE, 180, 20, 0));
        assertTrue(lab.changed("RADIUS"));
        title("松手后自动保存");
        control.dispatchTouchEvent(MotionEvent.obtain(now, now + 32, MotionEvent.ACTION_CANCEL, 180, 20, 0));
        assertFalse(lab.changed("RADIUS"));
        assertFalse(controller.get().getSharedPreferences("lab-controls", 0).contains("RADIUS"));
        assertEquals("自动", control.getStateDescription());
    }

    @Test public void editorLivesInSharedLabUiModuleWithoutDuplicateGeneration() {
        assertTrue(dev.spixed.labui.LabControls.class.isAssignableFrom(StudioLab.class));
        assertFalse(new java.io.File("src/main/java/dev/spixed/lakestudio/LabControls.java").exists());
        assertFalse(new java.io.File("src/main/java/dev/spixed/lakestudio/ParameterHelp.java").exists());
        assertFalse(new java.io.File("build/generated/editor").exists());
    }
}
