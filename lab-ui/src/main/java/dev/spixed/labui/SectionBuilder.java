package dev.spixed.labui;

import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import dev.spixed.labui.EditorConfig.Feature;

/** Populates section pages: grouped sub-tabs, flat inline-sample pages, spring controls, and accessory colors. */
final class SectionBuilder<T> {
    private final UiKit ui;
    private final LabState state;
    private final EditorConfig config;
    private final ThemeBinding<T> binding;
    private final ControlRows<T> rows;
    private final SamplePreviews<T> samples;

    SectionBuilder(UiKit ui, LabState state, EditorConfig config, ThemeBinding<T> binding,
                   ControlRows<T> rows, SamplePreviews<T> samples) {
        this.ui = ui;
        this.state = state;
        this.config = config;
        this.binding = binding;
        this.rows = rows;
        this.samples = samples;
    }

    View buildSectionKeys(ThemeSection section, String activeGroup, int part, IntConsumer onSelectPart,
                          LinearLayout fields, Set<String> pageKeys, FrameLayout overlayHost,
                          Supplier<T> theme, int face, int text, int detail, int accent,
                          Function<String, Drawable> menuIcon) {
        if (config.has(Feature.GROUPED_SUB_TABS)) {
            buildGroupedFields(section, part, onSelectPart, fields, pageKeys, text, detail, accent);
            return null;
        }
        View sampleControl;
        if (section == ThemeSection.SLIDER) {
            sampleControl = binding.createSampleSlider(ui.host(), accent, text);
        } else if (section == ThemeSection.DROPS) {
            sampleControl = binding.createSampleDrops(ui.host(), accent, text);
        } else {
            sampleControl = samples.build(activeGroup, overlayHost, theme, face, text, accent, detail, menuIcon);
        }
        if (sampleControl != null) {
            sampleControl.setContentDescription("交互预览");
            fields.addView(sampleControl, -1, -2);
            binding.applyTheme(sampleControl, theme.get(), null, null);
        }
        for (ThemeKey key : ThemeKey.values()) {
            if (key.section != section || config.hiddenKeys.contains(key)) continue;
            addNumericField(fields, pageKeys, text, detail, accent, key);
        }
        return sampleControl;
    }

    void buildMotionSection(int part, IntConsumer onSelectPart, LinearLayout fields, Set<String> pageKeys,
                            FrameLayout overlayHost, Supplier<T> theme, int face, int text, int detail, int accent,
                            Function<String, Drawable> menuIcon) {
        rows.addSlider(fields, pageKeys, text, detail, accent,
                "speed", "整体速度", 1, .5f, 1.6f, .01f, "×",
                "按比例加快所有弹簧，也缩短滑杆按压时间。各场景的 ω 会乘以这个值。", false);
        rows.addSlider(fields, pageKeys, text, detail, accent,
                "strength", "初速度力度", 1, 0, 2, .01f, "×",
                "放大按下、松开和甩动注入的速度。设为 0 时仍能靠弹簧回到目标。", false);
        SpringRole[] roles = SpringRole.values();
        boolean singleRole = config.has(Feature.SINGLE_SPRING_SELECTOR);
        if (singleRole) {
            TextView scene = ui.label("调节场景  ·  " + roles[part].label + "   ▾", 14, accent);
            scene.setGravity(Gravity.CENTER);
            scene.setBackground(ui.shape((text & 0xffffff) | 0x0e000000, 12));
            scene.setOnClickListener(v -> {
                List<MenuEntry> entries = new ArrayList<>();
                for (int i = 0; i < roles.length; i++) {
                    int index = i;
                    String label = roles[index].label;
                    entries.add(new MenuEntry(label, menuIcon.apply(label), part == index, () -> onSelectPart.accept(index)));
                }
                binding.showMenu(overlayHost, theme.get(), face, text, accent, v, entries);
            });
            fields.addView(scene, -1, ui.dp(48));
        }
        for (SpringRole role : roles) {
            if (singleRole && role.ordinal() != part) continue;
            String effect = ParameterHelp.motion(role);
            rows.addSlider(fields, pageKeys, text, detail, accent,
                    role.omegaKey, role.label + " · ω", (float) binding.baseOmega(role), 6, 48, .5f, "rad/s",
                    effect + "。角频率越大，响应越快。", false);
            rows.addSlider(fields, pageKeys, text, detail, accent,
                    role.zetaKey, role.label + " · ζ", (float) binding.baseZeta(role), .2f, 1, .01f, "",
                    effect + "。阻尼比越大，来回摆动越弱。", false);
        }
    }

