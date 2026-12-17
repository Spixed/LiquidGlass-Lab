package dev.spixed.smoke

import dev.spixed.prism.GlassStyle
import dev.spixed.prism.GlassTuning
import dev.spixed.prism.GlassTuning.CurveId
import dev.spixed.prism.GlassTuning.Group
import dev.spixed.prism.GlassTuning.Param
import dev.spixed.prism.Optics
import dev.spixed.prism.ktx.glassTuning
import java.util.function.DoubleUnaryOperator

// Both paths are compiled in main so compileDebugKotlin alone exercises Java interop.
internal fun builderTuning(): GlassTuning = GlassTuning.builder()
    .exponent(1.6)
    .override(Param.LIGHT_ANGLE, 210f)
    .override(Param.RIM_PIXELS, 4.5f)
    .scale(Group.RADIUS, 1.15f)
    .scale(Group.ALPHA) { t: Float, base: Float -> base * (1f - .1f * t) }
    .scale(CurveId.RADIUS_SMALL_LIQUID, GlassTuning.ScaleFunction { t, base -> base + t })
    .warp(Group.RADIUS) { t -> t * t }
    .warp(CurveId.PREVIEW_DEPTH, DoubleUnaryOperator { t -> t * t })
    .curve(CurveId.RADIUS_SMALL_LIQUID, 6f, 2f, -.4f)
    .color(GlassTuning.Color.PRIMARY, 0xFFD2F5F9.toInt())
    .build()

internal fun dslTuning(): GlassTuning = glassTuning {
    exponent(1.6)
    override(Param.LIGHT_ANGLE, 210f)
    override(Param.RIM_PIXELS, 4.5f)
    scale(Group.RADIUS, 1.15f)
    scale(Group.ALPHA) { t, base -> base * (1f - .1f * t) }
    scale(CurveId.RADIUS_SMALL_LIQUID) { t, base -> base + t }
    warp(Group.RADIUS) { it * it }
    warp(CurveId.PREVIEW_DEPTH) { it * it }
    curve(CurveId.RADIUS_SMALL_LIQUID, 6f, 2f, -.4f)
    color(GlassTuning.Color.PRIMARY, 0xFFD2F5F9.toInt())
}

internal fun buttonOptics(tuning: GlassTuning): Optics {
    val style = GlassStyle(60, false, true, false)
    val optics: Optics = style.forRole(GlassStyle.Role.BUTTON, tuning)
    val profile: Optics.Profile = requireNotNull(optics.profile())
    val depth: Float = profile.depth()
    check(depth.isFinite())
    return optics
}

// Public record constructors and accessors, including the profile-less overload.
internal fun copyOptics(source: Optics): Optics {
    val p = source.profile() ?: return Optics(
        source.tint(), source.blur(), source.shoulder(), source.bend(), source.dispersion(),
        source.saturation(), source.shine(), source.shadow(), source.focusRamp()
    )
    val profile = Optics.Profile(
        p.sampling(), p.depth(), p.refraction(), p.thickness(), p.angle(), p.rimPixels(),
        p.spread(), p.base(), p.glaze(), p.blend(), p.continuous()
    )
    return Optics(
        source.tint(), source.blur(), source.shoulder(), source.bend(), source.dispersion(),
        source.saturation(), source.shine(), source.shadow(), source.focusRamp(), profile
    )
}
