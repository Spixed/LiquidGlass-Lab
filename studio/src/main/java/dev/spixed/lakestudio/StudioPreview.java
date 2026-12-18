package dev.spixed.lakestudio;

import android.animation.ValueAnimator;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.spixed.labui.ResponsePlot;
import dev.spixed.lakestudio.Symbol.Shape;
import dev.spixed.prism.CardStack;
import dev.spixed.prism.ChoiceRail;
import dev.spixed.prism.Dock;
import dev.spixed.prism.DropRail;
import dev.spixed.prism.FormSheet;
import dev.spixed.prism.GlassStyle;
import dev.spixed.prism.GlassTuning;
import dev.spixed.prism.LensButton;
import dev.spixed.prism.Level;
import dev.spixed.prism.MotionTheme;
import dev.spixed.prism.Optics;
import dev.spixed.prism.OptionRow;
import dev.spixed.prism.Pane;
import dev.spixed.prism.ProgressRing;
import dev.spixed.prism.Stage;

/** The gallery collapses to one live control when editing a category. */
@android.annotation.SuppressLint("ViewConstructor") // Requires the page host and its live material bindings.
final class StudioPreview extends LinearLayout {
    private static final int RESUME_DELAY = 3000;
    private final StudioUi ui;
    private final StudioPages.Host host;
    private final SharedPreferences preferences;
    private final LinearLayout samples;
    private final TextView heading, playback;
    private final ImageView settings;
    private final ResponsePlot response;
    private final TextView damping;
    private final List<Runnable> materials = new ArrayList<>();
    private final Rect visible = new Rect();
    private final Runnable cycle = this::advance;
    private final Runnable countdown = this::countDown;
    private final ProgressRing ring;
    private long resumeAt;
    private ChoiceRail segments, navigation;
    private LensButton button;
    private Level slider;
    private DropRail drops;
    private boolean autoplay, touching, reverseButton;

    StudioPreview(StudioUi ui, StudioPages.Host host) {
        super(ui.host);
        this.ui = ui;
        this.host = host;
        preferences = ui.host.getPreferences(0);
        ring = new ProgressRing(ui.px(15), ui.accent);
        setOrientation(VERTICAL);
        setClipChildren(false);
        LinearLayout title = ui.row();
        heading = ui.text("", 15, true);
        heading.setContentDescription("切换参数分类");
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setOnClickListener(host.lab()::chooseGroup);
        title.addView(heading, new LayoutParams(0, ui.px(48), 1));
        playback = ui.center("", 14);
        playback.setTextColor(ui.accent);
        playback.setCompoundDrawablePadding(ui.px(4));
        autoplay = preferences.getBoolean("previewPlayback", true);
        playback.setOnClickListener(v -> {
            autoplay = resumeAt > 0 || !autoplay;
            preferences.edit().putBoolean("previewPlayback", autoplay).apply();
            stop();
            syncPlayback(true);
        });
        title.addView(playback, ui.px(68), ui.px(48));
        settings = new ImageView(ui.host);
        settings.setContentDescription("演示设置");
        settings.setScaleType(ImageView.ScaleType.CENTER);
        settings.setImageDrawable(new Symbol(Shape.SLIDERS, ui.px(21), ui.accent));
        settings.setOnClickListener(v -> playbackSettings());
        title.addView(settings, ui.px(48), ui.px(48));
        addView(title);
        samples = ui.column();
        addView(samples);
        damping = ui.text("", 14, true);
        response = new ResponsePlot(ui.host);
        addView(damping, ui.spaced(14));
        addView(response, ui.fixed(92, 6));
    }

    void show(String group) {
        stop();
        touching = false;
        samples.removeAllViews();
        materials.clear();
        segments = navigation = null;
        slider = null;
        drops = null;
        button = null;
        boolean gallery = group.equals("全部");
        settings.setVisibility(gallery ? VISIBLE : GONE);
        response.setVisibility(gallery ? VISIBLE : GONE);
        damping.setVisibility(gallery ? VISIBLE : GONE);
        heading.setText(gallery ? "交互预览  ▾" : group + "预览  ▾");
        if (gallery) {
            samples.addView(rail(false), ui.spaced(0));
            if (host.root().getWidth() >= ui.px(600)) {
                LinearLayout tracks = ui.row();
                tracks.addView(level(), ui.weight());
                ui.space(tracks, 12);
                tracks.addView(dots(), ui.weight());
                samples.addView(tracks, ui.spaced(6));
            } else {
                samples.addView(level(), ui.spaced(6));
                samples.addView(dots(), ui.spaced(0));
            }
            LinearLayout buttons = ui.row();
            buttons.addView(dragButton("按住拖动"), new LayoutParams(0, ui.px(48), 1));
            ui.space(buttons, 12);
            buttons.addView(dockButton(), new LayoutParams(0, ui.px(48), 1));
            samples.addView(buttons, ui.spaced(6));
            samples.addView(rail(true), ui.spaced(12));
        } else {
            View sample = focused(group);
            sample.setContentDescription("交互预览");
            FrameLayout slot = new FrameLayout(ui.host);
            slot.setClipChildren(false);
            int width = sample instanceof LensButton ? ui.px(148) : LayoutParams.MATCH_PARENT;
            int height = sample instanceof Stage ? ui.px(108) : sample instanceof LensButton ? ui.px(54) : LayoutParams.WRAP_CONTENT;
            slot.addView(sample, new FrameLayout.LayoutParams(width, height, Gravity.CENTER));
            slot.setMinimumHeight(ui.px(108));
            samples.addView(slot, ui.spaced(0));
        }
        host.lab().apply(samples);
        update();
        syncPlayback();
    }