    void buildAccessoryFields(LinearLayout fields, Set<String> pageKeys, int text, int detail) {
        ui.explain(fields, "输入八位 AARRGGBB。前两位表示不透明度，00 全透，FF 全遮。", detail);
        for (ThemeColor token : ThemeColor.values()) {
            if (!config.has(Feature.PRISM_COLORS) && token.isPrismOnly()) continue;
            if (config.has(Feature.PRISM_COLORS) && token == ThemeColor.DESTRUCTIVE) continue;
            rows.addColorField(fields, pageKeys, text, detail,
                    token.name(), ParameterHelp.colorTitle(token), binding.defaultColor(token), ParameterHelp.color(token));
        }
    }

    /** Keep each adjustment page short enough to reach its tabs in one swipe. */
    private void buildGroupedFields(ThemeSection section, int part, IntConsumer onSelectPart,
                                    LinearLayout fields, Set<String> pageKeys, int text, int detail, int accent) {
        Map<String, ThemeKey[]> pages = subPages(section);
        if (pages.isEmpty()) {
            for (ThemeKey key : ThemeKey.values()) {
                if (key.section == section && !config.hiddenKeys.contains(key)) {
                    addNumericField(fields, pageKeys, text, detail, accent, key);
                }
            }
            return;
        }
        String[] titles = pages.keySet().toArray(new String[0]);
        int active = addTabs(fields, titles, part, onSelectPart, detail, accent);
        for (ThemeKey key : pages.get(titles[active])) {
            if (!config.hiddenKeys.contains(key)) addNumericField(fields, pageKeys, text, detail, accent, key);
        }
    }

    int addTabs(LinearLayout fields, String[] titles, int part, IntConsumer onSelectPart, int detail, int accent) {
        int active = Math.max(0, Math.min(part, titles.length - 1));
        LinearLayout tabs = ui.row();
        for (int i = 0; i < titles.length; i++) {
            int index = i;
            TextView tab = ui.link(titles[i], i == active ? accent : detail, () -> onSelectPart.accept(index));
            tab.setSelected(i == active);
            if (i == active) tab.setBackground(ui.shape((accent & 0xffffff) | 0x16000000, 12));
            tabs.addView(tab, ui.weight(48));
        }
        fields.addView(tabs);
        return active;
    }

    private void addNumericField(LinearLayout fields, Set<String> pageKeys, int text, int detail, int accent, ThemeKey key) {
        KeyMeta meta = binding.meta(key);
        rows.addSlider(fields, pageKeys, text, detail, accent,
                key.name(), ParameterHelp.title(key),
                state.number(key, binding, config.defaultRailHeight),
                meta.min(), meta.max(), meta.step(), meta.unit(),
                ParameterHelp.effect(key), false);
    }

