package dev.spixed.atelier.lab;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.app.Activity;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.window.OnBackInvokedDispatcher;

import dev.spixed.atelier.lab.Mark.Kind;
import dev.spixed.labui.ResponsePlot;
import dev.spixed.atelier.ChoiceRail;
import dev.spixed.atelier.ComponentTheme;
import dev.spixed.atelier.Dock;
import dev.spixed.atelier.LensButton;
import dev.spixed.atelier.Overlay;

public final class AtelierActivity extends Activity {
    private static final String[] PAGES = {"画布", "弹力", "风格"};

    private AtelierUi ui;
    private AtelierPages pages;
    private AtelierDock dockController;
    private MotionPreviewController previewController;
    private PaletteSection paletteSection;

    private FrameLayout root;
    private LinearLayout workspace, intro, body, styleContent;
    private ScrollView scroll, leading;
    private View artwork;
    private FrameLayout sampleSlot;
    private AtelierPages.ResponseSummary responseSummary;
    private ChoiceRail mode, nav;
    private TextView heading;
    private Ink custom, draft;
    private ColorMixer mixer;
    private PresetBook book;
    private Poster poster;
    private AtelierLab lab;
    private GestureExamples gestures;

    private Insets insets = Insets.NONE;
    private int keyboard;
    private int page, scene, color, speed = 60, height = 2, reach = 1;
    private int editingSlot = 2, pinnedColors;
    private boolean dark, playing = true, resumed, motionPage;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ui = new AtelierUi(this);
        pages = new AtelierPages(ui);
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().setNavigationBarContrastEnforced(false);
        restoreState(state);

        lab = new AtelierLab(this, state, this::applyLab);
        lab.menuIcon = item -> ui.mark(menuIconKind(item), 20, ui.text);
        if (!getPreferences(MODE_PRIVATE).getBoolean("styleInitialized", false)) {
            lab.startWithPreset(4);
            getPreferences(MODE_PRIVATE).edit().putBoolean("styleInitialized", true).apply();
        }
        paletteSection = new PaletteSection(ui, lab);

        root = new FrameLayout(this);
        root.setClipChildren(false);
        root.setClipToPadding(false);
        workspace = ui.row();
        workspace.setClipChildren(true);
        root.addView(workspace, MATCH_PARENT, MATCH_PARENT);
        intro = ui.column();
        body = ui.column();
        leading = viewport();
        scroll = viewport();
        scroll.addView(body, MATCH_PARENT, WRAP_CONTENT);
        workspace.addView(leading);
        workspace.addView(scroll);

        nav = new ChoiceRail(this, PAGES);
        nav.icon(0, ui.mark(Kind.CANVAS, 22, 0));
        nav.icon(1, ui.mark(Kind.SPRING, 22, 0));
        nav.icon(2, ui.mark(Kind.PALETTE, 22, 0));
        nav.select(page, false);
        nav.onChange(i -> {
            page = i;
            display();
        });
        root.addView(nav, new FrameLayout.LayoutParams(
                MATCH_PARENT, ui.px(lab.theme().get(ComponentTheme.Key.RAIL_HEIGHT)), Gravity.BOTTOM));

        dockController = new AtelierDock(ui, root, nav, workspace, lab, this::updatePoster);
        previewController = new MotionPreviewController(ui, root, lab, new MotionPreviewController.Host() {
            @Override public boolean isActive() { return previewActive(); }
            @Override public Insets insets() { return insets; }
            @Override public void styleNavigation(ChoiceRail rail) { ui.styleNavigation(rail, color, dark, lab); }
            @Override public void openDock(Dock.Stop stop) { dockController.open(stop, insets, scene, speed, height); }
            @Override public void onLayoutChanged() { fit(); }
            @Override public void onPlaybackSync() { updatePoster(); }
            @Override public ResponsePlot responsePlot() { return responseSummary == null ? null : responseSummary.plot(); }
        });
        previewController.restoreState(state);

