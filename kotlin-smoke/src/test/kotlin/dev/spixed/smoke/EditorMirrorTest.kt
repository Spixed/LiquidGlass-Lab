package dev.spixed.smoke

import dev.spixed.labui.SpringRole
import dev.spixed.labui.ThemeColor
import dev.spixed.labui.ThemeKey
import dev.spixed.labui.ThemeSection
import dev.spixed.atelier.ComponentTheme as SolidTheme
import dev.spixed.atelier.MotionTheme as SolidMotion
import dev.spixed.prism.ComponentTheme as PrismTheme
import dev.spixed.prism.MotionTheme as PrismMotion
import org.junit.Assert.assertEquals
import org.junit.Test

class EditorMirrorTest {
    private fun assertNames(
        mirror: String,
        editor: Array<out Enum<*>>,
        motion: Array<out Enum<*>>,
        prism: Array<out Enum<*>>
    ) {
        val actual = editor.map { it.name }.toSet()
        for ((core, values) in listOf("motion" to motion, "prism" to prism)) {
            val expected = values.map { it.name }.toSet()
            assertEquals("lab-ui $mirror vs $core, missing ${expected - actual}, extra ${actual - expected}", expected, actual)
        }
    }

    @Test fun numericKeysMatchBothCoresAndBelongToTheSameSections() {
        assertNames("ThemeKey", ThemeKey.values(), SolidTheme.Key.values(), PrismTheme.Key.values())
        for (key in ThemeKey.values()) {
            val motion = SolidTheme.Key.valueOf(key.name)
            val prism = PrismTheme.Key.valueOf(key.name)
            val motionOnly = key == ThemeKey.EDGE_WIDTH || key == ThemeKey.EDGE_LIFT || key.section == ThemeSection.GESTURE
            assertEquals(key.name, motion.section.name, key.section.name)
            assertEquals(key.name, prism.section.name, key.section.name)
            assertEquals(key.name, motion.isPrismOnly(), key.section.isPrismOnly())
            assertEquals(key.name, prism.isPrismOnly(), key.section.isPrismOnly())
            assertEquals(key.name, motionOnly, motion.isMotionOnly())
            assertEquals(key.name, motionOnly, prism.isMotionOnly())
        }
    }

    @Test fun colorsMatchBothCoresIncludingPrismVisibility() {
        assertNames("ThemeColor", ThemeColor.values(), SolidTheme.Color.values(), PrismTheme.Color.values())
        for (color in ThemeColor.values()) {
            assertEquals(color.name, SolidTheme.Color.valueOf(color.name).isPrismOnly(), color.isPrismOnly())
            assertEquals(color.name, PrismTheme.Color.valueOf(color.name).isPrismOnly(), color.isPrismOnly())
        }
    }

    @Test fun sectionsMatchBothCoresIncludingPrismVisibility() {
        assertNames("ThemeSection", ThemeSection.values(), SolidTheme.Section.values(), PrismTheme.Section.values())
        for (section in ThemeSection.values()) {
            assertEquals(section.name, SolidTheme.Section.valueOf(section.name).isPrismOnly(), section.isPrismOnly())
            assertEquals(section.name, PrismTheme.Section.valueOf(section.name).isPrismOnly(), section.isPrismOnly())
        }
    }

    @Test fun springRolesMatchBothCores() {
        assertNames("SpringRole", SpringRole.values(), SolidMotion.Role.values(), PrismMotion.Role.values())
    }
}
