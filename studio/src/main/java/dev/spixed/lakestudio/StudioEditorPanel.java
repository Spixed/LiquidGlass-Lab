package dev.spixed.lakestudio;

import android.animation.ArgbEvaluator;
import android.graphics.Color;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;

import dev.spixed.prism.GlassStyle;
import dev.spixed.prism.GlassTuning;
import dev.spixed.prism.Optics;
import dev.spixed.prism.Pane;

/** Keep the optical layer viewport-sized even when a long parameter page is expanded. */
@android.annotation.SuppressLint("ViewConstructor") // Created around an existing editor or preview, never inflated.
final class StudioEditorPanel extends FrameLayout {
    private final ArgbEvaluator colors = new ArgbEvaluator();
    private final Pane glass;
    private final int overscan;
    private final int[] position = new int[2];
    private final ViewTreeObserver.OnScrollChangedListener followScroll = this::alignGlass;

    StudioEditorPanel(StudioUi ui, View controls) {
        super(ui.host);
        overscan = ui.px(40);
        glass = new Pane(ui.host);
        glass.corners(22);
        glass.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(glass, LayoutParams.MATCH_PARENT, 0);
        controls.setBackground(null);
        addView(controls, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
    }

    void update(GlassStyle style, GlassTuning tuning) {
        Optics card = style.forRole(GlassStyle.Role.CARD, tuning);
        // Leave some scene visible and protect text contrast even at the editor's alpha extremes.
        int pigment = card.tint();
        int neutral = style.dark() ? 0xff10141d : Color.WHITE;
        int wash = (int) colors.evaluate(.72f, pigment | 0xff000000, neutral);
        int alpha = Math.max(128, Math.min(164, Color.alpha(pigment) + 24));
        Optics.Profile profile = card.profile();
        Optics.Profile surface = new Optics.Profile(.125f, .4f, .12f, .48f, profile.angle(),
                3, .3f, profile.base(), 0, profile.blend(), true);
        glass.material(new Optics((wash & 0xffffff) | (alpha << 24), Math.max(12, Math.min(36, card.blur())),
                0, 0, 0, 1, .75f, .10f, 0, surface));
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        super.onMeasure(widthSpec, heightSpec);
        int viewport = getRootView().getHeight();
        if (viewport == 0) viewport = getResources().getDisplayMetrics().heightPixels;
        int height = Math.min(getMeasuredHeight(), viewport + 2 * overscan);
        glass.measure(MeasureSpec.makeMeasureSpec(getMeasuredWidth(), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        alignGlass();
    }

    private void alignGlass() {
        getLocationInWindow(position);
        glass.setTranslationY(Math.max(0, Math.min(getHeight() - glass.getHeight(), -position[1] - overscan)));
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnScrollChangedListener(followScroll);
    }

    @Override protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnScrollChangedListener(followScroll);
        super.onDetachedFromWindow();
    }
}
