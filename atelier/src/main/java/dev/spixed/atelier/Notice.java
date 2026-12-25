package dev.spixed.atelier;

import static dev.spixed.atelier.ComponentTheme.Key.*;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;

/** Non-modal feedback. A second message in the same host replaces the first. */
public final class Notice extends Pane {
    private final TextView label;
    private final Spring visibility;
    private final Runnable timeout = this::dismiss;
    private final Runnable remove = () -> {
        if (getParent() instanceof FrameLayout parent) parent.removeView(this);
    };
    private boolean closing, customPalette;

    public Notice(@NonNull Context context) {
        super(context);
        visibility = new Spring(this, MotionTheme.Role.REVEAL, this::render);
        label = new TextView(context);
        label.setGravity(Gravity.CENTER);
        label.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        addView(label, -2, -2);
        applyTheme(ComponentTheme.defaults());
    }

    private int px(float dp) { return Math.round(dp * getResources().getDisplayMetrics().density); }

    @Override public void applyTheme(@NonNull ComponentTheme theme) {
        super.applyTheme(theme);
        visibility.theme(theme.motion());
        label.setTextSize(theme.get(NOTICE_TEXT));
        int x = px(theme.get(NOTICE_PADDING_X)), y = px(theme.get(NOTICE_PADDING_Y));
        label.setPadding(x, y, x, y);
        label.setMaxWidth(px(theme.get(NOTICE_MAX_WIDTH)));
        corners(theme.get(NOTICE_CORNER));
        if (!customPalette) {
            overlayColor(theme.color(ComponentTheme.Color.NOTICE_SURFACE));
            label.setTextColor(theme.color(ComponentTheme.Color.NOTICE_TEXT_COLOR));
        }
    }

    /** An explicit palette takes precedence over later theme changes. */
    public void palette(int surface, int text) {
        customPalette = true;
        overlayColor(surface);
        label.setTextColor(text);
    }

    /** Reserve bottom space in pixels for system insets and any visible navigation. */
    public void show(@NonNull FrameLayout host, @NonNull CharSequence message, int bottomSpace) {
        if (getParent() instanceof FrameLayout old) old.removeView(this);
        for (int i = host.getChildCount() - 1; i >= 0; i--) {
            View child = host.getChildAt(i);
            if (child instanceof Overlay overlay && !overlay.isClosing()) return;
            if (child instanceof Notice) host.removeViewAt(i);
        }
        closing = false;
        visibility.place(0);
        LayoutParams params = new LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
        ComponentTheme theme = componentTheme();
        int side = px(theme.get(NOTICE_MARGIN));
        params.setMargins(side, 0, side, Math.max(0, bottomSpace) + px(theme.get(NOTICE_BOTTOM)));
        host.addView(this, params);
        label.setText(message);
        visibility.seek(1);
        AccessibilityManager manager = getContext().getSystemService(AccessibilityManager.class);
        int duration = Math.round(theme.get(NOTICE_TIMEOUT));
        postDelayed(timeout, manager.getRecommendedTimeoutMillis(duration, AccessibilityManager.FLAG_CONTENT_TEXT));
    }

    public void dismiss() {
        if (closing || getParent() == null) return;
        closing = true;
        removeCallbacks(timeout);
        if (visibility.value() == 0) visibility.place(0);
        else visibility.seek(0);
    }

    private void render(float amount) {
        setAlpha(Math.max(0, Math.min(1, amount)));
        setTranslationY(px(12) * (1 - amount));
        if (closing && !visibility.moving() && amount == 0) post(remove);
    }

    @Override protected void onDetachedFromWindow() {
        closing = false;
        removeCallbacks(timeout);
        removeCallbacks(remove);
        super.onDetachedFromWindow();
    }
}
