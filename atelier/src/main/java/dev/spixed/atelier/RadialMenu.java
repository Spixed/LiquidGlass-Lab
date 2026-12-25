package dev.spixed.atelier;

import static dev.spixed.atelier.ComponentTheme.Key.*;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;

/** A mirrored 145-degree fan. Items are ordered from top to bottom on either edge. */
@android.annotation.SuppressLint("ViewConstructor")
public final class RadialMenu extends Overlay {
    private static final float SWEEP = 145;
    private final ComponentTheme theme;
    private final PanelMotion motion;
    private final ArrayList<Sector> items = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] location = new int[2];
    private final int background, accent;
    private final class Sector {
        final Path path = new Path();
        final Spring highlight = new Spring(RadialMenu.this, MotionTheme.Role.SELECT, value -> invalidate());
        final TextView label;
        final Runnable action;

        Sector(TextView label, Runnable action) {
            this.label = label;
            this.action = action;
            highlight.theme(theme.motion());
        }
    }
    private boolean right;
    private float anchorY, centerX, centerY, radius, dead, reach;
    private int selected = -1;

    public RadialMenu(@NonNull FrameLayout host, @NonNull ComponentTheme theme) {
        super(host);
        this.theme = theme;
        background = theme.color(ComponentTheme.Color.FIELD_SURFACE);
        accent = theme.color(ComponentTheme.Color.FIELD_ACCENT);
        motion = new PanelMotion(this, theme, value -> invalidate());
    }

    public void item(@NonNull String name, @Nullable Drawable icon, @NonNull Runnable action) {
        if (getParent() != null) throw new IllegalStateException("Add items before showing the menu");
        TextView label = new TextView(getContext());
        label.setText(name);
        label.setSingleLine();
        label.setIncludeFontPadding(false);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setGravity(Gravity.CENTER);
        label.setTextSize(theme.get(LABEL_SIZE));
        label.setTextColor(theme.color(ComponentTheme.Color.FIELD_TEXT_COLOR));
        if (icon != null) {
            int size = dp(theme.get(ICON_SIZE));
            icon.setBounds(0, 0, size, size);
            label.setCompoundDrawables(null, icon, null, null);
            label.setCompoundDrawablePadding(dp(theme.get(ICON_PADDING)));
        }
        int index = items.size();
        label.setFocusable(true);
        label.setOnClickListener(v -> commit(index));
        items.add(new Sector(label, action));
        addView(label);
    }

    /** Inside onSwipeIn, the handle retains the Android pointer stream and forwards MOVE/UP. */
    public void show(@NonNull EdgeHandle handle) {
        handle.getLocationOnScreen(location);
        int y = location[1] + handle.getHeight() / 2;
        host.getLocationOnScreen(location);
        if (showAt(handle.isRight(), y - location[1])) handle.forwardTo(this);
    }

    /** Open at a physical edge and a host-local vertical coordinate in pixels. */
    public void show(boolean right, float y) { showAt(right, y); }

    private boolean showAt(boolean right, float y) {
        if (items.isEmpty()) throw new IllegalStateException("A radial menu needs at least one item");
        if (!Float.isFinite(y)) throw new IllegalArgumentException("Invalid anchor");
        if (!motion.show()) return false;
        this.right = right;
        anchorY = y;
        selected = -1;
        for (Sector item : items) {
            item.label.setSelected(false);
            item.highlight.place(0);
        }
        // A short flick can finish before the next layout pass.
        geometry(host.getWidth(), host.getHeight());
        return true;
    }

    @Override public void dismiss() { motion.dismiss(0); }
    public int selected() { return selected; }

    private void geometry(int width, int height) {
        int bottom = height - Math.max(safe.bottom, keyboard);
        centerX = right ? width - safe.right : safe.left;
        radius = Math.max(1, Math.min(dp(theme.get(RADIAL_RADIUS)),
                Math.min(width - safe.left - safe.right, (bottom - safe.top) / 2f)));
        dead = Math.min(radius / 3, dp(theme.get(HANDLE_TOUCH_WIDTH) + theme.get(FLYOUT_PADDING)));
        centerY = Math.max(safe.top + radius, Math.min(bottom - radius, anchorY));
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec), h = MeasureSpec.getSize(heightSpec);
        setMeasuredDimension(w, h);
        geometry(w, h);
        float pitch = SWEEP / items.size();
        float sine = (float) Math.sin(Math.toRadians(pitch / 2));
        // The largest inscribed disk touches the outer arc and either a ray or the inner arc.
        reach = Math.max((radius + dead) / 2, radius / (1 + sine));
        int size = Math.max(1, (int) ((radius - reach) * Math.sqrt(2)));
        int spec = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY);
        for (Sector item : items) {
            TextView label = item.label;
            Drawable icon = label.getCompoundDrawables()[1];
            if (icon != null) {
                int room = Math.max(0, size - label.getLineHeight() - label.getCompoundDrawablePadding());
                int side = Math.min(room, dp(theme.get(ICON_SIZE)));
                if (icon.getBounds().width() != side) {
                    icon.setBounds(0, 0, side, side);
                    label.setCompoundDrawables(null, icon, null, null);
                }
            }
            label.measure(spec, spec);
        }
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        float pitch = SWEEP / items.size();
        for (int i = 0; i < items.size(); i++) {
            Sector sector = items.get(i);
            float start = i * pitch - SWEEP / 2;
            sector.path.rewind();
            sector.path.arcTo(-radius, -radius, radius, radius, start, pitch, true);
            sector.path.arcTo(-dead, -dead, dead, dead, start + pitch, -pitch, false);
            sector.path.close();
            double angle = Math.toRadians(start + pitch / 2);
            int size = sector.label.getMeasuredWidth();
            int x = Math.round(centerX + (right ? -1 : 1) * reach * (float) Math.cos(angle) - size / 2f);
            int y = Math.round(centerY + reach * (float) Math.sin(angle) - size / 2f);
            sector.label.layout(x, y, x + size, y + size);
        }
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        int save = canvas.save();
        float scale = Math.max(0, motion.open.value());
        canvas.scale(scale, scale, centerX, centerY);
        int fan = canvas.save();
        canvas.translate(centerX, centerY);
        if (right) canvas.scale(-1, 1);
        for (Sector item : items) {
            float amount = Math.max(0, Math.min(1, item.highlight.value()));
            paint.setColor(ComponentTheme.mix(background, accent, theme.get(RADIAL_HIGHLIGHT) * amount));
            canvas.drawPath(item.path, paint);
        }
        canvas.restoreToCount(fan);
        super.dispatchDraw(canvas);
        canvas.restoreToCount(save);
    }

    void track(float rawX, float rawY) {
        if (closing || getParent() == null) return;
        host.getLocationOnScreen(location);
        float x = (rawX - location[0] - centerX) * (right ? -1 : 1);
        float y = rawY - location[1] - centerY;
        double angle = Math.toDegrees(Math.atan2(y, x)) + SWEEP / 2;
        int next = -1;
        if (angle >= 0 && angle <= SWEEP && Math.hypot(x, y) > dead) {
            next = Math.min(items.size() - 1, (int) (angle * items.size() / SWEEP));
        }
        if (selected != next) {
            if (selected >= 0) highlight(selected, false);
            selected = next;
            if (next >= 0) {
                highlight(next, true);
                if (theme.get(HAPTIC) != 0) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            }
        }
    }

    private void highlight(int index, boolean active) {
        Sector item = items.get(index);
        item.label.setSelected(active);
        item.highlight.seek(active ? 1 : 0);
    }

    private void commit(int index) {
        if (closing || getParent() == null) return;
        dismiss();
        if (index >= 0) items.get(index).action.run();
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) { return true; }

    @Override public boolean performClick() {
        if (closing || getParent() == null) return false;
        super.performClick();
        commit(selected);
        return true;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_CANCEL || event.getPointerCount() > 1) dismiss();
        else {
            track(event.getRawX(), event.getRawY());
            if (event.getActionMasked() == MotionEvent.ACTION_UP) performClick();
        }
        return true;
    }
}
