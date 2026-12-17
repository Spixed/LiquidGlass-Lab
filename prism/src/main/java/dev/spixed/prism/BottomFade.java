package dev.spixed.prism;

import static dev.spixed.prism.ComponentTheme.Key.*;

import android.content.Context;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Bottom-aligned strip over a Stage's first child. Keep the navigation controls outside the strip. */
public final class BottomFade extends EdgeFade {
    private final int[] colors = new int[65];
    private ComponentTheme theme = ComponentTheme.defaults();
    private boolean immersive = true;
    private float darkness;

    public BottomFade(@NonNull Context context) { this(context, null); }

    public BottomFade(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs, false, BOTTOM_BLUR.initial, BOTTOM_RAMP.initial);
    }

    public void applyTheme(@NonNull ComponentTheme value) {
        theme = java.util.Objects.requireNonNull(value);
        radius(theme.get(BOTTOM_BLUR));
        ramp(theme.get(immersive ? BOTTOM_RAMP : SOLID_RAMP));
        updateWash();
        invalidate();
    }

    /** Pass the background transition's current value, from 0 (light) to 1 (dark). */
    public void style(boolean immersive, float darkness) {
        if (!(darkness >= 0 && darkness <= 1)) throw new IllegalArgumentException("Expected 0 to 1");
        if (this.immersive == immersive && this.darkness == darkness) return;
        ramp(theme.get(immersive ? BOTTOM_RAMP : SOLID_RAMP));
        this.immersive = immersive;
        this.darkness = darkness;
        updateWash();
        invalidate();
    }

    @Override void updateWash() {
        if (getHeight() == 0) return;
        int tint = BarTone.mix(theme.color(ComponentTheme.Color.BOTTOM_DAY),
                theme.color(ComponentTheme.Color.BOTTOM_NIGHT), darkness);
        int pigment = tint & 0xffffff;
        float edge = Math.min(255, (tint >>> 24) * (immersive ? 1 : 1.65f));
        float shoulder = edge * .8f;
        float extent = theme.get(immersive ? BOTTOM_RAMP : SOLID_RAMP);
        // Keep the first pixel transparent on short strips, including when dithering.
        colors[0] = colors[1] = pigment;
        for (int i = 2; i < colors.length; i++) {
            float y = i / (colors.length - 1f);
            float t = Math.min(1, y / extent);
            float cubic = t * t * (3 - 2 * t);
            float quintic = t * t * t * (10 + t * (6 * t - 15));
            float eased = (2 * cubic + quintic) / 3;
            float alpha = immersive ? edge * eased
                    : shoulder * eased + (edge - shoulder) * Math.max(0, (y - extent) / Math.max(.001f, 1 - extent));
            colors[i] = pigment | (Math.round(alpha) << 24);
        }
        wash.setShader(new LinearGradient(0, 0, 0, getHeight(), colors, null, Shader.TileMode.CLAMP));
    }
}
