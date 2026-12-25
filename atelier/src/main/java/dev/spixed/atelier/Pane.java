package dev.spixed.atelier;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.widget.FrameLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Rounded surface. Pressing changes the pigment and raises the paper edge. */
public class Pane extends FrameLayout {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private float radius = Float.MAX_VALUE;
    private int resting, pressed, edge;
    private float pressure;
    private float strokeWidth = -1;
    private int strokeColor;

    private ComponentTheme theme = ComponentTheme.defaults();

    /** Apply instance geometry and motion. Explicit colors and material remain caller-controlled. */
    public void applyTheme(@NonNull ComponentTheme value) {
        theme = java.util.Objects.requireNonNull(value);
        invalidate();
    }

    @NonNull public final ComponentTheme componentTheme() { return theme; }

    public Pane(@NonNull Context context) { this(context, null); }

    public Pane(@NonNull Context context, @Nullable AttributeSet attributes) {
        super(context, attributes);
        dp = getResources().getDisplayMetrics().density;
        setClipChildren(false);
        setClipToPadding(false);
        setWillNotDraw(false);
        if (getResources().getConfiguration().isNightModeActive()) colors(0xff35363c, 0xff52535b, 0xff222328);
        else colors(0xfffffefa, 0xffffe6d2, 0xffddd7ce);
    }

    void overlayColor(int color) {
        if (this instanceof Notice) color = opacity(color, .88f);
        colors(color, color, 0);
    }

    void fieldColor(int color) {
        color = opacity(color, .78f);
        colors(color, color, 0);
    }

    private static int opacity(int color, float factor) {
        return (color & 0xffffff) | (Math.round(Color.alpha(color) * factor) << 24);
    }

    /** ARGB fills and edge. Translucent surfaces use an inset outline to keep the center clear. */
    public final void colors(int normal, int active, int border) {
        resting = normal;
        pressed = active;
        edge = border;
        invalidate();
    }

    /** Replace the raised edge with an inset ARGB stroke. Zero width hides it. */
    public final void stroke(int color, float widthDp) {
        if (!Float.isFinite(widthDp) || widthDp < 0) throw new IllegalArgumentException("Invalid stroke width");
        strokeColor = color;
        strokeWidth = widthDp * dp;
        invalidate();
    }

    public final void corners(float dp) {
        if (!(dp >= 0)) throw new IllegalArgumentException("Expected non-negative radius");
        radius = dp * this.dp;
        invalidate();
    }

    final void feedback(float x, float y, float force) {
        pressure = Math.max(0, Math.min(1, force));
        invalidate();
    }

    final void sourceTint(int color) { }

    final float cornerRadius() { return Math.min(radius, Math.min(getWidth(), getHeight()) * .5f); }

    // Weight RGB by coverage so a transparent endpoint cannot darken a colored press.
    private int fill() {
        if (pressure == 0 || resting == pressed) return resting;
        if (pressure == 1) return pressed;
        float active = Color.alpha(pressed) * pressure;
        float alpha = Color.alpha(resting) * (1 - pressure) + active;
        if (alpha == 0) return Color.TRANSPARENT;
        int rgb = ComponentTheme.mix(resting, pressed, active / alpha);
        return (rgb & 0xffffff) | (Math.round(alpha) << 24);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        float r = cornerRadius();
        boolean capsule = this instanceof ChoiceRail rail && rail.isCapsule();
        boolean outline = strokeWidth >= 0 || capsule || Color.alpha(resting) < 255 || Color.alpha(pressed) < 255;
        float width = dp * theme.get(ComponentTheme.Key.EDGE_WIDTH);
        paint.setStyle(Paint.Style.FILL);
        if (!outline && Color.alpha(edge) != 0) {
            float offset = width + dp * theme.get(ComponentTheme.Key.EDGE_LIFT) * pressure;
            paint.setColor(edge);
            canvas.drawRoundRect(0, offset, w, h + offset, r, r, paint);
        }
        paint.setColor(fill());
        canvas.drawRoundRect(0, 0, w, h, r, r, paint);
        if (!outline) return;
        int color = edge;
        if (strokeWidth >= 0) {
            width = strokeWidth;
            color = strokeColor;
        } else if (capsule) {
            width = dp;
            if (Color.alpha(edge) == 0) color = Color.luminance(resting) > .18f ? 0x30152538 : 0x3dffffff;
        }
        width = Math.min(width, Math.min(w, h));
        if (width <= 0 || Color.alpha(color) == 0) return;
        float half = width * .5f;
        float corner = Math.max(0, r - half);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setColor(color);
        canvas.drawRoundRect(half, half, w - half, h - half, corner, corner, paint);
    }
}
