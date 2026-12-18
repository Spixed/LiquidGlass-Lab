package dev.spixed.labui;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Persistent editor values, preset baseline, and cross-key slider constraints. */
public final class LabState {
    private static final String BASE = "base/";
    private static final Set<String> COLOR_NAMES = Stream.of(ThemeColor.values())
            .map(ThemeColor::name).collect(Collectors.toSet());
    private final SharedPreferences saved;
    private final boolean separatePalette;
    private final Bundle baseline = new Bundle();
    private Bundle values;
    private boolean dirty;

    public LabState(Activity host, Bundle savedInstanceState, boolean trackPresetBaseline) {
        this(host, savedInstanceState, trackPresetBaseline, true);
    }

    LabState(Activity host, Bundle savedInstanceState, boolean trackPresetBaseline, boolean separatePalette) {
        this.separatePalette = separatePalette;
        saved = host.getSharedPreferences("lab-controls", Activity.MODE_PRIVATE);
        Bundle restored = savedInstanceState == null ? null : savedInstanceState.getBundle("lab");
        values = restored == null ? new Bundle() : new Bundle(restored);
        saved.getAll().forEach((key, value) -> {
            if (key.startsWith(BASE)) put(baseline, key.substring(BASE.length()), value);
            else if (restored == null) put(values, key, value);
        });
        if (trackPresetBaseline && !baseline.containsKey("preset") && namedPreset(false) == null && changed("preset")) {
            baseline.putAll(snapshot(false));
        }
    }

    // An obsolete built-in preset must not become the reset target or replace a personal preset.
    void discardUnknownPresets(EditorConfig.Presets presets) {
        if (values.containsKey("preset") && presets.nameAt(values.getInt("preset", -1)) == null) {
            values.remove("preset");
        }
        if (baseline.containsKey("preset") && presets.nameAt(baseline.getInt("preset", -1)) == null) {
            baseline.remove("preset");
            if (namedPreset(false) == null) clearBaseline(false);
        }
    }

    public void saveState(Bundle out) {
        out.putBundle("lab", new Bundle(values));
    }

    public boolean isDirty() {
        return dirty;
    }

    public void markDirty() {
        dirty = true;
    }

    public boolean flush() {
        if (!dirty) return false;
        persist();
        return true;
    }

    public void persist() {
        SharedPreferences.Editor editor = saved.edit().clear();
        write(editor, values, "");
        write(editor, baseline, BASE);
        editor.apply();
        dirty = false;
    }

    private static void write(SharedPreferences.Editor editor, Bundle source, String prefix) {
        for (String key : source.keySet()) {
            Object value = source.get(key);
            if (value instanceof Integer i) editor.putInt(prefix + key, i);
            if (value instanceof Float f) editor.putFloat(prefix + key, f);
            if (value instanceof String s) editor.putString(prefix + key, s);
        }
    }

    public static void put(Bundle target, String key, Object value) {
        if (value instanceof Float f) target.putFloat(key, f);
        if (value instanceof Integer i) target.putInt(key, i);
        if (value instanceof String s) target.putString(key, s);
    }

    public static boolean isColor(String key) {
        return key.startsWith("nav.") || COLOR_NAMES.contains(key);
    }

    // Editors that replace colors with each preset store a single, complete theme snapshot.
    private boolean inPalette(String key) {
        return separatePalette && isColor(key);
    }

    public Bundle snapshot(boolean colors) {
        Bundle copy = new Bundle();
        for (String key : values.keySet()) {
            if (inPalette(key) == colors) put(copy, key, values.get(key));
        }
        return copy;
    }

    public String namedPreset(boolean colors) {
        return baseline.getString(colors ? "paletteName" : "motionName");
    }

    public boolean hasBaselineKey(String key) {
        return baseline.containsKey(key);
    }

    public int baselineInt(String key) {
        return baseline.getInt(key);
    }

    public Object baselineValue(String key) {
        return baseline.get(key);
    }

