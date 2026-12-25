package dev.spixed.atelier;

import android.view.MotionEvent;

/** Motion of the entire surface, independent of any selection moving inside it. */
final class PressMotion {
    private static final double RETURN_GAIN = 1.15;
    private final Pane host;
    private final float density;
    private float growth;
    private final Spring horizontal, vertical, contact;
    private float travelX, travelY, anchorX, anchorY;
    private float originX, originY, localX, localY, startX, startY;
    private float strainX, strainY;
    private boolean direct;
    private Runnable onRest;

    PressMotion(Pane host, float growthDp) {
        this.host = host;
        density = host.getResources().getDisplayMetrics().density;
        growth = growthDp * density;
        horizontal = new Spring(host, MotionTheme.Role.PRESS, this::render);
        vertical = new Spring(host, MotionTheme.Role.PRESS, this::render);
        contact = new Spring(host, MotionTheme.Role.PRESS, this::render);
        range(22, 22, false);
    }

    void theme(MotionTheme theme) {
        horizontal.theme(theme);
        vertical.theme(theme);
        contact.theme(theme);
    }

    void growth(float dp) { growth = dp * density; }

    void range(float xDp, float yDp, boolean direct) {
        this.direct = direct;
        travelX = Math.max(0, xDp * density);
        travelY = Math.max(0, yDp * density);
        MotionTheme.Role response = direct ? MotionTheme.Role.DIRECT : MotionTheme.Role.PRESS;
        horizontal.tune(response);
        vertical.tune(response);
    }

    void glide(float x, float y) {
        onRest = null;
        localX = host.getWidth() * .5f;
        localY = host.getHeight() * .5f;
        strainX = strainY = 0;
        contact.startToward(1, .45);
        horizontal.seek(x);
        vertical.seek(y);
    }

    void begin(MotionEvent event, int index) {
        onRest = null;
        originX = event.getRawX(index);
        originY = event.getRawY(index);
        startX = localX = event.getX(index);
        startY = localY = event.getY(index);
        anchorX = horizontal.value();
        anchorY = vertical.value();
        horizontal.place(anchorX);
        vertical.place(anchorY);
        strainX = strainY = 0;
        contact.startToward(1, .45);
    }

    float dx(MotionEvent event, int index) { return event.getRawX(index) - originX; }
    float dy(MotionEvent event, int index) { return event.getRawY(index) - originY; }

    void drag(MotionEvent event, int index) {
        float x = dx(event, index);
        float y = dy(event, index);
        localX = event.getX(index);
        localY = event.getY(index);
        // A finger inside the surface can move the control without stretching it.
        boolean outside = localX < 0 || localX > host.getWidth() || localY < 0 || localY > host.getHeight();
        float sx = outside ? strain(localX - startX, host.getWidth(), host.getRootView().getWidth()) : 0;
        float sy = outside ? strain(localY - startY, host.getHeight(), host.getRootView().getHeight()) : 0;
        strainX += .15f * (sx - strainX);
        strainY += .15f * (sy - strainY);
        horizontal.place(displacement(x, travelX, anchorX));
        vertical.place(displacement(y, travelY, anchorY));
    }

    private float strain(float distance, int side, int screen) {
        float d = Math.abs(distance);
        float resistance = 5 + Math.max(host.getWidth(), host.getHeight()) / (15 * density);
        float pull = d * 20 * density / (d + 20 * density * resistance);
        float support = Math.max(1, 2 - 2 * d / Math.max(1, screen));
        return pull / Math.max(1, support * side);
    }

    private float displacement(float distance, float reach, float start) {
        if (reach == 0) return 0;
        float resistance = 5 + Math.max(host.getWidth(), host.getHeight()) / 12;
        float span = direct ? reach : resistance * reach / density + Math.abs(distance);
        return Math.max(-1, Math.min(1, start + distance / span));
    }

    private void render(float ignored) {
        float push = contact.value();
        float size = Math.max(host.getWidth(), host.getHeight());
        float inflate = 1 + push * growth / Math.max(size, 32 * density);
        host.setTranslationX(horizontal.value() * travelX);
        host.setTranslationY(vertical.value() * travelY);
        host.setScaleX(inflate * (1 + push * (strainX - .3f * strainY)));
        host.setScaleY(inflate * (1 + push * (strainY - .3f * strainX)));
        host.feedback(Math.max(0, Math.min(host.getWidth(), localX)),
                Math.max(0, Math.min(host.getHeight(), localY)), push);
        checkRest();
    }

    private void checkRest() {
        if (onRest == null || horizontal.moving() || vertical.moving() || contact.moving()) return;
        Runnable finished = onRest;
        onRest = null;
        finished.run();
    }

    void release() { release(null); }

    void release(Runnable finished) {
        onRest = null;
        if (direct) {
            horizontal.seek(0);
            vertical.seek(0);
        } else {
            horizontal.startToward(0, RETURN_GAIN);
            vertical.startToward(0, RETURN_GAIN);
        }
        if (contact.value() < .12f) contact.release();
        else contact.startToward(0, RETURN_GAIN);
        onRest = finished;
        checkRest();
    }

    void reset() {
        onRest = null;
        horizontal.place(0);
        vertical.place(0);
        contact.place(0);
    }
}
