package dev.spixed.prism;

import static dev.spixed.prism.ComponentTheme.Key.*;

import android.content.Context;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** The toolbar reaches its maximum blur towards the status bar, fading into the page below. */
public final class TopFade extends EdgeFade {
    private final int[] colors = new int[33];
    private int day = ComponentTheme.Color.TOP_DAY.initial;
    private int night = ComponentTheme.Color.TOP_NIGHT.initial;
    private float darkness;
    private int tint;

    public TopFade(@NonNull Context context) { this(context, null); }

    public TopFade(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs, true, TOP_BLUR.initial, TOP_RAMP.initial);
        tone(getResources().getConfiguration().isNightModeActive() ? 1 : 0);
    }

    public void applyTheme(@NonNull ComponentTheme theme) {
        radius(theme.get(TOP_BLUR));
        ramp(theme.get(TOP_RAMP));
        day = theme.color(ComponentTheme.Color.TOP_DAY);
        night = theme.color(ComponentTheme.Color.TOP_NIGHT);
        tone(darkness);
    }

    /** Blend theme colors from day (0) to night (1). The initial fraction follows the system. */
    public void tone(float nightAmount) {
        if (!(nightAmount >= 0 && nightAmount <= 1)) throw new IllegalArgumentException("Expected 0 to 1");
        darkness = nightAmount;
        tint(BarTone.mix(day, night, nightAmount));
    }

    /** Override the top color until the next tone or theme change. The bottom edge stays transparent. */
    public void tint(int argb) {
        if (tint == argb) return;
        tint = argb;
        updateWash();
        invalidate();
    }

    @Override void updateWash() {
        if (getHeight() == 0) return;
        for (int i = 0; i < colors.length; i++) {
            float weight = 1 - i / (colors.length - 1f);
            float coverage = weight * weight * (3 - 2 * weight);
            int alpha = Math.round((tint >>> 24) * coverage);
            colors[i] = (tint & 0xffffff) | (alpha << 24);
        }
        wash.setShader(new LinearGradient(0, 0, 0, getHeight(), colors, null, Shader.TileMode.CLAMP));
    }
}