    public void clearBaseline(boolean colors) {
        for (String key : new HashSet<>(baseline.keySet())) {
            if ((inPalette(key) || key.equals("paletteName")) == colors) baseline.remove(key);
        }
    }

    public void replaceValues(Bundle next) {
        values = next;
    }

    Bundle copyValues() {
        return new Bundle(values);
    }

    public void captureBaseline(boolean colors, String name) {
        clearBaseline(colors);
        baseline.putAll(snapshot(colors));
        if (name != null) baseline.putString(colors ? "paletteName" : "motionName", name);
    }

    public boolean isEmpty() {
        return values.isEmpty();
    }

    public float get(String key, float initial) {
        return values.getFloat(key, initial);
    }

    public int color(String key, int initial) {
        return values.getInt(key, initial);
    }

    public boolean changed(String key) {
        return values.containsKey(key);
    }

    public void set(String key, float value) {
        values.putFloat(key, value);
    }

    public void setColor(String key, int argb) {
        values.putInt(key, argb);
    }

    public void setInt(String key, int value) {
        values.putInt(key, value);
    }

    public void remove(String key) {
        values.remove(key);
    }

    public boolean resetKeys(Set<String> keys, boolean accessories) {
        boolean touched = false;
        for (String key : keys) {
            if (values.containsKey(key) || baseline.containsKey(key)) {
                touched = true;
                break;
            }
        }
        if (!touched) return false;
        for (String key : keys) {
            values.remove(key);
            put(values, key, baseline.get(key));
        }
        if (!accessories) values.remove("preset");
        if (baseline.containsKey("preset") && matchesMotionBaseline()) {
            values.putInt("preset", baseline.getInt("preset"));
        }
        return true;
    }

    public boolean matchesMotionBaseline() {
        Set<String> keys = new HashSet<>(baseline.keySet());
        keys.addAll(values.keySet());
        for (String key : keys) {
            if (key.equals("preset") || key.equals("paletteName") || inPalette(key)) continue;
            if (!Objects.equals(baseline.get(key), values.get(key))) return false;
        }
        return true;
    }

    public float number(ThemeKey key, ThemeBinding<?> binding, float defaultRailHeight) {
        float initial = key == ThemeKey.RAIL_HEIGHT ? defaultRailHeight : binding.meta(key).initial();
        return get(key.name(), initial);
    }

    public EaseSpec ease(String id, EaseSpec base) {
        return new EaseSpec(
                get(id + "X1", base.x1()),
                get(id + "Y1", base.y1()),
                get(id + "X2", base.x2()),
                get(id + "Y2", base.y2()));
    }

    /** Keep sibling dock stops and tone thresholds ordered while dragging a single slider. */
    public float constrain(String key, float value, ThemeBinding<?> binding, float defaultRailHeight) {
        return switch (key) {
            case "LOW" -> Math.min(value, number(ThemeKey.MIDDLE, binding, defaultRailHeight) - 1);
            case "MIDDLE" -> Math.max(number(ThemeKey.LOW, binding, defaultRailHeight) + 1,
                    Math.min(value, number(ThemeKey.HIGH, binding, defaultRailHeight) - 1));
            case "HIGH" -> Math.max(value, Math.max(
                    number(ThemeKey.MIN_HEIGHT, binding, defaultRailHeight),
                    number(ThemeKey.MIDDLE, binding, defaultRailHeight) + 1));
            case "MIN_HEIGHT" -> Math.min(value, number(ThemeKey.HIGH, binding, defaultRailHeight));
            case "INK_ENTER" -> Math.min(value, number(ThemeKey.SHADE_ENTER, binding, defaultRailHeight));
            case "SHADE_ENTER" -> Math.max(number(ThemeKey.INK_ENTER, binding, defaultRailHeight),
                    Math.min(value, number(ThemeKey.LIGHT_RETURN, binding, defaultRailHeight) - 1));
            case "LIGHT_RETURN" -> Math.max(value, number(ThemeKey.SHADE_ENTER, binding, defaultRailHeight) + 1);
            default -> value;
        };
    }
}
