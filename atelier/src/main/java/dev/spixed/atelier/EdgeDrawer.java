package dev.spixed.atelier;

import static dev.spixed.atelier.ComponentTheme.Key.*;

import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.annotation.NonNull;

/** A physical-edge drawer with independent, vertically scrolling rail and content columns. */
@android.annotation.SuppressLint("ViewConstructor")
public final class EdgeDrawer extends Overlay {
    private final ComponentTheme theme;
    private final boolean right;
    private final Pane surface;
    private final LinearLayout rail, content;
    private final LayoutParams railParams, contentParams;
    private final PanelMotion motion;
    private final HorizontalDrag drag = new HorizontalDrag(this);
    private float origin;

    public EdgeDrawer(@NonNull FrameLayout host, @NonNull ComponentTheme theme, boolean right) {
        super(host);
        this.theme = theme;
        this.right = right;
        setOnClickListener(v -> dismiss());
        surface = new Pane(getContext());
        surface.applyTheme(theme);
        surface.overlayColor(theme.color(ComponentTheme.Color.FIELD_SURFACE));
        surface.corners(theme.get(DOCK_CORNER));
        surface.setClickable(true);
        addView(surface);
        int padding = dp(theme.get(FLYOUT_PADDING));
        surface.setPadding(padding, dp(theme.get(FORM_TOP_PADDING)), padding, dp(theme.get(FORM_BOTTOM_PADDING)));

        LinearLayout outer = new LinearLayout(getContext());
        outer.setOrientation(LinearLayout.VERTICAL);
        railParams = new LayoutParams(0, -1, right ? Gravity.RIGHT : Gravity.LEFT);
        surface.addView(outer, railParams);
        LensButton close = new LensButton(getContext());
        close.applyTheme(theme);
        close.corners(theme.get(OPTION_CORNER));
        close.travel(theme.get(INSET), theme.get(INSET));
        close.overlayColor(theme.color(ComponentTheme.Color.FIELD_SURFACE));
        close.setContentDescription(getContext().getText(R.string.liquidglass_form_back));
        close.setOnClickListener(v -> dismiss());
        TextView arrow = new TextView(getContext());
        arrow.setText(right ? "→" : "←");
        arrow.setTextSize(theme.get(FORM_TITLE));
        arrow.setTextColor(theme.color(ComponentTheme.Color.FIELD_TEXT_COLOR));
        arrow.setGravity(Gravity.CENTER);
        arrow.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        close.addView(arrow, -1, -1);
        outer.addView(close, -1, dp(theme.get(OPTION_HEIGHT)));
        rail = new OptionRow.Group(getContext());
        outer.addView(new Column(rail), -1, -1);
        content = new OptionRow.Group(getContext());
        contentParams = new LayoutParams(-1, -1);
        surface.addView(new Column(content), contentParams);
        motion = new PanelMotion(this, theme, this::position);
    }

    /** Supply the category controls here. The close action stays pinned above this list. */
    @NonNull public LinearLayout rail() { return rail; }
    @NonNull public LinearLayout content() { return content; }
    @NonNull public Pane surface() { return surface; }
    public boolean isRight() { return right; }
    public void show() { motion.show(); }
    @Override public void dismiss() { motion.dismiss(0); }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec), h = MeasureSpec.getSize(heightSpec);
        setMeasuredDimension(w, h);
        int available = w - safe.left - safe.right - dp(theme.get(FLYOUT_MARGIN));
        int width = Math.max(1, Math.min(dp(theme.get(FORM_MAX_WIDTH)), available));
        int height = Math.max(1, h - safe.top - Math.max(safe.bottom, keyboard));
        int inner = Math.max(1, width - surface.getPaddingLeft() - surface.getPaddingRight());
        railParams.width = Math.min(dp(theme.get(RAIL_HEIGHT)), inner / 3);
        int reserve = railParams.width + dp(theme.get(FLYOUT_PADDING));
        contentParams.leftMargin = right ? 0 : reserve;
        contentParams.rightMargin = right ? reserve : 0;
        surface.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int width = surface.getMeasuredWidth();
        int left = right ? getWidth() - safe.right - width : safe.left;
        surface.layout(left, safe.top, left + width, safe.top + surface.getMeasuredHeight());
        position(motion.open.value());
    }

    private int travel() { return right ? getWidth() - surface.getLeft() : -surface.getRight(); }
    private void position(float value) { surface.setTranslationX(travel() * (1 - value)); }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if (closing) return true;
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            drag.reset();
            if (event.getX() < surface.getX() || event.getX() >= surface.getX() + surface.getWidth()
                    || event.getY() < surface.getTop() || event.getY() >= surface.getBottom()) {
                return super.dispatchTouchEvent(event);
            }
        }
        int sign = right ? 1 : -1;
        boolean wasDragging = drag.dragging;
        drag.observe(event, sign);
        if (drag.dragging && travel() != 0) {
            if (!wasDragging) origin = motion.open.value();
            if (!drag.cancelled) motion.open.place(Math.max(0, Math.min(1, origin - drag.dx / travel())));
            if (drag.finished) {
                float speed = -drag.velocity / travel();
                if (drag.direction(theme, surface.getWidth()) == sign) motion.dismiss(speed);
                else motion.open.impulse(1, speed);
            }
        }
        boolean handled = super.dispatchTouchEvent(event);
        if (drag.finished) drag.reset();
        return handled;
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) { return drag.dragging; }

    @Override protected void onDetachedFromWindow() {
        drag.reset();
        super.onDetachedFromWindow();
    }

    /** Keep native scroll interception available when a pressable descendant claims DOWN. */
    private static final class Column extends ScrollView {
        Column(LinearLayout body) {
            super(body.getContext());
            setNestedScrollingEnabled(true);
            setVerticalScrollBarEnabled(false);
            addView(body, -1, -2);
        }

        @Override public void requestDisallowInterceptTouchEvent(boolean disallow) {
            if (!disallow || getNestedScrollAxes() != 0) super.requestDisallowInterceptTouchEvent(disallow);
        }
    }
}
