package dev.spixed.atelier.lab;

import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.app.Activity;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Arrays;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import dev.spixed.atelier.lab.Mark.Kind;
import dev.spixed.atelier.ChoiceRail;
import dev.spixed.atelier.LensButton;

/** Builds the Style -> Palette section: swatch rail, custom mixer draft, and navigation/accessory cards. */
final class PaletteSection {
    interface Callbacks {
        void onDraftChanged(Ink value);
        void onDraftApplied(Ink custom);
        void onDraftCancelled();
        void onPaletteChosen(int index);
        void onOpenMotionTab();
        void onStartEditSlot(int index);
    }

    private final AtelierUi ui;
    private final AtelierLab lab;
    private final TextView[] chips = new TextView[4];
    private TextView paletteName;

    PaletteSection(AtelierUi ui, AtelierLab lab) {
        this.ui = ui;
        this.lab = lab;
    }

    record BuildResult(Poster poster, ColorMixer mixer) { }

    BuildResult build(LinearLayout styleContent, LinearLayout body, PresetBook book,
                      Ink custom, Ink draft, int colorIndex, boolean dark,
                      int editingSlot, int pinnedColors,
                      TextView heading, ChoiceRail mode, Callbacks callbacks) {
        Arrays.fill(chips, null);
        paletteName = null;
        LinearLayout controls = ui.row();
        styleContent.addView(controls, ui.line(48, 6));
        Poster poster = new Poster(ui.host);
        styleContent.addView(poster, ui.line(188, 8));
        if (draft != null) {
            controls.addView(ui.action("取消", callbacks::onDraftCancelled), ui.px(66), ui.px(48));
            TextView title = ui.label("编辑自选配色", 16, ui.text);
            title.setGravity(Gravity.CENTER);
            controls.addView(title, ui.flex());
            Ink[] activeDraft = {draft};
            TextView confirm = ui.action("应用", () -> callbacks.onDraftApplied(activeDraft[0]));
            confirm.setBackground(ui.shape(ui.accent, 15));
            confirm.setTextColor(Ink.legible(ui.canvas, ui.accent));
            controls.addView(confirm, ui.px(66), ui.px(48));
            ColorMixer mixer = new ColorMixer(ui.host, draft, editingSlot, pinnedColors, ui.text, ui.track, confirm, value -> {
                activeDraft[0] = value;
                callbacks.onDraftChanged(value);
                poster.split(value, value, 0);
            });
            mixer.setBackground(ui.shape(ui.face, 20));
            body.addView(mixer, ui.line(WRAP_CONTENT, 10));
            body.addView(ui.action("恢复本页默认", () -> mixer.restore(book.paletteBaseline())), ui.line(48, 4));
            return new BuildResult(poster, mixer);
        }

        Ink[] palettes = Ink.SETS;
        if (custom != null) {
            palettes = Arrays.copyOf(Ink.SETS, Ink.CUSTOM + 1);
            palettes[Ink.CUSTOM] = custom;
        }
        TextView customize = ui.action("自定义配色", () -> callbacks.onStartEditSlot(2));
        LinearLayout presetActions = book.actions(ui.accent, () -> ui.ink);
        TextView tune = ui.action("调整动效参数", callbacks::onOpenMotionTab);
        PaletteRail rail = new PaletteRail(ui.host, palettes, colorIndex, ui.canvas, Ink.mix(ui.track, ui.quiet, .18f),
                new PaletteRail.Listener() {
                    @Override public void preview(Ink left, Ink right, float fraction) {
                        poster.split(left, right, fraction);
                        paletteName.setText(fraction > .02f && fraction < .98f ? left.name() + " · " + right.name()
                                : fraction >= .98f ? right.name() : left.name());
                    }

                    @Override public void choose(int index) {
                        callbacks.onPaletteChosen(index);
                        heading.getCompoundDrawables()[0].setTint(ui.accent);
                        ui.styleChoices(mode);
                        customize.setTextColor(ui.accent);
                        tune.setTextColor(ui.accent);
                        for (int i = 0; i < presetActions.getChildCount(); i++) {
                            ((TextView) presetActions.getChildAt(i)).setTextColor(ui.accent);
                        }
                        lab.accessoryTint(ui.accent, ui.navigationDefaults(index, dark, lab));
                        showSwatches();
                    }
                });
        LensButton prev = ui.circle(Kind.PREV, ui.face, ui.text, "上一组配色");
        LensButton next = ui.circle(Kind.NEXT, ui.face, ui.text, "下一组配色");
        prev.setOnClickListener(v -> rail.stepBy(-1));
        next.setOnClickListener(v -> rail.stepBy(1));
        controls.addView(prev, ui.px(48), ui.px(48));
        controls.addView(rail, new LinearLayout.LayoutParams(0, ui.px(48), 1));
        controls.addView(next, ui.px(48), ui.px(48));

        LinearLayout card = ui.column();
        card.setBackground(ui.shape(ui.face, 20));
        LinearLayout legend = ui.row();
        paletteName = ui.label(ui.ink.name(), 18, ui.text);
        paletteName.setMaxLines(2);
        paletteName.setEllipsize(TextUtils.TruncateAt.END);
        legend.addView(paletteName, ui.flex());
        legend.addView(customize, ui.px(90), ui.px(48));
        card.addView(legend, ui.line(WRAP_CONTENT, 0));

        LinearLayout colors = ui.row();
        for (int i = 0; i < chips.length; i++) {
            int index = i;
            TextView chip = chips[i] = ui.label("", 12, ui.text);
            chip.setGravity(Gravity.CENTER);
            chip.setLineSpacing(ui.px(6), 1);
            chip.setMaxLines(2);
            chip.setAutoSizeTextTypeUniformWithConfiguration(9, 12, 1, TypedValue.COMPLEX_UNIT_SP);
            chip.setOnClickListener(v -> callbacks.onStartEditSlot(index));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ui.px(70), 1);
            p.leftMargin = i == 0 ? 0 : ui.px(5);
            colors.addView(chip, p);
        }
        card.addView(colors, ui.line(WRAP_CONTENT, 6));
        card.addView(presetActions, ui.line(WRAP_CONTENT, 6));
        card.setPadding(ui.px(12), ui.px(6), ui.px(12), ui.px(4));
        body.addView(card, ui.line(WRAP_CONTENT, 10));
        showSwatches();

        View accessories = lab.accessoryPanel(dark, ui.text, ui.accent);
        body.addView(lab.navigationPanel(dark, ui.navigationDefaults(colorIndex, dark, lab)), ui.line(WRAP_CONTENT, 12));
        body.addView(accessories, ui.line(WRAP_CONTENT, 12));
        body.addView(tune, ui.line(48, 8));
        return new BuildResult(poster, null);
    }

    private void showSwatches() {
        paletteName.setText(ui.ink.name());
        int[] colors = ui.ink.swatches();
        for (int i = 0; i < chips.length; i++) {
            int rgb = colors[i];
            chips[i].setText(String.format(Locale.ROOT, "%s\n%s", ColorMixer.NAMES[i], ColorMixer.code(rgb)));
            chips[i].setBackground(ui.shape(rgb, 12));
            chips[i].setTextColor(Ink.legible(ui.ink.deep(), rgb));
        }
    }
}
