package dev.spixed.atelier;

import static dev.spixed.atelier.ComponentTheme.Key.*;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.widget.FrameLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.util.function.IntConsumer;

/** Full-window modal host. The three stops adapt to the viewport. Add content to surface(). */
public final class Dock extends FrameLayout {
    public enum Stop { CLOSED, LOW, MIDDLE, HIGH }

    private final View bar;
    private final GradientDrawable pill = new GradientDrawable();
    private ComponentTheme theme;
    private final Pane surface;
    private final View shade;
    private final FrameLayout grip;
    private final Spring height;
    private final float density;
    private final float[] stops = new float[Stop.values().length];
    private Stop destination = Stop.CLOSED;
    private Runnable onClosed;
    private IntConsumer slide;
    private int inset;
    private int maxWidth = Integer.MAX_VALUE;
    private int formHeightSpec;
    private int keyboardOffset;
    private Runnable dismissForm;
    private int shadeColor = 0x52051d23;
    private boolean visible;
    private float startY, startHeight;
    private VelocityTracker velocity;

    /** Cap the width of both the sheet and the handle, leaving the scrim full-screen. */
    public void maxWidth(float dp) {
        if (!(dp > 0) || !Float.isFinite(dp)) throw new IllegalArgumentException("Expected a positive finite width");
        int pixels = Math.max(1, dp(dp));
        if (maxWidth == pixels) return;
        maxWidth = pixels;
        requestLayout();
    }

    void asForm(Runnable dismiss) {
        dismissForm = dismiss;
        grip.setVisibility(GONE);
    }

    void keyboardOffset(int pixels) {
        keyboardOffset = pixels;
        if (visible) position(Math.max(0, Math.min(stops[3], height.value())));
    }

    void configureForm(int width, int limit, int bottomInset, boolean fitContent) {
        int spec = MeasureSpec.makeMeasureSpec(limit, fitContent ? MeasureSpec.AT_MOST : MeasureSpec.EXACTLY);
        if (maxWidth == width && formHeightSpec == spec && inset == bottomInset) return;
        maxWidth = width;
        formHeightSpec = spec;
        inset = bottomInset;
        surface.setPadding(0, px(TOP_PADDING), 0, inset);
        // The window specs may stay identical when only the panel's limit changes.
        forceLayout();
    }

    public Dock(@NonNull Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        height = new Spring(this, MotionTheme.Role.EXPAND, this::render);
        height.resolution(.25);
        setVisibility(GONE);
        shade = new View(context);
        shade.setBackgroundColor(shadeColor);
        shade.setOnClickListener(v -> {
            if (dismissForm == null) close();
            else dismissForm.run();
        });
        shade.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(shade, new LayoutParams(-1, -1));
        surface = new Pane(context);
        surface.setClickable(true);
        addView(surface, new LayoutParams(-1, -1, Gravity.CENTER_HORIZONTAL));
        grip = new FrameLayout(context) {
            @Override public boolean onTouchEvent(MotionEvent event) {
                boolean handled = drag(event);
                if (handled && event.getActionMasked() == MotionEvent.ACTION_UP) performClick();
                return handled;
            }
            @Override public boolean performClick() { return super.performClick(); }
        };
        bar = new View(context);
        bar.setBackground(pill);
        grip.addView(bar, new LayoutParams(1, 1, Gravity.CENTER));
        grip.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(grip, new LayoutParams(-1, 1, Gravity.CENTER_HORIZONTAL));
        applyTheme(ComponentTheme.defaults());
    }

    private int dp(float value) { return Math.round(value * density); }
    private int px(ComponentTheme.Key key) { return dp(theme.get(key)); }

    /** Configure the expansion and collapse springs of this host. */
    public void setMotionTheme(@NonNull MotionTheme value) { height.theme(value); }

    /** Remeasure all three stops and retarget the current one, including an open sheet. */
    public void applyTheme(@NonNull ComponentTheme value) {
        theme = java.util.Objects.requireNonNull(value);
        setMotionTheme(theme.motion());
        surface.applyTheme(value);
        surface.corners(theme.get(DOCK_CORNER));
        surface.setPadding(0, px(TOP_PADDING), 0, inset);
        grip.getLayoutParams().height = px(GRIP_HEIGHT);
        bar.getLayoutParams().width = px(GRIP_WIDTH);
        bar.getLayoutParams().height = px(BAR_HEIGHT);
        bar.setTranslationY(-px(GRIP_OFFSET));
        pill.setColor(theme.color(ComponentTheme.Color.GRIP));
        pill.setCornerRadius(px(BAR_HEIGHT) * .5f);
        bar.requestLayout();
        requestLayout();
    }

