package dev.spixed.atelier;

import static dev.spixed.atelier.ComponentTheme.Key.*;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.SeekBar;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Percentage input with an elastic handle and a magnetic, optional reference point. */
public final class Level extends SeekBar {
    private final float dp;
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ValueAnimator contact = ValueAnimator.ofFloat(0, 1);
    private float expansion;
    private final ValueAnimator glide = new ValueAnimator();
    private final Spring drag = new Spring(this, MotionTheme.Role.DIRECT, value -> invalidate());

    /** Move through actual progress values with the expanded track and release on arrival. */
    public void animateDragTo(int target, long millis) {
        if (tracking || pending) return;
        stopGlide();
        if (!isAttachedToWindow() || !ValueAnimator.areAnimatorsEnabled() || millis <= 0) {
            setProgress(target);
            return;
        }
        animateTrack(1);
        drag.seek(1);
        glide.setIntValues(getProgress(), Math.max(getMin(), Math.min(getMax(), target)));
        glide.setDuration(millis);
        glide.start();
    }

    public void stopGlide() { glide.cancel(); }
    private int mark = 60;
    private boolean detentEnabled = true;
    private ComponentTheme theme = ComponentTheme.defaults();
    private boolean latched;
    private int active = 0xff1879e9;
    private int rail = 0x33264156;
    private int starting;
    private OnSeekBarChangeListener listener;
    private boolean tracking;
    private boolean deferToScroll;
    private boolean pending;
    private float downX, downY;
    private int pointer = -1;

    public Level(@NonNull Context context) { this(context, null); }

