package dev.spixed.motion;

import static dev.spixed.motion.ComponentTheme.Key.*;

import android.graphics.Outline;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** An anchored menu. The shell, original trigger and content share a reversible trajectory. */
@android.annotation.SuppressLint("ViewConstructor") // Requires an existing overlay host.
public final class Flyout extends Overlay {
    private final View veil;
    private final Pane surface;
    private final LinearLayout list;
    private final Spring reveal;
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
        reveal = new Spring(this, MotionTheme.Role.EXPAND, this::render);
        reveal.theme(theme.motion());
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
        reveal.place(0);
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
        render(reveal.value());
        if (!started && !closing) {
            started = true;
            reveal.tune(MotionTheme.Role.EXPAND);
            reveal.startToward(1, .45);
        }
    }

    private void render(float value) {
        if (anchor == null) return;
        float t = Math.max(0, Math.min(1, value));
        float fade = t * t * (3 - 2 * t);
        float width = Math.max(1, surface.getWidth()), height = Math.max(1, surface.getHeight());
        float size = Math.min(anchor.getWidth(), anchor.getHeight());
        float startX = Math.min(.5f, size / width), startY = Math.min(.5f, size / height);
        float scale = Math.max(0, Math.min(1.08f, value));
        surface.setScaleX(startX + (1 - startX) * scale);
        surface.setScaleY(startY + (1 - startY) * scale * (.8f + .2f * t));
        surface.setTranslationX((surface.getPivotX() - width / 2) * startX * (1 - t));
        surface.setTranslationY((surface.getPivotY() - height / 2) * startY * (1 - t));
        veil.setAlpha(fade);
        surface.setAlpha(Math.min(1, 2 * fade));
        surface.corners(theme.get(FLYOUT_CORNER) + 18 * (1 - fade));
        surface.invalidateOutline();
        list.setAlpha(fade);
        anchor.setAlpha(anchorAlpha * Math.max(0, 1 - 3 * fade));
        if (closing && !reveal.moving() && value == 0) post(this::finish);
    }

    @Override public void dismiss() {
        if (closing || getParent() == null) return;
        closing = true;
        reveal.tune(MotionTheme.Role.COLLAPSE);
        if (reveal.value() <= 0) reveal.place(0);
        else reveal.startToward(0, 1);
    }

    @Override protected void onDetachedFromWindow() {
        if (anchor != null) anchor.setAlpha(anchorAlpha);
        anchor = null;
        super.onDetachedFromWindow();
    }
}
