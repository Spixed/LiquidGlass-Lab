package dev.spixed.atelier;

import static dev.spixed.atelier.ComponentTheme.Key.*;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.annotation.NonNull;

import java.util.function.BiConsumer;

/** A floating, single-value editor with an optional checkbox and paired actions. */
@android.annotation.SuppressLint("ViewConstructor") // Requires a host in the same window.
public final class InputPrompt extends Overlay {
    private final View shade;
    private final Pane surface;
    private final EntryField field;
    private final EditText input;
    private final OptionRow option;
    private final LensButton confirm;
    private final Spring reveal, lift;
    private final int maxWidth;
    private final Runnable complete = this::finish;
    private final Runnable showKeyboard = this::requestKeyboard;
    private BiConsumer<String, Boolean> submit;
    private int heightLimit;
    private boolean started;

    public InputPrompt(@NonNull FrameLayout host, @NonNull ComponentTheme theme, @NonNull String title,
                       int background, int foreground, int accent) {
        super(host);
        setAccessibilityPaneTitle(title);
        setOnClickListener(v -> dismiss());
        maxWidth = dp(theme.get(FORM_MAX_WIDTH));
        shade = new View(getContext());
        shade.setBackgroundColor(0x34000000);
        shade.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(shade, -1, -1);
        surface = new Pane(getContext());
        addView(surface);
        surface.applyTheme(theme);
        surface.overlayColor(background);
        surface.corners(30);
        surface.setClickable(true);
        ScrollView viewport = new ScrollView(getContext());
        viewport.setVerticalScrollBarEnabled(false);
        surface.addView(viewport, -1, -2);
        LinearLayout body = new LinearLayout(getContext());
        body.setOrientation(LinearLayout.VERTICAL);
        int padding = dp(theme.get(FORM_PADDING));
        body.setPadding(padding, dp(20), padding, dp(20));
        viewport.addView(body, -1, -2);
        TextView heading = new TextView(getContext());
        heading.setText(title);
        heading.setAccessibilityHeading(true);
        heading.setTextColor(foreground);
        heading.setTextSize(theme.get(FORM_TITLE));
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        body.addView(heading, -1, -2);

        field = new EntryField(getContext());
        field.applyTheme(theme);
        field.palette(background, foreground, accent);
        input = field.input();
        input.setHint(title);
        input.setSelectAllOnFocus(true);
        LinearLayout.LayoutParams entry = new LinearLayout.LayoutParams(-1, -2);
        entry.topMargin = dp(12);
        body.addView(field, entry);
        option = new OptionRow(getContext(), "", OptionRow.Kind.CHECK);
        option.applyTheme(theme);
        option.palette(foreground, accent);
        option.leading();
        option.setTextSize(theme.get(FORM_GROUP_TEXT));
        option.setVisibility(GONE);
        LinearLayout.LayoutParams checkLayout = new LinearLayout.LayoutParams(-1, -2);
        checkLayout.topMargin = dp(6);
        body.addView(option, checkLayout);

        LinearLayout row = new LinearLayout(getContext());
        row.setClipChildren(false);
        row.setPadding(0, dp(12), 0, 0);
        row.setClipToPadding(false);
        body.addView(row, -1, -2);
        LensButton cancel = action(row, android.R.string.cancel, background, accent);
        row.addView(new View(getContext()), dp(12), 1);
        confirm = action(row, android.R.string.ok, background, accent);
        cancel.setOnClickListener(v -> dismiss());
        confirm.setOnClickListener(v -> accept());
        input.setOnEditorActionListener((v, id, event) -> id == EditorInfo.IME_ACTION_DONE && confirm.performClick());
        reveal = new Spring(this, MotionTheme.Role.EXPAND, this::render);
        lift = new Spring(this, MotionTheme.Role.DIRECT, value -> position());
        reveal.theme(theme.motion());
        lift.theme(theme.motion());
        lift.resolution(.25);
        followKeyboard();
    }

