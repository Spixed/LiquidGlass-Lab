package dev.spixed.atelier;

import static dev.spixed.atelier.ComponentTheme.Key.*;

import android.content.Context;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.function.IntConsumer;

/** A segmented control or a navigation bar. Labels are always above the moving surface. */
public final class ChoiceRail extends RailBase {
    private final TextView[] labels;
    private final Track track;
    private final Path mask = new Path();
    private final RectF area = new RectF();
    private final RectF bounds = new RectF();
    private final Paint tint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean maskLabels;
    private final float density;
    private boolean navigation, vertical, capsule;

    /** Lay out items down the rail. Icons and labels remain upright. */
    public void setVertical(boolean value) {
        if (vertical == value) return;
        vertical = value;
        track.upright(value);
        requestLayout();
    }

    public boolean isVertical() { return vertical; }

    /** Use the actual short sides of the rail and inset indicator as their diameters. */
    public void capsule(boolean enabled) {
        capsule = enabled;
        updateCorners();
    }

    public boolean isCapsule() { return capsule; }

    private void updateCorners() {
        if (capsule) {
            float outer = Math.min(getWidth(), getHeight()) * .5f;
            float inner = Math.max(0, outer - (navigation ? inset : gap));
            corners(outer / density);
            lens.corners(inner / density);
        } else {
            corners(componentTheme().get(ComponentTheme.Key.OUTER_CORNER));
            lens.corners(componentTheme().get(ComponentTheme.Key.LENS_CORNER));
        }
    }

    boolean isNavigation() { return navigation; }
    private int inset, gap;
    private int highlighted = -1;
    private float pitch;
    private int ink = 0xff142633;
    private int accent = 0xff00625c;
    private IntConsumer onChange;

