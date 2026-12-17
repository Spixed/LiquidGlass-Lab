package dev.spixed.atelier;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;

import dev.spixed.labui.EditorConfig;
import dev.spixed.labui.LabControls;
import dev.spixed.labui.LabState;
import dev.spixed.motion.ComponentTheme;
import dev.spixed.motion.MotionTheme;

/** Motion Lab editor configuration and dynamics presets. */
final class AtelierLab extends LabControls<ComponentTheme> {
    AtelierLab(Activity host, Bundle state, Runnable update) {
        super(host, state, update, new AtelierThemeBinding(), config());
    }

    private static EditorConfig config() {
        return EditorConfig.builder("动效预设", 52, "轻快", "柔缓", "稳重", "弹性", "明快")
                .leadingPresetIndex(4)
                .faceColors(Color.WHITE, 0xff202c38)
                .panelChrome(20, 8, 12)
                .presetMargins(2, 4, 9)
                .wideCategoryTabs(false)
                .preservePaletteOnPresetChange(true)
                .trackPresetBaseline(true)
                .revealEditorOnExpand(true)
                .useGroupedSubTabs(true)
                .singleSpringSelector(true)
                .showToneEase(false)
                .includeAccessorySection(false)
                .includePrismColors(false)
                .presetApplier(AtelierLab::applyPreset)
                .build();
    }

    private static void applyPreset(int index, LabState state) {
        if (index == 4) {
            state.set("RAIL_HEIGHT", 52);
            state.set("SWELL", 8);
            state.set("NAV_ZOOM", .08f);
            state.set("LABEL_ZOOM", .04f);
            state.set("FOLLOW", .14f);
            state.set("OUTER_CORNER", 16);
            state.set("LENS_CORNER", 12);
            state.set("ICON_SIZE", 20);
            state.set("PRESS_GROWTH", 7);
            state.set("EDGE_LIFT", 1);
            state.set("TRACK_WIDTH", 6);
            state.set("PRESSED_WIDTH", 10);
            state.set("STRETCH", .15f);
            state.set("strength", .6f);
            for (MotionTheme.Role role : MotionTheme.Role.values()) {
                float omega = switch (role) {
                    case PRESS, DROP -> 28;
                    case DIRECT, DRAG, NAV_DRAG -> 32;
                    case EXPAND, COLLAPSE -> 21;
                    default -> 24;
                };
                float damping = switch (role) {
                    case PRESS, DROP -> .85f;
                    case EXPAND, COLLAPSE -> .96f;
                    case REVEAL -> 1f;
                    default -> .91f;
                };
                state.set(role + ".w", omega);
                state.set(role + ".z", damping);
            }
            return;
        }
        state.set("speed", new float[]{1.24f, .74f, .94f, 1.08f}[index]);
        state.set("strength", new float[]{1.1f, .72f, .55f, 1.38f}[index]);
        state.set("SWELL", new int[]{14, 11, 8, 21}[index]);
        state.set("OUTER_CORNER", new int[]{17, 26, 12, 21}[index]);
        state.set("LENS_CORNER", new int[]{14, 23, 9, 18}[index]);
        state.set("PRESS_GROWTH", new int[]{14, 11, 8, 20}[index]);
        for (MotionTheme.Role role : MotionTheme.Role.values()) {
            float damping = (float) role.base.zeta();
            float zeta = switch (index) {
                case 0 -> damping * .92f;
                case 1 -> Math.min(1, damping + .14f);
                case 2 -> .97f;
                default -> Math.max(.25f, damping * .72f);
            };
            state.set(role + ".z", zeta);
        }
    }
}
