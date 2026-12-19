package dev.spixed.labui;

import android.app.Activity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.SeekBar;

import java.util.List;

/**
 * Adapter isolating lab-ui from the concrete Motion and Prism libraries.
 * Each demo supplies one implementation wired to its own ComponentTheme and widgets.
 */
public interface ThemeBinding<T> {
    KeyMeta meta(ThemeKey key);

    int defaultColor(ThemeColor color);

    EaseSpec defaultPressEase();

    EaseSpec defaultToneEase();

    double baseOmega(SpringRole role);

    double baseZeta(SpringRole role);

    T buildTheme(LabState state, float defaultRailHeight);

    float get(T theme, ThemeKey key);

    void applyTheme(View view, T theme, View skipRoot, View previewRoot);

    SeekBar createEditorSlider(Activity host, int accent, int text, String title);

    SeekBar createSampleSlider(Activity host, int accent, int text);

    View createSampleDrops(Activity host, int accent, int text);

    void showMenu(FrameLayout overlayHost, T theme, int face, int text, int accent,
                  View anchor, List<MenuEntry> entries);

    Runnable prepareSampleForm(FrameLayout overlayHost, T theme, int face, int text, int accent, Runnable closed);

    String SAMPLE_PROMPT_TITLE = "新建相册";

    Runnable prepareSamplePrompt(FrameLayout overlayHost, T theme, int face, int text, int accent,
                                 java.util.function.BiConsumer<String, Boolean> onConfirm, Runnable closed);

    View createSampleOptionRow(Activity host, int text, int accent);

    View createSampleEntryField(Activity host);

    void showSampleNotice(Activity host, FrameLayout overlayHost, T theme, int bottomMarginPx);

    View createSampleCardStack(Activity host, int face, int accent, int detail, UiKit ui);
}
