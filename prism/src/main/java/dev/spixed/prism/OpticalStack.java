package dev.spixed.prism;

import android.content.res.Resources;
import android.graphics.BlendMode;
import android.graphics.BlendModeColorFilter;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;

import java.util.ArrayList;

/** Reuses the same small, local render targets while a lens moves. */
final class OpticalStack {
    // A continuous corner passes through (.78, .78) on its unit diagonal: 2 * .78^p = 1.
    private static final float CORNER_POWER = (float) (Math.log(.5) / Math.log(.78));
    private static final int MODAL_PIXEL_BUDGET = 512 * 1024;
    final RenderNode output = new RenderNode("Prism finish");
    private final RenderNode input = new RenderNode("Prism cutout");
    private RenderNode composite;
    private boolean refreshComposite;
    private boolean retainDetail;
    private int surfaceAlpha = 255;
    private final ArrayList<RenderNode> steps = new ArrayList<>();
    private RuntimeShader kernel;
    private final Resources resources;
    private final boolean modal;
    private final float density;
    private final RectF crop = new RectF();
    private final RectF previousCrop = new RectF();
    private final RectF frame = new RectF();
    private Optics previous;
    private float lastRadius, lastX, lastY, lastForce;
    private int used;
    private int pyramidSteps;
    private float pyramidScale;
    final int border;

    OpticalStack(Resources resources) { this(resources, false); }

    OpticalStack(Resources resources, boolean modal) {
        this.resources = resources;
        this.modal = modal;
        density = resources.getDisplayMetrics().density;
        border = (int) Math.ceil(20 * density);
        output.setPivotX(0);
        output.setPivotY(0);
    }

    // A node no longer referenced by the window can lose its display list independently
    // of its Java lifetime. Keep the shader instances, but renew the recording on re-entry.
    void resume() { previous = null; }

    void refreshBacking() { refreshComposite = true; }

    boolean recorded() {
        if (!input.hasDisplayList() || !output.hasDisplayList()) return false;
        for (int i = 0; i < used; i++) {
            if (!steps.get(i).hasDisplayList()) return false;
        }
        return true;
    }

    // A pressed child extending beyond the parent rim should still see the scene.
    RenderNode backing(boolean navigation) {
        retainDetail = navigation;
        return backing();
    }

    RenderNode backing() {
        // Mix a little unfiltered detail into the navigation lens only. Opaque
        // rails and frosted materials still contribute their full surface.
        int alpha = 255;
        if (retainDetail && previous != null && previous.profile() != null && previous.profile().refraction() > .1f) {
            alpha -= Math.round((255 - (previous.tint() >>> 24)) * .30f);
        }
        if (composite == null) {
            composite = new RenderNode("Prism nested source");
            composite.setUseCompositingLayer(true, null);
        }
        int w = input.getWidth();
        int h = input.getHeight();
        if (composite.setPosition(0, 0, w, h) || refreshComposite || alpha != surfaceAlpha || !composite.hasDisplayList()) {
            surfaceAlpha = alpha;
            Canvas canvas = composite.beginRecording();
            canvas.drawRenderNode(input);
            if (surfaceAlpha < 255) canvas.saveLayerAlpha(0, 0, w, h, surfaceAlpha);
            canvas.drawRenderNode(output);
            if (surfaceAlpha < 255) canvas.restore();
            composite.endRecording();
            refreshComposite = false;
        }
        return composite;
    }

    Canvas start(int width, int height) {
        // Keep the origin fixed even when a nested surface changes sampling resolution.
        if (input.setPosition(0, 0, width + 2 * border, height + 2 * border)) {
            previous = null;
        }
        Canvas canvas = input.beginRecording();
        canvas.translate(border, border);
        return canvas;
    }

