package dev.spixed.smoke

import dev.spixed.atelier.ComponentTheme as SolidTheme
import dev.spixed.atelier.MotionTheme as SolidMotion
import dev.spixed.atelier.ktx.componentTheme as solidTheme
import dev.spixed.atelier.ktx.motionTheme as solidMotion
import dev.spixed.atelier.ktx.with
import dev.spixed.prism.ComponentTheme
import dev.spixed.prism.ComponentTheme.Key
import dev.spixed.prism.MotionSpec
import dev.spixed.prism.MotionTheme
import dev.spixed.prism.ktx.componentTheme
import dev.spixed.prism.ktx.motionTheme
import dev.spixed.prism.ktx.with
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {
    private fun compareSolid(expected: SolidTheme, actual: SolidTheme) {
        for (key in SolidTheme.Key.values()) {
            assertEquals(key.name, expected[key], actual[key], 0f)
        }
        for (color in SolidTheme.Color.values()) {
            assertEquals(color.name, expected.color(color), actual.color(color))
        }
        assertEquals(expected.pressEase(), actual.pressEase())
        assertEquals(expected.toneEase(), actual.toneEase())
        assertEquals(expected.motion().strength(), actual.motion().strength(), 0.0)
        for (role in SolidMotion.Role.values()) {
            assertEquals(role.name, expected.motion().spec(role), actual.motion().spec(role))
        }
    }

    private fun comparePrism(expected: ComponentTheme, actual: ComponentTheme) {
        for (key in Key.values()) {
            assertEquals(key.name, expected[key], actual[key], 0f)
        }
        for (color in ComponentTheme.Color.values()) {
            assertEquals(color.name, expected.color(color), actual.color(color))
        }
        assertEquals(expected.pressEase(), actual.pressEase())
        assertEquals(expected.toneEase(), actual.toneEase())
        assertEquals(expected.motion().strength(), actual.motion().strength(), 0.0)
        for (role in MotionTheme.Role.values()) {
            assertEquals(role.name, expected.motion().spec(role), actual.motion().spec(role))
        }
    }

    @Test fun emptyBlocksUseEachLibraryDefaults() {
        compareSolid(SolidTheme.defaults(), solidTheme {})
        comparePrism(ComponentTheme.defaults(), componentTheme {})
        val solid = solidMotion {}
        val prism = motionTheme {}
        assertEquals(SolidMotion.defaults().strength(), solid.strength(), 0.0)
        assertEquals(MotionTheme.defaults().strength(), prism.strength(), 0.0)
        for (role in SolidMotion.Role.values()) assertEquals(role.base, solid.spec(role))
        for (role in MotionTheme.Role.values()) assertEquals(role.base, prism.spec(role))
    }

    @Test fun numericAndColorMetadataAreAvailableFromKotlin() {
        val defaults = ComponentTheme.defaults()
        for (key in Key.values()) {
            assertTrue(key.initial in key.min..key.max)
            assertTrue(key.step > 0f && key.unit.isNotEmpty())
            assertTrue(key.section in ComponentTheme.Section.values())
            assertEquals(key.initial, defaults[key], 0f)
        }
        for (key in ComponentTheme.Color.values()) assertEquals(key.initial, defaults.color(key))
        assertTrue(ComponentTheme.Section.FADE.isPrismOnly())
        assertTrue(ComponentTheme.Section.TONE.isPrismOnly())
        assertTrue(ComponentTheme.isPrismOnly(ComponentTheme.Section.FADE))
        assertTrue(Key.TOP_BLUR.isPrismOnly())
        assertTrue(Key.EDGE_WIDTH.isMotionOnly())
        assertTrue(ComponentTheme.Color.GLOW.isPrismOnly())
        val ease: ComponentTheme.Ease = defaults.pressEase()
        assertEquals(ease, ComponentTheme.Ease(ease.x1(), ease.y1(), ease.x2(), ease.y2()))
        val clearProfile: dev.spixed.prism.Optics.Profile? = dev.spixed.prism.Optics.clear(0).profile()
        assertEquals(null, clearProfile)
    }

    @Test fun motionBuilderAndDslProduceTheSameSnapshot() {
        val expected = SolidTheme.builder()
            .set(SolidTheme.Key.RAIL_HEIGHT, 68f)
            .color(SolidTheme.Color.GRIP, 0xAA46657A.toInt())
            .pressEase(SolidTheme.Ease(.3f, 0f, .2f, 1f))
            .toneEase(SolidTheme.Ease(.2f, .5f, .6f, 1f))
            .motion(builderMotion()).build()
        val ui = solidTheme {
            set(SolidTheme.Key.RAIL_HEIGHT, 68f)
            color(SolidTheme.Color.GRIP, 0xAA46657A.toInt())
            pressEase(SolidTheme.Ease(.3f, 0f, .2f, 1f))
            toneEase(SolidTheme.Ease(.2f, .5f, .6f, 1f))
            motion(dslMotion())
        }
        compareSolid(expected, ui)
        val updated = ui.with { set(SolidTheme.Key.MIDDLE, 320f) }
        assertNotSame(ui, updated)
        compareSolid(solidTheme(ui) { set(SolidTheme.Key.MIDDLE, 320f) }, updated)
        compareSolid(expected.toBuilder().set(SolidTheme.Key.MIDDLE, 320f).build(), updated)
        compareSolid(expected, ui)
    }

    @Test fun prismBuilderAndDslPreserveTheBaseAcrossCopies() {
        val feel = MotionTheme.builder().scale { it * 1.1 }
            .scale(MotionTheme.Role.DRAG) { minOf(32.0, it) }
            .override(MotionTheme.Role.SELECT, 18.0, .8)
            .override(MotionTheme.Role.EXPAND, MotionSpec(17.0, .88))
            .strength(.9).build()
        val expected = ComponentTheme.builder().motion(feel)
            .set(Key.RAIL_HEIGHT, 68f).set(Key.OUTER_CORNER, 24f)
            .set(Key.LENS_CORNER, 20f).set(Key.MIDDLE, 320f)
            .color(ComponentTheme.Color.TOP_DAY, 0x70D5FAFA)
            .color(ComponentTheme.Color.TOP_NIGHT, 0x88213441.toInt())
            .pressEase(ComponentTheme.Ease(.3f, 0f, .2f, 1f))
            .toneEase(ComponentTheme.Ease(.25f, .5f, .6f, 1f)).build()
        val ui = glassComponents()
        comparePrism(expected, ui)
        comparePrism(expected, ui.toBuilder().build())
        val compact = ui.with { set(Key.RAIL_HEIGHT, 48f) }
        assertNotSame(ui, compact)
        comparePrism(componentTheme(ui) { set(Key.RAIL_HEIGHT, 48f) }, compact)
        comparePrism(expected.toBuilder().set(Key.RAIL_HEIGHT, 48f).build(), compact)
        comparePrism(expected, ui)
    }

    @Test fun invalidInputsReachJavaValidation() {
        assertThrows(IllegalArgumentException::class.java) { solidMotion { scale(Double.NaN) } }
        assertThrows(IllegalArgumentException::class.java) { motionTheme { strength(2.1) } }
        assertThrows(IllegalArgumentException::class.java) { MotionSpec(18.0, Double.POSITIVE_INFINITY) }
        assertThrows(IllegalArgumentException::class.java) {
            solidTheme { set(SolidTheme.Key.RAIL_HEIGHT, Float.NaN) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            componentTheme {
                set(Key.MIDDLE, 300f)
                set(Key.LOW, 300f)
            }
        }
        assertThrows(NullPointerException::class.java) {
            val builder = ComponentTheme.builder()
            val method = ComponentTheme.Builder::class.java.getMethod("motion", MotionTheme::class.java)
            try {
                method.invoke(builder, null)
            } catch (e: java.lang.reflect.InvocationTargetException) {
                throw e.cause ?: e
            }
        }
    }
}
