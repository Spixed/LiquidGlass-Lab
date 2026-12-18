package dev.spixed.lakestudio;

import android.app.Activity;
import android.os.Bundle;

import dev.spixed.labui.EditorConfig;
import dev.spixed.labui.LabControls;
import dev.spixed.labui.LabState;
import dev.spixed.labui.ThemeKey;
import dev.spixed.labui.ThemeSection;
import dev.spixed.prism.ComponentTheme;
import dev.spixed.prism.GlassStyle;
import dev.spixed.prism.GlassTuning;
import dev.spixed.prism.GlassTuning.CurveId;
import dev.spixed.prism.GlassTuning.Group;
import dev.spixed.prism.Optics;

import static dev.spixed.prism.GlassTuning.Color.*;
import static dev.spixed.prism.GlassTuning.Param.*;

/** Material controls use the public tuning pipeline. Unedited channels follow their own roles. */
final class StudioLab extends LabControls<ComponentTheme> {
    // The first four indices are persisted by existing installations.
    private static final int ORIGINAL = 4;
    private static final String NAV_DAY = "nav.selected.day";
    private static final String NAV_NIGHT = "nav.selected.night";

    StudioLab(Activity host, Bundle state, Runnable update) {
        super(host, state, update, new StudioThemeBinding(), config());
        var preferences = host.getPreferences(Activity.MODE_PRIVATE);
        if (!preferences.getBoolean("styleInitialized", false)) {
            startWithPreset(ORIGINAL);
            preferences.edit().putBoolean("styleInitialized", true).apply();
        }
    }

    private static EditorConfig config() {
        return EditorConfig.builder("主题预设", 56, "清透", "柔雾", "琥珀", "夜阑", "原色")
                .leadingPresetIndex(ORIGINAL)
                .faceColors(0xfff6fafc, 0xff202b37)
                .panelChrome(22, 10, 14)
                .presetMargins(2, 4, 6)
                .preservePaletteOnPresetChange(false)
                .showToneEase(true)
                .includeAccessorySection(true)
                .includePrismColors(true)
                .hiddenKeys(ThemeKey.EDGE_WIDTH, ThemeKey.EDGE_LIFT)
                .externalMaterialSections("光学", "玻璃色")
                .presetApplier(StudioLab::applyPreset)
                .build();
    }

    private static void applyPreset(int index, LabState state) {
        if (index == ORIGINAL) {
            state.setColor(PRIMARY.name(), 0xfff7f7f7);
            state.setColor(SURFACE.name(), 0xfff7f7f7);
            state.setColor(ACCENT.name(), 0xff256fff);
            state.setColor(NIGHT.name(), 0xff000000);
            state.setColor(NIGHT_ACCENT.name(), 0xff3d7fff);
            state.setColor(GLAZE.name(), 0x19ffffff);
            state.setColor(NIGHT_GLAZE.name(), 0x4c787878);
            state.setColor(RAISED.name(), 0x1af7f7f7);
            state.setColor(FOG.name(), 0x66f2f3f6);
            state.setColor(NIGHT_FOG.name(), 0x66000000);
            state.setColor(PREVIEW.name(), 0x3f999999);
            state.setColor(NAV_DAY, 0xff065bea);
            state.setColor(NAV_NIGHT, 0xff43c8ff);
            state.setColor(ComponentTheme.Color.GLOW.name(), 0xffffffff);
            state.setColor(ComponentTheme.Color.TOP_DAY.name(), 0x5cf2f3f6);
            state.setColor(ComponentTheme.Color.TOP_NIGHT.name(), 0x66000000);
            state.setColor(ComponentTheme.Color.BOTTOM_DAY.name(), 0x80f2f3f6);
            state.setColor(ComponentTheme.Color.BOTTOM_NIGHT.name(), 0x80000000);
            state.set("alpha", 1.2f);
            state.set(SATURATION.name(), 1.2f);
            state.set(SHINE.name(), .9f);
            state.set(RIM_PIXELS.name(), 5);
            state.set(LIGHT_ANGLE.name(), 235);
            state.set(SPREAD.name(), .2f);
            return;
        }
        state.set("speed", new float[]{1.16f, .86f, .92f, 1.02f}[index]);
        state.set("strength", new float[]{1.1f, .8f, 1, .95f}[index]);
        state.set("RAIL_HEIGHT", new int[]{52, 58, 64, 60}[index]);
        state.set("OUTER_CORNER", new int[]{36, 22, 26, 20}[index]);
        state.set("LENS_CORNER", new int[]{34, 19, 23, 17}[index]);
        state.set("radius", new float[]{.64f, 1.55f, 1.22f, 1.08f}[index]);
        state.set("alpha", new float[]{.74f, 1.18f, .9f, 1.25f}[index]);
        state.set(REFRACTION.name(), new float[]{.38f, .04f, .32f, .25f}[index]);
        state.set(THICKNESS.name(), new float[]{.52f, .81f, .91f, .74f}[index]);
        state.set(RIM_PIXELS.name(), new float[]{2.5f, 3, 6, 4}[index]);
        state.set(LIGHT_ANGLE.name(), new int[]{320, 280, 30, 150}[index]);
        state.set(SATURATION.name(), new float[]{1.4f, .82f, 1.5f, 1.18f}[index]);
        state.set(SHADOW.name(), new float[]{.06f, .08f, .3f, .22f}[index]);
        state.setColor(PRIMARY.name(), new int[]{0xffd6f8ff, 0xfff1e9ff, 0xffffe5bc, 0xff8798bc}[index]);
        state.setColor(SURFACE.name(), new int[]{0xffc4edfa, 0xffe5e1fc, 0xffefcc99, 0xff7183ab}[index]);
        state.setColor(ACCENT.name(), new int[]{0xff047596, 0xff734f91, 0xff97450e, 0xff333e8d}[index]);
        state.setColor(NIGHT_ACCENT.name(), new int[]{0xff377f99, 0xff835d95, 0xff984a14, 0xff454698}[index]);
        state.setColor(GLAZE.name(), new int[]{0x12c9fbff, 0x32eedcff, 0x30ffb957, 0x423a4866}[index]);
        state.setColor(NIGHT_GLAZE.name(), new int[]{0x443c95ab, 0x554e4066, 0x65bc7529, 0x993e487e}[index]);
    }

