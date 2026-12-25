package dev.spixed.atelier.lab;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** A moving print made only of solid shapes. Coordinates use a 360 by 230 artboard. */
final class Poster extends View {
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Path cut = new Path();
    private Ink ink;
    private Ink adjacent;
    private float fraction;
    private int scene;
    private boolean running;
    private float rate, strength;
    private long previous;
    private double phase;

    Poster(Context context) {
        super(context);
        brush.setStrokeJoin(Paint.Join.ROUND);
        brush.setStrokeCap(Paint.Cap.ROUND);
    }

    void set(Ink colors, int subject, int tempo, int amplitude, boolean play) {
        ink = colors;
        adjacent = null;
        scene = subject;
        rate = tempo * .027f;
        strength = .25f + amplitude * .28f;
        running = play && tempo > 0;
        if (!running) previous = 0;
        invalidate();
    }

    void split(Ink left, Ink right, float amount) {
        ink = left;
        adjacent = right;
        fraction = amount;
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        float radius = 22 * getResources().getDisplayMetrics().density;
        cut.rewind();
        cut.addRoundRect(0, 0, w, h, radius, radius, Path.Direction.CW);
    }

    @Override protected void onDraw(Canvas canvas) {
        if (ink == null) return;
        if (running && android.animation.ValueAnimator.areAnimatorsEnabled()) {
            long now = getDrawingTime();
            if (previous != 0) phase += Math.min(60, now - previous) * rate / 1000;
            previous = now;
            postInvalidateOnAnimation();
        }
        int save = canvas.save();
        canvas.clipPath(cut);
        if (adjacent == null || fraction <= 0) {
            drawScene(canvas, ink);
        } else {
            int boundary = Math.round(getWidth() * (1 - fraction));
            int clip = canvas.save();
            canvas.clipRect(0, 0, boundary, getHeight());
            drawScene(canvas, ink);
            canvas.restoreToCount(clip);
            canvas.clipRect(boundary, 0, getWidth(), getHeight());
            drawScene(canvas, adjacent);
        }
        canvas.restoreToCount(save);
    }

    private void drawScene(Canvas canvas, Ink ink) {
        float sx = getWidth() / 360f;
        float sy = getHeight() / 230f;
        canvas.scale(sx, sy);
        canvas.drawColor(ink.paper());
        if (scene == 2) orbits(canvas, sy / sx, ink);
        else horizon(canvas, sy / sx, ink);
    }

