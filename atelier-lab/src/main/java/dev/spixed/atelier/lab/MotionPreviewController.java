package dev.spixed.atelier.lab;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.animation.ValueAnimator;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import dev.spixed.atelier.lab.Mark.Kind;
import dev.spixed.labui.ResponsePlot;
import dev.spixed.atelier.ChoiceRail;
import dev.spixed.atelier.ComponentTheme;
import dev.spixed.atelier.ComponentTheme.Key;
import dev.spixed.atelier.Dock;
import dev.spixed.atelier.DropRail;
import dev.spixed.atelier.FormSheet;
import dev.spixed.atelier.LensButton;
import dev.spixed.atelier.Level;
import dev.spixed.atelier.OptionRow;
import dev.spixed.atelier.Overlay;
import dev.spixed.atelier.ProgressRing;

/** Owns the interactive dynamics preview card, playback carousel, and 3-second resume countdown. */
final class MotionPreviewController {
    private static final long RESUME_DELAY = 3000;

    interface Host {
        boolean isActive();
        Insets insets();
        void styleNavigation(ChoiceRail rail);
        void openDock(Dock.Stop stop);
        void onLayoutChanged();
        void onPlaybackSync();
        ResponsePlot responsePlot();
    }

    private final AtelierUi ui;
    private final FrameLayout root;
    private final AtelierLab lab;
    private final Host host;

    private FrameLayout sampleSlot;
    private View sample;
    private ChoiceRail extraNav;
    private DropRail extraDots;
    private Level extraLevel;
    private LensButton extraButton;
    private TextView playback;
    private ProgressRing countdown;
    private long resumeAt;
    private boolean autoplay = true, playRails = true, playDrops = true, playLevel = true, playButton = true;
    private boolean interacting, waiting, reverseButton;

    MotionPreviewController(AtelierUi ui, FrameLayout root, AtelierLab lab, Host host) {
        this.ui = ui;
        this.root = root;
        this.lab = lab;
        this.host = host;
    }

    void restoreState(Bundle state) {
        if (state == null) return;
        autoplay = state.getBoolean("autoplay", true);
        playRails = state.getBoolean("playRails", true);
        playDrops = state.getBoolean("playDrops", true);
        playLevel = state.getBoolean("playLevel", true);
        playButton = state.getBoolean("playButton", true);
    }

    void saveState(Bundle out) {
        out.putBoolean("autoplay", autoplay);
        out.putBoolean("playRails", playRails);
        out.putBoolean("playDrops", playDrops);
        out.putBoolean("playLevel", playLevel);
        out.putBoolean("playButton", playButton);
    }

    void reset() {
        root.removeCallbacks(cycle);
        cancelResume();
        waiting = interacting = false;
        extraDots = null;
        extraLevel = null;
        extraButton = null;
        extraNav = null;
        sample = null;
        sampleSlot = null;
        playback = null;
    }

