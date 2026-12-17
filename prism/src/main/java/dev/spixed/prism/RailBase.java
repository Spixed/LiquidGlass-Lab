package dev.spixed.prism;

import static dev.spixed.prism.ComponentTheme.Key.*;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import androidx.annotation.NonNull;

/** Optical treatment of a moving selection. */
abstract class RailBase extends Pane {
    static final float OUTER_CORNER = 48, LENS_CORNER = 48, SEGMENT_GAP = 0;
    final Indicator lens;
    private final Paint reflection = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix sweep = new Matrix();
    private ValueAnimator fade;
    private boolean scrolling;
    private int glow;
    private final Runnable finishScroll = () -> scrollLight(false);

    RailBase(Context context) {
        super(context);
        lens = new Indicator(context);
        lens.material(Optics.clear(0x18000000));
    }

    abstract void labelColors(int normal, int selected);

    @Override public void applyTheme(@NonNull ComponentTheme value) {
        super.applyTheme(value);
        updateReflection(getWidth(), getHeight());
        if (scrolling || glow > 0) scrollLight(scrolling);
    }

    public void palette(int normal, int selected, @NonNull Optics indicator) {
        labelColors(normal, selected);
        lens.material(indicator);
    }

    public void selectionColor(int color) {
        lens.restColor = color;
        lens.invalidate();
    }

    /** Call from a scroll listener to carry a soft reflection across the bar. */
    public void onContentScrolled() {
        if (!scrolling) scrollLight(true);
        removeCallbacks(finishScroll);
        postDelayed(finishScroll, (long) componentTheme().get(GLOW_DELAY));
    }

    private void scrollLight(boolean enabled) {
        scrolling = enabled;
        if (fade != null) fade.cancel();
        fade = ValueAnimator.ofInt(glow, enabled ? (int) componentTheme().get(GLOW_MAX) : 0);
        fade.setDuration((long) componentTheme().get(enabled ? GLOW_IN : GLOW_OUT));
        fade.addUpdateListener(tick -> {
            glow = (int) tick.getAnimatedValue();
            invalidate();
        });
        fade.start();
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        updateReflection(width, height);
    }

    private void updateReflection(int width, int height) {
        if (width <= 0) return;
        int color = componentTheme().color(ComponentTheme.Color.GLOW);
        int transparent = color & 0xffffff;
        reflection.setShader(new LinearGradient(0, 0, width * .65f, height,
                new int[]{transparent, color, transparent}, null, Shader.TileMode.MIRROR));
        reflection.setBlendMode(BlendMode.OVERLAY);
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (glow == 0 || reflection.getShader() == null) return;
        float progress = (getDrawingTime() % 10000) * .0006f;
        sweep.setTranslate(progress * getWidth(), 0);
        reflection.getShader().setLocalMatrix(sweep);
        reflection.setAlpha(glow);
        float r = cornerRadius();
        canvas.drawRoundRect(0, 0, getWidth(), getHeight(), r, r, reflection);
        if (scrolling) postInvalidateOnAnimation();
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(finishScroll);
        if (fade != null) fade.cancel();
        glow = 0;
        scrolling = false;
        super.onDetachedFromWindow();
    }

    /** Resting selection is a translucent wash. Only a raised finger lens refracts the bar. */
    static final class Indicator extends Pane {
        private final Paint wash = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int restColor = 0x18000000;
        private float lift;

        Indicator(Context context) { super(context); }

        @Override protected boolean usesBackdrop() { return lift > 0; }

        void contact(float pressure, float x, float y) {
            if (lift == 0 && pressure > 0) resumeBackdrop();
            lift = Math.max(0, Math.min(1, pressure));
            feedback(x, y, pressure);
        }

        @Override protected void onDraw(Canvas canvas) {
            if (lift < 1) {
                wash.setColor(restColor);
                wash.setAlpha(Math.round((restColor >>> 24) * (1 - lift)));
                float r = cornerRadius();
                canvas.drawRoundRect(0, 0, getWidth(), getHeight(), r, r, wash);
            }
            if (lift > 0) {
                int count = canvas.getSaveCount();
                if (lift < 1) canvas.saveLayerAlpha(null, Math.round(lift * 255));
                super.onDraw(canvas);
                canvas.restoreToCount(count);
            }
        }
    }
}
