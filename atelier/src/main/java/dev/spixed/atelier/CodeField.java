package dev.spixed.atelier;

import static dev.spixed.atelier.ComponentTheme.Key.*;
import static dev.spixed.atelier.ComponentTheme.mix;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Parcelable;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.Layout;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.ContentInfo;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputConnectionWrapper;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.TextAttribute;
import android.widget.EditText;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.function.Consumer;

/** A single native editor with one spring-drawn square per character, in code order. */
@android.annotation.SuppressLint({"AppCompatCustomView", "ViewConstructor"})
public final class CodeField extends EditText {
    /** Opaque cell, resting outline, active outline, error outline and glyph colors. */
    public record Palette(int surface, int outline, int accent, int error, int text) { }

    private final class Cell {
        final Spring focus = new Spring(CodeField.this, MotionTheme.Role.REVEAL, value -> invalidate());
        final Spring reveal = new Spring(CodeField.this, MotionTheme.Role.DROP, this::renderGlyph);
        final float offset;
        String glyph = "";

        Cell(float offset) { this.offset = offset; }

        private void renderGlyph(float progress) {
            if (progress == 0 && !reveal.moving()) glyph = "";
            invalidate();
        }

        void show(char next) {
            reveal.place(0);
            glyph = String.valueOf(next);
            reveal.startToward(1, .65);
        }
    }

    private final Cell[] cells;
    private final InputFilter characters = this::filter;
    private final InputFilter.LengthFilter limit;
    private final float units, density;
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Spring danger = new Spring(this, MotionTheme.Role.REVEAL, this::renderError);
    private final TextPaint messagePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private String errorMessage, displayedMessage;
    private StaticLayout messageLayout;
    private int messageHeight;
    private ComponentTheme theme;
    private Palette light, dark, colors;
    private boolean numeric = true;
    private String value = "";
    private Consumer<String> complete;
    private boolean submitted, restoring;

    /** Six digits in two groups of three. */
    public CodeField(@NonNull Context context) { this(context, 6, 3); }

