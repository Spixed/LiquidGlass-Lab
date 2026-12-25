package dev.spixed.atelier;

abstract class RailBase extends Pane {
    static final float OUTER_CORNER = 18, LENS_CORNER = 14, SEGMENT_GAP = 3;
    final Indicator lens;

    RailBase(android.content.Context context) {
        super(context);
        lens = new Indicator(context);
    }

    abstract void labelColors(int normal, int selected);

    public final void palette(int normal, int selected, int capsule, int raised) {
        labelColors(normal, selected);
        lens.colors(capsule, raised, 0);
    }

    static final class Indicator extends Pane {
        Indicator(android.content.Context context) {
            super(context);
            colors(0xffffc2a0, 0xffffae80, 0x241b1625);
        }

        void contact(float force, float x, float y) {
            feedback(x, y, force);
        }
    }
}
