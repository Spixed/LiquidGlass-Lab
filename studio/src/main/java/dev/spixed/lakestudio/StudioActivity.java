package dev.spixed.lakestudio;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Insets;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import dev.spixed.lakestudio.Symbol.Shape;
import dev.spixed.prism.BarTone;
import dev.spixed.prism.BottomFade;
import dev.spixed.prism.ChoiceRail;
import dev.spixed.prism.CollapsingTitle;
import dev.spixed.prism.ComponentTheme;
import dev.spixed.prism.Dock;
import dev.spixed.prism.GlassStyle;
import dev.spixed.prism.GlassStyle.Role;
import dev.spixed.prism.GlassTuning;
import dev.spixed.prism.LensButton;
import dev.spixed.prism.Optics;
import dev.spixed.prism.Overlay;
import dev.spixed.prism.Stage;
import dev.spixed.prism.TopFade;

public final class StudioActivity extends Activity {
    private final ExecutorService painter = Executors.newSingleThreadExecutor();
    private Bitmap lake;
    private final List<Runnable> bindings = new ArrayList<>();
    private final int[] offsets = new int[3];
    private StudioUi ui;
    private StudioDockHelper dockHelper;
    private StudioPages pageBuilder;

    private int page, theme, pattern, style = 1, finish, percent = 60, drop = 2;
    private boolean playing = true, saved, resumed, tried;
    private Insets safe = Insets.NONE;

    private Stage root, pages, landscape;
    private TopFade fade;
    private BottomFade bottomVeil;
    private BarTone topTone, bottomTone;
    private CollapsingTitle titleRows;
    private TextView heading, subtitle;
    private LensButton pause, photoButton;
    private final Rect region = new Rect();
    private final Runnable readBars = this::sampleBars;
    private boolean pendingSample;
    private Landscape sky;
    private ScrollView scroll;
    private LinearLayout content, head;
    private ImageView sheetPicture;
    private ChoiceRail tabs;
    private Dock dock, preparedDock;
    private GlassStyle styleSheet;
    private StudioLab lab;
    private GlassTuning tuning;
    private Runnable previewBinding;

