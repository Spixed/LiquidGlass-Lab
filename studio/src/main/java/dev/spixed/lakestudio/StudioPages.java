package dev.spixed.lakestudio;

import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

import dev.spixed.lakestudio.Symbol.Shape;
import dev.spixed.prism.ChoiceRail;
import dev.spixed.prism.Dock;
import dev.spixed.prism.DropRail;
import dev.spixed.prism.Flyout;
import dev.spixed.prism.FormSheet;
import dev.spixed.prism.GlassStyle;
import dev.spixed.prism.GlassStyle.Role;
import dev.spixed.prism.GlassTuning;
import dev.spixed.prism.LensButton;
import dev.spixed.prism.Level;
import dev.spixed.prism.Optics;
import dev.spixed.prism.OptionRow;
import dev.spixed.prism.Pane;
import dev.spixed.prism.Stage;

/** Builds the Explore, Motion, and Settings pages for StudioActivity. */
final class StudioPages {
    interface Host {
        Stage root();
        Bitmap lake();
        GlassStyle styleSheet();
        GlassTuning tuning();
        StudioLab lab();
        List<Runnable> bindings();
        int pattern();
        int style();
        int finish();
        int percent();
        int drop();
        int theme();
        boolean playing();
        boolean saved();
        boolean tried();
        void toggleTried();
        void toggleSaved();
        void togglePlaying();
        void nextPattern();
        void setPattern(int value);
        void setStyle(int value);
        void setFinish(int value);
        void setPercent(int value, boolean livePreviewOnly);
        void setDrop(int value);
        void setTheme(int value);
        void openDock(Dock.Stop stop);
        void resetSettings();
        void onPreviewChange();
    }

    private final StudioUi ui;
    private final Host host;
    private ValueAnimator focus;
    private StudioPreview preview;
    private StudioEditorPanel previewCard;

    View previewCard() { return previewCard; }

    StudioPages(StudioUi ui, Host host) {
        this.ui = ui;
        this.host = host;
    }

    void cancelAnimations() {
        if (focus != null) focus.cancel();
        focus = null;
        if (preview != null) preview.stop();
        preview = null;
        previewCard = null;
    }

    void playback(boolean resumed) {
        if (preview == null) return;
        if (resumed) preview.syncPlayback();
        else preview.stop();
    }

