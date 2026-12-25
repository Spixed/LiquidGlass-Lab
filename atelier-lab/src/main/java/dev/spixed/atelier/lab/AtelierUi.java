package dev.spixed.atelier.lab;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import dev.spixed.atelier.lab.Mark.Kind;
import dev.spixed.atelier.ChoiceRail;
import dev.spixed.atelier.LensButton;

/** Palette tokens and view builders shared by AtelierActivity and its page/dock helpers. */
final class AtelierUi {
    final Activity host;
    final float dp;
    Ink ink;
    int text, quiet, face, canvas, track, accent, edge;

    AtelierUi(Activity host) {
        this.host = host;
        this.dp = host.getResources().getDisplayMetrics().density;
    }

    void updatePalette(Ink activeInk, boolean dark) {
        ink = activeInk;
        text = dark ? 0xffeef4f8 : 0xff1c2d3b;
        quiet = dark ? 0xffbac9d5 : 0xff526575;
        canvas = dark ? 0xff141c25 : 0xfff3f6f8;
        face = dark ? 0xff202c38 : 0xffffffff;
        track = dark ? 0xff394956 : 0xffe3eaee;
        edge = dark ? 0xff0e151c : 0xffdce4eb;
        accent = Ink.legible(dark ? ink.bright() : ink.mid(), dark ? face : canvas);
    }

    static int formBackground(int face) {
        return android.graphics.Color.luminance(face) < .18f ? 0xff171e27 : 0xffedeff3;
    }

    int[] navigationDefaults(int colorIndex, boolean dark, AtelierLab lab) {
        int family = colorIndex == Ink.CUSTOM
                ? lab.color("nav.family", host.getPreferences(Activity.MODE_PRIVATE).getInt("lastPalette", Ink.BAY))
                : colorIndex;
        if (family == Ink.BAY) {
            int raised = Ink.mix(face, accent, dark ? .34f : .32f);
            return new int[]{face, Ink.mix(face, accent, dark ? .18f : .14f), raised, quiet, Ink.legible(accent, raised)};
        }
        int lift = switch (family) {
            case 0 -> 0xffe0663c;
            case 1 -> 0xff1a9c81;
            case 2 -> 0xff9977ea;
            case 3 -> 0xff5289e5;
            default -> ink.bright();
        };
        int background = dark ? face : ink.deep();
        int selected = dark ? ink.deep() : 0xff10121d;
        return new int[]{background, ink.paper(), dark ? ink.sun() : lift,
                Ink.legible(dark ? text : 0xfffaf7ed, background), Ink.legible(selected, ink.paper())};
    }

    void styleNavigation(ChoiceRail rail, int colorIndex, boolean dark, AtelierLab lab) {
        int[] colors = navigationDefaults(colorIndex, dark, lab);
        String prefix = dark ? "nav.dark." : "nav.light.";
        for (int i = 0; i < colors.length; i++) colors[i] = lab.color(prefix + i, colors[i]);
        rail.colors(colors[0], colors[0], edge);
        rail.palette(colors[3], colors[4], colors[1], colors[2]);
    }

    GradientDrawable shape(int fill, int radiusDp) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fill);
        bg.setCornerRadius(px(radiusDp));
        return bg;
    }

    TextView action(String name, Runnable run) {
        TextView item = label(name, 14, accent);
        item.setGravity(Gravity.CENTER);
        item.setOnClickListener(v -> run.run());
        return item;
    }

    LensButton circle(Kind icon, int fill, int foreground, String name) {
        LensButton button = new LensButton(host);
        button.colors(fill, ink.bright(), edge);
        button.setContentDescription(name);
        ImageView glyph = new ImageView(host);
        glyph.setImageDrawable(mark(icon, 24, foreground));
        button.addView(glyph, new FrameLayout.LayoutParams(px(24), px(24), Gravity.CENTER));
        return button;
    }

    ChoiceRail choices(int selected, String... options) {
        ChoiceRail choices = new ChoiceRail(host, options);
        choices.select(selected, false);
        styleChoices(choices);
        return choices;
    }

    void styleChoices(ChoiceRail choices) {
        choices.colors(face, face, edge);
        int raised = Ink.mix(accent, text, .12f);
        choices.palette(text, Ink.legible(canvas, accent), accent, raised);
    }

    TextView label(String name, int size, int color) {
        TextView label = new TextView(host);
        label.setText(name);
        label.setTextSize(size);
        label.setTextColor(color);
        label.setIncludeFontPadding(false);
        label.setGravity(Gravity.CENTER_VERTICAL);
        if (size >= 16) label.setTypeface(Typeface.DEFAULT_BOLD);
        return label;
    }

    TextView valueRow(LinearLayout fields, Kind icon, String title, String value) {
        LinearLayout line = row();
        line.setPadding(px(20), 0, px(20), 0);
        TextView caption = label(title, 16, text);
        caption.setCompoundDrawablesWithIntrinsicBounds(mark(icon, 20, accent), null, null, null);
        caption.setCompoundDrawablePadding(px(8));
        line.addView(caption, flex());
        TextView number = label(value, 15, accent);
        number.setTypeface(Typeface.MONOSPACE);
        line.addView(number);
        fields.addView(line, line(WRAP_CONTENT, 4));
        return number;
    }

    LinearLayout column() {
        LinearLayout group = new LinearLayout(host);
        group.setOrientation(LinearLayout.VERTICAL);
        group.setClipChildren(false);
        group.setClipToPadding(false);
        return group;
    }

    LinearLayout row() {
        LinearLayout group = column();
        group.setOrientation(LinearLayout.HORIZONTAL);
        group.setGravity(Gravity.CENTER_VERTICAL);
        return group;
    }

    Mark mark(Kind kind, int size, int color) { return new Mark(kind, px(size), color); }
    int px(float d) { return Math.round(d * dp); }
    LinearLayout.LayoutParams flex() { return new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1); }

    LinearLayout.LayoutParams line(int size, int gap) {
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(MATCH_PARENT, size < 0 ? size : px(size));
        layout.topMargin = px(gap);
        return layout;
    }
}
