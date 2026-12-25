package dev.spixed.atelier;

import android.view.MotionEvent;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewConfiguration;

/** Shared tap/drag arbitration. Index space is independent of screen density and direction. */
final class Track {
    // Keep even a one-frame tap visible for half a natural press cycle.
    private long raisedMillis;

    void theme(MotionTheme theme) {
        cursor.theme(theme);
        pressure.theme(theme);
        vertical.theme(theme);
        visibility.theme(theme);
        widthStrain.theme(theme);
        heightStrain.theme(theme);
        if (surface != null) surface.theme(theme);
        double period = Math.PI * 1000 / theme.spec(MotionTheme.Role.NAV_WIDTH).omega();
        raisedMillis = Math.round(Math.max(60, Math.min(400, period)));
    }
    private final View host;
    private final int count, slop;
    private final Spring cursor;
    private final Spring pressure;
    private final Spring vertical;
    private final Spring visibility;
    private final Spring widthStrain, heightStrain;
    private final boolean drops;
    private final PressMotion surface;
    private final Runnable lower;
    private boolean navigation, upright;
    private long started;
    private final Runnable commit;
    private float down, downY, anchor, spacingDp, previousPosition;
    private float fingerX, fingerY;
    private long sampledAt;
    private float sampledDx, dragSpeed;
    private int pointer = -1;
    private boolean dragging;
    private int selected;
    private int tick;

