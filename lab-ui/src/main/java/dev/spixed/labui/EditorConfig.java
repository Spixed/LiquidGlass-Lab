package dev.spixed.labui;

import android.graphics.Color;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.BiConsumer;

/** Explicit configuration describing how a demo configures the shared editor without subclass flags. */
public final class EditorConfig {
    public final String heading;
    public final float defaultRailHeight;
    public final String[] presetNames;
    public final int leadingPresetIndex;
    public final int lightFaceColor;
    public final int darkFaceColor;
    public final int panelCornerDp;
    public final int panelTopPaddingDp;
    public final int panelBottomPaddingDp;
    public final int presetMarginHorizontalDp;
    public final int presetMarginTopDp;
    public final int presetMarginBottomDp;
    public final boolean wideCategoryTabs;
    public final boolean preservePaletteOnPresetChange;
    public final boolean trackPresetBaseline;
    public final boolean revealEditorOnExpand;
    public final boolean useGroupedSubTabs;
    public final boolean singleSpringSelector;
    public final boolean showToneEase;
    public final boolean includeAccessorySection;
    public final boolean includePrismColors;
    public final Set<ThemeKey> hiddenKeys;
    public final Set<String> externalMaterialSections;
    public final Set<String> previewVisibleSections;
    public final BiConsumer<Integer, LabState> presetApplier;

    private EditorConfig(Builder b) {
        heading = b.heading;
        defaultRailHeight = b.defaultRailHeight;
        presetNames = b.presetNames.clone();
        leadingPresetIndex = b.leadingPresetIndex;
        lightFaceColor = b.lightFaceColor;
        darkFaceColor = b.darkFaceColor;
        panelCornerDp = b.panelCornerDp;
        panelTopPaddingDp = b.panelTopPaddingDp;
        panelBottomPaddingDp = b.panelBottomPaddingDp;
        presetMarginHorizontalDp = b.presetMarginHorizontalDp;
        presetMarginTopDp = b.presetMarginTopDp;
        presetMarginBottomDp = b.presetMarginBottomDp;
        wideCategoryTabs = b.wideCategoryTabs;
        preservePaletteOnPresetChange = b.preservePaletteOnPresetChange;
        trackPresetBaseline = b.trackPresetBaseline;
        revealEditorOnExpand = b.revealEditorOnExpand;
        useGroupedSubTabs = b.useGroupedSubTabs;
        singleSpringSelector = b.singleSpringSelector;
        showToneEase = b.showToneEase;
        includeAccessorySection = b.includeAccessorySection;
        includePrismColors = b.includePrismColors;
        hiddenKeys = b.hiddenKeys.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(b.hiddenKeys));
        externalMaterialSections = Set.copyOf(b.externalMaterialSections);
        previewVisibleSections = Set.copyOf(b.previewVisibleSections);
        presetApplier = b.presetApplier;
    }

    public static Builder builder(String heading, float defaultRailHeight, String... presetNames) {
        return new Builder(heading, defaultRailHeight, presetNames);
    }

    public static final class Builder {
        private final String heading;
        private final float defaultRailHeight;
        private final String[] presetNames;
        private int leadingPresetIndex = -1;
        private int lightFaceColor = Color.WHITE;
        private int darkFaceColor = 0xff202c38;
        private int panelCornerDp = 20;
        private int panelTopPaddingDp = 8;
        private int panelBottomPaddingDp = 12;
        private int presetMarginHorizontalDp = 2;
        private int presetMarginTopDp = 4;
        private int presetMarginBottomDp = 9;
        private boolean wideCategoryTabs;
        private boolean preservePaletteOnPresetChange = true;
        private boolean trackPresetBaseline = true;
        private boolean revealEditorOnExpand = true;
        private boolean useGroupedSubTabs = true;
        private boolean singleSpringSelector = true;
        private boolean showToneEase;
        private boolean includeAccessorySection;
        private boolean includePrismColors;
        private Set<ThemeKey> hiddenKeys = EnumSet.noneOf(ThemeKey.class);
        private Set<String> externalMaterialSections = Set.of();
        private Set<String> previewVisibleSections = Set.of();
        private BiConsumer<Integer, LabState> presetApplier = (index, state) -> { };

        private Builder(String heading, float defaultRailHeight, String... presetNames) {
            this.heading = heading;
            this.defaultRailHeight = defaultRailHeight;
            this.presetNames = presetNames;
        }

        public Builder leadingPresetIndex(int index) { leadingPresetIndex = index; return this; }
        public Builder faceColors(int light, int dark) { lightFaceColor = light; darkFaceColor = dark; return this; }
        public Builder panelChrome(int cornerDp, int topPaddingDp, int bottomPaddingDp) {
            panelCornerDp = cornerDp;
            panelTopPaddingDp = topPaddingDp;
            panelBottomPaddingDp = bottomPaddingDp;
            return this;
        }
        public Builder presetMargins(int horizontalDp, int topDp, int bottomDp) {
            presetMarginHorizontalDp = horizontalDp;
            presetMarginTopDp = topDp;
            presetMarginBottomDp = bottomDp;
            return this;
        }
        public Builder wideCategoryTabs(boolean value) { wideCategoryTabs = value; return this; }
        public Builder preservePaletteOnPresetChange(boolean value) { preservePaletteOnPresetChange = value; return this; }
        public Builder trackPresetBaseline(boolean value) { trackPresetBaseline = value; return this; }
        public Builder revealEditorOnExpand(boolean value) { revealEditorOnExpand = value; return this; }
        public Builder useGroupedSubTabs(boolean value) { useGroupedSubTabs = value; return this; }
        public Builder singleSpringSelector(boolean value) { singleSpringSelector = value; return this; }
        public Builder showToneEase(boolean value) { showToneEase = value; return this; }
        public Builder includeAccessorySection(boolean value) { includeAccessorySection = value; return this; }
        public Builder includePrismColors(boolean value) { includePrismColors = value; return this; }
        public Builder hiddenKeys(ThemeKey... keys) {
            hiddenKeys = EnumSet.noneOf(ThemeKey.class);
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
        public Builder presetApplier(BiConsumer<Integer, LabState> applier) { presetApplier = applier; return this; }
        public EditorConfig build() { return new EditorConfig(this); }
    }
}
