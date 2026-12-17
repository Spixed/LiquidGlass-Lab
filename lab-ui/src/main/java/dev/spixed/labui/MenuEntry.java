package dev.spixed.labui;

import android.graphics.drawable.Drawable;

/** A single item displayed inside an editor flyout menu. */
public record MenuEntry(String label, Drawable icon, boolean selected, Runnable onSelect) { }
