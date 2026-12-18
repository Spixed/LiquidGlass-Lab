package dev.spixed.motion;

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
    private int opacity = 255;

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
        colors(color, color, 0);
        if (this instanceof Notice) opacity = Math.round(Color.alpha(color) * .88f);
    }

    void fieldColor(int color) {
        colors(color, color, 0);
        opacity = Math.round(Color.alpha(color) * .78f);
    }

    public final void colors(int normal, int active, int border) {
        resting = normal | Color.BLACK;
        pressed = active | Color.BLACK;
        edge = border;
        opacity = 255;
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

    // The sheet covers the scrim completely with opaque paint.
    final void sourceTint(int color) { }

    final float cornerRadius() { return Math.min(radius, Math.min(getWidth(), getHeight()) * .5f); }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        float r = cornerRadius();
        if (edge != 0) {
            float offset = dp * (theme.get(ComponentTheme.Key.EDGE_WIDTH) + theme.get(ComponentTheme.Key.EDGE_LIFT) * pressure);
            paint.setColor(edge);
            canvas.drawRoundRect(0, offset, w, h + offset, r, r, paint);
        }
        paint.setColor(mix(resting, pressed, pressure));
        paint.setAlpha(opacity);
        canvas.drawRoundRect(0, 0, w, h, r, r, paint);
    }

    static int mix(int from, int to, float amount) {
        int r = Math.round(Color.red(from) + amount * (Color.red(to) - Color.red(from)));
        int g = Math.round(Color.green(from) + amount * (Color.green(to) - Color.green(from)));
        int b = Math.round(Color.blue(from) + amount * (Color.blue(to) - Color.blue(from)));
        return Color.rgb(r, g, b);
    }
}
