package dev.spixed.prism;

import static dev.spixed.prism.ComponentTheme.Key.*;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Samples a software-drawable scene below a floating bar. Keep one instance per bar. */
public final class BarTone {
    private ComponentTheme theme;
    private Bitmap grid;
    private Canvas probe;
    private int[] pixels;
    private static final ArgbEvaluator COLORS = new ArgbEvaluator();
    private final Transition surface, content;

    public BarTone(boolean dark) { this(dark, null, null); }

    /** Redraw the edge gradient and its controls independently as each threshold is crossed. */
    public BarTone(boolean dark, @Nullable Runnable drawSurface, @Nullable Runnable drawContent) {
        surface = new Transition(dark, drawSurface);
        content = new Transition(dark, drawContent);
        applyTheme(ComponentTheme.defaults());
    }

    /** A changed grid takes effect on the next sample. Existing transitions retain their progress. */
    public void applyTheme(@NonNull ComponentTheme value) {
        if (theme == value) return;
        theme = java.util.Objects.requireNonNull(value);
        int width = (int) theme.get(COLUMNS);
        int height = (int) theme.get(ROWS);
        if (grid == null || grid.getWidth() != width || grid.getHeight() != height) {
            grid = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            probe = new Canvas(grid);
            pixels = new int[width * height];
        }
        surface.configure();
        content.configure();
    }

    public boolean darkSurface() { return surface.dark; }
    public boolean lightText() { return content.dark; }
    public float surfaceFraction() { return surface.value; }
    public float contentFraction() { return content.value; }
    public int surfaceColor(int day, int night) { return mix(day, night, surface.value); }
    public int contentColor(int day, int night) { return mix(day, night, content.value); }

    static int mix(int day, int night, float fraction) {
        if (fraction == 0) return day;
        if (fraction == 1) return night;
        return (int) COLORS.evaluate(fraction, day, night);
    }

    public void finish() {
        surface.finish();
        content.finish();
    }

    private final class Transition {
        private final Runnable redraw;
        private ValueAnimator animation;
        private boolean dark;
        private float value;

        Transition(boolean initial, Runnable redraw) {
            dark = initial;
            value = initial ? 1 : 0;
            this.redraw = redraw;
        }

        void configure() {
            if (animation == null) return;
            animation.setDuration((long) theme.get(TRANSITION_MS));
            animation.setInterpolator(theme.toneEase().interpolator());
            if (animation.getDuration() == 0) finish();
        }

        boolean update(int level, float threshold) {
            boolean next = level <= threshold || (dark && level < theme.get(LIGHT_RETURN));
            if (dark == next) return false;
            dark = next;
            float target = dark ? 1 : 0;
            if (animation != null) animation.cancel();
            if (redraw == null || !ValueAnimator.areAnimatorsEnabled() || theme.get(TRANSITION_MS) == 0 || value == target) {
                value = target;
                if (redraw != null) redraw.run();
                return true;
            }
            if (animation == null) {
                animation = new ValueAnimator();
                configure();
                animation.addUpdateListener(frame -> {
                    value = (float) frame.getAnimatedValue();
                    redraw.run();
                });
            }
            animation.setFloatValues(value, target);
            animation.start();
            return true;
        }

        void finish() {
            if (animation != null && animation.isStarted()) animation.end();
        }
    }

    /** Coordinates are relative to the source viewport. Returns true only on a mode change. */
    public boolean sample(@NonNull View source, @NonNull Rect area) {
        if (area.isEmpty()) return false;
        grid.eraseColor(Color.TRANSPARENT);
        int save = probe.save();
        try {
            probe.scale((float) grid.getWidth() / area.width(), (float) grid.getHeight() / area.height());
            probe.translate(-area.left - source.getScrollX(), -area.top - source.getScrollY());
            source.draw(probe);
        } finally {
            probe.restoreToCount(save);
        }
        grid.getPixels(pixels, 0, grid.getWidth(), 0, 0, grid.getWidth(), grid.getHeight());
        float mix = theme.get(LUMA_MIX);
        float sum = 0;
        int weight = 0;
        for (int rgb : pixels) {
            int alpha = Color.alpha(rgb);
            int r = Color.red(rgb), g = Color.green(rgb), b = Color.blue(rgb);
            int peak = Math.max(r, Math.max(g, b));
            float luma = .2126f * r + .7152f * g + .0722f * b;
            sum += (peak + (luma - peak) * mix) * alpha;
            weight += alpha;
        }
        if (weight == 0) return false;
        int level = Math.round(sum * (100f / 255) / weight);
        boolean shadeChanged = surface.update(level, theme.get(SHADE_ENTER));
        boolean inkChanged = content.update(level, theme.get(INK_ENTER));
        return shadeChanged || inkChanged;
    }
}
