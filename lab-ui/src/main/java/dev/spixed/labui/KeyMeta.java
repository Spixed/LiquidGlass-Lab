package dev.spixed.labui;

/** Numeric range, default, editor increment and unit metadata for a ThemeKey. */
public record KeyMeta(float initial, float min, float max, float step, String unit) { }