    private final Runnable recolor = () -> visit(page);
    private final Runnable captureTimeout = () -> attachDock(dock, null);
    private final Runnable prepareDock = () -> {
        if (page == 0 && dock == null && preparedDock == null && !isDestroyed()) {
            var built = dockHelper.createDock(root, safe, lake, styleSheet, tuning, lab);
            preparedDock = built.dock();
            sheetPicture = built.picture();
        }
    };
    private final OnBackInvokedCallback dismiss = () -> dock.close();
    private final OnBackInvokedCallback back = () -> {
        if (Overlay.dismissTop(root)) return;
        if (page == 0) finish();
        else {
            tabs.select(0, true);
            visit(0);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ui = new StudioUi(this);
        dockHelper = new StudioDockHelper(ui);
        pageBuilder = new StudioPages(ui, pageHost());
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().setNavigationBarContrastEnforced(false);
        restoreState(state);

        lab = new StudioLab(this, state, this::applyLab);
        tuning = lab.tuning();
        buildShell();
        setContentView(root);
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, back);
        head.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (b != ob) alignScroll(b);
        });
        syncTheme();
        buildPage();
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            position();
            return insets;
        });
        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol) position();
        });
        preparePhoto();
        if (state != null && state.getInt("stop") != 0) {
            open(Dock.Stop.values()[state.getInt("stop")]);
        }
    }

    private void restoreState(Bundle state) {
        theme = getPreferences(MODE_PRIVATE).getInt("appearance", 0);
        if (state == null) return;
        page = state.getInt("page");
        theme = state.getInt("theme");
        pattern = state.getInt("pattern");
        style = state.getInt("style");
        finish = state.getInt("finish");
        percent = state.getInt("percent", 60);
        playing = state.getBoolean("playing", true);
        saved = state.getBoolean("saved");
        tried = state.getBoolean("tried");
        drop = state.getInt("drop", 2);
        int[] positions = state.getIntArray("offsets");
        if (positions != null) System.arraycopy(positions, 0, offsets, 0, offsets.length);
    }

    private void buildShell() {
        root = new Stage(this);
        pages = new Stage(this);
        Stage background = new Stage(this);
        background.cacheSource(true);
        landscape = new Stage(this);
        sky = new Landscape(this);
        landscape.addView(sky, ui.fill());
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        content = ui.column();
        scroll.addView(content, new ScrollView.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        landscape.addView(scroll, ui.fill());
        // Sample the raw scene for contrast. The two bars and the page share the same fades.
        background.addView(landscape, ui.fill());
        bottomVeil = new BottomFade(this);
        background.addView(bottomVeil, new FrameLayout.LayoutParams(MATCH_PARENT, 1, Gravity.BOTTOM));
        fade = new TopFade(this);
        fade.setAlpha(0);
        background.addView(fade, new FrameLayout.LayoutParams(MATCH_PARENT, 1));
        pages.addView(background, ui.fill());
        head = ui.row();
        head.setClickable(true);
        head.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        pages.addView(head, new FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        tabs = new ChoiceRail(this, "探索", "动效", "材质");
        tabs.icon(0, new Symbol(Shape.COMPASS, ui.px(23), 0));
        tabs.icon(1, new Symbol(Shape.WAVE, ui.px(23), 0));
        tabs.icon(2, new Symbol(Shape.SLIDERS, ui.px(23), 0));
        tabs.select(page, false);
        tabs.onChange(this::visit);
        scroll.setOnScrollChangeListener((v, x, y, oldX, oldY) -> {
            tabs.onContentScrolled();
            collapseTitle(y);
            requestSample();
        });
        pages.addView(tabs, new FrameLayout.LayoutParams(
                MATCH_PARENT, ui.px(lab.theme().get(ComponentTheme.Key.RAIL_HEIGHT)), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        root.addView(pages, ui.fill());
    }

    private StudioPages.Host pageHost() {
        return new StudioPages.Host() {
            @Override public Stage root() { return root; }
            @Override public Bitmap lake() { return lake; }
            @Override public GlassStyle styleSheet() { return styleSheet; }
            @Override public GlassTuning tuning() { return tuning; }
            @Override public StudioLab lab() { return lab; }
            @Override public List<Runnable> bindings() { return bindings; }
            @Override public int pattern() { return pattern; }
            @Override public int style() { return style; }
            @Override public int finish() { return finish; }
            @Override public int percent() { return percent; }
            @Override public int drop() { return drop; }
            @Override public int theme() { return theme; }
            @Override public boolean playing() { return playing; }
            @Override public boolean saved() { return saved; }
            @Override public boolean tried() { return tried; }
            @Override public void toggleTried() { tried = !tried; }
            @Override public void toggleSaved() { saved = !saved; update(); }
            @Override public void togglePlaying() { toggle(); }
            @Override public void nextPattern() { StudioActivity.this.nextPattern(); }
            @Override public void setPattern(int value) { pattern = value; update(); }
            @Override public void setStyle(int value) { style = value; update(); }
            @Override public void setFinish(int value) { finish = value; update(); }
            @Override public void setDrop(int value) { drop = value; }
            @Override public void openDock(Dock.Stop stop) { open(stop); }
            @Override public void resetSettings() { reset(); }
            @Override public void setPercent(int value, boolean livePreviewOnly) {
                percent = value;
                if (livePreviewOnly) {
                    styleSheet = new GlassStyle(percent, ui.night, style == 1, finish == 1);
                    previewBinding.run();
                } else {
                    update();
                }
            }
            @Override public void setTheme(int value) {
                theme = value;
                getPreferences(MODE_PRIVATE).edit().putInt("appearance", value).apply();
                content.removeCallbacks(recolor);
                content.postDelayed(recolor, 400);
            }
        };
    }

    private void preparePhoto() {
        painter.execute(() -> {
            Bitmap art = BitmapFactory.decodeResource(getResources(), R.drawable.alpine);
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                lake = art;
                if (sheetPicture != null) sheetPicture.setImageBitmap(art);
                update();
            });
        });
    }

    private void position() {
        discardPreparedDock();
        int side = Math.max(ui.px(24), (root.getWidth() - safe.left - safe.right - ui.px(632)) / 2);
        head.setPadding(side + safe.left, safe.top + ui.px(12), side + safe.right, ui.px(12));
        head.setMinimumHeight(safe.top + ui.px(72));
        int height = ui.px(lab.theme().get(ComponentTheme.Key.RAIL_HEIGHT));
        int gap = safe.bottom + Math.max(ui.px(10), height / 5);
        int tail = gap + height + ui.px(page == 0 ? 24 : 42);
        content.setPadding(side + safe.left, content.getPaddingTop(), side + safe.right, tail);
        alignScroll(Math.max(head.getHeight(), head.getMinimumHeight()));
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) tabs.getLayoutParams();
        params.height = height;
        params.setMargins(side - ui.px(4) + safe.left, 0, side - ui.px(4) + safe.right, gap);
        tabs.setLayoutParams(params);
        bottomVeil.getLayoutParams().height = gap + params.height + ui.px(42);
        bottomVeil.requestLayout();
        if (dock != null) dock.bottomInset(safe.bottom);
        scheduleDock();
    }

    private void alignScroll(int top) {
        content.setPadding(content.getPaddingLeft(), top + ui.px(20), content.getPaddingRight(), content.getPaddingBottom());
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) fade.getLayoutParams();
        if (params.height == top + ui.px(26)) return;
        params.height = top + ui.px(26);
        fade.setLayoutParams(params);
        requestSample();
    }

    private void collapseTitle(int offset) {
        fade.setAlpha(titleRows.collapse(offset / (36 * ui.dp)));
        // Retire page headings as they enter the title row. Photos and textures keep scrolling
        // behind the toolbar without a stronger tint just to hide overlapping type.
        for (int i = 0; i < content.getChildCount(); i++) {
            View child = content.getChildAt(i);
            if (child instanceof TextView) {
                float overlap = head.getBottom() - (child.getTop() - offset);
                child.setAlpha(Math.max(0, Math.min(1, 1 - overlap / (32 * ui.dp))));
            }
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        offsets[page] = scroll.getScrollY();
        lab.saveState(state);
        state.putIntArray("offsets", offsets);
        state.putInt("page", page);
        state.putInt("theme", theme);
        state.putInt("pattern", pattern);
        state.putInt("style", style);
        state.putInt("finish", finish);
        state.putInt("percent", percent);
        state.putInt("drop", drop);
        state.putBoolean("playing", playing);
        state.putBoolean("saved", saved);
        state.putBoolean("tried", tried);
        state.putInt("stop", dock == null ? 0 : dock.destination().ordinal());
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        animateScene();
    }

    @Override protected void onPause() {
        resumed = false;
        topTone.finish();
        bottomTone.finish();
        animateScene();
        lab.flush();
        super.onPause();
    }

    @Override protected void onDestroy() {
        root.removeCallbacks(readBars);
        root.removeCallbacks(prepareDock);
        root.removeCallbacks(captureTimeout);
        pageBuilder.cancelAnimations();
        content.removeCallbacks(recolor);
        getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(back);
        if (dock != null) getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(dismiss);
        painter.shutdownNow();
        super.onDestroy();
    }

    private void animateScene() {
        sky.run(resumed && playing && (dock == null || !dock.isOpen()));
        root.removeCallbacks(readBars);
        pendingSample = false;
        requestSample();
    }

    private void syncTheme() {
        int mode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        ui.updateColors(theme == 0 ? mode == Configuration.UI_MODE_NIGHT_YES : theme == 2);
        if (topTone == null) {
            topTone = new BarTone(ui.night, this::paintTopEdge, this::paintHeader);
            bottomTone = new BarTone(ui.night, this::paintBottomEdge, this::paintNavigation);
        }
    }

    private void visit(int target) {
        offsets[page] = scroll.getScrollY();
        page = target;
        content.removeCallbacks(recolor);
        syncTheme();
        buildPage();
    }

    private void buildPage() {
        pageBuilder.cancelAnimations();
        bindings.clear();
        previewBinding = null;
        lab.detachPanel();
        content.removeAllViews();
        head.removeAllViews();
        position();
        buildHeader();
        switch (page) {
            case 0 -> pageBuilder.buildExplore(content);
            case 1 -> pageBuilder.buildMotion(content);
            case 2 -> previewBinding = pageBuilder.buildSettings(content);
        }
        applyControls();
        update();
        scroll.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                scroll.getViewTreeObserver().removeOnPreDrawListener(this);
                scroll.scrollTo(0, offsets[page]);
                collapseTitle(scroll.getScrollY());
                return true;
            }
        });
    }

    private void buildHeader() {
        titleRows = new CollapsingTitle(this);
        heading = ui.text("Liquid Glass", 22, true);
        subtitle = ui.text("Prism 通透材质演示", 12, false);
        titleRows.addView(heading);
        titleRows.addView(subtitle, ui.spaced(4));
        head.addView(titleRows, ui.weight());
        pause = ui.circle(40, "暂停背景", v -> toggle(), () -> styleSheet, () -> tuning, bindings);
        head.addView(pause);
        ui.space(head, 16);
        photoButton = ui.circle(40, "更换背景", v -> nextPattern(), () -> styleSheet, () -> tuning, bindings);
        head.addView(photoButton);
    }

    private void applyLab() {
        tuning = lab.tuning();
        // Optical adjustments only need to refresh the material bindings.
        if (tabs.componentTheme() != lab.theme()) applyControls();
        update();
    }

    private void applyControls() {
        ComponentTheme controls = lab.theme();
        lab.apply(pages);
        fade.applyTheme(controls);
        bottomVeil.applyTheme(controls);
        topTone.applyTheme(controls);
        bottomTone.applyTheme(controls);
        position();
    }

    private void update() {
        GlassStyle next = new GlassStyle(percent, ui.night, style == 1, finish == 1);
        if (!next.equals(styleSheet)) discardPreparedDock();
        styleSheet = next;
        sky.scene(lake, ui.night, pattern, page);
        for (Runnable binding : bindings) binding.run();
        paintTopEdge();
        paintBottomEdge();
        paintHeader();
        paintNavigation();
        requestSample();
        scheduleDock();
    }

    private void requestSample() {
        if (!resumed || dock != null || pendingSample) return;
        pendingSample = true;
        root.removeCallbacks(readBars);
        root.postDelayed(readBars, 48);
    }

    private void sampleBars() {
        pendingSample = false;
        if (!resumed || dock != null || !root.isAttachedToWindow()) return;
        region.set(head.getPaddingLeft(), safe.top, head.getRight() - head.getPaddingRight(), head.getBottom());
        topTone.sample(landscape, region);
        bottomVeil.getHitRect(region);
        bottomTone.sample(landscape, region);
        if (playing) root.postDelayed(readBars, 250);
    }

    private void paintTopEdge() { fade.tone(topTone.surfaceFraction()); }

    private void paintBottomEdge() { bottomVeil.style(styleSheet.immersive(), bottomTone.surfaceFraction()); }

    private void paintHeader() {
        int front = topTone.contentColor(0xff10282b, 0xfff7fbff);
        heading.setTextColor(front);
        subtitle.setTextColor(topTone.contentColor(0xff284846, 0xffdfebf0));
        Optics circle = styleSheet.forRole(Role.CIRCLE, topTone.contentFraction(), tuning);
        pause.material(circle);
        photoButton.material(circle);
        ui.glyph(pause, playing ? Shape.PAUSE : Shape.PLAY, front, playing ? "暂停背景" : "播放背景");
        ui.glyph(photoButton, Shape.IMAGE, front, "更换背景");
        systemIcons(topTone, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
    }

    private void paintNavigation() {
        float amount = bottomTone.contentFraction();
        tabs.material(styleSheet.forRole(Role.NAVIGATION, amount, tuning));
        tabs.palette(bottomTone.contentColor(0xff202329, 0xfff4f6fb),
                bottomTone.contentColor(tuning.color(GlassTuning.Color.ACCENT), 0xff89e5fa),
                styleSheet.raised(true, amount, tuning));
        tabs.selectionColor(bottomTone.contentColor(0x13000000, 0x28ffffff));
        systemIcons(bottomTone, WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
    }

    private void systemIcons(BarTone tone, int flag) {
        WindowInsetsController bars = getWindow().getInsetsController();
        int mode = tone.contentFraction() < .5f ? flag : 0;
        if (bars != null && (bars.getSystemBarsAppearance() & flag) != mode) bars.setSystemBarsAppearance(mode, flag);
    }

    private void toggle() {
        playing = !playing;
        animateScene();
        update();
    }

    private void nextPattern() {
        pattern = (pattern + 1) % 3;
        update();
    }

    private void reset() {
        content.removeCallbacks(recolor);
        theme = pattern = finish = 0;
        style = 1;
        getPreferences(MODE_PRIVATE).edit().putInt("appearance", theme).apply();
        percent = 60;
        playing = true;
        animateScene();
        visit(page);
    }

    private void discardPreparedDock() {
        if (preparedDock != null) {
            preparedDock = null;
            sheetPicture = null;
        }
    }

    private void scheduleDock() {
        root.removeCallbacks(prepareDock);
        if (page == 0 && dock == null && preparedDock == null) root.postDelayed(prepareDock, 360);
    }

    private void open(Dock.Stop stop) {
        if (dock != null) return;
        root.removeCallbacks(prepareDock);
        if (preparedDock != null) {
            dock = preparedDock;
            preparedDock = null;
        } else {
            var built = dockHelper.createDock(root, safe, lake, styleSheet, tuning, lab);
            dock = built.dock();
            sheetPicture = built.picture();
        }
        pages.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        dock.onClosed(() -> {
            root.removeCallbacks(captureTimeout);
            pages.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(dismiss);
            Dock old = dock;
            sheetPicture = null;
            dock = null;
            if (old.getParent() == root) root.post(() -> root.removeView(old));
            animateScene();
            scheduleDock();
        });
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, dismiss);
        dock.show(stop);
        animateScene();
        if (!root.isHardwareAccelerated()) {
            attachDock(dock, null);
        } else if (root.getWidth() == 0 || root.getHeight() == 0) {
            Dock pending = dock;
            root.post(() -> {
                if (pending == dock && !isDestroyed()) {
                    dockHelper.capturePage(root, pending, captureTimeout, this::attachDock);
                }
            });
        } else {
            dockHelper.capturePage(root, dock, captureTimeout, this::attachDock);
        }
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        // The modal owns input while the first frame is being copied.
        if (dock != null && dock.getParent() == null) return true;
        return super.dispatchTouchEvent(event);
    }

    private void attachDock(Dock pending, Bitmap frame) {
        if (pending == null || pending != dock || pending.getParent() != null || isDestroyed()) return;
        root.removeCallbacks(captureTimeout);
        if (frame == null) frame = dockHelper.fallbackSnapshot(root, pages);
        pending.surface().sceneSnapshot(frame);
        root.addView(pending, ui.fill());
    }
}
