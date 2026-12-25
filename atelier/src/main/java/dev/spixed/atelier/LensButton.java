package dev.spixed.atelier;

import static dev.spixed.atelier.ComponentTheme.Key.*;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.WeakHashMap;

/** Clickable content with a bounded elastic translation. Drag distance is measured on screen. */
public final class LensButton extends Pane {
    private final PressMotion motion = new PressMotion(this, PRESS_GROWTH.initial);
    private final ButtonLift lift = new ButtonLift(this);
    private final int slop;
    private int pointer = -1;
    private boolean dragged;
    private final Runnable returnHome = () -> motion.release(lift::lower);
    private final WeakHashMap<TextView, ColorStateList> labelColors = new WeakHashMap<>();
    private final Paint disabledPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int disabledFill, disabledText, disabledBorder;

    /** Animate a bounded excursion in fractions of travel, then release to the rest position. */
    public void animateDrag(float x, float y, long holdMillis) {
        if (!(Math.abs(x) <= 1 && Math.abs(y) <= 1) || holdMillis < 0) {
            throw new IllegalArgumentException("Invalid displacement or hold");
        }
        if (!isEnabled() || pointer >= 0 || !isAttachedToWindow() || !android.animation.ValueAnimator.areAnimatorsEnabled()) return;
        removeCallbacks(returnHome);
        lift.raise();
        motion.glide(x, y);
        postDelayed(returnHome, holdMillis);
    }

    public void releaseDrag() {
        if (!isEnabled() || pointer >= 0) return;
        removeCallbacks(returnHome);
        returnHome.run();
    }

    public LensButton(@NonNull Context context) { this(context, null); }

    public LensButton(@NonNull Context context, @Nullable AttributeSet attributes) {
        super(context, attributes);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        setFocusable(true);
        setClickable(true);
        if (getResources().getConfiguration().isNightModeActive()) disabledColors(0xff35383f, 0xff969ba5, 0xff43474f);
        else disabledColors(0xffeef0f3, 0xff838b96, 0xffdce0e6);
    }

    /** Opaque disabled surface and label colors, plus an ARGB outline (zero hides it). */
    public void disabledColors(int surface, int text, int border) {
        disabledFill = surface | Color.BLACK;
        disabledText = text | Color.BLACK;
        disabledBorder = border;
        if (!isEnabled()) {
            tintLabels(this, true);
            invalidate();
        }
    }

    @Override public void setEnabled(boolean enabled) {
        if (enabled == isEnabled()) return;
        super.setEnabled(enabled);
        if (motion == null) return;
        if (!enabled) resetGesture();
        tintLabels(this, !enabled);
        invalidate();
    }

    private void tintLabels(View view, boolean disabled) {
        if (view instanceof TextView text) {
            if (disabled) {
                labelColors.putIfAbsent(text, text.getTextColors());
                text.setTextColor(disabledText);
            } else {
                ColorStateList original = labelColors.remove(text);
                if (original != null) text.setTextColor(original);
            }
        } else if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) tintLabels(group.getChildAt(i), disabled);
        }
    }

    @Override public void onViewAdded(View child) {
        super.onViewAdded(child);
        if (!isEnabled()) tintLabels(child, true);
    }

    @Override public void onViewRemoved(View child) {
        if (!isEnabled()) tintLabels(child, false);
        super.onViewRemoved(child);
    }

    @Override protected void onDraw(Canvas canvas) {
        if (isEnabled()) {
            super.onDraw(canvas);
            return;
        }
        float radius = cornerRadius();
        disabledPaint.setStyle(Paint.Style.FILL);
        disabledPaint.setColor(disabledFill);
        canvas.drawRoundRect(0, 0, getWidth(), getHeight(), radius, radius, disabledPaint);
        float width = getResources().getDisplayMetrics().density * componentTheme().get(EDGE_WIDTH);
        if (width <= 0 || Color.alpha(disabledBorder) == 0) return;
        float half = width / 2;
        float corner = Math.max(0, radius - half);
        disabledPaint.setStyle(Paint.Style.STROKE);
        disabledPaint.setColor(disabledBorder);
        disabledPaint.setStrokeWidth(width);
        canvas.drawRoundRect(half, half, getWidth() - half, getHeight() - half, corner, corner, disabledPaint);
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
    @Override public boolean performClick() { return isEnabled() && super.performClick(); }
    @Override public boolean callOnClick() { return isEnabled() && super.callOnClick(); }
    @Override public boolean onInterceptTouchEvent(MotionEvent event) { return true; }

    @Override public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (!isEnabled()) return false;
        if (action == MotionEvent.ACTION_DOWN) {
            removeCallbacks(returnHome);
            pointer = event.getPointerId(0);
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            dragged = false;
            lift.raise();
            setPressed(true);
            motion.begin(event, 0);
            return true;
        }
        int index = event.findPointerIndex(pointer);
        if (index < 0 || action == MotionEvent.ACTION_CANCEL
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
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        setPressed(false);
        returnHome.run();
    }

    private void resetGesture() {
        removeCallbacks(returnHome);
        if (pointer >= 0 && getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        pointer = -1;
        setPressed(false);
        motion.reset();
        lift.reset();
    }

    @Override protected void onDetachedFromWindow() {
        resetGesture();
        super.onDetachedFromWindow();
    }
}
