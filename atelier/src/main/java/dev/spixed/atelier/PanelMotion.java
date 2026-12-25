package dev.spixed.atelier;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.View;

/** One normalized opening coordinate for a solid overlay and its scrim. */
final class PanelMotion implements View.OnAttachStateChangeListener {
    private final Overlay panel;
    private final ColorDrawable shade;
    private final int opacity;
    private final Runnable finish;
    private final Spring.Update position;
    final Spring open;

    PanelMotion(Overlay panel, ComponentTheme theme, Spring.Update position) {
        this.panel = panel;
        finish = panel::finish;
        this.position = position;
        int veil = theme.color(ComponentTheme.Color.FLYOUT_VEIL);
        shade = new ColorDrawable(veil | Color.BLACK);
        opacity = Color.alpha(veil);
        panel.setBackground(shade);
        panel.addOnAttachStateChangeListener(this);
        open = new Spring(panel, MotionTheme.Role.EXPAND, this::render);
        open.theme(theme.motion());
    }

    private void render(float value) {
        shade.setAlpha(Math.round(opacity * Math.max(0, Math.min(1, value))));
        position.apply(value);
        if (panel.closing && value == 0 && !open.moving() && panel.isAttachedToWindow()) {
            panel.post(finish);
        }
    }

    boolean show() {
        if (!panel.attach()) return false;
        open.tune(MotionTheme.Role.EXPAND);
        open.place(0);
        open.seek(1);
        return true;
    }

    void dismiss(float velocity) {
        if (panel.closing || panel.getParent() == null) return;
        panel.closing = true;
        open.tune(MotionTheme.Role.COLLAPSE);
        if (open.value() == 0) open.place(0);
        else if (velocity != 0) open.impulse(0, velocity);
        else open.seek(0);
    }

    @Override public void onViewAttachedToWindow(View view) {
        if (panel.closing) panel.post(finish);
    }
    @Override public void onViewDetachedFromWindow(View view) { panel.removeCallbacks(finish); }
}
