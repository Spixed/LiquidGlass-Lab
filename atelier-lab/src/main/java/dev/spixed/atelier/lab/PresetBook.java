package dev.spixed.atelier.lab;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import dev.spixed.labui.ResponsePlot;
import dev.spixed.atelier.CardStack;
import dev.spixed.atelier.ComponentTheme;
import dev.spixed.atelier.EntryField;
import dev.spixed.atelier.FormSheet;
import dev.spixed.atelier.MotionTheme;
import dev.spixed.atelier.OptionRow;
import dev.spixed.atelier.Notice;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.function.Consumer;
import java.util.function.Supplier;

/** Named copies are independent of the live editor and its last selected baseline. */
final class PresetBook {
    private final Activity host;
    private final SharedPreferences entries;
    private final boolean colors;
    private final AtelierLab lab;
    private final Consumer<Ink> apply;
    private final String kind;
    private final int dp48;
    private final FrameLayout root;
    private final int background, text;
    private TextView saveButton;
    private TextView library;
    private String shownName;
    private int shownCount = -1;

    PresetBook(Activity host, FrameLayout root, AtelierLab lab, boolean colors, boolean dark, Consumer<Ink> apply) {
        this.host = host;
        this.lab = lab;
        this.colors = colors;
        this.apply = apply;
        this.root = root;
        background = dark ? 0xff202c38 : 0xfff8fafc;
        text = dark ? 0xffeef4f8 : 0xff1c2d3b;
        kind = colors ? "配色" : "动效";
        entries = host.getSharedPreferences(colors ? "palette-presets" : "motion-presets", Activity.MODE_PRIVATE);
        dp48 = Math.round(48 * host.getResources().getDisplayMetrics().density);
    }

    LinearLayout actions(int tint, Supplier<Ink> current) {
        LinearLayout row = new LinearLayout(host);
        library = button("", tint);
        library.setOnClickListener(v -> showList(current));
        row.addView(library, new LinearLayout.LayoutParams(0, dp48, 1));
        TextView save = saveButton = button("另存为预设", tint);
        save.setOnClickListener(v -> askName(current.get()));
        row.addView(save, new LinearLayout.LayoutParams(0, dp48, 1));
        refresh();
        return row;
    }

    private TextView button(String text, int tint) {
        TextView view = new TextView(host);
        view.setText(text);
        view.setTextSize(14);
        view.setTextColor(tint);
        view.setGravity(Gravity.CENTER);
        view.setSingleLine();
        view.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return view;
    }

    void refresh() {
        if (library == null) return;
        String active = lab.namedPreset(colors);
        if (shownCount >= 0 && java.util.Objects.equals(active, shownName)) return;
        shownName = active;
        shownCount = entries.getAll().size();
        library.setText(active == null ? "我的" + kind + " (" + shownCount + ")" : active + "  ▾");
        library.setContentDescription("管理我的" + kind);
        library.setStateDescription(active);

    }

    private FormSheet sheet(String title) {
        return new FormSheet(root, lab.theme(), title, background, text, saveButton.getCurrentTextColor());
    }

    private EntryField entry(String hint) {
        EntryField field = new EntryField(host);
        field.applyTheme(lab.theme());
        field.palette(lab.color(ComponentTheme.Color.FIELD_SURFACE.name(), Ink.mix(background, text, .07f)),
                lab.color(ComponentTheme.Color.FIELD_TEXT_COLOR.name(), text),
                lab.color(ComponentTheme.Color.FIELD_ACCENT.name(), library.getCurrentTextColor()));
        field.input().setHint(hint);
        field.input().setContentDescription(hint);
        return field;
    }

    private void addPalette(LinearLayout parent, Ink palette, int height) {
        LinearLayout strip = new LinearLayout(host);
        for (int color : palette.swatches()) {
            View swatch = new View(host);
            GradientDrawable card = new GradientDrawable();
            card.setCornerRadius(height / 4f);
            card.setColor(color);
            swatch.setBackground(card);
            LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(0, height, 1);
            cell.setMargins(dp48 / 18, dp48 / 10, dp48 / 18, dp48 / 10);
            strip.addView(swatch, cell);
        }
        parent.addView(strip, -1, -2);
    }

