package dev.spixed.atelier.lab;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.Locale;
import java.util.function.IntConsumer;

import dev.spixed.atelier.lab.Mark.Kind;
import dev.spixed.labui.ResponsePlot;
import dev.spixed.atelier.ChoiceRail;
import dev.spixed.atelier.ComponentTheme;
import dev.spixed.atelier.Dock;
import dev.spixed.atelier.DropRail;
import dev.spixed.atelier.LensButton;
import dev.spixed.atelier.Level;
import dev.spixed.atelier.MotionTheme;
import dev.spixed.atelier.Pane;

/** Builds the Gallery, Playground, and Motion Summary views for AtelierActivity. */
final class AtelierPages {
    private static final String[] SCENES = {"潮汐", "山谷", "星轨"};

    private final AtelierUi ui;

    AtelierPages(AtelierUi ui) {
        this.ui = ui;
    }

    record GalleryResult(Poster poster, View artwork) { }

    GalleryResult buildGallery(LinearLayout intro, LinearLayout body,
                               int initialScene, int initialSpeed, int initialHeight, boolean initialPlaying,
                               IntConsumer onScene, IntConsumer onSpeed, IntConsumer onHeight,
                               Runnable onTogglePlay) {
        FrameLayout stage = new FrameLayout(ui.host);
        stage.setClipChildren(false);
        Poster poster = new Poster(ui.host);
        stage.addView(poster, MATCH_PARENT, MATCH_PARENT);
        int playIcon = Ink.legible(ui.ink.deep(), ui.ink.sun());
        boolean[] playing = {initialPlaying};
        LensButton play = ui.circle(playing[0] ? Kind.PAUSE : Kind.PLAY, ui.ink.sun(), playIcon,
                playing[0] ? "暂停画面" : "播放画面");
        play.colors(ui.ink.sun(), Ink.mix(ui.ink.sun(), Color.GRAY, .12f), 0);
        play.setOnClickListener(v -> {
            playing[0] = !playing[0];
            v.setContentDescription(playing[0] ? "暂停画面" : "播放画面");
            ((ImageView) play.getChildAt(0)).setImageDrawable(ui.mark(playing[0] ? Kind.PAUSE : Kind.PLAY, 24, playIcon));
            onTogglePlay.run();
        });
        FrameLayout.LayoutParams pin = new FrameLayout.LayoutParams(ui.px(52), ui.px(52), Gravity.BOTTOM | Gravity.END);
        pin.setMarginEnd(ui.px(18));
        pin.bottomMargin = ui.px(18);
        stage.addView(play, pin);
        intro.addView(stage, ui.line(254, 14));

        ChoiceRail subjects = ui.choices(initialScene, SCENES);
        subjects.onChange(onScene);
        body.addView(subjects, ui.line(WRAP_CONTENT, 12));

        Pane panel = new Pane(ui.host);
        panel.colors(ui.face, ui.face, ui.edge);
        panel.corners(20);
        LinearLayout fields = ui.column();
        fields.setPadding(0, ui.px(18), 0, ui.px(10));
        panel.addView(fields, MATCH_PARENT, WRAP_CONTENT);
        TextView number = ui.valueRow(fields, Kind.TEMPO, "速度", initialSpeed + "%");
        Level level = new Level(ui.host);
        level.setContentDescription("画面速度");
        level.palette(ui.accent, ui.track);
        level.setProgress(initialSpeed);
        level.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean user) {
                number.setText(String.format(Locale.getDefault(), "%d%%", value));
                onSpeed.accept(value);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        fields.addView(level, ui.line(WRAP_CONTENT, 2));

        View divider = new View(ui.host);
        divider.setBackgroundColor(ui.track);
        LinearLayout.LayoutParams split = ui.line(1, 5);
        split.leftMargin = split.rightMargin = ui.px(20);
        split.bottomMargin = ui.px(10);
        fields.addView(divider, split);

        TextView amplitude = ui.valueRow(fields, Kind.WAVE, "振幅", (initialHeight + 1) + " / 5");
        DropRail drops = new DropRail(ui.host);
        drops.setContentDescription("画面振幅");
        drops.palette(ui.accent, ui.face == 0xff202c38 ? 0xff827f8b : 0xffc7c3be);
        drops.select(initialHeight, false);
        drops.onChange(index -> {
            amplitude.setText(String.format(Locale.getDefault(), "%d / 5", index + 1));
            onHeight.accept(index);
        });
        fields.addView(drops, ui.line(WRAP_CONTENT, 0));
        body.addView(panel, ui.line(WRAP_CONTENT, 18));
        return new GalleryResult(poster, stage);
    }

