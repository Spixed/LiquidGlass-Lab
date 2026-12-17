package dev.spixed.prism;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.util.AttributeSet;
import android.view.View;

/** Live, two-pass blur. Color changes only invalidate the overlay paint. */
abstract class EdgeFade extends View {
    private final RenderNode across = new RenderNode("Prism edge rows");
    private final RenderNode down = new RenderNode("Prism edge columns");
    final Paint wash = new Paint(Paint.DITHER_FLAG);
    private final boolean top;
    private boolean needsFilter = true;
    private float radius;
    private float ramp;

    EdgeFade(Context context, AttributeSet attrs, boolean top, float radius, float ramp) {
        super(context, attrs);
        this.top = top;
        this.radius = radius;
        this.ramp = ramp;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** Fraction of the strip reaching the maximum blur, in (0,1]. */
    public final void ramp(float fraction) {
        if (!(fraction > 0 && fraction <= 1)) throw new IllegalArgumentException("Expected (0,1]");
        if (ramp == fraction) return;
        ramp = fraction;
        needsFilter = true;
        invalidate();
    }

    /** Maximum blur in dp. Zero retains just the color ramp. */
    public void radius(float dp) {
        if (!(dp >= 0 && dp <= 48)) throw new IllegalArgumentException("Expected 0 to 48 dp");
        if (radius == dp) return;
        radius = dp;
        needsFilter = true;
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        needsFilter = true;
        updateWash();
    }

    abstract void updateWash();

    private void configure(int w, int h) {
        RuntimeShader filter = Programs.create(getResources(), R.raw.prism_focus);
        across.setPosition(0, 0, w, h);
        down.setPosition(0, 0, w, h);
        filter.setFloatUniform("crop", .5f, .5f, w - .5f, h - .5f);
        filter.setFloatUniform("interval", top ? h : 0, top ? 0 : h);
        filter.setFloatUniform("ramp", ramp, .15f);
        filter.setFloatUniform("fog", 0, 0, 0, 0);
        float reach = Math.min(30, radius * getResources().getDisplayMetrics().density / 2);
        filter.setFloatUniform("axis", reach, 0);
        across.setRenderEffect(RenderEffect.createRuntimeShaderEffect(filter, "plane"));
        filter.setFloatUniform("axis", 0, reach);
        down.setRenderEffect(RenderEffect.createRuntimeShaderEffect(filter, "plane"));
        needsFilter = false;
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        if (changed) across.discardDisplayList();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (getWidth() == 0 || getHeight() == 0) return;
        if (radius > 0 && canvas.isHardwareAccelerated() && getParent() instanceof Stage stage
                && stage.getChildAt(0) != this && stage.plate.hasDisplayList()) {
            int w = (getWidth() + 1) / 2;
            int h = (getHeight() + 1) / 2;
            if (needsFilter) configure(w, h);
            // The sampled plate stays live. Reuse its transform during a color transition.
            if (!across.hasDisplayList()) {
                Canvas rows = across.beginRecording();
                rows.scale((float) w / getWidth(), (float) h / getHeight());
                rows.translate(-getLeft(), -getTop());
                rows.drawRenderNode(stage.plate);
                across.endRecording();
            }
            if (!down.hasDisplayList()) {
                down.beginRecording().drawRenderNode(across);
                down.endRecording();
            }
            int state = canvas.save();
            canvas.scale((float) getWidth() / w, (float) getHeight() / h);
            canvas.drawRenderNode(down);
            canvas.restoreToCount(state);
        }
        canvas.drawRect(0, 0, getWidth(), getHeight(), wash);
    }

    @Override protected void onDetachedFromWindow() {
        across.discardDisplayList();
        down.discardDisplayList();
        super.onDetachedFromWindow();
    }
}