    public ChoiceRail(@NonNull Context context, @NonNull String... names) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        tint.setBlendMode(BlendMode.SRC_ATOP);
        track = new Track(this, names.length, this::positionLens, this::changed);
        lens.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(lens);
        labels = new TextView[names.length];
        for (int i = 0; i < labels.length; i++) {
            int index = i;
            TextView label = new TextView(context);
            label.setGravity(Gravity.CENTER);
            label.setText(names[i]);
            label.setIncludeFontPadding(false);
            label.setSingleLine();
            label.setFocusable(true);
            label.setOnClickListener(v -> { if (isEnabled()) track.activate(index); });
            labels[i] = label;
            addView(label);
        }
        applyTheme(ComponentTheme.defaults());
        if (getResources().getConfiguration().isNightModeActive()) ink = 0xfff5f3f1;
        refresh();
    }

    /** XML uses android:entries and an optional railHeight dimension. */
    public ChoiceRail(@NonNull Context context, @Nullable android.util.AttributeSet attrs) {
        this(context, readXml(context, attrs));
    }

    private record Xml(String[] names, float height) { }

    private static Xml readXml(Context context, android.util.AttributeSet attrs) {
        try (android.content.res.TypedArray values = context.obtainStyledAttributes(attrs, R.styleable.ChoiceRail)) {
            CharSequence[] entries = values.getTextArray(R.styleable.ChoiceRail_android_entries);
            if (entries == null) throw new IllegalArgumentException("ChoiceRail requires android:entries");
            String[] names = new String[entries.length];
            for (int i = 0; i < entries.length; i++) names[i] = entries[i].toString();
            float density = context.getResources().getDisplayMetrics().density;
            float height = values.getDimension(R.styleable.ChoiceRail_railHeight, density * RAIL_HEIGHT.initial);
            return new Xml(names, height / density);
        }
    }

    private ChoiceRail(Context context, Xml xml) {
        this(context, xml.names());
        setHeightDp(xml.height());
    }

    /** Preferred measured height in dp. Exact parent specifications win. */
    public void setHeightDp(float height) {
        applyTheme(componentTheme().toBuilder().set(RAIL_HEIGHT, height).build());
    }

    /** Change the rail and indicator springs while preserving the current selection. */
    public void setMotionTheme(@NonNull MotionTheme theme) { track.theme(theme); }

    @Override public void applyTheme(@NonNull ComponentTheme value) {
        super.applyTheme(value);
        lens.applyTheme(value);
        updateCorners();
        setMotionTheme(value.motion());
        for (TextView label : labels) {
            label.setTextSize(value.get(navigation ? NAV_SIZE : LABEL_SIZE));
            label.setCompoundDrawablePadding(px(ICON_PADDING));
        }
        requestLayout();
    }

    private int px(ComponentTheme.Key key) { return Math.round(density * componentTheme().get(key)); }

    public void icon(int index, @Nullable Drawable symbol) {
        navigation = true;
        track.navigation();
        labels[index].setCompoundDrawables(null, symbol, null, null);
        for (TextView label : labels) label.setTextSize(componentTheme().get(NAV_SIZE));
        requestLayout();
        refresh();
    }

    private void fitIcon(TextView label, int width, int height) {
        Drawable icon = label.getCompoundDrawables()[1];
        if (icon == null) return;
        int room = Math.max(1, height - label.getLineHeight());
        int padding = Math.min(px(ICON_PADDING), room / 3);
        int side = Math.max(1, Math.min(Math.min(width, room - padding), px(ICON_SIZE)));
        if (icon.getBounds().width() != side || icon.getBounds().height() != side) {
            icon.setBounds(0, 0, side, side);
            label.setCompoundDrawables(null, icon, null, null);
        }
        if (label.getCompoundDrawablePadding() != padding) label.setCompoundDrawablePadding(padding);
        int pad = Math.max(0, (room - side - padding) / 2);
        if (label.getPaddingTop() != pad) label.setPadding(0, pad, 0, pad);
    }

    @Override void labelColors(int normal, int selected) {
        ink = normal;
        accent = selected;
        refresh();
        invalidate();
    }

    public int selected() { return track.selection(); }
    public void onChange(@Nullable IntConsumer listener) { onChange = listener; }

    public void select(int index, boolean animate) {
        track.choose(index, animate);
        refresh();
    }

    private void changed() {
        refresh();
        if (onChange != null) onChange.accept(selected());
    }

    private void refresh() {
        for (int i = 0; i < labels.length; i++) labels[i].setSelected(i == selected());
        highlight(Math.round(track.visual(track.position())));
    }

    private void highlight(int index) {
        highlighted = index;
        for (int i = 0; i < labels.length; i++) {
            boolean active = i == index;
            TextView text = labels[i];
            text.setTypeface(active && !navigation ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            text.setTextColor(active ? accent : ink);
            Drawable top = text.getCompoundDrawables()[1];
            if (top != null) top.setTint(text.getCurrentTextColor());
        }
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int thickness = px(RAIL_HEIGHT);
        int length = px(ITEM_WIDTH) * labels.length;
        int w = resolveSize(vertical ? thickness : length, widthSpec);
        int h = resolveSize(vertical ? length : thickness, heightSpec);
        setMeasuredDimension(w, h);
        int along = vertical ? h : w;
        int across = vertical ? w : h;
        inset = navigation ? Math.min(px(INSET), Math.min(along / 8, across / 6)) : 0;
        pitch = Math.max(1f, (along - inset * 6f) / labels.length);
        gap = navigation ? 0 : Math.min(px(ComponentTheme.Key.SEGMENT_GAP), Math.min((int) pitch, across) / 3);
        for (int i = 0; i < getChildCount(); i++) {
            int main = Math.max(1, Math.round(pitch) + (i == 0 ? inset * 4 - 2 * gap : 0));
            int cross = Math.max(1, across - 2 * inset - (i == 0 ? 2 * gap : 0));
            int width = vertical ? cross : main;
            int height = vertical ? main : cross;
            if (navigation && i > 0) fitIcon(labels[i - 1], width, height);
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
        }
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int start = navigation ? inset : gap;
        lens.layout(start, start, start + lens.getMeasuredWidth(), start + lens.getMeasuredHeight());
        if (capsule) updateCorners();
        for (int i = 0; i < labels.length; i++) {
            int position = inset * 3 + Math.round(track.visual(i) * pitch);
            int left = vertical ? inset : position;
            int top = vertical ? position : inset;
            View child = labels[i];
            child.layout(left, top, left + child.getMeasuredWidth(), top + child.getMeasuredHeight());
        }
        positionLens();
    }

    private void positionLens() {
        float push = Math.max(0, track.pressure());
        float displacement = pitch * track.position();
        lens.setTranslationX(vertical ? 0 : displacement);
        lens.setTranslationY(vertical ? displacement : 0);
        float swell = componentTheme().get(SWELL) * density;
        float growX = vertical ? track.lift() : track.pressure();
        float growY = vertical ? track.pressure() : track.lift();
        lens.setScaleX((1 + swell * growX / Math.max(1, lens.getWidth())) * (1 + (vertical ? track.strainY() : track.strainX())));
        lens.setScaleY((1 + swell * growY / Math.max(1, lens.getHeight())) * (1 + (vertical ? track.strainX() : track.strainY())));
        float half = lens.getWidth() * .5f;
        float mid = lens.getHeight() * .5f;
        float cx = lens.getX() + half, cy = lens.getY() + mid;
        float x = half + (track.hotspotX(cx) - cx) / lens.getScaleX();
        float y = mid + (track.hotspotY(cy) - cy) / lens.getScaleY();
        lens.contact(track.raised(), Math.max(0, Math.min(2 * half, x)), Math.max(0, Math.min(2 * mid, y)));
        int nearest = Math.max(0, Math.min(labels.length - 1, Math.round(track.visual(track.position()))));
        if (highlighted != nearest) highlight(nearest);
        for (int i = 0; i < labels.length; i++) {
            float delta = track.position() - track.visual(i);
            float proximity = Math.max(0, 1 - Math.abs(delta));
            float follow = push * proximity * proximity;
            float offset = pitch * delta * follow * componentTheme().get(FOLLOW);
            labels[i].setTranslationX(vertical ? 0 : offset);
            labels[i].setTranslationY(vertical ? offset : 0);
            float zoom = navigation ? 1 + componentTheme().get(NAV_ZOOM) * track.raised() * Math.max(0, 1 - Math.abs(delta) / .9f)
                    : 1 + componentTheme().get(LABEL_ZOOM) * follow;
            labels[i].setScaleX(zoom);
            labels[i].setScaleY(zoom);
        }
        invalidate();
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        maskLabels = ink != accent && (lens.getScaleX() != 1 || lens.getScaleY() != 1
                || (vertical ? lens.getTranslationY() : lens.getTranslationX()) != pitch * track.visual(highlighted));
        if (maskLabels) {
            mask.rewind();
            float radius = lens.cornerRadius();
            mask.addRoundRect(0, 0, lens.getWidth(), lens.getHeight(), radius, radius, Path.Direction.CW);
            mask.transform(lens.getMatrix());
            mask.offset(lens.getLeft(), lens.getTop());
            mask.computeBounds(bounds, true);
        }
        super.dispatchDraw(canvas);
    }

    // Color only glyphs inside the moving aperture. Keep the text accessible as normal views.
    @Override protected boolean drawChild(Canvas canvas, View child, long time) {
        if (child == lens || !maskLabels) return super.drawChild(canvas, child, time);
        area.set(0, 0, child.getWidth(), child.getHeight());
        child.getMatrix().mapRect(area);
        area.offset(child.getLeft(), child.getTop());
        boolean active = child == labels[highlighted];
        if (!active && !RectF.intersects(area, bounds)) return super.drawChild(canvas, child, time);
        int save = canvas.saveLayer(area, null);
        boolean moving = super.drawChild(canvas, child, time);
        if (active) canvas.drawColor(ink, BlendMode.SRC_ATOP);
        tint.setColor(accent);
        canvas.drawPath(mask, tint);
        canvas.restoreToCount(save);
        return moving;
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) { return true; }
    @Override public boolean onTouchEvent(MotionEvent event) {
        boolean handled = track.touch(event, inset * 3 + pitch * .5f, pitch);
        if (handled && event.getActionMasked() == MotionEvent.ACTION_MOVE) positionLens();
        if (handled && event.getActionMasked() == MotionEvent.ACTION_UP) performClick();
        return handled;
    }
    @Override public boolean performClick() { return super.performClick(); }
}
