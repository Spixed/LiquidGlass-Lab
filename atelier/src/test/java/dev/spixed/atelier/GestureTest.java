package dev.spixed.atelier;

import static org.junit.Assert.*;
import static dev.spixed.atelier.ComponentTheme.Key.*;
import static dev.spixed.atelier.MotionTheme.Role.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Bundle;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;
import android.widget.ScrollView;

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
@Config(sdk = {Config.OLDEST_SDK, 33}, qualifiers = "w400dp-h900dp-mdpi")
public class GestureTest {
    private Activity activity;
    private FrameLayout root;
    private long down;

    @Before public void attach() {
        ShadowChoreographer.setPaused(true);
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        root = new FrameLayout(activity);
        activity.setContentView(root);
    }

    private void present(View view, int height) {
        root.addView(view, 360, height);
        root.measure(View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 360, 720);
    }

    private void frames(int count) {
        for (int i = 0; i < count; i++) {
            ShadowSystemClock.advanceBy(Duration.ofMillis(16));
            shadowOf(Looper.getMainLooper()).idle();
        }
    }

    private void send(View v, int action, float x, float y) {
        if (action == MotionEvent.ACTION_DOWN) down = SystemClock.uptimeMillis();
        MotionEvent event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0);
        assertTrue(v.dispatchTouchEvent(event));
        event.recycle();
    }

    private void layoutHost() {
        root.measure(View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 360, 720);
    }

    @Test public void menuCanReverseBeforeTheFirstFrameAndRestoreTheTrigger() {
        View anchor = new View(activity);
        anchor.setAlpha(.7f);
        present(anchor, 48);
        frames(4);
        AtomicInteger closed = new AtomicInteger();
        Flyout menu = new Flyout(root, ComponentTheme.defaults(), -1, 0xff121212, 0xff1111aa);
        menu.item("Alpha", null, true, () -> {});
        menu.onClosed(closed::incrementAndGet);
        menu.show(anchor);
        assertTrue(Overlay.dismissTop(root));
        frames(4);
        assertNull(menu.getParent());
        menu.show(anchor);
        layoutHost();
        frames(5);
        assertTrue(menu.surface().getScaleX() < 1);
        frames(70);
        assertEquals(0, anchor.getAlpha(), 0);
        assertTrue(Overlay.dismissTop(root));
        frames(95);
        assertEquals(.7f, anchor.getAlpha(), .001);
        assertEquals(2, closed.get());
        assertFalse(Overlay.dismissTop(root));
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void flyoutHeightLeadsWidthThenWidthOvershootsAndSettles() {
        View anchor = new View(activity);
        present(anchor, 48);
        frames(4);
        Flyout menu = new Flyout(root, ComponentTheme.defaults(), -1, -2, -3);
        for (int i = 0; i < 4; i++) menu.item("Row " + i, null, false, () -> {});
        menu.show(anchor);
        layoutHost();
        frames(5);
        assertTrue(menu.surface().getScaleY() > menu.surface().getScaleX());
        float peakWidth = 0, peakHeight = 0;
        for (int i = 0; i < 35; i++) {
            frames(1);
            peakWidth = Math.max(peakWidth, menu.surface().getScaleX());
            peakHeight = Math.max(peakHeight, menu.surface().getScaleY());
        }
        assertTrue("peak width=" + peakWidth, peakWidth > 1.02f && peakWidth < 1.05f);
        assertTrue("peak height=" + peakHeight, peakHeight > 1 && peakHeight < peakWidth);
        frames(45);
        assertEquals(1, menu.surface().getScaleX(), .001);
        assertEquals(1, menu.surface().getScaleY(), .001);
        menu.dismiss();
        frames(65);
        assertNull(menu.getParent());
        menu.show(anchor);
        layoutHost();
        frames(2);
        menu.dismiss();
        frames(65);
        assertNull(menu.getParent());
        assertEquals(1, anchor.getAlpha(), 0);
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void promptTracksImeAndOnlySubmitsOnce() {
        present(new View(activity), 60);
        InputPrompt prompt = new InputPrompt(root, ComponentTheme.defaults(), "New", -1, -2, -3);
        prompt.option("Favorite", false);
        prompt.input().setText("New");
        AtomicInteger count = new AtomicInteger();
        prompt.onConfirm((text, favorite) -> {
            assertEquals("Lake", text);
            assertTrue(favorite);
            count.incrementAndGet();
        });
        prompt.show();
        layoutHost();
        frames(70);
        assertTrue(prompt.input().hasFocus());
        assertEquals(0, prompt.input().getSelectionStart());
        assertEquals(3, prompt.input().getSelectionEnd());
        float resting = prompt.surface().getY();
        prompt.dispatchApplyWindowInsets(new android.view.WindowInsets.Builder().setInsets(
                android.view.WindowInsets.Type.ime(), android.graphics.Insets.of(0, 0, 0, 260)).build());
        layoutHost();
        frames(65);
        assertTrue(prompt.surface().getY() < resting - 100);
        assertTrue(prompt.input().hasFocus());
        prompt.input().setText(" ");
        prompt.input().onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        assertNotNull(prompt.input().getError());
        assertFalse(prompt.closing);
        prompt.input().setText(" Lake ");
        android.view.ViewGroup body = (android.view.ViewGroup) prompt.field().getParent();
        OptionRow favorite = (OptionRow) body.getChildAt(2);
        assertEquals(OptionRow.Kind.CHECK, favorite.kind());
        favorite.performClick();
        prompt.input().onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        prompt.input().onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        frames(90);
        assertEquals(1, count.get());
        assertNull(prompt.getParent());
        prompt.show();
        assertTrue(Overlay.dismissTop(root));
        frames(5);
        assertEquals(1, count.get());
        assertNull(prompt.getParent());
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void shortPromptTracksImeFramesWithoutRelayoutAndReflowsWhenSpaceRunsOut() {
        present(new View(activity), 60);
        InputPrompt prompt = new InputPrompt(root, ComponentTheme.defaults(), "New", -1, -2, -3);
        prompt.option("Favorite", false);
        prompt.show();
        layoutHost();
        frames(70);
        layoutHost();
        int originalHeight = prompt.surface().getHeight();
        float resting = prompt.surface().getY();
        android.view.WindowInsetsAnimation animation = new android.view.WindowInsetsAnimation(
                android.view.WindowInsets.Type.ime(), null, 250);
        prompt.dispatchWindowInsetsAnimationPrepare(animation);
        prompt.dispatchApplyWindowInsets(ime(240));
        for (int inset : new int[]{0, 60, 160, 240}) {
            prompt.dispatchWindowInsetsAnimationProgress(ime(inset), java.util.List.of(animation));
            assertEquals(resting - inset, prompt.surface().getY(), .01);
            assertFalse(prompt.isLayoutRequested());
        }
        prompt.dispatchWindowInsetsAnimationEnd(animation);
        prompt.dispatchApplyWindowInsets(ime(560));
        layoutHost();
        assertTrue(prompt.surface().getHeight() < originalHeight);
        prompt.dispatchApplyWindowInsets(ime(0));
        layoutHost();
        assertEquals(originalHeight, prompt.surface().getHeight());
        assertTrue(prompt.input().hasFocus());
    }

    private android.view.WindowInsets ime(int bottom) {
        return new android.view.WindowInsets.Builder().setInsets(android.view.WindowInsets.Type.ime(),
                android.graphics.Insets.of(0, 0, 0, bottom)).build();
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void fittedFormMeasuresTheBodyOnceAndHonorsItsViewport() {
        present(new View(activity), 60);
        FormSheet form = new FormSheet(root, ComponentTheme.defaults(), "Form", -1, -2, -3);
        AtomicInteger measures = new AtomicInteger();
        View sample = new View(activity) {
            @Override protected void onMeasure(int width, int height) {
                measures.incrementAndGet();
                super.onMeasure(width, height);
            }
        };
        form.content().addView(sample, -1, 80);
        form.fitContent(true);
        form.show();
        layoutHost();
        int fitted = form.surface().getHeight();
        assertEquals(1, measures.get());
        assertTrue(fitted > 80 && fitted < 540);
        frames(70);
        android.view.WindowInsetsAnimation animation = new android.view.WindowInsetsAnimation(
                android.view.WindowInsets.Type.ime(), null, 250);
        form.dispatchWindowInsetsAnimationPrepare(animation);
        form.dispatchApplyWindowInsets(ime(240));
        layoutHost();
        for (int inset : new int[]{0, 90, 240}) {
            form.dispatchWindowInsetsAnimationProgress(ime(inset), java.util.List.of(animation));
            assertEquals(720 - fitted - inset, form.surface().getY(), .01);
            assertFalse(form.isLayoutRequested());
        }
        form.dispatchWindowInsetsAnimationEnd(animation);
        form.dispatchApplyWindowInsets(ime(0));
        form.fitContent(false);
        layoutHost();
        assertEquals(540, form.surface().getHeight());
        form.fitContent(true);
        layoutHost();
        assertEquals(fitted, form.surface().getHeight());
        form.content().addView(new View(activity), -1, 720);
        layoutHost();
        assertEquals(540, form.surface().getHeight());
        form.dispatchApplyWindowInsets(ime(400));
        layoutHost();
        assertEquals(320, form.surface().getHeight());
        assertTrue(((ScrollView) form.content().getParent()).canScrollVertically(1));
    }

    @Test public void formsMaintainIndependentRadioGroupsAndCloseWithTheShade() {
        present(new View(activity), 44);
        frames(4);
        FormSheet sheet = new FormSheet(root, ComponentTheme.defaults(), "Title", -1, 0xff121212, 0xff1144aa);
        OptionRow first = sheet.option("A", OptionRow.Kind.RADIO, true, () -> {});
        OptionRow next = sheet.option("B", OptionRow.Kind.RADIO, false, () -> {});
        sheet.group("Other");
        OptionRow other = sheet.option("C", OptionRow.Kind.RADIO, true, () -> {});
        OptionRow enabled = sheet.option("D", OptionRow.Kind.SWITCH, true, () -> {});
        sheet.show();
        layoutHost();
        frames(90);
        assertEquals(sheet.getHeight() * .75f, sheet.surface().getHeight(), 1);
        next.performClick();
        enabled.performClick();
        assertTrue(next.isChecked() && other.isChecked());
        assertFalse(first.isChecked() || enabled.isChecked());
        send(sheet, MotionEvent.ACTION_DOWN, 12, 8);
        send(sheet, MotionEvent.ACTION_UP, 12, 8);
        frames(100);
        assertNull(sheet.getParent());
    }

    @Test public void scriptedGesturesHaveIntermediateFramesAndCanBeInterrupted() {
        LensButton button = new LensButton(activity);
        button.dragWithin(30, 20);
        present(button, 50);
        frames(4);
        button.animateDrag(.8f, -.5f, 420);
        frames(16);
        assertTrue(button.getTranslationX() > 10);
        assertTrue(button.getTranslationY() < -5);
        frames(90);
        assertEquals(0, button.getTranslationX(), .01);
        assertThrows(IllegalArgumentException.class, () -> button.animateDrag(Float.NaN, 0, 1));
        Level slider = new Level(activity);
        present(slider, 52);
        slider.animateDragTo(90, 920);
        frames(22);
        assertTrue(slider.getProgress() > 0 && slider.getProgress() < 90);
        send(slider, MotionEvent.ACTION_DOWN, 26, 25);
        send(slider, MotionEvent.ACTION_UP, 26, 25);
        frames(75);
        assertTrue(slider.getProgress() < 10);
        DropRail dots = new DropRail(activity);
        present(dots, 52);
        dots.glideTo(1, 1000);
        frames(18);
        Track track = org.robolectric.util.ReflectionHelpers.getField(dots, "track");
        assertTrue(track.position() > .2f && track.position() < .45f);
        dots.stopGlide();
        frames(75);
        assertEquals(0, dots.selected());
        assertEquals(0, track.position(), .001f);
    }

    @Test public void cardStackSupportsDragCancelAndReversal() {
        CardStack stack = new CardStack(activity);
        for (int i = 0; i < 3; i++) stack.addView(new View(activity), -1, -1);
        present(stack, 152);
        frames(4);
        send(stack, MotionEvent.ACTION_DOWN, 210, 35);
        send(stack, MotionEvent.ACTION_MOVE, 95, 35);
        send(stack, MotionEvent.ACTION_UP, 95, 35);
        frames(50);
        assertEquals(1, stack.selected());
        assertEquals(0, stack.getChildAt(1).getTranslationX(), .01);
        send(stack, MotionEvent.ACTION_DOWN, 200, 35);
        send(stack, MotionEvent.ACTION_MOVE, 50, 35);
        send(stack, MotionEvent.ACTION_CANCEL, 50, 35);
        frames(50);
        assertEquals(1, stack.selected());
        assertEquals(0, stack.getChildAt(1).getTranslationX(), .01);
        stack.select(0, true);
        frames(50);
        assertTrue(stack.getChildAt(0).getTranslationZ() > stack.getChildAt(1).getTranslationZ());
        assertEquals(0, stack.getChildDrawingOrder(3, 2));
        stack.select(1, false);
        assertEquals(1, stack.getChildDrawingOrder(3, 2));
    }

    @Test public void criticalRevealApproachesItsTargetWithoutCrossingIt() {
        frames(4);
        assertTrue(root.isAttachedToWindow());
        Spring spring = new Spring(root, MotionTheme.Role.REVEAL, value -> {});
        spring.seek(1);
        assertTrue(spring.moving());
        for (int i = 0; i < 45; i++) {
            float before = spring.value();
            frames(1);
            assertTrue(spring.value() >= before && spring.value() <= 1);
        }
        assertFalse(spring.moving());
        assertEquals(1, spring.value(), 0);
    }

    @Test public void changingSpringResponseKeepsMomentumUntilTheNextFrame() {
        frames(4);
        assertTrue(root.isAttachedToWindow());
        Spring spring = new Spring(root, MotionTheme.Role.DRAG, value -> {});
        spring.seek(2);
        frames(3);
        float position = spring.value();
        float speed = spring.velocity();
        assertTrue("position=" + position + ", speed=" + speed, position > 0 && speed > 0);
        spring.tune(MotionTheme.Role.SELECT);
        spring.seek(0);
        assertEquals(position, spring.value(), 0);
        assertEquals(speed, spring.velocity(), 0);
        frames(75);
        assertFalse(spring.moving());
        assertEquals(0, spring.value(), 0);
    }

    @Test public void invalidSelectionLeavesBothRailsAtTheirCurrentStop() {
        ChoiceRail tabs = new ChoiceRail(activity, "A", "B");
        DropRail drops = new DropRail(activity, 5);
        tabs.select(1, false);
        drops.select(2, false);
        assertThrows(IndexOutOfBoundsException.class, () -> tabs.select(-1, false));
        assertThrows(IndexOutOfBoundsException.class, () -> drops.select(5, true));
        assertEquals(1, tabs.selected());
        assertEquals(2, drops.selected());
    }

    @Test public void tapsTravelAndNeverOccludeLabels() {
        ChoiceRail rail = new ChoiceRail(activity, "One", "Two", "Three");
        present(rail, 58);
        frames(4);
        View lens = rail.getChildAt(0);
        assertTrue(lens instanceof Pane);
        send(rail, 0, 300, 28);
        frames(9);
        assertTrue(lens.getScaleY() > 1);
        float whileHeld = lens.getTranslationX();
        assertTrue(whileHeld > 0 && whileHeld < 240);
        assertEquals(0, rail.selected());
        assertEquals(1, rail.getChildAt(1).getAlpha(), 0);
        send(rail, 1, 300, 28);
        assertEquals(2, rail.selected());
        assertEquals(whileHeld, lens.getTranslationX(), .001);
        frames(4);
        assertTrue(lens.getTranslationX() > whileHeld && lens.getTranslationX() < 240);
        frames(80);
        assertEquals(240, lens.getTranslationX(), .01);
        assertEquals(1, lens.getScaleY(), .001);
    }

    @Test public void repeatedPressDragCancelAndRetouchKeepOneIndicator() {
        for (boolean navigation : new boolean[]{true, false}) {
            ChoiceRail rail = new ChoiceRail(activity, "A", "B", "C");
            if (navigation) rail.icon(0, new android.graphics.drawable.ColorDrawable());
            present(rail, 52);
            frames(4);
            View lens = rail.getChildAt(0);
            AtomicInteger changes = new AtomicInteger();
            rail.onChange(i -> changes.incrementAndGet());
            for (int round = 0; round < 4; round++) {
                send(rail, MotionEvent.ACTION_DOWN, 60, 26);
                send(rail, MotionEvent.ACTION_UP, 60, 26);
                frames(6);
                assertTrue(lens.getScaleY() > 1.1);
                send(rail, MotionEvent.ACTION_DOWN, 60, 26);
                frames(32);
                assertTrue(lens.getScaleY() > 1.2);
                send(rail, MotionEvent.ACTION_MOVE, 290, 24);
                frames(8);
                assertTrue(lens.getTranslationX() > 150);
                send(rail, MotionEvent.ACTION_CANCEL, 290, 24);
                frames(120);
                assertEquals(0, rail.selected());
                assertEquals(1, lens.getScaleY(), .003);
                assertSame(lens, rail.getChildAt(0));
            }
            assertEquals(0, changes.get());
            root.removeView(rail);
        }
    }

    @Test public void interruptedSlideReturnsToSelection() {
        ChoiceRail rail = new ChoiceRail(activity, "A", "B");
        present(rail, 50);
        send(rail, 0, 60, 20);
        send(rail, 2, 295, 22);
        frames(8);
        assertTrue(rail.getChildAt(0).getTranslationX() > 80);
        send(rail, 3, 295, 22);
        frames(70);
        assertEquals(0, rail.selected());
        assertEquals(0, rail.getChildAt(0).getTranslationX(), .01);
    }

    @Test public void segmentsHandOffTheGestureWhileNavigationUsesTheFirstFinger() {
        MotionEvent.PointerProperties a = new MotionEvent.PointerProperties();
        MotionEvent.PointerProperties b = new MotionEvent.PointerProperties();
        a.id = 0;
        b.id = 5;
        MotionEvent.PointerCoords left = new MotionEvent.PointerCoords();
        MotionEvent.PointerCoords right = new MotionEvent.PointerCoords();
        left.x = 60;
        right.x = 300;
        left.y = right.y = 25;
        for (boolean nav : new boolean[]{true, false}) {
            ChoiceRail rail = new ChoiceRail(activity, "A", "B", "C");
            if (nav) rail.icon(0, new android.graphics.drawable.ColorDrawable());
            rail.select(1, false);
            present(rail, 52);
            frames(3);
            send(rail, MotionEvent.ACTION_DOWN, left.x, left.y);
            for (int action : new int[]{MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                    MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP}) {
                boolean last = action == MotionEvent.ACTION_UP;
                MotionEvent event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, last ? 1 : 2,
                        last ? new MotionEvent.PointerProperties[]{b} : new MotionEvent.PointerProperties[]{a, b},
                        last ? new MotionEvent.PointerCoords[]{right} : new MotionEvent.PointerCoords[]{left, right},
                        0, 0, 1, 1, 0, 0, android.view.InputDevice.SOURCE_TOUCHSCREEN, 0);
                rail.dispatchTouchEvent(event);
                event.recycle();
                frames(4);
            }
            frames(90);
            assertEquals(nav ? 0 : 2, rail.selected());
            assertEquals(1, rail.getScaleY(), .001);
            root.removeView(rail);
        }
    }

    @Test public void verticalPullMovesTheWholeRailWithoutSeparatingTheLensOrText() {
        for (boolean navigation : new boolean[]{false, true}) {
            ScrollView scroll = new ScrollView(activity);
            FrameLayout column = new FrameLayout(activity);
            ChoiceRail rail = new ChoiceRail(activity, "A", "B", "C");
            if (navigation) rail.icon(0, new android.graphics.drawable.ColorDrawable());
            column.addView(rail, 360, 52);
            scroll.addView(column, 360, 1500);
            present(scroll, 640);
            frames(5);
            View lens = rail.getChildAt(0);
            View label = rail.getChildAt(1);
            for (int end : new int[]{MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL}) {
                send(scroll, MotionEvent.ACTION_DOWN, 60, 26);
                frames(45);
                float restingHeight = rail.getScaleY();
                assertTrue(restingHeight > 1);
                float originalY = lens.getScaleY();
                float originalX = lens.getScaleX();
                if (navigation) {
                    assertEquals(62, lens.getHeight() * originalY, .1);
                    assertEquals(1.2f, label.getScaleY(), .001);
                }
                send(scroll, MotionEvent.ACTION_MOVE, 60, 41);
                assertEquals(restingHeight, rail.getScaleY(), .001);
                for (int direction : new int[]{-1, 1}) {
                    for (int step = 1; step <= 12; step++) {
                        send(scroll, MotionEvent.ACTION_MOVE, 60, 26 + direction * step * 12);
                        frames(1);
                    }
                    frames(18);
                    assertTrue(rail.getTranslationY() * direction > 2);
                    assertTrue(rail.getScaleY() > restingHeight);
                    assertEquals(rail.getHeight(), 2 * lens.getY() + lens.getHeight(), .01);
                    assertEquals(rail.getHeight(), 2 * label.getY() + label.getHeight(), .01);
                    assertEquals(originalY, lens.getScaleY(), .001);
                    assertEquals(originalX, lens.getScaleX(), .001);
                    assertEquals(0, scroll.getScrollY());
                }
                send(scroll, end, 60, 170);
                frames(90);
                assertEquals(0, rail.getTranslationY(), .01);
                assertEquals(1, rail.getScaleY(), .001);
                assertEquals(1, rail.getScaleX(), .001);
                assertEquals(0, lens.getTranslationY(), .01);
                assertEquals(0, label.getTranslationY(), .01);
                assertEquals(0, rail.selected());
            }
            root.removeView(scroll);
        }
    }

    @Test public void dragInsideScrollKeepsTheGesture() {
        ScrollView scroll = new ScrollView(activity);
        FrameLayout column = new FrameLayout(activity);
        LensButton lens = new LensButton(activity);
        AtomicInteger clicks = new AtomicInteger();
        lens.setOnClickListener(v -> clicks.incrementAndGet());
        column.addView(lens, 180, 80);
        scroll.addView(column, 360, 1500);
        present(scroll, 650);
        send(scroll, 0, 50, 55);
        send(scroll, 2, 48, -90);
        frames(10);
        assertTrue(lens.getTranslationY() < -5);
        assertEquals(0, scroll.getScrollY());
        send(scroll, 1, 48, -90);
        frames(70);
        assertEquals(0, clicks.get());
        assertEquals(0, lens.getTranslationY(), .01);
    }

    @Test public void buttonLiftTracksOverlappingReturnsAcrossRowsAndRestoresOriginalZ() {
        FrameLayout first = new FrameLayout(activity), second = new FrameLayout(activity);
        root.addView(first, 360, 64);
        root.addView(second, 360, 64);
        second.setTranslationY(64);
        first.setTranslationZ(2);
        first.setClipToPadding(false);
        second.setElevation(9);
        LensButton a = new LensButton(activity), b = new LensButton(activity), c = new LensButton(activity);
        first.addView(a, 150, 64);
        first.addView(b, 150, 64);
        second.addView(c, 150, 64);
        a.setTranslationZ(-1);
        b.setElevation(12);
        a.dragWithin(100, 100);
        a.setMotionTheme(MotionTheme.builder().override(DIRECT, 7, 1).build());
        layoutHost();
        frames(4);
        send(a, MotionEvent.ACTION_DOWN, 60, 30);
        send(a, MotionEvent.ACTION_MOVE, 90, 99);
        assertTrue(a.getZ() > b.getZ());
        assertTrue(first.getZ() > second.getZ());
        assertFalse(first.getClipChildren());
        assertSame(a, first.getChildAt(0));
        assertSame(first, root.getChildAt(0));
        assertFalse(first.isLayoutRequested());
        send(a, MotionEvent.ACTION_UP, 90, 99);
        send(b, MotionEvent.ACTION_DOWN, 24, 20);
        assertTrue(b.getZ() > a.getZ());
        send(b, MotionEvent.ACTION_CANCEL, 24, 20);
        send(c, MotionEvent.ACTION_DOWN, 24, 20);
        assertTrue(second.getZ() > first.getZ());
        frames(60);
        assertTrue("Returning at y=" + a.getTranslationY() + ", z=" + a.getZ(), a.getTranslationY() > 0);
        assertTrue(a.getZ() > b.getZ());
        assertTrue(first.getTranslationZ() > 2);
        send(a, MotionEvent.ACTION_DOWN, 24, 20);
        assertTrue(first.getZ() > second.getZ());
        send(a, MotionEvent.ACTION_CANCEL, 24, 20);
        second.removeView(c);
        assertEquals(0, second.getTranslationZ(), 0);
        assertEquals(0, c.getTranslationZ(), 0);
        frames(150);
        assertEquals(-1, a.getTranslationZ(), 0);
        assertEquals(0, b.getTranslationZ(), 0);
        assertEquals(2, first.getTranslationZ(), 0);
        assertTrue(first.getClipChildren());
        assertFalse(first.getClipToPadding());
        assertTrue(root.getClipChildren());
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void disablingCancelsDragAndClickAndRestoresNestedLabelState() {
        LensButton button = new LensButton(activity);
        FrameLayout content = new FrameLayout(activity);
        android.widget.TextView label = new android.widget.TextView(activity);
        label.setTextColor(0xff102030);
        android.content.res.ColorStateList original = label.getTextColors();
        content.addView(label, 100, 40);
        button.addView(content, -1, -1);
        button.disabledColors(0x10112233, 0xffaaaaaa, 0xffccdde0);
        AtomicInteger clicks = new AtomicInteger();
        button.setOnClickListener(v -> clicks.incrementAndGet());
        label.setOnClickListener(v -> clicks.incrementAndGet());
        present(button, 60);
        send(button, 0, 20, 20);
        send(button, 2, 80, 20);
        frames(6);
        assertTrue(button.getScaleX() > 1);
        button.setEnabled(false);
        assertFalse(button.isPressed());
        assertFalse(button.createAccessibilityNodeInfo().isEnabled());
        assertFalse(button.performClick());
        assertFalse(button.callOnClick());
        assertEquals(1, button.getAlpha(), 0);
        assertEquals(0xffaaaaaa, label.getCurrentTextColor());
        assertEquals(0xff112233, pixels(button).getPixel(180, 30));
        assertEquals(0xffccdde0, pixels(button).getPixel(180, 0));
        button.animateDrag(1, 1, 400);
        for (int action : new int[]{1, 0, 1}) {
            MotionEvent event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, 20, 20, 0);
            button.dispatchTouchEvent(event);
            event.recycle();
        }
        frames(8);
        assertEquals(1, button.getScaleX(), 0);
        assertEquals(0, button.getTranslationX(), 0);
        assertEquals(0, button.getTranslationZ(), 0);
        assertEquals(0, clicks.get());
        button.setEnabled(true);
        assertSame(original, label.getTextColors());
        assertTrue(button.performClick());
        assertEquals(1, clicks.get());
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void sectionClipsStableContentAndReversesFromTheCurrentSpringState() {
        CollapsiblePane pane = new CollapsiblePane(activity);
        View trigger = new View(activity), arrow = new View(activity);
        View content = new View(activity);
        content.setBackgroundColor(0xff226688);
        pane.addView(content, -1, 180);
        pane.bind(trigger, arrow);
        pane.setMotionTheme(MotionTheme.builder().override(EXPAND, 8, 1).override(COLLAPSE, 30, 1).build());
        present(pane, -2);
        frames(4);
        assertEquals(0, pane.getHeight());
        assertEquals(180, content.getHeight());
        trigger.performClick();
        frames(9);
        layoutHost();
        int partial = pane.getHeight();
        assertTrue("Height=" + partial + ", arrow=" + arrow.getRotation(), partial > 0 && partial < 90);
        assertEquals(partial, arrow.getRotation(), 1);
        assertEquals(180, content.getHeight());
        assertEquals(1, content.getAlpha(), 0);
        Bitmap image = Bitmap.createBitmap(360, 180, Bitmap.Config.ARGB_8888);
        pane.draw(new Canvas(image));
        assertEquals(0xff226688, image.getPixel(20, partial - 1));
        assertEquals(0, image.getPixel(20, partial));
        Spring spring = org.robolectric.util.ReflectionHelpers.getField(pane, "height");
        float speed = spring.velocity();
        assertTrue(speed > 0);
        trigger.performClick();
        assertEquals(speed, spring.velocity(), 0);
        assertEquals(partial, pane.getHeight());
        frames(5);
        layoutHost();
        assertTrue(pane.getHeight() < partial);
        assertTrue(spring.velocity() < 0);
        pane.toggle();
        frames(100);
        layoutHost();
        assertTrue(pane.isExpanded());
        assertEquals(180, pane.getHeight());
        assertEquals(180, arrow.getRotation(), 0);
        pane.addView(new View(activity), -1, 40);
        layoutHost();
        assertEquals(220, pane.getHeight());
        pane.setExpanded(false, false);
        layoutHost();
        assertEquals(0, pane.getHeight());
        assertEquals(0, arrow.getRotation(), 0);
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS, pane.getImportantForAccessibility());
    }

    @Test public void movingDropCanBeRetargeted() {
        DropRail drops = new DropRail(activity, 5);
        present(drops, 60);
        send(drops, 0, 305, 25);
        send(drops, 1, 305, 25);
        frames(4);
        assertEquals(4, drops.selected());
        send(drops, 0, 60, 25);
        send(drops, 1, 60, 25);
        frames(70);
        assertEquals(0, drops.selected());
    }

    @Test public void directDragKeepsItsAnchorAndResumesFromRebound() {
        LensButton lens = new LensButton(activity);
        lens.dragWithin(85, 33);
        present(lens, 76);
        frames(4);
        send(lens, MotionEvent.ACTION_DOWN, 100, 30);
        send(lens, MotionEvent.ACTION_MOVE, 150, 100);
        assertEquals(50, lens.getTranslationX(), .01);
        assertEquals(33, lens.getTranslationY(), .01);
        send(lens, MotionEvent.ACTION_UP, 150, 100);
        frames(4);
        float anchor = lens.getTranslationX();
        assertTrue("Position after four release frames: " + anchor, anchor > 0 && anchor < 50);
        send(lens, MotionEvent.ACTION_DOWN, 100, 30);
        send(lens, MotionEvent.ACTION_MOVE, 102, 30);
        assertEquals(anchor + 2, lens.getTranslationX(), .01);
        send(lens, MotionEvent.ACTION_CANCEL, 102, 30);
        frames(80);
        assertEquals(0, lens.getTranslationX(), .01);
    }

    @Test public void buttonsGrowByTheSameDistanceRegardlessOfSize() {
        for (int side : new int[]{40, 50, 168}) {
            LensButton control = new LensButton(activity);
            present(control, 40);
            control.layout(0, 0, side, 40);
            frames(4);
            send(control, MotionEvent.ACTION_DOWN, 20, 20);
            frames(65);
            assertEquals(16, control.getWidth() * (control.getScaleX() - 1), .05);
            send(control, MotionEvent.ACTION_UP, 20, 20);
            frames(80);
            assertEquals(1, control.getScaleX(), .001);
            root.removeView(control);
        }
    }

    @Test public void threeDockHeightsIncludeTheInsetAtFullExtension() {
        Dock dock = new Dock(activity);
        dock.bottomInset(18);
        dock.show(Dock.Stop.MIDDLE);
        present(dock, 720);
        frames(95);
        assertEquals(282, 720 - dock.surface().getTranslationY(), .01);
        dock.show(Dock.Stop.HIGH);
        frames(95);
        assertEquals(478, 720 - dock.surface().getTranslationY(), .01);
        dock.show(Dock.Stop.LOW);
        frames(95);
        assertEquals(112, 720 - dock.surface().getTranslationY(), .01);
    }

    @Test public void sliderDetentAndCancellation() {
        Level slider = new Level(activity);
        present(slider, 52);
        slider.setProgress(35);
        send(slider, 0, 202, 26);
        assertEquals(60, slider.getProgress());
        send(slider, 3, 202, 26);
        send(slider, 0, 215, 26);
        assertEquals(60, slider.getProgress());
        send(slider, 2, 340, 26);
        assertTrue(slider.getProgress() > 90);
        send(slider, 3, 340, 26);
        assertEquals(35, slider.getProgress());
    }

    @Test public void sliderRepaintsAfterThePressAnimationHasStopped() {
        Level level = new Level(activity);
        present(level, 52);
        frames(4);
        send(level, MotionEvent.ACTION_DOWN, 20, 24);
        frames(36);
        for (int x : new int[]{100, 260, 340, 20}) {
            shadowOf(level).clearWasInvalidated();
            send(level, MotionEvent.ACTION_MOVE, x, 24);
            frames(2);
            assertEquals((x - 20) * 100 / 320, level.getProgress());
            assertTrue("Thumb did not invalidate for " + x, shadowOf(level).wasInvalidated());
        }
        send(level, MotionEvent.ACTION_UP, 20, 24);
    }

    @Test public void tapWithinOneFrameStillAnimates() {
        LensButton button = new LensButton(activity);
        present(button, 62);
        frames(4);
        send(button, MotionEvent.ACTION_DOWN, 36, 24);
        send(button, MotionEvent.ACTION_UP, 36, 24);
        float peak = 1;
        for (int i = 0; i < 10; i++) {
            frames(1);
            peak = Math.max(peak, button.getScaleY());
        }
        assertTrue(peak > 1.01f);
        frames(70);
        assertEquals(1, button.getScaleY(), .001);
    }

    @Test public void dockReversesWithoutLateClose() {
        Dock dock = new Dock(activity);
        AtomicInteger closed = new AtomicInteger();
        dock.onClosed(closed::incrementAndGet);
        dock.show(Dock.Stop.MIDDLE);
        present(dock, 720);
        frames(16);
        float middle = dock.surface().getTranslationY();
        dock.close();
        frames(5);
        dock.show(Dock.Stop.HIGH);
        frames(80);
        assertTrue(dock.surface().getTranslationY() < middle);
        assertEquals(0, closed.get());
        dock.close();
        frames(85);
        assertFalse(dock.isOpen());
        assertEquals(1, closed.get());
    }

    @Test public void motionMapsAreFrozenAndOverridesWin() {
        MotionTheme.Builder builder = MotionTheme.builder().scale(1.25).scale(PRESS, w -> w + 3)
                .scale(SELECT, w -> 100).override(SELECT, new MotionSpec(18, .7));
        MotionTheme first = builder.build();
        builder.override(PRESS, 10, .75).scale(w -> w * .5);
        assertEquals(new MotionSpec(28, .62), first.spec(PRESS));
        assertEquals(new MotionSpec(18, .7), first.spec(SELECT));
        assertEquals(12, builder.build().spec(REVEAL).omega(), 0);
        assertEquals(20, MotionTheme.defaults().spec(PRESS).omega(), 0);
        assertThrows(IllegalArgumentException.class, () -> new MotionSpec(0, .5));
        assertThrows(IllegalArgumentException.class, () -> new MotionSpec(12, 1.01));
        assertThrows(IllegalArgumentException.class, () -> builder.strength(-.1));
        assertThrows(IllegalArgumentException.class, () -> builder.scale(DROP, w -> Double.NaN).build());
    }

    @Test public void tapImpulseUsesActiveRoleAndStepResponseMatchesItsEnvelope() {
        frames(4);
        Spring spring = new Spring(root, PRESS, value -> {});
        spring.theme(MotionTheme.builder().override(PRESS, 20, .5).strength(1.25).build());
        spring.seek(1);
        spring.release();
        assertEquals(25, spring.velocity(), .0001);
        spring.place(0);
        spring.seek(1);
        double peak = 0;
        for (int i = 0; i < 40; i++) {
            frames(1);
            peak = Math.max(peak, spring.value());
            if (i >= 28) assertEquals(1, spring.value(), .02);
        }
        assertEquals(1 + Math.exp(-Math.PI / Math.sqrt(3)), peak, .005);
        frames(60);
        assertFalse(spring.moving());
    }

    @Test public void perViewSizesAreIndependentAndRejectInconsistentGroups() {
        ComponentTheme.Builder builder = ComponentTheme.builder().set(RAIL_HEIGHT, 70).set(OUTER_CORNER, 16);
        ChoiceRail first = new ChoiceRail(activity, "a", "b");
        first.applyTheme(builder.build());
        builder.set(RAIL_HEIGHT, 86);
        ChoiceRail second = new ChoiceRail(activity, "a", "b");
        assertEquals(70, first.componentTheme().get(RAIL_HEIGHT), 0);
        assertEquals(52, second.componentTheme().get(RAIL_HEIGHT), 0);
        first.setHeightDp(65.5f);
        assertEquals(16, first.componentTheme().get(OUTER_CORNER), 0);
        assertThrows(IllegalArgumentException.class, () -> first.setHeightDp(104));
        assertThrows(IllegalArgumentException.class, () -> builder.set(INSET, Float.NaN));
        assertThrows(IllegalArgumentException.class, () -> builder.set(COLUMNS, 3.5f));
        assertThrows(IllegalArgumentException.class, () -> builder.set(LOW, 299).build());
        assertThrows(IllegalArgumentException.class, () -> ComponentTheme.builder().set(INK_ENTER, 70).build());
        assertThrows(IllegalArgumentException.class, () -> new ComponentTheme.Ease(1.2f, 0, 1, 1));
    }

    @Test public void componentDefaultsAndBuilderSnapshotsAreStable() {
        ComponentTheme defaults = ComponentTheme.defaults();
        assertEquals(236f, defaults.get(FLYOUT_WIDTH), 0);
        assertEquals(24f, defaults.get(FLYOUT_MARGIN), 0);
        assertEquals(8f, defaults.get(FLYOUT_PADDING), 0);
        assertEquals(12f, defaults.get(FLYOUT_ELEVATION), 0);
        assertEquals(22f, defaults.get(FLYOUT_CORNER), 0);
        assertEquals(24f, defaults.get(FLYOUT_ANCHOR), 0);
        assertEquals(560f, defaults.get(FORM_MAX_WIDTH), 0);
        assertEquals(780f, defaults.get(FORM_MAX_HEIGHT), 0);
        assertEquals(16f, defaults.get(FORM_PADDING), 0);
        assertEquals(12f, defaults.get(FORM_TOP_PADDING), 0);
        assertEquals(12f, defaults.get(FORM_BOTTOM_PADDING), 0);
        assertEquals(19f, defaults.get(FORM_TITLE), 0);
        assertEquals(14f, defaults.get(FORM_GROUP_TEXT), 0);
        assertEquals(10f, defaults.get(FORM_GROUP_GAP), 0);
        assertEquals(52f, defaults.get(OPTION_HEIGHT), 0);
        assertEquals(16f, defaults.get(OPTION_TEXT), 0);
        assertEquals(14f, defaults.get(OPTION_CORNER), 0);
        assertEquals(20f, defaults.get(OPTION_ICON), 0);
        assertEquals(12f, defaults.get(OPTION_ICON_GAP), 0);
        assertEquals(14f, defaults.get(OPTION_PADDING), 0);
        assertEquals(52f, defaults.get(FIELD_HEIGHT), 0);
        assertEquals(15f, defaults.get(FIELD_CORNER), 0);
        assertEquals(16f, defaults.get(FIELD_TEXT), 0);
        assertEquals(2f, defaults.get(FIELD_STROKE), 0);
        assertEquals(16f, defaults.get(FIELD_PADDING), 0);
        assertEquals(14f, defaults.get(NOTICE_TEXT), 0);
        assertEquals(400f, defaults.get(NOTICE_MAX_WIDTH), 0);
        assertEquals(16f, defaults.get(NOTICE_CORNER), 0);
        assertEquals(2000f, defaults.get(NOTICE_TIMEOUT), 0);
        assertEquals(18f, defaults.get(NOTICE_PADDING_X), 0);
        assertEquals(12f, defaults.get(NOTICE_PADDING_Y), 0);
        assertEquals(16f, defaults.get(NOTICE_MARGIN), 0);
        assertEquals(12f, defaults.get(NOTICE_BOTTOM), 0);
        assertEquals(0.86f, defaults.get(CARD_SCALE), 0);
        assertEquals(0.12f, defaults.get(CARD_STEP), 0);
        assertEquals(0.13f, defaults.get(CARD_OFFSET), 0);
        assertEquals(0.48f, defaults.get(CARD_SWIPE_RANGE), 0);
        assertEquals(0x16081725, defaults.color(ComponentTheme.Color.FLYOUT_VEIL));
        assertEquals(0xffedf1f5, defaults.color(ComponentTheme.Color.FIELD_SURFACE));
        assertEquals(0xff182431, defaults.color(ComponentTheme.Color.FIELD_TEXT_COLOR));
        assertEquals(0xff3262bc, defaults.color(ComponentTheme.Color.FIELD_ACCENT));
        assertEquals(0xff1b2836, defaults.color(ComponentTheme.Color.NOTICE_SURFACE));
        assertEquals(0xffffffff, defaults.color(ComponentTheme.Color.NOTICE_TEXT_COLOR));

        ComponentTheme.Builder builder = defaults.toBuilder();
        for (ComponentTheme.Key key : ComponentTheme.Key.values()) {
            builder.set(key, key.initial);
            assertThrows(IllegalArgumentException.class, () -> builder.set(key, Math.nextDown(key.min)));
            assertThrows(IllegalArgumentException.class, () -> builder.set(key, Math.nextUp(key.max)));
            assertThrows(IllegalArgumentException.class, () -> builder.set(key, Float.NaN));
            assertThrows(IllegalArgumentException.class, () -> builder.set(key, Float.NEGATIVE_INFINITY));
            assertThrows(IllegalArgumentException.class, () -> builder.set(key, Float.POSITIVE_INFINITY));
            switch (key.unit) {
                case "ms", "count", "switch", "steps", "%", "alpha" ->
                        assertThrows(IllegalArgumentException.class, () -> builder.set(key, key.min + .5f));
            }
            // Keep unrelated stop and threshold ordering valid while checking every endpoint.
            builder.set(key, key.min).set(key, key.max).set(key, key.initial);
            if (key.section == ComponentTheme.Section.DOCK || key.section == ComponentTheme.Section.TONE) continue;
            ComponentTheme low = builder.set(key, key.min).build();
            ComponentTheme high = builder.set(key, key.max).build();
            assertEquals(key.min, low.toBuilder().build().get(key), 0);
            assertEquals(key.max, high.toBuilder().build().get(key), 0);
            builder.set(key, key.initial);
        }
        for (ComponentTheme.Color color : ComponentTheme.Color.values()) {
            ComponentTheme snapshot = builder.color(color, 0xff384977).build();
            builder.color(color, 0xff550000);
            assertEquals(0xff384977, snapshot.toBuilder().build().color(color));
            assertEquals(color.initial, defaults.color(color));
        }
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void menuMeasuresContentWithThemedSafetyAndAnchor() {
        View anchor = new View(activity);
        present(anchor, 100);
        frames(3);
        Flyout first = new Flyout(root, ComponentTheme.defaults(), -1, -2, -3);
        first.item("One", null, false, () -> {}).show(anchor);
        layoutHost();
        frames(90);
        assertEquals(236, first.surface().getWidth());
        assertEquals(68, first.surface().getHeight());
        assertEquals(8, first.surface().getPaddingTop());
        assertEquals(12, first.surface().getElevation(), 0);
        assertEquals(22, first.surface().cornerRadius(), 0);
        first.dismiss();
        frames(100);
        ComponentTheme custom = ComponentTheme.builder().set(FLYOUT_WIDTH, 360).set(FLYOUT_MARGIN, 48)
                .set(FLYOUT_PADDING, 14).set(FLYOUT_ELEVATION, 5).set(FLYOUT_CORNER, 8)
                .set(FLYOUT_ANCHOR, 10).set(OPTION_HEIGHT, 66)
                .color(ComponentTheme.Color.FLYOUT_VEIL, 0x32271511).build();
        Flyout menu = new Flyout(root, custom, -1, -2, -3);
        for (int i = 0; i < 20; i++) menu.item("Row " + i, null, false, () -> {});
        menu.show(anchor);
        layoutHost();
        frames(90);
        assertEquals(root.getWidth() - 48, menu.surface().getWidth());
        assertEquals(24, menu.surface().getLeft());
        assertEquals(14, menu.surface().getPaddingLeft());
        assertEquals(5, menu.surface().getElevation(), 0);
        assertEquals(8, menu.surface().cornerRadius(), 0);
        assertEquals(0, (menu.surface().getHeight() - 28) % 66);
        assertEquals(0x32271511, ((android.graphics.drawable.ColorDrawable) menu.getChildAt(0).getBackground()).getColor());
        ScrollView list = (ScrollView) menu.surface().getChildAt(0);
        assertTrue(list.canScrollVertically(1));
        list.setSmoothScrollingEnabled(false);
        assertTrue(list.fullScroll(View.FOCUS_DOWN));
        assertTrue(list.getScrollY() > 0);
        assertFalse(list.canScrollVertically(1));
        menu.dismiss();
        frames(100);
        Flyout compact = new Flyout(root, custom, -1, -2, -3);
        anchor.setTranslationY(100);
        compact.item("Only", null, false, () -> {}).show(anchor);
        frames(90);
        assertEquals(10, compact.surface().getPivotY(), .01);
    }

    @Test public void formLimitsAreIndependentOfDockPadding() {
        present(new View(activity), 20);
        frames(3);
        ComponentTheme theme = ComponentTheme.builder().set(TOP_PADDING, 53).set(FORM_TOP_PADDING, 18)
                .set(FORM_BOTTOM_PADDING, 23).set(FORM_PADDING, 25).set(FORM_MAX_WIDTH, 390)
                .set(FORM_MAX_HEIGHT, 340).set(FORM_GROUP_GAP, 6).set(FORM_GROUP_TEXT, 18)
                .set(FORM_TITLE, 21).build();
        FormSheet form = new FormSheet(root, theme, "Form", -1, -2, -3);
        form.group("Group", "Done", form::dismiss);
        form.show();
        int exact = View.MeasureSpec.EXACTLY;
        form.measure(View.MeasureSpec.makeMeasureSpec(800, exact), View.MeasureSpec.makeMeasureSpec(500, exact));
        form.layout(0, 0, 800, 500);
        Pane surface = form.surface();
        assertEquals(390, surface.getWidth());
        assertEquals(340, surface.getHeight());
        assertEquals(18, surface.getPaddingTop());
        assertEquals(53, theme.get(TOP_PADDING), 0);
        android.view.ViewGroup panel = (android.view.ViewGroup) surface.getChildAt(0);
        assertEquals(25, panel.getPaddingLeft());
        assertEquals(23, panel.getPaddingBottom());
        android.view.ViewGroup header = (android.view.ViewGroup) panel.getChildAt(0);
        assertEquals(21, ((android.widget.TextView) header.getChildAt(1)).getTextSize(), .01);
        assertEquals(activity.getString(R.string.liquidglass_form_back), header.getChildAt(0).getContentDescription());
        android.view.ViewGroup group = (android.view.ViewGroup) form.content().getChildAt(0);
        assertEquals(6, group.getChildAt(0).getPaddingTop());
        assertEquals(18, ((android.widget.TextView) group.getChildAt(1)).getTextSize(), .01);
    }

    @Test public void codeUsesOneEditorForPasteDeletionAndImeCompletion() {
        CodeField field = new CodeField(activity);
        List<String> completed = new ArrayList<>();
        field.onComplete(completed::add);
        field.setImeOptions(EditorInfo.IME_ACTION_GO);
        present(field, -2);
        send(field, MotionEvent.ACTION_DOWN, 180, 25);
        send(field, MotionEvent.ACTION_UP, 180, 25);
        assertTrue(field.isFocused());
        EditorInfo editor = new EditorInfo();
        InputConnection keyboard = field.onCreateInputConnection(editor);
        assertEquals(android.text.InputType.TYPE_CLASS_NUMBER, editor.inputType & android.text.InputType.TYPE_MASK_CLASS);
        assertEquals(EditorInfo.IME_ACTION_GO, editor.imeOptions & EditorInfo.IME_MASK_ACTION);
        keyboard.commitText("78", 1);
        keyboard.performEditorAction(EditorInfo.IME_ACTION_GO);
        assertNotNull(field.getError());
        assertTrue(completed.isEmpty());
        activity.getSystemService(ClipboardManager.class).setPrimaryClip(
                ClipData.newPlainText("code", "验证码 ０1 2–x34 5!6"));
        assertTrue(field.onTextContextMenuItem(android.R.id.paste));
        assertEquals("012345", field.code());
        assertEquals(6, field.getSelectionEnd());
        assertNull(field.getError());
        keyboard.performEditorAction(EditorInfo.IME_ACTION_GO);
        field.onEditorAction(EditorInfo.IME_ACTION_DONE);
        field.setCode("012 345");
        assertEquals(List.of("012345"), completed);
        keyboard = field.onCreateInputConnection(new EditorInfo());
        keyboard.deleteSurroundingText(1, 0);
        assertEquals("01234", field.code());
        keyboard.commitText("5", 1);
        field.setCode("333-444");
        assertEquals(List.of("012345", "012345", "333444"), completed);
        field.clear();
        assertEquals("", field.code());
        assertEquals(0, field.getSelectionEnd());
        field.setCode("12");
        keyboard = field.onCreateInputConnection(new EditorInfo());
        keyboard.commitText("0 1 #2-3 4 5", 1);
        assertEquals("012345", field.code());
        assertEquals(4, completed.size());
        field.setEnabled(false);
        assertFalse(keyboard.commitText("111111", 1));
        assertEquals("012345", field.code());
    }

    @Test @Config(sdk = 33)
    public void codeAcceptsImePasteWithAttributesAndKeepsCallbackErrorsUntilEdited() {
        CodeField field = new CodeField(activity);
        present(field, -2);
        field.requestFocus();
        field.onComplete(value -> field.setError("Try again"));
        InputConnection keyboard = field.onCreateInputConnection(new EditorInfo());
        keyboard.commitText("99", 1);
        keyboard.commitText("123 456", 1, null);
        assertEquals("123456", field.code());
        assertEquals("Try again", field.getError().toString());
        keyboard.deleteSurroundingText(1, 0);
        assertNull(field.getError());
    }

    @Test public void codeRestorationAndCallerFiltersPreserveCapacityAndCompletion() {
        CodeField first = new CodeField(activity);
        first.setFilters(new android.text.InputFilter[0]);
        first.setCode("a01-2345678");
        assertEquals("012345", first.code());
        CodeField restored = new CodeField(activity);
        List<String> completed = new ArrayList<>();
        restored.onComplete(completed::add);
        restored.onRestoreInstanceState(first.onSaveInstanceState());
        assertEquals("012345", restored.code());
        restored.onEditorAction(EditorInfo.IME_ACTION_DONE);
        assertTrue(completed.isEmpty());
        restored.clear();
        restored.setCode("012345");
        assertEquals(List.of("012345"), completed);
    }

    @Test public void codeFiltersAccessibilityEditsAndExposesProgressErrorsAndDisabledState() {
        assertThrows(IllegalArgumentException.class, () -> new CodeField(activity, 0));
        assertThrows(IllegalArgumentException.class, () -> new CodeField(activity, 4, 2, 2));
        assertThrows(IllegalArgumentException.class, () -> new CodeField(activity, 4, 4));
        CodeField field = new CodeField(activity, 4, 2);
        present(field, -2);
        frames(4);
        field.setNumeric(false);
        Bundle args = new Bundle();
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "a-3 B!4_5");
        assertTrue(field.performAccessibilityAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args));
        assertEquals("a3B4", field.code());
        field.setNumeric(true);
        assertEquals("34", field.code());
        field.setError("Invalid");
        AccessibilityNodeInfo info = field.createAccessibilityNodeInfo();
        assertTrue("focusable", info.isFocusable());
        assertTrue("editable", info.isEditable());
        assertTrue("invalid", info.isContentInvalid());
        assertEquals("Invalid", info.getError().toString());
        assertEquals(4, info.getMaxTextLength());
        assertEquals("34", info.getText().toString());
        assertEquals(activity.getString(R.string.liquidglass_code_progress, 2, 4), info.getStateDescription());
        field.setEnabled(false);
        assertFalse(field.createAccessibilityNodeInfo().isEnabled());
        assertFalse(field.performAccessibilityAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args));
        assertEquals("34", field.code());
        field.setEnabled(true);
        field.setCode("35");
        assertNull(field.getError());
    }

    private Bitmap pixels(View view) {
        Bitmap image = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(image));
        return image;
    }

    private int glyphInk(Bitmap image) {
        int result = 0;
        for (int y = 8; y < 44; y++) {
            for (int x = 12; x < 46; x++) result += 255 - (image.getPixel(x, y) & 255);
        }
        return result;
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void codeDrawsGroupedSquaresAndSpringsAcrossFocusEditErrorAndDeletion() {
        CodeField field = new CodeField(activity);
        int surface = 0xffffffff, outline = 0xffaaaaaa, accent = 0xff307080, error = 0xffbb2255;
        field.palette(surface, outline, accent, error, 0xff000000);
        field.applyTheme(ComponentTheme.builder().set(FIELD_STROKE, 3).build());
        present(field, -2);
        assertEquals(52, field.getHeight());
        assertTrue(field.requestFocus());
        frames(60);
        Bitmap empty = pixels(field);
        assertEquals(accent, empty.getPixel(29, 2));
        assertEquals(outline, empty.getPixel(87, 0));
        assertEquals(surface, empty.getPixel(87, 2));
        assertEquals(0, empty.getPixel(58, 26));
        assertEquals(surface, empty.getPixel(50, 26));
        assertEquals(0, empty.getPixel(174, 26));
        assertEquals(0, empty.getPixel(186, 26));
        field.setCode("8");
        frames(3);
        int entering = glyphInk(pixels(field));
        frames(60);
        Bitmap filled = pixels(field);
        int full = glyphInk(filled);
        assertTrue(entering > 0 && entering < full);
        assertEquals(outline, filled.getPixel(29, 0));
        assertEquals(accent, filled.getPixel(87, 2));
        field.setError("Invalid");
        frames(60);
        Bitmap invalid = pixels(field);
        for (int x : new int[]{29, 87, 146, 214, 273, 331}) assertEquals(error, invalid.getPixel(x, 2));
        field.setEnabled(false);
        assertTrue(glyphInk(pixels(field)) < full);
        field.setEnabled(true);
        assertTrue(field.requestFocus());
        field.getText().delete(0, 1);
        assertNull(field.getError());
        frames(3);
        int leaving = glyphInk(pixels(field));
        assertTrue(leaving > 0 && leaving < full);
        frames(60);
        assertEquals(0, glyphInk(pixels(field)));
        assertEquals(accent, pixels(field).getPixel(29, 2));
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void inlineCodeErrorWrapsFadesAndClearsWithoutPopulatingTheNativeEditorError() {
        CodeField field = new CodeField(activity);
        present(field, -2);
        field.requestFocus();
        frames(4);
        int normal = field.getHeight();
        field.setError("Invalid", new android.graphics.drawable.ColorDrawable(0xff000000));
        Object editor = org.robolectric.util.ReflectionHelpers.getField(field, "mEditor");
        assertNull(org.robolectric.util.ReflectionHelpers.getField(editor, "mError"));
        assertNull(org.robolectric.util.ReflectionHelpers.getField(editor, "mErrorPopup"));
        frames(4);
        layoutHost();
        int partial = field.getHeight();
        assertTrue(partial > normal);
        frames(50);
        layoutHost();
        int open = field.getHeight();
        assertTrue("Heights: " + normal + ", " + partial + ", " + open, open > partial);
        Bitmap image = pixels(field);
        boolean messageVisible = false;
        for (int y = normal; y < open; y++) {
            for (int x = 0; x < image.getWidth(); x++) messageVisible |= image.getPixel(x, y) != 0;
        }
        assertTrue(messageVisible);
        field.setError("A long error message for a verification code that wraps over several lines of text.");
        layoutHost();
        assertTrue(field.getHeight() > open);
        field.clearError();
        assertNull(field.getError());
        assertFalse(field.createAccessibilityNodeInfo().isContentInvalid());
        frames(4);
        layoutHost();
        assertTrue(field.getHeight() > normal);
        field.setError("Try again");
        frames(50);
        field.setCode("1");
        assertNull(field.getError());
        frames(50);
        layoutHost();
        assertEquals(normal, field.getHeight());
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void codeFitsNarrowRowsAndResolvesExplicitNightPalette() {
        android.content.res.Configuration config = new android.content.res.Configuration(activity.getResources().getConfiguration());
        config.uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES;
        CodeField field = new CodeField(activity.createConfigurationContext(config), 8, 2, 5);
        field.palette(new CodeField.Palette(-1, -2, -3, -4, -5),
                new CodeField.Palette(0xff121314, -2, -3, -4, 0xffeaeaea));
        field.applyTheme(ComponentTheme.builder().set(FIELD_HEIGHT, 68).build());
        root.addView(field, 200, -2);
        layoutHost();
        assertEquals(68, field.getHeight());
        assertEquals(0xffeaeaea, field.getCurrentTextColor());
        Bitmap image = pixels(field);
        int count = 0;
        boolean inside = false;
        for (int x = 0; x < image.getWidth(); x++) {
            boolean filled = image.getPixel(x, 34) == 0xff121314;
            if (filled && !inside) count++;
            inside = filled;
        }
        assertEquals(8, count);
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void cardFillsAnimateWithTheIndicatorAndCanReturnToPlainRows() {
        OptionRow row = new OptionRow(activity, "Bay", OptionRow.Kind.RADIO);
        present(row, -2);
        frames(4);
        assertFalse(row.isCard());
        assertEquals(0, pixels(row).getPixel(180, 26));
        int normal = 0xffedf2f5, selected = 0xffc1dbe2, pressed = 0xffa0bdcc;
        row.card(normal, selected, pressed, 16);
        row.applyTheme(ComponentTheme.builder().set(OPTION_CORNER, 0).build());
        row.palette(0xff1c2d3b, 0xff376d88);
        assertEquals(0, pixels(row).getPixel(1, 1));
        assertEquals(normal, pixels(row).getPixel(180, 26));
        row.performClick();
        frames(4);
        int mid = pixels(row).getPixel(180, 26);
        assertNotEquals(normal, mid);
        assertNotEquals(selected, mid);
        frames(70);
        assertEquals(selected, pixels(row).getPixel(180, 26));
        row.setPressed(true);
        frames(70);
        assertEquals(pressed, pixels(row).getPixel(180, 26));
        row.setPressed(false);
        frames(70);
        assertEquals(selected, pixels(row).getPixel(180, 26));
        row.card(true);
        int day = pixels(row).getPixel(1, 1);
        row.palette(0xffeef4f8, 0xff82b7c4);
        int night = pixels(row).getPixel(1, 1);
        assertTrue(android.graphics.Color.luminance(day) > android.graphics.Color.luminance(night));
        row.card(false);
        assertTrue(row.isChecked());
        assertEquals(0, pixels(row).getPixel(180, 26));
        assertThrows(IllegalArgumentException.class, () -> row.card(0, 0, 0, Float.NaN));
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void formJoinsCardEdgesAndInsetsDividersWithinEachRadioGroup() {
        FormSheet form = new FormSheet(root, ComponentTheme.defaults(), "Form", -1, -2, -3);
        form.optionCards(true);
        OptionRow first = form.option("A", OptionRow.Kind.RADIO, true, () -> {});
        OptionRow next = form.option("B", OptionRow.Kind.RADIO, false, () -> {});
        next.icon(new android.graphics.drawable.ColorDrawable(0xff333333));
        OptionRow last = form.option("C", OptionRow.Kind.RADIO, false, () -> {});
        form.group("Other");
        OptionRow other = form.option("D", OptionRow.Kind.RADIO, true, () -> {});
        form.optionCards(false);
        OptionRow plain = form.option("E", OptionRow.Kind.CHECK, false, () -> {});
        form.show();
        layoutHost();
        frames(70);
        assertTrue(first.isCard() && next.isCard() && other.isCard());
        assertFalse(plain.isCard());
        assertEquals(first.getBottom(), next.getTop());
        assertEquals(next.getBottom(), last.getTop());
        assertTrue(other.getTop() > last.getBottom());
        assertEquals(0, pixels(first).getPixel(1, 1));
        assertEquals(255, pixels(first).getPixel(1, first.getHeight() - 1) >>> 24);
        Bitmap middle = pixels(next);
        int fill = middle.getPixel(1, 1);
        assertEquals(255, fill >>> 24);
        assertEquals(fill, middle.getPixel(1, next.getHeight() - 1));
        assertEquals(fill, middle.getPixel(next.getCompoundPaddingStart() - 1, 0));
        assertNotEquals(fill, middle.getPixel(next.getCompoundPaddingStart(), 0));
        assertEquals(fill, middle.getPixel(next.getWidth() - 1, 0));
        assertEquals(0, pixels(last).getPixel(1, last.getHeight() - 1));
        assertEquals(0, pixels(other).getPixel(1, 1));
        assertEquals(0, pixels(other).getPixel(1, other.getHeight() - 1));
        next.performClick();
        assertTrue(next.isChecked() && other.isChecked());
        assertFalse(first.isChecked());
        first.setVisibility(View.GONE);
        form.content().removeView(last);
        layoutHost();
        assertEquals(0, pixels(next).getPixel(1, 1));
        assertEquals(0, pixels(next).getPixel(1, next.getHeight() - 1));
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void standaloneGroupMirrorsDividerInsetsAndSplitsAtPlainRows() {
        // The library manifest has no Application. Opt the test host into RTL like both demo apps.
        activity.getApplicationInfo().flags |= android.content.pm.ApplicationInfo.FLAG_SUPPORTS_RTL;
        OptionRow.Group group = new OptionRow.Group(activity);
        group.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        OptionRow first = new OptionRow(activity, "First", OptionRow.Kind.CHECK).card(true);
        OptionRow last = new OptionRow(activity, "Last", OptionRow.Kind.CHECK).card(true);
        last.icon(new android.graphics.drawable.ColorDrawable(0xff333333));
        group.addView(first, -1, -2);
        group.addView(last, -1, -2);
        present(group, -2);
        assertEquals(View.LAYOUT_DIRECTION_RTL, last.getLayoutDirection());
        Bitmap joined = pixels(last);
        int fill = joined.getPixel(2, 1);
        assertEquals(255, fill >>> 24);
        assertNotEquals(fill, joined.getPixel(24, 0));
        assertEquals(fill, joined.getPixel(last.getWidth() - 24, 0));
        first.card(false);
        layoutHost();
        assertEquals(0, pixels(last).getPixel(1, 1));
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void changingRowThemeAlsoResizesExistingIcons() {
        android.graphics.drawable.ColorDrawable icon = new android.graphics.drawable.ColorDrawable(-1);
        OptionRow row = new OptionRow(activity, "Row", OptionRow.Kind.ACTION).icon(icon);
        present(row, -2);
        assertEquals(52, row.getHeight());
        assertEquals(20, icon.getBounds().width());
        assertEquals(12, row.getCompoundDrawablePadding());
        assertEquals(16, row.getTextSize(), .01);
        row.applyTheme(ComponentTheme.builder().set(OPTION_HEIGHT, 74).set(OPTION_TEXT, 21)
                .set(OPTION_PADDING, 18).set(OPTION_ICON, 30).set(OPTION_ICON_GAP, 4).build());
        layoutHost();
        assertEquals(74, row.getHeight());
        assertEquals(21, row.getTextSize(), .01);
        assertEquals(18, row.getPaddingEnd());
        assertEquals(30, icon.getBounds().width());
        assertEquals(4, row.getCompoundDrawablePadding());
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void entryKeepsSearchModeAndExplicitPaletteAcrossThemeChanges() {
        EntryField field = new EntryField(activity);
        present(field, -2);
        View clear = ((android.view.ViewGroup) field.input().getParent()).getChildAt(1);
        assertEquals(52, field.getHeight());
        assertEquals(48, clear.getWidth());
        assertEquals(15, field.surface().cornerRadius(), .01);
        assertEquals(16, field.input().getPaddingStart());
        assertEquals(16, field.input().getTextSize(), .01);
        field.search(true);
        assertEquals(44, field.input().getPaddingStart());
        field.applyTheme(ComponentTheme.builder().set(FIELD_HEIGHT, 76).set(FIELD_CORNER, 6)
                .set(FIELD_PADDING, 20).set(FIELD_TEXT, 19).set(FIELD_STROKE, 4)
                .color(ComponentTheme.Color.FIELD_SURFACE, 0xffabcdef)
                .color(ComponentTheme.Color.FIELD_TEXT_COLOR, 0xff122234).build());
        layoutHost();
        assertEquals(76, field.getHeight());
        assertEquals(6, field.surface().cornerRadius(), .01);
        assertFieldColor(field, 0xffabcdef, 25);
        assertEquals(0xff122234, field.input().getCurrentTextColor());
        assertEquals(19, field.input().getTextSize(), .01);
        assertEquals(48, field.input().getPaddingStart());
        field.palette(0xff123456, -1, -1);
        field.applyTheme(ComponentTheme.defaults());
        assertFieldColor(field, 0xff123456, 25);
        assertEquals(44, field.input().getPaddingStart());
        assertEquals(activity.getString(R.string.liquidglass_field_clear), clear.getContentDescription());
    }

    private void assertFieldColor(EntryField field, int expected, int y) {
        android.graphics.Bitmap pixels = android.graphics.Bitmap.createBitmap(360, 76, android.graphics.Bitmap.Config.ARGB_8888);
        field.draw(new android.graphics.Canvas(pixels));
        int actual = pixels.getPixel(120, y);
        // Translucent pixels are rounded on premultiplication and again on readback.
        int alpha = android.graphics.Color.alpha(actual);
        assertTrue(alpha > 0);
        for (int shift : new int[]{0, 8, 16}) {
            assertEquals(expected >> shift & 255, actual >> shift & 255, Math.ceil(127.5 / alpha));
        }
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void cornerAndFocusOverridesChangeRenderedPixels() {
        OptionRow row = new OptionRow(activity, "Row", OptionRow.Kind.ACTION);
        row.setChecked(true);
        present(row, 52);
        android.graphics.Bitmap image = android.graphics.Bitmap.createBitmap(360, 52, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(image);
        row.draw(canvas);
        assertEquals(0, image.getPixel(1, 1));
        row.applyTheme(ComponentTheme.builder().set(OPTION_CORNER, 0).build());
        row.draw(canvas);
        assertEquals(25, image.getPixel(1, 1) >>> 24);

        EntryField field = new EntryField(activity);
        present(field, 52);
        field.applyTheme(ComponentTheme.builder().set(FIELD_STROKE, 5)
                .color(ComponentTheme.Color.FIELD_ACCENT, 0xff824321).build());
        field.input().requestFocus();
        frames(90);
        field.draw(canvas);
        assertEquals(0xff824321, image.getPixel(120, 3));
        field.applyTheme(ComponentTheme.builder().set(FIELD_STROKE, 0).build());
        assertFieldColor(field, 0xffedf1f5, 3);
    }

    @Test public void overlayLabelsUseTheCurrentLocale() {
        android.content.res.Configuration config = new android.content.res.Configuration(activity.getResources().getConfiguration());
        config.setLocale(java.util.Locale.ENGLISH);
        android.content.Context english = activity.createConfigurationContext(config);
        assertEquals("Back", english.getString(R.string.liquidglass_form_back));
        assertEquals("Clear text", english.getString(R.string.liquidglass_field_clear));
        config.setLocale(java.util.Locale.SIMPLIFIED_CHINESE);
        android.content.Context chinese = activity.createConfigurationContext(config);
        assertEquals("返回", chinese.getString(R.string.liquidglass_form_back));
        assertEquals("清空", chinese.getString(R.string.liquidglass_field_clear));
    }

    @Test public void noticeUsesThemedSpacingAndAccessibleTimeout() {
        present(new View(activity), 60);
        frames(4);
        Notice notice = new Notice(activity);
        android.widget.TextView label = (android.widget.TextView) notice.getChildAt(0);
        assertEquals(400, label.getMaxWidth());
        assertEquals(18, label.getPaddingLeft());
        assertEquals(12, label.getPaddingTop());
        assertEquals(14, label.getTextSize(), .01);
        notice.applyTheme(ComponentTheme.builder().set(NOTICE_TEXT, 17).set(NOTICE_MAX_WIDTH, 240)
                .set(NOTICE_CORNER, 4).set(NOTICE_MARGIN, 24).set(NOTICE_BOTTOM, 15)
                .set(NOTICE_PADDING_X, 25).set(NOTICE_PADDING_Y, 13).set(NOTICE_TIMEOUT, 500)
                .color(ComponentTheme.Color.NOTICE_TEXT_COLOR, 0xff45678a).build());
        notice.show(root, "Saved", 32);
        frames(25);
        assertSame(root, notice.getParent());
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) notice.getLayoutParams();
        assertEquals(24, lp.leftMargin);
        assertEquals(47, lp.bottomMargin);
        assertEquals(25, label.getPaddingRight());
        assertEquals(13, label.getPaddingBottom());
        assertEquals(17, label.getTextSize(), .01);
        assertEquals(240, label.getMaxWidth());
        assertEquals(0xff45678a, label.getCurrentTextColor());
        assertEquals(4, notice.cornerRadius(), .01);
        frames(80);
        assertNull(notice.getParent());
    }

    @Test public void cardsExposeOnlyCurrentContentAndKeepTheOriginalImportance() {
        CardStack stack = new CardStack(activity);
        android.widget.TextView first = new android.widget.TextView(activity);
        first.setText("First");
        first.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        android.widget.TextView next = new android.widget.TextView(activity);
        next.setText("Next");
        int nextImportance = next.getImportantForAccessibility();
        stack.addView(first, -1, -1);
        stack.addView(next, -1, -1);
        present(stack, 120);
        frames(3);
        assertEquals(.86, first.getScaleX(), .001);
        assertEquals(.74, next.getScaleX(), .001);
        assertEquals(stack.getWidth() * .13, next.getTranslationX(), .001);
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_YES, first.getImportantForAccessibility());
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS, next.getImportantForAccessibility());
        stack.applyTheme(ComponentTheme.builder().set(CARD_SCALE, .97f).set(CARD_STEP, .21f)
                .set(CARD_OFFSET, .24f).set(CARD_SWIPE_RANGE, 1).build());
        assertEquals(.97, first.getScaleX(), .001);
        assertEquals(.76, next.getScaleY(), .001);
        assertEquals(stack.getWidth() * .24, next.getTranslationX(), .001);
        send(stack, MotionEvent.ACTION_DOWN, 210, 35);
        send(stack, MotionEvent.ACTION_MOVE, 95, 35);
        send(stack, MotionEvent.ACTION_UP, 95, 35);
        assertEquals(0, stack.selected());
        assertTrue(stack.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, null));
        frames(80);
        assertEquals(1, stack.selected());
        assertEquals(nextImportance, next.getImportantForAccessibility());
        assertTrue(next.isImportantForAccessibility());
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS, first.getImportantForAccessibility());
        stack.removeView(first);
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_YES, first.getImportantForAccessibility());
    }

    @Test public void xmlHeightAndEntriesInflateAndCanBeResized() {
        android.util.AttributeSet attrs = Robolectric.buildAttributeSet()
                .addAttribute(android.R.attr.entries, "@android:array/emailAddressTypes")
                .addAttribute(R.attr.railHeight, "68dp").build();
        ChoiceRail rail = new ChoiceRail(activity, attrs);
        present(rail, -2);
        assertEquals(68, rail.getHeight());
        assertTrue(rail.getChildCount() >= 3);
    }

    @Test public void navThemeChangesGeometryTextAndHitPositionsTogether() {
        ChoiceRail rail = new ChoiceRail(activity, "one", "two", "three");
        android.graphics.drawable.ColorDrawable icon = new android.graphics.drawable.ColorDrawable(0xff345678);
        rail.icon(0, icon);
        rail.applyTheme(ComponentTheme.builder().set(RAIL_HEIGHT, 76).set(INSET, 6)
                .set(OUTER_CORNER, 12).set(LENS_CORNER, 9).set(ICON_PADDING, 5)
                .set(NAV_SIZE, 14).set(ICON_SIZE, 20).build());
        present(rail, -2);
        frames(4);
        assertEquals(76, rail.getHeight());
        assertEquals(12, rail.cornerRadius(), 0);
        assertEquals(9, rail.lens.cornerRadius(), 0);
        assertEquals(64, rail.lens.getHeight());
        android.widget.TextView label = (android.widget.TextView) rail.getChildAt(1);
        assertEquals(14, label.getTextSize(), .01);
        assertEquals(5, label.getCompoundDrawablePadding());
        assertEquals(20, icon.getBounds().width());
        send(rail, MotionEvent.ACTION_DOWN, 309, 68);
        send(rail, MotionEvent.ACTION_UP, 309, 68);
        frames(100);
        assertEquals(2, rail.selected());
        assertEquals(6, rail.getWidth() - rail.lens.getX() - rail.lens.getWidth(), .01);
    }

    @Test public void sliderAndDropsRemapTouchesAfterRuntimeChanges() {
        ComponentTheme theme = ComponentTheme.builder().set(TRACK_INSET, 30).set(SNAP, 7)
                .set(HAPTIC, 0).set(SLIDER_HEIGHT, 64).set(MAX_GAP, 32).set(DOT_RADIUS, 6)
                .set(DROP_HEIGHT, 54).set(STOP_SCALE, .45f).build();
        Level slider = new Level(activity);
        slider.applyTheme(theme);
        present(slider, -2);
        assertEquals(64, slider.getHeight());
        send(slider, MotionEvent.ACTION_DOWN, 192, 30);
        assertEquals(60, slider.getProgress());
        slider.clearDetent();
        send(slider, MotionEvent.ACTION_UP, 192, 30);
        assertEquals(54, slider.getProgress());
        DropRail drops = new DropRail(activity, 5);
        present(drops, 54);
        drops.applyTheme(theme);
        assertEquals(6f, (float) org.robolectric.util.ReflectionHelpers.getField(drops, "radius"), 0);
        send(drops, MotionEvent.ACTION_DOWN, 116, 27);
        send(drops, MotionEvent.ACTION_UP, 116, 27);
        assertEquals(0, drops.selected());
        send(drops, MotionEvent.ACTION_DOWN, 244, 27);
        send(drops, MotionEvent.ACTION_UP, 244, 27);
        assertEquals(4, drops.selected());
    }

    @Test public void panelRetargetsAnOpenStopAndButtonUsesCustomGrowth() {
        LensButton button = new LensButton(activity);
        button.applyTheme(ComponentTheme.builder().set(PRESS_GROWTH, 8).build());
        present(button, 58);
        frames(4);
        send(button, MotionEvent.ACTION_DOWN, 180, 29);
        frames(65);
        assertEquals(8, button.getWidth() * (button.getScaleX() - 1), .05);
        send(button, MotionEvent.ACTION_UP, 180, 29);
        Dock dock = new Dock(activity);
        dock.show(Dock.Stop.MIDDLE);
        present(dock, 720);
        frames(80);
        dock.applyTheme(ComponentTheme.builder().set(LOW, 100).set(MIDDLE, 324).set(HIGH, 512)
                .set(TOP_PADDING, 46).set(GRIP_WIDTH, 72).set(GRIP_HEIGHT, 43).set(DOCK_CORNER, 25).build());
        frames(90);
        assertEquals(324, 720 - dock.surface().getTranslationY(), .02);
        assertEquals(512, dock.surface().getHeight());
        assertEquals(25, dock.surface().cornerRadius(), 0);
        assertEquals(46, dock.surface().getPaddingTop());
        FrameLayout grip = (FrameLayout) dock.getChildAt(2);
        assertEquals(43, grip.getHeight());
        assertEquals(72, grip.getChildAt(0).getWidth());
    }

    @Test public void formLevelDefersVerticalDragsButAcceptsTapsAndHorizontalTracking() {
        Level level = new Level(activity);
        level.deferToScroll(true);
        level.setProgress(40);
        present(level, 52);
        send(level, MotionEvent.ACTION_DOWN, 275, 26);
        assertEquals(40, level.getProgress());
        send(level, MotionEvent.ACTION_MOVE, 275, 90);
        assertEquals(40, level.getProgress());
        assertFalse(level.isPressed());
        send(level, MotionEvent.ACTION_DOWN, 180, 26);
        send(level, MotionEvent.ACTION_UP, 180, 26);
        assertEquals(50, level.getProgress());
        send(level, MotionEvent.ACTION_DOWN, 180, 26);
        send(level, MotionEvent.ACTION_MOVE, 339, 27);
        assertTrue(level.getProgress() > 90);
        assertTrue(level.isPressed());
        send(level, MotionEvent.ACTION_CANCEL, 339, 27);
        assertEquals(50, level.getProgress());
    }

    @Test public void crossKeyInvariantsAndSectionMetadataHold() {
        for (ComponentTheme.Section section : ComponentTheme.Section.values()) {
            boolean prism = section == ComponentTheme.Section.FADE || section == ComponentTheme.Section.TONE;
            assertEquals(prism, section.isPrismOnly());
            assertEquals(prism, ComponentTheme.isPrismOnly(section));
        }
        for (ComponentTheme.Key key : ComponentTheme.Key.values()) {
            assertEquals(key.section.isPrismOnly(), key.isPrismOnly());
            assertEquals(key == EDGE_WIDTH || key == EDGE_LIFT || key.section == ComponentTheme.Section.GESTURE,
                    key.isMotionOnly());
        }
        for (ComponentTheme.Color color : ComponentTheme.Color.values()) {
            boolean prism = switch (color) {
                case GLOW, TOP_DAY, TOP_NIGHT, BOTTOM_DAY, BOTTOM_NIGHT -> true;
                default -> false;
            };
            assertEquals(prism, color.isPrismOnly());
        }
        // Card scale always stays strictly positive even at worst-case (min scale, max step).
        ComponentTheme extremeCards = ComponentTheme.builder()
                .set(CARD_SCALE, CARD_SCALE.min)
                .set(CARD_STEP, CARD_STEP.max)
                .build();
        assertTrue(extremeCards.get(CARD_SCALE) - extremeCards.get(CARD_STEP) >= 0.45f);
        // FormSheet delegates FORM_TOP_PADDING into Dock's TOP_PADDING, so its bounds must stay inside TOP_PADDING.
        assertTrue(FORM_TOP_PADDING.min >= TOP_PADDING.min);
        assertTrue(FORM_TOP_PADDING.max <= TOP_PADDING.max);
        // OptionRow's maximum start inset + icon + gap + switch end inset must leave positive room in a standard menu/form.
        float maxOptionChrome = OPTION_PADDING.max + OPTION_ICON.max + OPTION_ICON_GAP.max + 72f;
        assertTrue(maxOptionChrome < FLYOUT_WIDTH.initial);
        assertTrue(maxOptionChrome < FORM_MAX_WIDTH.min);
        // Dock stop and tone threshold cross-key rejections remain enforced.
        assertThrows(IllegalArgumentException.class, () -> ComponentTheme.builder().set(LOW, 290).build());
        assertThrows(IllegalArgumentException.class, () -> ComponentTheme.builder().set(MIN_HEIGHT, 400).set(HIGH, 300).build());
        assertThrows(IllegalArgumentException.class, () -> ComponentTheme.builder().set(SHADE_ENTER, 76).build());
    }

    @Test public void flyoutItemCanImmediatelyShowInputPromptWhileClosing() {
        View content = new View(activity);
        content.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        View anchor = new View(activity);
        present(content, 200);
        present(anchor, 48);
        frames(4);

        InputPrompt[] holder = new InputPrompt[1];
        Flyout menu = new Flyout(root, ComponentTheme.defaults(), -1, 0xff121212, 0xff1144aa);
        menu.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        menu.item("Rename", null, false, () -> {
            InputPrompt prompt = new InputPrompt(root, ComponentTheme.defaults(), "Rename", -1, 0xff121212, 0xff1144aa);
            holder[0] = prompt;
            prompt.show();
        });
        menu.show(anchor);
        layoutHost();
        frames(70);

        // An active overlay still blocks a second overlay.
        InputPrompt blocked = new InputPrompt(root, ComponentTheme.defaults(), "Blocked", -1, 0xff121212, 0xff1144aa);
        blocked.show();
        assertNull(blocked.getParent());

        android.view.ViewGroup list = (android.view.ViewGroup) ((ScrollView) menu.surface().getChildAt(0)).getChildAt(0);
        list.getChildAt(0).performClick();

        InputPrompt prompt = holder[0];
        assertNotNull(prompt);
        assertTrue(menu.isClosing());
        assertSame(root, menu.getParent());
        assertSame(root, prompt.getParent());
        assertFalse(prompt.isClosing());
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_YES, menu.getImportantForAccessibility());
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS, content.getImportantForAccessibility());

        layoutHost();
        frames(95);
        assertNull(menu.getParent());
        assertSame(root, prompt.getParent());
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS, content.getImportantForAccessibility());

        prompt.dismiss();
        frames(95);
        assertNull(prompt.getParent());
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO, content.getImportantForAccessibility());
    }

    @Test public void flyoutItemCanImmediatelyShowNoticeWhileClosing() {
        View anchor = new View(activity);
        present(anchor, 48);
        frames(4);

        Notice notice = new Notice(activity);
        Flyout menu = new Flyout(root, ComponentTheme.defaults(), -1, 0xff121212, 0xff1144aa);
        menu.item("Copy", null, false, () -> notice.show(root, "Copied", 0));
        menu.show(anchor);
        layoutHost();
        frames(70);

        // An active overlay still blocks Notice.show().
        Notice blocked = new Notice(activity);
        blocked.show(root, "Blocked", 0);
        assertNull(blocked.getParent());

        android.view.ViewGroup list = (android.view.ViewGroup) ((ScrollView) menu.surface().getChildAt(0)).getChildAt(0);
        list.getChildAt(0).performClick();

        assertTrue(menu.isClosing());
        assertSame(root, menu.getParent());
        assertSame(root, notice.getParent());

        layoutHost();
        frames(30);
        assertSame(root, notice.getParent());
        frames(70);
        assertNull(menu.getParent());
        assertSame(root, notice.getParent());

        notice.dismiss();
        frames(80);
        assertNull(notice.getParent());
    }
}
