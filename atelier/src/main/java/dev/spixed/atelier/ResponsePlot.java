package dev.spixed.atelier;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import dev.spixed.motion.MotionSpec;

/** Unit step from rest. Keeping both axes fixed makes the five presets comparable. */
final class ResponsePlot extends View {
    private static final int DURATION = 600;
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path curve = new Path();
    private final ValueAnimator playhead = ValueAnimator.ofFloat(0, 1);
    private final float dp;
    private int stroke, text, grid;
    private MotionSpec spec;

    ResponsePlot(Context context) {
        super(context);
        dp = getResources().getDisplayMetrics().density;
        brush.setStrokeCap(Paint.Cap.ROUND);
        brush.setTextSize(12 * dp);
        playhead.setDuration(DURATION);
        playhead.setInterpolator(null);
        playhead.addUpdateListener(frame -> invalidate());
    }

    void bind(MotionSpec spec, int stroke, int text, int grid) {
        if (!spec.equals(this.spec)) stop();
        this.spec = spec;
        this.stroke = stroke;
        this.text = text;
        this.grid = grid;
        invalidate();
    }

    void replay() { playhead.start(); }
    void stop() { playhead.cancel(); invalidate(); }

    @Override protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    private float progress(float time) {
        double phase = spec.omega() * time * DURATION / 1000;
        double decay = phase * spec.zeta();
        double angle = phase * Math.sqrt(1 - spec.zeta() * spec.zeta());
        double sinc = angle == 0 ? 1 : Math.sin(angle) / angle;
        return (float) (1 - Math.exp(-decay) * (Math.cos(angle) + decay * sinc));
    }

    @Override protected void onDraw(Canvas canvas) {
        float left = 5 * dp, width = getWidth() - 2 * left;
        float baseline = getHeight() - 24 * dp;
        // With zeta >= 0.2 the peak response is at most 1.527.
        float unit = (baseline - left) / 1.55f;
        brush.setColor(grid);
        brush.setStrokeWidth(dp);
        canvas.drawLine(left, baseline, left + width, baseline, brush);
        canvas.drawLine(left, baseline - unit, left + width, baseline - unit, brush);
        brush.setColor(text);
        brush.setTextAlign(Paint.Align.LEFT);
        canvas.drawText("0 ms", 0, getHeight() - 3 * dp, brush);
        brush.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText("600 ms", getWidth(), getHeight() - 3 * dp, brush);
        curve.rewind();
        curve.moveTo(left, baseline);
        for (int i = 1; i <= 160; i++) {
            float t = i / 160f;
            curve.lineTo(left + width * t, baseline - progress(t) * unit);
        }
        brush.setStyle(Paint.Style.STROKE);
        brush.setStrokeWidth(2.5f * dp);
        brush.setColor(stroke);
        canvas.drawPath(curve, brush);
        brush.setStyle(Paint.Style.FILL);
        if (playhead.isRunning()) {
            float t = playhead.getAnimatedFraction();
            canvas.drawCircle(left + width * t, baseline - progress(t) * unit, left, brush);
        }
    }
}