    /** Place wider gaps after the supplied character counts, e.g. (context, 8, 2, 5) for 2+3+3. */
    public CodeField(@NonNull Context context, int length, int... breaks) {
        super(context);
        if (length < 1) throw new IllegalArgumentException("Expected a positive length");
        int previous = 0;
        for (int gap : breaks) {
            if (gap <= previous || gap >= length) throw new IllegalArgumentException("Invalid group boundary");
            previous = gap;
        }
        density = getResources().getDisplayMetrics().density;
        cells = new Cell[length];
        // Measure in cell widths so that the squares and both gaps shrink together.
        int group = 0;
        for (int i = 0; i < length; i++) {
            if (group < breaks.length && breaks[group] == i) group++;
            cells[i] = new Cell(i * 1.125f + group * .20f);
        }
        units = cells[length - 1].offset + 1;
        setBackground(null);
        setPadding(0, 0, 0, 0);
        setSingleLine();
        setTextDirection(TEXT_DIRECTION_LTR);
        // Long-press paste needs the native insertion controller, even in an empty field.
        setTextSelectHandle(new ColorDrawable(Color.TRANSPARENT));
        setHint(R.string.liquidglass_code_hint);
        setImeOptions(EditorInfo.IME_ACTION_DONE);
        setNumeric(true);
        limit = new InputFilter.LengthFilter(length);
        super.setFilters(new InputFilter[]{characters, limit});
        brush.setTextAlign(Paint.Align.CENTER);
        applyTheme(ComponentTheme.defaults());
        addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable text) { edited(text.toString()); }
        });
        setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_DONE && action != EditorInfo.IME_ACTION_GO) return false;
            if (!isEnabled()) return true;
            if (value.length() < cells.length) {
                setError(getResources().getString(R.string.liquidglass_code_incomplete, cells.length));
            } else {
                submit();
                if (getError() == null && value.length() == cells.length) {
                    getContext().getSystemService(InputMethodManager.class).hideSoftInputFromWindow(getWindowToken(), 0);
                }
            }
            return true;
        });
        updateProgress();
    }

    /** Use the number keyboard (default), or allow ASCII letters as well as digits. */
    public void setNumeric(boolean enabled) {
        numeric = enabled;
        setInputType(enabled ? InputType.TYPE_CLASS_NUMBER
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        setTypeface(Typeface.create(Typeface.MONOSPACE, 600, false));
        if (enabled && length() > 0) setCode(extract(getText(), 0, length()));
    }

    /** Caller filters may transform the input. Always enforce the cell alphabet and capacity last. */
    @Override public void setFilters(@NonNull InputFilter[] filters) {
        if (limit == null) { // Called from TextView's constructor.
            super.setFilters(filters);
            return;
        }
        ArrayList<InputFilter> list = new ArrayList<>();
        for (InputFilter filter : filters) {
            if (filter != characters && filter != limit) list.add(filter);
        }
        list.add(characters);
        list.add(limit);
        super.setFilters(list.toArray(new InputFilter[0]));
    }

    private CharSequence filter(CharSequence source, int start, int end, Spanned dest, int from, int to) {
        String clean = extract(source, start, end);
        if (clean.isEmpty() && start < end && from < to) return dest.subSequence(from, to);
        if (clean.length() == end - start && TextUtils.regionMatches(source, start, clean, 0, clean.length())) return null;
        return clean;
    }

    private String extract(CharSequence text, int start, int end) {
        StringBuilder result = new StringBuilder();
        for (int i = start; i < end && result.length() < cells.length; i++) {
            char c = text.charAt(i);
            int digit = Character.digit(c, 10);
            if (digit >= 0) result.append((char) ('0' + digit));
            else if (!numeric && (c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z')) result.append(c);
        }
        return result.toString();
    }

    // System paste and keyboards with their own clipboard use different entry points.
    private void preparePaste(CharSequence text) {
        if (length() > 0 && text != null && text.length() >= cells.length
                && extract(text, 0, text.length()).length() == cells.length) selectAll();
    }

    @Override @Nullable public ContentInfo onReceiveContent(@NonNull ContentInfo payload) {
        if (!isEnabled()) return payload;
        if (payload.getSource() == ContentInfo.SOURCE_CLIPBOARD && payload.getClip().getItemCount() == 1) {
            preparePaste(payload.getClip().getItemAt(0).getText());
        }
        return super.onReceiveContent(payload);
    }

    @Override @Nullable public InputConnection onCreateInputConnection(@NonNull EditorInfo info) {
        InputConnection input = super.onCreateInputConnection(info);
        if (input == null) return null;
        return new InputConnectionWrapper(input, false) {
            @Override public boolean commitText(CharSequence text, int cursor) {
                if (!isEnabled()) return false;
                preparePaste(text);
                return super.commitText(text, cursor);
            }

            // Match EditText's default delegation for the Android 13 IME overload.
            @Override public boolean commitText(@NonNull CharSequence text, int cursor, @Nullable TextAttribute attributes) {
                return commitText(text, cursor);
            }
        };
    }

    /** Any tap resumes sequential entry, including taps in the spaces between groups. */
    @Override public int getOffsetForPosition(float x, float y) { return length(); }

    @NonNull public String code() { return value; }

    /** Replace the code through the same filters as keyboard input. */
    public void setCode(@NonNull CharSequence code) {
        setText(code);
        setSelection(length());
    }

    public void clear() {
        setError(null);
        getText().clear();
    }

    /** Called once per complete value. Shortening the code allows the same value to complete again. */
    public void onComplete(@Nullable Consumer<String> listener) { complete = listener; }

    private void edited(String next) {
        if (next.equals(value)) return;
        String before = value;
        value = next;
        submitted = restoring;
        if (getError() != null) setError(null);
        for (int i = 0; i < Math.max(before.length(), next.length()); i++) {
            if (i >= next.length()) cells[i].reveal.seek(0);
            else if (i >= before.length() || before.charAt(i) != next.charAt(i)) cells[i].show(next.charAt(i));
        }
        updateProgress();
        updateFocus();
        submit();
    }

    private void submit() {
        if (submitted || complete == null || value.length() != cells.length) return;
        submitted = true;
        complete.accept(value);
    }

    private void updateProgress() {
        setStateDescription(getResources().getString(R.string.liquidglass_code_progress, length(), cells.length));
    }

    /** Restoring an already complete editor after rotation must not submit it again. */
    @Override public void onRestoreInstanceState(@Nullable Parcelable state) {
        restoring = true;
        try {
            super.onRestoreInstanceState(state);
        } finally {
            restoring = false;
        }
    }

    /** Show an inline validation message. The editor never receives a popup or a compound icon. */
    @Override public void setError(@Nullable CharSequence error) {
        String message = TextUtils.isEmpty(error) ? null : error.toString();
        if (TextUtils.equals(message, errorMessage)) return;
        errorMessage = message;
        if (message != null) {
            displayedMessage = message;
            messageLayout = null;
        }
        danger.seek(message == null ? 0 : 1);
        // Replacing a visible message may change line count without moving the spring.
        renderError(danger.value());
        sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
    }

    @Override public void setError(@Nullable CharSequence error, @Nullable Drawable icon) {
        setError(error);
    }

    @Override @Nullable public CharSequence getError() { return errorMessage; }
    public void clearError() { setError(null); }

    @Override public void onInitializeAccessibilityNodeInfo(@NonNull AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setContentInvalid(errorMessage != null);
        info.setError(errorMessage);
    }

    private void renderError(float ignored) {
        // Keep the outgoing text until the last frame, even though getError() clears immediately.
        if (errorMessage == null && !danger.moving()) {
            displayedMessage = null;
            messageLayout = null;
        }
        requestLayout();
        invalidate();
    }

    @Override protected void onFocusChanged(boolean focused, int direction, @Nullable Rect old) {
        super.onFocusChanged(focused, direction, old);
        updateFocus();
    }

    @Override protected void onSelectionChanged(int start, int end) {
        super.onSelectionChanged(start, end);
        updateFocus();
    }

    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        updateFocus();
        invalidate();
    }

    private void updateFocus() {
        if (cells == null) return; // TextView may change selection during construction.
        int start = getSelectionStart(), end = getSelectionEnd();
        if (start < 0 || end < 0) start = end = length();
        int first = Math.min(Math.min(start, end), cells.length - 1);
        int last = Math.max(first, Math.max(start, end) - 1);
        for (int i = 0; i < cells.length; i++) {
            boolean active = isFocused() && isEnabled() && i >= first && i <= last;
            cells[i].focus.seek(active ? 1 : 0);
        }
    }

    public void applyTheme(@NonNull ComponentTheme theme) {
        this.theme = theme;
        for (Cell cell : cells) {
            cell.focus.theme(theme.motion());
            cell.reveal.theme(theme.motion());
        }
        danger.theme(theme.motion());
        setTextSize(theme.get(FIELD_TEXT) * 1.375f);
        messagePaint.setTextSize(getTextSize() * .6f);
        messageLayout = null;
        resolveColors();
        requestLayout();
    }

    /** Use one explicit palette for both day and night. */
    public void palette(int surface, int outline, int accent, int error, int text) {
        Palette fixed = new Palette(surface, outline, accent, error, text);
        palette(fixed, fixed);
    }

    /** Follow the current configuration's night mode. Explicit palettes survive applyTheme. */
    public void palette(@NonNull Palette light, @NonNull Palette dark) {
        this.light = light;
        this.dark = dark;
        resolveColors();
    }

    @Override protected void onConfigurationChanged(@NonNull Configuration config) {
        super.onConfigurationChanged(config);
        resolveColors();
        updateProgress();
    }

    private void resolveColors() {
        if (light != null) {
            colors = getResources().getConfiguration().isNightModeActive() ? dark : light;
        } else {
            int surface = theme.color(ComponentTheme.Color.FIELD_SURFACE);
            int text = theme.color(ComponentTheme.Color.FIELD_TEXT_COLOR);
            int error = Color.luminance(surface) > .18f ? 0xffb73540 : 0xffff9096;
            colors = new Palette(surface, mix(surface, text, .22f), theme.color(ComponentTheme.Color.FIELD_ACCENT), error, text);
        }
        setTextColor(colors.text() | Color.BLACK);
        invalidate();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        float side = theme.get(FIELD_HEIGHT) * density;
        int width = resolveSize(Math.round(side * units) + getPaddingLeft() + getPaddingRight(), widthSpec);
        int available = width - getPaddingLeft() - getPaddingRight();
        if (displayedMessage != null && available > 0 && (messageLayout == null || messageLayout.getWidth() != available)) {
            messageLayout = StaticLayout.Builder.obtain(displayedMessage, 0, displayedMessage.length(), messagePaint, available)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false).build();
        }
        int extra = messageLayout == null ? 0 : Math.round((messageLayout.getHeight() + 6 * density) * clamp(danger.value()));
        int padding = getPaddingTop() + getPaddingBottom();
        int height = resolveSize(Math.round(side) + padding + extra, heightSpec);
        // With a fixed-height parent leave room for the cells even for a long message.
        messageHeight = Math.min(extra, Math.max(0, height - padding - Math.round(side * .5f)));
        super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
    }

    private static float clamp(float value) { return Math.max(0, Math.min(1, value)); }

    @Override protected void onDraw(@NonNull Canvas canvas) {
        float width = getWidth() - getPaddingLeft() - getPaddingRight();
        float height = getHeight() - getPaddingTop() - getPaddingBottom() - messageHeight;
        float side = Math.min(theme.get(FIELD_HEIGHT) * density, Math.min(height, width / units));
        if (side <= 0) return;
        float left = getScrollX() + getPaddingLeft() + (width - units * side) / 2;
        float top = getScrollY() + getPaddingTop() + (height - side) / 2;
        float corner = Math.min(theme.get(FIELD_CORNER) * density, side * .34f);
        float error = isEnabled() ? clamp(danger.value()) : 0;
        float stroke = Math.min(side / 5, Math.max(1.5f, theme.get(FIELD_STROKE)) * density);
        brush.setTypeface(getTypeface());
        brush.setTextSize(Math.min(getTextSize(), side * .62f));
        float baseline = top + (side - brush.ascent() - brush.descent()) / 2;
        for (Cell cell : cells) {
            float x = left + cell.offset * side;
            float focus = isEnabled() ? clamp(cell.focus.value()) : 0;
            float weight = Math.max(focus, error);
            float line = Math.min(density, stroke / 2) * (1 - weight) + stroke * weight;
            float inset = line / 2;
            brush.setStyle(Paint.Style.FILL);
            brush.setColor(colors.surface() | Color.BLACK);
            canvas.drawRoundRect(x, top, x + side, top + side, corner, corner, brush);
            brush.setStyle(Paint.Style.STROKE);
            brush.setStrokeWidth(line);
            brush.setColor(mix(mix(colors.outline(), colors.accent(), focus), colors.error(), error));
            if (!isEnabled()) brush.setAlpha(110);
            float radius = Math.max(0, corner - inset);
            canvas.drawRoundRect(x + inset, top + inset, x + side - inset, top + side - inset, radius, radius, brush);

            float reveal = cell.reveal.value();
            if (reveal <= 0) continue;
            brush.setStyle(Paint.Style.FILL);
            brush.setColor(colors.text());
            brush.setAlpha(Math.round((isEnabled() ? 255 : 110) * clamp(reveal)));
            float center = x + side / 2;
            float scale = .70f + .30f * reveal;
            int save = canvas.save();
            canvas.scale(scale, scale, center, top + side / 2);
            canvas.drawText(cell.glyph, center, baseline, brush);
            canvas.restoreToCount(save);
        }
        if (messageLayout != null && messageHeight > 0) {
            messagePaint.setColor(colors.error());
            messagePaint.setAlpha(Math.round(Color.alpha(colors.error()) * clamp(danger.value())));
            int save = canvas.save();
            canvas.translate(getScrollX() + getPaddingLeft(), getScrollY() + getPaddingTop() + height);
            canvas.clipRect(0, 0, width, messageHeight);
            canvas.translate(0, 6 * density);
            messageLayout.draw(canvas);
            canvas.restoreToCount(save);
        }
    }
}
