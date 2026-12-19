package dev.spixed.prism;

import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.RuntimeShader;
import android.util.SparseArray;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

final class Programs {
    private static final SparseArray<String> texts = new SparseArray<>();
    private static final ThreadLocal<SparseArray<RuntimeShader>> effects = ThreadLocal.withInitial(SparseArray::new);

    // createRuntimeShaderEffect snapshots the uniforms. Each caller fills every uniform
    // before binding. Shaders retained by Paint must instead use a private instance.
    static RuntimeShader forEffect(Resources resources, int id) {
        SparseArray<RuntimeShader> programs = effects.get();
        RuntimeShader shader = programs.get(id);
        if (shader == null) {
            shader = create(resources, id);
            programs.put(id, shader);
        }
        return shader;
    }

    static synchronized RuntimeShader create(Resources resources, int id) {
        String text = texts.get(id);
        if (text == null) {
            try (InputStream stream = resources.openRawResource(id)) {
                text = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
                texts.put(id, text);
            } catch (IOException error) {
                throw new IllegalStateException("Unable to read shader " + id, error);
            }
        }
        try {
            return new RuntimeShader(text);
        } catch (IllegalArgumentException error) {
            // Earlier SkSL compilers spell child.eval(p) as sample(child, p).
            if (!String.valueOf(error.getMessage()).contains("cannot swizzle value of type 'shader'")) throw error;
            String legacy = text.replace("plane.eval(", "sample(plane, ")
                    .replace("underlay.eval(", "sample(underlay, ");
            RuntimeShader program = new RuntimeShader(legacy);
            texts.put(id, legacy);
            return program;
        }
    }

    static void rgba(RuntimeShader shader, String name, int color) {
        shader.setFloatUniform(name, Color.red(color) / 255f, Color.green(color) / 255f,
                Color.blue(color) / 255f, Color.alpha(color) / 255f);
    }
}
