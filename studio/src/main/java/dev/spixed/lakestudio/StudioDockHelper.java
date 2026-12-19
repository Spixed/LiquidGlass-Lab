package dev.spixed.lakestudio;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.graphics.Rect;
import android.view.PixelCopy;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.function.Consumer;

import dev.spixed.lakestudio.Symbol.Shape;
import dev.spixed.prism.Dock;
import dev.spixed.prism.GlassStyle;
import dev.spixed.prism.GlassStyle.Role;
import dev.spixed.prism.GlassTuning;
import dev.spixed.prism.LensButton;
import dev.spixed.prism.Stage;

/** Builds the three-stop Dock and captures the page behind Studio's glass panels. */
final class StudioDockHelper {
    private static final int CAPTURE_TIMEOUT_MS = 96;
    private final StudioUi ui;

    StudioDockHelper(StudioUi ui) {
        this.ui = ui;
    }

    record BuiltDock(Dock dock, ImageView picture) { }

    BuiltDock createDock(Stage root, Insets safe, Bitmap lake, GlassStyle styleSheet, GlassTuning tuning, StudioLab lab) {
        Dock panel = new Dock(ui.host);
        panel.bottomInset(safe.bottom);
        float viewport = (root.getWidth() - safe.left - safe.right) / ui.dp;
        if (viewport >= 600) panel.maxWidth(Math.min(680, viewport * .86f));
        panel.setAccessibilityPaneTitle("底部面板");
        LinearLayout body = ui.column();
        body.setPadding(ui.px(26) + safe.left, 0, ui.px(26) + safe.right, ui.px(24));
        ScrollView window = new ScrollView(ui.host);
        window.setClipToPadding(false);
        window.setVerticalScrollBarEnabled(false);
        window.addView(body, new ScrollView.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        panel.surface().addView(window, ui.fill());
        LinearLayout top = ui.row();
        top.addView(ui.text("底部面板", 24, true), ui.weight());
        top.setMinimumHeight(ui.px(48));
        LensButton close = new LensButton(ui.host);
        close.setLayoutParams(new LinearLayout.LayoutParams(ui.px(40), ui.px(40)));
        ui.glyph(close, Shape.CLOSE, ui.ink, "关闭面板");
        close.setOnClickListener(v -> panel.close());
        close.material(styleSheet.forRole(Role.CIRCLE, tuning));
        top.addView(close);
        body.addView(top);
        TextView hint = ui.text("拖动把手或选择高度，观察背景怎样随面板升降而变化。", 15, false);
        hint.setLineSpacing(ui.px(4), 1);
        hint.setTextColor(ui.subtle);
        body.addView(hint, ui.spaced(18));
        LinearLayout stops = ui.row();
        String[] titles = {"紧凑", "半屏", "展开"};
        for (int i = 0; i < titles.length; i++) {
            Dock.Stop choice = Dock.Stop.values()[i + 1];
            if (i > 0) ui.space(stops, 8);
            LensButton control = new LensButton(ui.host);
            control.material(styleSheet.forRole(Role.BUTTON, tuning));
            control.addView(ui.center(titles[i], 15), ui.fill());
            control.setOnClickListener(v -> panel.show(choice));
            stops.addView(control, new LinearLayout.LayoutParams(0, ui.px(52), 1));
        }
        body.addView(stops, ui.spaced(24));
        ImageView sheetPicture = ui.photoView();
        sheetPicture.setImageBitmap(lake);
        body.addView(sheetPicture, ui.fixed(188, 24));
        panel.surface().material(styleSheet.forRole(Role.SHEET, tuning));
        panel.scrim(ui.night ? 0x7a02090d : 0x50081f24);
        panel.onSlide(remaining -> sheetPicture.setAlpha(Math.max(0, 1 - remaining / (158 * ui.dp))));
        lab.apply(panel);
        return new BuiltDock(panel, sheetPicture);
    }

    void capturePage(Stage root, Consumer<Bitmap> onCaptured) {
        int[] location = new int[2];
        root.getLocationInWindow(location);
        Rect viewport = new Rect(0, 0, root.getWidth(), root.getHeight());
        viewport.offsetTo(location[0], location[1]);
        if (viewport.isEmpty() || !root.isAttachedToWindow()) {
            onCaptured.accept(null);
            return;
        }
        Bitmap frame = Bitmap.createBitmap((viewport.width() + 3) / 4, (viewport.height() + 3) / 4,
                Bitmap.Config.ARGB_8888);
        // Both callbacks run on the UI thread. A late copy must never replace the fallback.
        class PageCopy implements PixelCopy.OnPixelCopyFinishedListener {
            final Runnable timeout = () -> onPixelCopyFinished(PixelCopy.ERROR_TIMEOUT);
            private boolean finished;

            @Override public void onPixelCopyFinished(int result) {
                if (finished) return;
                finished = true;
                root.removeCallbacks(timeout);
                onCaptured.accept(result == PixelCopy.SUCCESS ? frame : null);
            }
        }
        PageCopy copy = new PageCopy();
        root.postDelayed(copy.timeout, CAPTURE_TIMEOUT_MS);
        try {
            PixelCopy.request(ui.host.getWindow(), viewport, frame, copy, root.getHandler());
        } catch (IllegalArgumentException unavailable) {
            copy.onPixelCopyFinished(PixelCopy.ERROR_SOURCE_INVALID);
        }
    }

    Bitmap fallbackSnapshot(Stage root, Stage pages) {
        if (root.getWidth() <= 0 || root.getHeight() <= 0) return null;
        Bitmap frame = Bitmap.createBitmap((root.getWidth() + 3) / 4, (root.getHeight() + 3) / 4, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(frame);
        canvas.scale((float) frame.getWidth() / root.getWidth(), (float) frame.getHeight() / root.getHeight());
        pages.draw(canvas);
        return frame;
    }
}
