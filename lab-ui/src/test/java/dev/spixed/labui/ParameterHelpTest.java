package dev.spixed.labui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

import org.junit.Test;

public class ParameterHelpTest {
    private static void assertText(String field, String value) {
        assertNotNull(field, value);
        assertFalse(field, value.isBlank());
    }

    @Test public void everyNumericKeyHasATitleAndEffect() {
        for (ThemeKey key : ThemeKey.values()) {
            assertText(key + " title", ParameterHelp.title(key));
            assertText(key + " effect", ParameterHelp.effect(key));
        }
    }

    @Test public void everyColorHasATitleAndHelp() {
        for (ThemeColor color : ThemeColor.values()) {
            assertText(color + " title", ParameterHelp.colorTitle(color));
            assertText(color + " help", ParameterHelp.color(color));
        }
    }

    @Test public void everySpringRoleHasALabelAndMotionHelp() {
        for (SpringRole role : SpringRole.values()) {
            assertText(role + " label", role.label);
            assertText(role + " motion", ParameterHelp.motion(role));
        }
    }
}
