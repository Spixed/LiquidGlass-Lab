package dev.spixed.prism;

import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RuntimeShader;

final class DropPainter {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private RuntimeShader shader;

    void draw(Resources resources, Canvas canvas, float origin, float y, float gap, int count,
              float x, float r, float stretch, float stopScale, int foreground, int muted) {
        if (r <= 0) return;
        if (canvas.isHardwareAccelerated()) {
            if (shader == null) shader = Programs.create(resources, R.raw.prism_drops);
            shader.setFloatUniform("rail", origin, y, gap, count - 1);
            shader.setFloatUniform("mover", x, r, 1 + stretch);
            shader.setFloatUniform("stopScale", stopScale);
            Programs.rgba(shader, "pigment", foreground);
            Programs.rgba(shader, "resting", muted);
            paint.setShader(shader);
            canvas.drawRect(0, 0, origin * 2 + gap * (count - 1), y * 2, paint);
        } else {
            paint.setShader(null);
            paint.setColor(muted);
            for (int i = 0; i < count; i++) canvas.drawCircle(origin + i * gap, y, r * stopScale, paint);
            paint.setColor(foreground);
            float width = r * (1 + stretch);
            canvas.drawOval(x - width, y - r, x + width, y + r, paint);
        }
    }

}
