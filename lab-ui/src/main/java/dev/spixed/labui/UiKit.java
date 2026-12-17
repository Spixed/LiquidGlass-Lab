package dev.spixed.labui;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/** Pure Android view helpers shared across editor components. */
public final class UiKit {
    private final Activity host;

    public UiKit(Activity host) {
        this.host = host;
    }

    public Activity host() {
        return host;
    }

    public int dp(float number) {
        return Math.round(number * host.getResources().getDisplayMetrics().density);
    }

    public TextView link(String name, int accent, Runnable action) {
        TextView item = label(name, 14, accent);
        item.setGravity(Gravity.CENTER);
        item.setOnClickListener(v -> action.run());
        return item;
    }

    public TextView label(String name, int size, int color) {
        TextView label = new TextView(host);
        label.setText(name);
        label.setTextSize(size);
        label.setTextColor(color);
        label.setGravity(Gravity.CENTER_VERTICAL);
        if (size > 14) label.setTypeface(Typeface.DEFAULT_BOLD);
        return label;
    }

    public GradientDrawable shape(int color, int radiusDp) {
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(color);
        fill.setCornerRadius(dp(radiusDp));
        return fill;
    }

    public LinearLayout column() {
        LinearLayout layout = new LinearLayout(host);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    public LinearLayout row() {
        LinearLayout layout = new LinearLayout(host);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    public LinearLayout.LayoutParams weight(int heightDp) {
        return new LinearLayout.LayoutParams(0, dp(heightDp), 1);
    }

    public void explain(LinearLayout parent, String copy, int detailColor) {
        TextView note = label(copy, 13, detailColor);
        note.setLineSpacing(dp(2), 1);
        parent.addView(note, -1, -2);
    }

    public void divider(LinearLayout parent, int textColor) {
        View line = new View(host);
        line.setBackgroundColor((textColor & 0xffffff) | 0x18000000);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, 1);
        params.setMargins(0, dp(5), 0, dp(10));
        parent.addView(line, params);
    }

    public static String formatValue(float value, String unit) {
        if (unit.equals("switch")) return value == 1 ? "开" : "关";
        String formatted = Math.abs(value - Math.round(value)) < .0001f
                ? Integer.toString(Math.round(value))
                : String.format(Locale.ROOT, "%.2f", value);
        return formatted + switch (unit) {
            case "steps", "count", "ratio", "alpha", "" -> "";
            default -> " " + unit;
        };
    }
}
