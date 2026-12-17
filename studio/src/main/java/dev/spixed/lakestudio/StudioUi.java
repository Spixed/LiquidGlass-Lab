package dev.spixed.lakestudio;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import dev.spixed.lakestudio.Symbol.Shape;
import dev.spixed.prism.ChoiceRail;
import dev.spixed.prism.GlassStyle;
import dev.spixed.prism.GlassStyle.Role;
import dev.spixed.prism.GlassTuning;
import dev.spixed.prism.LensButton;
import dev.spixed.prism.Pane;
import dev.spixed.prism.Stage;

/** Shared view and glass-control builders for StudioActivity and its page/dock helpers. */
final class StudioUi {
    final Activity host;
    final float dp;
    boolean night;
    int ink, subtle, accent;

    StudioUi(Activity host) {
        this.host = host;
        this.dp = host.getResources().getDisplayMetrics().density;
    }

    void updateColors(boolean isNight) {
        night = isNight;
        ink = night ? 0xfff5fbfb : 0xff102f30;
        subtle = night ? 0xffd1e5e4 : 0xff294946;
        accent = night ? 0xff70e6d2 : 0xff00645e;
    }

    ImageView photoView() {
        ImageView art = new ImageView(host);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        art.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), px(24));
            }
        });
        art.setClipToOutline(true);
        return art;
    }

    Stage photoStage(boolean zoom, Supplier<Bitmap> lake, List<Runnable> bindings) {
        Stage photo = new Stage(host);
        photo.setClipChildren(true);
        ImageView art = photoView();
        photo.setOutlineProvider(art.getOutlineProvider());
        photo.setClipToOutline(true);
        art.setClipToOutline(false);
        if (zoom) {
            art.setScaleType(ImageView.ScaleType.MATRIX);
            art.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> focusCabin(art, lake.get()));
        }
        bindings.add(() -> {
            Bitmap bmp = lake.get();
            if (bmp == null || art.getDrawable() != null) return;
            art.setImageBitmap(bmp);
            if (zoom) focusCabin(art, bmp);
        });
        photo.addView(art, fill());
        return photo;
    }

    void focusCabin(ImageView art, Bitmap lake) {
        if (lake == null || art.getWidth() == 0) return;
        float w = art.getWidth();
        float h = art.getHeight();
        float scale = Math.max(w / (lake.getWidth() * .57f), h / (lake.getHeight() * .46f));
        Matrix matrix = new Matrix();
        matrix.setScale(scale, scale);
        matrix.postTranslate(w * .5f - scale * lake.getWidth() * .63f,
                h * .5f - scale * lake.getHeight() * .74f);
        art.setImageMatrix(matrix);
    }

    ChoiceRail rail(int selected, IntConsumer listener, Supplier<GlassStyle> styleSheet,
                    Supplier<GlassTuning> tuning, List<Runnable> bindings, String... options) {
        ChoiceRail row = new ChoiceRail(host, options);
        row.select(selected, false);
        row.onChange(listener);
        int label = night ? 0xfff7f8f9 : 0xff171919;
        bindings.add(() -> {
            row.palette(label, label, styleSheet.get().raised(false, tuning.get()));
            row.selectionColor(night ? 0x1fffffff : 0x15000000);
            row.material(styleSheet.get().forRole(Role.SEGMENTS, tuning.get()));
        });
        return row;
    }

    LinearLayout card(LinearLayout content, int gap, boolean preview,
                      Supplier<GlassStyle> styleSheet, Supplier<GlassTuning> tuning, List<Runnable> bindings) {
        Pane box = new Pane(host);
        box.corners(28);
        if (!preview) bindings.add(() -> box.material(styleSheet.get().forRole(Role.CARD, tuning.get())));
        LinearLayout inside = column();
        int pad = px(20);
        inside.setPadding(pad, pad, pad, pad);
        box.addView(inside, new FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        content.addView(box, spaced(gap));
        return inside;
    }

    LensButton button(String name, View.OnClickListener listener,
                      Supplier<GlassStyle> styleSheet, Supplier<GlassTuning> tuning, List<Runnable> bindings) {
        LensButton control = new LensButton(host);
        control.addView(center(name, 15), fill());
        control.setOnClickListener(listener);
        bindings.add(() -> control.material(styleSheet.get().forRole(Role.BUTTON, tuning.get())));
        return control;
    }

    LensButton action(LinearLayout row, String title, View.OnClickListener listener,
                      Supplier<GlassStyle> styleSheet, Supplier<GlassTuning> tuning, List<Runnable> bindings) {
        FrameLayout group = new FrameLayout(host);
        group.setClipChildren(false);
        TextView caption = center(title, 12);
        caption.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams below = new FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        below.topMargin = px(62);
        group.addView(caption, below);
        LensButton button = circle(50, title, listener, styleSheet, tuning, bindings);
        button.travel(22, 38);
        group.addView(button, new FrameLayout.LayoutParams(px(50), px(50), Gravity.CENTER_HORIZONTAL));
        button.underlay(caption);
        row.addView(group, weight());
        return button;
    }

    LensButton circle(int size, String name, View.OnClickListener listener,
                      Supplier<GlassStyle> styleSheet, Supplier<GlassTuning> tuning, List<Runnable> bindings) {
        LensButton circle = new LensButton(host);
        circle.setContentDescription(name);
        circle.setLayoutParams(new LinearLayout.LayoutParams(px(size), px(size)));
        circle.setOnClickListener(listener);
        bindings.add(() -> circle.material(styleSheet.get().forRole(Role.CIRCLE, tuning.get())));
        return circle;
    }

    void actionState(LensButton button, Shape shape, String name, int color) {
        glyph(button, shape, color, name);
        FrameLayout group = (FrameLayout) button.getParent();
        ((TextView) group.getChildAt(0)).setText(name);
    }

    void glyph(LensButton button, Shape shape, int color, String title) {
        ImageView picture = (ImageView) button.getChildAt(0);
        if (picture == null) {
            picture = new ImageView(host);
            button.addView(picture, new FrameLayout.LayoutParams(px(23), px(23), Gravity.CENTER));
        }
        if (picture.getTag() != shape) {
            picture.setImageDrawable(new Symbol(shape, px(23), color));
            picture.setTag(shape);
        }
        picture.getDrawable().setTint(color);
        button.setContentDescription(title);
    }

    void detail(LinearLayout content, String value) {
        TextView description = text(value, 14, false);
        description.setLineSpacing(px(3), 1);
        description.setTextColor(subtle);
        append(content, description, 10);
    }

    void append(LinearLayout content, View view, int margin) { append(content, view, spaced(margin)); }

    void append(LinearLayout content, View view, LinearLayout.LayoutParams params) {
        params.leftMargin = params.rightMargin = px(4);
        content.addView(view, params);
    }

    void space(LinearLayout line, int gap) { line.addView(new View(host), px(gap), 1); }

    int px(float value) { return Math.round(value * dp); }
    FrameLayout.LayoutParams fill() { return new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT); }
    LinearLayout.LayoutParams weight() { return new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1); }

    LinearLayout.LayoutParams fixed(int height, int top) {
        LinearLayout.LayoutParams params = spaced(top);
        params.height = px(height);
        return params;
    }

    LinearLayout.LayoutParams spaced(int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.topMargin = px(top);
        return params;
    }

    LinearLayout column() {
        LinearLayout group = new LinearLayout(host);
        group.setOrientation(LinearLayout.VERTICAL);
        group.setClipChildren(false);
        group.setClipToPadding(false);
        return group;
    }

    LinearLayout row() {
        LinearLayout line = column();
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        return line;
    }

    TextView text(String value, int size, boolean heavy) {
        TextView text = new TextView(host);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(ink);
        text.setIncludeFontPadding(false);
        if (heavy) text.setTypeface(Typeface.DEFAULT_BOLD);
        return text;
    }

    TextView center(String value, int size) {
        TextView label = text(value, size, false);
        label.setGravity(Gravity.CENTER);
        return label;
    }
}