    @NonNull public Pane surface() { return surface; }
    public void scrim(int color) {
        shadeColor = color;
        shade.setBackgroundColor(color);
        updateShade();
    }
    public void onSlide(@Nullable IntConsumer pixelsToFullHeight) { slide = pixelsToFullHeight; }
    public void onClosed(@Nullable Runnable callback) { onClosed = callback; }
    public boolean isOpen() { return visible; }
    @NonNull public Stop destination() { return destination; }
    public void close() { show(Stop.CLOSED); }

    public void bottomInset(int pixels) {
        if (inset == pixels) return;
        inset = Math.max(0, pixels);
        surface.setPadding(0, px(TOP_PADDING), 0, inset);
        requestLayout();
    }

    public void show(@NonNull Stop stop) {
        java.util.Objects.requireNonNull(stop);
        if (!visible && stop == Stop.CLOSED) return;
        destination = stop;
        if (!visible) {
            visible = true;
            setVisibility(VISIBLE);
        }
        if (getHeight() > 0) settle();
        else if (stop == Stop.CLOSED) height.place(0);
    }

    private void settle() {
        float goal = stops[destination.ordinal()];
        height.tune(goal > height.value() ? MotionTheme.Role.EXPAND : MotionTheme.Role.COLLAPSE);
        if (height.value() == goal && !height.moving()) render(goal);
        else height.seek(goal);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int viewport = MeasureSpec.getSize(heightSpec);
        int width = Math.min(MeasureSpec.getSize(widthSpec), maxWidth);
        int high;
        if (dismissForm != null) {
            // The scrolling body gets the height left after the title and surface insets.
            shade.measure(widthSpec, heightSpec);
            surface.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), formHeightSpec);
            high = surface.getMeasuredHeight();
            setMeasuredDimension(MeasureSpec.getSize(widthSpec), viewport);
        } else {
            int available = Math.max(px(MIN_HEIGHT), viewport - inset - px(TOP_GAP));
            high = Math.min(viewport, Math.min(px(HIGH) + inset, available));
            surface.getLayoutParams().width = width;
            grip.getLayoutParams().width = width;
            surface.getLayoutParams().height = high;
            super.onMeasure(widthSpec, heightSpec);
        }
        stops[1] = Math.min(px(LOW), high);
        stops[2] = Math.min(px(MIDDLE), high);
        stops[3] = high;
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (visible && velocity == null) {
            render(height.value());
            settle();
        }
    }

    private void updateShade() {
        if (dismissForm != null) {
            // Fade the screen scrim separately. The form samples its resting backdrop once.
            surface.sourceTint(shadeColor);
            return;
        }
        int alpha = Math.round(shade.getAlpha() * android.graphics.Color.alpha(shadeColor));
        surface.sourceTint((shadeColor & 0xffffff) | (alpha << 24));
    }

    private void position(float open) {
        surface.setTranslationY(getHeight() - keyboardOffset - open);
        if (dismissForm == null) grip.setTranslationY(surface.getTranslationY());
    }

    private void render(float pixels) {
        float open = Math.max(0, Math.min(stops[3], pixels));
        shade.setAlpha(Math.min(1, open * theme.get(SHADE_GAIN) / Math.max(1, stops[3])));
        updateShade();
        position(open);
        if (slide != null) slide.accept(Math.max(0, Math.round(stops[3] - open)));
        if (visible && !height.moving() && destination == Stop.CLOSED && pixels == 0) {
            visible = false;
            setVisibility(GONE);
            if (onClosed != null) onClosed.run();
        }
    }

    private boolean drag(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (velocity != null) velocity.recycle();
            velocity = VelocityTracker.obtain();
            startY = event.getRawY();
            startHeight = height.value();
            height.place(startHeight);
        }
        if (velocity == null) return false;
        MotionEvent screen = MotionEvent.obtain(event);
        screen.offsetLocation(0, event.getRawY() - event.getY());
        velocity.addMovement(screen);
        screen.recycle();
        if (action == MotionEvent.ACTION_MOVE) {
            float amount = startHeight + startY - event.getRawY();
            height.place(Math.max(stops[1], Math.min(amount, stops[3])));
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (action == MotionEvent.ACTION_UP) {
                velocity.computeCurrentVelocity(1000, px(VELOCITY));
                float projected = height.value() - velocity.getYVelocity() * theme.get(PROJECTION);
                int nearest = 1;
                for (int i = 2; i < stops.length; i++) {
                    if (Math.abs(stops[i] - projected) < Math.abs(stops[nearest] - projected)) nearest = i;
                }
                destination = Stop.values()[nearest];
            }
            velocity.recycle();
            velocity = null;
            settle();
        }
        return true;
    }

    @Override protected void onDetachedFromWindow() {
        if (velocity != null) velocity.recycle();
        velocity = null;
        super.onDetachedFromWindow();
    }
}
