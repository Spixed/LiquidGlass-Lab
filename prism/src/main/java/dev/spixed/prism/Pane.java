package dev.spixed.prism;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** A glass surface. Descendants see the finished surface, excluding its text and controls. */
public class Pane extends FrameLayout {
    private static final ViewOutlineProvider ACTION_OUTLINE = new ViewOutlineProvider() {
        @Override public void getOutline(View view, Outline outline) {
            outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), ((Pane) view).cornerRadius());
        }
    };
    private final Matrix relative = new Matrix();
    private final Matrix lastDrawn = new Matrix();
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF valid = new RectF();
    private final Rect visible = new Rect();
    private final ViewTreeObserver.OnPreDrawListener tracker = this::track;
    private Optics optics = Optics.clear(0x35ffffff);
    private Optics panelField;
    private OpticalStack stack;
    private View source;
    private TextView caption;
    private final Matrix captionTransform = new Matrix();
    private final Matrix previousCaption = new Matrix();
    private boolean captionVisible;
    private Bitmap image;
    private Bitmap snapshot;
    private BitmapShader fallback;
    private float radius = Float.MAX_VALUE;
    private float hotspotX, hotspotY, pressure;
    private int sourceTint;

    private ComponentTheme theme = ComponentTheme.defaults();

    /** Apply instance geometry and motion. Explicit colors and material remain caller-controlled. */
    public void applyTheme(@NonNull ComponentTheme value) {
        theme = java.util.Objects.requireNonNull(value);
        invalidate();
    }

    @NonNull public final ComponentTheme componentTheme() { return theme; }

    public Pane(@NonNull Context context) { this(context, null); }

    public Pane(@NonNull Context context, @Nullable AttributeSet attributes) {
        super(context, attributes);
        setClipChildren(false);
        setClipToPadding(false);
        setWillNotDraw(false);
    }

    void overlayColor(int color) {
        if (this instanceof Notice) material(Optics.overlay(color, 120, 2.5f, .5f));
        else if (this instanceof LensButton) {
            material(Optics.overlay(color, 56, 0, 1).onFilteredPanel());
            setOutlineProvider(ACTION_OUTLINE);
            setClipToOutline(true);
        } else if (getParent() instanceof Dock) material(Optics.overlay(color, 128, 14, .125f));
        else if (getParent() instanceof InputPrompt) material(Optics.overlay(color, 120, 8, .25f));
        else material(Optics.overlay(color, 112, 5, .5f));
    }

    void fieldColor(int color) {
        material(Optics.overlay(color, 96, 2, .5f));
        panelField = optics.onFilteredPanel();
    }

    public void material(@NonNull Optics value) {
        if (!optics.equals(value) || panelField != null) {
            optics = java.util.Objects.requireNonNull(value);
            panelField = null;
            invalidate();
        }
    }

    @NonNull public Optics material() { return optics; }

    /** Include a preceding sibling's lettering in the optical input, before blur and refraction. */
    public void underlay(@Nullable TextView label) {
        if (label != null && (!(getParent() instanceof android.view.ViewGroup group)
                || label.getParent() != group || group.indexOfChild(label) >= group.indexOfChild(this))) {
            throw new IllegalArgumentException("Add the caption before the lens in the same container");
        }
        caption = label;
        invalidate();
    }

    @Override public boolean performClick() { return super.performClick(); }

    public void corners(float dp) {
        if (!(dp >= 0)) throw new IllegalArgumentException("Corner size must be non-negative");
        radius = dp * getResources().getDisplayMetrics().density;
        if (getClipToOutline()) invalidateOutline();
        invalidate();
    }

    final float cornerRadius() { return Math.min(radius, Math.min(getWidth(), getHeight()) * .5f); }

    /** A center-cropped picture overrides the scene. Pass null to rejoin the live scene. */
    public void picture(@Nullable Bitmap value) {
        if (image == value) return;
        image = value;
        fallback = null;
        invalidate();
    }

    /** Substitute a flattened Stage image while keeping sampling locked to the Stage's coordinates. */
    public void sceneSnapshot(@Nullable Bitmap frame) {
        if (frame == snapshot) return;
        snapshot = frame;
        invalidate();
    }

    final void feedback(float x, float y, float amount) { glint(x, y, amount); }

    protected final void glint(float x, float y, float amount) {
        hotspotX = x;
        hotspotY = y;
        pressure = Math.max(0, Math.min(1, amount));
        invalidate();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnPreDrawListener(tracker);
    }

    @Override protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnPreDrawListener(tracker);
        source = null;
        stack = null;
        super.onDetachedFromWindow();
    }

    private View locate() {
        View item = this;
        while (item.getParent() instanceof View parent) {
            if (parent instanceof Pane) return parent;
            if (parent instanceof Stage stage && stage.getChildAt(0) != item) {
                View first = stage.getChildAt(0);
                if (first != null && first.getVisibility() == VISIBLE) return stage;
            }
            item = parent;
        }
        return null;
    }

    protected boolean usesBackdrop() { return true; }

    final void resumeBackdrop() {
        if (stack != null) stack.resume();
        if (source instanceof Pane parent && parent.stack != null) parent.stack.refreshBacking();
        invalidate();
    }

    /** Tint applied to the sampled scene before filtering, useful above mixed-contrast content. */
    public void sourceTint(int color) {
        if (sourceTint == color) return;
        sourceTint = color;
        invalidate();
    }

    private boolean track() {
        if (!usesBackdrop() || !isShown() || !isHardwareAccelerated()) return true;
        if (stack != null && !stack.recorded() && getLocalVisibleRect(visible)) invalidate();
        if (caption != null && (mapCaption() != captionVisible || caption.isDirty()
                || !previousCaption.equals(captionTransform))) invalidate();
        if (image != null) return true;
        View next = locate();
        if (source != next) {
            source = next;
            invalidate();
        }
        if (source != null) {
            mapSource();
            if (!lastDrawn.equals(relative)) invalidate();
        }
        return true;
    }

    private void mapSource() {
        relative.reset();
        // Keep movement shared with the enclosing glass out of the transform. A round
        // trip through screen coordinates produces different subpixel errors each frame.
        if (source instanceof Pane) {
            View item = this;
            while (item != source) {
                View parent = (View) item.getParent();
                relative.postConcat(item.getMatrix());
                relative.postTranslate(item.getLeft() - parent.getScrollX(), item.getTop() - parent.getScrollY());
                item = parent;
            }
            if (!relative.invert(relative)) relative.reset();
            return;
        }
        source.transformMatrixToGlobal(relative);
        // These single-stop panels translate as a unit. Keep the glass registered to the
        // landing position, including the IME endpoint, for the entire spring trajectory.
        if (source instanceof Stage && optics.blur() >= 4) {
            if (getParent() instanceof InputPrompt prompt) {
                mapPanel(prompt, -Math.max(0, prompt.keyboard - prompt.safe.bottom));
                return;
            }
            if (getParent() instanceof Dock dock && dock.getParent() instanceof FormSheet form) {
                mapPanel(dock, dock.getHeight() - getHeight() - form.keyboard);
                return;
            }
        }
        transformMatrixToLocal(relative);
    }

    private void mapPanel(View parent, int targetTranslationY) {
        parent.transformMatrixToLocal(relative);
        relative.postTranslate(parent.getScrollX() - getX(), parent.getScrollY() - getTop() - targetTranslationY);
    }

    private boolean mapCaption() {
        captionTransform.reset();
        if (caption == null || caption.getParent() != getParent() || caption.getVisibility() != VISIBLE) return false;
        caption.transformMatrixToGlobal(captionTransform);
        transformMatrixToLocal(captionTransform);
        return true;
    }

    private BitmapShader imageBrush(int w, int h) {
        if (fallback == null) fallback = new BitmapShader(image, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        float scale = Math.max((float) w / image.getWidth(), (float) h / image.getHeight());
        relative.setScale(scale, scale);
        relative.postTranslate((w - scale * image.getWidth()) / 2, (h - scale * image.getHeight()) / 2);
        fallback.setLocalMatrix(relative);
        return fallback;
    }

    private void drawPreview(Canvas canvas, int w, int h) {
        float corner = cornerRadius();
        if (image != null && image.getConfig() != Bitmap.Config.HARDWARE) {
            brush.setShader(imageBrush(w, h));
            brush.setAlpha(255);
            canvas.drawRoundRect(0, 0, w, h, corner, corner, brush);
            brush.setShader(null);
        }
        brush.setColor(optics.tint());
        canvas.drawRoundRect(0, 0, w, h, corner, corner, brush);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) return;
        if (!canvas.isHardwareAccelerated() || isInEditMode()) {
            drawPreview(canvas, w, h);
            return;
        }
        source = image == null ? locate() : null;
        RenderNode parentLayer = null;
        Optics material = optics;
        int padding = 0;
        boolean frozen = snapshot != null && source instanceof Stage;
        boolean risingModal = getParent() instanceof Dock || getParent() instanceof InputPrompt;
        boolean sheet = risingModal && optics.blur() >= 4;
        if (!frozen && source instanceof Stage stage) parentLayer = sheet ? stage.reducedPlate() : stage.plate;
        if (source instanceof Pane pane && pane.stack != null) {
            boolean navigation = this instanceof RailBase.Indicator && pane instanceof ChoiceRail rail && rail.isNavigation();
            boolean modalParent = pane.getParent() instanceof Dock || pane.getParent() instanceof InputPrompt;
            if (modalParent && panelField != null && pane.optics.blur() >= 4) material = panelField;
            parentLayer = modalParent ? pane.stack.output : pane.stack.backing(navigation);
            padding = pane.stack.border;
        }
        if (!frozen && image == null && (parentLayer == null || !parentLayer.hasDisplayList())) {
            drawPreview(canvas, w, h);
            lastDrawn.reset();
            return;
        }
        if (stack == null) {
            boolean form = getParent() instanceof Dock dock && dock.getParent() instanceof FormSheet;
            stack = new OpticalStack(getResources(), form || getParent() instanceof InputPrompt);
        }
        Canvas capture = stack.start(w, h);
        int base = capture.save();
        if (image != null) {
            float scale = Math.max((float) w / image.getWidth(), (float) h / image.getHeight());
            float left = (w - image.getWidth() * scale) * .5f;
            float top = (h - image.getHeight() * scale) * .5f;
            valid.set(left, top, w - left, h - top);
            brush.setAlpha(255);
            capture.drawBitmap(image, null, valid, brush);
        } else {
            mapSource();
            lastDrawn.set(relative);
            capture.concat(relative);
            capture.translate(-padding, -padding);
            valid.set(-padding, -padding, source.getWidth() + padding, source.getHeight() + padding);
            if (frozen) {
                brush.setAlpha(255);
                capture.drawBitmap(snapshot, null, valid, brush);
            } else {
                if (sheet && source instanceof Stage) {
                    capture.scale((float) source.getWidth() / parentLayer.getWidth(),
                            (float) source.getHeight() / parentLayer.getHeight());
                }
                capture.drawRenderNode(parentLayer);
            }
            // A sheet or prompt rises through the window edge. Reflect the missing portion so its
            // filter aperture remains fixed instead of rebuilding every pass on each frame.
            boolean mirror = source instanceof Stage && risingModal;
            if (mirror) {
                capture.translate(0, 2f * (frozen ? source.getHeight() : parentLayer.getHeight()));
                capture.scale(1, -1);
                if (frozen) capture.drawBitmap(snapshot, null, valid, brush);
                else capture.drawRenderNode(parentLayer);
            }
            relative.mapRect(valid);
            if (mirror) valid.bottom = Math.max(h, valid.bottom);
        }
        capture.restoreToCount(base);
        captionVisible = mapCaption();
        if (captionVisible) {
            int beforeLabel = capture.save();
            capture.concat(captionTransform);
            if (!capture.quickReject(0, 0, caption.getWidth(), caption.getHeight())) caption.draw(capture);
            capture.restoreToCount(beforeLabel);
        }
        previousCaption.set(captionTransform);
        if (sourceTint != 0) capture.drawColor(sourceTint);
        stack.finish(valid, material, radius, hotspotX, hotspotY, pressure);
        int saved = canvas.save();
        canvas.translate(-stack.border, -stack.border);
        canvas.drawRenderNode(stack.output);
        canvas.restoreToCount(saved);
    }
}