    private void notifyUser(String message) {
        int bottom = root.getRootWindowInsets() == null ? 0 :
                root.getRootWindowInsets().getInsets(android.view.WindowInsets.Type.systemBars()).bottom;
        if (root.getWidth() < 600 * host.getResources().getDisplayMetrics().density) {
            bottom += Math.round(lab.theme().get(ComponentTheme.Key.RAIL_HEIGHT)
                    * host.getResources().getDisplayMetrics().density * 1.25f);
        }
        Notice notice = new Notice(host);
        notice.applyTheme(lab.theme());
        notice.palette(lab.color(ComponentTheme.Color.NOTICE_SURFACE.name(), text),
                lab.color(ComponentTheme.Color.NOTICE_TEXT_COLOR.name(), background));
        notice.show(root, message, bottom);
    }

    private void askName(Ink ink) {
        FormSheet form = sheet("保存" + kind + "预设");
        form.fitContent(true);
        EntryField field = entry("预设名称");
        EditText input = field.input();
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(16)});
        form.content().addView(field, -1, -2);
        if (colors) {
            form.group("当前配色 · 含导航和配件颜色");
            addPalette(form.content(), ink, dp48);
        } else {
            ComponentTheme theme = lab.theme();
            var spring = theme.motion().spec(MotionTheme.Role.SELECT);
            form.group(String.format(java.util.Locale.ROOT, "栏高 %.0f dp   ·   切换阻尼比 %.2f",
                    theme.get(ComponentTheme.Key.RAIL_HEIGHT), spring.zeta()));
            ResponsePlot plot = new ResponsePlot(host);
            plot.bind(spring.omega(), spring.zeta(), library.getCurrentTextColor(), text,
                    Ink.mix(background, text, .08f));
            int plotHeight = Math.min(dp48 * 2, Math.max(dp48, root.getHeight() - dp48 * 6));
            form.content().addView(plot, -1, plotHeight);
        }
        form.content().addView(new View(host), 1, dp48 / 4);
        OptionRow confirm = form.option("保存", OptionRow.Kind.ACTION, true, () -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) input.setError("请输入预设名称");
            else if (entries.contains(name) || (colors ? builtinColor(name) : lab.isBuiltinName(name))) {
                input.setError("此名称已使用，请换一个名称");
            } else {
                form.onClosed(() -> notifyUser("已保存「" + name + "」"));
                form.dismiss();
                save(name, ink);
            }
        });
        confirm.setGravity(Gravity.CENTER);
        int tint = saveButton.getCurrentTextColor();
        GradientDrawable background = new GradientDrawable();
        background.setColor(tint);
        background.setCornerRadius(dp48 / 3f);
        confirm.setBackground(background);
        confirm.palette(Ink.legible(this.background, tint), text);
        input.setOnEditorActionListener((v, id, event) -> id == EditorInfo.IME_ACTION_DONE && confirm.performClick());
        form.show();
        input.requestFocus();
        input.post(() -> {
            if (input.isAttachedToWindow() && input.hasFocus()) {
                input.getContext().getSystemService(android.view.inputmethod.InputMethodManager.class).showSoftInput(input, 0);
            }
        });
    }

    private boolean builtinColor(String name) {
        for (Ink ink : Ink.SETS) if (ink.name().equals(name)) return true;
        return name.equals("自选");
    }

    private void save(String name, Ink ink) {
        Bundle values = lab.snapshot(colors);
        values.remove("preset");
        if (colors && !values.containsKey("nav.family")) {
            SharedPreferences prefs = host.getPreferences(Activity.MODE_PRIVATE);
            int index = prefs.getInt("color", Ink.BAY);
            values.putInt("nav.family", index == Ink.CUSTOM ? prefs.getInt("lastPalette", Ink.BAY) : index);
        }
        try {
            JSONObject settings = new JSONObject();
            for (String key : values.keySet()) settings.put(key, values.get(key));
            JSONObject entry = new JSONObject().put("settings", settings);
            if (colors) {
                entry.put("paper", ink.paper()).put("sun", ink.sun()).put("bright", ink.bright())
                        .put("mid", ink.mid()).put("deep", ink.deep());
            }
            entries.edit().putString(name, entry.toString()).apply();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        load(name);
    }

    private static Ink readInk(String name, JSONObject entry) throws JSONException {
        return new Ink(name, entry.getInt("paper"), entry.getInt("sun"), entry.getInt("bright"),
                entry.getInt("mid"), entry.getInt("deep"));
    }

    Ink paletteBaseline() {
        String name = lab.namedPreset(true);
        if (name != null) {
            try {
                return readInk(name, new JSONObject(entries.getString(name, "{}")));
            } catch (JSONException e) {
                return Ink.SETS[Ink.BAY];
            }
        }
        SharedPreferences prefs = host.getPreferences(Activity.MODE_PRIVATE);
        int index = prefs.getInt("lastPalette", prefs.getInt("color", Ink.BAY));
        return Ink.SETS[index >= 0 && index < Ink.CUSTOM ? index : Ink.BAY];
    }

    private void load(String name) {
        try {
            JSONObject entry = new JSONObject(entries.getString(name, "{}"));
            JSONObject settings = entry.getJSONObject("settings");
            Bundle values = new Bundle();
            var keys = settings.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                if (colors) values.putInt(key, settings.getInt(key));
                else values.putFloat(key, (float) settings.getDouble(key));
            }
            Ink ink = colors ? readInk(name, entry) : null;
            lab.loadPreset(colors, name, values);
            apply.accept(ink);
            refresh();
        } catch (JSONException e) {
            if (root.getChildAt(root.getChildCount() - 1) instanceof FormSheet form) {
                form.onClosed(() -> notifyUser("无法读取此预设"));
            }
        }
    }

    private void showList(Supplier<Ink> current) {
        FormSheet form = sheet("我的" + kind);
        String[] names = entries.getAll().keySet().stream().sorted().toArray(String[]::new);
        if (names.length == 0) {
            form.fitContent(true);
            form.group("另存后，可以在这里切换或删除自己的" + kind + "预设。");
            form.option("保存当前" + kind, OptionRow.Kind.ACTION, true, () -> {
                form.onClosed(() -> askName(current.get()));
                form.dismiss();
            }).setGravity(Gravity.CENTER);
            form.show();
            return;
        }
        EntryField search = entry("搜索" + kind + "预设");
        search.search(true);
        form.content().addView(search, -1, -2);
        LinearLayout preview = new LinearLayout(host);
        preview.setOrientation(LinearLayout.VERTICAL);
        form.content().addView(preview, -1, -2);
        java.util.List<Ink> palettes = new java.util.ArrayList<>();
        form.group("已保存的" + kind + "  ·  " + names.length);
        LinearLayout results = new LinearLayout(host);
        results.setOrientation(LinearLayout.VERTICAL);
        form.content().addView(results, -1, -2);
        for (String name : names) {
            LinearLayout card = new LinearLayout(host);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setTag(name.toLowerCase(java.util.Locale.ROOT));
            results.addView(card, -1, -2);
            LinearLayout row = new LinearLayout(host);
            row.setGravity(Gravity.CENTER_VERTICAL);
            OptionRow select = new OptionRow(host, name, OptionRow.Kind.RADIO);
            select.applyTheme(lab.theme());
            select.palette(text, library.getCurrentTextColor());
            select.setChecked(name.equals(lab.namedPreset(colors)));
            select.setOnClickListener(v -> {
                form.dismiss();
                load(name);
            });
            row.addView(select, new LinearLayout.LayoutParams(0, -2, 1));
            TextView delete = button("删除", text);
            delete.setContentDescription("删除预设「" + name + "」");
            delete.setOnClickListener(v -> confirmDelete(form, name));
            row.addView(delete, dp48 + dp48 / 3, dp48);
            card.addView(row, -1, -2);
            if (colors) {
                try {
                    Ink saved = readInk(name, new JSONObject(entries.getString(name, "{}")));
                    palettes.add(saved);
                    addPalette(card, saved, dp48 / 2);
                    card.setOnClickListener(v -> select.performClick());
                } catch (JSONException ignored) {
                    select.setEnabled(false);
                    select.setText(String.format(java.util.Locale.ROOT, "%s（无法读取）", name));
                }
            }
        }
        if (palettes.size() >= 2) addStack(preview, form, palettes);
        TextView empty = button("没有匹配的预设", text);
        empty.setVisibility(View.GONE);
        form.content().addView(empty, -1, dp48);
        search.input().addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) { }
            @Override public void afterTextChanged(android.text.Editable text) {
                String query = text.toString().trim().toLowerCase(java.util.Locale.ROOT);
                preview.setVisibility(query.isEmpty() ? View.VISIBLE : View.GONE);
                boolean found = false;
                for (int i = 0; i < results.getChildCount(); i++) {
                    View card = results.getChildAt(i);
                    boolean match = card.getTag().toString().contains(query);
                    card.setVisibility(match ? View.VISIBLE : View.GONE);
                    found |= match;
                }
                empty.setVisibility(found ? View.GONE : View.VISIBLE);
            }
        });
        form.show();
    }

    private void addStack(LinearLayout preview, FormSheet form, java.util.List<Ink> palettes) {
        CardStack stack = new CardStack(host);
        stack.applyTheme(lab.theme());
        stack.setContentDescription("左右滑动预览配色，轻点应用");
        int current = 0;
        for (int i = 0; i < palettes.size(); i++) {
            Ink item = palettes.get(i);
            if (item.name().equals(lab.namedPreset(true))) current = i;
            Poster poster = new Poster(host);
            poster.set(item, 0, 0, 2, false);
            stack.addView(poster, -1, -1);
        }
        preview.addView(stack, -1, dp48 * 3);
        TextView caption = button("", library.getCurrentTextColor());
        preview.addView(caption, -1, dp48);
        java.util.function.IntConsumer title = index -> {
            String name = palettes.get(index).name();
            stack.setStateDescription(name);
            caption.setText(String.format(java.util.Locale.ROOT, "应用「%s」   %d / %d", name, index + 1, palettes.size()));
        };
        stack.select(current, false);
        stack.onChange(title);
        title.accept(current);
        stack.setOnClickListener(v -> {
            form.dismiss();
            load(palettes.get(stack.selected()).name());
        });
        caption.setOnClickListener(v -> stack.performClick());
    }

    private void confirmDelete(FormSheet form, String name) {
        host.getSystemService(android.view.inputmethod.InputMethodManager.class)
                .hideSoftInputFromWindow(form.getWindowToken(), 0);
        form.title("删除预设");
        form.fitContent(true);
        form.content().removeAllViews();
        TextView question = button("删除「" + name + "」？", text);
        question.setSingleLine(false);
        question.setPadding(0, dp48 / 3, 0, dp48 / 3);
        form.content().addView(question, -1, -2);
        OptionRow remove = form.option("删除", OptionRow.Kind.ACTION, true, () -> {
            entries.edit().remove(name).apply();
            shownCount = -1;
            if (name.equals(lab.namedPreset(colors))) {
                lab.forgetPreset(colors);
                apply.accept(null);
            }
            refresh();
            form.onClosed(() -> notifyUser("已删除「" + name + "」"));
            form.dismiss();
        });
        remove.setGravity(Gravity.CENTER);
        int danger = Ink.legible(0xffb83143, background);
        remove.palette(danger, danger);
        form.option("取消", OptionRow.Kind.ACTION, false, form::dismiss).setGravity(Gravity.CENTER);
    }
}
