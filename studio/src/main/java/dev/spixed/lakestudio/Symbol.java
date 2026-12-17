package dev.spixed.lakestudio;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

final class Symbol extends Drawable {
    enum Shape { PLAY, PAUSE, HEART, IMAGE, COMPASS, WAVE, SLIDERS, CLOSE }

    private final Shape shape;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int size;

    Symbol(Shape shape, int pixels, int color) {
        this.shape = shape;
        size = pixels;
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setStrokeJoin(Paint.Join.ROUND);
        pen.setStrokeWidth(1.85f);
        pen.setColor(color);
    }

    @Override public void draw(Canvas canvas) {
        Rect box = getBounds();
        int edge = Math.min(box.width(), box.height());
        if (edge <= 0) return;
        float ratio = edge / 24f;
        int save = canvas.save();
        canvas.translate(box.exactCenterX() - edge * .5f, box.exactCenterY() - edge * .5f);
        canvas.scale(ratio, ratio);
        Path line = new Path();
        switch (shape) {
            case PLAY -> {
                line.moveTo(7, 4);
                line.lineTo(20, 12);
                line.lineTo(7, 20);
                line.close();
                pen.setStyle(Paint.Style.FILL_AND_STROKE);
            }
            case PAUSE -> {
                pen.setStrokeWidth(2);
                canvas.drawLine(8, 5, 8, 19, pen);
                canvas.drawLine(16, 5, 16, 19, pen);
            }
            case HEART -> {
                line.moveTo(12, 20.5f);
                line.cubicTo(-7, 9, 8, -1, 12, 7);
                line.cubicTo(16, -1, 31, 9, 12, 20.5f);
            }
            case IMAGE -> {
                canvas.drawRoundRect(2, 2, 22, 22, 6, 6, pen);
                line.moveTo(4, 16);
                line.lineTo(9, 10);
                line.lineTo(14, 15);
                line.lineTo(17, 12);
                line.lineTo(20, 16);
                canvas.drawCircle(15, 7, 1.4f, pen);
            }
            case COMPASS -> {
                canvas.drawRoundRect(2.5f, 2.5f, 21.5f, 21.5f, 6, 6, pen);
                line.moveTo(8, 16);
                line.lineTo(10.5f, 10.5f);
                line.lineTo(16, 8);
                line.lineTo(13.5f, 13.5f);
                line.close();
            }
            case WAVE -> {
                line.moveTo(1, 14);
                line.cubicTo(5, 1, 8, 17, 13, 17);
                line.cubicTo(17, 17, 18, 2, 23, 8);
                canvas.drawCircle(11.6f, 12.6f, 3, pen);
            }
            case SLIDERS -> {
                for (int i = 0; i < 2; i++) {
                    int x = 8 + i * 8;
                    int y = 7 + i * 10;
                    canvas.drawLine(3, y, x - 3, y, pen);
                    canvas.drawCircle(x, y, 3, pen);
                    canvas.drawLine(x + 3, y, 21, y, pen);
                }
            }
            case CLOSE -> {
                canvas.drawLine(5, 5, 19, 19, pen);
                canvas.drawLine(5, 19, 19, 5, pen);
            }
        }
        canvas.drawPath(line, pen);
        canvas.restoreToCount(save);
    }

    @Override public int getIntrinsicWidth() { return size; }
    @Override public int getIntrinsicHeight() { return size; }
    @Override public void setTint(int color) { pen.setColor(color); invalidateSelf(); }
    @Override public void setAlpha(int alpha) { pen.setAlpha(alpha); invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) { pen.setColorFilter(filter); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
