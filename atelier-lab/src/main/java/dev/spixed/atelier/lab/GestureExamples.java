package dev.spixed.atelier.lab;

import static dev.spixed.atelier.ComponentTheme.Color.*;
import static dev.spixed.atelier.ComponentTheme.Key.*;

import android.app.Activity;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import dev.spixed.atelier.ComponentTheme;
import dev.spixed.atelier.ConfirmSheet;
import dev.spixed.atelier.EdgeDrawer;
import dev.spixed.atelier.EdgeHandle;
import dev.spixed.atelier.LensButton;
import dev.spixed.atelier.OptionRow;
import dev.spixed.atelier.RadialMenu;
import dev.spixed.atelier.SwipePager;
import dev.spixed.atelier.lab.Mark.Kind;

/** The playground and the live parameter editor share the same three-page sample. */
final class GestureExamples {
    private static final String[] TIMES = {"清晨", "午后", "夜晚"};
    private static final Kind[] ICONS = {Kind.FLOWER, Kind.SUN, Kind.MOON};
    private static final Kind[] OPTIONS = {Kind.FLOWER, Kind.SUN, Kind.MOON, Kind.WAVE, Kind.PALETTE, Kind.SPRING,
            Kind.TEMPO, Kind.PLAY, Kind.PHOTO, Kind.VIDEO, Kind.ALBUM, Kind.CANVAS};
    private static final String[] NAMES = {"花朵", "太阳", "月亮", "波浪", "调色板", "弹簧", "时钟", "播放", "照片", "视频", "相册", "画布"};
    private final Kind[] icons = ICONS.clone();
    private final AtelierUi ui;
    private final FrameLayout root;
    private final ComponentTheme theme;
    private final EdgeHandle handle;
    private final SwipePager pages;
    private final SharedPreferences preferences;

    GestureExamples(AtelierUi ui, FrameLayout root, ComponentTheme base) {
        this.ui = ui;
        this.root = root;
        theme = base.toBuilder().color(FIELD_SURFACE, ui.face).color(FIELD_ACCENT, ui.accent)
                .color(FIELD_TEXT_COLOR, ui.text).build();
        preferences = ui.host.getPreferences(Activity.MODE_PRIVATE);
        pages = pager(ui);
        handle = new EdgeHandle(ui.host);
        handle.applyTheme(theme);
        handle.setContentDescription("轻点打开侧栏，向内滑动选择时段，长按移动把手");
        handle.dock(preferences.getBoolean("handleRight", true), preferences.getFloat("handlePosition", .5f));
        handle.onDock(this::save);
        handle.setOnClickListener(v -> drawer());
        handle.onSwipeIn(this::fan);
    }

    private void save(boolean right, float fraction) {
        preferences.edit().putBoolean("handleRight", right).putFloat("handlePosition", fraction).apply();
    }

    void addTo(LinearLayout body) {
        root.addView(handle, -2, -2);
        TextView title = ui.label("横滑翻页 · " + TIMES[0], 16, ui.text);
        pages.onPageChange(i -> title.setText("横滑翻页 · " + TIMES[i]));
        body.addView(title, ui.line(-2, 16));
        body.addView(pages, ui.line(100, 10));
        body.addView(ui.label("轻点边缘细线打开抽屉，向内滑出扇形盘，松手切换时段。长按后拖动可调整位置或换边。", 14, ui.quiet), ui.line(-2, 12));
        LinearLayout actions = ui.row();
        actions.addView(ui.action("打开侧栏", this::drawer), new LinearLayout.LayoutParams(0, ui.px(48), 1));
        actions.addView(ui.action("重置演示", this::reset), new LinearLayout.LayoutParams(0, ui.px(48), 1));
        body.addView(actions, ui.line(-2, 6));
    }

    void removeHandle() { root.removeView(handle); }