    void buildExplore(LinearLayout content) {
        TextView location = ui.text("DOLOMITES · ITALY", 11, true);
        location.setLetterSpacing(.16f);
        ui.append(content, location, 2);
        TextView title = ui.text("山间湖畔", 38, false);
        title.setTypeface(Typeface.SERIF);
        ui.append(content, title, 10);
        ui.append(content, ui.text("按住玻璃按钮，向任意方向轻拖。", 13, false), 10);

        LensButton press = ui.button(host.tried() ? "再试一次" : "按住，拖动", v -> {
            host.toggleTried();
            ((TextView) ((LensButton) v).getChildAt(0)).setText(host.tried() ? "再试一次" : "按住，拖动");
        }, host::styleSheet, host::tuning, host.bindings());
        LinearLayout.LayoutParams hero = new LinearLayout.LayoutParams(ui.px(168), ui.px(56));
        hero.leftMargin = ui.px(4);
        hero.topMargin = ui.px(62);
        content.addView(press, hero);

        LinearLayout tools = ui.card(content, 24, false, host::styleSheet, host::tuning, host.bindings());
        tools.addView(ui.text("湖畔时刻", 18, true));
        LinearLayout actions = ui.row();
        tools.addView(actions, ui.spaced(15));
        LensButton favorite = ui.action(actions, "收藏", v -> host.toggleSaved(),
                host::styleSheet, host::tuning, host.bindings());
        LensButton play = ui.action(actions, "暂停", v -> host.togglePlaying(),
                host::styleSheet, host::tuning, host.bindings());
        LensButton patternButton = ui.action(actions, "切换图案", v -> host.nextPattern(),
                host::styleSheet, host::tuning, host.bindings());
        host.bindings().add(() -> {
            boolean saved = host.saved();
            boolean playing = host.playing();
            ui.actionState(favorite, Shape.HEART, saved ? "已收藏" : "收藏", saved ? 0xffffffff : ui.ink);
            favorite.material(host.styleSheet().forRole(saved ? Role.ACCENT : Role.CIRCLE, host.tuning()));
            ui.actionState(play, playing ? Shape.PAUSE : Shape.PLAY, playing ? "暂停" : "播放", playing ? 0xffffffff : ui.ink);
            play.material(host.styleSheet().forRole(playing ? Role.ACCENT : Role.CIRCLE, host.tuning()));
            ui.actionState(patternButton, Shape.IMAGE, "切换图案", ui.ink);
        });

        LinearLayout environment = ui.card(content, 16, false, host::styleSheet, host::tuning, host.bindings());
        environment.addView(ui.text("交互场景", 18, true));
        ChoiceRail stylePick = ui.rail(host.style(), host::setStyle,
                host::styleSheet, host::tuning, host.bindings(), "通用", "沉浸");
        environment.addView(stylePick, ui.spaced(18));

        Stage photograph = ui.photoStage(false, host::lake, host.bindings());
        LensButton open = ui.button("打开面板", v -> host.openDock(Dock.Stop.MIDDLE),
                host::styleSheet, host::tuning, host.bindings());
        FrameLayout.LayoutParams corner = new FrameLayout.LayoutParams(ui.px(132), ui.px(52), Gravity.BOTTOM | Gravity.END);
        corner.setMarginEnd(ui.px(16));
        corner.bottomMargin = ui.px(16);
        photograph.addView(open, corner);
        content.addView(photograph, ui.fixed(204, 16));
    }

