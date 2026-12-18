package dev.spixed.lakestudio;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;
import java.util.Objects;

import dev.spixed.prism.EntryField;
import dev.spixed.prism.FormSheet;
import dev.spixed.prism.GlassStyle;
import dev.spixed.prism.Optics;
import dev.spixed.prism.OptionRow;

/** Personal themes keep glass pigments, optics and component settings in the same snapshot. */
final class StudioPresets {
    private final StudioUi ui;
    private final StudioPages.Host host;
    private final StudioLab lab;
    private final SharedPreferences entries;
    private final TextView library;
    private String shownName;
    private int shownCount = -1;

    StudioPresets(StudioUi ui, StudioPages.Host host) {
        this.ui = ui;
        this.host = host;
        lab = host.lab();
        entries = ui.host.getSharedPreferences("theme-presets", 0);
        library = ui.center("", 14);
        library.setSingleLine();
        library.setEllipsize(TextUtils.TruncateAt.END);
        library.setTextColor(ui.accent);
        library.setContentDescription("管理我的主题");
        library.setOnClickListener(v -> showLibrary());
    }

    View actions() {
        LinearLayout actions = ui.row();
        actions.addView(library, new LinearLayout.LayoutParams(0, ui.px(48), 1));
        TextView save = ui.center("另存为预设", 14);
        save.setTextColor(ui.accent);
        save.setOnClickListener(v -> askName());
        actions.addView(save, new LinearLayout.LayoutParams(0, ui.px(48), 1));
        refresh();
        return actions;
    }

    void refresh() {
        String active = lab.namedPreset(false);
        if (shownCount >= 0 && Objects.equals(shownName, active)) return;
        shownName = active;
        shownCount = entries.getAll().size();
        library.setStateDescription(active);
        library.setText(active == null ? "我的主题 (" + shownCount + ")" : active + "  ▾");
    }

    private FormSheet sheet(String title) {
        return new FormSheet(host.root(), lab.theme(), title, ui.night ? 0xff202b37 : 0xfff6fafc, ui.ink, ui.accent);
    }

    private EditText input(FormSheet sheet, String hint, boolean search) {
        EntryField field = new EntryField(ui.host);
        field.applyTheme(lab.theme());
        field.search(search);
        EditText input = field.input();
        input.setHint(hint);
        input.setContentDescription(hint);
        sheet.content().addView(field, -1, -2);
        return input;
    }

