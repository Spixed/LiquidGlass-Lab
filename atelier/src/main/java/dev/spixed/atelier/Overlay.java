package dev.spixed.atelier;

import android.graphics.Insets;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsAnimation;
import android.widget.FrameLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.IdentityHashMap;
import java.util.List;

/** An in-window overlay keeps its material in the host's coordinate system. */
public abstract class Overlay extends FrameLayout {
    final FrameLayout host;
    private final IdentityHashMap<View, Integer> hidden = new IdentityHashMap<>();
    private View priorFocus;
    private Runnable closed;
    Insets safe = Insets.NONE;
    int keyboard;
    private WindowInsetsAnimation keyboardAnimation;
    boolean closing;

    Overlay(FrameLayout host) {
        super(host.getContext());
        this.host = host;
        setClickable(true);
        setFocusableInTouchMode(true);
        setClipChildren(false);
        setOnApplyWindowInsetsListener((v, window) -> {
            Insets next = window.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            int ime = window.getInsets(WindowInsets.Type.ime()).bottom;
            if (!safe.equals(next)) {
                safe = next;
                keyboard = ime;
                requestLayout();
            } else if (keyboard != ime) {
                keyboard = ime;
                onKeyboardChanged();
            }
            return window;
        });
    }

    final int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    void onKeyboardChanged() { requestLayout(); }

    // Insets describe the end layout before the IME starts moving. Only animate the offset.
    final void followKeyboard() {
        setWindowInsetsAnimationCallback(new WindowInsetsAnimation.Callback(
                WindowInsetsAnimation.Callback.DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
            @Override public void onPrepare(@NonNull WindowInsetsAnimation animation) {
                if ((animation.getTypeMask() & WindowInsets.Type.ime()) != 0) keyboardAnimation = animation;
            }

            @Override public @NonNull WindowInsets onProgress(@NonNull WindowInsets insets,
                    @NonNull List<WindowInsetsAnimation> running) {
                if (keyboardAnimation != null) onKeyboardFrame(insets.getInsets(WindowInsets.Type.ime()).bottom);
                return insets;
            }

            @Override public void onEnd(@NonNull WindowInsetsAnimation animation) {
                if (animation != keyboardAnimation) return;
                keyboardAnimation = null;
                onKeyboardFrame(keyboard);
            }
        });
    }

    final boolean keyboardMoving() { return keyboardAnimation != null; }
    void onKeyboardFrame(int bottom) { }

    public abstract void dismiss();
    public final void onClosed(@Nullable Runnable task) { closed = task; }
    protected boolean isClosing() { return closing; }

    static boolean hasActiveOverlay(FrameLayout host) {
        for (int i = host.getChildCount() - 1; i >= 0; i--) {
            if (host.getChildAt(i) instanceof Overlay overlay && !overlay.isClosing()) return true;
        }
        return false;
    }

    /** Call from the host's back handler before navigating the underlying page. */
    public static boolean dismissTop(@NonNull FrameLayout host) {
        if (host.getChildCount() == 0 || !(host.getChildAt(host.getChildCount() - 1) instanceof Overlay top)) return false;
        top.dismiss();
        return true;
    }

    final boolean attach() {
        if (getParent() != null || hasActiveOverlay(host)) return false;
        closing = false;
        for (int i = host.getChildCount() - 1; i >= 0; i--) {
            if (host.getChildAt(i) instanceof Notice) host.removeViewAt(i);
        }
        priorFocus = host.findFocus();
        for (int i = 0; i < host.getChildCount(); i++) {
            if (host.getChildAt(i) instanceof Overlay existing && existing.isClosing()) {
                existing.hidden.forEach(hidden::putIfAbsent);
                existing.hidden.clear();
            }
        }
        for (int i = 0; i < host.getChildCount(); i++) {
            View item = host.getChildAt(i);
            if (item instanceof Overlay) continue;
            hidden.putIfAbsent(item, item.getImportantForAccessibility());
            item.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        host.addView(this, -1, -1);
        requestFocus();
        requestApplyInsets();
        return true;
    }

    final void finish() {
        if (getParent() != host) return;
        if (keyboard > 0) getContext().getSystemService(android.view.inputmethod.InputMethodManager.class)
                .hideSoftInputFromWindow(getWindowToken(), 0);
        host.removeView(this);
        if (priorFocus != null && priorFocus.isShown() && !isInTouchMode() && !hasActiveOverlay(host)) priorFocus.requestFocus();
        if (closed != null) closed.run();
    }

    @Override public boolean dispatchTouchEvent(android.view.MotionEvent event) {
        return closing || super.dispatchTouchEvent(event);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getKeyCode() == KeyEvent.KEYCODE_ESCAPE || event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) dismiss();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override protected void onDetachedFromWindow() {
        keyboardAnimation = null;
        hidden.forEach(View::setImportantForAccessibility);
        hidden.clear();
        super.onDetachedFromWindow();
    }
}
