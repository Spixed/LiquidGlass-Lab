package dev.spixed.atelier.lab;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.SeekBar;

/** Fractional positions paint the preview. Only a confirmed stop changes the saved palette. */
@android.annotation.SuppressLint("ViewConstructor")
final class PaletteRail extends View {
    interface Listener {
        void preview(Ink left, Ink right, float fraction);
        void choose(int index);
    }

    private final Ink[] inks;
    private final Listener listener;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private final int slop, surface, track;
    private final ValueAnimator glide = new ValueAnimator();
    private int selected, pointer = -1;
    private float position, downX, downY;
    private boolean dragging;

    PaletteRail(Context context, Ink[] inks, int initial, int surface, int track, Listener listener) {
        super(context);
        this.inks = inks;
        this.listener = listener;
        this.surface = surface;
        this.track = track;
        dp = getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        position = selected = initial;
        setFocusable(true);
        setClickable(true);
        setContentDescription("配色选择");
        setStateDescription(inks[initial].name());
        glide.setDuration(210);
        glide.addUpdateListener(frame -> move((float) frame.getAnimatedValue()));
    }

    private float step() { return Math.max(1, getWidth() - 36 * dp) / (inks.length - 1); }

    private void move(float value) {
        position = Math.max(0, Math.min(inks.length - 1, value));
        int left = (int) position;
        listener.preview(inks[left], inks[Math.min(inks.length - 1, left + 1)], position - left);
        invalidate();
    }

    void stepBy(int delta) { select(Math.floorMod(selected + delta, inks.length)); }

    private void select(int index) {
        glide.cancel();
        if (selected != index) {
            selected = index;
            setStateDescription(inks[index].name());
            listener.choose(index);
        }
        if (!ValueAnimator.areAnimatorsEnabled()) {
            move(index);
        } else {
            glide.setDuration(210 + Math.round(95 * Math.max(0, Math.abs(position - index) - 1)));
            glide.setFloatValues(position, index);
            glide.start();
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        float x = 18 * dp, y = getHeight() / 2f;
        paint.setColor(track);
        paint.setStrokeWidth(2 * dp);
        canvas.drawLine(x, y, getWidth() - x, y, paint);
        for (int i = 0; i < inks.length; i++) {
            paint.setColor(inks[i].mid());
            canvas.drawCircle(x + step() * i, y, 8 * dp, paint);
        }
        float center = x + step() * position;
        int left = (int) position;
        int color = Ink.mix(inks[left].mid(), inks[Math.min(left + 1, inks.length - 1)].mid(), position - left);
        float r = dp * (dragging ? 16 : 14);
        paint.setColor(Ink.legible(color, surface));
        canvas.drawCircle(center, y, r, paint);
        paint.setColor(surface);
        canvas.drawCircle(center, y, r - 2 * dp, paint);
        paint.setColor(color);
        canvas.drawCircle(center, y, r - 4 * dp, paint);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            glide.cancel();
            downX = event.getX();
            downY = event.getY();
            pointer = event.getPointerId(0);
            return true;
        }
        int i = event.findPointerIndex(pointer);
        if (action == MotionEvent.ACTION_CANCEL || i < 0 || event.getPointerCount() > 1) {
            endTouch();
            select(selected);
            return true;
        }
        float dx = Math.abs(event.getX(i) - downX), dy = Math.abs(event.getY(i) - downY);
        float next = (event.getX(i) - 18 * dp) / step();
        if (!dragging && dy > slop && dy > dx) {
            endTouch();
            select(selected);
        } else if (action == MotionEvent.ACTION_UP) {
            boolean tap = !dragging;
            endTouch();
            select(Math.min(inks.length - 1, Math.max(0, Math.round(next))));
            if (tap) performClick();
        } else if (dragging || dx > slop) {
            dragging = true;
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            move(next);
        }
        return true;
    }

    private void endTouch() {
        pointer = -1;
        dragging = false;
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
    }

    @Override public boolean performClick() { return super.performClick(); }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            stepBy(keyCode == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName(SeekBar.class.getName());
        info.setRangeInfo(new AccessibilityNodeInfo.RangeInfo(AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT,
                0, inks.length - 1, selected));
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
    }

    @Override public boolean performAccessibilityAction(int action, Bundle args) {
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD || action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) {
            stepBy(action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ? 1 : -1);
            return true;
        }
        return super.performAccessibilityAction(action, args);
    }

    @Override protected void onDetachedFromWindow() {
        glide.cancel();
        super.onDetachedFromWindow();
    }
}
