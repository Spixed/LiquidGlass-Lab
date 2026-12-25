package dev.spixed.atelier;

import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
import android.view.ViewGroup;

/** Observe each event once, including DOWN dispatched to a clickable descendant. */
final class HorizontalDrag {
    private final ViewGroup host;
    private final int slop;
    private final float density;
    private VelocityTracker tracker;
    private float downX, downY;
    float dx, velocity;
    boolean dragging, finished, cancelled;

    HorizontalDrag(ViewGroup host) {
        this.host = host;
        slop = ViewConfiguration.get(host.getContext()).getScaledTouchSlop();
        density = host.getResources().getDisplayMetrics().density;
    }

    // sign = 0 accepts both directions. Otherwise accept only the outward direction.
    void observe(MotionEvent event, int sign) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            reset();
            tracker = VelocityTracker.obtain();
            downX = event.getX();
            downY = event.getY();
            // A parent ScrollView otherwise intercepts a diagonal first MOVE before we see it.
            if (host.getParent() != null) host.getParent().requestDisallowInterceptTouchEvent(true);
        }
        if (tracker == null) return;
        tracker.addMovement(event);
        cancelled = action == MotionEvent.ACTION_CANCEL || event.getPointerCount() > 1;
        finished = cancelled || action == MotionEvent.ACTION_UP;
        if (cancelled) return;
        dx = event.getX() - downX;
        if (!dragging && action == MotionEvent.ACTION_MOVE) {
            float dy = event.getY() - downY;
            if (Math.max(Math.abs(dx), Math.abs(dy)) <= slop) return;
            if (Math.abs(dx) <= Math.abs(dy) || sign * dx < 0) {
                reset();
                return;
            }
            dragging = true;
            // A button may have disallowed interception on DOWN. Cancel it on this very MOVE.
            host.requestDisallowInterceptTouchEvent(false);
            if (host.getParent() != null) host.getParent().requestDisallowInterceptTouchEvent(true);
        }
        if (finished && dragging) {
            tracker.computeCurrentVelocity(1000);
            velocity = tracker.getXVelocity();
        }
    }

    int direction(ComponentTheme theme, int width) {
        if (cancelled) return 0;
        if (Math.abs(velocity) > density * theme.get(ComponentTheme.Key.SWIPE_FLING)) return velocity > 0 ? 1 : -1;
        if (Math.abs(dx) > width * theme.get(ComponentTheme.Key.SWIPE_FRACTION)) return dx > 0 ? 1 : -1;
        return 0;
    }

    void reset() {
        if (tracker != null) {
            tracker.recycle();
            if (host.getParent() != null) host.getParent().requestDisallowInterceptTouchEvent(false);
        }
        tracker = null;
        dragging = finished = cancelled = false;
        dx = velocity = 0;
    }
}