    static SwipePager pager(AtelierUi ui) {
        SwipePager pager = new SwipePager(ui.host);
        int[] colors = {ui.ink.paper(), ui.ink.sun(), ui.ink.deep()};
        for (int i = 0; i < TIMES.length; i++) {
            int ink = Ink.legible(ui.ink.deep(), colors[i]);
            TextView label = ui.label(TIMES[i], 16, ink);
            label.setGravity(Gravity.CENTER);
            label.setMinHeight(ui.px(86));
            label.setBackgroundColor(colors[i]);
            label.setCompoundDrawablesWithIntrinsicBounds(null, ui.mark(ICONS[i], 26, ink), null, null);
            label.setCompoundDrawablePadding(ui.px(6));
            pager.addView(label, -1, -1);
        }
        return pager;
    }

    private void reset() {
        ConfirmSheet sheet = new ConfirmSheet(root, theme, "重置演示？", "恢复默认图标，回到清晨，并将把手移回右侧中间。");
        sheet.buttons("保留", "重置");
        sheet.destructive(true);
        sheet.onConfirm(() -> {
            for (int i = 0; i < ICONS.length; i++) updateIcon(i, ICONS[i]);
            pages.setPage(0, true);
            handle.dock(true, .5f);
            save(true, .5f);
        });
        sheet.show();
    }

    private void fan() {
        RadialMenu menu = new RadialMenu(root, theme);
        for (int i = 0; i < TIMES.length; i++) {
            int page = i;
            menu.item(TIMES[i], ui.mark(icons[i], 22, ui.text), () -> pages.setPage(page, true));
        }
        menu.show(handle);
    }

    private void drawer() {
        EdgeDrawer drawer = new EdgeDrawer(root, theme, handle.isRight());
        drawer.setAccessibilityPaneTitle("时段设置");
        for (int i = 0; i < TIMES.length; i++) {
            int index = i;
            LensButton tab = new LensButton(ui.host);
            tab.applyTheme(theme);
            tab.corners(theme.get(OPTION_CORNER));
            tab.travel(theme.get(INSET), theme.get(INSET));
            TextView label = ui.label(TIMES[i], 13, ui.text);
            label.setGravity(Gravity.CENTER);
            tab.addView(label, -1, -1);
            tab.setOnClickListener(v -> {
                pages.setPage(index, true);
                showSettings(drawer, index);
            });
            drawer.rail().addView(tab, -1, ui.px(theme.get(OPTION_HEIGHT)));
        }
        showSettings(drawer, pages.page());
        drawer.show();
    }

    private void showSettings(EdgeDrawer drawer, int page) {
        for (int i = 0; i < TIMES.length; i++) {
            LensButton tab = (LensButton) drawer.rail().getChildAt(i);
            tab.setSelected(i == page);
            tab.colors(i == page ? ui.track : ui.face, ui.track, 0);
        }
        LinearLayout content = drawer.content();
        content.removeAllViews();
        content.addView(ui.label(TIMES[page] + " · 选择图标", 16, ui.text), ui.line(52, 0));
        for (int i = 0; i < OPTIONS.length; i++) {
            Kind icon = OPTIONS[i];
            OptionRow row = new OptionRow(ui.host, NAMES[i], OptionRow.Kind.RADIO);
            row.applyTheme(theme);
            row.palette(ui.text, ui.accent);
            row.icon(ui.mark(icon, 20, ui.text));
            row.setChecked(icons[page] == icon);
            row.setOnClickListener(v -> {
                updateIcon(page, icon);
                for (int j = 0; j < content.getChildCount(); j++) {
                    if (content.getChildAt(j) instanceof OptionRow other) other.setChecked(row == other);
                }
            });
            content.addView(row, -1, -2);
        }
        content.addView(ui.action("收起侧栏", drawer::dismiss), ui.line(48, 4));
    }

    private void updateIcon(int page, Kind icon) {
        icons[page] = icon;
        TextView label = (TextView) pages.getChildAt(page);
        label.setCompoundDrawablesWithIntrinsicBounds(null, ui.mark(icon, 26, label.getCurrentTextColor()), null, null);
    }
}
