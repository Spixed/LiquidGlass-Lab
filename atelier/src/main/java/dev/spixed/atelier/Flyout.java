package dev.spixed.atelier;

import static dev.spixed.atelier.ComponentTheme.Key.*;

import android.graphics.Outline;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Anchored menu with independently damped size, center, curvature and crossfade. */
@android.annotation.SuppressLint("ViewConstructor") // Requires an existing overlay host.
public final class Flyout extends Overlay {
    private final View veil;
    private final Pane surface;
    private final LinearLayout list;
    private final Spring width, height, centerX, centerY, corner, opacity, content, trigger;
    private final Spring[] channels;
    private final RenderEffect[] softening = new RenderEffect[5];
    private int blur;
    private final ComponentTheme theme;
    private final int foreground, accent;
    private final int[] anchorPoint = new int[2], offset = new int[2];
    private View anchor;
    private float anchorAlpha;
    private boolean started;

    public Flyout(@NonNull FrameLayout host, @NonNull ComponentTheme theme, int background, int foreground, int accent) {
        super(host);
        this.theme = theme;
        this.foreground = foreground;
        this.accent = accent;
        veil = new View(getContext());
        veil.setBackgroundColor(theme.color(ComponentTheme.Color.FLYOUT_VEIL));
        veil.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(veil, -1, -1);
        surface = new Pane(getContext());
        surface.applyTheme(theme);
        surface.overlayColor(background);
        surface.setElevation(dp(theme.get(FLYOUT_ELEVATION)));
        surface.setClickable(true);
        surface.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), surface.cornerRadius());
            }
        });
        surface.setClipToOutline(true);
        surface.setClipChildren(true);
        surface.setClipToPadding(true);
        list = new LinearLayout(getContext());
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView viewport = new ScrollView(getContext());
        viewport.setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        viewport.addView(list, -1, -2);
        surface.addView(viewport, -1, -2);
        int padding = dp(theme.get(FLYOUT_PADDING));
        surface.setPadding(padding, padding, padding, padding);
        addView(surface, -2, -2);
        width = channel(value -> {
            positionX();
            roundCorner();
        });
        height = channel(value -> {
            positionY();
            roundCorner();
        });
        centerX = channel(value -> positionX());
        centerY = channel(value -> positionY());
        corner = channel(value -> roundCorner());
        opacity = channel(value -> {
            veil.setAlpha(unit(value));
            surface.setAlpha(unit(value));
        });
        content = channel(this::revealList);
        trigger = channel(value -> anchor.setAlpha(anchorAlpha * (1 - unit(value))));
        channels = new Spring[]{width, height, centerX, centerY, corner, opacity, content, trigger};
        setOnClickListener(v -> dismiss());
    }

    @NonNull public Pane surface() { return surface; }

    @NonNull public Flyout item(@NonNull String label, @Nullable Drawable icon, boolean selected, @NonNull Runnable action) {
        OptionRow row = new OptionRow(getContext(), label, OptionRow.Kind.ACTION);
        row.applyTheme(theme);
        row.setChecked(selected);
        row.palette(selected ? accent : foreground, accent);
        row.icon(icon);
        row.setOnClickListener(v -> {
            if (closing) return;
            dismiss();
            action.run();
        });
        list.addView(row, -1, -2);
        return this;
    }

    public void show(@NonNull View trigger) {
        if (list.getChildCount() == 0 || !trigger.isAttachedToWindow()) return;
        if (!attach()) return;
        anchor = trigger;
        anchorAlpha = trigger.getAlpha();
        setAccessibilityPaneTitle(trigger.getContentDescription());
        started = false;
        for (Spring channel : channels) channel.place(0);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec), h = MeasureSpec.getSize(heightSpec);
        setMeasuredDimension(w, h);
        int margin = dp(theme.get(FLYOUT_MARGIN));
        int width = Math.max(1, Math.min(dp(theme.get(FLYOUT_WIDTH)), w - safe.left - safe.right - margin));
        int height = Math.max(1, h - safe.top - Math.max(keyboard, safe.bottom) - margin);
        veil.measure(widthSpec, heightSpec);
        int exactWidth = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY);
        surface.measure(exactWidth, MeasureSpec.makeMeasureSpec(height, MeasureSpec.AT_MOST));
        int occupied = surface.getPaddingTop() + surface.getPaddingBottom();
        for (int i = 0; i < list.getChildCount(); i++) {
            int row = list.getChildAt(i).getMeasuredHeight();
            if (occupied + row > height) {
                if (i > 0) surface.measure(exactWidth, MeasureSpec.makeMeasureSpec(occupied, MeasureSpec.EXACTLY));
                break;
            }
            occupied += row;
        }
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        if (anchor == null) return;
        veil.layout(0, 0, r - l, b - t);
        int width = surface.getMeasuredWidth(), height = surface.getMeasuredHeight();
        if (!closing && !anchor.isAttachedToWindow()) dismiss();
        if (!closing) {
            getLocationInWindow(offset);
            anchor.getLocationInWindow(anchorPoint);
            anchorPoint[0] += anchor.getWidth() / 2 - offset[0];
            anchorPoint[1] += anchor.getHeight() / 2 - offset[1];
        }
        int x = anchorPoint[0], y = anchorPoint[1];
        int left = x < getWidth() / 2 ? x - anchor.getWidth() / 2 : x + anchor.getWidth() / 2 - width;
        int margin = dp(theme.get(FLYOUT_MARGIN) * .5f);
        int overlap = dp(theme.get(FLYOUT_ANCHOR));
        int bottom = getHeight() - Math.max(safe.bottom, keyboard) - margin;
        int top = y + height - overlap <= bottom ? y - overlap : y + overlap - height;
        left = Math.max(safe.left + margin, Math.min(left, getWidth() - safe.right - width - margin));
        top = Math.max(safe.top + margin, Math.min(top, bottom - height));
        surface.layout(left, top, left + width, top + height);
        surface.setPivotX(x - left);
        surface.setPivotY(y - top);
        positionX();
        positionY();
        roundCorner();
        if (!started && !closing) {
            started = true;
            animateMenu();
        }
    }

    private Spring channel(Spring.Update update) {
        Spring spring = new Spring(this, MotionTheme.Role.EXPAND, value -> {
            if (anchor == null) return;
            update.apply(value);
            if (closing && value == 0) finishWhenSettled();
        });
        spring.resolution(.001);
        return spring;
    }

    private static float unit(float value) { return Math.max(0, Math.min(1, value)); }

    private void revealList(float value) {
        list.setAlpha(unit(value));
        int step = Math.round((1 - unit(value)) * 15 / 4);
        if (step == blur) return;
        blur = step;
        if (step > 0 && softening[step] == null) {
            int radius = Math.min(15, step * 4);
            softening[step] = RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP);
        }
        list.setRenderEffect(softening[step]);
    }

    private float scale(float progress, int size) {
        float start = Math.min(.5f, Math.min(anchor.getWidth(), anchor.getHeight()) / (float) Math.max(1, size));
        return Math.max(.01f, Math.min(1.1f, start + (1 - start) * progress));
    }

    // The pivot is the trigger. Compensate for scale so the center follows its own spring.
    private void positionX() {
        float scale = scale(width.value(), surface.getWidth());
        surface.setScaleX(scale);
        surface.setTranslationX((surface.getPivotX() - surface.getWidth() * .5f) * (scale - centerX.value()));
    }

    private void positionY() {
        float scale = scale(height.value(), surface.getHeight());
        surface.setScaleY(scale);
        surface.setTranslationY((surface.getPivotY() - surface.getHeight() * .5f) * (scale - centerY.value()));
    }

    private void roundCorner() {
        float progress = unit(corner.value());
        float size = Math.min(anchor.getWidth(), anchor.getHeight()) / getResources().getDisplayMetrics().density;
        float radius = size * .5f * (1 - progress) + theme.get(FLYOUT_CORNER) * progress;
        surface.corners(radius / Math.max(.01f, Math.min(surface.getScaleX(), surface.getScaleY())));
        surface.invalidateOutline();
    }

    private final Runnable delayed = this::startDelayed;
    private final Runnable complete = this::finish;
    private boolean delaying;

    // Unit mass: omega = sqrt(stiffness), zeta = damping / (2 * omega).
    // Scale the fitted responses relative to the user's panel speed and damping.
    private void tune(Spring spring, double omega, double zeta) {
        MotionTheme.Role role = closing ? MotionTheme.Role.COLLAPSE : MotionTheme.Role.EXPAND;
        MotionSpec spec = theme.motion().spec(role);
        spring.tune(new MotionSpec(Math.min(1000, omega * spec.omega() / role.base.omega()),
                Math.min(1, zeta * spec.zeta() / role.base.zeta())));
    }

    private void animateMenu() {
        removeCallbacks(delayed);
        delaying = true;
        tune(width, closing ? 20.94 : 13.96, closing ? .85 : .70);
        tune(height, closing ? 20.94 : 13.96, closing ? .85 : .80);
        tune(centerX, closing ? 25.13 : 13.96, closing ? .85 : .75);
        tune(centerY, 17.95, closing ? .85 : .75);
        tune(corner, closing ? 20.94 : 15.71, 1);
        tune(opacity, 20.94, 1);
        tune(content, 25.13, 1);
        tune(trigger, closing ? 20.94 : 41.89, 1);
        float target = closing ? 0 : 1;
        for (Spring channel : channels) {
            if (closing ? channel == trigger : channel == width || channel == content) continue;
            channel.seek(target);
        }
        if (android.animation.ValueAnimator.areAnimatorsEnabled()) postDelayed(delayed, 50);
        else startDelayed();
    }

    private void startDelayed() {
        delaying = false;
        if (closing) {
            trigger.seek(0);
            finishWhenSettled();
        } else {
            width.seek(1);
            content.seek(1);
        }
    }

    private void finishWhenSettled() {
        if (delaying) return;
        for (Spring channel : channels) if (channel.moving()) return;
        removeCallbacks(complete);
        post(complete);
    }

    @Override public void dismiss() {
        if (closing || getParent() == null) return;
        closing = true;
        if (!started) post(complete);
        else animateMenu();
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(delayed);
        removeCallbacks(complete);
        if (anchor != null) anchor.setAlpha(anchorAlpha);
        anchor = null;
        super.onDetachedFromWindow();
    }
}