    public Level(@NonNull Context context, @Nullable AttributeSet attributes) {
        super(context, attributes);
        dp = getResources().getDisplayMetrics().density;
        setMin(0);
        setMax(100);
        setBackground(null);
        setThumb(null);
        setProgressDrawable(new ColorDrawable(0));
        setKeyProgressIncrement(1);
        setPadding(0, 0, 0, 0);
        applyTheme(theme);
        glide.addUpdateListener(frame -> setProgress((int) frame.getAnimatedValue()));
        glide.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                drag.release();
                animateTrack(0);
            }
        });
        contact.addUpdateListener(animation -> {
            expansion = (float) animation.getAnimatedValue();
            invalidate();
        });
    }

    /** Geometry is shared by the painter and hit testing. */
    public void applyTheme(@NonNull ComponentTheme value) {
        theme = java.util.Objects.requireNonNull(value);
        setMinimumHeight(Math.round(dp * value.get(SLIDER_HEIGHT)));
        contact.setInterpolator(value.pressEase().interpolator());
        setMotionTheme(value.motion());
        requestLayout();
        invalidate();
    }

    /** Slider duration follows the inverse PRESS frequency. */
    public void setMotionTheme(@NonNull MotionTheme motion) {
        drag.theme(motion);
        double ratio = MotionTheme.Role.PRESS.base.omega() / motion.spec(MotionTheme.Role.PRESS).omega();
        long duration = Math.round(theme.get(PRESS_MS) * ratio);
        contact.setDuration(duration);
        if (duration == 0 && contact.isStarted()) contact.end();
    }

    @Override protected synchronized void onMeasure(int w, int h) {
        super.onMeasure(w, h);
        setMeasuredDimension(getMeasuredWidth(), resolveSize(Math.max(getMinimumHeight(), getMeasuredHeight()), h));
    }

    /** Disable the marker, magnetic snap and its haptic tick until detent(int) is called. */
    public void clearDetent() {
        detentEnabled = latched = false;
        invalidate();
    }

    private float inset() {
        // The range stays fixed while the handle grows at either endpoint.
        float reach = Math.max(theme.get(TRACK_INSET), theme.get(THUMB_RADIUS) + theme.get(THUMB_GROWTH));
        return Math.min(Math.max(0, getWidth() - 1) * .5f, reach * dp);
    }

    public void palette(int accent, int trough) {
        active = accent;
        rail = trough;
        invalidate();
    }

    public void detent(int value) {
        detentEnabled = true;
        latched = false;
        mark = value;
        invalidate();
    }

    @Override public void setOnSeekBarChangeListener(@Nullable OnSeekBarChangeListener value) {
        listener = value;
        super.setOnSeekBarChangeListener(value == null ? null : new OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                value.onProgressChanged(bar, progress, fromUser || tracking);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { value.onStartTrackingTouch(bar); }
            @Override public void onStopTrackingTouch(SeekBar bar) { value.onStopTrackingTouch(bar); }
        });
    }

    // The framework thumb is absent and the transparent drawable ignores level changes.
    // Invalidate our own drawing even after the press animator has come to rest.
    @Override public void setProgress(int progress) {
        super.setProgress(progress);
        postInvalidateOnAnimation();
    }

    @Override public void setProgress(int progress, boolean animate) {
        super.setProgress(progress, animate);
        postInvalidateOnAnimation();
    }

    private float at(int value) {
        float part = (value - getMin()) / (float) Math.max(1, getMax() - getMin());
        if (getLayoutDirection() == LAYOUT_DIRECTION_RTL) part = 1 - part;
        return inset() + (getWidth() - 2 * inset()) * part;
    }

    @Override protected synchronized void onDraw(Canvas canvas) {
        float y = getHeight() * .5f;
        float x = at(getProgress());
        float half = dp * .5f * (theme.get(TRACK_WIDTH) * (1 - expansion) + theme.get(PRESSED_WIDTH) * expansion);
        float start = at(getMin());
        brush.setColor(rail);
        canvas.drawRoundRect(inset(), y - half, getWidth() - inset(), y + half, half, half, brush);
        brush.setColor(active);
        canvas.drawRoundRect(Math.min(x, start), y - half, Math.max(x, start),
                y + half, half, half, brush);
        if (detentEnabled && mark > getMin() && mark < getMax() && Math.abs(at(mark) - x) > dp * theme.get(MARK_HIDE)) {
            brush.setColor(theme.color(ComponentTheme.Color.MARK));
            canvas.drawCircle(at(mark), y, theme.get(MARK_RADIUS) * (1 + expansion / 3) * dp, brush);
        }
        float thumb = Math.min(Math.min(y, inset()), dp * (theme.get(THUMB_RADIUS) + theme.get(THUMB_GROWTH) * expansion));
        // Leave the value and track endpoint under the finger throughout the release.
        float stretch = Math.max(.85f, Math.min(1.18f, 1 + .14f * drag.value()));
        if (thumb > 0) stretch = Math.min(stretch, Math.min(x, getWidth() - x) / thumb);
        int saved = canvas.save();
        canvas.scale(stretch, 1 / Math.max(.85f, stretch), x, y);
        float shadow = dp * theme.get(THUMB_SHADOW);
        brush.setShadowLayer(shadow, 0, shadow / 2, isPressed() ? 0x19000000 : 0x0c000000);
        brush.setColor(theme.color(ComponentTheme.Color.THUMB_EDGE));
        canvas.drawCircle(x, y, thumb, brush);
        brush.setColor(theme.color(ComponentTheme.Color.THUMB));
        canvas.drawCircle(x, y, Math.max(0, thumb - dp * .6f), brush);
        brush.clearShadowLayer();
        canvas.restoreToCount(saved);
    }

    /** In a scrolling form, wait for horizontal intent or a completed tap before editing. */
    public void deferToScroll(boolean enabled) { deferToScroll = enabled; }

    @Override public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        boolean begin = action == MotionEvent.ACTION_DOWN;
        if (begin) {
            if (!isEnabled()) return false;
            stopGlide();
            pointer = event.getPointerId(0);
            pending = deferToScroll;
            if (pending) {
                downX = event.getX();
                downY = event.getY();
                return true;
            }
        }
        if (pending) {
            if (action == MotionEvent.ACTION_CANCEL || event.getPointerCount() != 1 || !isEnabled()) {
                pending = false;
                pointer = -1;
                return true;
            }
            float dx = Math.abs(event.getX() - downX);
            float dy = Math.abs(event.getY() - downY);
            int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
            if (dy > slop && dy >= dx) {
                pending = false;
                pointer = -1;
                return true;
            }
            if (dx <= slop && action != MotionEvent.ACTION_UP) return true;
            pending = false;
            begin = true;
        }
        if (begin) {
            starting = getProgress();
            tracking = true;
            if (listener != null) listener.onStartTrackingTouch(this);
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            animateTrack(1);
            setPressed(true);
        }
        if (!tracking) return false;
        int index = event.findPointerIndex(pointer);
        if (action == MotionEvent.ACTION_CANCEL || index < 0 || !isEnabled()) {
            setProgress(starting);
            endTouch();
            return true;
        }
        if (action == MotionEvent.ACTION_POINTER_UP && index == event.getActionIndex()) {
            endTouch();
            return true;
        }
        float fraction = (event.getX(index) - inset()) / Math.max(1, getWidth() - 2 * inset());
        if (getLayoutDirection() == LAYOUT_DIRECTION_RTL) fraction = 1 - fraction;
        int value = Math.round(getMin() + fraction * (getMax() - getMin()));
        boolean snap = detentEnabled && mark > getMin() && mark < getMax() && Math.abs((long) mark - value) <= theme.get(SNAP);
        if (snap && !latched && theme.get(HAPTIC) == 1) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        latched = snap && action != MotionEvent.ACTION_UP;
        if (action == MotionEvent.ACTION_MOVE && value != starting) drag.seek(1);
        setProgress(snap ? mark : value);
        if (action == MotionEvent.ACTION_UP) {
            endTouch();
            performClick();
        }
        return true;
    }

    private void animateTrack(float target) {
        contact.cancel();
        contact.setFloatValues(expansion, target);
        contact.start();
    }

    @Override protected void onDetachedFromWindow() {
        stopGlide();
        contact.cancel();
        drag.place(0);
        expansion = 0;
        pointer = -1;
        setPressed(false);
        pending = tracking = latched = false;
        super.onDetachedFromWindow();
    }

    private void endTouch() {
        pointer = -1;
        setPressed(false);
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        animateTrack(0);
        drag.release();
        latched = false;
        tracking = false;
        if (listener != null) listener.onStopTrackingTouch(this);
    }

    @Override public boolean performClick() { return super.performClick(); }
}