    private static Map<String, ThemeKey[]> subPages(ThemeSection section) {
        Map<String, ThemeKey[]> pages = new LinkedHashMap<>();
        switch (section) {
            case RAIL -> {
                pages.put("外形", new ThemeKey[]{ThemeKey.RAIL_HEIGHT, ThemeKey.ITEM_WIDTH, ThemeKey.OUTER_CORNER, ThemeKey.LENS_CORNER});
                pages.put("导航", new ThemeKey[]{ThemeKey.NAV_SIZE, ThemeKey.ICON_SIZE, ThemeKey.ICON_PADDING, ThemeKey.INSET, ThemeKey.NAV_ZOOM});
                pages.put("分段", new ThemeKey[]{ThemeKey.LABEL_SIZE, ThemeKey.SEGMENT_GAP, ThemeKey.LABEL_ZOOM});
                pages.put("跟手", new ThemeKey[]{ThemeKey.SWELL, ThemeKey.FOLLOW});
            }
            case SLIDER -> {
                pages.put("轨道", new ThemeKey[]{ThemeKey.SLIDER_HEIGHT, ThemeKey.TRACK_INSET, ThemeKey.TRACK_WIDTH, ThemeKey.PRESSED_WIDTH});
                pages.put("圆钮", new ThemeKey[]{ThemeKey.THUMB_RADIUS, ThemeKey.THUMB_GROWTH, ThemeKey.THUMB_SHADOW, ThemeKey.PRESS_MS});
                pages.put("吸附", new ThemeKey[]{ThemeKey.SNAP, ThemeKey.HAPTIC, ThemeKey.MARK_RADIUS, ThemeKey.MARK_HIDE});
            }
            case MENU -> {
                pages.put("位置", new ThemeKey[]{ThemeKey.FLYOUT_WIDTH, ThemeKey.FLYOUT_MARGIN, ThemeKey.FLYOUT_ANCHOR});
                pages.put("外形", new ThemeKey[]{ThemeKey.FLYOUT_PADDING, ThemeKey.FLYOUT_ELEVATION, ThemeKey.FLYOUT_CORNER});
            }
            case FORM -> {
                pages.put("尺寸", new ThemeKey[]{ThemeKey.FORM_MAX_WIDTH, ThemeKey.FORM_MAX_HEIGHT, ThemeKey.FORM_PADDING, ThemeKey.FORM_TOP_PADDING, ThemeKey.FORM_BOTTOM_PADDING});
                pages.put("标题", new ThemeKey[]{ThemeKey.FORM_TITLE, ThemeKey.FORM_GROUP_TEXT, ThemeKey.FORM_GROUP_GAP});
            }
            case OPTION -> {
                pages.put("外形", new ThemeKey[]{ThemeKey.OPTION_HEIGHT, ThemeKey.OPTION_TEXT, ThemeKey.OPTION_CORNER});
                pages.put("间距", new ThemeKey[]{ThemeKey.OPTION_ICON, ThemeKey.OPTION_ICON_GAP, ThemeKey.OPTION_PADDING});
            }
            case FEEDBACK -> {
                pages.put("提示条", new ThemeKey[]{ThemeKey.NOTICE_TEXT, ThemeKey.NOTICE_MAX_WIDTH, ThemeKey.NOTICE_CORNER, ThemeKey.NOTICE_TIMEOUT});
                pages.put("间距", new ThemeKey[]{ThemeKey.NOTICE_PADDING_X, ThemeKey.NOTICE_PADDING_Y, ThemeKey.NOTICE_MARGIN, ThemeKey.NOTICE_BOTTOM});
            }
            case DOCK -> {
                pages.put("高度", new ThemeKey[]{ThemeKey.LOW, ThemeKey.MIDDLE, ThemeKey.HIGH, ThemeKey.MIN_HEIGHT});
                pages.put("外形", new ThemeKey[]{ThemeKey.TOP_GAP, ThemeKey.DOCK_CORNER, ThemeKey.TOP_PADDING});
                pages.put("把手", new ThemeKey[]{ThemeKey.GRIP_HEIGHT, ThemeKey.GRIP_WIDTH, ThemeKey.BAR_HEIGHT, ThemeKey.GRIP_OFFSET});
                pages.put("拖动", new ThemeKey[]{ThemeKey.PROJECTION, ThemeKey.VELOCITY, ThemeKey.SHADE_GAIN});
            }
            default -> { }
        }
        return pages;
    }
}