    FrameLayout createSlot(boolean dark) {
        sampleSlot = new FrameLayout(ui.host) {
            @Override public boolean dispatchTouchEvent(MotionEvent event) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN && autoplay && canCycle() && event.getY() >= ui.px(48)) {
                    interacting = true;
                    waiting = true;
                    stopPlayback();
                    showPlayback();
                } else if (interacting && (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)) {
                    interacting = false;
                    scheduleResume();
                }
                boolean handled = super.dispatchTouchEvent(event);
                if (!handled && interacting && action == MotionEvent.ACTION_DOWN) {
                    interacting = false;
                    scheduleResume();
                }
                return handled;
            }
        };
        sampleSlot.setClipChildren(false);
        sampleSlot.setBackground(ui.shape(dark ? 0xff192632 : 0xffe5edf2, 20));
        return sampleSlot;
    }

    void applyTheme() {
        if (sampleSlot != null) lab.apply(sampleSlot);
    }

    void syncPlayback(boolean active) {
        root.removeCallbacks(cycle);
        cancelResume();
        if (!active && sampleSlot != null) stopPlayback();
        if (active && autoplay && !interacting && ValueAnimator.areAnimatorsEnabled() && canCycle()) {
            if (waiting) scheduleResume();
            else root.postDelayed(cycle, 1200);
        }
    }

    void showExample(String group, ScrollView leading, ScrollView scroll) {
        stopPlayback();
        waiting = interacting = false;
        sampleSlot.removeAllViews();
        extraLevel = null;
        extraButton = null;
        leading.scrollTo(0, 0);
        extraDots = null;
        extraNav = null;
        LinearLayout container = ui.column();
        container.setPadding(ui.px(14), 0, ui.px(14), ui.px(10));
        LinearLayout caption = ui.row();
        boolean all = group.equals("全部");
        if (all) scroll.scrollTo(0, 0);
        TextView title = ui.label(all ? "交互预览  ▾" : group + "预览  ▾", 16, ui.text);
        title.setOnClickListener(lab::chooseGroup);
        title.setContentDescription("切换参数分类");
        caption.addView(title, new LinearLayout.LayoutParams(0, MATCH_PARENT, 1));
        playback = ui.action("", () -> setAutoplay(waiting || !autoplay));
        playback.setCompoundDrawablePadding(ui.px(4));
        playback.setPadding(ui.px(14), 0, ui.px(14), 0);
        caption.addView(playback, WRAP_CONTENT, ui.px(48));
        if (all) {
            ImageView options = new ImageView(ui.host);
            options.setScaleType(ImageView.ScaleType.CENTER);
            options.setImageDrawable(ui.mark(Kind.TUNE, 21, ui.accent));
            options.setContentDescription("演示设置");
            options.setOnClickListener(v -> playbackSettings());
            caption.addView(options, ui.px(48), ui.px(48));
        }
        container.addView(caption, ui.line(48, 0));
        sample = buildExample(group);
        sample.setContentDescription("交互预览");
        if (all) {
            container.addView(sample, ui.line(WRAP_CONTENT, 2));
            extraDots = (DropRail) buildExample("液滴");
            View slider = buildExample("滑杆");
            Insets insets = host.insets();
            int availableWidth = root.getWidth() - insets.left - insets.right;
            if (availableWidth >= ui.px(720) && root.getHeight() < ui.px(480)) {
                LinearLayout controls = ui.row();
                controls.addView(slider, ui.flex());
                controls.addView(extraDots, ui.flex());
                container.addView(controls, ui.line(WRAP_CONTENT, 2));
            } else {
                container.addView(slider, ui.line(WRAP_CONTENT, 8));
                container.addView(extraDots, ui.line(WRAP_CONTENT, 0));
            }
            LinearLayout buttons = ui.row();
            buttons.addView(buildExample("按钮"), new LinearLayout.LayoutParams(0, ui.px(48), 1));
            buttons.addView(new View(ui.host), ui.px(12), 1);
            buttons.addView(buildExample("面板"), new LinearLayout.LayoutParams(0, ui.px(48), 1));
            container.addView(buttons, ui.line(WRAP_CONTENT, 6));
            extraNav = (ChoiceRail) buildExample("导航");
            container.addView(extraNav, ui.line(WRAP_CONTENT, 16));
        } else {
            // Reserve the maximum measured height. Editing height must not move the slider under the finger.
            FrameLayout stage = new FrameLayout(ui.host);
            stage.setClipChildren(false);
            FrameLayout.LayoutParams slot = new FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER);
            if (sample instanceof ChoiceRail) slot.width = WRAP_CONTENT;
            if (sample instanceof LensButton) {
                slot.width = ui.px(164);
                slot.height = ui.px(50);
            }
            stage.addView(sample, slot);
            container.addView(stage, ui.line(100, 0));
        }
        sampleSlot.addView(container, MATCH_PARENT, WRAP_CONTENT);
        playback.setVisibility(canCycle() ? View.VISIBLE : View.INVISIBLE);
        lab.apply(container);
        showPlayback();
        host.onPlaybackSync();
        host.onLayoutChanged();
    }

    private View buildExample(String group) {
        View detail = lab.detailPreview(group);
        if (group.equals("表单") && detail instanceof LinearLayout actions) {
            actions.addView(ui.action("筛选", this::showFilter), 0, new LinearLayout.LayoutParams(0, ui.px(48), 1));
        }
        if (detail != null) return detail;
        switch (group) {
            case "手势" -> { return GestureExamples.pager(ui); }
            case "滑杆", "曲线" -> {
                Level bar = extraLevel = new Level(ui.host);
                bar.setProgress(36);
                bar.deferToScroll(true);
                bar.setContentDescription("预览滑杆");
                bar.palette(ui.accent, Ink.mix(ui.quiet, ui.canvas, .68f));
                return bar;
            }
            case "液滴" -> {
                DropRail dots = extraDots = new DropRail(ui.host, 5);
                dots.select(2, false);
                dots.palette(ui.accent, Ink.mix(ui.quiet, ui.canvas, .48f));
                dots.setContentDescription("预览液滴");
                return dots;
            }
            case "导航" -> {
                ChoiceRail bar = ui.choices(0, "画面", "交互", "主题");
                bar.icon(0, ui.mark(Kind.CANVAS, 20, 0));
                bar.icon(1, ui.mark(Kind.SPRING, 20, 0));
                bar.icon(2, ui.mark(Kind.PALETTE, 20, 0));
                host.styleNavigation(bar);
                bar.setContentDescription("预览导航");
                return bar;
            }
            case "按钮", "面板" -> {
                boolean sheet = group.equals("面板");
                LensButton button = new LensButton(ui.host);
                int fill = sheet ? ui.face : ui.accent;
                button.colors(fill, Ink.mix(fill, ui.text, .12f), ui.edge);
                button.corners(15);
                TextView word = ui.label(sheet ? "停靠面板" : "按住拖动", 15,
                        sheet ? ui.accent : Ink.legible(ui.canvas, ui.accent));
                word.setGravity(Gravity.CENTER);
                button.addView(word, MATCH_PARENT, MATCH_PARENT);
                if (sheet) button.setOnClickListener(v -> host.openDock(Dock.Stop.MIDDLE));
                else {
                    extraButton = button;
                    button.setTranslationZ(ui.px(1));
                    button.dragWithin(lab.compactPreview() ? 36 : 9, 12);
                }
                return button;
            }
            default -> { return ui.choices(0, "设备", "最近", "收藏"); }
        }
    }

    private boolean canCycle() {
        return sample instanceof ChoiceRail || extraDots != null || extraLevel != null || extraButton != null;
    }

    private void stopPlayback() {
        root.removeCallbacks(cycle);
        cancelResume();
        ResponsePlot response = host.responsePlot();
        if (response != null) response.stop();
        if (extraLevel != null) extraLevel.stopGlide();
        if (extraDots != null) extraDots.stopGlide();
        if (extraButton != null) extraButton.releaseDrag();
    }

    private void setAutoplay(boolean enabled) {
        autoplay = enabled;
        waiting = interacting = false;
        stopPlayback();
        showPlayback();
        if (enabled) cycle.run();
    }

    private void showPlayback() {
        boolean active = autoplay && !waiting;
        playback.setText(active ? "暂停" : "播放");
        playback.setStateDescription(null);
        playback.setCompoundDrawablesWithIntrinsicBounds(ui.mark(active ? Kind.PAUSE : Kind.PLAY, 15, ui.accent),
                null, null, null);
    }

    private void showFilter() {
        ComponentTheme compact = lab.theme().toBuilder()
                .set(Key.FORM_PADDING, 18).set(Key.OPTION_HEIGHT, 48)
                .set(Key.OPTION_CORNER, 18).set(Key.OPTION_ICON_GAP, 16).build();
        FormSheet filter = new FormSheet(root, compact, "筛选", AtelierUi.formBackground(ui.face), ui.text, ui.accent);
        filter.optionCards(true);
        filterPair(filter, "内容来源", OptionRow.Kind.RADIO, "所有内容", Kind.ALL, "部分内容", Kind.ALBUM);
        filterPair(filter, "文件类型", OptionRow.Kind.CHECK, "图片", Kind.PHOTO, "视频", Kind.VIDEO);
        filter.show();
    }

    private void filterPair(FormSheet sheet, String group, OptionRow.Kind kind,
                            String first, Kind firstIcon, String second, Kind secondIcon) {
        OptionRow[] rows = new OptionRow[2];
        boolean both = kind == OptionRow.Kind.CHECK;
        sheet.group(group, "恢复默认", () -> {
            rows[0].setChecked(true);
            rows[1].setChecked(both);
        });
        rows[0] = sheet.option(first, kind, true, () -> {}).icon(ui.mark(firstIcon, 20, ui.text));
        rows[1] = sheet.option(second, kind, both, () -> {}).icon(ui.mark(secondIcon, 20, ui.text));
        for (OptionRow row : rows) row.setTypeface(Typeface.create(Typeface.DEFAULT, 500, false));
    }

    private void playbackSettings() {
        FormSheet form = new FormSheet(root, lab.theme(), "演示设置", ui.face, ui.text, ui.accent);
        form.option("自动播放", OptionRow.Kind.SWITCH, autoplay, () -> autoplay = !autoplay)
                .icon(ui.mark(Kind.PLAY, 20, ui.text));
        form.group("轮播组件", "全选", () -> {
            for (int i = 0; i < form.content().getChildCount(); i++) {
                View item = form.content().getChildAt(i);
                if (item instanceof OptionRow row && row.kind() == OptionRow.Kind.CHECK && !row.isChecked()) {
                    row.performClick();
                }
            }
        });
        form.option("分段与导航", OptionRow.Kind.CHECK, playRails, () -> playRails = !playRails)
                .icon(ui.mark(Kind.CANVAS, 20, ui.text));
        form.option("滑杆", OptionRow.Kind.CHECK, playLevel, () -> playLevel = !playLevel)
                .icon(ui.mark(Kind.TUNE, 20, ui.text));
        form.option("液滴", OptionRow.Kind.CHECK, playDrops, () -> playDrops = !playDrops)
                .icon(ui.mark(Kind.PALETTE, 20, ui.text));
        form.option("按住拖动", OptionRow.Kind.CHECK, playButton, () -> playButton = !playButton)
                .icon(ui.mark(Kind.FLOWER, 20, ui.text));
        form.onClosed(() -> setAutoplay(autoplay));
        stopPlayback();
        form.show();
    }

    private void cancelResume() {
        root.removeCallbacks(resumePlayback);
        root.removeCallbacks(drawCountdown);
        countdown = null;
    }

    private void scheduleResume() {
        cancelResume();
        if (!host.isActive() || !autoplay) return;
        resumeAt = SystemClock.uptimeMillis() + RESUME_DELAY;
        countdown = new ProgressRing(ui.px(15), ui.accent);
        playback.setCompoundDrawablesWithIntrinsicBounds(countdown, null, null, null);
        playback.setStateDescription("三秒后自动恢复");
        drawCountdown.run();
        root.postDelayed(resumePlayback, RESUME_DELAY);
    }

    private final Runnable cycle = new Runnable() {
        @Override public void run() {
            if (!canCycle() || !autoplay || interacting || waiting || !host.isActive()
                    || !ValueAnimator.areAnimatorsEnabled()) return;
            if (root.getChildAt(root.getChildCount() - 1) instanceof Overlay) {
                root.postDelayed(this, 500);
                return;
            }
            boolean all = extraNav != null;
            if ((!all || playRails) && sample instanceof ChoiceRail rail) rail.select((rail.selected() + 1) % 3, true);
            if (playRails && extraNav != null) extraNav.select((extraNav.selected() + 1) % 3, true);
            if (extraDots != null && (!all || playDrops)) extraDots.glideToNext(1050);
            if (extraLevel != null && (!all || playLevel)) {
                extraLevel.animateDragTo(extraLevel.getProgress() > 50 ? 24 : 82, 900);
            }
            if (extraButton != null && (!all || playButton)) {
                reverseButton = !reverseButton;
                extraButton.animateDrag(reverseButton ? .9f : -.9f, reverseButton ? -.75f : .75f, 480);
            }
            ResponsePlot response = host.responsePlot();
            if (response != null && response.isShown()) response.replay();
            root.postDelayed(this, 2100);
        }
    };

    private final Runnable drawCountdown = new Runnable() {
        @Override public void run() {
            if (countdown == null) return;
            long remaining = Math.max(0, resumeAt - SystemClock.uptimeMillis());
            countdown.setLevel((int) (10000 * remaining / RESUME_DELAY));
            if (remaining > 0) root.postOnAnimation(this);
        }
    };

    private final Runnable resumePlayback = this::onResumePlayback;

    private void onResumePlayback() {
        cancelResume();
        waiting = false;
        if (autoplay && host.isActive() && !interacting && canCycle()) {
            showPlayback();
            cycle.run();
        }
    }
}
