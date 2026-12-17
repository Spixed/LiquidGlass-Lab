package dev.spixed.motion;

import static dev.spixed.motion.ComponentTheme.Key.*;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.Button;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Clickable content with a bounded elastic translation. Drag distance is measured on screen. */
public final class LensButton extends Pane {
    private final PressMotion motion = new PressMotion(this, PRESS_GROWTH.initial);
    private final int slop;
    private int pointer = -1;
    private boolean dragged;
    private final Runnable returnHome = motion::release;

    /** Animate a bounded excursion in fractions of travel, then release to the rest position. */
    public void animateDrag(float x, float y, long holdMillis) {
        if (!(Math.abs(x) <= 1 && Math.abs(y) <= 1) || holdMillis < 0) {
            throw new IllegalArgumentException("Invalid displacement or hold");
        }
        if (pointer >= 0 || !isAttachedToWindow() || !android.animation.ValueAnimator.areAnimatorsEnabled()) return;
        removeCallbacks(returnHome);
        motion.glide(x, y);
        postDelayed(returnHome, holdMillis);
    }

    public void releaseDrag() {
        if (pointer >= 0) return;
        removeCallbacks(returnHome);
        motion.release();
    }

    public LensButton(@NonNull Context context) { this(context, null); }

    public LensButton(@NonNull Context context, @Nullable AttributeSet attributes) {
        super(context, attributes);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        setFocusable(true);
        setClickable(true);
    }

    @Override public void applyTheme(@NonNull ComponentTheme value) {
        super.applyTheme(value);
        motion.growth(value.get(PRESS_GROWTH));
        setMotionTheme(value.motion());
    }

    /** Replace the press and direct-drag responses without changing travel limits. */
    public void setMotionTheme(@NonNull MotionTheme value) { motion.theme(value); }

    /** Elastic travel limit in dp. Default 22 on each axis. */
    public void travel(float widthDp, float heightDp) {
        motion.range(widthDp, heightDp, false);
    }

    /** Direct manipulation during the gesture, elastic return after release. */
    public void dragWithin(float widthDp, float heightDp) {
        motion.range(widthDp, heightDp, true);
    }

    @Override public CharSequence getAccessibilityClassName() { return Button.class.getName(); }
    @Override public boolean performClick() { return super.performClick(); }
    @Override public boolean onInterceptTouchEvent(MotionEvent event) { return isEnabled(); }

    @Override public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (!isEnabled() && pointer == -1) return false;
        if (action == MotionEvent.ACTION_DOWN) {
            removeCallbacks(returnHome);
            pointer = event.getPointerId(0);
            getParent().requestDisallowInterceptTouchEvent(true);
            dragged = false;
            setPressed(true);
            motion.begin(event, 0);
            return true;
        }
        int index = event.findPointerIndex(pointer);
        if (index < 0 || action == MotionEvent.ACTION_CANCEL || !isEnabled()
                || (action == MotionEvent.ACTION_POINTER_UP && event.getActionIndex() == index)) {
            release();
            return true;
        }
        float dx = motion.dx(event, index);
        float dy = motion.dy(event, index);
        dragged |= dx * dx + dy * dy > slop * slop;
        if (action == MotionEvent.ACTION_MOVE) {
            motion.drag(event, index);
        } else if (action == MotionEvent.ACTION_UP) {
            release();
            if (!dragged) performClick();
        }
        return true;
    }

    private void release() {
        if (pointer == -1) return;
        pointer = -1;
        getParent().requestDisallowInterceptTouchEvent(false);
        setPressed(false);
        motion.release();
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(returnHome);
        pointer = -1;
        setPressed(false);
        motion.reset();
        super.onDetachedFromWindow();
    }
}
