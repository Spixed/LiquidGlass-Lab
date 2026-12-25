package dev.spixed.atelier;

import static dev.spixed.atelier.ComponentTheme.Key.*;
import static dev.spixed.atelier.ComponentTheme.mix;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Checkable;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** A whole-row hit target with an animated trailing indicator. */
@android.annotation.SuppressLint({"AppCompatCustomView", "ViewConstructor"}) // Each row needs a kind.
public final class OptionRow extends TextView implements Checkable {
    public enum Kind { ACTION, RADIO, CHECK, SWITCH }

    /** Joins consecutive card rows into a single surface. Headings and other views split groups. */
    public static final class Group extends LinearLayout {
        public Group(@NonNull Context context) {
            super(context);
            setOrientation(VERTICAL);
        }

        @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            super.onLayout(changed, left, top, right, bottom);
            // Resolve neighbors after layout so removed, hidden and re-ordered rows stay in sync.
            OptionRow previous = null;
            boolean joinedAbove = false;
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                OptionRow current = child instanceof OptionRow row && row.card ? row : null;
                boolean join = previous != null && current != null && previous.getBottom() == current.getTop()
                        && previous.getLeft() == current.getLeft() && previous.getRight() == current.getRight();
                if (previous != null) previous.edges(joinedAbove, join);
                previous = current;
                joinedAbove = join;
            }
            if (previous != null) previous.edges(joinedAbove, false);
        }

        @Override public void onViewRemoved(View child) {
            super.onViewRemoved(child);
            if (child instanceof OptionRow row) row.edges(false, false);
        }
    }

    private final Kind kind;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path check = new Path();
    private final Spring amount, press;
    private final float dp;
    private ComponentTheme theme;
    private int accent = 0xff3069c7;
    private boolean checked, leading;
    private boolean card, customCard, joinedTop, joinedBottom;
    private int normalFill, selectedFill, pressedFill;
    private float cardCorner;

    public OptionRow(@NonNull Context context, @NonNull String label, @NonNull Kind kind) {
        super(context);
        this.kind = kind;
        dp = getResources().getDisplayMetrics().density;
        amount = new Spring(this, MotionTheme.Role.SELECT, value -> invalidate());
        press = new Spring(this, MotionTheme.Role.PRESS, value -> invalidate());
        setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        setText(label);
        applyTheme(ComponentTheme.defaults());
        setFocusable(true);
        setClickable(true);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    public void applyTheme(@NonNull ComponentTheme theme) {
        this.theme = theme;
        amount.theme(theme.motion());
        press.theme(theme.motion());
        setTextSize(theme.get(OPTION_TEXT));
        setMinHeight(Math.round(theme.get(OPTION_HEIGHT) * dp));
        updatePadding();
        Drawable image = getCompoundDrawablesRelative()[0];
        if (image != null) icon(image);
        invalidate();
    }

    private void updatePadding() {
        float start = leading ? 36 : theme.get(OPTION_PADDING);
        float end = leading ? theme.get(OPTION_PADDING) : kind == Kind.ACTION ? start : kind == Kind.SWITCH ? 72 : 50;
        setPaddingRelative(Math.round(start * dp), Math.round(9 * dp), Math.round(end * dp), Math.round(9 * dp));
    }

    void leading() {
        leading = true;
        updatePadding();
        invalidate();
    }

    void checkImmediate(boolean value) {
        checked = value;
        amount.place(value ? 1 : 0);
        setSelected(value);
        invalidate();
    }

    public void palette(int foreground, int accent) {
        this.accent = accent;
        setTextColor(foreground);
        if (card && !customCard) deriveCardColors();
        Drawable image = getCompoundDrawablesRelative()[0];
        if (image != null) image.setTint(foreground);
        invalidate();
    }

    /** Use opaque fills derived from the row palette and OPTION_CORNER, or return to a plain row. */
    @NonNull public OptionRow card(boolean enabled) {
        card = enabled;
        customCard = false;
        if (enabled) deriveCardColors();
        requestLayout();
        invalidate();
        return this;
    }

    private void deriveCardColors() {
        int ink = getCurrentTextColor();
        boolean dark = Color.luminance(ink) > .18f;
        normalFill = dark ? mix(0xff141c25, ink, .10f) : mix(Color.WHITE, ink, .018f);
        selectedFill = mix(normalFill, accent, dark ? .055f : .025f);
        pressedFill = mix(normalFill, accent, dark ? .19f : .12f);
    }

    /** Enable a card with explicit RGB fills and radius in dp, retained across theme changes. */
    @NonNull public OptionRow card(int normal, int selected, int pressed, float cornerDp) {
        if (!Float.isFinite(cornerDp) || cornerDp < 0) throw new IllegalArgumentException("Invalid card radius");
        card = true;
        customCard = true;
        normalFill = normal;
        selectedFill = selected;
        pressedFill = pressed;
        cardCorner = cornerDp;
        requestLayout();
        invalidate();
        return this;
    }

    public boolean isCard() { return card; }

    private void edges(boolean above, boolean below) {
        if (joinedTop == above && joinedBottom == below) return;
        joinedTop = above;
        joinedBottom = below;
        invalidate();
    }

    @NonNull public OptionRow icon(@Nullable Drawable image) {
        if (image != null) {
            image = image.mutate();
            int size = Math.round(dp * theme.get(OPTION_ICON));
            image.setBounds(0, 0, size, size);
            image.setTint(getCurrentTextColor());
        }
        setCompoundDrawablesRelative(image, null, null, null);
        setCompoundDrawablePadding(Math.round(dp * theme.get(OPTION_ICON_GAP)));
        return this;
    }

    @Override public boolean isChecked() { return checked; }
    @NonNull public Kind kind() { return kind; }
    @Override public void setChecked(boolean value) {
        if (checked == value) return;
        checked = value;
        amount.seek(value ? 1 : 0);
        setSelected(value);
    }
    @Override public void toggle() { setChecked(!checked); }

    @Override public boolean performClick() {
        if (!isEnabled()) return false;
        if (kind == Kind.CHECK || kind == Kind.SWITCH) toggle();
        if (kind == Kind.RADIO) setChecked(true);
        super.performClick();
        return true;
    }

    @Override public void setPressed(boolean value) {
        super.setPressed(value);
        if (press == null) return;
        if (value) press.seek(1);
        else press.release();
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName(switch (kind) {
            case RADIO -> "android.widget.RadioButton";
            case CHECK -> "android.widget.CheckBox";
            case SWITCH -> "android.widget.Switch";
            case ACTION -> "android.widget.Button";
        });
        info.setCheckable(kind != Kind.ACTION);
        info.setChecked(checked);
    }

    private void drawCard(Canvas canvas, float corner, float selection, float push, boolean rtl) {
        float width = getWidth(), height = getHeight();
        float radius = Math.min(corner, Math.min(width, height) / 2);
        paint.setColor(mix(mix(normalFill, selectedFill, selection), pressedFill, push));
        // Extend joined corners past the clip. Each row owns its press response and hit target.
        int save = canvas.save();
        canvas.clipRect(0, 0, getWidth(), getHeight());
        canvas.drawRoundRect(0, joinedTop ? -radius : 0, width, joinedBottom ? height + radius : height,
                radius, radius, paint);
        canvas.restoreToCount(save);
        if (joinedTop) {
            float start = getCompoundPaddingStart(), end = theme.get(OPTION_PADDING) * dp;
            paint.setColor(getCurrentTextColor());
            paint.setAlpha(36);
            canvas.drawRect(rtl ? end : start, 0, width - (rtl ? start : end), Math.max(1, Math.round(dp * .5f)), paint);
        }
        if (isFocused()) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2 * dp);
            paint.setColor(accent);
            float insetRadius = Math.max(0, radius - dp);
            canvas.drawRoundRect(dp, dp, width - dp, height - dp, insetRadius, insetRadius, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        float push = Math.max(0, Math.min(1, press.value()));
        float t = Math.max(0, Math.min(1, amount.value()));
        boolean action = kind == Kind.ACTION;
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        paint.setStyle(Paint.Style.FILL);
        float corner = (customCard ? cardCorner : theme.get(OPTION_CORNER)) * dp;
        if (card) {
            drawCard(canvas, corner, t, push, rtl);
        } else {
            paint.setColor(accent);
            paint.setAlpha(Math.round(34 * push + (action ? 25 * t : 0) + (isFocused() ? 22 : 0)));
            canvas.drawRoundRect(0, 0, getWidth(), getHeight(), corner, corner, paint);
        }
        super.onDraw(canvas);
        if (action) return;
        boolean toggle = kind == Kind.SWITCH;
        float offset = leading ? 14 * dp : (toggle ? 34 : 25) * dp;
        int save = canvas.save();
        canvas.translate((leading != rtl) ? offset : getWidth() - offset, getHeight() * .5f);
        float scale = dp * (1 + .08f * push);
        canvas.scale(scale, scale);
        paint.setColor(getCurrentTextColor());
        paint.setAlpha(card && !toggle ? 46 : 80);
        if (!toggle) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.5f);
            canvas.drawCircle(0, 0, 10, paint);
        } else canvas.drawRoundRect(-21, -12, 21, 12, 12, 12, paint);
        paint.setColor(accent);
        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(Math.round(255 * t));
        if (toggle) canvas.drawRoundRect(-21, -12, 21, 12, 12, 12, paint);
        else canvas.drawCircle(0, 0, 11 * t, paint);
        // Black and white have equal contrast at relative luminance sqrt(.05 * 1.05) - .05.
        paint.setColor(Color.luminance(accent) > (card ? .179 : .45) ? Color.BLACK : Color.WHITE);
        if (toggle) {
            float x = (rtl ? -9 : 9) * (2 * t - 1);
            canvas.drawCircle(x, 0, 9, paint);
        } else if (kind == Kind.RADIO) {
            canvas.drawCircle(0, 0, 5 * t, paint);
        } else if (t > 0) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2);
            paint.setAlpha(Math.round(t * 255));
            check.rewind();
            check.moveTo(-5 * t, 0);
            check.lineTo(-t, 4 * t);
            check.lineTo(5 * t, -4 * t);
            canvas.drawPath(check, paint);
        }
        canvas.restoreToCount(save);
    }
}
