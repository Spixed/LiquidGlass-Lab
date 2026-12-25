package dev.spixed.atelier;

import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;

/** A narrowing, symmetric neck between the thumb and nearby stops. */
final class DropPainter {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path neck = new Path();
    private final Path stop = new Path();
    private final Matrix sweep = new Matrix();
    private LinearGradient pigment;
    private int active, idle;

    void draw(Resources resources, Canvas canvas, float origin, float y, float gap, int count,
              float x, float r, float stretch, float stopScale, int foreground, int muted) {
        if (r <= 0) return;
        if (pigment == null || active != foreground || idle != muted) {
            active = foreground;
            idle = muted;
            pigment = new LinearGradient(0, 0, 1, 0, active, idle, Shader.TileMode.CLAMP);
        }
        int saved = canvas.save();
        canvas.translate(x, y);
        float reach = Math.min(1.82f, .46f * gap / r);
        for (int i = 0; i < count; i++) {
            float dx = origin + gap * i - x;
            float distance = Math.abs(dx) / r;
            if (distance >= reach || distance <= 1) {
                paint.setColor(distance <= 1 ? active : idle);
                canvas.drawCircle(dx, 0, r * stopScale, paint);
                continue;
            }
            int side = canvas.save();
            canvas.scale(Math.copySign(r, dx), r);
            connect(canvas, distance, reach, stopScale);
            canvas.restoreToCount(side);
        }
        paint.setColor(foreground);
        float width = r * (1 + stretch);
        canvas.drawOval(-width, -r, width, r, paint);
        canvas.restoreToCount(saved);
    }

    // Work in thumb radii, always facing right. Move a feathered band through the
    // small circle so its far side keeps the resting color until the thumb arrives.
    private void connect(Canvas canvas, float distance, float reach, float stopScale) {
        float progress = (reach - distance) / (reach - 1);
        float feather = .42f;
        float start = distance - stopScale - feather + progress * (2 * stopScale + feather);
        sweep.setScale(feather, 1);
        sweep.postTranslate(start, 0);
        pigment.setLocalMatrix(sweep);
        paint.setShader(pigment);

        float link = Math.min(1, (reach - distance) / stopScale);
        link *= link * (3 - 2 * link);
        float waist = link * stopScale * .64f;
        float join = stopScale * .95f;
        float span = distance * .56f;
        neck.rewind();
        neck.moveTo(0, -.9f);
        neck.cubicTo(span * .7f, -.9f, span * .55f, -waist, span, -waist);
        neck.cubicTo(distance * .86f, -waist, distance * .78f, -join, distance, -join);
        neck.lineTo(distance, join);
        neck.cubicTo(distance * .78f, join, distance * .86f, waist, span, waist);
        neck.cubicTo(span * .55f, waist, span * .7f, .9f, 0, .9f);
        neck.close();
        paint.setAlpha(Math.round(255 * Math.min(1, 3 * link)));
        if ((idle >>> 24) < 255 || (active >>> 24) < 255) {
            // Keep the bridge from darkening a translucent stop where the paths overlap.
            stop.rewind();
            stop.addCircle(distance, 0, stopScale, Path.Direction.CW);
            neck.op(stop, Path.Op.DIFFERENCE);
        }
        canvas.drawPath(neck, paint);
        paint.setAlpha(255);
        canvas.drawCircle(distance, 0, stopScale, paint);
        paint.setShader(null);
    }
}
