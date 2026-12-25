package dev.spixed.atelier;

import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** A vertical stack revealed from the top. Use wrap_content height below a separate trigger. */
public final class CollapsiblePane extends LinearLayout {
    private final Spring height = new Spring(this, MotionTheme.Role.COLLAPSE, this::render);
    private boolean expanded;
    private int fullHeight;
    private View trigger, arrow;

    public CollapsiblePane(@NonNull Context context) { this(context, null); }

    public CollapsiblePane(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        // The viewport clips once in dispatchDraw, so raised children can cross row boundaries.
        setClipChildren(false);
        setClipToPadding(false);
        height.resolution(.25);
        updateState();
    }

    public void setMotionTheme(@NonNull MotionTheme theme) { height.theme(theme); }
    public void applyTheme(@NonNull ComponentTheme theme) { setMotionTheme(theme.motion()); }

    /** Own the row's click listener and rotate a down arrow through 180 degrees. Null unbinds. */
    public void bind(@Nullable View row, @Nullable View chevron) {
        if (trigger != null) {
            trigger.setOnClickListener(null);
            trigger.setStateDescription(null);
        }
        trigger = row;
        arrow = chevron;
        if (row != null) row.setOnClickListener(view -> toggle());
        updateState();
        rotateArrow();
    }

    public boolean isExpanded() { return expanded; }
    public void toggle() { setExpanded(!expanded); }
    public void setExpanded(boolean value) { setExpanded(value, true); }

    /** Retarget the moving spring, or place it immediately for initial and restored state. */
    public void setExpanded(boolean value, boolean animate) {
        expanded = value;
        updateState();
        height.tune(value ? MotionTheme.Role.EXPAND : MotionTheme.Role.COLLAPSE);
        int target = value ? fullHeight : 0;
        if (animate && isLaidOut()) height.seek(target);
        else height.place(target);
        rotateArrow();
    }

    private void updateState() {
        setDescendantFocusability(expanded ? FOCUS_BEFORE_DESCENDANTS : FOCUS_BLOCK_DESCENDANTS);
        if (!expanded && hasFocus()) clearFocus();
        setImportantForAccessibility(expanded ? IMPORTANT_FOR_ACCESSIBILITY_AUTO : IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        if (trigger != null) {
            trigger.setStateDescription(getResources().getString(expanded
                    ? R.string.liquidglass_expanded : R.string.liquidglass_collapsed));
        }
    }

    private int visibleHeight() {
        return Math.max(0, Math.min(fullHeight, Math.round(height.value())));
    }

    private void rotateArrow() {
        if (arrow == null) return;
        float progress = fullHeight > 0 ? height.value() / fullHeight : (expanded ? 1 : 0);
        arrow.setRotation(180 * Math.max(0, Math.min(1, progress)));
    }

    private void render(float ignored) {
        rotateArrow();
        if (visibleHeight() != getMeasuredHeight()) requestLayout();
        invalidate();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        // Measure at the parent's full limit on every pass. Only our reported height changes.
        super.onMeasure(widthSpec, heightSpec);
        if (fullHeight != getMeasuredHeight()) {
            fullHeight = getMeasuredHeight();
            if (expanded) {
                if (height.moving()) height.seek(fullHeight);
                else height.place(fullHeight);
            }
            rotateArrow();
        }
        setMeasuredDimension(getMeasuredWidthAndState(), resolveSize(visibleHeight(), heightSpec));
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, top + fullHeight);
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        int save = canvas.save();
        canvas.clipRect(0, 0, getWidth(), visibleHeight());
        super.dispatchDraw(canvas);
        canvas.restoreToCount(save);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN && (!expanded || event.getY() >= visibleHeight())) {
            return false;
        }
        return super.dispatchTouchEvent(event);
    }
}
