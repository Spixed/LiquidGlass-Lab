package dev.spixed.atelier.lab;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

final class Mark extends Drawable {
    enum Kind { CANVAS, SPRING, PALETTE, PLAY, PAUSE, MOON, SUN, TUNE, CHECK, FLOWER, TEMPO, WAVE, PREV, NEXT,
        ALL, ALBUM, PHOTO, VIDEO }
    private final Kind kind;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int size;
    private final Path line = new Path();

    Mark(Kind kind, int size, int color) {
        this.kind = kind;
        this.size = size;
        pen.setColor(color);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(2);
        pen.setStrokeJoin(Paint.Join.ROUND);
        pen.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override public void draw(Canvas c) {
        int save = c.save();
        c.translate(getBounds().left, getBounds().top);
        c.scale(getBounds().width() / 24f, getBounds().height() / 24f);
        line.rewind();
        switch (kind) {
            case ALL -> {
                c.drawRoundRect(2, 2, 22, 22, 3, 3, pen);
                pen.setStyle(Paint.Style.FILL);
                pen.setTextSize(9);
                pen.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                pen.setTextAlign(Paint.Align.CENTER);
                c.drawText("ALL", 12, 15.3f, pen);
                pen.setStyle(Paint.Style.STROKE);
            }
            case ALBUM -> {
                c.drawLine(5, 4, 19, 4, pen);
                c.drawRoundRect(2, 7, 22, 21, 3, 3, pen);
            }
            case PHOTO -> {
                c.drawRoundRect(2, 3, 22, 21, 3, 3, pen);
                pen.setStyle(Paint.Style.FILL);
                c.drawCircle(8, 9, 1.6f, pen);
                line.moveTo(4, 18);
                line.lineTo(9, 13);
                line.lineTo(11, 15);
                line.lineTo(15, 11);
                line.lineTo(20, 18);
                line.close();
            }
            case VIDEO -> {
                c.drawRoundRect(1, 5, 16, 19, 3, 3, pen);
                line.moveTo(16, 10);
                line.lineTo(23, 7);
                line.lineTo(23, 17);
                line.lineTo(16, 14);
            }
            case PREV, NEXT -> {
                float sign = kind == Kind.PREV ? 1 : -1;
                line.moveTo(12 + 3 * sign, 5);
                line.lineTo(12 - 4 * sign, 12);
                line.lineTo(12 + 3 * sign, 19);
            }
            case CANVAS -> {
                c.drawRoundRect(2, 3, 22, 21, 5, 5, pen);
                line.moveTo(3, 16);
                line.quadTo(9, 10, 12, 14);
                line.quadTo(17, 18, 22, 11);
                c.drawCircle(15, 8, 1.4f, pen);
            }
            case SPRING -> {
                line.moveTo(2, 16);
                line.cubicTo(3, 6, 8, 4, 13, 10);
                line.cubicTo(20, 20, 6, 20, 11, 12);
                line.quadTo(16, 5, 22, 8);
            }
            case PALETTE -> {
                c.drawCircle(12, 7, 5, pen);
                c.drawCircle(7, 16, 5, pen);
                c.drawCircle(17, 16, 5, pen);
            }
            case PAUSE -> {
                pen.setStrokeWidth(3.2f);
                c.drawLine(8, 6, 8, 18, pen);
                c.drawLine(16, 6, 16, 18, pen);
            }
            case PLAY -> {
                pen.setStyle(Paint.Style.FILL_AND_STROKE);
                line.moveTo(7, 5);
                line.lineTo(19, 12);
                line.lineTo(7, 19);
                line.close();
            }
            case MOON -> {
                line.moveTo(9, 3);
                line.cubicTo(-4, 8, 5, 28, 17, 20);
                line.quadTo(20, 18, 21, 15);
                line.cubicTo(13, 18, 6, 11, 9, 3);
            }
            case SUN, FLOWER -> {
                boolean flower = kind == Kind.FLOWER;
                if (!flower) c.drawCircle(12, 12, 5, pen);
                for (int i = 0; i < 10; i++) {
                    c.drawLine(12, 1.5f, 12, flower ? 12 : 3.2f, pen);
                    c.rotate(36, 12, 12);
                }
            }
            case CHECK -> {
                line.moveTo(4, 12);
                line.lineTo(10, 18);
                line.lineTo(21, 6);
            }
            case TUNE -> {
                c.drawLine(3, 7, 12, 7, pen);
                c.drawCircle(16, 7, 3, pen);
                c.drawLine(12, 17, 21, 17, pen);
                c.drawCircle(8, 17, 3, pen);
            }
            case TEMPO -> {
                c.drawArc(2, 4, 22, 24, 152, 236, false, pen);
                c.drawCircle(12, 14, 1.6f, pen);
                c.drawLine(13, 13, 17, 9, pen);
            }
            case WAVE -> {
                for (int i = 0; i < 5; i++) {
                    float half = i == 2 ? 9 : i % 2 == 0 ? 2 : 5;
                    c.drawLine(4 + i * 4, 12 - half, 4 + i * 4, 12 + half, pen);
                }
            }
        }
        c.drawPath(line, pen);
        pen.setStyle(Paint.Style.STROKE);
        c.restoreToCount(save);
    }

    @Override public void setAlpha(int alpha) { pen.setAlpha(alpha); invalidateSelf(); }
    @Override public void setTint(int color) { pen.setColor(color); invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) { pen.setColorFilter(filter); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    @Override public int getIntrinsicWidth() { return size; }
    @Override public int getIntrinsicHeight() { return size; }
}
