package dev.spixed.atelier;

import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ScrollView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/** Temporarily lift a button and its row without changing child indices or layout parameters. */
final class ButtonLift {
    // Two buttons can be returning through the same row. Keep the original Z and clipping
    // until the last user leaves, and rank new presses above all outstanding returns.
    private static final WeakHashMap<ViewGroup, Group> groups = new WeakHashMap<>();

    private static final class Layer {
        final float original;
        final Set<ButtonLift> owners = Collections.newSetFromMap(new WeakHashMap<>());
        float offset;

        Layer(View child) { original = child.getTranslationZ(); }

        void position(View child) {
            float amount = 0;
            for (ButtonLift owner : owners) amount = Math.max(amount, owner.lift.value());
            child.setTranslationZ(original + offset * amount);
        }
    }

    private static final class Group {
        final boolean children, padding;
        final WeakHashMap<View, Layer> layers = new WeakHashMap<>();
        final ArrayList<Layer> order = new ArrayList<>();

        Group(ViewGroup parent) {
            children = parent.getClipChildren();
            padding = parent.getClipToPadding();
            if (!boundary(parent)) {
                parent.setClipChildren(false);
                parent.setClipToPadding(false);
            }
        }

        void raise(ViewGroup parent, View child, ButtonLift owner) {
            Layer layer = layers.computeIfAbsent(child, Layer::new);
            layer.owners.add(owner);
            order.remove(layer);
            order.add(layer);
            // Recompute from the resting elevations so alternating taps never accumulate Z.
            float top = 0;
            for (int i = 0; i < parent.getChildCount(); i++) {
                View sibling = parent.getChildAt(i);
                Layer other = layers.get(sibling);
                float z = other == null ? sibling.getZ() : sibling.getElevation() + other.original;
                top = Math.max(top, z);
            }
            float step = parent.getResources().getDisplayMetrics().density;
            for (View view : layers.keySet()) {
                Layer item = layers.get(view);
                float z = top + (order.indexOf(item) + 1) * step;
                item.offset = z - view.getElevation() - item.original;
                item.position(view);
            }
        }

        void lower(ViewGroup parent, View child, ButtonLift owner) {
            Layer layer = layers.get(child);
            if (owner.lift.value() == 0) layer.owners.remove(owner);
            layer.position(child);
            if (!layer.owners.isEmpty()) return;
            layers.remove(child);
            order.remove(layer);
            if (!layers.isEmpty()) return;
            if (!boundary(parent)) {
                parent.setClipChildren(children);
                parent.setClipToPadding(padding);
            }
            groups.remove(parent);
        }
    }

    private final View button;
    private final Spring lift;
    private ViewGroup row, rows;

    ButtonLift(View button) {
        this.button = button;
        lift = new Spring(button, MotionTheme.Role.REVEAL, this::render);
        lift.tune(new MotionSpec(52, 1));
    }

    private static boolean boundary(ViewGroup group) {
        return group.getId() == android.R.id.content || group instanceof CollapsiblePane
                || group instanceof ScrollView || group instanceof HorizontalScrollView;
    }

    void raise() {
        if (!(button.getParent() instanceof ViewGroup parent)) return;
        lift.place(1);
        row = parent;
        groups.computeIfAbsent(row, Group::new).raise(row, button, this);
        if (!boundary(row) && row.getParent() instanceof ViewGroup column && column.getId() != android.R.id.content) {
            rows = column;
            groups.computeIfAbsent(rows, Group::new).raise(rows, row, this);
        }
    }

    void lower() { lift.seek(0); }
    void reset() { lift.place(0); }

    private void render(float fraction) {
        if (row == null) return;
        groups.get(row).lower(row, button, this);
        if (rows != null) groups.get(rows).lower(rows, row, this);
        if (fraction == 0) row = rows = null;
    }
}
