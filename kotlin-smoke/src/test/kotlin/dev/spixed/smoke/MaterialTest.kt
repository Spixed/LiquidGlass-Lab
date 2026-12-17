package dev.spixed.smoke

import dev.spixed.prism.GlassStyle
import dev.spixed.prism.GlassTuning
import dev.spixed.prism.GlassTuning.CurveId
import dev.spixed.prism.GlassTuning.Group
import dev.spixed.prism.GlassTuning.Param
import dev.spixed.prism.Optics
import dev.spixed.prism.ktx.glassTuning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MaterialTest {
    @Test fun defaultsMatchImplicitAndExplicitOverloads() {
        val empty = glassTuning {}
        val defaults = GlassTuning.defaults()
        for (key in GlassTuning.Color.values()) {
            val argb: Int = key.argb
            assertEquals(argb, empty.color(key))
            assertEquals(defaults.color(key), empty.color(key))
        }
        for (param in Param.values()) {
            assertTrue(param.group in Group.values())
            assertTrue(param.max > 0f)
        }
        for (id in CurveId.values()) {
            assertTrue(id.start in id.end..id.param.max)
            assertTrue(id.gain in -1f..1f)
        }
        val style = GlassStyle(60, false, true, false)
        assertEquals(style, GlassStyle(style.percent(), style.dark(), style.immersive(), style.frosted()))
        for (role in GlassStyle.Role.values()) {
            assertEquals(style.forRole(role, defaults), style.forRole(role, empty))
            assertEquals(style.forRole(role), style.forRole(role, empty))
            assertEquals(style.forRole(role, .5f), style.forRole(role, .5f, empty))
        }
        assertEquals(style.raised(true), style.raised(true, empty))
        assertEquals(style.raised(false, .5f), style.raised(false, .5f, empty))
        assertEquals(style.swatch(2f), style.swatch(2f, empty))
        assertEquals(style.graduated(), style.graduated(empty))
    }

    @Test fun customTuningMatchesBuilderAcrossRolesAndBothEndpoints() {
        val expected = builderTuning()
        val actual = dslTuning()
        assertEquals(0xFFD2F5F9.toInt(), actual.color(GlassTuning.Color.PRIMARY))
        for (percent in listOf(0, 60, 100)) {
            val style = GlassStyle(percent, false, true, false)
            for (role in GlassStyle.Role.values()) {
                assertEquals(style.forRole(role, expected), style.forRole(role, actual))
            }
            assertEquals(style.swatch(3f, expected), style.swatch(3f, actual))
            assertEquals(style.raised(true, expected), style.raised(true, actual))
        }
        val optics = buttonOptics(actual)
        val profile = requireNotNull(optics.profile())
        assertEquals(210f, profile.angle(), 0f)
        assertEquals(4.5f, profile.rimPixels(), 0f)
        assertEquals(optics, copyOptics(optics))
    }

    @Test fun opticsWithoutProfilesRoundTripThroughTheShortConstructor() {
        for (optics in listOf(Optics.clear(0), Optics.frost(0, 8f), Optics.graduated(4f))) {
            assertNull(optics.profile())
            assertEquals(optics, copyOptics(optics))
        }
    }

    @Test fun invalidRulesFailAtConstructionOrEvaluationAsInJava() {
        assertThrows(IllegalArgumentException::class.java) {
            glassTuning { override(Param.LIGHT_ANGLE, 361f) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            glassTuning { curve(CurveId.RADIUS_SMALL_LIQUID, 6f, 2f, -1.1f) }
        }
        val invalidWarp = glassTuning { warp(Group.RADIUS) { Double.NaN } }
        assertThrows(IllegalArgumentException::class.java) { buttonOptics(invalidWarp) }
        val invalidScale = glassTuning { scale(Group.ALPHA) { _, _ -> Float.POSITIVE_INFINITY } }
        assertThrows(IllegalArgumentException::class.java) { buttonOptics(invalidScale) }
    }
}