    void buildMotion(LinearLayout content) {
        ui.append(content, ui.text("跟手与回弹", 20, true), 0);
        ui.detail(content, "组合示例 · 拖动玻璃按钮，松手回弹。");
        Stage photo = ui.photoStage(true, host::lake, host.bindings());
        LensButton floating = ui.button("拖动", v -> v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK),
                host::styleSheet, host::tuning, host.bindings());
        photo.addView(floating, new FrameLayout.LayoutParams(ui.px(112), ui.px(76), Gravity.CENTER));
        photo.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
                floating.dragWithin(Math.max(0, (r - l) / ui.dp * .5f - 68), 33));
        ui.append(content, photo, ui.fixed(166, 16));

        ui.append(content, ui.text("液态融合", 20, true), 30);
        ui.detail(content, "轻点目标圆点，或横向拖动看它们相连、分离。");
        DropRail drops = new DropRail(ui.host, 5);
        drops.setContentDescription("液滴位置");
        drops.palette(ui.accent, ui.night ? 0x9ab1d6d0 : 0x90507069);
        drops.select(host.drop(), false);
        drops.onChange(host::setDrop);
        ui.append(content, drops, ui.spaced(4));

        ui.append(content, ui.text("渐变模糊", 20, true), 30);
        ui.detail(content, "从上到下逐渐模糊，按住对比原图。");
        Pane picture = new Pane(ui.host);
        picture.corners(24);
        picture.material(new GlassStyle(host.percent(), ui.night, host.style() == 1, host.finish() == 1)
                .graduated(host.tuning()));
        host.bindings().add(() -> picture.picture(host.lake()));
        picture.setContentDescription("对比原图与渐变模糊");
        picture.setFocusable(true);
        picture.setOnClickListener(v -> compare(picture, !picture.isSelected()));
        picture.setOnTouchListener((v, e) -> {
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.getParent().requestDisallowInterceptTouchEvent(true);
                picture.setPressed(true);
                compare(picture, true);
            } else if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_UP) {
                v.getParent().requestDisallowInterceptTouchEvent(false);
                picture.setPressed(false);
                if (action == MotionEvent.ACTION_UP && picture.isSelected()) v.performClick();
                else compare(picture, false);
            }
            return true;
        });
        ui.append(content, picture, ui.fixed(184, 16));
        ui.append(content, ui.button("更多操作", this::moreActions,
                host::styleSheet, host::tuning, host.bindings()), ui.fixed(52, 18));
    }

    Runnable buildSettings(LinearLayout content) {
        preview = new StudioPreview(ui, host);
        preview.setPadding(ui.px(12), ui.px(4), ui.px(12), ui.px(12));
        previewCard = new StudioEditorPanel(ui, preview);
        StudioPresets presets = new StudioPresets(ui, host);
        View controls = host.lab().motionPanel(ui.night, ui.ink, ui.accent, null, presets.actions(), group -> {
            preview.show(group);
            if (previewCard.isAttachedToWindow()) host.onPreviewChange();
        });
        StudioEditorPanel surface = new StudioEditorPanel(ui, controls);
        host.bindings().add(() -> surface.update(host.styleSheet(), host.tuning()));
        host.bindings().add(() -> previewCard.update(host.styleSheet(), host.tuning()));
        host.bindings().add(preview::update);
        host.bindings().add(presets::refresh);
        LinearLayout.LayoutParams editor = ui.spaced(0);
        editor.leftMargin = editor.rightMargin = -ui.px(14);
        content.addView(surface, editor);

        LinearLayout title = ui.row();
        title.addView(ui.text("通透材质", 24, true), ui.weight());
        LensButton reset = ui.button("重置页面", v -> host.resetSettings(),
                host::styleSheet, host::tuning, host.bindings());
        ((TextView) reset.getChildAt(0)).setTextSize(13);
        title.addView(reset, new LinearLayout.LayoutParams(ui.px(96), ui.px(48)));
        ui.append(content, title, 16);
        ui.append(content, ui.rail(host.finish(), host::setFinish,
                host::styleSheet, host::tuning, host.bindings(), "液态", "磨砂"), ui.spaced(14));

        LinearLayout label = ui.row();
        label.addView(ui.text("透明度", 14, true), ui.weight());
        TextView amount = ui.text("", 14, false);
        label.addView(amount);
        ui.append(content, label, 16);

        Level slider = new Level(ui.host);
        slider.setContentDescription("玻璃透明度");
        slider.setProgress(host.percent());
        host.bindings().add(() -> slider.palette(
                host.tuning().color(ui.night ? GlassTuning.Color.NIGHT_ACCENT : GlassTuning.Color.ACCENT),
                ui.night ? 0x33ffffff : 0x18091c30));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean user) {
                host.setPercent(value, bar.isPressed());
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { host.setPercent(bar.getProgress(), false); }
        });
        ui.append(content, slider, ui.spaced(4));

        LinearLayout panel = ui.card(content, 18, true, host::styleSheet, host::tuning, host.bindings());
        panel.addView(ui.text("桌面材质预设", 18, true));
        TextView metrics = ui.text("", 13, false);
        metrics.setTypeface(Typeface.MONOSPACE);
        panel.addView(metrics, ui.spaced(12));
        Runnable previewBinding = () -> {
            amount.setText(String.format(Locale.ROOT, "%d%%", host.percent()));
            Optics current = host.styleSheet().swatch(ui.dp, host.tuning());
            ((Pane) panel.getParent()).material(current);
            Optics.Profile model = current.profile();
            metrics.setText(String.format(Locale.ROOT, "模糊半径 %.0f · 采样 %.2f\n折射 %.3f · 厚度 %.3f",
                    current.blur() * ui.dp * model.sampling(), model.sampling(), model.refraction(), model.thickness()));
        };
        host.bindings().add(previewBinding);

        ui.append(content, ui.text("背景与纹理", 18, true), 20);
        ChoiceRail scenes = ui.rail(host.pattern(), host::setPattern,
                host::styleSheet, host::tuning, host.bindings(), "湖景", "网格", "条纹");
        host.bindings().add(() -> { if (scenes.selected() != host.pattern()) scenes.select(host.pattern(), true); });
        ui.append(content, scenes, ui.spaced(14));

        ui.append(content, ui.text("外观", 18, true), 30);
        ChoiceRail appearance = ui.rail(host.theme(), host::setTheme,
                host::styleSheet, host::tuning, host.bindings(), "跟随系统", "浅色", "深色");
        ui.append(content, appearance, ui.spaced(14));
        return previewBinding;
    }

    private void moreActions(View anchor) {
        Flyout menu = new Flyout(host.root(), host.lab().theme(), ui.night ? 0xff213539 : 0xfff6fafb, ui.ink, ui.accent);
        menu.surface().material(host.styleSheet().forRole(Role.SHEET, host.tuning()));
        menu.item("演示选项", new Symbol(Shape.SLIDERS, ui.px(20), ui.ink), false, () -> menu.onClosed(this::sceneOptions));
        menu.item("更换背景", new Symbol(Shape.IMAGE, ui.px(20), ui.ink), false, host::nextPattern);
        menu.item(host.playing() ? "暂停背景" : "播放背景",
                new Symbol(host.playing() ? Shape.PAUSE : Shape.PLAY, ui.px(20), ui.ink), false, host::togglePlaying);
        menu.item(host.saved() ? "取消收藏" : "收藏",
                new Symbol(Shape.HEART, ui.px(20), ui.ink), host.saved(), host::toggleSaved);
        menu.show(anchor);
    }

    private void sceneOptions() {
        FormSheet form = new FormSheet(host.root(), host.lab().theme(), "演示选项",
                ui.night ? 0xff213539 : 0xfff6fafb, ui.ink, ui.accent);
        form.surface().material(host.styleSheet().forRole(Role.SHEET, host.tuning()));
        String[] names = {"湖景", "网格", "条纹"};
        OptionRow[] scenes = new OptionRow[names.length];
        form.group("背景与纹理", "恢复默认", () -> scenes[0].performClick());
        for (int i = 0; i < names.length; i++) {
            int slot = i;
            scenes[i] = form.option(names[i], OptionRow.Kind.RADIO, host.pattern() == slot, () -> host.setPattern(slot));
        }
        form.group("湖畔时刻");
        form.option("播放背景", OptionRow.Kind.SWITCH, host.playing(), host::togglePlaying)
                .icon(new Symbol(Shape.PLAY, ui.px(20), ui.ink));
        form.option("收藏", OptionRow.Kind.CHECK, host.saved(), host::toggleSaved)
                .icon(new Symbol(Shape.HEART, ui.px(20), ui.ink));
        form.show();
    }

    private void compare(Pane picture, boolean original) {
        if (focus != null) focus.cancel();
        picture.setSelected(original);
        picture.setStateDescription(original ? "原图" : "渐变模糊");
        Optics preset = host.styleSheet().graduated(host.tuning());
        if (preset.focusRamp() == 0) {
            picture.material(original ? Optics.graduated(0) : preset);
            return;
        }
        float start = picture.material().focusRamp() / preset.focusRamp();
        float target = original ? 0 : 1;
        if (start == target) return;
        focus = ValueAnimator.ofFloat(start, target);
        focus.setDuration(Math.round((original ? 210 : 310) * Math.sqrt(Math.abs(start - target))));
        focus.setInterpolator(new PathInterpolator(.23f, .04f, .22f, 1));
        focus.addUpdateListener(frame -> {
            float amount = (float) frame.getAnimatedValue();
            int fog = (preset.tint() & 0xffffff) | (Math.round((preset.tint() >>> 24) * amount) << 24);
            picture.material(amount == 0 ? Optics.graduated(0)
                    : new Optics(fog, 0, 0, 0, 0, 1 + (preset.saturation() - 1) * amount,
                            0, 0, preset.focusRamp() * amount));
        });
        focus.start();
    }
}
