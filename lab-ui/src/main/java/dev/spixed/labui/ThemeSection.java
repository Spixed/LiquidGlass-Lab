package dev.spixed.labui;

/** Logical editor sections matching ComponentTheme.Section. */
public enum ThemeSection {
    RAIL(false),
    SLIDER(false),
    DROPS(false),
    BUTTON(false),
    DOCK(false),
    FADE(true),
    TONE(true),
    MENU(false),
    FORM(false),
    OPTION(false),
    FIELD(false),
    FEEDBACK(false),
    CARD(false),
    GESTURE(false);

    private final boolean prismOnly;

    ThemeSection(boolean prismOnly) {
        this.prismOnly = prismOnly;
    }

    public boolean isPrismOnly() {
        return prismOnly;
    }
}
