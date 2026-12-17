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
import dev.spixed.prism.LensButton;
import dev.spixed.prism.Level;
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
@Config(sdk = 33, qualifiers = "w400dp-h900dp-mdpi")
public class StudioTest {
    private Stage root;
    private ActivityController<StudioActivity> controller;

    @Before public void launch() throws Exception {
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

    @Test @Config(shadows = Capture.class)
    public void buttonSettlesBeforeTheSheetGoesAway() {
        Capture.requests = 0;
        Capture.delay = 16;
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

    @Test @Config(shadows = Capture.class)
    public void lateCopyCannotReplaceTheFallbackOrReopenTheSheet() {
        Capture.requests = 0;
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
            assertEquals(!darkAbove, (tabs.material().tint() & 0xffffff) == 0x071727);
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
        Level slider = (Level) find(root, v -> v instanceof Level);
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
        Level slider = (Level) find(root, v -> v instanceof Level);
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

    @Test public void presetsAndEditorUpdateLiveOpticsAndViewportWithoutRebuildingThePage() {
        title("材质").performClick();
        tick(10);
        ChoiceRail tabs = (ChoiceRail) title("材质").getParent();
        Level transparency = field("玻璃透明度");
        transparency.setProgress(42);
        title("自定义").performClick();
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
        assertEquals(clearance, content.getPaddingBottom());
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
        title("恢复本页默认").performClick();
        assertEquals(315, tabs.material().profile().angle(), 0);
        assertEquals(56, tabs.componentTheme().get(ComponentTheme.Key.RAIL_HEIGHT), 0);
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
        for (String name : new String[]{"栏高", "导航内边距", "导航字号", "图标大小"}) {
            Level value = field(name);
            value.setProgress(name.equals("栏高") ? 0 : value.getMax());
        }
        tick(6);
        ChoiceRail tabs = (ChoiceRail) title("材质").getParent();
        assertTrue(tabs.getChildAt(0).getHeight() > 0);
        assertEquals(36, tabs.componentTheme().get(ComponentTheme.Key.RAIL_HEIGHT), 0);
        title("恢复本页默认").performClick();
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
        assertEquals(0x30506070, menu.surface().componentTheme().color(ComponentTheme.Color.FLYOUT_VEIL));
        menu.dismiss();
        tick(100);
        assertNull(menu.getParent());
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
        float base = style.forRole(role).blur();
        field("半径进度幂次").setProgress(35);
        field("遮罩进度幂次").setProgress(35);
        assertTrue(style.forRole(role, lab.tuning()).blur() > base);
        assertTrue((style.forRole(role, lab.tuning()).tint() >>> 24) > (style.forRole(role).tint() >>> 24));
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
        assertEquals(35, field("半径进度幂次").getProgress());
        assertEquals(35, field("遮罩进度幂次").getProgress());
        assertEquals(123, field("固定遮罩").getProgress());
        title("恢复本页默认").performClick();
        StudioLab restored = ReflectionHelpers.getField(controller.get(), "lab");
        assertEquals(80, restored.theme().get(ComponentTheme.Key.RAIL_HEIGHT), 0);
        assertEquals(style.forRole(role), style.forRole(role, restored.tuning()));
        assertEquals(style.swatch(1), style.swatch(1, restored.tuning()));
        for (GlassTuning.Param channel : GlassTuning.Param.values()) assertFalse(restored.changed(channel.name()));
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
