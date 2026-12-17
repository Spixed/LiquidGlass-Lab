package dev.spixed.lakestudio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/** The background and all glass surfaces share this single graded scene. */
final class Landscape extends View {
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint veil = new Paint();
    private final RectF frame = new RectF();
    private final float dp;
    private Bitmap panorama;
    private boolean night, playing;
    private long last;
    private double phase;
    private int mode, page;

    Landscape(Context context) {
        super(context);
        dp = getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void scene(Bitmap art, boolean dark, int pattern, int screen) {
        if (panorama == art && night == dark && mode == pattern && page == screen) return;
        panorama = art;
        mode = pattern;
        page = screen;
        night = dark;
        updateVeil();
        invalidate();
    }

    void run(boolean enabled) {
        playing = enabled;
        last = 0;
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) { updateVeil(); }

    private void updateVeil() {
        if (getHeight() == 0) return;
        int[] colors;
        float[] stops;
        if (page == 0) {
            stops = new float[]{0, .24f, .40f, .82f, 1};
            colors = night ? new int[]{212, 166, 62, 58, 140} : new int[]{174, 96, 0, 0, 70};
        } else {
            stops = new float[]{0, .29f, .48f, .73f, 1};
            colors = night ? new int[]{214, 160, 130, 132, 158} : new int[]{180, 96, 144, 118, 82};
        }
        for (int i = 0; i < colors.length; i++) colors[i] = (colors[i] << 24) | (night ? 0x08191f : 0xedf1ec);
        veil.setShader(new LinearGradient(0, 0, 0, getHeight(), colors, stops, Shader.TileMode.CLAMP));
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        // A reduced software color probe can visit the same scene twice per frame.
        if (playing && canvas.isHardwareAccelerated()) {
            long now = getDrawingTime();
            if (last != 0) phase = (phase + (now - last) / 32000.0) % 1.0;
            last = now;
            postInvalidateOnAnimation();
        }
        int paper = night ? 0xff08191f : 0xffedf1ec;
        if (mode == 2) paper = night ? 0xff10252f : 0xffe2f0ec;
        canvas.drawColor(paper);
        if (mode != 0) {
            texture(canvas, w, h);
        } else if (panorama != null) {
            float scale = Math.max((float) w / panorama.getWidth(), (float) h / panorama.getHeight()) * 1.04f;
            float dw = panorama.getWidth() * scale;
            float dh = panorama.getHeight() * scale;
            float left = (w - dw) * .5f + (float) Math.sin(phase * Math.PI * 2) * w * .012f;
            float top = (h - dh) * .5f;
            frame.set(left, top, left + dw, top + dh);
            brush.setColor(0xffffffff);
            canvas.drawBitmap(panorama, null, frame, brush);
            canvas.drawRect(0, 0, w, h, veil);
        }
    }

    private void texture(Canvas canvas, int w, int h) {
        brush.setColor(night ? 0x527eb4b8 : 0x5250776d);
        float step = dp * 28;
        canvas.translate(0, (float) phase * step);
        if (mode == 1) {
            brush.setStrokeWidth(dp);
            for (float x = (float) phase * step; x < w; x += step) canvas.drawLine(x, -step, x, h, brush);
            for (float y = -step; y < h; y += step) canvas.drawLine(0, y, w, y, brush);
        } else {
            brush.setStrokeWidth(step * .35f);
            for (float y = -step; y <= h + w * .5f + step; y += step) {
                canvas.drawLine(0, y, w, y - w * .5f, brush);
            }
        }
    }
}
