package dev.spixed.atelier.lab;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import dev.spixed.atelier.Level;

import java.util.Locale;
import java.util.function.Consumer;

/** Constructed by the activity with a local draft and its commit action. */
@android.annotation.SuppressLint("ViewConstructor")
final class ColorMixer extends LinearLayout {
    static final String[] NAMES = {"暖光", "亮色", "主色", "深色"};
    private final float[] hsv = new float[3];
    private final Level[] channels = new Level[3];
    private final TextView[] swatches = new TextView[4];
    private final GradientDrawable[] gradients = new GradientDrawable[3];
    private final View[][] samples = new View[2][4];
    private final LinearLayout[] suggestions = new LinearLayout[2];
    private final TextView help, pin;
    private final Consumer<Ink> onChange;
    private final int text;
    private final EditText hex;
    private final View confirm;
    private int slot, pinned;
    private Ink ink;
    private boolean binding;

    ColorMixer(Context context, Ink initial, int selected, int fixedColors, int text, int track,
               View confirm, Consumer<Ink> onChange) {
        super(context);
        this.text = text;
        this.ink = initial;
        pinned = fixedColors;
        this.confirm = confirm;
        this.onChange = onChange;
        setOrientation(VERTICAL);
        setPadding(dp(14), dp(14), dp(14), dp(12));
        LinearLayout colors = row();
        for (int i = 0; i < swatches.length; i++) {
            int index = i;
            TextView item = swatches[i] = label(NAMES[i], 14);
            item.setGravity(Gravity.CENTER);
            item.setOnClickListener(v -> select(index));
            LayoutParams p = new LayoutParams(0, dp(48), 1);
            p.leftMargin = i == 0 ? 0 : dp(6);
            colors.addView(item, p);
        }
        LinearLayout input = row();
        input.addView(label("颜色值", 15), new LayoutParams(0, dp(58), 1));
        hex = new EditText(context);
        hex.setSingleLine(true);
        hex.setImeOptions(EditorInfo.IME_ACTION_DONE);
        hex.setTextColor(text);
        hex.setTextSize(15);
        hex.setTypeface(Typeface.MONOSPACE);
        hex.setSelectAllOnFocus(true);
        hex.setContentDescription("强调色 RRGGBB");
        hex.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
        hex.setGravity(Gravity.CENTER);
        input.addView(hex, dp(122), dp(48));
        hex.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) {
                if (binding) return;
                String value = s.toString();
                boolean valid = value.matches("#?[0-9a-fA-F]{6}");
                confirm.setEnabled(valid);
                confirm.setAlpha(valid ? 1 : .4f);
                hex.setError(valid ? null : "请输入六位 RRGGBB");
                if (!valid) {
                    render(false);
                    return;
                }
                int rgb = Color.parseColor(value.startsWith("#") ? value : "#" + value);
                Color.colorToHSV(rgb, hsv);
                pinned |= 1 << slot;
                ink = ink.withColor(slot, rgb);
                render(false);
            }
        });
        String[] names = {"色相", "饱和度", "明度"};
        for (int i = 0; i < channels.length; i++) {
            int channel = i;
            LinearLayout line = row();
            line.addView(label(names[i], 14), dp(56), dp(48));
            FrameLayout strip = new FrameLayout(context);
            GradientDrawable gradient = gradients[i] = new GradientDrawable();
            gradient.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
            gradient.setCornerRadius(dp(6));
            View shade = new View(context);
            shade.setBackground(gradient);
            FrameLayout.LayoutParams inset = new FrameLayout.LayoutParams(-1, dp(12), Gravity.CENTER);
            inset.leftMargin = inset.rightMargin = dp(20);
            strip.addView(shade, inset);
            Level level = channels[i] = new Level(context);
            level.setContentDescription(names[i]);
            level.setLayoutDirection(LAYOUT_DIRECTION_LTR);
            level.setMax(i == 0 ? 359 : 100);
            level.clearDetent();
            level.deferToScroll(true);
            level.palette(0, 0);
            level.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar bar, int progress, boolean user) {
                    if (binding) return;
                    hsv[channel] = channel == 0 ? progress : progress / 100f;
                    pinned |= 1 << slot;
                    ink = ink.withColor(slot, Color.HSVToColor(hsv));
                    render(true);
                }
                @Override public void onStartTrackingTouch(SeekBar bar) { hex.clearFocus(); }
                @Override public void onStopTrackingTouch(SeekBar bar) { }
            });
            strip.addView(level, -1, -1);
            line.addView(strip, new LayoutParams(0, dp(48), 1));
        }
        gradients[0].setColors(new int[]{Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN,
                Color.BLUE, Color.MAGENTA, Color.RED});
        LinearLayout hint = row();
        help = label("", 13);
        help.setMinHeight(dp(48));
        hint.addView(help, new LayoutParams(0, -2, 1));
        pin = label("", 14);
        pin.setGravity(Gravity.CENTER);
        pin.setOnClickListener(v -> {
            pinned ^= 1 << slot;
            render(false);
        });
        hint.addView(pin, dp(80), dp(48));
        for (int i = 0; i < samples.length; i++) {
            boolean complementary = i == 1;
            LinearLayout option = suggestions[i] = row();
            option.setBackground(shape(track, 12));
            option.setPadding(dp(14), 0, dp(14), 0);
            ((LayoutParams) option.getLayoutParams()).topMargin = dp(6);
            option.addView(label(complementary ? "互补搭配" : "邻近搭配", 14), new LayoutParams(0, dp(48), 1));
            for (int j = 0; j < 4; j++) {
                View dot = samples[i][j] = new View(context);
                LayoutParams p = new LayoutParams(dp(23), dp(23));
                p.leftMargin = dp(4);
                option.addView(dot, p);
            }
            option.setOnClickListener(v -> {
                ink = ink.suggest(slot, pinned, complementary);
                render(true);
            });
        }
        select(selected);
    }

    int selected() { return slot; }
    int pinned() { return pinned; }

    void restore(Ink preset) {
        pinned = 0;
        ink = preset.asDraft();
        select(slot);
    }

    private void select(int index) {
        slot = index;
        Color.colorToHSV(ink.swatches()[index], hsv);
        render(true);
    }

    private void render(boolean updateHex) {
        binding = true;
        int[] colors = ink.swatches();
        if (updateHex) {
            hex.setText(code(colors[slot]));
            hex.setError(null);
            confirm.setEnabled(true);
            confirm.setAlpha(1);
        }
        channels[0].setProgress(Math.round(hsv[0]));
        channels[1].setProgress(Math.round(hsv[1] * 100));
        channels[2].setProgress(Math.round(hsv[2] * 100));
        gradients[1].setColors(new int[]{Color.WHITE, Color.HSVToColor(new float[]{hsv[0], 1, 1})});
        gradients[2].setColors(new int[]{Color.BLACK, Color.HSVToColor(new float[]{hsv[0], hsv[1], 1})});
        for (int i = 0; i < swatches.length; i++) {
            GradientDrawable shape = shape(colors[i], 12);
            int label = Ink.legible(text, colors[i]);
            if (i == slot) shape.setStroke(dp(2), label);
            swatches[i].setBackground(shape);
            boolean locked = (pinned & (1 << i)) != 0;
            swatches[i].setText(locked ? String.format(Locale.ROOT, "✓ %s", NAMES[i]) : NAMES[i]);
            swatches[i].setSelected(i == slot);
            swatches[i].setTextColor(label);
            swatches[i].setStateDescription(code(colors[i]));
        }
        int remaining = colors.length - Integer.bitCount(pinned | (1 << slot));
        help.setText(remaining > 0 ? "保留当前色和已固定色" : "取消固定后切换到其他色，可重新搭配");
        pin.setText((pinned & (1 << slot)) != 0 ? "取消固定" : "固定此色");
        for (int i = 0; i < samples.length; i++) {
            suggestions[i].setVisibility(remaining > 0 ? VISIBLE : GONE);
            suggestions[i].setEnabled(confirm.isEnabled());
            suggestions[i].setAlpha(confirm.isEnabled() ? 1 : .4f);
            int[] suggested = ink.suggest(slot, pinned, i == 1).swatches();
            for (int j = 0; j < suggested.length; j++) samples[i][j].setBackground(shape(suggested[j], 8));
        }
        binding = false;
        onChange.accept(ink);
    }

    static String code(int color) { return String.format(Locale.ROOT, "#%06X", color & 0xffffff); }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable result = new GradientDrawable();
        result.setCornerRadius(dp(radius));
        result.setColor(color);
        return result;
    }

    private LinearLayout row() {
        LinearLayout line = new LinearLayout(getContext());
        line.setGravity(Gravity.CENTER_VERTICAL);
        addView(line, -1, -2);
        return line;
    }

    private TextView label(String name, int sp) {
        TextView view = new TextView(getContext());
        view.setText(name);
        view.setTextSize(sp);
        view.setTextColor(text);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    private int dp(int size) { return Math.round(size * getResources().getDisplayMetrics().density); }
}