    private void horizon(Canvas c, float ratio, Ink ink) {
        float sway = strength * (float) Math.sin(phase);
        float sunX = scene == 0 ? 242 : 122;
        float sunY = 79 - sway * 13;
        brush.setColor(ink.sun());
        c.drawOval(sunX - 56 * ratio, sunY - 56, sunX + 56 * ratio, sunY + 56, brush);
        brush.setStyle(Paint.Style.STROKE);
        brush.setStrokeWidth(.8f);
        c.drawOval(sunX - 62 * ratio, sunY - 62, sunX + 62 * ratio, sunY + 62, brush);
        brush.setColor(ink.deep());
        brush.setStrokeWidth(1.7f);
        for (int i = 0; i < 3; i++) {
            float x = (scene == 0 ? 66 : 224) + 22 * i - sway * 8;
            float y = (i == 1 ? 41 : 56) + i * 4;
            path.rewind();
            path.moveTo(x - 7, y);
            path.quadTo(x - 2, y, x, y + 4);
            path.quadTo(x + 2, y - 1, x + 7, y - 2);
            c.drawPath(path, brush);
        }
        brush.setStyle(Paint.Style.FILL);
        for (int layer = 0; layer < 3; layer++) {
            float offset = (float) Math.sin(phase + layer * 1.65) * 23 * strength;
            float y = 92 + layer * 34;
            path.rewind();
            if (scene == 0) {
                // Every join shares a horizontal tangent. The extrema move, the joins stay smooth.
                float crest = 74 - 24 * layer + offset;
                float trough = 202 + offset * .65f;
                float rise = 341 + offset - layer * 7;
                float wave = 22 + 7 * strength * (float) Math.cos(phase + layer);
                path.moveTo(crest - 146, y + wave);
                path.cubicTo(crest - 72, y + wave, crest - 60, y - wave, crest, y - wave);
                path.cubicTo(crest + 52, y - wave, trough - 55, y + wave, trough, y + wave);
                path.cubicTo(trough + 68, y + wave, rise - 52, y - wave - 8, rise, y - wave - 8);
                path.cubicTo(rise + 60, y - wave - 8, rise + 80, y + wave, 480, y + wave);
            } else {
                path.moveTo(-200, y + 18);
                for (int ridge = -1; ridge <= 3; ridge++) {
                    float peak = ridge * 145 + offset + layer * 48;
                    path.lineTo(peak, y - 44 + Math.floorMod(layer + ridge, 3) * 16);
                    path.lineTo(peak + 68, y + 18);
                }
            }
            path.lineTo(610, 245);
            path.lineTo(-202, 245);
            path.close();
            brush.setColor(switch (layer) {
                case 0 -> ink.bright();
                case 1 -> ink.mid();
                default -> ink.deep();
            });
            c.drawPath(path, brush);
            if (scene == 0) {
                brush.setColor(ink.paper());
                brush.setStyle(Paint.Style.STROKE);
                brush.setStrokeWidth(.7f);
                int save = c.save();
                for (int j = 0; j < 4; j++) {
                    c.translate(0, 4.5f);
                    c.drawPath(path, brush);
                }
                c.restoreToCount(save);
                brush.setStyle(Paint.Style.FILL);
            } else {
                brush.setColor(layer == 0 ? ink.sun() : layer == 1 ? ink.bright() : ink.mid());
                for (int ridge = -1; ridge <= 3; ridge++) {
                    float peak = ridge * 145 + offset + layer * 48;
                    float top = y - 44 + Math.floorMod(layer + ridge, 3) * 16;
                    path.rewind();
                    path.moveTo(peak, top);
                    path.lineTo(peak + 68, y + 18);
                    path.lineTo(peak + 32, y + 10);
                    path.lineTo(peak + 28, y + 14);
                    path.close();
                    c.drawPath(path, brush);
                }
            }
        }
    }

    private void orbits(Canvas c, float ratio, Ink ink) {
        c.drawColor(ink.deep());
        brush.setColor(ink.paper());
        for (int i = 0; i < 53; i++) {
            c.drawCircle((i * 193) % 361, (i * i * 7 + 11) % 229, i % 6 == 0 ? 1.2f : .65f, brush);
        }
        c.translate(168, 110);
        c.scale(ratio, 1);
        c.rotate(-22);
        rings(c, false, ink);
        brush.setColor(ink.bright());
        c.drawCircle(0, 0, 62, brush);
        brush.setColor(ink.mid());
        c.drawArc(-62, -62, 62, 62, -72, 180, false, brush);
        rings(c, true, ink);
    }

    private void rings(Canvas c, boolean front, Ink ink) {
        for (int i = 0; i < 8; i++) {
            float a = 86 + 16 * i;
            float b = 16 + i * (3.4f + strength * 2);
            brush.setColor(i % 3 == 0 ? ink.sun() : ink.paper());
            brush.setStyle(Paint.Style.STROKE);
            brush.setStrokeWidth(.8f);
            c.drawArc(-a, -b, a, b, front ? 0 : 180, 180, false, brush);
            brush.setStyle(Paint.Style.FILL);
            double angle = phase * 21 / a + i * 2.4;
            float y = (float) Math.sin(angle) * b;
            if ((y >= 0) == front) c.drawCircle((float) Math.cos(angle) * a, y, i % 3 == 0 ? 6 : 3, brush);
        }
    }
}
