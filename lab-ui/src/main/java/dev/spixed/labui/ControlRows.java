package dev.spixed.labui;

import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** Builds numeric sliders, optional pinned sliders, ease curves, and hex color input rows. */
final class ControlRows<T> {
    interface Callbacks {
        void onValueChanged(boolean tracking);
        void onFlush();
        void onRefresh();
    }

    private final UiKit ui;
    private final LabState state;
    private final ThemeBinding<T> binding;
    private final float defaultRailHeight;
    private final Callbacks callbacks;

    ControlRows(UiKit ui, LabState state, ThemeBinding<T> binding, float defaultRailHeight, Callbacks callbacks) {
        this.ui = ui;
        this.state = state;
        this.binding = binding;
        this.defaultRailHeight = defaultRailHeight;
        this.callbacks = callbacks;
    }

    LinearLayout presetChoices(EditorConfig.Presets presets, EditorConfig.PresetMargins margins,
                               int accent, IntConsumer select) {
        LinearLayout choices = ui.row();
        int horizontal = ui.dp(margins.horizontalDp());
        for (int i = 0; i < presets.names().size(); i++) {
            int index = i;
            TextView choice = ui.link(presets.names().get(i), accent, () -> select.accept(index));
            choice.setTag(index);
            LinearLayout.LayoutParams params = ui.weight(48);
            params.setMargins(horizontal, ui.dp(margins.topDp()), horizontal, ui.dp(margins.bottomDp()));
            choices.addView(choice, i == presets.leadingIndex() ? 0 : i, params);
        }
        return choices;
    }

    void addSlider(LinearLayout fields, Set<String> pageKeys, int textColor, int detailColor, int accentColor,
                   String key, String title, float initial, float min, float max, float step,
                   String unit, String help, boolean optional) {
        pageKeys.add(key);
        LinearLayout row = ui.row();
        TextView heading = ui.label(title, 15, textColor);
        heading.setMinHeight(ui.dp(32));
        row.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        TextView value = ui.label("", 14, detailColor);
        row.addView(value);
        TextView clear = optional ? ui.link("解除", accentColor, () -> {
            state.remove(key);
            callbacks.onValueChanged(false);
            callbacks.onRefresh();
        }) : null;
        if (clear != null) {
            clear.setContentDescription("解除固定 · " + title);
            clear.setVisibility(state.changed(key) ? View.VISIBLE : View.INVISIBLE);
            row.addView(clear, ui.dp(56), ui.dp(48));
        }
        fields.addView(row);
        ui.explain(fields, help, detailColor);
        SeekBar control = binding.createEditorSlider(ui.host(), accentColor, textColor, title);
        control.setMax(Math.round((max - min) / step));
        float current = state.get(key, initial);
        control.setProgress(Math.round((current - min) / step));
        value.setText(optional && !state.changed(key) ? "自动" : UiKit.formatValue(current, unit));
        control.setStateDescription(value.getText());
        SeekBar.OnSeekBarChangeListener listener = new SeekBar.OnSeekBarChangeListener() {
            private int automaticPosition = -1;

            @Override public void onProgressChanged(SeekBar bar, int position, boolean user) {
                float adjusted = state.constrain(key, Math.min(max, min + position * step), binding, defaultRailHeight);
                int real = Math.round((adjusted - min) / step);
                if (real != position) {
                    bar.setProgress(real);
                    return;
                }
                // Level restores its initial progress on cancellation. Restore automatic mode too.
                if (position == automaticPosition) {
                    state.remove(key);
                    value.setText("自动");
                    if (clear != null) clear.setVisibility(View.INVISIBLE);
                } else {
                    state.set(key, adjusted);
                    value.setText(UiKit.formatValue(adjusted, unit));
                    if (clear != null) clear.setVisibility(View.VISIBLE);
                }
                control.setStateDescription(value.getText());
                callbacks.onValueChanged(bar.isPressed());
            }

            @Override public void onStartTrackingTouch(SeekBar bar) {
                automaticPosition = optional && !state.changed(key) ? bar.getProgress() : -1;
            }

            @Override public void onStopTrackingTouch(SeekBar bar) {
                automaticPosition = -1;
                callbacks.onFlush();
            }
        };
        control.setOnSeekBarChangeListener(listener);
        if (optional) {
            // A tap on the existing thumb pins that value without a progress change event.
            control.setOnClickListener(v -> {
                if (!state.changed(key)) listener.onProgressChanged(control, control.getProgress(), true);
            });
        }
        fields.addView(control, -1, ui.dp(52));
        ui.divider(fields, textColor);
    }

    void addCurveFields(LinearLayout fields, Set<String> pageKeys, int textColor, int detailColor, int accentColor,
                        String key, String title, EaseSpec base) {
        addSlider(fields, pageKeys, textColor, detailColor, accentColor,
                key + "X1", title + " · X₁", base.x1(), 0, 1, .01f, "",
                title + "时，调大后起步更缓，前段需要更多时间。", false);
        addSlider(fields, pageKeys, textColor, detailColor, accentColor,
                key + "Y1", title + " · Y₁", base.y1(), 0, 1, .01f, "",
                title + "时，调大后起步更快，较早出现明显变化。", false);
        addSlider(fields, pageKeys, textColor, detailColor, accentColor,
                key + "X2", title + " · X₂", base.x2(), 0, 1, .01f, "",
                title + "时，调大后变化更集中在末段，接近终点才赶上。", false);
        addSlider(fields, pageKeys, textColor, detailColor, accentColor,
                key + "Y2", title + " · Y₂", base.y2(), 0, 1, .01f, "",
                title + "时，调大后更早接近目标，收尾更柔和。", false);
    }

    void addColorField(LinearLayout fields, Set<String> pageKeys, int textColor, int detailColor,
                       String key, String name, int initial, String help) {
        pageKeys.add(key);
        addColorInput(fields, textColor, key, name, initial, false, rgb -> callbacks.onValueChanged(false));
        ui.explain(fields, help, detailColor);
        ui.divider(fields, textColor);
    }

    void addColorInput(LinearLayout parent, int textColor, String key, String name,
                       int initial, boolean opaque, Consumer<Integer> onValid) {
        LinearLayout row = ui.row();
        int current = state.color(key, initial);
        View sample = new View(ui.host());
        sample.setBackground(ui.shape(current, 8));
        row.addView(sample, ui.dp(26), ui.dp(26));
        row.addView(ui.label("  " + name, 14, textColor), ui.weight(52));
        EditText field = new EditText(ui.host());
        field.setTextSize(14);
        field.setTextColor(textColor);
        String format = opaque ? "RRGGBB" : "AARRGGBB";
        field.setContentDescription(name + " " + format);
        field.setTypeface(Typeface.MONOSPACE);
        field.setSingleLine(true);
        field.setSelectAllOnFocus(true);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(format.length() + 1)});
        field.setText(opaque ? String.format(Locale.ROOT, "#%06X", current & 0xffffff)
                : String.format(Locale.ROOT, "#%08X", current));
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) {
                String hex = s.toString();
                if (!hex.matches(opaque ? "#?[0-9a-fA-F]{6}" : "#?[0-9a-fA-F]{8}")) {
                    field.setError("请输入 " + format);
                    return;
                }
                field.setError(null);
                int rgb = Color.parseColor(hex.startsWith("#") ? hex : "#" + hex);
                state.setColor(key, rgb);
                sample.setBackground(ui.shape(rgb, 8));
                onValid.accept(rgb);
            }
        });
        field.setMinHeight(ui.dp(52));
        field.setEms(10);
        row.addView(field, -2, -2);
        parent.addView(row);
    }
}
