package dev.spixed.atelier;

import static dev.spixed.atelier.ComponentTheme.Key.*;

import android.content.Context;
import android.graphics.Canvas;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.SeekBar;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.function.IntConsumer;

/** Discrete progress with a moving liquid bridge. */
public final class DropRail extends View {
    private final Track track;
    private final android.animation.ValueAnimator glide = new android.animation.ValueAnimator();
    private int destination = -1;
    private int glideDirection = 1;
    private final int count;
    private final DropPainter painter = new DropPainter();
    private float origin, gap, radius;
    private ComponentTheme theme = ComponentTheme.defaults();
    private int foreground = 0xff008e83;
    private int muted = 0x883b625c;
    private IntConsumer listener;

    public DropRail(@NonNull Context context) { this(context, 5); }

    public DropRail(@NonNull Context context, int count) {
        super(context);
        this.count = count;
        track = new Track(this, count, this::invalidate, this::changed);
        glide.setInterpolator(this::crossStop);
        glide.addUpdateListener(frame -> track.follow((float) frame.getAnimatedValue()));
        glide.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (destination >= 0) track.choose(destination, false);
            }
        });
        setFocusable(true);
        setClickable(true);
    }

    /** Update drop springs, preserving position and velocity. */
    public void setMotionTheme(@NonNull MotionTheme value) { track.theme(value); }

    /** Recalculate the preferred size, drawing geometry and touch spacing. */
    public void applyTheme(@NonNull ComponentTheme value) {
        theme = java.util.Objects.requireNonNull(value);
        setMotionTheme(theme.motion());
        geometry(getWidth(), getHeight());
        requestLayout();
        invalidate();
    }

    @Override protected void onMeasure(int width, int height) {
        float dp = getResources().getDisplayMetrics().density;
        setMeasuredDimension(resolveSize(Math.round((count + 1f) * theme.get(MAX_GAP) * dp), width),
                resolveSize(Math.round(theme.get(DROP_HEIGHT) * dp), height));
    }

    public void palette(int active, int idle) {
        foreground = active;
        muted = idle;
        invalidate();
    }

    public int selected() { return track.selection(); }
    public void select(int position, boolean animate) {
        cancelGlide();
        track.choose(position, animate);
    }

    /** Advance one stop per call, reversing at either end even after manual selection. */
    public void glideToNext(long millis) {
        int index = selected();
        if (index == 0) glideDirection = 1;
        if (index == count - 1) glideDirection = -1;
        glideTo(index + glideDirection, millis);
    }

    /** Traverse fractional stops so departure and arrival bridges are both visible. */
    public void glideTo(int position, long millis) {
        if (position < 0 || position >= count) throw new IndexOutOfBoundsException("Stop " + position);
        if (track.isTracking()) return;
        cancelGlide();
        if (!isAttachedToWindow() || millis <= 0 || !android.animation.ValueAnimator.areAnimatorsEnabled()) {
            select(position, false);
            return;
        }
        destination = position;
        glide.setFloatValues(track.current(), position);
        glide.setDuration(millis);
        glide.start();
    }

    // Give the two narrow contact bands more screen time. The thumb still clears
    // both neighbors at the midpoint. The same distance rule works at every density.
    private float crossStop(float t) {
        if (gap <= 0) return t;
        float contact = Math.min(.36f, 1.4f * radius / gap);
        float side = Math.min(t, 1 - t);
        float f = side < .3f ? side / .3f : (side - .3f) / .2f;
        float ease = f * f * (3 - 2 * f);
        float position = side < .3f ? contact * ease : contact + (.5f - contact) * ease;
        return t < .5f ? position : 1 - position;
    }

    private void cancelGlide() {
        destination = -1;
        glide.cancel();
    }

    public void stopGlide() {
        if (glide.isStarted()) select(Math.max(0, Math.min(count - 1, Math.round(track.current()))), true);
    }

    @Override protected void onDetachedFromWindow() {
        cancelGlide();
        super.onDetachedFromWindow();
    }
    public void onChange(@Nullable IntConsumer listener) { this.listener = listener; }

    private void changed() {
        if (listener != null) listener.accept(selected());
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        geometry(w, h);
    }

    private void geometry(int w, int h) {
        float density = getResources().getDisplayMetrics().density;
        gap = Math.min(w / (count + 1f), theme.get(MAX_GAP) * density);
        radius = Math.min(theme.get(DOT_RADIUS) * density, Math.min(h * .4f, gap * .265f));
        origin = (w - (count - 1) * gap) / 2;
    }

    @Override protected void onDraw(Canvas canvas) {
        float y = getHeight() * .5f;
        float x = origin + track.position() * gap;
        int active = isEnabled() ? foreground : muted;
        painter.draw(getResources(), canvas, origin, y, gap, count, x, radius,
                track.stretch() * theme.get(STRETCH), theme.get(STOP_SCALE), active, muted);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) cancelGlide();
        boolean handled = track.touch(event, origin, gap);
        if (handled && event.getActionMasked() == MotionEvent.ACTION_UP) performClick();
        return handled;
    }
    @Override public boolean performClick() { return super.performClick(); }

    @Override public boolean onKeyDown(int key, KeyEvent event) {
        if (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) {
            int direction = key == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1;
            return step(getLayoutDirection() == LAYOUT_DIRECTION_RTL ? -direction : direction);
        }
        return super.onKeyDown(key, event);
    }

    private boolean step(int delta) {
        if (!isEnabled()) return false;
        stopGlide();
        int next = selected() + delta;
        if (next < 0 || next >= count) return false;
        track.activate(next);
        return true;
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName(SeekBar.class.getName());
        info.setRangeInfo(new AccessibilityNodeInfo.RangeInfo(AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT,
                0, count - 1, selected()));
        if (!isEnabled()) return;
        if (selected() > 0) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
        if (selected() < count - 1) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
    }

    @Override public boolean performAccessibilityAction(int action, Bundle args) {
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) return step(1);
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) return step(-1);
        return super.performAccessibilityAction(action, args);
    }
}
