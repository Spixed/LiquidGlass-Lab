package dev.spixed.prism;

import static org.junit.Assert.*;
import static dev.spixed.prism.ComponentTheme.Key.*;
import static dev.spixed.prism.GlassStyle.Role.*;
import static dev.spixed.prism.GlassTuning.CurveId.*;
import dev.spixed.prism.GlassTuning.Group;
import dev.spixed.prism.GlassTuning.Param;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.RuntimeShader;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RectF;
import android.graphics.Shader;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.util.ReflectionHelpers;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33)
public class ProgramTest {
    @Test(expected = IllegalArgumentException.class)
    public void invalidUniformIsRejected() { Optics.graduated(Float.NaN); }

    @Test public void chromeSamplesDifferentAreasAndRetainsItsModeBetweenThresholds() {
        android.view.View background = new android.view.View(RuntimeEnvironment.getApplication()) {
            @Override protected void onDraw(android.graphics.Canvas canvas) {
                android.graphics.Paint paint = new android.graphics.Paint();
                int[] levels = {0xff141414, 0xffaaaaaa, 0xfff2f2f2, 0xff8c8c8c};
                for (int i = 0; i < levels.length; i++) {
                    paint.setColor(levels[i]);
                    canvas.drawRect(0, i * 50, 300, (i + 1) * 50, paint);
                }
            }
        };
        background.layout(0, 0, 300, 200);
        BarTone top = new BarTone(false);
        BarTone bottom = new BarTone(true);
        android.graphics.Rect middle = new android.graphics.Rect(0, 50, 300, 100);
        assertTrue(top.sample(background, new android.graphics.Rect(0, 0, 300, 50)));
        assertTrue(bottom.sample(background, new android.graphics.Rect(0, 100, 300, 150)));
        assertFalse(top.sample(background, middle));
        assertFalse(bottom.sample(background, middle));
        assertTrue(top.lightText());
        assertFalse(bottom.lightText());
        assertTrue(bottom.sample(background, new android.graphics.Rect(0, 150, 300, 200)));
        assertTrue(bottom.darkSurface());
        assertFalse(bottom.lightText());
    }

    @Test public void barThresholdsKeepThePreviousModeInsideTheDeadBand() {
        android.view.View patch = new android.view.View(RuntimeEnvironment.getApplication());
        patch.layout(0, 0, 120, 48);
        android.graphics.Rect area = new android.graphics.Rect(0, 0, 120, 48);
        BarTone tone = new BarTone(false);
        // Each row is brightness, expected shade state, expected light ink state.
        int[][] steps = {{61, 0, 0}, {60, 1, 0}, {47, 1, 0}, {46, 1, 1}, {75, 1, 1}, {76, 0, 0}};
        for (int[] step : steps) {
            int gray = Math.round(step[0] * 255 / 100f);
            patch.setBackgroundColor(android.graphics.Color.rgb(gray, gray, gray));
            tone.sample(patch, area);
            assertEquals(step[1] == 1, tone.darkSurface());
            assertEquals(step[2] == 1, tone.lightText());
        }
        // Blue and gray can have the same peak channel but different luminance.
        patch.setBackgroundColor(0xff0000aa);
        assertTrue(tone.sample(patch, area));
        assertTrue(tone.darkSurface());
        assertFalse(tone.lightText());
    }

