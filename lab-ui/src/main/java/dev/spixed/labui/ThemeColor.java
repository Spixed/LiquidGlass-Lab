package dev.spixed.labui;

/** Color tokens mirrored from ComponentTheme.Color. */
public enum ThemeColor {
    THUMB(false),
    THUMB_EDGE(false),
    MARK(false),
    GRIP(false),
    GLOW(true),
    TOP_DAY(true),
    TOP_NIGHT(true),
    BOTTOM_DAY(true),
    BOTTOM_NIGHT(true),
    FLYOUT_VEIL(false),
    FIELD_SURFACE(false),
    FIELD_TEXT_COLOR(false),
    FIELD_ACCENT(false),
    NOTICE_SURFACE(false),
    NOTICE_TEXT_COLOR(false),
    DESTRUCTIVE(false);

    private final boolean prismOnly;

    ThemeColor(boolean prismOnly) {
        this.prismOnly = prismOnly;
    }

    public boolean isPrismOnly() {
        return prismOnly;
    }
}
