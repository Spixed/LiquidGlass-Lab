package dev.spixed.atelier;

import static android.view.MotionEvent.*;
import static dev.spixed.atelier.ComponentTheme.Key.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.shadows.ShadowSystemClock;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {31, 33}, qualifiers = "w400dp-h900dp-mdpi")
public class EdgeControlsTest {
    private final ComponentTheme theme = ComponentTheme.defaults();
    private Activity activity;
    private FrameLayout root;
    private long down;

    @Before public void attach() {
        ShadowChoreographer.setPaused(true);
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        root = new FrameLayout(activity);
        activity.setContentView(root);
        frames(4);
        layout(360, 720);
    }

    private void frames(int count) {
        for (int i = 0; i < count; i++) {
            ShadowSystemClock.advanceBy(Duration.ofMillis(16));
            shadowOf(Looper.getMainLooper()).idle();
        }
    }

    private void layout(int width, int height) {
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, height);
    }

    private void send(int action, float x, float y, int elapsed) {
        if (action == ACTION_DOWN) down = SystemClock.uptimeMillis();
        int[] location = new int[2];
        root.getLocationOnScreen(location);
        MotionEvent event = MotionEvent.obtain(down, down + elapsed, action, x + location[0], y + location[1], 0);
        event.offsetLocation(-location[0], -location[1]);
        assertTrue(root.dispatchTouchEvent(event));
        event.recycle();
    }

    private View label(View view, String name) {
        if (view instanceof TextView text && name.contentEquals(text.getText())) return text;
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = label(group.getChildAt(i), name);
                if (found != null) return found;
            }
        }
        return null;
    }

    @Test public void confirmIsOneShotAndAllCancellationRoutesRestoreTheHost() {
        AtomicInteger commits = new AtomicInteger(), closes = new AtomicInteger();
        View behind = new View(activity);
        root.addView(behind);
        ConfirmSheet sheet = new ConfirmSheet(root, theme, "Discard?", "This can’t be undone.");
        sheet.buttons("Keep", "Discard");
        sheet.destructive(true);
        sheet.onConfirm(commits::incrementAndGet);
        sheet.onClosed(closes::incrementAndGet);
        sheet.show();
        sheet.show();
        layout(360, 720);
        frames(4);
        assertTrue(sheet.surface().getTranslationY() > 0);
        frames(70);
        assertEquals(0, sheet.surface().getTranslationY(), 0);
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS, behind.getImportantForAccessibility());
        assertNotNull(label(sheet, "This can’t be undone."));
        ((View) label(sheet, "Keep").getParent()).performClick();
        frames(70);
        assertNull(sheet.getParent());
        sheet.show();
        assertTrue(sheet.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK)));
        frames(70);
        sheet.show();
        layout(360, 720);
        frames(70);
        send(ACTION_DOWN, 12, 30, 0);
        send(ACTION_UP, 12, 30, 40);
        frames(70);
        assertEquals(0, commits.get());
        assertEquals(3, closes.get());
        sheet.show();
        layout(320, 180);
        frames(70);
        View button = (View) label(sheet, "Discard").getParent();
        button.performClick();
        button.performClick();
        assertEquals(1, commits.get());
        frames(70);
        assertNull(sheet.getParent());
        assertEquals(4, closes.get());
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO, behind.getImportantForAccessibility());
    }

    private SwipePager pager() {
        SwipePager pager = new SwipePager(activity);
        for (int i = 0; i < 3; i++) pager.addView(new FrameLayout(activity));
        root.addView(pager, 360, 180);
        layout(360, 720);
        frames(4);
        return pager;
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void destructiveColorUsesTheThemeAndLongContentStaysScrollable() {
        ComponentTheme palette = theme.toBuilder().color(ComponentTheme.Color.DESTRUCTIVE, 0xff990011)
                .color(ComponentTheme.Color.FIELD_ACCENT, 0xff3366ff).build();
        ConfirmSheet sheet = new ConfirmSheet(root, palette, "Reset", "Long text ".repeat(75));
        sheet.buttons("Cancel", "Apply");
        sheet.show();
        frames(75);
        layout(340, 200);
        ScrollView scroll = (ScrollView) sheet.surface().getChildAt(0);
        assertTrue(scroll.canScrollVertically(1));
        View button = (View) label(sheet, "Apply").getParent();
        Bitmap pixels = Bitmap.createBitmap(button.getWidth(), button.getHeight(), Bitmap.Config.ARGB_8888);
        button.draw(new Canvas(pixels));
        assertEquals(0xff3366ff, pixels.getPixel(10, button.getHeight() / 2));
        sheet.destructive(true);
        button.draw(new Canvas(pixels));
        assertEquals(0xff990011, pixels.getPixel(10, button.getHeight() / 2));
        sheet.dismiss();
        frames(75);
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void adjacentPagesMeetAtTheFingerWithoutFadingOrDrawingOutsideThePager() {
        SwipePager pager = pager();
        pager.getChildAt(0).setBackgroundColor(0xff102030);
        pager.getChildAt(1).setBackgroundColor(0xff6789ab);
        pager.setClipChildren(false);
        send(ACTION_DOWN, 300, 90, 0);
        send(ACTION_MOVE, 120, 90, 250);
        Bitmap pixels = Bitmap.createBitmap(400, 180, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(pixels);
        canvas.translate(20 - pager.getScrollX(), 0);
        pager.draw(canvas);
        assertEquals(0, pixels.getPixel(19, 90));
        assertEquals(0xff102030, pixels.getPixel(199, 90));
        assertEquals(0xff6789ab, pixels.getPixel(200, 90));
        assertEquals(0, pixels.getPixel(380, 90));
        send(ACTION_UP, 120, 90, 450);
        frames(80);
    }

    @Test public void releaseAndReboundStartAtTheLastDragPixelAndNeverFade() {
        AtomicInteger hits = new AtomicInteger();
        View below = new View(activity);
        below.setOnTouchListener((v, event) -> { hits.incrementAndGet(); return true; });
        root.addView(below, -1, -1);
        SwipePager pager = pager();
        List<Integer> changes = new ArrayList<>();
        pager.onPageChange(changes::add);
        send(ACTION_DOWN, 300, 90, 0);
        send(ACTION_MOVE, 120, 90, 400);
        assertEquals(180, pager.getScrollX());
        send(ACTION_UP, 120, 90, 650);
        assertEquals(180, pager.getScrollX());
        frames(1);
        assertTrue(pager.getScrollX() >= 180 && pager.getScrollX() < 230);
        for (int i = 0; i < 70; i++) {
            frames(1);
            assertEquals(1, pager.getAlpha(), 0);
            for (int j = 0; j < 3; j++) assertEquals(1, pager.getChildAt(j).getAlpha(), 0);
        }
        assertEquals(360, pager.getScrollX());
        assertEquals(360, pager.getChildAt(1).getLeft());
        send(ACTION_DOWN, 180, 90, 0);
        send(ACTION_MOVE, 240, 90, 300);
        send(ACTION_UP, 240, 90, 600);
        assertEquals(300, pager.getScrollX());
        frames(1);
        assertTrue(pager.getScrollX() >= 300 && pager.getScrollX() < 330);
        frames(80);
        assertEquals(360, pager.getScrollX());
        assertEquals(List.of(1), changes);
        assertEquals(0, hits.get());
    }

    @Test public void shortFlingInterceptsButtonAndEdgePullIsBounded() {
        SwipePager pager = pager();
        LensButton button = new LensButton(activity);
        AtomicInteger clicks = new AtomicInteger();
        button.setOnClickListener(v -> clicks.incrementAndGet());
        ((FrameLayout) pager.getChildAt(0)).addView(button, -1, -1);
        layout(360, 720);
        send(ACTION_DOWN, 200, 60, 0);
        send(ACTION_UP, 200, 60, 15);
        assertEquals(1, clicks.get());
        send(ACTION_DOWN, 200, 60, 0);
        send(ACTION_MOVE, 168, 60, 20);
        send(ACTION_MOVE, 140, 60, 40);
        send(ACTION_UP, 132, 60, 45);
        assertEquals(68, pager.getScrollX());
        assertEquals(1, pager.page());
        assertEquals(1, clicks.get());
        frames(1);
        assertTrue(pager.getScrollX() > 75);
        frames(80);
        pager.setPage(2, false);
        send(ACTION_DOWN, 320, 60, 0);
        send(ACTION_MOVE, 20, 60, 100);
        assertTrue(pager.getScrollX() > 720 && pager.getScrollX() < 810);
        send(ACTION_CANCEL, 20, 60, 150);
        frames(80);
        assertEquals(720, pager.getScrollX());
        assertThrows(IndexOutOfBoundsException.class, () -> pager.setPage(3, true));
    }

    @Test public void pageDistanceIsStrictAndCancellationKeepsTheDestination() {
        SwipePager pager = pager();
        send(ACTION_DOWN, 200, 60, 0);
        send(ACTION_MOVE, 110, 60, 500);
        send(ACTION_UP, 110, 60, 600);
        assertEquals(0, pager.page());
        frames(80);
        pager.applyTheme(theme.toBuilder().set(SWIPE_FRACTION, .2f).build());
        send(ACTION_DOWN, 200, 60, 0);
        send(ACTION_MOVE, 110, 60, 500);
        send(ACTION_UP, 110, 60, 600);
        assertEquals(1, pager.page());
        frames(4);
        int before = pager.getScrollX();
        send(ACTION_DOWN, 240, 60, 0);
        frames(5);
        assertEquals(before, pager.getScrollX());
        send(ACTION_MOVE, 140, 60, 100);
        assertEquals(before + 100, pager.getScrollX(), 1);
        send(ACTION_CANCEL, 140, 60, 200);
        frames(80);
        assertEquals(360, pager.getScrollX());
    }

    @Test public void diagonalPagingAndVerticalScrollingShareTheSameEmptyArea() {
        ScrollView outer = new ScrollView(activity);
        FrameLayout column = new FrameLayout(activity);
        column.setMinimumHeight(1000);
        outer.addView(column, -1, -2);
        SwipePager pager = new SwipePager(activity);
        pager.addView(new View(activity));
        pager.addView(new View(activity));
        column.addView(pager, -1, 300);
        root.addView(outer, 360, 400);
        layout(360, 720);
        frames(4);
        send(ACTION_DOWN, 280, 220, 0);
        send(ACTION_MOVE, 180, 190, 80);
        send(ACTION_MOVE, 120, 160, 150);
        send(ACTION_UP, 120, 160, 300);
        assertEquals(1, pager.page());
        assertEquals(0, outer.getScrollY());
        frames(70);
        send(ACTION_DOWN, 260, 240, 0);
        send(ACTION_MOVE, 236, 180, 60);
        send(ACTION_MOVE, 212, 120, 140);
        send(ACTION_MOVE, 188, 60, 200);
        send(ACTION_UP, 188, 60, 300);
        assertTrue(outer.getScrollY() > 0);
        assertEquals(1, pager.page());
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void themedHandleAndMirroredFanDrawSolidPixels() {
        ComponentTheme custom = theme.toBuilder().color(ComponentTheme.Color.FIELD_ACCENT, 0xff0055cc)
                .color(ComponentTheme.Color.FIELD_SURFACE, 0xffffffff).set(RADIAL_HIGHLIGHT, .4f).build();
        EdgeHandle handle = handle();
        handle.applyTheme(custom);
        Bitmap line = Bitmap.createBitmap(24, 72, Bitmap.Config.ARGB_8888);
        handle.draw(new Canvas(line));
        assertEquals(0xff0055cc, line.getPixel(3, 36));
        assertEquals(0, line.getPixel(7, 36));
        assertEquals(0, line.getPixel(3, 7));
        RadialMenu fan = new RadialMenu(root, custom);
        AtomicInteger chosen = new AtomicInteger();
        for (int i = 0; i < 3; i++) fan.item("Test", new ColorDrawable(0xff102030), chosen::incrementAndGet);
        for (boolean right : new boolean[]{false, true}) {
            fan.show(right, 360);
            frames(80);
            layout(360, 720);
            int x = right ? 230 : 130;
            send(ACTION_DOWN, x, 360, 0);
            frames(80);
            layout(360, 720);
            Bitmap pixels = Bitmap.createBitmap(360, 720, Bitmap.Config.ARGB_8888);
            fan.draw(new Canvas(pixels));
            assertEquals(ComponentTheme.mix(0xffffffff, 0xff0055cc, .4f), pixels.getPixel(x, 360));
            send(ACTION_CANCEL, x, 360, 1300);
            frames(80);
        }
        assertEquals(0, chosen.get());
    }

    @Test public void drawerMirrorsAndTracksOutwardDragInBothOrientations() {
        for (boolean right : new boolean[]{false, true}) {
            EdgeDrawer drawer = new EdgeDrawer(root, theme, right);
            drawer.show();
            layout(360, 720);
            frames(70);
            layout(320, 200);
            int[] rail = new int[2], content = new int[2];
            drawer.rail().getLocationInWindow(rail);
            drawer.content().getLocationInWindow(content);
            assertEquals(right, rail[0] > content[0]);
            assertEquals(52, drawer.rail().getWidth());
            assertTrue(drawer.content().getWidth() > 0);
            assertEquals(right ? 320 : drawer.surface().getWidth(), drawer.surface().getRight());
            int sign = right ? 1 : -1;
            send(ACTION_DOWN, 160, 100, 0);
            send(ACTION_MOVE, 160 + sign * 110, 100, 400);
            assertEquals(sign * 110, drawer.surface().getTranslationX(), .01);
            send(ACTION_UP, 160 + sign * 110, 100, 600);
            assertEquals(sign * 110, drawer.surface().getTranslationX(), .01);
            frames(80);
            assertNull(drawer.getParent());
        }
    }

    @Test public void drawerScrollTakesOverFromPressedButtonWithoutClosingOrClicking() {
        EdgeDrawer drawer = new EdgeDrawer(root, theme, false);
        AtomicInteger clicks = new AtomicInteger();
        for (int i = 0; i < 18; i++) {
            LensButton button = new LensButton(activity);
            button.setOnClickListener(v -> clicks.incrementAndGet());
            drawer.content().addView(button, -1, 60);
        }
        drawer.show();
        layout(360, 720);
        frames(80);
        ScrollView column = (ScrollView) drawer.content().getParent();
        send(ACTION_DOWN, 180, 460, 0);
        send(ACTION_MOVE, 169, 400, 120);
        send(ACTION_MOVE, 167, 240, 220);
        send(ACTION_UP, 167, 240, 420);
        assertTrue(column.getScrollY() > 0);
        assertEquals(0, clicks.get());
        assertEquals(0, drawer.surface().getTranslationX(), 0);
        assertTrue(Overlay.dismissTop(root));
        frames(80);
        assertNull(drawer.getParent());
    }

    @Test public void drawerReboundsOnCancelAndThePinnedButtonClosesAfterRailScroll() {
        EdgeDrawer drawer = new EdgeDrawer(root, theme, true);
        for (int i = 0; i < 16; i++) drawer.rail().addView(new LensButton(activity), -1, 60);
        drawer.show();
        frames(75);
        layout(360, 320);
        send(ACTION_DOWN, 130, 190, 0);
        send(ACTION_MOVE, 270, 198, 200);
        send(ACTION_CANCEL, 270, 198, 220);
        frames(80);
        layout(360, 320);
        assertSame(root, drawer.getParent());
        assertEquals(0, drawer.surface().getTranslationX(), .01);
        send(ACTION_DOWN, 330, 250, 0);
        send(ACTION_MOVE, 330, 200, 120);
        send(ACTION_MOVE, 330, 100, 220);
        send(ACTION_UP, 330, 100, 400);
        assertTrue(((ScrollView) drawer.rail().getParent()).getScrollY() > 0);
        send(ACTION_DOWN, 330, 40, 0);
        send(ACTION_UP, 330, 40, 40);
        frames(80);
        assertNull(drawer.getParent());
    }

    private EdgeHandle handle() {
        EdgeHandle handle = new EdgeHandle(activity);
        root.addView(handle, -2, -2);
        layout(360, 720);
        return handle;
    }

    @Test public void handleExcludesOnlyItsBoundsAndPersistsOnLongPressRelease() {
        EdgeHandle handle = handle();
        assertEquals(List.of(new Rect(0, 0, 24, 72)), handle.getSystemGestureExclusionRects());
        AtomicInteger taps = new AtomicInteger(), saves = new AtomicInteger();
        handle.setOnClickListener(v -> taps.incrementAndGet());
        handle.onDock((right, fraction) -> {
            assertTrue(right);
            assertTrue(fraction > .5f);
            saves.incrementAndGet();
        });
        send(ACTION_DOWN, 10, 360, 0);
        send(ACTION_UP, 10, 360, 50);
        assertEquals(1, taps.get());
        send(ACTION_DOWN, 10, 360, 0);
        frames(ViewConfiguration.getLongPressTimeout() / 16 + 2);
        send(ACTION_MOVE, 290, 520, 700);
        assertEquals(0, saves.get());
        send(ACTION_UP, 290, 520, 740);
        frames(70);
        assertEquals(1, saves.get());
        assertEquals(1, taps.get());
        assertEquals(root.getWidth() - 24, handle.getX(), 1);
        handle.applyTheme(theme.toBuilder().set(HANDLE_TOUCH_WIDTH, 36).build());
        layout(720, 360);
        assertEquals(684, handle.getX(), 1);
        assertEquals(handle.fraction() * 288, handle.getY(), 1);
    }

    @Test public void samePointerOpensSelectsAndCancelsMirroredFans() {
        EdgeHandle handle = handle();
        RadialMenu fan = new RadialMenu(root, theme);
        List<Integer> selected = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            int index = i;
            fan.item("Item " + i, null, () -> selected.add(index));
        }
        handle.onSwipeIn(() -> fan.show(handle));
        for (boolean right : new boolean[]{false, true}) {
            layout(360, 720);
            handle.dock(right, .5f);
            int downX = right ? 350 : 10, x = right ? 270 : 90;
            send(ACTION_DOWN, downX, 360, 0);
            send(ACTION_MOVE, x, 360, 100);
            assertSame(root, fan.getParent());
            assertEquals(2, fan.selected());
            send(ACTION_MOVE, x, 240, 200);
            assertEquals(0, fan.selected());
            send(ACTION_UP, x, 240, 250);
            frames(80);
            assertNull(fan.getParent());
            layout(360, 720);
            send(ACTION_DOWN, downX, 360, 0);
            send(ACTION_MOVE, x, 360, 100);
            send(ACTION_MOVE, downX, 360, 200);
            assertEquals("cancel right=" + right, -1, fan.selected());
            send(ACTION_UP, downX, 360, 250);
            frames(80);
            assertNull(fan.getParent());
        }
        assertEquals(List.of(0, 0), selected);
    }
}