    private void askName() {
        FormSheet form = sheet("保存主题预设");
        form.fitContent(true);
        EditText name = input(form, "预设名称", false);
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(16)});
        Optics glass = host.styleSheet().forRole(GlassStyle.Role.CARD, host.tuning());
        form.group(String.format(Locale.ROOT, "卡片模糊 %.1f dp  ·  饱和度 %.2f", glass.blur(), glass.saturation()));
        OptionRow save = form.option("保存", OptionRow.Kind.ACTION, true, () -> {
            String label = name.getText().toString().trim();
            if (label.isEmpty()) name.setError("请输入预设名称");
            else if (lab.isBuiltinName(label) || entries.contains(label)) name.setError("此名称已使用，请换一个名称");
            else {
                Bundle values = lab.snapshot(false);
                values.remove("preset");
                try {
                    entries.edit().putString(label, encode(values)).apply();
                    lab.loadPreset(false, label, values);
                    form.dismiss();
                } catch (JSONException e) {
                    name.setError("无法保存此预设");
                }
            }
        });
        save.setGravity(Gravity.CENTER);
        save.palette(ui.accent, ui.accent);
        name.setOnEditorActionListener((v, id, event) -> id == EditorInfo.IME_ACTION_DONE && save.performClick());
        form.show();
        name.requestFocus();
        name.post(() -> {
            if (name.isAttachedToWindow() && name.hasFocus()) {
                ui.host.getSystemService(InputMethodManager.class).showSoftInput(name, 0);
            }
        });
    }

    // JSON can serialize a whole-valued float as an integer. Preserve the Bundle's types explicitly.
    private static String encode(Bundle values) throws JSONException {
        JSONObject colors = new JSONObject();
        JSONObject numbers = new JSONObject();
        for (String key : values.keySet()) {
            Object value = values.get(key);
            if (value instanceof Integer) colors.put(key, value);
            else if (value instanceof Float) numbers.put(key, value);
        }
        return new JSONObject().put("colors", colors).put("numbers", numbers).toString();
    }

    private static Bundle decode(String json) throws JSONException {
        JSONObject data = new JSONObject(json);
        JSONObject colors = data.getJSONObject("colors");
        JSONObject numbers = data.getJSONObject("numbers");
        Bundle values = new Bundle();
        var keys = colors.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            values.putInt(key, colors.getInt(key));
        }
        keys = numbers.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            float number = (float) numbers.getDouble(key);
            if (!Float.isFinite(number)) throw new JSONException(key);
            values.putFloat(key, number);
        }
        return values;
    }

    private void showLibrary() {
        FormSheet form = sheet("我的主题");
        String[] names = entries.getAll().keySet().stream().sorted().toArray(String[]::new);
        if (names.length == 0) {
            form.fitContent(true);
            form.group("另存后，可以在这里切换或删除自己的主题预设。");
            form.option("保存当前主题", OptionRow.Kind.ACTION, true, () -> {
                form.onClosed(this::askName);
                form.dismiss();
            }).setGravity(Gravity.CENTER);
        } else {
            EditText search = input(form, "搜索主题预设", true);
            LinearLayout results = ui.column();
            form.content().addView(results, -1, -2);
            for (String name : names) results.addView(presetRow(form, name));
            TextView empty = ui.center("没有匹配的预设", 14);
            empty.setVisibility(View.GONE);
            form.content().addView(empty, -1, ui.px(48));
            search.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
                @Override public void afterTextChanged(Editable value) {
                    String query = value.toString().trim().toLowerCase(Locale.ROOT);
                    boolean found = false;
                    for (int i = 0; i < names.length; i++) {
                        boolean match = names[i].toLowerCase(Locale.ROOT).contains(query);
                        results.getChildAt(i).setVisibility(match ? View.VISIBLE : View.GONE);
                        found |= match;
                    }
                    empty.setVisibility(found ? View.GONE : View.VISIBLE);
                }
            });
        }
        form.show();
    }

    private View presetRow(FormSheet form, String name) {
        LinearLayout row = ui.row();
        OptionRow select = new OptionRow(ui.host, name, OptionRow.Kind.RADIO);
        select.applyTheme(lab.theme());
        select.palette(ui.ink, ui.accent);
        select.setChecked(name.equals(lab.namedPreset(false)));
        select.setOnClickListener(v -> {
            try {
                lab.loadPreset(false, name, decode(entries.getString(name, "{}")));
                form.dismiss();
            } catch (JSONException | ClassCastException | IllegalArgumentException e) {
                select.setChecked(false);
                select.setText(String.format(Locale.ROOT, "%s（无法读取）", name));
                select.setEnabled(false);
            }
        });
        row.addView(select, ui.weight());
        TextView delete = ui.center("删除", 14);
        delete.setContentDescription("删除预设「" + name + "」");
        delete.setOnClickListener(v -> confirmDelete(form, name));
        row.addView(delete, ui.px(64), ui.px(48));
        return row;
    }

    private void confirmDelete(FormSheet form, String name) {
        ui.host.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(form.getWindowToken(), 0);
        form.title("删除预设");
        form.fitContent(true);
        form.content().removeAllViews();
        form.group("删除「" + name + "」？");
        OptionRow remove = form.option("删除", OptionRow.Kind.ACTION, true, () -> {
            entries.edit().remove(name).apply();
            if (name.equals(lab.namedPreset(false))) lab.forgetPreset(false);
            shownCount = -1;
            refresh();
            form.dismiss();
        });
        remove.setGravity(Gravity.CENTER);
        int danger = ui.night ? 0xffffa5ac : 0xffa61931;
        remove.palette(danger, danger);
        form.option("取消", OptionRow.Kind.ACTION, false, form::dismiss).setGravity(Gravity.CENTER);
    }
}
