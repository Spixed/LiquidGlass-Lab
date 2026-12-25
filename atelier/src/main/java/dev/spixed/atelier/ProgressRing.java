package dev.spixed.atelier;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** A determinate indicator for inline use. Drawable levels span 0 to 10,000. */
public final class ProgressRing extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int size;

    public ProgressRing(int pixels, int color) {
        if (pixels < 1) throw new IllegalArgumentException("Expected a positive diameter");
        size = pixels;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(color);
    }

    @Override public int getIntrinsicWidth() { return size; }
    @Override public int getIntrinsicHeight() { return size; }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
    @Override public int getAlpha() { return paint.getAlpha(); }
    @Override public void setColorFilter(@Nullable ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }

    @Override protected boolean onLevelChange(int level) {
        invalidateSelf();
        return true;
    }

    @Override public void draw(@NonNull Canvas canvas) {
        Rect area = getBounds();
        float side = Math.min(area.width(), area.height());
        float radius = .44f * side;
        float x = area.exactCenterX(), y = area.exactCenterY();
        int alpha = paint.getAlpha();
        paint.setStrokeWidth(side * .12f);
        paint.setAlpha(alpha / 5);
        canvas.drawCircle(x, y, radius, paint);
        paint.setAlpha(alpha);
        float sweep = 360f * Math.max(0, Math.min(getLevel(), 10000)) / 10000;
        canvas.drawArc(x - radius, y - radius, x + radius, y + radius, -90, sweep, false, paint);
    }
}
