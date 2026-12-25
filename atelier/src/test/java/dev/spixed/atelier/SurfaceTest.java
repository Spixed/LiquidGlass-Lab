package dev.spixed.atelier;

import static dev.spixed.atelier.ComponentTheme.Key.*;
import static org.junit.Assert.*;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {31, 33}, qualifiers = "mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SurfaceTest {
    private final Context context = RuntimeEnvironment.getApplication();

    private Bitmap render(View view, int width, int height) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, width, height);
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(bitmap));
        return bitmap;
    }

    @Test public void translucentEdgeDoesNotFillGhostAndPressPreservesCoverage() {
        Pane pane = new Pane(context);
        pane.colors(0, 0x80ff0000, 0x400000ff);
        Bitmap idle = render(pane, 160, 56);
        assertEquals(0, idle.getPixel(80, 28));
        assertEquals(0x400000ff, idle.getPixel(80, 0));
        pane.feedback(0, 0, .5f);
        assertEquals(0x40ff0000, render(pane, 160, 56).getPixel(80, 28));
        pane.feedback(0, 0, 1);
        assertEquals(0x80ff0000, render(pane, 160, 56).getPixel(80, 28));
        pane.colors(0x700000ff, 0x300000ff, 0);
        pane.feedback(0, 0, .5f);
        assertEquals(0x500000ff, render(pane, 160, 56).getPixel(80, 28));
        pane.fieldColor(0x800000ff);
        assertEquals(Math.round(128 * .78f), Color.alpha(render(pane, 160, 56).getPixel(80, 28)));
    }

    @Test public void draggingOverTheNextRowActuallyDrawsAboveItsElevatedButton() {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        LinearLayout first = new LinearLayout(context), next = new LinearLayout(context);
        column.addView(first, 160, 64);
        column.addView(next, 160, 64);
        next.setElevation(8);
        LensButton red = new LensButton(context), blue = new LensButton(context);
        first.addView(red, 160, 64);
        next.addView(blue, 160, 64);
        red.colors(Color.RED, Color.RED, 0);
        blue.colors(Color.BLUE, Color.BLUE, 0);
        red.dragWithin(0, 72);
        assertEquals(Color.BLUE, render(column, 160, 128).getPixel(80, 96));
        MotionEvent touch = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 80, 32, 0);
        red.dispatchTouchEvent(touch);
        touch.recycle();
        MotionEvent move = MotionEvent.obtain(0, 1, MotionEvent.ACTION_MOVE, 80, 96, 0);
        red.dispatchTouchEvent(move);
        move.recycle();
        assertEquals(Color.RED, render(column, 160, 128).getPixel(80, 96));
        red.setEnabled(false);
        assertEquals(Color.BLUE, render(column, 160, 128).getPixel(80, 96));
    }

    @Test public void capsuleFollowsInsetEvenAfterRethemingResizingAndSwitchingAxes() {
        ChoiceRail rail = new ChoiceRail(context, "A", "B", "C");
        rail.icon(0, null);
        rail.colors(Color.WHITE, Color.WHITE, 0);
        rail.capsule(true);
        rail.applyTheme(ComponentTheme.builder().set(OUTER_CORNER, 7).set(LENS_CORNER, 2).set(INSET, 5).build());
        Bitmap bar = render(rail, 360, 72);
        assertEquals(36, rail.cornerRadius(), 0);
        assertEquals(31, rail.lens.cornerRadius(), 0);
        assertEquals(0, bar.getPixel(1, 1));
        assertNotEquals(Color.WHITE, bar.getPixel(180, 0));
        rail.stroke(Color.RED, 1);
        assertEquals(Color.RED, render(rail, 360, 84).getPixel(180, 0));
        assertEquals(42, rail.cornerRadius(), 0);
        assertEquals(37, rail.lens.cornerRadius(), 0);
        rail.setVertical(true);
        render(rail, 64, 360);
        assertEquals(32, rail.cornerRadius(), 0);
        assertEquals(27, rail.lens.cornerRadius(), 0);
        rail.capsule(false);
        assertEquals(7, rail.cornerRadius(), 0);
        assertEquals(2, rail.lens.cornerRadius(), 0);
    }
}