    void finish(RectF bounds, Optics material, float radius, float x, float y, float force) {
        input.endRecording();
        int w = input.getWidth();
        int h = input.getHeight();
        float halfW = w * .5f - border;
        float halfH = h * .5f - border;
        float cap = Math.min(halfW, halfH);
        float span = Math.max(.5f, Math.min(radius, cap));
        Optics.Profile model = material.profile();
        boolean continuous = model != null && model.continuous();
        float power = continuous && span < cap ? CORNER_POWER : 2;
        // The extra margin is for shadows and oversized descendants only. Keep the
        // convolution and the refraction inside this pane's own optical aperture.
        frame.set(border, border, w - border, h - border);
        crop.set(bounds);
        crop.offset(border, border);
        if (!crop.intersect(frame)) crop.set(frame);
        boolean sameGeometry = previous != null && crop.equals(previousCrop) && recorded();
        boolean rebuild = !sameGeometry || !material.equals(previous);
        if (rebuild) {
            filter(material, w, h, sameGeometry);
            previousCrop.set(crop);
            previous = material;
            if (composite != null) backing();
        }
        if (!rebuild && lastRadius == span && lastForce == force && (force == 0 || (lastX == x && lastY == y))) return;
        lastRadius = span;
        lastForce = force;
        lastX = x;
        lastY = y;
        RuntimeShader optic = Programs.forEffect(resources, R.raw.prism_optic);
        optic.setFloatUniform("origin", output.getWidth() * .5f, output.getHeight() * .5f);
        optic.setFloatUniform("pixelSize", output.getScaleX(), output.getScaleY());
        optic.setFloatUniform("extent", halfW, halfH);
        limit(optic, (float) output.getWidth() / w, (float) output.getHeight() / h);
        float shoulder = material.shoulder() * density;
        float path = density * material.bend();
        float ratio = .8f;
        float width = 1.35f * density;
        float spread = .2f;
        double angle = GlassStyle.LIGHT_ANGLE;
        if (model != null) {
            float lensRadius = span * (continuous ? 1.6f : 1);
            shoulder = Math.min(cap * model.thickness(), lensRadius);
            path = 4 * lensRadius * model.depth();
            ratio = Math.min(1, 1.1f - model.refraction());
            angle = model.angle();
            width = model.rimPixels();
            spread = model.spread();
        }
        angle = Math.toRadians(angle);
        optic.setFloatUniform("lighting", (float) Math.cos(angle), (float) Math.sin(angle), width, spread);
        float arc = power > 2 ? Math.min(cap, span * 1.6f) : span;
        optic.setFloatUniform("profile", arc, power, Math.max(.5f, shoulder), path);
        optic.setFloatUniform("finish", ratio, material.dispersion(), material.shine(), material.shadow());
        optic.setFloatUniform("fingertip", x - halfW, y - halfH, force);
        optic.setFloatUniform("unit", density);
        output.setRenderEffect(RenderEffect.createRuntimeShaderEffect(optic, "underlay"));
    }

    private void limit(RuntimeShader program, float sx, float sy) {
        float dx = Math.min(.55f, crop.width() * sx * .5f);
        float dy = Math.min(.55f, crop.height() * sy * .5f);
        program.setFloatUniform("crop", crop.left * sx + dx, crop.top * sy + dy,
                crop.right * sx - dx, crop.bottom * sy - dy);
    }

    private void filter(Optics material, int w, int h, boolean sameGeometry) {
        used = 0;
        RenderNode current = input;
        Optics.Profile model = material.profile();
        float scale = model != null ? model.sampling() : Math.min(1f, 8 / Math.max(1, material.blur() * density));
        if (material.focusRamp() > 0) scale = .5f;
        int sw = (int) Math.ceil(w * scale);
        int sh = (int) Math.ceil(h * scale);
        // A palette transition changes color processing on every frame but usually keeps
        // the same blur footprint. The recorded passes still point to the live input.
        if (material.blur() > 0) {
            if (sameGeometry && previous.blur() == material.blur() && pyramidScale == scale) {
                used = pyramidSteps;
                current = steps.get(used - 1);
            } else {
                current = pyramid(material.blur() * density, scale, sw, sh);
                pyramidSteps = used;
                pyramidScale = scale;
            }
        }
        if (material.focusRamp() > 0) {
            RuntimeShader focus = Programs.forEffect(resources, R.raw.prism_focus);
            limit(focus, (float) sw / w, (float) sh / h);
            focus.setFloatUniform("interval", border * scale, (h - border) * scale);
            focus.setFloatUniform("ramp", .6f, 0);
            Programs.rgba(focus, "fog", material.tint());
            float length = Math.min(30, material.focusRamp() * density * scale);
            focus.setFloatUniform("axis", length, 0);
            current = pass(current, focus, sw, sh);
            focus.setFloatUniform("axis", 0, length);
            current = pass(current, focus, sw, sh);
        }
        boolean tinted = material.tint() != 0 && material.focusRamp() == 0;
        boolean gradeColor = material.saturation() != 1 || (model != null && model.glaze() != 0);
        // A simple wash on prefiltered glass can share the refraction input pass.
        boolean directTint = tinted && current == input && !gradeColor && model != null
                && model.base() == BlendMode.SRC_OVER && material.shadow() == 0;
        if (gradeColor || (tinted && !directTint)) {
            RenderEffect effect = null;
            if (material.saturation() != 1) {
                RuntimeShader grade = Programs.forEffect(resources, R.raw.prism_grade);
                grade.setFloatUniform("chroma", material.saturation());
                effect = RenderEffect.createRuntimeShaderEffect(grade, "plane");
            }
            if (tinted) effect = blend(effect, material.tint(), model == null ? BlendMode.SRC_OVER : model.base());
            if (model != null && model.glaze() != 0) effect = blend(effect, model.glaze(), model.blend());
            current = layer(current, null, sw, sh, effect, 1);
        }
        while (steps.size() > used) steps.remove(steps.size() - 1).discardDisplayList();
        // Only the glass is filtered. Text, controls and their hit regions stay in view pixels.
        // Keep the same target from entry through rest, including the offscreen shadow margin.
        double scaleOut = 1;
        if (modal && material.blur() >= 4) {
            scaleOut = Math.max(.5, Math.min(1, Math.sqrt((double) MODAL_PIXEL_BUDGET / w / h)));
        }
        int targetW = (int) Math.ceil(w * scaleOut);
        int targetH = (int) Math.ceil(h * scaleOut);
        output.setScaleX((float) w / targetW);
        output.setScaleY((float) h / targetH);
        record(output, current, targetW, targetH, directTint ? material.tint() : 0);
    }

