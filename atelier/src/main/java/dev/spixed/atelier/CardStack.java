package dev.spixed.atelier;

import static dev.spixed.atelier.ComponentTheme.Key.*;

import android.content.Context;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.IdentityHashMap;
import java.util.function.IntConsumer;

/** A horizontally browsable stack of passive cards. A tap activates the front card. */
public final class CardStack extends FrameLayout {
    private final IdentityHashMap<View, Integer> hidden = new IdentityHashMap<>();
    private ComponentTheme theme = ComponentTheme.defaults();
    private final Spring cursor;
    private final int slop;
    private int selected;
    private int pointer = -1;
    private float startX, startY, origin;
    private boolean dragging;
    private IntConsumer change;
    private int[] drawOrder = new int[0];
    private float[] depths = new float[0];

    public CardStack(@NonNull Context context) {
        super(context);
        cursor = new Spring(this, MotionTheme.Role.SELECT, this::render);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        setFocusable(true);
        setClickable(true);
        setClipChildren(false);
        setChildrenDrawingOrderEnabled(true);
        setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
    }

    public void applyTheme(@NonNull ComponentTheme theme) {
        this.theme = theme;
        cursor.theme(theme.motion());
        render(cursor.value());
    }

    private void restoreAccessibility(View card) {
        Integer previous = hidden.remove(card);
        if (previous != null) card.setImportantForAccessibility(previous);
    }

    @Override public void onViewRemoved(View card) {
        restoreAccessibility(card);
        super.onViewRemoved(card);
    }

    public void onChange(@Nullable IntConsumer listener) { change = listener; }
    public int selected() { return selected; }

    public void select(int index, boolean animate) {
        if (index < 0 || index >= getChildCount()) throw new IndexOutOfBoundsException("Card " + index);
        selected = index;
        if (animate) cursor.seek(index);
        else cursor.place(index);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        int last = Math.max(0, getChildCount() - 1);
        if (selected > last) {
            selected = last;
            cursor.place(last);
        } else render(cursor.value());
    }

    private int direction() { return getLayoutDirection() == LAYOUT_DIRECTION_RTL ? -1 : 1; }

    private void render(float position) {
        int count = getChildCount();
        if (drawOrder.length != count) {
            drawOrder = new int[count];
            depths = new float[count];
        }
        for (int i = 0; i < count; i++) {
            View card = getChildAt(i);
            float offset = i - position;
            float depth = Math.abs(offset);
            depths[i] = depth;
            drawOrder[i] = i;
            if (i == selected) restoreAccessibility(card);
            else if (!hidden.containsKey(card)) {
                hidden.put(card, card.getImportantForAccessibility());
                card.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            }
            card.setVisibility(depth >= 2 ? INVISIBLE : VISIBLE);
            if (depth >= 2) continue;
            // Leave a narrow strip of the adjacent cards visible at either end.
            float slide = Math.min(1, depth);
            float scale = theme.get(CARD_SCALE) - theme.get(CARD_STEP) * slide;
            card.setScaleX(scale);
            card.setScaleY(scale);
            card.setTranslationZ(2 - depth);
            card.setTranslationX(direction() * getWidth() * Math.copySign(theme.get(CARD_OFFSET) * slide, offset));
            card.setAlpha(Math.min(1, 2 - depth));
        }
        // Keep back-to-front child drawing order aligned with translationZ across all render paths.
        for (int i = 1; i < count; i++) {
            int key = drawOrder[i];
            float keyDepth = depths[key];
            int j = i - 1;
            while (j >= 0 && depths[drawOrder[j]] < keyDepth) {
                drawOrder[j + 1] = drawOrder[j];
                j--;
            }
            drawOrder[j + 1] = key;
        }
        invalidate();
    }

    @Override protected int getChildDrawingOrder(int childCount, int drawingPosition) {
        if (drawOrder.length == childCount && drawingPosition >= 0 && drawingPosition < childCount) {
            int index = drawOrder[drawingPosition];
            if (index >= 0 && index < childCount) return index;
        }
        return super.getChildDrawingOrder(childCount, drawingPosition);
    }

    private boolean choose(int target) {
        if (!isEnabled() || target < 0 || target >= getChildCount()) return false;
        boolean changed = target != selected;
        select(target, true);
        if (changed && change != null) change.accept(target);
        return true;
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) { return true; }

    @Override public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (!isEnabled() || getChildCount() == 0) return false;
            pointer = event.getPointerId(0);
            startX = event.getX();
            startY = event.getY();
            origin = cursor.value();
            cursor.place(origin);
            return true;
        }
        if (pointer < 0) return false;
        int index = event.findPointerIndex(pointer);
        if (!isEnabled() || action == MotionEvent.ACTION_CANCEL || index < 0 || event.getPointerCount() > 1) {
            release();
            cursor.seek(selected);
            return true;
        }
        float dx = startX - event.getX(index);
        float dy = startY - event.getY(index);
        if (!dragging && Math.abs(dy) > slop && Math.abs(dy) > Math.abs(dx)) {
            release();
            cursor.seek(selected);
            return true;
        }
        if (!dragging && Math.abs(dx) > slop) {
            dragging = true;
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        float position = origin + direction() * dx / Math.max(1, getWidth() * theme.get(CARD_SWIPE_RANGE));
        if (dragging) cursor.place(Math.max(0, Math.min(getChildCount() - 1, position)));
        if (action == MotionEvent.ACTION_UP) {
            boolean tap = !dragging;
            release();
            if (tap) {
                cursor.seek(selected);
                performClick();
            } else choose(Math.round(cursor.value()));
        }
        return true;
    }

    private void release() {
        pointer = -1;
        dragging = false;
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
    }

    @Override public boolean performClick() { return super.performClick(); }

    @Override public boolean onKeyDown(int key, KeyEvent event) {
        if (key == KeyEvent.KEYCODE_DPAD_LEFT) return choose(selected - direction());
        if (key == KeyEvent.KEYCODE_DPAD_RIGHT) return choose(selected + direction());
        return super.onKeyDown(key, event);
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (!isEnabled()) return;
        info.setScrollable(getChildCount() > 1);
        if (selected > 0) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
        if (selected + 1 < getChildCount()) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
    }

    @Override public boolean performAccessibilityAction(int action, Bundle args) {
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) return choose(selected + 1);
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) return choose(selected - 1);
        return super.performAccessibilityAction(action, args);
    }

    @Override protected void onDetachedFromWindow() {
        release();
        cursor.place(selected);
        super.onDetachedFromWindow();
    }
}