    int navigationAccent(boolean dark) {
        return dark ? color(NAV_NIGHT, 0xff89e5fa) : color(NAV_DAY, color(ACCENT.name(), ACCENT.argb));
    }

    @Override protected void validateMaterial() {
        tuning();
    }

    GlassTuning tuning() {
        GlassTuning.Builder b = GlassTuning.builder().exponent(get("exponent", 1.5f))
                .scale(GlassTuning.Group.RADIUS, get("radius", 1))
                .scale(GlassTuning.Group.ALPHA, get("alpha", 1));
        float radiusPower = get("radiusPower", 1);
        float alphaPower = get("alphaPower", 1);
        if (radiusPower != 1) b.warp(Group.RADIUS, t -> Math.pow(t, radiusPower));
        if (alphaPower != 1) b.warp(Group.ALPHA, t -> Math.pow(t, alphaPower));
        CurveId small = CurveId.RADIUS_SMALL_LIQUID;
        if (changed("gain")) b.curve(small, small.start, small.end, get("gain", small.gain));
        float bend = get("curve", 0);
        if (bend != 0) b.scale(small, (t, base) -> base * (1 + bend * t));
        for (GlassTuning.Param key : GlassTuning.Param.values()) {
            if (changed(key.name())) b.override(key, get(key.name(), 0));
        }
        for (GlassTuning.Color token : GlassTuning.Color.values()) {
            if (changed(token.name())) b.color(token, color(token.name(), token.argb));
        }
        return b.build();
    }

    @Override protected void addSections() {
        section("光学", this::optics);
        section("玻璃色", this::colors);
        super.addSections();
        section("渐隐", () -> sectionKeys(ThemeSection.FADE));
        section("取色", () -> sectionKeys(ThemeSection.TONE));
    }

    @Override protected String previewKind(String group, int part) {
        if (group.equals("玻璃色") && part == 3) return "导航";
        return super.previewKind(group, part);
    }

    private void optics() {
        Optics button = new GlassStyle(60, false, true, false).forRole(GlassStyle.Role.BUTTON);
        switch (subTabs("基础", "进度", "光影", "折射")) {
            case 0 -> basicOptics(button);
            case 1 -> progressCurves();
            case 2 -> lighting(button);
            case 3 -> refraction(button.profile());
        }
    }

    private void basicOptics(Optics button) {
        slider("radius", "模糊半径", 1, 0, 2, .01f, "×",
                "放大按钮、栏和卡片的背景模糊。固定半径优先于这个倍率。");
        slider("alpha", "遮罩浓度", 1, 0, 2, .01f, "×",
                "调大后底色更实，透出的背景更少。固定遮罩优先于这个倍率。");
        explain("下面各项默认随材质变化。移动滑杆会固定数值，点「解除」即可恢复自动计算。");
        fixed(RADIUS, "固定半径", button.blur(), .5f, "dp",
                "统一按钮、栏和卡片的模糊，越大越朦胧。优先于半径倍率、幂次和曲线。");
        fixed(ALPHA, "固定遮罩", button.tint() >>> 24, 1, "",
                "统一普通材质、按压浮层和渐变雾色的覆盖度。0 全透，255 全遮，优先于倍率和幂次。");
        fixed(PREVIEW_PIXELS, "预览半径", CurveId.PREVIEW_RADIUS.start, 1, "px",
                "只影响本页下方的「桌面材质预设」。越大越模糊，样片会自动调整采样比例。");
        fixed(BLUR, "渐变模糊", 5, .5f, "dp",
                "影响「动效」页的渐变模糊照片。调大后下方更模糊，按住照片可看原图。");
    }

