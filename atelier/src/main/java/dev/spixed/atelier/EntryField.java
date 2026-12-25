package dev.spixed.atelier;

import static dev.spixed.atelier.ComponentTheme.Key.*;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;

/** Single-line entry with a clear action, optional search glyph and animated focus ring. */
public final class EntryField extends LinearLayout {
    private final EditText input;
    private final TextView clear;
    private final Pane surface;
    private final GradientDrawable ring = new GradientDrawable();
    private final Spring focus;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private boolean search;
    private int accent, stroke;
    private float padding;
    private boolean customPalette;

    public EntryField(@NonNull Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        setGravity(Gravity.CENTER_VERTICAL);
        surface = new Pane(context) {
            @Override protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                if (search) drawSearch(canvas);
            }
        };
        ring.setColor(0);
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        surface.addView(row, new android.widget.FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL));
        addView(surface, -1, -2);
        focus = new Spring(this, MotionTheme.Role.REVEAL, this::outline);
        input = new EditText(context);
        input.setSingleLine();
        input.setBackground(null);
        input.setOnFocusChangeListener((v, active) -> focus.seek(active ? 1 : 0));
        row.addView(input, new LayoutParams(0, -2, 1));
        clear = new TextView(context);
        clear.setText("×");
        clear.setTextSize(22);
        clear.setGravity(Gravity.CENTER);
        clear.setContentDescription(getResources().getString(R.string.liquidglass_field_clear));
        clear.setFocusable(true);
        clear.setOnClickListener(v -> {
            input.getText().clear();
            input.requestFocus();
        });
        row.addView(clear);
        clear.setVisibility(INVISIBLE);
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable text) {
                clear.setVisibility(text.length() == 0 ? INVISIBLE : VISIBLE);
            }
        });
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setStrokeWidth(2 * density);
        applyTheme(ComponentTheme.defaults());
        search(false);
    }

    private int dp(float value) { return Math.round(value * density); }

    @NonNull public EditText input() { return input; }
    @NonNull public Pane surface() { return surface; }

    public void applyTheme(@NonNull ComponentTheme theme) {
        focus.theme(theme.motion());
        surface.applyTheme(theme);
        int height = dp(theme.get(FIELD_HEIGHT));
        int target = Math.min(dp(48), height);
        setMinimumHeight(height);
        surface.setMinimumHeight(height);
        input.setMinHeight(target);
        clear.getLayoutParams().width = target;
        clear.getLayoutParams().height = target;
        clear.requestLayout();
        input.setTextSize(theme.get(FIELD_TEXT));
        padding = theme.get(FIELD_PADDING);
        updateInset();
        surface.corners(theme.get(FIELD_CORNER));
        ring.setCornerRadius(dp(theme.get(FIELD_CORNER)));
        stroke = dp(theme.get(FIELD_STROKE));
        if (customPalette) updateRing();
        else colors(theme.color(ComponentTheme.Color.FIELD_SURFACE), theme.color(ComponentTheme.Color.FIELD_TEXT_COLOR),
                theme.color(ComponentTheme.Color.FIELD_ACCENT));
    }

    /** An explicit palette takes precedence over later theme changes. */
    public void palette(int surface, int foreground, int accent) {
        customPalette = true;
        colors(surface, foreground, accent);
    }

    private void colors(int surface, int foreground, int accent) {
        this.accent = accent;
        this.surface.fieldColor(surface);
        input.setTextColor(foreground);
        int secondary = (foreground & 0xffffff) | 0xaf000000;
        input.setHintTextColor(secondary);
        clear.setTextColor(secondary);
        pen.setColor(secondary);
        updateRing();
    }

    private void updateRing() {
        ring.setStroke(stroke, accent | 0xff000000);
        outline(focus.value());
    }

    private void outline(float value) {
        ring.setAlpha(Math.round(255 * Math.max(0, Math.min(1, value))));
        invalidate();
    }

    @Override protected void dispatchDraw(@NonNull Canvas canvas) {
        super.dispatchDraw(canvas);
        // Animating the focus ring must not re-record the glass beneath the editor.
        if (ring.getAlpha() == 0 || surface.getVisibility() != VISIBLE) return;
        ring.setBounds(surface.getLeft(), surface.getTop(), surface.getRight(), surface.getBottom());
        ring.draw(canvas);
    }

    public void search(boolean enabled) {
        search = enabled;
        input.setImeOptions(enabled ? EditorInfo.IME_ACTION_SEARCH : EditorInfo.IME_ACTION_DONE);
        updateInset();
        surface.invalidate();
    }

    private void updateInset() {
        input.setPaddingRelative(dp(padding + (search ? 28 : 0)), dp(8), 0, dp(8));
    }

    private void drawSearch(Canvas canvas) {
        float x = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? getWidth() - dp(22) : dp(22);
        float y = getHeight() / 2f - density;
        canvas.drawCircle(x, y, 7 * density, pen);
        canvas.drawLine(x + dp(5), y + dp(5), x + dp(10), y + dp(10), pen);
    }
}