    private View focused(String group) {
        View detail = host.lab().detailPreview(group);
        if (detail instanceof CardStack cards) {
            for (int i = 0; i < cards.getChildCount(); i++) {
                Pane pane = (Pane) cards.getChildAt(i);
                int pigment = pane.material().tint() & 0xffffff;
                materials.add(() -> {
                    Optics glass = host.styleSheet().forRole(GlassStyle.Role.BUTTON, host.tuning());
                    int opacity = Math.max(96, Math.min(164, (glass.tint() >>> 24) + 32));
                    pane.material(new Optics(pigment | (opacity << 24), glass.blur(), 0, 0, .035f,
                            glass.saturation(), glass.shine(), glass.shadow(), 0, glass.profile()));
                });
            }
        }
        if (detail != null) return detail;
        return switch (group) {
            case "滑杆", "曲线", "配件色" -> level();
            case "液滴" -> dots();
            case "选择栏" -> rail(false);
            case "导航", "渐隐", "取色" -> rail(true);
            case "面板" -> dockButton();
            default -> photo();
        };
    }

    private Stage photo() {
        Stage scene = ui.photoStage(true, host::lake, materials);
        LensButton lens = dragButton("拖动预览");
        TextView caption = (TextView) lens.getChildAt(0);
        materials.add(() -> {
            int tint = lens.material().tint();
            boolean light = (tint >>> 24) > 155 && android.graphics.Color.luminance(tint) > .45;
            caption.setTextColor(light ? 0xff131e2c : 0xfffcffff);
            caption.setShadowLayer(2 * ui.dp, 0, ui.dp, light ? 0x60ffffff : 0xe0001826);
        });
        scene.addView(lens, new FrameLayout.LayoutParams(ui.px(122), ui.px(54), Gravity.CENTER));
        scene.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
                lens.dragWithin(Math.max(0, (r - l) / ui.dp * .5f - 75), 16));
        return scene;
    }

    private LensButton dragButton(String label) {
        button = ui.button(label, v -> v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK),
                host::styleSheet, host::tuning, materials);
        button.dragWithin(8, 10);
        return button;
    }

    private LensButton dockButton() {
        return ui.button("停靠面板", v -> host.openDock(Dock.Stop.MIDDLE), host::styleSheet, host::tuning, materials);
    }

    private Level level() {
        slider = new Level(ui.host);
        slider.setContentDescription("预览滑杆");
        slider.deferToScroll(true);
        slider.setProgress(35);
        return slider;
    }

    private DropRail dots() {
        drops = new DropRail(ui.host, 5);
        drops.setContentDescription("预览液滴");
        drops.select(2, false);
        return drops;
    }

    private ChoiceRail rail(boolean icons) {
        if (!icons) {
            segments = ui.rail(0, null, host::styleSheet, host::tuning, materials, "设备", "最近", "收藏");
            segments.setContentDescription("交互预览");
            return segments;
        }
        navigation = new ChoiceRail(ui.host, "画面", "交互", "主题");
        navigation.setContentDescription("预览导航");
        navigation.icon(0, new Symbol(Shape.COMPASS, ui.px(20), 0));
        navigation.icon(1, new Symbol(Shape.WAVE, ui.px(20), 0));
        navigation.icon(2, new Symbol(Shape.SLIDERS, ui.px(20), 0));
        return navigation;
    }

    void update() {
        if (host.styleSheet() == null) return;
        for (Runnable material : materials) material.run();
        int accent = host.tuning().color(ui.night ? GlassTuning.Color.NIGHT_ACCENT : GlassTuning.Color.ACCENT);
        if (slider != null) slider.palette(accent, (ui.ink & 0xffffff) | 0x24000000);
        if (drops != null) drops.palette(accent, (ui.ink & 0xffffff) | 0x58000000);
        if (navigation != null) {
            navigation.material(host.styleSheet().forRole(GlassStyle.Role.NAVIGATION, host.tuning()));
            navigation.palette(ui.ink, host.lab().navigationAccent(ui.night), host.styleSheet().raised(true, host.tuning()));
            navigation.selectionColor(ui.night ? 0x28ffffff : 0x13000000);
        }
        if (response.getVisibility() == VISIBLE) {
            var spring = host.lab().theme().motion().spec(MotionTheme.Role.SELECT);
            response.bind(spring.omega(), spring.zeta(), ui.accent, ui.subtle, (ui.ink & 0xffffff) | 0x40000000);
            damping.setText(String.format(Locale.ROOT, "切换响应    ·    阻尼比 %.2f", spring.zeta()));
        }
    }

    void stop() {
        removeCallbacks(cycle);
        removeCallbacks(countdown);
        resumeAt = 0;
        response.stop();
        if (slider != null) slider.stopGlide();
        if (drops != null) drops.stopGlide();
        if (button != null) button.releaseDrag();
    }

    void syncPlayback() {
        syncPlayback(false);
    }

    private void syncPlayback(boolean immediate) {
        removeCallbacks(cycle);
        removeCallbacks(countdown);
        resumeAt = 0;
        boolean animated = segments != null || navigation != null || button != null || slider != null || drops != null;
        playback.setVisibility(animated ? VISIBLE : GONE);
        playback.setText(autoplay ? "暂停" : "播放");
        playback.setStateDescription(null);
        playback.setCompoundDrawablesWithIntrinsicBounds(new Symbol(autoplay ? Shape.PAUSE : Shape.PLAY,
                ui.px(15), ui.accent), null, null, null);
        if (!animated || !autoplay || !isAttachedToWindow() || touching || !ValueAnimator.areAnimatorsEnabled()) return;
        if (immediate) advance();
        else postDelayed(cycle, 1200);
    }

    private void playbackSettings() {
        stop();
        FormSheet form = new FormSheet(host.root(), host.lab().theme(), "演示设置",
                ui.night ? 0xff202b37 : 0xfff6fafc, ui.ink, ui.accent);
        form.option("自动播放", OptionRow.Kind.SWITCH, autoplay, () -> {
            autoplay = !autoplay;
            preferences.edit().putBoolean("previewPlayback", autoplay).apply();
        });
        form.group("轮播组件", "全选", () -> {
            for (int i = 0; i < form.content().getChildCount(); i++) {
                View item = form.content().getChildAt(i);
                if (item instanceof OptionRow row && row.kind() == OptionRow.Kind.CHECK && !row.isChecked()) {
                    row.performClick();
                }
            }
        });
        option(form, "分段与导航", "playRails");
        option(form, "滑杆", "playLevel");
        option(form, "液滴", "playDrops");
        option(form, "按住拖动", "playButton");
        form.onClosed(this::syncPlayback);
        form.show();
    }

    private void option(FormSheet form, String title, String key) {
        form.option(title, OptionRow.Kind.CHECK, preferences.getBoolean(key, true), () ->
                preferences.edit().putBoolean(key, !preferences.getBoolean(key, true)).apply());
    }

    private boolean enabled(String key) {
        return settings.getVisibility() == GONE || preferences.getBoolean(key, true);
    }

    private void advance() {
        if (!autoplay || touching || !isAttachedToWindow()) return;
        if (isShown() && getLocalVisibleRect(visible) && host.root().getChildCount() == 1
                && ValueAnimator.areAnimatorsEnabled()) {
            if (enabled("playRails")) {
                if (segments != null) segments.select((segments.selected() + 1) % 3, true);
                if (navigation != null) navigation.select((navigation.selected() + 1) % 3, true);
            }
            if (slider != null && enabled("playLevel")) slider.animateDragTo(slider.getProgress() > 50 ? 24 : 82, 900);
            if (drops != null && enabled("playDrops")) drops.glideToNext(1050);
            if (button != null && enabled("playButton")) {
                reverseButton = !reverseButton;
                button.animateDrag(reverseButton ? .8f : -.8f, -.6f, 480);
            }
            if (response.isShown()) response.replay();
        }
        postDelayed(cycle, 2100);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN && event.getY() >= samples.getTop()
                && autoplay && playback.getVisibility() == VISIBLE) {
            touching = true;
            stop();
        }
        boolean handled = super.dispatchTouchEvent(event);
        if (touching && (!handled || action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)) {
            touching = false;
            resumeAt = SystemClock.uptimeMillis() + RESUME_DELAY;
            playback.setText("播放");
            playback.setStateDescription("三秒后自动恢复");
            playback.setCompoundDrawablesWithIntrinsicBounds(ring, null, null, null);
            countDown();
        }
        return handled;
    }

    private void countDown() {
        long remaining = resumeAt - SystemClock.uptimeMillis();
        if (remaining > 0) {
            ring.setLevel((int) (10000 * remaining / RESUME_DELAY));
            postOnAnimation(countdown);
        } else {
            syncPlayback(true);
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        syncPlayback();
    }

    @Override protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }
}
