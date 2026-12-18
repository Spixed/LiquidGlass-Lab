package dev.spixed.labui;

import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Supplier;

/** Builds interactive detail preview controls for Menu, Form, Option, Field, Feedback, and Card sections. */
final class SamplePreviews<T> {
    private final UiKit ui;
    private final ThemeBinding<T> binding;

    SamplePreviews(UiKit ui, ThemeBinding<T> binding) {
        this.ui = ui;
        this.binding = binding;
    }

    View build(String name, FrameLayout overlayHost, Supplier<T> theme, int face, int text, int accent, int detail,
               Function<String, Drawable> menuIcon) {
        return switch (name) {
            case "菜单" -> {
                TextView open = ui.label("展开菜单  ▾", 14, accent);
                open.setGravity(Gravity.CENTER);
                open.setMinHeight(ui.dp(48));
                open.setOnClickListener(anchor -> {
                    List<MenuEntry> entries = new ArrayList<>();
                    for (String label : new String[]{"全部", "最近", "收藏"}) {
                        entries.add(new MenuEntry(label, menuIcon.apply(label), label.equals(open.getStateDescription()), () -> {
                            open.setStateDescription(label);
                            open.setText(String.format(Locale.ROOT, "%s  ▾", label));
                        }));
                    }
                    binding.showMenu(overlayHost, theme.get(), face, text, accent, anchor, entries);
                });
                yield open;
            }
            case "表单" -> {
                LinearLayout actions = ui.row();
                TextView open = ui.link("打开表单", accent,
                        () -> binding.showSampleForm(overlayHost, theme.get(), face, text, accent));
                actions.addView(open, ui.weight(48));
                TextView prompt = ui.label(ThemeBinding.SAMPLE_PROMPT_TITLE, 14, accent);
                prompt.setGravity(Gravity.CENTER);
                prompt.setSingleLine();
                prompt.setEllipsize(android.text.TextUtils.TruncateAt.END);
                prompt.setOnClickListener(v -> binding.showSamplePrompt(overlayHost, theme.get(), face, text, accent,
                        (nameValue, favorite) -> prompt.setText(favorite ? "★ " + nameValue : nameValue)));
                actions.addView(prompt, ui.weight(48));
                yield actions;
            }
            case "选项行" -> binding.createSampleOptionRow(ui.host(), text, accent);
            case "输入框" -> binding.createSampleEntryField(ui.host());
            case "提示" -> {
                TextView show = ui.link("显示短提示", accent, () -> {
                    T current = theme.get();
                    int bottom = overlayHost.getRootWindowInsets() == null ? 0 : overlayHost.getRootWindowInsets()
                            .getInsets(WindowInsets.Type.systemBars()).bottom;
                    binding.showSampleNotice(ui.host(), overlayHost, current,
                            bottom + ui.dp(binding.get(current, ThemeKey.RAIL_HEIGHT) + 24));
                });
                show.setMinHeight(ui.dp(48));
                yield show;
            }
            case "卡片" -> binding.createSampleCardStack(ui.host(), face, accent, detail, ui);
            default -> null;
        };
    }
}