    @Test @Config(shadows = RecordingOnly.class)
    public void captionDrawsIntoTheLensRecordingWithTheInverseDragTransform() {
        android.content.Context context = RuntimeEnvironment.getApplication();
        android.widget.FrameLayout holder = new android.widget.FrameLayout(context);
        android.graphics.Matrix mapped = new android.graphics.Matrix();
        android.widget.TextView label = new android.widget.TextView(context) {
            @Override protected void onDraw(android.graphics.Canvas canvas) { canvas.getMatrix(mapped); }
        };
        LensButton key = new LensButton(context);
        holder.addView(label);
        holder.addView(key);
        key.underlay(label);
        key.picture(Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888));
        label.layout(0, 110, 100, 130);
        key.layout(0, 0, 100, 100);
        key.setTranslationY(40);
        key.setScaleY(1.25f);
        RenderNode screen = new RenderNode("test");
        screen.setPosition(0, 0, 100, 100);
        key.onDraw(screen.beginRecording());
        screen.endRecording();
        float[] point = {50, 0};
        mapped.mapPoints(point);
        OpticalStack stack = ReflectionHelpers.getField(key, "stack");
        assertEquals(50 + stack.border, point[0], .01);
        assertEquals(66 + stack.border, point[1], .01);
    }

    // Robolectric's native backend can record RenderNodes but lacks the shader effect JNI.
    @Implements(RenderEffect.class)
    public static class RecordingOnly {
        static int bindings;
        @Implementation protected static RenderEffect createRuntimeShaderEffect(RuntimeShader shader, String name) {
            bindings++;
            return null;
        }
    }

    @Test @Config(shadows = RecordingOnly.class)
    public void toolbarTintFadesFromTheTopWithoutRebuildingTheBlur() {
        android.content.Context context = RuntimeEnvironment.getApplication();
        Stage page = new Stage(context);
        page.addView(new android.view.View(context));
        TopFade strip = new TopFade(context);
        page.addView(strip);
        strip.layout(0, 0, 301, 121);
        page.plate.setPosition(0, 0, 301, 390);
        page.plate.beginRecording().drawColor(0xff597d87);
        page.plate.endRecording();
        RenderNode screen = new RenderNode("toolbar");
        screen.setPosition(0, 0, 301, 121);
        Bitmap samples = Bitmap.createBitmap(301, 121, Bitmap.Config.ARGB_8888);
        RecordingOnly.bindings = 0;
        for (int tint : new int[]{0x54e1f7fa, 0x72091325}) {
            strip.tint(tint);
            strip.onDraw(screen.beginRecording());
            screen.endRecording();
            assertEquals(2, RecordingOnly.bindings);
            samples.eraseColor(0);
            strip.draw(new android.graphics.Canvas(samples));
            int alpha = samples.getPixel(150, 0) >>> 24;
            assertEquals(tint >>> 24, alpha, 1);
            assertEquals(alpha * .5, samples.getPixel(150, 60) >>> 24, 1);
            for (int y = 1; y <= 120; y++) {
                int next = samples.getPixel(150, y) >>> 24;
                assertTrue(next <= alpha + 1 && alpha - next <= 3);
                alpha = next;
            }
            assertEquals(0, alpha);
        }
    }

    @Test @Config(shadows = RecordingOnly.class)
    public void footerCoversTheInsetAndReusesTheBlurAcrossColorChanges() {
        android.content.Context context = RuntimeEnvironment.getApplication();
        Stage stage = new Stage(context);
        stage.addView(new android.view.View(context));
        BottomFade strip = new BottomFade(context);
        stage.addView(strip);
        strip.layout(0, 200, 301, 301);
        stage.plate.setPosition(0, 0, 301, 301);
        stage.plate.beginRecording().drawColor(0xff213545);
        stage.plate.endRecording();
        RenderNode screen = new RenderNode("test");
        screen.setPosition(0, 0, 301, 101);
        Bitmap sample = Bitmap.createBitmap(301, 101, Bitmap.Config.ARGB_8888);
        RecordingOnly.bindings = 0;
        for (boolean immersive : new boolean[]{true, false}) {
            int before = RecordingOnly.bindings;
            float previous = 1.1f;
            for (float amount : new float[]{0, .5f, 1}) {
                strip.style(immersive, amount);
                strip.onDraw(screen.beginRecording());
                screen.endRecording();
                assertEquals(before + 2, RecordingOnly.bindings);
                sample.eraseColor(0);
                strip.draw(new android.graphics.Canvas(sample));
                int top = sample.getPixel(0, 0) >>> 24;
                int middle = sample.getPixel(150, 24) >>> 24;
                int bottom = sample.getPixel(300, 100);
                assertEquals(0, top);
                assertTrue(middle > 0 && middle < (bottom >>> 24));
                float luminance = android.graphics.Color.luminance(bottom);
                assertTrue(luminance < previous);
                previous = luminance;
            }
        }
        strip.radius(0);
        strip.onDraw(screen.beginRecording());
        screen.endRecording();
        assertEquals(4, RecordingOnly.bindings);
    }

    @Test @Config(shadows = RecordingOnly.class)
    public void risingSheetKeepsOneFilterApertureAndAQuarterSizeLiveSource() {
        android.content.Context context = RuntimeEnvironment.getApplication();
        Stage root = new Stage(context);
        root.addView(new android.view.View(context));
        Dock dock = new Dock(context);
        root.addView(dock);
        root.layout(0, 0, 360, 720);
        root.plate.setPosition(0, 0, 360, 720);
        root.plate.beginRecording().drawColor(0xff446677);
        root.plate.endRecording();
        assertEquals(90, root.reducedPlate().getWidth());
        assertEquals(180, root.reducedPlate().getHeight());
        Pane panel = dock.surface();
        panel.material(new GlassStyle(60, false, true, false).forRole(GlassStyle.Role.SHEET));
        panel.layout(0, 0, 360, 460);
        RenderNode screen = new RenderNode("test");
        screen.setPosition(0, 0, 360, 720);
        RecordingOnly.bindings = 0;
        int initial = 0;
        for (int offset : new int[]{690, 600, 420, 260, 560}) {
            panel.setTranslationY(offset);
            panel.sourceTint((offset / 4) << 24);
            panel.onDraw(screen.beginRecording());
            screen.endRecording();
            if (initial == 0) initial = RecordingOnly.bindings;
            assertTrue(initial > 1);
            assertEquals(initial, RecordingOnly.bindings);
        }
    }

    @Test @Config(shadows = RecordingOnly.class)
    public void changingInkKeepsThePyramidButChangingBlurRebuildsIt() {
        OpticalStack stack = new OpticalStack(RuntimeEnvironment.getApplication().getResources());
        GlassStyle base = new GlassStyle(60, false, true, false);
        RectF frame = new RectF(0, 0, 360, 52);
        for (int step = 0; step <= 4; step++) {
            RecordingOnly.bindings = 0;
            stack.start(360, 52).drawColor(0xff435e72);
            GlassStyle style = step < 4 ? base : new GlassStyle(60, false, true, true);
            stack.finish(frame, style.forRole(GlassStyle.Role.NAVIGATION, step / 4f), 26, 0, 0, 0);
            if (step == 0 || step == 4) assertTrue(RecordingOnly.bindings > 2);
            else assertEquals(2, RecordingOnly.bindings);
        }
    }

    @Test @Config(shadows = RecordingOnly.class)
    public void discardedPassesAreRecordedAgainWithIdenticalBoundsAndMaterial() {
        OpticalStack stack = new OpticalStack(RuntimeEnvironment.getApplication().getResources());
        Optics optics = new GlassStyle(60, true, true, false).raised(true);
        RectF frame = new RectF(0, 0, 124, 46);
        for (int cycle = 0; cycle < 4; cycle++) {
            stack.start(124, 46).drawColor(0xff205050);
            stack.finish(frame, optics, 23, 62, 23, 1);
            java.util.List<RenderNode> passes = ReflectionHelpers.getField(stack, "steps");
            assertTrue(stack.output.hasDisplayList());
            assertTrue(stack.backing().hasDisplayList());
            assertTrue(passes.get(0).hasDisplayList());
            if (cycle == 0) stack.output.discardDisplayList();
            if (cycle == 1) passes.get(0).discardDisplayList();
            if (cycle == 2) stack.backing().discardDisplayList();
        }
    }

    @Test @Config(shadows = RecordingOnly.class)
    public void repeatedLiftRebuildsTheNestedSourceAndTheIndicator() {
        android.content.Context context = RuntimeEnvironment.getApplication();
        GlassStyle theme = new GlassStyle(60, true, true, false);
        RenderNode screen = new RenderNode("test");
        screen.setPosition(0, 0, 360, 52);
        for (boolean nav : new boolean[]{true, false}) {
            ChoiceRail bar = new ChoiceRail(context, "A", "B", "C");
            if (nav) bar.icon(0, new android.graphics.drawable.ColorDrawable());
            bar.picture(Bitmap.createBitmap(360, 52, Bitmap.Config.ARGB_8888));
            bar.material(theme.forRole(nav ? GlassStyle.Role.NAVIGATION : GlassStyle.Role.SEGMENTS));
            bar.palette(0xffffffff, 0xff70e6d2, theme.raised(nav));
            bar.layout(0, 0, 360, 52);
            bar.lens.layout(0, 0, 120, 52);
            bar.onDraw(screen.beginRecording());
            screen.endRecording();
            OpticalStack base = ReflectionHelpers.getField(bar, "stack");
            assertNotNull(base);
            for (int cycle = 0; cycle < 3; cycle++) {
                bar.lens.contact(1, 32, 18);
                bar.lens.onDraw(screen.beginRecording());
                screen.endRecording();
                OpticalStack raised = ReflectionHelpers.getField(bar.lens, "stack");
                assertTrue(raised.recorded());
                assertTrue(base.backing().hasDisplayList());
                int surface = ReflectionHelpers.getField(base, "surfaceAlpha");
                assertTrue(surface >= 190);
                assertEquals(nav, surface < 255);
                bar.lens.contact(0, 32, 18);
                bar.lens.onDraw(screen.beginRecording());
                screen.endRecording();
                raised.output.discardDisplayList();
                base.backing().discardDisplayList();
            }
        }
    }

    @Test @Config(shadows = RecordingOnly.class)
    public void risingPromptKeepsOneFilterApertureAndAQuarterSizeLiveSource() {
        android.content.Context context = RuntimeEnvironment.getApplication();
        Stage root = new Stage(context);
        root.addView(new android.view.View(context));
        InputPrompt prompt = new InputPrompt(root, ComponentTheme.defaults(), "New", 0xfff6fafc, 0xff131e2c, 0xff103e94);
        prompt.show();
        root.layout(0, 0, 360, 720);
        root.plate.setPosition(0, 0, 360, 720);
        root.plate.beginRecording().drawColor(0xff446677);
        root.plate.endRecording();
        Pane panel = prompt.surface();
        assertEquals(8, panel.material().blur(), 0);
        assertEquals(.25f, panel.material().profile().sampling(), 0);
        panel.layout(18, 420, 342, 680);
        RenderNode screen = new RenderNode("test");
        screen.setPosition(0, 0, 360, 720);
        RecordingOnly.bindings = 0;
        int initial = 0;
        for (int offset : new int[]{300, 180, 90, 0}) {
            panel.setTranslationY(offset);
            panel.onDraw(screen.beginRecording());
            screen.endRecording();
            if (initial == 0) initial = RecordingOnly.bindings;
            assertTrue(initial > 1);
            assertEquals(initial, RecordingOnly.bindings);
        }
        assertEquals(90, root.reducedPlate().getWidth());
        assertEquals(180, root.reducedPlate().getHeight());
    }

    private static Stage modalStage() {
        android.content.Context context = RuntimeEnvironment.getApplication();
        Stage root = new Stage(context);
        root.addView(new android.view.View(context));
        root.plate.setPosition(0, 0, 360, 720);
        root.plate.beginRecording().drawColor(0xffe5ebf1);
        root.plate.endRecording();
        return root;
    }

    private static void layoutStage(Stage root) {
        root.measure(android.view.View.MeasureSpec.makeMeasureSpec(360, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(720, android.view.View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 360, 720);
    }

    private static void record(Pane surface) {
        RenderNode frame = new RenderNode("modal frame");
        frame.setPosition(0, 0, 360, 720);
        surface.onDraw(frame.beginRecording());
        frame.endRecording();
    }

    @Test @Config(shadows = RecordingOnly.class)
    public void modalBackButtonLeavesAllFourCornersClear() {
        Stage root = modalStage();
        FormSheet form = new FormSheet(root, ComponentTheme.defaults(), "Form", -1, -2, -3);
        form.show();
        layoutStage(root);
        android.view.ViewGroup panel = (android.view.ViewGroup) form.surface().getChildAt(0);
        android.view.ViewGroup header = (android.view.ViewGroup) panel.getChildAt(0);
        LensButton back = (LensButton) header.getChildAt(0);
        android.graphics.Outline outline = new android.graphics.Outline();
        back.getOutlineProvider().getOutline(back, outline);
        assertEquals(0, back.material().shadow(), 0);
        assertTrue(back.getClipToOutline());
        assertEquals(back.getWidth(), back.getHeight());
        assertEquals(back.getWidth() * .5f, outline.getRadius(), 0);
        assertTrue(back.material().profile().refraction() > 0);
    }

    @Test @Config(shadows = RecordingOnly.class)
    public void modalPromptControlsReuseTheParentFiltering() {
        Stage root = modalStage();
        InputPrompt prompt = new InputPrompt(root, ComponentTheme.defaults(), "New", -1, -2, -3);
        prompt.show();
        layoutStage(root);
        record(prompt.surface());
        RecordingOnly.bindings = 0;
        LensButton confirm = ReflectionHelpers.getField(prompt, "confirm");
        Pane cancel = (Pane) ((android.view.ViewGroup) confirm.getParent()).getChildAt(0);
        for (Pane control : new Pane[]{prompt.field().surface(), confirm, cancel}) {
            record(control);
            OpticalStack stack = ReflectionHelpers.getField(control, "stack");
            assertEquals("no intermediate filter layers", 0, (int) ReflectionHelpers.getField(stack, "used"));
        }
        assertEquals("one refraction shader per control", 3, RecordingOnly.bindings);
    }

    @Test @Config(shadows = RecordingOnly.class)
    public void modalFieldKeepsItsParentCoordinatesDuringFractionalTravel() {
        Stage root = modalStage();
        InputPrompt prompt = new InputPrompt(root, ComponentTheme.defaults(), "New", -1, -2, -3);
        prompt.show();
        layoutStage(root);
        Pane panel = prompt.surface();
        Pane field = prompt.field().surface();
        record(panel);
        record(field);
        android.graphics.Matrix original = new android.graphics.Matrix(ReflectionHelpers.getField(field, "lastDrawn"));
        for (int i = 0; i < 24; i++) {
            panel.setTranslationY(180.3f - i * 17.21f);
            record(field);
            assertEquals(original, ReflectionHelpers.getField(field, "lastDrawn"));
        }
        prompt.field().setTranslationY(7);
        record(field);
        assertNotEquals(original, ReflectionHelpers.getField(field, "lastDrawn"));
    }

    @Test @Config(shadows = RecordingOnly.class)
    public void modalFormTravelKeepsOneBackdrop() {
        Stage root = modalStage();
        FormSheet form = new FormSheet(root, ComponentTheme.defaults(), "Form", -1, -2, -3);
        form.show();
        layoutStage(root);
        checkTravel(form.surface(), 0);
        form.surface().sceneSnapshot(Bitmap.createBitmap(90, 180, Bitmap.Config.ARGB_8888));
        checkTravel(form.surface(), 0);
    }

    @Test @Config(shadows = RecordingOnly.class)
    public void modalPromptTravelKeepsOneBackdropPerKeyboardTarget() {
        Stage root = modalStage();
        InputPrompt prompt = new InputPrompt(root, ComponentTheme.defaults(), "New", -1, -2, -3);
        prompt.input().setText("New");
        prompt.option("Favorite", false);
        prompt.show();
        layoutStage(root);
        checkTravel(prompt.surface(), 0);
        prompt.dispatchApplyWindowInsets(new android.view.WindowInsets.Builder().setInsets(
                android.view.WindowInsets.Type.ime(), android.graphics.Insets.of(0, 0, 0, 260)).build());
        layoutStage(root);
        checkTravel(prompt.surface(), 260);
        prompt.surface().sceneSnapshot(Bitmap.createBitmap(90, 180, Bitmap.Config.ARGB_8888));
        checkTravel(prompt.surface(), 260);
    }

    private static void checkTravel(Pane surface, int keyboard) {
        java.util.Set<String> inputs = new java.util.HashSet<>();
        for (int frame = 1; frame <= 24; frame++) {
            float progress = frame / 24f;
            if (surface.getParent() instanceof Dock dock) {
                ReflectionHelpers.callInstanceMethod(dock, "render", ReflectionHelpers.ClassParameter.from(
                        float.class, surface.getHeight() * progress));
            } else {
                surface.setTranslationY((720 - surface.getTop()) * (1 - progress) - keyboard * progress);
            }
            record(surface);
            android.graphics.Matrix sample = ReflectionHelpers.getField(surface, "lastDrawn");
            int tint = ReflectionHelpers.getField(surface, "sourceTint");
            inputs.add(sample.toShortString() + tint);
        }
        assertEquals("distinct optical inputs in 24 frames", 1, inputs.size());
        android.graphics.Matrix sample = ReflectionHelpers.getField(surface, "lastDrawn");
        float[] local = {surface.getX(), surface.getY()};
        sample.mapPoints(local);
        assertArrayEquals(new float[]{0, 0}, local, .01f);
    }

    @Test @Config(shadows = RecordingOnly.class)
    public void highDensityModalReducesOnlyItsGlassFinishAndPreservesSceneCoordinates() {
        android.content.Context context = RuntimeEnvironment.getApplication();
        Stage root = new Stage(context);
        FormSheet form = new FormSheet(root, ComponentTheme.defaults(), "Form", -1, -2, -3);
        Pane panel = form.surface();
        assertEquals(.125f, panel.material().profile().sampling(), 0);
        OpticalStack stack = new OpticalStack(context.getResources(), true);
        int width = 1271, height = 1775;
        RectF frame = new RectF(0, 0, width, height);
        int w = width + 2 * stack.border, h = height + 2 * stack.border;
        for (Optics style : new Optics[]{panel.material(), Optics.clear(0x11ffffff), panel.material()}) {
            stack.start(width, height).drawColor(0xff446677);
            stack.finish(frame, style, 96, 0, 0, 0);
            RenderNode output = stack.output;
            assertEquals(style.blur() >= 4 ? (w + 1) / 2 : w, output.getWidth());
            assertEquals(w, output.getWidth() * output.getScaleX(), .001);
            assertEquals(h, output.getHeight() * output.getScaleY(), .001);
            assertEquals(0, output.getPivotX(), 0);
            assertEquals(0, output.getPivotY(), 0);
        }
    }

    @Test public void presetRadiiAndMasksAtDefaultTransparency() {
        GlassStyle light = new GlassStyle(60, false, true, false);
        Optics key = light.forRole(GlassStyle.Role.BUTTON);
        assertEquals(0x50e1f7fa, key.tint());
        assertEquals(.5f, key.profile().sampling(), 0);
        assertEquals(4.09f, key.blur() * 3.5f * key.profile().sampling(), .01f);
        Optics card = light.forRole(GlassStyle.Role.CARD);
        assertEquals(0x5bd4edf4, card.tint());
        assertEquals(.125f, card.profile().sampling(), 0);
        assertEquals(12.16f, card.blur() * 3.5f * card.profile().sampling(), .01f);
        assertEquals(0, light.raised(true).blur(), 0);
        assertEquals(1, light.raised(true).profile().sampling(), 0);
        assertEquals(.20f, light.raised(true).profile().refraction(), .0001f);
        assertEquals(.18f, light.raised(false).profile().refraction(), .0001f);
        assertEquals(.20f, light.raised(true).profile().thickness(), .0001f);
        assertEquals(.34f, light.raised(false).profile().thickness(), .0001f);
        assertFalse(light.raised(true).profile().continuous());
        assertFalse(light.raised(false).profile().continuous());
        assertEquals(0, new GlassStyle(60, false, true, true).raised(true).profile().refraction(), 0);
        GlassStyle dark = new GlassStyle(60, true, true, false);
        assertEquals(0x3a071727, dark.forRole(GlassStyle.Role.CARD).tint());
        assertEquals(0x46405c78, dark.forRole(GlassStyle.Role.BUTTON).profile().glaze());
    }

    @Test public void swatchSwitchesSamplingWithoutDensityDrift() {
        for (float scale : new float[]{1, 2.75f, 3.5f}) {
            Optics a = new GlassStyle(60, false, true, false).swatch(scale);
            assertEquals(7, a.blur() * scale * a.profile().sampling(), .001);
            assertEquals(.746, a.profile().thickness(), .0005);
            Optics b = new GlassStyle(72, false, true, false).swatch(scale);
            assertEquals(11, b.blur() * scale * b.profile().sampling(), .001);
            assertEquals(1, b.profile().sampling(), .0001);
            assertEquals(.215, b.profile().refraction(), .0005);
            assertEquals(.712, b.profile().thickness(), .0005);
        }
    }

    @Test public void transparencyDecreasesBlurAndPigmentAcrossAllRoles() {
        for (int flags = 0; flags < 8; flags++) {
            boolean dark = (flags & 1) != 0;
            boolean immersive = (flags & 2) != 0;
            boolean matte = (flags & 4) != 0;
            for (GlassStyle.Role role : GlassStyle.Role.values()) {
                Optics last = new GlassStyle(0, dark, immersive, matte).forRole(role);
                for (int i = 1; i <= 100; i++) {
                    Optics next = new GlassStyle(i, dark, immersive, matte).forRole(role);
                    assertTrue(next.blur() > 0 && next.blur() < last.blur());
                    assertTrue((next.tint() >>> 24) <= (last.tint() >>> 24));
                    assertEquals(matte, next.profile().refraction() == 0);
                    last = next;
                }
            }
        }
    }

    @Test public void previewSamplesRemainMonotoneThroughQualityChanges() {
        float lastRadius = Float.MAX_VALUE;
        float lastSample = 0;
        for (int i = 0; i <= 100; i++) {
            GlassStyle style = new GlassStyle(i, false, true, false);
            Optics preview = style.swatch(1);
            assertTrue(preview.blur() <= lastRadius);
            assertTrue(preview.profile().sampling() >= lastSample);
            assertEquals(preview.blur(), style.swatch(3.5f).blur() * 3.5f, .001);
            lastRadius = preview.blur();
            lastSample = preview.profile().sampling();
        }
        assertEquals(1, lastSample, 0);
    }

    private RuntimeShader compile(int resource) {
        RuntimeShader shader = Programs.create(RuntimeEnvironment.getApplication().getResources(), resource);
        if (resource != R.raw.prism_drops) {
            Bitmap pixels = Bitmap.createBitmap(120, 48, Bitmap.Config.ARGB_8888);
            BitmapShader source = new BitmapShader(pixels, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            shader.setInputShader(resource == R.raw.prism_optic ? "underlay" : "plane", source);
            if (resource != R.raw.prism_grade) shader.setFloatUniform("crop", .5f, .5f, 119.5f, 47.5f);
        }
        return shader;
    }

    @Test public void bindOptics() {
        RuntimeShader lens = compile(R.raw.prism_optic);
        lens.setFloatUniform("origin", 60, 24);
        lens.setFloatUniform("pixelSize", 1, 1);
        lens.setFloatUniform("extent", 60, 24);
        lens.setFloatUniform("profile", 24, 2.4f, 10, 5);
        lens.setFloatUniform("finish", 1, .03f, 1, .08f);
        lens.setFloatUniform("lighting", -.6f, -.8f, 5, .2f);
        lens.setFloatUniform("unit", 2);
        lens.setFloatUniform("fingertip", 12, 9, 1);
    }

    @Test public void bindFilters() {
        RuntimeShader down = compile(R.raw.prism_pyramid);
        down.setFloatUniform("stride", 1.25f);
        down.setFloatUniform("expanding", 0);
        RuntimeShader gradient = compile(R.raw.prism_focus);
        gradient.setFloatUniform("interval", 0, 48);
        gradient.setFloatUniform("ramp", .6f, .15f);
        gradient.setFloatUniform("axis", 8, 0);
        Programs.rgba(gradient, "fog", 0x54d7eff6);
        compile(R.raw.prism_grade).setFloatUniform("chroma", 1.5f);
    }

    @Test public void bindDropRail() {
        RuntimeShader drops = compile(R.raw.prism_drops);
        drops.setFloatUniform("stopScale", .55f);
        drops.setFloatUniform("rail", 16, 24, 22, 4);
        drops.setFloatUniform("mover", 40, 8, 1);
        Programs.rgba(drops, "pigment", 0xff55eeee);
        Programs.rgba(drops, "resting", 0x80ccffff);
    }

    @Test public void implicitAndExplicitThemesMatchForEveryEnvironment() {
        GlassTuning tuning = GlassTuning.defaults();
        for (int flags = 0; flags < 8; flags++) {
            for (int step : new int[]{0, 19, 50, 71, 100}) {
                GlassStyle g = new GlassStyle(step, (flags & 1) != 0, (flags & 2) != 0, (flags & 4) != 0);
                for (GlassStyle.Role role : GlassStyle.Role.values()) {
                    assertEquals(g.forRole(role), g.forRole(role, tuning));
                    assertEquals(g.forRole(role, .3f), g.forRole(role, .3f, tuning));
                }
                assertEquals(g.raised(true), g.raised(true, tuning));
                assertEquals(g.raised(false, .6f), g.raised(false, .6f, tuning));
                assertEquals(g.graduated(), g.graduated(tuning));
                assertEquals(g.swatch(2), g.swatch(2, tuning));
            }
        }
    }

    @Test public void absoluteChannelIsIndependentOfOtherFieldsAndBuilderReuse() {
        GlassStyle g = new GlassStyle(40, true, false, false);
        Optics original = g.forRole(CARD);
        Optics.Profile p = original.profile();
        GlassTuning.Builder b = GlassTuning.builder().override(Param.LIGHT_ANGLE, 205);
        GlassTuning one = b.build();
        b.override(Param.LIGHT_ANGLE, 117).override(Param.RIM_PIXELS, 8).override(Param.SPREAD, .46f)
                .override(Param.REFRACTION, .37f).override(Param.THICKNESS, .96f);
        Optics.Profile onlyAngle = new Optics.Profile(p.sampling(), p.depth(), p.refraction(), p.thickness(),
                205, p.rimPixels(), p.spread(), p.base(), p.glaze(), p.blend(), p.continuous());
        assertEquals(new Optics(original.tint(), original.blur(), original.shoulder(), original.bend(),
                original.dispersion(), original.saturation(), original.shine(), original.shadow(), 0, onlyAngle),
                g.forRole(CARD, one));
        for (Optics o : new Optics[]{g.raised(true, b.build()), g.swatch(2, b.build()), g.forRole(CARD, .5f, b.build())}) {
            assertEquals(117, o.profile().angle(), 0);
            assertEquals(8, o.profile().rimPixels(), 0);
            assertEquals(.46, o.profile().spread(), .001);
            assertEquals(.37, o.profile().refraction(), .001);
            assertEquals(.96, o.profile().thickness(), .001);
        }
    }

    @Test public void groupWarpRunsBeforeBranchWarpThenGroupAndBranchScaling() {
        GlassTuning.Builder b = GlassTuning.builder().warp(Group.RADIUS, t -> t * t)
                .warp(RADIUS_SMALL_LIQUID, t -> t + .25).scale(Group.RADIUS, 1.2f)
                .scale(RADIUS_SMALL_LIQUID, (t, v) -> v + t)
                .scale(Group.ALPHA, (t, v) -> v * (1 - .12f * t));
        GlassStyle g = new GlassStyle(50, false, true, false);
        Optics button = g.forRole(BUTTON, b.build());
        assertEquals(g.forRole(BUTTON).blur() * 1.2f + .5f, button.blur(), .0001);
        assertEquals((g.forRole(BUTTON).tint() >>> 24) * .94, button.tint() >>> 24, 1);
        GlassStyle quarter = new GlassStyle(25, false, true, false);
        assertEquals(quarter.forRole(CARD).blur() * 1.2f, g.forRole(CARD, b.build()).blur(), .0001);
        b.scale(Group.RADIUS, 128);
        assertEquals(96, g.forRole(BUTTON, b.build()).blur(), 0);
        b.override(Param.RADIUS, 6).warp(Group.RADIUS, t -> Double.NaN);
        assertEquals(6, g.forRole(BUTTON, b.build()).blur(), 0);
    }

    @Test public void exponentPreviewAndColorRulesCanBeSharedAcrossThreads() {
        GlassTuning t = GlassTuning.builder().exponent(2.25).scale(Group.PREVIEW, .5f)
                .color(GlassTuning.Color.PRIMARY, 0xff336644).override(Param.ALPHA, 213).build();
        GlassStyle clear = new GlassStyle(0, false, true, false);
        assertEquals(.43, clear.swatch(1, t).profile().thickness(), .0001);
        assertEquals(.17, clear.swatch(1, t).profile().refraction(), .0001);
        assertEquals(0xd5336644, clear.forRole(CIRCLE, t).tint());
        Optics baseline = new GlassStyle(40, false, true, false).forRole(CIRCLE, t);
        assertNotEquals(new GlassStyle(40, false, true, false).forRole(CIRCLE).blur(), baseline.blur(), .001);
        java.util.stream.IntStream.range(0, 256).parallel().forEach(i ->
                assertEquals(baseline, new GlassStyle(40, false, true, false).forRole(CIRCLE, t)));
    }

    @Test public void invalidTuningFailsAtConstructionOrFirstEvaluation() {
        assertThrows(IllegalArgumentException.class, () -> GlassTuning.builder().override(Param.SHADOW, 2));
        assertThrows(IllegalArgumentException.class, () -> GlassTuning.builder().exponent(0));
        assertThrows(IllegalArgumentException.class, () -> GlassTuning.builder().scale(Group.LIGHTING, -1));
        GlassStyle g = new GlassStyle(60, false, true, false);
        GlassTuning a = GlassTuning.builder().warp(Group.ALPHA, x -> 1.1).build();
        GlassTuning b = GlassTuning.builder().scale(Group.ALPHA, (x, v) -> Float.NaN).build();
        assertThrows(IllegalArgumentException.class, () -> g.forRole(CIRCLE, a));
        assertThrows(IllegalArgumentException.class, () -> g.forRole(CIRCLE, b));
        assertThrows(IllegalArgumentException.class, () -> g.raised(true, Float.NaN));
    }

    @Test public void themeDrivesFadePixelsAndToneSampling() {
        android.content.Context context = RuntimeEnvironment.getApplication();
        ComponentTheme theme = ComponentTheme.builder().set(TOP_BLUR, 8).set(TOP_RAMP, .45f)
                .set(BOTTOM_BLUR, 6).set(BOTTOM_RAMP, .81f).set(COLUMNS, 9).set(ROWS, 3)
                .set(INK_ENTER, 27).set(SHADE_ENTER, 55).set(LIGHT_RETURN, 80)
                .set(LUMA_MIX, 1).set(TRANSITION_MS, 0).color(ComponentTheme.Color.TOP_DAY, 0xaabbccdd)
                .color(ComponentTheme.Color.BOTTOM_DAY, 0x88442211).build();
        TopFade top = new TopFade(context);
        BottomFade bottom = new BottomFade(context);
        Bitmap pixels = Bitmap.createBitmap(100, 80, Bitmap.Config.ARGB_8888);
        for (EdgeFade layer : new EdgeFade[]{top, bottom}) {
            layer.layout(0, 0, 100, 80);
            if (layer == top) top.applyTheme(theme);
            else bottom.applyTheme(theme);
            assertEquals(layer == top ? .45f : .81f, (float) ReflectionHelpers.getField(layer, "ramp"), .001);
            assertEquals(layer == top ? 8 : 6, (float) ReflectionHelpers.getField(layer, "radius"), 0);
            pixels.eraseColor(0);
            layer.draw(new android.graphics.Canvas(pixels));
            assertEquals(layer == top ? 170 : 136, pixels.getPixel(50, layer == top ? 0 : 79) >>> 24, 1);
        }
        BarTone tone = new BarTone(false, () -> {}, () -> {});
        tone.applyTheme(theme);
        Bitmap grid = ReflectionHelpers.getField(tone, "grid");
        assertEquals(9, grid.getWidth());
        assertEquals(3, grid.getHeight());
        android.view.View target = new android.view.View(context);
        target.layout(0, 0, 100, 80);
        target.setBackgroundColor(0xff0000ff);
        android.graphics.Rect area = new android.graphics.Rect(0, 0, 100, 80);
        assertTrue(tone.sample(target, area));
        assertEquals(1, tone.contentFraction(), 0);
        tone.applyTheme(theme.toBuilder().set(LUMA_MIX, 0).build());
        assertTrue(tone.sample(target, area));
        assertEquals(0, tone.surfaceFraction(), 0);
    }

    @Test public void sliderPaintUsesTrackAndThumbDimensions() {
        Level slider = new Level(RuntimeEnvironment.getApplication());
        slider.applyTheme(ComponentTheme.builder().set(TRACK_WIDTH, 12).set(THUMB_RADIUS, 16)
                .set(THUMB_SHADOW, 0).color(ComponentTheme.Color.THUMB, 0xffee3300).build());
        slider.palette(0xff116655, 0xff337799);
        slider.setProgress(50);
        slider.layout(0, 0, 300, 64);
        Bitmap pixels = Bitmap.createBitmap(300, 64, Bitmap.Config.ARGB_8888);
        slider.draw(new android.graphics.Canvas(pixels));
        assertEquals(0xff116655, pixels.getPixel(80, 27));
        assertEquals(0, pixels.getPixel(80, 24));
        assertEquals(0xffee3300, pixels.getPixel(150, 18));
        assertEquals(0, pixels.getPixel(150, 14));
    }

    // Gradient dithering can move an 8-bit channel by one code value on the software canvas.
    private void assertWash(int expected, int actual) {
        for (int shift = 0; shift < 32; shift += 8) {
            assertEquals((expected >>> shift) & 255, (actual >>> shift) & 255, 1);
        }
    }

    @Test public void topWashUsesNightColorAndRetainsToneWhenThePaletteChanges() {
        TopFade top = new TopFade(RuntimeEnvironment.getApplication());
        top.layout(0, 0, 80, 160);
        int day = 0xffeeddcc, night = 0xff101820;
        ComponentTheme palette = ComponentTheme.builder().color(ComponentTheme.Color.TOP_DAY, day)
                .color(ComponentTheme.Color.TOP_NIGHT, night).build();
        top.applyTheme(palette);
        Bitmap pixels = Bitmap.createBitmap(80, 160, Bitmap.Config.ARGB_8888);
        for (float amount : new float[]{0, .5f, 1}) {
            pixels.eraseColor(0);
            top.tone(amount);
            top.draw(new android.graphics.Canvas(pixels));
            assertWash(BarTone.mix(day, night, amount), pixels.getPixel(40, 0));
            assertEquals(0, pixels.getPixel(40, 159) >>> 24, 1);
        }
        top.applyTheme(palette.toBuilder().color(ComponentTheme.Color.TOP_NIGHT, 0xff402016).build());
        top.draw(new android.graphics.Canvas(pixels));
        assertWash(0xff402016, pixels.getPixel(40, 0));
        top.tint(day);
        top.tone(1);
        top.draw(new android.graphics.Canvas(pixels));
        assertWash(0xff402016, pixels.getPixel(40, 0));
        for (float bad : new float[]{-.1f, 1.1f, Float.NaN}) {
            assertThrows(IllegalArgumentException.class, () -> top.tone(bad));
        }
    }

    @Test @Config(qualifiers = "+night") public void topWashStartsWithSystemNightMode() {
        TopFade top = new TopFade(RuntimeEnvironment.getApplication());
        top.applyTheme(ComponentTheme.builder().color(ComponentTheme.Color.TOP_NIGHT, 0xff182438).build());
        top.layout(0, 0, 60, 160);
        Bitmap pixels = Bitmap.createBitmap(60, 160, Bitmap.Config.ARGB_8888);
        top.draw(new android.graphics.Canvas(pixels));
        assertWash(0xff182438, pixels.getPixel(20, 0));
    }

    @Test public void curveEditsComposeWithProgressAndScaleAndRemainImmutable() {
        GlassTuning.Builder b = GlassTuning.builder().exponent(2).curve(RADIUS_SMALL_LIQUID, 12, 4, -.5f);
        GlassTuning first = b.build();
        assertEquals(12, first.curve(RADIUS_SMALL_LIQUID, 0), 0);
        assertEquals(4, first.curve(RADIUS_SMALL_LIQUID, 100), 0);
        assertEquals(9, first.curve(RADIUS_SMALL_LIQUID, 50), .0001);
        b.curve(RADIUS_SMALL_LIQUID, 10, 2, .5f).warp(Group.RADIUS, t -> t * t)
                .scale(Group.RADIUS, 2).scale(RADIUS_SMALL_LIQUID, (t, v) -> v + t);
        assertEquals(14.75, b.build().curve(RADIUS_SMALL_LIQUID, 50), .0001);
        assertEquals(9, first.curve(RADIUS_SMALL_LIQUID, 50), .0001);
        b.scale(Group.RADIUS, 20);
        assertEquals(96, b.build().curve(RADIUS_SMALL_LIQUID, 50), 0);
        b.override(Param.RADIUS, 7);
        assertEquals(7, new GlassStyle(50, false, true, false).forRole(BUTTON, b.build()).blur(), 0);
    }

    @Test public void allCurvesRespectEndpointsMonotonicityAndInputBounds() {
        for (GlassTuning.CurveId id : GlassTuning.CurveId.values()) {
            for (float gain : new float[]{-1, id.gain, 1}) {
                GlassTuning theme = GlassTuning.builder().curve(id, id.start, id.end, gain).build();
                float last = id.start;
                assertEquals(last, theme.curve(id, 0), 0);
                for (int i = 0; i <= 100; i++) {
                    float current = theme.curve(id, i);
                    assertTrue(current <= last && current >= id.end);
                    if (gain == id.gain) assertEquals(GlassTuning.defaults().curve(id, i), current, 0);
                    last = current;
                }
                assertEquals(id.end, last, 0);
            }
            GlassTuning.Builder b = GlassTuning.builder();
            assertThrows(IllegalArgumentException.class, () -> b.curve(id, id.param.max + 1, 0, 0));
            assertThrows(IllegalArgumentException.class, () -> b.curve(id, 0, 1, 0));
            assertThrows(IllegalArgumentException.class, () -> b.curve(id, 1, -1, 0));
            assertThrows(IllegalArgumentException.class, () -> b.curve(id, Float.NaN, 0, 0));
            assertThrows(IllegalArgumentException.class, () -> b.curve(id, 1, Float.NaN, 0));
            for (float bad : new float[]{-1.1f, 1.1f, Float.NaN, Float.POSITIVE_INFINITY}) {
                assertThrows(IllegalArgumentException.class, () -> b.curve(id, 1, 0, bad));
            }
        }
    }

    @Test public void generatedSharedSourcesCarryValidManifestAndHeaders() throws Exception {
        java.io.File manifest = new java.io.File("build/generated/controllers/main/SOURCE_MANIFEST");
        assertTrue("Expected SOURCE_MANIFEST at " + manifest.getAbsolutePath(), manifest.isFile());
        java.util.List<String> entries = java.nio.file.Files.readAllLines(manifest.toPath())
                .stream().filter(line -> !line.isBlank() && !line.startsWith("#")).toList();
        assertEquals(24, entries.size());
        assertTrue(entries.stream().anyMatch(line -> line.endsWith(" ButtonLift.java")));
        assertTrue(entries.stream().anyMatch(line -> line.endsWith(" CollapsiblePane.java")));
        assertTrue(entries.stream().anyMatch(line -> line.endsWith(" InputPrompt.java")));
        assertTrue(entries.stream().anyMatch(line -> line.endsWith(" CodeField.java")));
        for (String entry : entries) {
            String[] parts = entry.split("\\s+");
            assertEquals(2, parts.length);
            assertTrue("SHA-256 hex expected: " + parts[0], parts[0].matches("[0-9a-f]{64}"));
            java.io.File generated = new java.io.File("build/generated/controllers/main/dev/spixed/prism/" + parts[1]);
            assertTrue(generated.isFile());
            String firstLine = java.nio.file.Files.readAllLines(generated.toPath()).get(0);
            assertTrue(firstLine.startsWith("// @Generated from atelier/src/main/java/dev/spixed/atelier/" + parts[1]));
            assertTrue(firstLine.contains(parts[0]));
        }
    }
}
