package dev.spixed.atelier;

import static dev.spixed.atelier.ComponentTheme.Key.*;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import android.widget.Button;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;

/** Add to a FrameLayout with WRAP_CONTENT on both axes. Docking uses physical screen edges. */
public final class EdgeHandle extends View {
    public interface DockListener { void onDock(boolean right, float fraction); }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Spring side = new Spring(this, MotionTheme.Role.DIRECT, value -> position());
    private final Spring press = new Spring(this, MotionTheme.Role.PRESS, value -> invalidate());
    private final OnLayoutChangeListener resize = (v, l, t, r, b, ol, ot, or, ob) -> position();
    private final int slop;
    private final int[] location = new int[2];
    private final Runnable hold = this::beginMove;
    private ComponentTheme theme = ComponentTheme.defaults();
    private Insets safe = Insets.NONE;
    private boolean right, tracking, moving, swiping, tap, originalRight;
    private float fraction = .5f, originalFraction, startX, startY;
    private Runnable swipe;
    private DockListener dockListener;
    private RadialMenu menu;

    public EdgeHandle(@NonNull Context context) { this(context, null); }

    public EdgeHandle(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        setFocusable(true);
        setClickable(true);
        setOnApplyWindowInsetsListener((view, window) -> {
            safe = window.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            position();
            return window;
        });
        applyTheme(theme);
    }

    public void applyTheme(@NonNull ComponentTheme value) {
        theme = value;
        paint.setColor(value.color(ComponentTheme.Color.FIELD_ACCENT));
        side.theme(value.motion());
        press.theme(value.motion());
        requestLayout();
        invalidate();
    }

    /** Restore a previously committed position. 0 and 1 are the first and last safe positions. */
    public void dock(boolean right, float fraction) {
        if (!(fraction >= 0 && fraction <= 1)) throw new IllegalArgumentException("Expected fraction in [0, 1]");
        this.right = right;
        this.fraction = fraction;
        side.place(right ? 1 : 0);
    }

    public boolean isRight() { return right; }
    public float fraction() { return fraction; }
    public void onDock(@Nullable DockListener listener) { dockListener = listener; }

    /** Called once per inward gesture. Calling RadialMenu.show(this) here continues the same drag. */
    public void onSwipeIn(@Nullable Runnable listener) { swipe = listener; }
    void forwardTo(RadialMenu target) { if (swiping) menu = target; }

    private int px(ComponentTheme.Key key) { return Math.round(theme.get(key) * getResources().getDisplayMetrics().density); }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(resolveSize(px(HANDLE_TOUCH_WIDTH), widthSpec), resolveSize(px(HANDLE_TOUCH_HEIGHT), heightSpec));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        position();
    }

    @Override protected void onSizeChanged(int w, int h, int oldWidth, int oldHeight) {
        super.onSizeChanged(w, h, oldWidth, oldHeight);
        setSystemGestureExclusionRects(List.of(new Rect(0, 0, w, h)));
    }

    private int range(View parent) {
        return Math.max(0, parent.getHeight() - safe.top - safe.bottom - getHeight());
    }

    private void position() {
        if (!(getParent() instanceof View parent)) return;
        int width = Math.max(0, parent.getWidth() - safe.left - safe.right - getWidth());
        setX(safe.left + Math.max(0, Math.min(1, side.value())) * width);
        setY(safe.top + fraction * range(parent));
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float growth = press.value() * px(INSET);
        float w = Math.min(getWidth(), px(HANDLE_WIDTH) + growth);
        float h = Math.min(getHeight(), px(HANDLE_HEIGHT) + growth);
        float left = Math.max(0, Math.min(1, side.value())) * (getWidth() - w);
        float top = (getHeight() - h) / 2;
        canvas.drawRoundRect(left, top, left + w, top + h, w / 2, w / 2, paint);
    }

    private void beginMove() {
        if (!tap || !isEnabled()) return;
        tap = false;
        moving = true;
        if (theme.get(HAPTIC) != 0) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    }

    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled && tracking) end(true);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (!isEnabled() || action == MotionEvent.ACTION_CANCEL || event.getPointerCount() > 1) {
            end(true);
            return true;
        }
        if (action == MotionEvent.ACTION_DOWN) {
            originalRight = right;
            originalFraction = fraction;
            startX = event.getRawX();
            startY = event.getRawY();
            tracking = tap = true;
            setPressed(true);
            press.startToward(1, .45);
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            postDelayed(hold, ViewConfiguration.getLongPressTimeout());
            return true;
        }
        // Showing the menu requests focus and can clear View's pressed flag mid-stream.
        if (!tracking) return true;
        float dx = event.getRawX() - startX;
        float dy = event.getRawY() - startY;
        if (moving && getParent() instanceof View parent) {
            parent.getLocationOnScreen(location);
            boolean next = event.getRawX() - location[0] > parent.getWidth() / 2f;
            if (next != right) {
                right = next;
                side.seek(right ? 1 : 0);
                invalidate();
            }
            if (range(parent) > 0) fraction = Math.max(0, Math.min(1, originalFraction + dy / range(parent)));
            position();
        } else if (!swiping) {
            if (dx * dx + dy * dy > slop * slop) {
                tap = false;
                removeCallbacks(hold);
            }
            if ((right ? -dx : dx) > slop && swipe != null) {
                swiping = true;
                swipe.run();
            }
        }
        boolean up = action == MotionEvent.ACTION_UP;
        if (menu != null) {
            menu.track(event.getRawX(), event.getRawY());
            if (up) menu.performClick();
        }
        if (up) {
            boolean click = tap;
            end(false);
            if (click) performClick();
        }
        return true;
    }

    private void end(boolean cancelled) {
        removeCallbacks(hold);
        if (!tracking) return;
        boolean commit = moving;
        setPressed(false);
        press.release();
        tracking = tap = moving = swiping = false;
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        if (cancelled && menu != null) menu.dismiss();
        menu = null;
        if (cancelled && commit) dock(originalRight, originalFraction);
        if (!cancelled && commit && dockListener != null) dockListener.onDock(right, fraction);
    }

    @Override public boolean performClick() { return isEnabled() && super.performClick(); }
    @Override public CharSequence getAccessibilityClassName() { return Button.class.getName(); }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (getParent() instanceof View parent) parent.addOnLayoutChangeListener(resize);
        requestApplyInsets();
    }

    @Override protected void onDetachedFromWindow() {
        if (getParent() instanceof View parent) parent.removeOnLayoutChangeListener(resize);
        end(true);
        press.place(0);
        super.onDetachedFromWindow();
    }
}
