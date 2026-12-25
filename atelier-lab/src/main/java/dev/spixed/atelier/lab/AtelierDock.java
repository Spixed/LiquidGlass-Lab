package dev.spixed.atelier.lab;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.graphics.Insets;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import dev.spixed.atelier.ComponentTheme;
import dev.spixed.atelier.Dock;
import dev.spixed.atelier.LensButton;

/** Builds and manages the three-stop interactive Dock modal for Atelier. */
final class AtelierDock {
    private final AtelierUi ui;
    private final FrameLayout root;
    private final View nav;
    private final View workspace;
    private final AtelierLab lab;
    private final Runnable onStateChanged;
    private Dock dock;

    AtelierDock(AtelierUi ui, FrameLayout root, View nav, View workspace, AtelierLab lab, Runnable onStateChanged) {
        this.ui = ui;
        this.root = root;
        this.nav = nav;
        this.workspace = workspace;
        this.lab = lab;
        this.onStateChanged = onStateChanged;
    }

    boolean isOpen() { return dock != null; }

    int savedStopOrdinal() { return dock == null ? 0 : dock.destination().ordinal(); }

    void close() {
        if (dock != null) dock.close();
    }

    void updateBounds(Insets insets, boolean wide, int width) {
        if (dock == null) return;
        dock.bottomInset(insets.bottom);
        dock.maxWidth(wide ? Math.min(680, width / ui.dp * .86f) : Float.MAX_VALUE);
    }

    void open(Dock.Stop stop, Insets insets, int scene, int speed, int height) {
        if (dock != null) return;
        dock = new Dock(ui.host);
        onStateChanged.run();
        dock.bottomInset(insets.bottom);
        dock.surface().colors(ui.face, ui.face, ui.edge);
        dock.setAccessibilityPaneTitle("停靠面板");
        root.addView(dock, MATCH_PARENT, MATCH_PARENT);
        int width = root.getWidth() - insets.left - insets.right;
        boolean columns = width >= ui.px(600);
        int side = ui.px(22);
        if (columns) dock.maxWidth(Math.min(680, width / ui.dp * .86f));
        LinearLayout content = columns ? ui.row() : ui.column();
        content.setGravity(Gravity.TOP);
        content.setPadding(side + (columns ? 0 : insets.left), 0, side + (columns ? 0 : insets.right), ui.px(16));
        LinearLayout list = ui.column();
        content.addView(list, columns ? ui.flex() : ui.line(WRAP_CONTENT, 0));
        ScrollView viewport = new ScrollView(ui.host);
        viewport.setFillViewport(columns);
        viewport.addView(content, MATCH_PARENT, WRAP_CONTENT);
        dock.surface().addView(viewport, MATCH_PARENT, MATCH_PARENT);
        LinearLayout actions = ui.row();
        Dock.Stop[] stops = {Dock.Stop.LOW, Dock.Stop.MIDDLE, Dock.Stop.HIGH};
        String[] names = {"紧凑", "半屏", "展开"};
        for (int i = 0; i < names.length; i++) {
            LensButton key = new LensButton(ui.host);
            key.corners(13);
            key.colors(ui.ink.paper(), Ink.mix(ui.ink.paper(), ui.accent, .12f), ui.edge);
            TextView word = ui.label(names[i], 15, Ink.legible(ui.ink.deep(), ui.ink.paper()));
            word.setGravity(Gravity.CENTER);
            key.addView(word, MATCH_PARENT, MATCH_PARENT);
            Dock.Stop target = stops[i];
            key.setOnClickListener(v -> dock.show(target));
            if (i > 0) actions.addView(new View(ui.host), ui.px(10), 1);
            actions.addView(key, new LinearLayout.LayoutParams(0, ui.px(48), 1));
        }
        list.addView(actions, ui.line(WRAP_CONTENT, 6));
        TextView hint = ui.label("拖动顶部把手，试试不同的停靠高度。", 15, ui.quiet);
        list.addView(hint, ui.line(WRAP_CONTENT, columns ? 14 : 24));
        Poster print = new Poster(ui.host);
        print.set(ui.ink, scene, speed, height, false);
        if (columns) {
            content.addView(new View(ui.host), ui.px(20), 1);
            int printHeight = Math.min(ui.px(242), Math.max(ui.px(140), (root.getHeight() - insets.top - insets.bottom) / 2));
            content.addView(print, new LinearLayout.LayoutParams(0, printHeight, 1));
        } else {
            list.addView(print, ui.line(178, 18));
        }
        LensButton close = new LensButton(ui.host);
        close.corners(14);
        close.colors(ui.text, ui.accent, ui.edge);
        TextView done = ui.label("完成", 16, ui.canvas);
        done.setGravity(Gravity.CENTER);
        close.addView(done, MATCH_PARENT, MATCH_PARENT);
        close.setOnClickListener(v -> dock.close());
        list.addView(close, ui.line(48, columns ? 14 : 22));
        dock.onSlide(remaining -> {
            int fullHeight = viewport.getHeight();
            int visible = fullHeight - remaining;
            if (remaining > 0 && viewport.getScrollY() != 0) viewport.scrollTo(0, 0);
            int previewStart = columns ? ui.px(64) : Math.max(ui.px(64), fullHeight - print.getBottom());
            reveal(hint, remaining, Math.max(ui.px(96), fullHeight - hint.getBottom()));
            reveal(print, remaining, previewStart);
            reveal(close, remaining, columns ? ui.px(40) : Math.max(ui.px(32), fullHeight - close.getBottom()));
            if (columns) {
                float centered = 1 - print.getAlpha();
                list.setTranslationX((print.getLeft() - list.getLeft()) * .5f * centered);
                float actionSpace = hint.getBottom() + close.getAlpha() * (close.getBottom() - hint.getBottom());
                float centerY = Math.max(0, (visible - actionSpace) * .5f);
                list.setTranslationY(centerY - list.getTop());
                print.setTranslationY(Math.max(0, (visible - print.getHeight()) * .5f));
            } else {
                float space = Math.max(0, visible - hint.getBottom());
                float untilPreview = Math.max(0, remaining - previewStart);
                float shift = Math.min(space * .5f, Math.min(ui.px(56), untilPreview * 1.25f));
                actions.setTranslationY(shift);
                hint.setTranslationY(shift);
            }
            close.setEnabled(close.getAlpha() == 1);
        });
        nav.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        workspace.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        dock.onClosed(() -> {
            Dock prior = dock;
            dock = null;
            root.post(() -> root.removeView(prior));
            nav.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            workspace.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            onStateChanged.run();
        });
        lab.apply(dock);
        // Leave a distinct middle stop when landscape height compresses the two upper stops.
        if (columns && !lab.changed("MIDDLE")) {
            ComponentTheme theme = lab.theme();
            float ceiling = (root.getHeight() - insets.bottom) / ui.dp - theme.get(ComponentTheme.Key.TOP_GAP);
            float middle = Math.min(theme.get(ComponentTheme.Key.MIDDLE), ceiling - 72);
            if (middle > theme.get(ComponentTheme.Key.LOW)) {
                dock.applyTheme(theme.toBuilder().set(ComponentTheme.Key.MIDDLE, middle).build());
            }
        }
        dock.show(stop);
    }

    private void reveal(View item, int remaining, int range) {
        float t = Math.min(1, Math.max(0, (range - remaining) / (float) Math.min(range, ui.px(60))));
        item.setAlpha(t * t * (3 - 2 * t));
        item.setVisibility(t == 0 ? View.INVISIBLE : View.VISIBLE);
    }
}
