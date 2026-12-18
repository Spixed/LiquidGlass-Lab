package dev.spixed.labui;

/** Spring roles mirrored from MotionTheme.Role. */
public enum SpringRole {
    PRESS("按压"),
    DIRECT("直接拖动"),
    DROP("液滴"),
    SELECT("选项切换"),
    DRAG("分段拖动"),
    NAV_DRAG("导航拖动"),
    NAV_WIDTH("导航横向"),
    NAV_HEIGHT("导航纵向"),
    REVEAL("浮层显现"),
    STRETCH("横向拉伸"),
    SQUEEZE("纵向收缩"),
    EXPAND("面板展开"),
    COLLAPSE("面板收起");

    public final String label;
    final String omegaKey;
    final String zetaKey;

    SpringRole(String label) {
        this.label = label;
        omegaKey = name() + ".w";
        zetaKey = name() + ".z";
    }
}
