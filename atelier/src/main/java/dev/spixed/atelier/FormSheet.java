package dev.spixed.atelier;

import static dev.spixed.atelier.ComponentTheme.Key.*;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** A single-height Dock with a persistent return action and scrolling form content. */
@android.annotation.SuppressLint("ViewConstructor") // Requires an existing overlay host.
public final class FormSheet extends Overlay {
    private final Dock dock;
    private final LinearLayout body;
    private final TextView heading;
    private final int limit;
    private boolean fitContent, optionCards;
    private final ComponentTheme theme;
    private final int accent, foreground;

    public FormSheet(@NonNull FrameLayout host, @NonNull ComponentTheme theme, @NonNull String title, int background, int foreground, int accent) {
        super(host);
        this.theme = theme;
        this.accent = accent;
        this.foreground = foreground;
        limit = dp(theme.get(FORM_MAX_HEIGHT));
        dock = new Dock(getContext());
        dock.applyTheme(theme.toBuilder().set(TOP_PADDING, theme.get(FORM_TOP_PADDING)).build());
        dock.surface().overlayColor(background);
        dock.onClosed(() -> post(this::finish));
        addView(dock, -1, -1);
        dock.asForm(this::dismiss);
        followKeyboard();
        LinearLayout panel = new LinearLayout(getContext());
        panel.setOrientation(LinearLayout.VERTICAL);
        int side = dp(theme.get(FORM_PADDING));
        panel.setPadding(side, 0, side, dp(theme.get(FORM_BOTTOM_PADDING)));
        dock.surface().addView(panel, -1, -1);
        LinearLayout bar = new LinearLayout(getContext());
        bar.setGravity(Gravity.CENTER_VERTICAL);
        LensButton back = new LensButton(getContext());
        back.applyTheme(theme);
        back.overlayColor(android.graphics.Color.luminance(background) > .5f ? 0xfff0f3f6 : 0xff37414d);
        back.setOnClickListener(v -> dismiss());
        back.setContentDescription(getResources().getString(R.string.liquidglass_form_back));
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setColor(foreground);
        line.setStrokeWidth(dp(2));
        line.setStrokeCap(Paint.Cap.ROUND);
        View arrow = new View(getContext()) {
            @Override protected void onDraw(Canvas canvas) {
                float x = getWidth() * .5f, y = getHeight() * .5f;
                float dx = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? -dp(4) : dp(4);
                canvas.drawLine(x + dx, y - dp(8), x - dx, y, line);
                canvas.drawLine(x - dx, y, x + dx, y + dp(8), line);
            }
        };
        back.addView(arrow, -1, -1);
        bar.addView(back, dp(48), dp(48));
        heading = new TextView(getContext());
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setTextSize(theme.get(FORM_TITLE));
        heading.setTextColor(foreground);
        heading.setPadding(dp(14), 0, dp(14), 0);
        bar.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        panel.addView(bar, -1, -2);
        ScrollView scroll = new ScrollView(getContext());
        body = new OptionRow.Group(getContext());
        body.setPadding(0, dp(14), 0, dp(10));
        scroll.addView(body, -1, -2);
        panel.addView(scroll, -1, -1);
        title(title);
    }

    public void title(@NonNull String title) {
        heading.setText(title);
        setAccessibilityPaneTitle(title);
    }

    /** Limit a short form to its measured content, still scrolling above the keyboard. */
    public void fitContent(boolean enabled) {
        fitContent = enabled;
        requestLayout();
    }

    @NonNull public Pane surface() { return dock.surface(); }
    @NonNull public LinearLayout content() { return body; }

    /** Start a separate selection group within a form. */
    public void group(@NonNull String name) { group(name, null, null); }

    public void group(@NonNull String name, @Nullable String command, @Nullable Runnable action) {
        LinearLayout line = new LinearLayout(getContext());
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setAccessibilityHeading(true);
        TextView section = new TextView(getContext());
        section.setText(name);
        section.setTextSize(theme.get(FORM_GROUP_TEXT));
        section.setTextColor(foreground);
        section.setAlpha(.72f);
        int gap = dp(theme.get(FORM_GROUP_GAP));
        section.setPadding(dp(14), gap, dp(14), gap);
        line.addView(section, new LinearLayout.LayoutParams(0, -2, 1));
        if (action != null) {
            TextView button = new TextView(getContext());
            button.setText(command);
            button.setGravity(Gravity.CENTER);
            button.setPadding(dp(12), 0, dp(12), 0);
            button.setTextSize(theme.get(FORM_GROUP_TEXT));
            button.setTextColor(accent);
            button.setOnClickListener(v -> action.run());
            line.addView(button, -2, dp(48));
        }
        body.addView(line, -1, -2);
    }

    /** Join subsequently added options into rounded cards, separated by headings or other views. */
    public void optionCards(boolean enabled) { optionCards = enabled; }

    @NonNull public OptionRow option(@NonNull String label, @NonNull OptionRow.Kind kind, boolean checked, @NonNull Runnable action) {
        OptionRow row = new OptionRow(getContext(), label, kind);
        row.applyTheme(theme);
        row.palette(foreground, accent);
        if (optionCards) row.card(true);
        row.setChecked(checked);
        row.setOnClickListener(v -> {
            if (closing) return;
            if (kind == OptionRow.Kind.RADIO) {
                for (int direction : new int[]{-1, 1}) {
                    for (int i = body.indexOfChild(row) + direction; i >= 0 && i < body.getChildCount(); i += direction) {
                        View sibling = body.getChildAt(i);
                        if (sibling.isAccessibilityHeading()) break;
                        if (sibling instanceof OptionRow other && other.kind() == OptionRow.Kind.RADIO) other.setChecked(false);
                    }
                }
            }
            action.run();
        });
        body.addView(row, -1, -2);
        return row;
    }

    public void show() {
        if (attach()) dock.show(Dock.Stop.HIGH);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec), h = MeasureSpec.getSize(heightSpec);
        setMeasuredDimension(w, h);
        int width = Math.max(1, w - safe.left - safe.right);
        int height = Math.max(1, h - safe.top - keyboard);
        int inset = keyboard > 0 ? 0 : safe.bottom;
        int maxWidth = width >= dp(600) ? Math.min(dp(theme.get(FORM_MAX_WIDTH)), Math.round(width * .86f)) : width;
        int viewport = Math.max(1, h - keyboard);
        float fraction = keyboard > 0 ? 1 : width > height ? .90f : .75f;
        int cap = Math.min(limit, Math.max(0, height - inset));
        int budget = Math.min(cap, Math.round((viewport - inset) * fraction));
        dock.configureForm(maxWidth, Math.min(viewport, budget + inset), inset, fitContent);
        if (!keyboardMoving()) dock.keyboardOffset(keyboard);
        dock.measure(widthSpec, heightSpec);
    }

    @Override void onKeyboardFrame(int bottom) {
        dock.keyboardOffset(bottom);
    }

    @Override public void dismiss() {
        if (closing || getParent() == null) return;
        closing = true;
        getContext().getSystemService(InputMethodManager.class).hideSoftInputFromWindow(getWindowToken(), 0);
        dock.close();
    }
}
