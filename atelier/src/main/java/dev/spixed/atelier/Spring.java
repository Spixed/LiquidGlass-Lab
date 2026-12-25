package dev.spixed.atelier;

import android.view.Choreographer;
import android.view.View;

/** Analytic damped oscillator. Retargeting preserves both speed and position. */
final class Spring implements Choreographer.FrameCallback, View.OnAttachStateChangeListener {
    interface Update { void apply(float value); }

    private final Update update;
    private final View host;
    private MotionTheme theme = MotionTheme.defaults();
    private MotionTheme.Role role;
    private MotionSpec response;
    private double decay, frequency;
    private double position, speed, target;
    private double resolution = .0007;
    private long lastTick;
    private boolean running;

    Spring(View host, MotionTheme.Role role, Update update) {
        this.host = host;
        tune(role);
        this.update = update;
        host.addOnAttachStateChangeListener(this);
    }

    float value() { return (float) position; }
    float velocity() { return (float) speed; }
    boolean moving() { return running; }
    void resolution(double step) { resolution = step; }

    void theme(MotionTheme value) {
        theme = java.util.Objects.requireNonNull(value);
        tune(role);
    }

    void tune(MotionTheme.Role role) {
        this.role = role;
        tune(theme.spec(role));
    }

    void tune(MotionSpec next) {
        if (response == next) return;
        response = next;
        decay = next.omega() * next.zeta();
        frequency = next.omega() * Math.sqrt(1 - next.zeta() * next.zeta());
    }

    void release() {
        // DOWN and UP can land in one frame. Give a brief tap its own outward impulse.
        if (running && target == 1 && position < .12 && speed >= 0) {
            speed = Math.max(speed, response.omega() * theme.strength());
        }
        seek(0);
    }

    void startToward(float value, double gain) {
        speed = (value - position) * response.omega() * gain * theme.strength();
        seek(value);
    }

    void impulse(float target, float change) {
        // v / omega is the excursion an undamped oscillator can gain from velocity alone.
        double limit = response.omega() * .38;
        speed = Math.max(-limit, Math.min(limit, speed + change * theme.strength()));
        seek(target);
    }

    void place(float value) {
        if (running) Choreographer.getInstance().removeFrameCallback(this);
        running = false;
        speed = 0;
        lastTick = 0;
        position = target = value;
        update.apply(value);
    }

    void seek(float value) {
        if (!host.isAttachedToWindow() || !android.animation.ValueAnimator.areAnimatorsEnabled()) {
            place(value);
            return;
        }
        target = value;
        if (!running && (position != target || speed != 0)) {
            running = true;
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    @Override public void doFrame(long now) {
        if (!running) return;
        double dt = lastTick == 0 ? 1.0 / 120 : Math.max(0, (now - lastTick) * 1e-9);
        lastTick = now;
        double delta = position - target;
        double tangent = speed + decay * delta;
        double cosine = Math.cos(dt * frequency);
        double sine = frequency < 1e-5 ? dt : Math.sin(dt * frequency) / frequency;
        double envelope = Math.exp(-decay * dt);
        position = target + envelope * (delta * cosine + tangent * sine);
        speed = envelope * (speed * cosine - (frequency * frequency * delta + decay * tangent) * sine);
        if (Math.abs(position - target) < resolution && Math.abs(speed) < resolution * 13) {
            place((float) target);
        } else {
            Choreographer.getInstance().postFrameCallback(this);
            update.apply(value());
        }
    }

    @Override public void onViewAttachedToWindow(View view) { }

    @Override public void onViewDetachedFromWindow(View view) {
        if (running) place((float) target);
    }
}
