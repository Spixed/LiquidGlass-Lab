package dev.spixed.atelier.lab;

import android.content.SharedPreferences;
import android.graphics.Color;

/** The four editable colors are the sun, distant layer, accent and foreground. */
record Ink(String name, int paper, int sun, int bright, int mid, int deep) {
    // Saved indices belong to the user. Append new palettes before the custom slot.
    static final int BAY = 4;
    static final Ink[] SETS = {
            new Ink("落日橘", 0xffffce9e, 0xfffffae9, 0xffff774c, 0xffc33e38, 0xff322637),
            new Ink("海松绿", 0xffbde6d4, 0xfffff5bd, 0xff44ba9b, 0xff137b76, 0xff102f3c),
            new Ink("鸢尾紫", 0xffd5cdff, 0xffffeee1, 0xffa388fe, 0xff704ac3, 0xff28204e),
            new Ink("晴空蓝", 0xffbddffd, 0xffffec97, 0xff5d9afa, 0xff335aca, 0xff162750),
            new Ink("晴湾", 0xffd5e8ef, 0xffffdfa7, 0xff82b7c4, 0xff376d88, 0xff203e58)
    };
    static final int CUSTOM = SETS.length;

    static Ink load(SharedPreferences prefs) {
        if (!prefs.contains("customMid")) return null;
        Ink base = SETS[BAY];
        int bright = prefs.getInt("customBright", base.bright);
        return new Ink("自选", prefs.getInt("customPaper", mix(Color.WHITE, bright, .32f)),
                prefs.getInt("customSun", base.sun), bright, prefs.getInt("customMid", base.mid),
                prefs.getInt("customDeep", base.deep));
    }

    void save(SharedPreferences prefs) {
        prefs.edit().putInt("customPaper", paper).putInt("customSun", sun).putInt("customBright", bright)
                .putInt("customMid", mid).putInt("customDeep", deep).putInt("color", CUSTOM).apply();
    }

    int[] swatches() { return new int[]{sun, bright, mid, deep}; }

    Ink asDraft() { return new Ink("自选", paper, sun, bright, mid, deep); }

    static Ink custom(int sun, int bright, int mid, int deep) {
        return new Ink("自选", mix(Color.WHITE, bright, .32f), sun, bright, mid, deep);
    }

    Ink withColor(int slot, int rgb) {
        int[] colors = swatches();
        colors[slot] = rgb | Color.BLACK;
        int background = slot == 1 ? mix(Color.WHITE, colors[1], .32f) : paper;
        return new Ink("自选", background, colors[0], colors[1], colors[2], colors[3]);
    }

    /** Average hues on the color wheel. A pinned sun constrains the scale from the opposite end. */
    Ink suggest(int slot, int pinned, boolean complementary) {
        int[] colors = swatches();
        int keep = pinned | (1 << slot);
        float[] hsv = new float[3];
        float offset = complementary ? 180 : 32;
        double x = 0, y = 0;
        float saturation = 0;
        for (int i = 0; i < colors.length; i++) {
            if ((keep & (1 << i)) == 0) continue;
            Color.colorToHSV(colors[i], hsv);
            double angle = Math.toRadians(hsv[0] - (i == 0 ? offset : 0));
            x += hsv[1] * Math.cos(angle);
            y += hsv[1] * Math.sin(angle);
            saturation += hsv[1];
        }
        float hue = Math.hypot(x, y) < .03 ? 203 : (float) Math.toDegrees(Math.atan2(y, x));
        float sat = Math.max(.24f, Math.min(.74f, saturation / Integer.bitCount(keep)));
        if ((keep & 1) == 0) colors[0] = tone(hue + offset, .20f + .24f * sat, 1);
        if ((keep & 2) == 0) colors[1] = tone(hue - 9, .10f + .45f * sat, .81f);
        if ((keep & 4) == 0) colors[2] = tone(hue, .27f + .54f * sat, .54f);
        if ((keep & 8) == 0) colors[3] = tone(hue + 7, .29f + .46f * sat, .30f);
        return custom(colors[0], colors[1], colors[2], colors[3]);
    }

    private static int tone(float hue, float saturation, float value) {
        return Color.HSVToColor(new float[]{(hue + 360) % 360, saturation, value});
    }

    static int mix(int from, int to, float fraction) {
        return Color.rgb(Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * fraction),
                Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * fraction),
                Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * fraction));
    }

    static float contrast(int a, int b) {
        float x = Color.luminance(a) + .05f;
        float y = Color.luminance(b) + .05f;
        return Math.max(x, y) / Math.min(x, y);
    }

    // Keep the user's original swatches intact. Adjust only the ink used to draw controls.
    static int legible(int ink, int background) {
        if (contrast(ink, background) >= 4.5f) return ink;
        int end = Color.luminance(background) > .179f ? Color.BLACK : Color.WHITE;
        for (int i = 1; i < 16; i++) {
            int candidate = mix(ink, end, i / 16f);
            if (contrast(candidate, background) >= 4.5f) return candidate;
        }
        return end;
    }
}
