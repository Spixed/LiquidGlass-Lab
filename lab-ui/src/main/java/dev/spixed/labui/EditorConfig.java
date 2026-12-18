package dev.spixed.labui;

import android.graphics.Color;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

/** Immutable configuration for one demo's editor. */
public final class EditorConfig {
    record FaceColors(int light, int dark) { }
    record PanelChrome(int cornerDp, int topPaddingDp, int bottomPaddingDp) { }
    record PresetMargins(int horizontalDp, int topDp, int bottomDp) { }

    record Presets(List<String> names, int leadingIndex, boolean preservePalette, boolean trackBaseline,
                   BiConsumer<Integer, LabState> applier) {
        String nameAt(int index) {
            return index >= 0 && index < names.size() ? names.get(index) : null;
        }
    }

    enum Feature {
        WIDE_CATEGORY_TABS, REVEAL_ON_EXPAND, GROUPED_SUB_TABS, SINGLE_SPRING_SELECTOR,
        TONE_EASE, ACCESSORY_SECTION, PRISM_COLORS
    }

    final String heading;
    final float defaultRailHeight;
    final FaceColors faceColors;
    final PanelChrome panel;
    final PresetMargins presetMargins;
    final Presets presets;
    private final EnumSet<Feature> features;
    final Set<ThemeKey> hiddenKeys;
    final Set<String> externalMaterialSections;
    final Set<String> previewVisibleSections;

    private EditorConfig(Builder b) {
        heading = b.heading;
        defaultRailHeight = b.defaultRailHeight;
        faceColors = b.faceColors;
        panel = b.panel;
        presetMargins = b.presetMargins;
        presets = new Presets(b.presetNames, b.leadingPresetIndex, b.preservePaletteOnPresetChange,
                b.trackPresetBaseline, b.presetApplier);
        features = b.features.clone();
        hiddenKeys = Set.copyOf(b.hiddenKeys);
        externalMaterialSections = b.externalMaterialSections;
        previewVisibleSections = b.previewVisibleSections;
    }

    boolean has(Feature feature) {
        return features.contains(feature);
    }

    public static Builder builder(String heading, float defaultRailHeight, String... presetNames) {
        return new Builder(heading, defaultRailHeight, presetNames);
    }

    public static final class Builder {
        private final String heading;
        private final float defaultRailHeight;
        private final List<String> presetNames;
        private int leadingPresetIndex = -1;
        private FaceColors faceColors = new FaceColors(Color.WHITE, 0xff202c38);
        private PanelChrome panel = new PanelChrome(20, 8, 12);
        private PresetMargins presetMargins = new PresetMargins(2, 4, 9);
        private boolean preservePaletteOnPresetChange = true;
        private boolean trackPresetBaseline = true;
        private final EnumSet<Feature> features = EnumSet.of(Feature.REVEAL_ON_EXPAND,
                Feature.GROUPED_SUB_TABS, Feature.SINGLE_SPRING_SELECTOR);
        private final EnumSet<ThemeKey> hiddenKeys = EnumSet.noneOf(ThemeKey.class);
        private Set<String> externalMaterialSections = Set.of();
        private Set<String> previewVisibleSections = Set.of();
        private BiConsumer<Integer, LabState> presetApplier = (index, state) -> { };

        private Builder(String heading, float defaultRailHeight, String... presetNames) {
            this.heading = heading;
            this.defaultRailHeight = defaultRailHeight;
            this.presetNames = List.of(presetNames);
        }

        public Builder faceColors(int light, int dark) {
            faceColors = new FaceColors(light, dark);
            return this;
        }

        public Builder panelChrome(int cornerDp, int topPaddingDp, int bottomPaddingDp) {
            panel = new PanelChrome(cornerDp, topPaddingDp, bottomPaddingDp);
            return this;
        }

        public Builder presetMargins(int horizontalDp, int topDp, int bottomDp) {
            presetMargins = new PresetMargins(horizontalDp, topDp, bottomDp);
            return this;
        }

        public Builder leadingPresetIndex(int index) { leadingPresetIndex = index; return this; }
        public Builder preservePaletteOnPresetChange(boolean value) { preservePaletteOnPresetChange = value; return this; }
        public Builder trackPresetBaseline(boolean value) { trackPresetBaseline = value; return this; }
        public Builder presetApplier(BiConsumer<Integer, LabState> applier) { presetApplier = applier; return this; }

        private Builder feature(Feature feature, boolean enabled) {
            if (enabled) features.add(feature);
            else features.remove(feature);
            return this;
        }

        public Builder wideCategoryTabs(boolean value) { return feature(Feature.WIDE_CATEGORY_TABS, value); }
        public Builder revealEditorOnExpand(boolean value) { return feature(Feature.REVEAL_ON_EXPAND, value); }
        public Builder useGroupedSubTabs(boolean value) { return feature(Feature.GROUPED_SUB_TABS, value); }
        public Builder singleSpringSelector(boolean value) { return feature(Feature.SINGLE_SPRING_SELECTOR, value); }
        public Builder showToneEase(boolean value) { return feature(Feature.TONE_EASE, value); }
        public Builder includeAccessorySection(boolean value) { return feature(Feature.ACCESSORY_SECTION, value); }
        public Builder includePrismColors(boolean value) { return feature(Feature.PRISM_COLORS, value); }

        public Builder hiddenKeys(ThemeKey... keys) {
            hiddenKeys.clear();
            Collections.addAll(hiddenKeys, keys);
            return this;
        }

        public Builder externalMaterialSections(String... names) {
            externalMaterialSections = Set.of(names);
            return this;
        }

        public Builder previewVisibleSections(String... names) {
            previewVisibleSections = Set.of(names);
            return this;
        }

        public EditorConfig build() { return new EditorConfig(this); }
    }
}
