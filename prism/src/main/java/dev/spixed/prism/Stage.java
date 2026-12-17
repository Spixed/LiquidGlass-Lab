package dev.spixed.prism;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RenderNode;
import android.util.AttributeSet;
import android.view.View;
import android.widget.FrameLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** The first child supplies pixels for all later siblings and their descendants. */
public final class Stage extends FrameLayout {
    final RenderNode plate = new RenderNode("Prism source");
    private RenderNode thumbnail;

    public Stage(@NonNull Context context) { this(context, null); }

    public Stage(@NonNull Context context, @Nullable AttributeSet attributes) {
        super(context, attributes);
        setClipChildren(false);
        setClipToPadding(false);
    }

    /** Cache a complex foreground, e.g. scrolling content shared by a floating bar. */
    public void cacheSource(boolean enabled) {
        plate.setUseCompositingLayer(enabled, null);
        invalidate();
    }

    // Moving sheets sample a low-resolution copy. Its draw list references the live
    // scene, so a button can finish its release animation behind the modal surface.
    RenderNode reducedPlate() {
        if (thumbnail == null) {
            thumbnail = new RenderNode("Prism sheet source");
            thumbnail.setUseCompositingLayer(true, null);
        }
        int w = (getWidth() + 3) / 4;
        int h = (getHeight() + 3) / 4;
        if (thumbnail.setPosition(0, 0, w, h) || !thumbnail.hasDisplayList()) {
            Canvas canvas = thumbnail.beginRecording();
            canvas.scale((float) w / getWidth(), (float) h / getHeight());
            canvas.drawRenderNode(plate);
            thumbnail.endRecording();
        }
        return thumbnail;
    }

    @Override protected boolean drawChild(Canvas canvas, View child, long time) {
        if (!canvas.isHardwareAccelerated() || child != getChildAt(0)) {
            return super.drawChild(canvas, child, time);
        }
        plate.setPosition(0, 0, getWidth(), getHeight());
        Canvas layer = plate.beginRecording();
        boolean animating;
        try {
            animating = super.drawChild(layer, child, time);
        } finally {
            plate.endRecording();
        }
        canvas.drawRenderNode(plate);
        return animating;
    }

    @Override public void onViewRemoved(View child) {
        super.onViewRemoved(child);
        if (child instanceof Dock) thumbnail = null;
        else plate.discardDisplayList();
        invalidate();
    }

    @Override protected void onDetachedFromWindow() {
        thumbnail = null;
        plate.discardDisplayList();
        super.onDetachedFromWindow();
    }
}
