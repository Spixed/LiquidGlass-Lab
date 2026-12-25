package dev.spixed.atelier;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import androidx.annotation.NonNull;

/** Two rows, with a continuous transition to a vertically centered first row. */
public final class CollapsingTitle extends LinearLayout {
    private float fraction;

    public CollapsingTitle(@NonNull Context context) {
        super(context);
        setOrientation(VERTICAL);
    }

    /** Returns the eased fraction so that a backdrop can follow the same motion. */
    public float collapse(float progress) {
        if (!Float.isFinite(progress)) throw new IllegalArgumentException("Expected finite progress");
        float t = Math.max(0, Math.min(1, progress));
        fraction = t * t * (3 - 2 * t);
        position();
        return fraction;
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        position();
    }

    private void position() {
        if (getChildCount() < 2) return;
        View title = getChildAt(0), subtitle = getChildAt(1);
        subtitle.setAlpha(Math.max(0, 1 - 2 * fraction));
        title.setTranslationY((subtitle.getBottom() - title.getBottom()) * .5f * fraction);
    }
}