    private void progressCurves() {
        slider("radiusPower", "半径进度幂次", 1, .25f, 4, .05f, "",
                "调大后模糊消退得更晚。试着来回调整透明度，首尾两档保持原值。");
        slider("alphaPower", "遮罩进度幂次", 1, .25f, 4, .05f, "",
                "调大后，中等透明度下的底色更浓。固定遮罩时由固定值决定。");
        slider("exponent", "速率指数", 1.5f, .25f, 4, .05f, "",
                "改变透明度中段的变化节奏，影响半径、遮罩和样片。调大时偏离直线的幅度先增后减。");
        slider("gain", "小型液态 · 曲线增益", CurveId.RADIUS_SMALL_LIQUID.gain, -1, 1, .01f, "",
                "正值让液态按钮和栏更早变清晰，负值让模糊保持更久。两端半径保持原值。");
        slider("curve", "小型液态 · 末端增益", 0, -.8f, .8f, .01f, "",
                "透明度越接近 100%，这项作用越强。正值增加小型液态控件的模糊，负值减少。");
    }

    private void lighting(Optics button) {
        Optics.Profile profile = button.profile();
        fixed(LIGHT_ANGLE, "光源方向", profile.angle(), 1, "°",
                "让边缘亮带随光源顺时针旋转。0° 指向右侧，90° 指向下方。");
        fixed(RIM_PIXELS, "高光宽度", profile.rimPixels(), .25f, "px",
                "调大后亮带向玻璃内部加宽。设为 0 时关闭边缘高光。");
        fixed(SPREAD, "高光扩散", profile.spread(), .01f, "",
                "这是发亮的角度门槛。调大后亮带更集中，调小后光沿边缘铺得更开。");
        fixed(SATURATION, "饱和度", button.saturation(), .01f, "",
                "控制玻璃下的背景彩度。0 为灰度，1 保留原彩度，大于 1 更鲜艳。");
        fixed(SHINE, "光泽", button.shine(), .01f, "",
                "调大后边缘反光更亮，亮带宽度由高光宽度控制。");
        fixed(SHADOW, "投影", button.shadow(), .01f, "",
                "增强玻璃外缘下方的阴影，调大更有悬浮感。");
    }

    private void refraction(Optics.Profile profile) {
        fixed(DEPTH, "深度", profile.depth(), .01f, "",
                "调大后折射光线走得更远，边缘的背景偏移更明显。需要开启折射。");
        fixed(REFRACTION, "折射", profile.refraction(), .01f, "",
                "超过 0.1 后，数值越大，玻璃边缘的背景弯折越强。也会覆盖磨砂材质。");
        fixed(THICKNESS, "厚度", profile.thickness(), .01f, "",
                "扩大从边缘向内发生弯折的区域，直到达到透镜半径上限。");
    }

    private void fixed(GlassTuning.Param channel, String title, float initial, float step, String unit, String help) {
        fixedSlider(channel.name(), title, initial, channel.max, step, unit, help);
    }

    private void colors() {
        int page = subTabs("底色", "叠色", "雾色", "导航色");
        explain(page == 0 ? "输入八位 AARRGGBB。底色浓度由光学页的遮罩控制。"
                : "输入八位 AARRGGBB。前两位表示不透明度，00 全透，FF 全遮。");
        if (page == 3) {
            colorField(NAV_DAY, "浅色选中", navigationAccent(false), "浅色背景上选中的导航图标和文字。");
            colorField(NAV_NIGHT, "深色选中", navigationAccent(true), "深色背景上选中的导航图标和文字。");
            return;
        }
        String[] names = {"主色", "面板", "强调色", "深色表面", "深色强调", "罩色", "深色罩色", "浮层", "雾色", "深色雾色", "预览"};
        for (GlassTuning.Color token : GlassTuning.Color.values()) {
            int group = switch (token) {
                case PRIMARY, SURFACE, ACCENT, NIGHT, NIGHT_ACCENT -> 0;
                case GLAZE, NIGHT_GLAZE, RAISED -> 1;
                case FOG, NIGHT_FOG, PREVIEW -> 2;
            };
            if (page != group) continue;
            String help = switch (token) {
                case PRIMARY -> "浅色按钮、分段栏和导航栏的底色。";
                case SURFACE -> "浅色卡片和停靠面板的底色。";
                case ACCENT -> "浅色模式的重点按钮和透明度滑杆的进度色。";
                case NIGHT -> "深色模式下普通控件、卡片和面板的底色。";
                case NIGHT_ACCENT -> "深色模式的重点按钮和透明度滑杆的进度色。";
                case GLAZE -> "浅色玻璃叠加的第二层颜色。提高不透明度会加强染色。";
                case NIGHT_GLAZE -> "深色玻璃的柔光层。提高不透明度会加强明暗和色调变化。";
                case RAISED -> "按住底栏或分段栏时，浮起的选中块的颜色。";
                case FOG -> "浅色模式下「动效」页渐变模糊照片的雾色。";
                case NIGHT_FOG -> "深色模式下「动效」页渐变模糊照片的雾色。";
                case PREVIEW -> "本页下方「桌面材质预设」的柔光叠色。";
            };
            colorField(token.name(), names[token.ordinal()], token.argb, help);
        }
    }
}