    private RenderEffect blend(RenderEffect base, int color, BlendMode mode) {
        BlendModeColorFilter tint = new BlendModeColorFilter(color, mode);
        return base == null ? RenderEffect.createColorFilterEffect(tint) : RenderEffect.createColorFilterEffect(tint, base);
    }

    private RenderNode pyramid(float pixels, float scale, int w, int h) {
        if (kernel == null) kernel = Programs.forEffect(resources, R.raw.prism_pyramid);
        int reach = (int) (pixels * scale + .00001f) * (int) (1 / scale);
        float sigma = reach / (float) Math.sqrt(3);
        float amount = Math.min(2, sigma * scale / 2.5f);
        float first = Math.min(1, amount);
        float second = Math.max(0, amount - 1);
        // Sum the squared sampling radii of each pass, expressed in source pixels.
        float variance = 5 * first * first + 4 * second * second;
        float stride = sigma * scale / (float) Math.sqrt(scale * scale + variance);
        kernel.setFloatUniform("stride", stride);
        RenderNode base = sample(input, w, h, false);
        if (amount == 0) return base;
        int midW = Math.max(1, w / 2);
        int midH = Math.max(1, h / 2);
        RenderNode mid = sample(base, midW, midH, false);
        if (second > 0) {
            RenderNode small = sample(mid, Math.max(1, w / 4), Math.max(1, h / 4), true);
            mid = recover(small, mid, second);
        }
        RenderNode wide = sample(mid, w, h, false);
        return first == 1 ? wide : recover(wide, base, first);
    }

    private RenderNode recover(RenderNode low, RenderNode detail, float amount) {
        return layer(low, amount < 1 ? detail : null, detail.getWidth(), detail.getHeight(), null, amount);
    }

    private RenderNode sample(RenderNode source, int width, int height, boolean ring) {
        kernel.setFloatUniform("expanding", ring ? 1 : 0);
        limit(kernel, (float) width / input.getWidth(), (float) height / input.getHeight());
        return pass(source, kernel, width, height);
    }

    private RenderNode pass(RenderNode from, RuntimeShader shader, int w, int h) {
        return layer(from, null, w, h, RenderEffect.createRuntimeShaderEffect(shader, "plane"), 1);
    }

    private RenderNode layer(RenderNode from, RenderNode detail, int w, int h, RenderEffect filter, float mix) {
        if (used == steps.size()) steps.add(new RenderNode("Prism filter " + used));
        RenderNode to = steps.get(used++);
        to.setRenderEffect(filter);
        if (detail == null) record(to, from, w, h, 0);
        else {
            to.setPosition(0, 0, w, h);
            Canvas canvas = to.beginRecording();
            canvas.drawRenderNode(detail);
            canvas.saveLayerAlpha(0, 0, w, h, Math.round(255 * mix));
            canvas.scale((float) w / from.getWidth(), (float) h / from.getHeight());
            canvas.drawRenderNode(from);
            canvas.restore();
            to.endRecording();
        }
        return to;
    }

    private void record(RenderNode to, RenderNode from, int w, int h, int tint) {
        to.setPosition(0, 0, w, h);
        Canvas canvas = to.beginRecording();
        canvas.scale((float) w / from.getWidth(), (float) h / from.getHeight());
        canvas.drawRenderNode(from);
        if (tint != 0) canvas.drawColor(tint);
        to.endRecording();
    }
}