    Track(View host, int count, Runnable render, Runnable commit) {
        if (count < 2) throw new IllegalArgumentException("At least two positions are required");
        this.host = host;
        this.count = count;
        this.commit = commit;
        surface = host instanceof ChoiceRail rail ? new PressMotion(rail, 3) : null;
        drops = surface == null;
        slop = ViewConfiguration.get(host.getContext()).getScaledTouchSlop();
        cursor = new Spring(host, MotionTheme.Role.DROP, value -> {
            if (!drops) deform(value);
            render.run();
        });
        widthStrain = new Spring(host, MotionTheme.Role.STRETCH, value -> render.run());
        heightStrain = new Spring(host, MotionTheme.Role.SQUEEZE, value -> render.run());
        widthStrain.resolution(.002);
        heightStrain.resolution(.002);
        pressure = new Spring(host, MotionTheme.Role.REVEAL, value -> render.run());
        vertical = new Spring(host, MotionTheme.Role.REVEAL, value -> render.run());
        visibility = new Spring(host, MotionTheme.Role.REVEAL, value -> render.run());
        theme(MotionTheme.defaults());
        lower = () -> {
            pressure.release();
            vertical.release();
            visibility.release();
        };
        host.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { }
            @Override public void onViewDetachedFromWindow(View v) {
                host.removeCallbacks(lower);
                pointer = -1;
                dragging = false;
                if (surface != null) surface.reset();
                cursor.place(selected);
                pressure.place(0);
                vertical.place(0);
                visibility.place(0);
                widthStrain.place(0);
                heightStrain.place(0);
            }
        });
    }

    void navigation() {
        navigation = true;
        widthStrain.resolution(.0085);
        heightStrain.resolution(.0085);
        pressure.tune(MotionTheme.Role.NAV_WIDTH);
        vertical.tune(MotionTheme.Role.NAV_HEIGHT);
    }

    void upright(boolean value) { upright = value; }

    boolean isTracking() { return pointer >= 0; }
    int selection() { return selected; }
    float pressure() { return pressure.value(); }
    float lift() { return vertical.value(); }
    float raised() { return Math.max(0, Math.min(1, visibility.value())); }
    float strainX() { return Math.max(-.4f, Math.min(.4f, widthStrain.value())); }
    float strainY() { return Math.max(-.15f, Math.min(.15f, heightStrain.value())); }
    float hotspotX(float center) { return pointer < 0 ? center : fingerX; }
    float hotspotY(float center) { return pointer < 0 ? center : fingerY; }
    float stretch() { return Math.min(.3f, Math.abs(cursor.velocity()) * .013f); }

    float visual(float index) {
        return !upright && host.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? count - 1 - index : index;
    }

    float position() { return visual(Math.min(count - 1, Math.max(0, cursor.value()))); }

    // Normalize to one option traversed in 125 ms. Average over ~32 ms so an isolated
    // short interval or a change in touch sampling frequency cannot spike the gain.
    private void sampleSpeed(float dx, float spacing, long now) {
        long elapsed = now - sampledAt;
        if (elapsed <= 0) return;
        float speed = Math.abs(dx - sampledDx) / spacing * 125 / elapsed;
        float weight = elapsed / (32f + elapsed);
        dragSpeed += (Math.min(2, speed) - dragSpeed) * weight;
        sampledAt = now;
        sampledDx = dx;
    }

    // Integrate over the actual distance travelled, including the tail of a tap.
    // A finger adds momentum, but cannot stretch a stationary lens against an end stop.
    private void deform(float value) {
        float distance = (visual(value) - visual(previousPosition)) * spacingDp;
        previousPosition = value;
        if (!cursor.moving() || Math.abs(distance) < .1f) {
            widthStrain.seek(0);
            heightStrain.seek(0);
            return;
        }
        float extension = distance / (1 + Math.abs(distance) / .04f);
        if (extension < 0) extension *= .7f;
        float gain = dragging ? 2.2f + .45f * dragSpeed : .14f;
        float impulse = distance / 100 * gain;
        widthStrain.impulse(extension, impulse);
        heightStrain.impulse(-extension * .42f, -impulse);
    }

    private void raise() {
        host.removeCallbacks(lower);
        pressure.seek(1);
        vertical.seek(1);
        visibility.seek(1);
    }

    void choose(int index, boolean animate) {
        if (index < 0 || index >= count) throw new IndexOutOfBoundsException("Index out of range: " + index);
        if (animate && !drops && pointer < 0 && host.isAttachedToWindow() && host.isEnabled()) {
            spacingDp = (upright ? host.getHeight() : host.getWidth()) / (count * host.getResources().getDisplayMetrics().density);
            raise();
            host.postDelayed(lower, raisedMillis);
        }
        moveTo(index, animate);
    }

    private void moveTo(int index, boolean animate) {
        selected = index;
        if (animate) {
            if (!drops) cursor.tune(MotionTheme.Role.SELECT);
            cursor.seek(index);
        } else cursor.place(index);
    }

    float current() { return cursor.value(); }
    void follow(float index) { cursor.place(clamp(index)); }

    void activate(int index) {
        boolean changed = selected != index;
        choose(index, true);
        if (changed) commit.run();
    }

    private void followPointer(MotionEvent event, int index, float firstCenter, float spacing) {
        pointer = event.getPointerId(index);
        fingerX = event.getX(index);
        down = upright ? event.getY(index) : fingerX;
        fingerY = event.getY(index);
        downY = upright ? event.getRawX(index) : event.getRawY(index);
        sampledAt = event.getEventTime();
        sampledDx = dragSpeed = 0;
        tick = Math.round(clamp(visual((down - firstCenter) / spacing)));
        anchor = tick;
        if (surface != null) {
            surface.begin(event, index);
            host.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            cursor.tune(MotionTheme.Role.SELECT);
            cursor.seek(tick);
        }
    }

    boolean touch(MotionEvent event, float firstCenter, float spacing) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (spacing <= 0 || !host.isEnabled()) return false;
            spacingDp = spacing / host.getResources().getDisplayMetrics().density;
            dragging = false;
            started = event.getEventTime();
            followPointer(event, 0, firstCenter, spacing);
            if (drops) cursor.place(cursor.value());
            else raise();
            if (host.getParent() != null) host.getParent().requestDisallowInterceptTouchEvent(true);
            return true;
        }
        if (pointer < 0) return false;
        int index = event.findPointerIndex(pointer);
        boolean lifted = action == MotionEvent.ACTION_POINTER_UP && index == event.getActionIndex();
        if (index < 0 || spacing <= 0 || !host.isEnabled() || action == MotionEvent.ACTION_CANCEL || (lifted && drops)) {
            stop(0);
            moveTo(selected, true);
            return true;
        }
        // A segment can transfer the handle to the remaining finger. Navigation commits
        // the first finger's destination as soon as it leaves the glass.
        if (lifted && !navigation && event.getPointerCount() > 1) {
            followPointer(event, index == 0 ? 1 : 0, firstCenter, spacing);
            return true;
        }
        fingerX = event.getX(index);
        fingerY = event.getY(index);
        // Movement of the rail itself must not change the intended option under a still finger.
        float dx = drops ? fingerX - down : upright ? surface.dy(event, index) : surface.dx(event, index);
        float position = clamp(visual((down + dx - firstCenter) / spacing));
        if (action == MotionEvent.ACTION_MOVE) {
            float dy = (upright ? event.getRawX(index) : event.getRawY(index)) - downY;
            if (!drops) {
                sampleSpeed(dx, spacing, event.getEventTime());
                surface.drag(event, index);
            }
            boolean justCaught = navigation && !dragging && cursor.moving();
            dragging |= Math.abs(dx) > slop || Math.abs(dy) > slop;
            if (dragging && drops) cursor.place(position);
            else if (dragging) {
                if (justCaught) anchor = visual((down - firstCenter) / spacing);
                int nearest = Math.round(position);
                if (nearest != tick) {
                    tick = nearest;
                    host.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                }
                cursor.tune(navigation ? MotionTheme.Role.NAV_DRAG : MotionTheme.Role.DRAG);
                cursor.seek(clamp(visual(visual(anchor) + dx / spacing)));
            }
        } else if (action == MotionEvent.ACTION_UP || lifted) {
            stop(drops ? 0 : raisedMillis - (event.getEventTime() - started));
            int target = Math.round(position);
            boolean changed = selected != target;
            moveTo(target, true);
            if (changed) commit.run();
        }
        return true;
    }

    private float clamp(float value) { return Math.max(0, Math.min(count - 1, value)); }

    private void stop(long delay) {
        pointer = -1;
        dragging = false;
        if (surface != null) surface.release();
        if (host.getParent() != null) host.getParent().requestDisallowInterceptTouchEvent(false);
        if (delay > 0) host.postDelayed(lower, delay);
        else lower.run();
    }
}
