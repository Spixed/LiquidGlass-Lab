package dev.spixed.atelier;

import static dev.spixed.atelier.ComponentTheme.Color.*;
import static dev.spixed.atelier.ComponentTheme.Key.*;

import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** A bottom confirmation prompt. Only the positive action commits the operation. */
@android.annotation.SuppressLint("ViewConstructor")
public final class ConfirmSheet extends Overlay {
    private final ComponentTheme theme;
    private final Pane surface;
    private final TextView heading, message, cancel, confirm;
    private final PanelMotion motion;
    private Runnable submit;

    public ConfirmSheet(@NonNull FrameLayout host, @NonNull ComponentTheme theme,
                        @NonNull CharSequence title, @NonNull CharSequence body) {
        super(host);
        this.theme = theme;
        setOnClickListener(v -> dismiss());
        surface = new Pane(getContext());
        surface.applyTheme(theme);
        surface.overlayColor(theme.color(FIELD_SURFACE));
        surface.corners(theme.get(DOCK_CORNER));
        surface.setClickable(true);
        addView(surface);
        ScrollView viewport = new ScrollView(getContext());
        surface.addView(viewport, -1, -2);
        LinearLayout column = new LinearLayout(getContext());
        column.setOrientation(LinearLayout.VERTICAL);
        int side = dp(theme.get(FORM_PADDING));
        int gap = dp(theme.get(FORM_GROUP_GAP));
        column.setPadding(side, dp(theme.get(FORM_TOP_PADDING)), side, dp(theme.get(FORM_BOTTOM_PADDING)));
        viewport.addView(column, -1, -2);
        heading = text(theme.get(FORM_TITLE));
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setAccessibilityHeading(true);
        column.addView(heading, -1, -2);
        title(title);
        message = text(theme.get(OPTION_TEXT));
        message.setPadding(0, gap, 0, gap);
        column.addView(message, -1, -2);
        body(body);

        LinearLayout actions = new LinearLayout(getContext());
        actions.setGravity(Gravity.CENTER_VERTICAL);
        actions.setClipChildren(false);
        column.addView(actions, -1, -2);
        cancel = action(actions, 0, this::dismiss);
        ((LensButton) cancel.getParent()).overlayColor(theme.color(FIELD_SURFACE));
        cancel.setTextColor(theme.color(FIELD_ACCENT));
        confirm = action(actions, gap, this::accept);
        buttons(getContext().getText(android.R.string.cancel), getContext().getText(android.R.string.ok));
        destructive(false);
        motion = new PanelMotion(this, theme, this::position);
    }

    private TextView text(float size) {
        TextView label = new TextView(getContext());
        label.setTextSize(size);
        label.setTextColor(theme.color(FIELD_TEXT_COLOR));
        return label;
    }

    private TextView action(LinearLayout row, int margin, Runnable task) {
        LensButton button = new LensButton(getContext());
        button.applyTheme(theme);
        button.corners(theme.get(OPTION_CORNER));
        button.travel(theme.get(INSET), theme.get(INSET));
        button.setOnClickListener(v -> task.run());
        TextView label = text(theme.get(FORM_GROUP_TEXT));
        label.setGravity(Gravity.CENTER);
        label.setMinHeight(dp(theme.get(OPTION_HEIGHT)));
        button.addView(label, -1, -2);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
        params.setMarginStart(margin);
        row.addView(button, params);
        return label;
    }

    @NonNull public Pane surface() { return surface; }

    public void title(@NonNull CharSequence value) {
        heading.setText(value);
        setAccessibilityPaneTitle(value);
    }

    public void body(@NonNull CharSequence value) { message.setText(value); }

    public void buttons(@NonNull CharSequence negative, @NonNull CharSequence positive) {
        cancel.setText(negative);
        confirm.setText(positive);
    }

    public void destructive(boolean enabled) {
        int fill = theme.color(enabled ? DESTRUCTIVE : FIELD_ACCENT);
        ((LensButton) confirm.getParent()).overlayColor(fill);
        confirm.setTextColor(Color.luminance(fill) > .179 ? Color.BLACK : Color.WHITE);
    }

    public void onConfirm(@Nullable Runnable task) { submit = task; }

    private void accept() {
        if (closing || getParent() == null) return;
        dismiss();
        if (submit != null) submit.run();
    }

    public void show() { motion.show(); }
    @Override public void dismiss() { motion.dismiss(0); }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec), h = MeasureSpec.getSize(heightSpec);
        setMeasuredDimension(w, h);
        int margin = dp(theme.get(FLYOUT_MARGIN));
        int width = Math.min(dp(theme.get(FORM_MAX_WIDTH)), w - safe.left - safe.right - margin);
        int height = Math.min(dp(theme.get(FORM_MAX_HEIGHT)), h - safe.top - Math.max(safe.bottom, keyboard) - margin);
        surface.measure(MeasureSpec.makeMeasureSpec(Math.max(1, width), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(Math.max(1, height), MeasureSpec.AT_MOST));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int width = surface.getMeasuredWidth();
        int left = safe.left + (getWidth() - safe.left - safe.right - width) / 2;
        int bottom = getHeight() - Math.max(safe.bottom, keyboard) - dp(theme.get(FLYOUT_MARGIN) / 2);
        surface.layout(left, bottom - surface.getMeasuredHeight(), left + width, bottom);
        position(motion.open.value());
    }

    private void position(float value) { surface.setTranslationY((getHeight() - surface.getTop()) * (1 - value)); }
}
