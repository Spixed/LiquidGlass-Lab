package dev.spixed.motion;

import static dev.spixed.motion.ComponentTheme.Key.*;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Checkable;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** A whole-row hit target with an animated trailing indicator. */
@android.annotation.SuppressLint({"AppCompatCustomView", "ViewConstructor"}) // Each row needs a kind.
public final class OptionRow extends TextView implements Checkable {
    public enum Kind { ACTION, RADIO, CHECK, SWITCH }
    private final Kind kind;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path check = new Path();
    private final Spring amount, press;
    private final float dp;
    private ComponentTheme theme;
    private int accent = 0xff3069c7;
    private boolean checked, leading;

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
        Drawable image = getCompoundDrawablesRelative()[0];
        if (image != null) image.setTint(foreground);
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

    @Override protected void onDraw(Canvas canvas) {
        float push = Math.max(0, Math.min(1, press.value()));
        float t = Math.max(0, Math.min(1, amount.value()));
        boolean action = kind == Kind.ACTION;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(accent);
        paint.setAlpha(Math.round(34 * push + (action ? 25 * t : 0) + (isFocused() ? 22 : 0)));
        float corner = theme.get(OPTION_CORNER) * dp;
        canvas.drawRoundRect(0, 0, getWidth(), getHeight(), corner, corner, paint);
        super.onDraw(canvas);
        if (action) return;
        boolean toggle = kind == Kind.SWITCH;
        float offset = leading ? 14 * dp : (toggle ? 34 : 25) * dp;
        int save = canvas.save();
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        canvas.translate((leading != rtl) ? offset : getWidth() - offset, getHeight() * .5f);
        float scale = dp * (1 + .08f * push);
        canvas.scale(scale, scale);
        paint.setColor(getCurrentTextColor());
        paint.setAlpha(80);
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
        paint.setColor(Color.luminance(accent) > .45 ? Color.BLACK : Color.WHITE);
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