        setContentView(root);
        root.setOnApplyWindowInsetsListener((v, window) -> {
            Insets nextSafe = window.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            int nextKeyboard = window.getInsets(WindowInsets.Type.ime()).bottom;
            boolean safeChanged = !insets.equals(nextSafe);
            boolean keyboardChanged = keyboard != nextKeyboard;
            insets = nextSafe;
            keyboard = nextKeyboard;
            if (safeChanged || (keyboardChanged && !overlayOpen())) fit();
            return window;
        });
        root.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
            @Override public void onChildViewAdded(View parent, View child) {
                if (child instanceof Overlay) updatePoster();
            }
            @Override public void onChildViewRemoved(View parent, View child) {
                if (child instanceof Overlay) {
                    updatePoster();
                    fit();
                }
            }
        });
        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol || b - t != ob - ot) fit();
        });
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::handleBack);
        }
        display();
        if (state != null && state.getInt("dock") > 0) {
            Dock.Stop stop = Dock.Stop.values()[state.getInt("dock")];
            root.post(() -> dockController.open(stop, insets, scene, speed, height));
        }
    }

    private void restoreState(Bundle state) {
        dark = getPreferences(MODE_PRIVATE).getBoolean("dark", getResources().getConfiguration().isNightModeActive());
        custom = Ink.load(getPreferences(MODE_PRIVATE));
        color = getPreferences(MODE_PRIVATE).getInt("color", Ink.BAY);
        if (color < 0 || color >= Ink.CUSTOM && (color != Ink.CUSTOM || custom == null)) color = Ink.BAY;
        if (state == null) return;
        page = state.getInt("page");
        scene = state.getInt("scene");
        speed = state.getInt("speed");
        height = state.getInt("height");
        playing = state.getBoolean("playing");
        reach = state.getInt("reach");
        motionPage = state.getBoolean("motionPage");
        editingSlot = state.getInt("slot", 2);
        int[] colors = state.getIntArray("draft");
        if (colors != null) {
            pinnedColors = state.getInt("pinned");
            draft = new Ink("自选", state.getInt("draftPaper"), colors[0], colors[1], colors[2], colors[3]);
        }
    }

    private static Kind menuIconKind(String item) {
        return switch (item) {
            case "选择栏", "选项切换", "分段拖动" -> Kind.CANVAS;
            case "滑杆", "导航横向", "导航纵向", "导航拖动" -> Kind.TUNE;
            case "按钮", "按压", "直接拖动" -> Kind.FLOWER;
            case "液滴" -> Kind.PALETTE;
            case "菜单", "全部" -> Kind.TUNE;
            case "表单", "最近" -> Kind.TEMPO;
            case "选项行" -> Kind.CHECK;
            case "输入框" -> Kind.NEXT;
            case "提示", "收藏" -> Kind.FLOWER;
            case "卡片" -> Kind.CANVAS;
            case "面板", "面板展开", "面板收起" -> Kind.PREV;
            case "曲线", "横向拉伸", "纵向收缩" -> Kind.WAVE;
            default -> Kind.SPRING;
        };
    }

    // Android 12 and 12L dispatch here. API 33+ uses the callback registered in onCreate.
    @Override public void onBackPressed() {
        handleBack();
    }

    private void handleBack() {
        if (Overlay.dismissTop(root)) return;
        if (dockController.isOpen()) {
            dockController.close();
        } else if (page == 2 && !motionPage && draft != null) {
            draft = null;
            display();
        } else if (page == 0) {
            finish();
        } else {
            nav.select(0, true);
            page = 0;
            display();
        }
    }

    private ScrollView viewport() {
        ScrollView view = new ScrollView(this);
        view.setVerticalScrollBarEnabled(false);
        view.setClipToPadding(false);
        view.setClipChildren(false);
        return view;
    }

    private void applyLab() {
        lab.apply(nav);
        ui.styleNavigation(nav, color, dark, lab);
        if (book != null) book.refresh();
        if (page == 2) {
            mode.setMotionTheme(lab.theme().motion());
            previewController.applyTheme();
            if (responseSummary != null) pages.updateResponse(responseSummary, lab);
        } else {
            lab.apply(workspace);
        }
        fit();
    }

    private void fit() {
        int width = root.getWidth() - insets.left - insets.right;
        int available = root.getHeight() - insets.top - Math.max(keyboard, insets.bottom);
        int railHeight = ui.px(lab.theme().get(ComponentTheme.Key.RAIL_HEIGHT));
        int gap = Math.max(ui.px(10), Math.round(railHeight * .23f));
        boolean wide = width >= ui.px(600);
        int sideNav = wide ? railHeight + ui.px(14) : 0;
        int bottom = keyboard > 0 ? keyboard : insets.bottom + (wide ? 0 : railHeight + gap);
        int room = available - (keyboard > 0 || wide ? 0 : gap + railHeight);
        boolean pinned = !wide && page == 2 && (!motionPage || lab.compactPreview())
                && room >= ui.px(360) && keyboard == 0;
        // Keep the current scroll owner throughout IME resize, including composition.
        boolean keepOwner = styleContent != null && (styleContent.hasFocus() || overlayOpen());
        boolean separate = wide || (keepOwner ? styleContent.getParent() == intro : pinned);
        boolean compact = width < ui.px(360) || wide && width < ui.px(640);
        int side = Math.max(ui.px(compact ? 10 : 18), (width - sideNav - ui.px(wide ? 1100 : 524)) / 2);
        int navSide = Math.max(ui.px(18), (width - ui.px(368)) / 2);
        int top = available < ui.px(480) ? ui.px(6) : ui.px(12);
        if (wide) top += Math.min(ui.px(52), Math.max(0, room - ui.px(480)) / 5);
        nav.setVisibility(keyboard > 0 ? View.GONE : View.VISIBLE);
        boolean rtl = root.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        int startInset = rtl ? insets.right : insets.left;
        int endInset = rtl ? insets.left : insets.right;
        nav.setVertical(wide);
        FrameLayout.LayoutParams rail;
        if (wide) {
            int length = Math.round(3 * lab.theme().get(ComponentTheme.Key.ITEM_WIDTH) * ui.dp);
            length = Math.min(Math.max(ui.px(156), length), Math.max(1, available - ui.px(30)));
            rail = new FrameLayout.LayoutParams(railHeight, length, Gravity.START | Gravity.CENTER_VERTICAL);
            rail.setMarginStart(startInset + side);
            rail.topMargin = insets.top;
            rail.bottomMargin = insets.bottom;
        } else {
            rail = new FrameLayout.LayoutParams(MATCH_PARENT, railHeight, Gravity.BOTTOM);
            rail.setMargins(navSide + insets.left, 0, navSide + insets.right, insets.bottom + gap);
        }
        nav.setLayoutParams(rail);
        workspace.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        // Each column has a real viewport. A short landscape screen must not put controls behind the bar.
        workspace.setPaddingRelative(side + sideNav + startInset, insets.top, side + endInset, bottom + ui.px(8));
        // Keep the tab strip attached across transitions. Only the preview changes scroll owner.
        boolean fixedHeader = separate || page == 2;
        move(intro, fixedHeader ? leading : body);
        if (page == 2 && styleContent != null) move(styleContent, separate ? intro : body);
        leading.setVisibility(fixedHeader ? View.VISIBLE : View.GONE);
        int halfGap = wide ? ui.px(width > ui.px(900) ? 16 : 8) : 0;
        leading.setLayoutParams(wide ? new LinearLayout.LayoutParams(0, MATCH_PARENT, 1)
                : new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        scroll.setLayoutParams(wide ? new LinearLayout.LayoutParams(0, MATCH_PARENT, 1)
                : new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        intro.setPaddingRelative(0, top, halfGap, wide ? ui.px(12) : ui.px(6));
        body.setPaddingRelative(halfGap, wide ? top : 0, 0, ui.px(12));
        int ideal = wide ? (width - sideNav - 2 * side - 2 * halfGap) / 2 : width - 2 * side;
        if (mode != null) {
            mode.getLayoutParams().width = Math.max(ui.px(100), Math.min(ui.px(160), ideal - ui.px(162)));
        }
        if (artwork != null) {
            int max = wide ? room - top - ui.px(page == 2 ? 124 : 82) : room / (page == 2 ? 4 : 2);
            if (!wide && mixer != null) max = Math.min(max, room - ui.px(590));
            int size = page == 2 ? Math.min(ui.px(340), Math.round(ideal * .6f)) : Math.round(ideal * .78f);
            if (page == 1) size = Math.max(size, ui.px(260));
            int target = Math.max(ui.px(wide || page == 2 ? 106 : 180), Math.min(size, max));
            if (artwork.getLayoutParams().height != target) {
                artwork.getLayoutParams().height = target;
                artwork.requestLayout();
            }
        }
        dockController.updateBounds(insets, wide, width);
    }

    private void move(View view, ViewGroup target) {
        if (view.getParent() == target) return;
        if (view.getParent() instanceof ViewGroup old) old.removeView(view);
        if (target == leading) leading.addView(view, MATCH_PARENT, WRAP_CONTENT);
        else target.addView(view, target == body ? 0 : target.getChildCount(), ui.line(WRAP_CONTENT, 0));
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        lab.saveState(out);
        previewController.saveState(out);
        out.putInt("page", page);
        out.putInt("scene", scene);
        out.putInt("speed", speed);
        out.putInt("height", height);
        out.putBoolean("playing", playing);
        out.putInt("reach", reach);
        out.putBoolean("motionPage", motionPage);
        if (draft != null) {
            out.putIntArray("draft", draft.swatches());
            out.putInt("draftPaper", draft.paper());
            out.putInt("slot", mixer == null ? editingSlot : mixer.selected());
            out.putInt("pinned", mixer == null ? pinnedColors : mixer.pinned());
        }
        out.putInt("dock", dockController.savedStopOrdinal());
    }

    @Override protected void onResume() { super.onResume(); resumed = true; updatePoster(); }

    @Override protected void onPause() {
        resumed = false;
        updatePoster();
        lab.flush();
        super.onPause();
    }

    private void display() { display(false); }

    private void display(boolean keepStyleHeader) {
        if (mixer != null) {
            editingSlot = mixer.selected();
            pinnedColors = mixer.pinned();
        }
        if (getCurrentFocus() instanceof EditText field) {
            getSystemService(InputMethodManager.class).hideSoftInputFromWindow(field.getWindowToken(), 0);
            field.clearFocus();
        }
        previewController.reset();
        if (gestures != null) {
            gestures.removeHandle();
            gestures = null;
        }
        book = null;
        artwork = null;
        sampleSlot = null;
        responseSummary = null;
        mixer = null;
        lab.detachPanel();
        if (keepStyleHeader) intro.removeViews(1, intro.getChildCount() - 1);
        else intro.removeAllViews();
        body.removeAllViews();
        leading.scrollTo(0, 0);
        scroll.scrollTo(0, 0);
        appearance();
        poster = null;
        if (!keepStyleHeader) header();
        if (page == 0) {
            var res = pages.buildGallery(intro, body, scene, speed, height, playing,
                    index -> { scene = index; updatePoster(); },
                    value -> { speed = value; updatePoster(); },
                    index -> { height = index; updatePoster(); },
                    () -> { playing = !playing; updatePoster(); });
            poster = res.poster();
            artwork = res.artwork();
        } else if (page == 1) {
            artwork = pages.buildPlayground(intro, body, reach,
                    value -> reach = value,
                    () -> dockController.open(Dock.Stop.MIDDLE, insets, scene, speed, height),
                    () -> { page = 2; motionPage = true; nav.select(2, true); display(); });
            gestures = new GestureExamples(ui, root, lab.theme());
            gestures.addTo(body);
        } else if (page == 2) {
            styleContent = ui.column();
            book = new PresetBook(this, root, lab, !motionPage, dark, selected -> {
                if (!motionPage) {
                    if (selected != null) {
                        custom = selected.asDraft();
                        custom.save(getPreferences(MODE_PRIVATE));
                        color = Ink.CUSTOM;
                    } else {
                        getPreferences(MODE_PRIVATE).edit().remove("lastPalette").apply();
                        custom = Ink.load(getPreferences(MODE_PRIVATE));
                    }
                    display();
                }
            });
            if (motionPage) buildMotionTab();
            else buildPaletteTab();
        }
        applyLab();
        updatePoster();
    }

    private void buildMotionTab() {
        sampleSlot = previewController.createSlot(dark);
        styleContent.addView(sampleSlot, ui.line(WRAP_CONTENT, 12));
        responseSummary = pages.buildResponseSummary();
        View editor = lab.motionPanel(dark, ui.text, ui.accent, responseSummary.card(),
                book.actions(ui.accent, () -> null), group -> previewController.showExample(group, leading, scroll));
        body.addView(editor, ui.line(WRAP_CONTENT, 12));
        body.addView(responseSummary.card(), ui.line(WRAP_CONTENT, 14));
    }

    private void buildPaletteTab() {
        var res = paletteSection.build(styleContent, body, book, custom, draft, color, dark,
                editingSlot, pinnedColors, heading, mode, new PaletteSection.Callbacks() {
                    @Override public void onDraftChanged(Ink value) { draft = value; }
                    @Override public void onDraftApplied(Ink value) {
                        if (color != Ink.CUSTOM) {
                            getPreferences(MODE_PRIVATE).edit().putInt("lastPalette", color).apply();
                        }
                        custom = value;
                        custom.save(getPreferences(MODE_PRIVATE));
                        color = Ink.CUSTOM;
                        draft = null;
                        display();
                    }
                    @Override public void onDraftCancelled() {
                        draft = null;
                        display();
                    }
                    @Override public void onPaletteChosen(int index) {
                        color = index;
                        var selection = getPreferences(MODE_PRIVATE).edit().putInt("color", index);
                        if (index != Ink.CUSTOM) selection.putInt("lastPalette", index);
                        selection.apply();
                        appearance();
                        if (index != Ink.CUSTOM) lab.loadPreset(true, null, new Bundle());
                    }
                    @Override public void onOpenMotionTab() {
                        motionPage = true;
                        mode.select(1, true);
                        display(true);
                    }
                    @Override public void onStartEditSlot(int index) {
                        editingSlot = index;
                        pinnedColors = 0;
                        draft = ui.ink.asDraft();
                        display();
                    }
                });
        poster = res.poster();
        artwork = poster;
        mixer = res.mixer();
    }

    private void header() {
        mode = null;
        LinearLayout header = ui.row();
        heading = ui.label(new String[]{"律动", "弹力", "风格"}[page], 24, ui.text);
        heading.setMaxLines(1);
        heading.setAutoSizeTextTypeUniformWithConfiguration(15, 24, 1, TypedValue.COMPLEX_UNIT_SP);
        heading.setCompoundDrawablesWithIntrinsicBounds(ui.mark(Kind.FLOWER, 24, ui.accent), null, null, null);
        heading.setCompoundDrawablePadding(ui.px(8));
        header.addView(heading, ui.flex());
        if (page == 2) {
            mode = ui.choices(motionPage ? 1 : 0, "配色", "动效");
            mode.applyTheme(ComponentTheme.builder().set(ComponentTheme.Key.RAIL_HEIGHT, 48)
                    .set(ComponentTheme.Key.SWELL, 6).motion(lab.theme().motion()).build());
            mode.onChange(i -> {
                motionPage = i == 1;
                display(true);
            });
            header.addView(mode, ui.px(146), ui.px(48));
            header.addView(new View(this), ui.px(8), 1);
        }
        if (page == 0) {
            LensButton palette = new LensButton(this);
            palette.corners(14);
            palette.colors(ui.ink.paper(), ui.ink.paper(), 0);
            int title = Ink.legible(ui.ink.deep(), ui.ink.paper());
            TextView current = ui.label(ui.ink.name(), 13, title);
            current.setSingleLine();
            current.setEllipsize(TextUtils.TruncateAt.END);
            current.setMaxWidth(ui.px(82));
            current.setGravity(Gravity.CENTER);
            current.setCompoundDrawablesWithIntrinsicBounds(ui.mark(Kind.PALETTE, 17, title), null, null, null);
            current.setCompoundDrawablePadding(ui.px(6));
            palette.addView(current, new FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER));
            palette.setOnClickListener(v -> {
                page = 2;
                motionPage = false;
                nav.select(page, true);
                scroll.scrollTo(0, 0);
                display();
            });
            header.addView(palette, ui.px(92), ui.px(48));
            header.addView(new View(this), ui.px(10), 1);
        }
        LensButton theme = ui.circle(dark ? Kind.SUN : Kind.MOON, ui.face, ui.text, dark ? "切换浅色" : "切换深色");
        theme.corners(14);
        theme.setOnClickListener(v -> {
            dark = !dark;
            getPreferences(MODE_PRIVATE).edit().putBoolean("dark", dark).apply();
            display();
        });
        header.addView(theme, ui.px(48), ui.px(48));
        intro.addView(header, ui.line(WRAP_CONTENT, 0));
    }

    private void appearance() {
        ui.updatePalette(color == Ink.CUSTOM ? custom : Ink.SETS[color], dark);
        root.setBackgroundColor(ui.canvas);
        WindowInsetsController controller = getWindow().getInsetsController();
        int bars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        if (controller != null) controller.setSystemBarsAppearance(dark ? 0 : bars, bars);
        ui.styleNavigation(nav, color, dark, lab);
    }

    private boolean overlayOpen() {
        return root.getChildAt(root.getChildCount() - 1) instanceof Overlay;
    }

    private boolean previewActive() {
        return resumed && !dockController.isOpen() && !overlayOpen();
    }

    private void updatePoster() {
        boolean active = previewActive();
        if (poster != null) poster.set(mixer == null ? ui.ink : draft, scene, speed, height, playing && active);
        previewController.syncPlayback(active);
    }
}