    private LensButton action(LinearLayout row, int label, int background, int accent) {
        LensButton button = new LensButton(getContext());
        button.applyTheme(surface.componentTheme());
        button.travel(4, 4);
        int fill = android.graphics.Color.luminance(background) > .5 ? 0xffe2e7ed : 0xff565e68;
        button.overlayColor(fill);
        TextView text = new TextView(getContext());
        text.setText(label);
        text.setGravity(Gravity.CENTER);
        text.setTextColor(accent);
        text.setTextSize(16);
        button.addView(text, -1, -1);
        row.addView(button, new LinearLayout.LayoutParams(0, dp(48), 1));
        return button;
    }

    @NonNull public Pane surface() { return surface; }
    @NonNull public EditText input() { return input; }
    @NonNull public EntryField field() { return field; }

    public void option(@NonNull String label, boolean checked) {
        option.setText(label);
        option.checkImmediate(checked);
        option.setVisibility(VISIBLE);
    }

    /** Invoked once for a confirmed value. Cancellation and back never submit. */
    public void onConfirm(@NonNull BiConsumer<String, Boolean> callback) { submit = callback; }

    public void show() {
        if (!attach()) return;
        started = false;
        reveal.tune(MotionTheme.Role.EXPAND);
        reveal.place(0);
        lift.place(0);
        input.setError(null);
        input.requestFocus();
        input.selectAll();
    }

    private void requestKeyboard() {
        if (!closing && input.isAttachedToWindow() && input.hasFocus() && keyboard == 0) {
            getContext().getSystemService(InputMethodManager.class).showSoftInput(input, 0);
        }
    }

    private void accept() {
        if (closing || getParent() == null) return;
        String value = input.getText().toString().trim();
        if (value.isEmpty()) {
            input.setError(input.getHint());
            return;
        }
        dismiss();
        if (submit != null) submit.accept(value, option.isChecked());
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec), h = MeasureSpec.getSize(heightSpec);
        setMeasuredDimension(w, h);
        shade.measure(widthSpec, heightSpec);
        int width = Math.min(maxWidth, w - safe.left - safe.right - dp(36));
        heightLimit = availableHeight(h);
        surface.measure(MeasureSpec.makeMeasureSpec(Math.max(1, width), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(heightLimit, MeasureSpec.AT_MOST));
    }

    private int availableHeight(int height) {
        return Math.max(1, height - safe.top - Math.max(keyboard, safe.bottom) - dp(36));
    }

    @Override void onKeyboardChanged() {
        // A short prompt only translates. Reflow if the scroll viewport hits or leaves its cap.
        if (!started || surface.getHeight() >= heightLimit || surface.getHeight() > availableHeight(getHeight())) {
            requestLayout();
        } else if (!closing && !keyboardMoving()) {
            lift.seek(Math.max(0, keyboard - safe.bottom));
        }
    }

    @Override void onKeyboardFrame(int bottom) {
        if (!closing) lift.place(Math.max(0, bottom - safe.bottom));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        shade.layout(0, 0, getWidth(), getHeight());
        int width = surface.getMeasuredWidth();
        int left = safe.left + (getWidth() - safe.left - safe.right - width) / 2;
        int bottom = getHeight() - safe.bottom - dp(18);
        surface.layout(left, bottom - surface.getMeasuredHeight(), left + width, bottom);
        if (!closing) {
            if (!keyboardMoving()) lift.seek(Math.max(0, keyboard - safe.bottom));
            if (!started) {
                started = true;
                reveal.seek(1);
                // Let the first layout establish focus before asking the IME to start.
                postOnAnimation(showKeyboard);
            }
        }
        position();
    }

    private void position() {
        surface.setTranslationY((getHeight() - surface.getTop()) * (1 - reveal.value()) - lift.value());
    }

    private void render(float progress) {
        shade.setAlpha(Math.max(0, Math.min(1, progress)));
        position();
        if (closing && !reveal.moving() && progress == 0) post(complete);
    }

    @Override public void dismiss() {
        if (closing || getParent() == null) return;
        closing = true;
        getContext().getSystemService(InputMethodManager.class).hideSoftInputFromWindow(getWindowToken(), 0);
        lift.seek(0);
        reveal.tune(MotionTheme.Role.COLLAPSE);
        if (reveal.value() == 0) reveal.place(0);
        else reveal.seek(0);
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(complete);
        removeCallbacks(showKeyboard);
        super.onDetachedFromWindow();
    }
}
