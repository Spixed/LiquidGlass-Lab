package dev.spixed.atelier;

import static dev.spixed.atelier.ComponentTheme.Key.SWIPE_FRACTION;

import android.content.Context;
import android.graphics.Canvas;
import android.os.Bundle;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.IdentityHashMap;
import java.util.function.IntConsumer;

/** Full-viewport pages. The only animated quantity is the horizontal scroll position in pages. */
public final class SwipePager extends FrameLayout {
    private final HorizontalDrag drag = new HorizontalDrag(this);
    private final Spring cursor = new Spring(this, MotionTheme.Role.SELECT, this::scroll);
    private final IdentityHashMap<View, Integer> hidden = new IdentityHashMap<>();
    private ComponentTheme theme = ComponentTheme.defaults();
    private IntConsumer change;
    private float origin;
    private int page;

    public SwipePager(@NonNull Context context) { this(context, null); }

    public SwipePager(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setFocusable(true);
    }

    public void applyTheme(@NonNull ComponentTheme value) {
        theme = value;
        cursor.theme(value.motion());
    }

    public int page() { return page; }
    public void onPageChange(@Nullable IntConsumer listener) { change = listener; }

    /** Notify once when the destination changes, including programmatic navigation. */
    public void setPage(int index, boolean animate) {
        if (index < 0 || index >= getChildCount()) throw new IndexOutOfBoundsException("Page " + index);
        drag.reset();
        select(index, animate, 0);
    }

    private void select(int index, boolean animate, float speed) {
        boolean changed = page != index;
        page = index;
        if (changed) updateAccessibility();
        if (!animate) cursor.place(index);
        else if (speed != 0) cursor.impulse(index, speed);
        else cursor.seek(index);
        if (changed && change != null) change.accept(index);
    }

    private int direction() { return getLayoutDirection() == LAYOUT_DIRECTION_RTL ? -1 : 1; }
    private int span() { return Math.max(1, getWidth() - getPaddingLeft() - getPaddingRight()); }
    private int last() { return Math.max(0, getChildCount() - 1); }
    private void scroll(float value) { scrollTo(Math.round(direction() * value * span()), 0); }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        super.onMeasure(widthSpec, heightSpec);
        int width = Math.max(0, getMeasuredWidth() - getPaddingLeft() - getPaddingRight());
        int height = Math.max(0, getMeasuredHeight() - getPaddingTop() - getPaddingBottom());
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
        }
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            int x = getPaddingLeft() + direction() * i * span();
            child.layout(x, getPaddingTop(), x + child.getMeasuredWidth(), getPaddingTop() + child.getMeasuredHeight());
        }
        if (page > last()) {
            drag.reset();
            select(last(), false, 0);
        }
        scroll(cursor.value());
        updateAccessibility();
    }

    private void updateAccessibility() {
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (i == page) restore(child);
            else if (!hidden.containsKey(child)) {
                hidden.put(child, child.getImportantForAccessibility());
                child.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            }
        }
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        // ButtonLift can temporarily disable ancestor clipping. Keep adjacent pages in the viewport.
        int save = canvas.save();
        canvas.clipRect(getScrollX() + getPaddingLeft(), getPaddingTop(),
                getScrollX() + getWidth() - getPaddingRight(), getHeight() - getPaddingBottom());
        super.dispatchDraw(canvas);
        canvas.restoreToCount(save);
    }

    private void restore(View child) {
        Integer prior = hidden.remove(child);
        if (prior != null) child.setImportantForAccessibility(prior);
    }

    @Override public void onViewRemoved(View child) {
        restore(child);
        super.onViewRemoved(child);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if (!isEnabled() || getChildCount() == 0) return super.dispatchTouchEvent(event);
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            origin = cursor.value();
            cursor.place(origin);
        }
        drag.observe(event, 0);
        if (drag.dragging) follow();
        else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) cursor.seek(page);
        super.dispatchTouchEvent(event);
        if (drag.finished) drag.reset();
        return true; // Keep the stream even when DOWN lands between child controls.
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) { return drag.dragging; }

    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled && drag != null) {
            drag.reset();
            cursor.seek(page);
        }
    }

    private void follow() {
        if (drag.cancelled) {
            cursor.seek(page);
            return;
        }
        float distance = -direction() * drag.dx / span();
        float raw = origin + distance;
        // A re-grab during overshoot must not compress the already displayed offset a second time.
        float bound = Math.max(Math.min(0, origin), Math.min(Math.max(last(), origin), raw));
        float excess = raw - bound;
        float gain = 1 / (1 + Math.abs(excess) / theme.get(SWIPE_FRACTION));
        // Place even on UP. The spring starts at the last finger coordinate, never the old page.
        cursor.place(bound + excess * gain);
        if (!drag.finished) return;
        int delta = -direction() * drag.direction(theme, span());
        int target = Math.max(0, Math.min(last(), Math.round(origin) + delta));
        // Differentiate the edge resistance so that release speed is in displayed pages/s.
        float speed = -direction() * drag.velocity / span() * gain * gain;
        select(target, true, speed);
    }

    private boolean step(int delta) {
        int index = page + delta;
        if (!isEnabled() || index < 0 || index >= getChildCount()) return false;
        setPage(index, true);
        return true;
    }

    @Override public boolean onKeyDown(int key, KeyEvent event) {
        if (key == KeyEvent.KEYCODE_DPAD_LEFT) return step(-direction());
        if (key == KeyEvent.KEYCODE_DPAD_RIGHT) return step(direction());
        return super.onKeyDown(key, event);
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (!isEnabled()) return;
        info.setScrollable(getChildCount() > 1);
        if (page > 0) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
        if (page < last()) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
    }

    @Override public boolean performAccessibilityAction(int action, Bundle args) {
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) return step(1);
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) return step(-1);
        return super.performAccessibilityAction(action, args);
    }

    @Override protected void onDetachedFromWindow() {
        drag.reset();
        cursor.place(page);
        super.onDetachedFromWindow();
    }
}