    View buildPlayground(LinearLayout intro, LinearLayout body, int initialReach,
                         IntConsumer onReach, Runnable onOpenDock, Runnable onOpenMotion) {
        Pane area = new Pane(ui.host) {
            private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                super.onDraw(c);
                dot.setColor(ui.ink.mid());
                for (int x = getWidth() / 2 % ui.px(22) + ui.px(22); x < getWidth() - ui.px(14); x += ui.px(22)) {
                    for (int y = ui.px(20); y <= getHeight() - ui.px(20); y += ui.px(22)) {
                        c.drawCircle(x, y, ui.dp, dot);
                    }
                }
            }
        };
        area.colors(ui.ink.paper(), ui.ink.paper(), ui.edge);
        area.corners(22);
        LensButton disk = ui.circle(Kind.FLOWER, ui.ink.deep(), Ink.legible(ui.ink.sun(), ui.ink.deep()), "拖动圆盘或轻点切换行程");
        disk.colors(ui.ink.deep(), ui.ink.mid(), 0x40171228);
        area.addView(disk, new FrameLayout.LayoutParams(ui.px(84), ui.px(84), Gravity.CENTER));
        intro.addView(area, ui.line(282, 14));
        body.addView(ui.label("拖动圆盘，松手看它回到原位。", 15, ui.quiet), ui.line(WRAP_CONTENT, 12));

        int[] reach = {initialReach};
        ChoiceRail range = ui.choices(initialReach, "短行程", "中行程", "长行程");
        Runnable configure = () -> {
            float proportion = (reach[0] + 1) / 3f;
            disk.dragWithin(proportion * Math.max(0, area.getWidth() / ui.dp * .5f - 54),
                    proportion * Math.max(0, area.getHeight() / ui.dp * .5f - 48));
        };
        area.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> configure.run());
        range.onChange(i -> {
            reach[0] = i;
            onReach.accept(i);
            configure.run();
        });
        disk.setOnClickListener(v -> {
            reach[0] = (reach[0] + 1) % 3;
            onReach.accept(reach[0]);
            range.select(reach[0], true);
            configure.run();
        });
        body.addView(range, ui.line(WRAP_CONTENT, 20));

        LensButton sheet = new LensButton(ui.host);
        sheet.corners(16);
        sheet.colors(ui.accent, Ink.mix(ui.accent, ui.text, .12f), ui.edge);
        int foreground = Ink.legible(ui.canvas, ui.accent);
        TextView handle = ui.label("打开停靠面板", 16, foreground);
        handle.setCompoundDrawablesWithIntrinsicBounds(ui.mark(Kind.TUNE, 22, foreground), null, null, null);
        handle.setCompoundDrawablePadding(ui.px(10));
        sheet.addView(handle, new FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER));
        sheet.setOnClickListener(v -> onOpenDock.run());
        body.addView(sheet, ui.line(52, 22));
        body.addView(ui.action("调整动效参数", onOpenMotion), ui.line(48, 8));
        return area;
    }

    record ResponseSummary(LinearLayout card, ResponsePlot plot, TextView dampingLabel, TextView description) { }

    ResponseSummary buildResponseSummary() {
        LinearLayout summary = ui.column();
        summary.setBackground(ui.shape(ui.face, 20));
        summary.setPadding(ui.px(16), ui.px(16), ui.px(16), ui.px(14));
        LinearLayout title = ui.row();
        title.addView(ui.label("切换响应", 16, ui.text), ui.flex());
        TextView responseLabel = ui.label("", 14, ui.accent);
        title.addView(responseLabel);
        summary.addView(title);
        ResponsePlot response = new ResponsePlot(ui.host);
        summary.addView(response, ui.line(108, 8));
        TextView presetSummary = ui.label("", 14, ui.quiet);
        presetSummary.setLineSpacing(ui.px(3), 1);
        summary.addView(presetSummary, ui.line(WRAP_CONTENT, 12));
        return new ResponseSummary(summary, response, responseLabel, presetSummary);
    }

    void updateResponse(ResponseSummary summary, AtelierLab lab) {
        var spec = lab.theme().motion().spec(MotionTheme.Role.SELECT);
        summary.plot().bind(spec.omega(), spec.zeta(), ui.accent, ui.quiet, ui.track);
        summary.dampingLabel().setText(String.format(Locale.ROOT, "阻尼比 %.2f", spec.zeta()));
        String description = switch (lab.color("preset", -1)) {
            case 4 -> "起步快、回摆小，适合频繁切换。";
            case 0 -> "切换迅速，停下时有轻微回弹。";
            case 1 -> "移动舒缓，适合慢节奏浏览。";
            case 2 -> "接近目标时平稳减速，几乎没有回摆。";
            case 3 -> "越过目标后回摆，按压时浮层明显放大。";
            default -> "曲线显示选项从静止到目标的过程。";
        };
        summary.description().setText(String.format(Locale.ROOT, "%s\n栏高 %.0f dp   ·   按钮按压增幅 %.0f dp",
                description, lab.theme().get(ComponentTheme.Key.RAIL_HEIGHT),
                lab.theme().get(ComponentTheme.Key.PRESS_GROWTH)));
    }
}
