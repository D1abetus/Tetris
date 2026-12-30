package fi.tetris.peli;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Builds views in the colours of the current theme and in the current language. */
final class Ui {
    static final int FILL = ViewGroup.LayoutParams.MATCH_PARENT;
    static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    interface Pick {
        void pick(int index);
    }

    final Context context;
    final Theme theme;
    final Texts texts;
    private final float density;

    Ui(Context context, Theme theme, Texts texts) {
        this.context = context;
        this.theme = theme;
        this.texts = texts;
        density = context.getResources().getDisplayMetrics().density;
    }

    String t(String key) {
        return texts.get(key);
    }

    int dp(float v) {
        return Math.round(v * density);
    }

    GradientDrawable shape(int color, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    GradientDrawable outlined(int color, int line, float width, float radius) {
        GradientDrawable d = shape(color, radius);
        d.setStroke(dp(width), line);
        return d;
    }

    /** Adds the ripple shown under a finger. */
    Drawable pressable(Drawable d, float radius) {
        return new RippleDrawable(ColorStateList.valueOf(theme.text & 0xFFFFFF | 0x33000000), d, shape(0xFFFFFFFF, radius));
    }

    TextView text(String s, float size, int color, boolean bold) {
        TextView v = new TextView(context);
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        v.setTextColor(color);
        if (bold) {
            v.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return v;
    }

    TextView heading(String s, float size) {
        TextView v = text(s, size, theme.text, true);
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            v.setAccessibilityHeading(true);
        }
        return v;
    }

    private TextView button(String s, int color, Drawable back, float radius, final Runnable run) {
        TextView v = text(s, 16, color, true);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(48));
        v.setPadding(dp(14), dp(6), dp(14), dp(6));
        v.setBackground(pressable(back, radius));
        asButton(v);
        v.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                run.run();
            }
        });
        return v;
    }

    TextView primary(String s, Runnable run) {
        return button(s, Theme.INK, shape(theme.glow, 12), 12, run);
    }

    TextView plain(String s, Runnable run) {
        return button(s, theme.text, shape(theme.button, 12), 12, run);
    }

    TextView bordered(String s, Runnable run) {
        TextView v = button(s, theme.text, outlined(0, theme.line, 1, 10), 10, run);
        v.setTypeface(Typeface.DEFAULT);
        return v;
    }

    /** Tells screen readers that a view is a button. */
    static void asButton(View v) {
        v.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Button");
            }
        });
        v.setFocusable(true);
    }

    LinearLayout column() {
        LinearLayout l = new LinearLayout(context);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout row() {
        LinearLayout l = new LinearLayout(context);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setBaselineAligned(false);
        return l;
    }

    LinearLayout.LayoutParams size(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    /** A share of a row, with the row's full height or its own. */
    LinearLayout.LayoutParams share(float weight, int height) {
        return new LinearLayout.LayoutParams(0, height, weight);
    }

    static LinearLayout.LayoutParams margins(LinearLayout.LayoutParams p, int left, int top, int right, int bottom) {
        p.setMargins(left, top, right, bottom);
        return p;
    }

    /** Equal buttons side by side. */
    LinearLayout buttons(View... views) {
        LinearLayout l = row();
        for (int i = 0; i < views.length; i++) {
            l.addView(views[i], margins(share(1, FILL), i == 0 ? 0 : dp(10), 0, 0, 0));
        }
        return l;
    }

    /** One choice out of a few, side by side. */
    LinearLayout segments(String[] labels, int chosen, boolean fill, final Pick pick) {
        LinearLayout l = row();
        l.setBackground(shape(theme.deep, 10));
        l.setPadding(dp(4), dp(4), dp(4), dp(4));
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            boolean on = i == chosen;
            TextView b = button(labels[i], on ? theme.text : theme.mist, shape(on ? theme.line : 0, 7), 7, new Runnable() {
                @Override
                public void run() {
                    pick.pick(index);
                }
            });
            if (!on) {
                b.setTypeface(Typeface.DEFAULT);
            }
            b.setSelected(on);
            b.setMinHeight(dp(44));
            b.setPadding(dp(fill ? 4 : 14), dp(4), dp(fill ? 4 : 14), dp(4));
            if (fill) {
                b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            }
            l.addView(b, fill ? share(1, FILL) : size(WRAP, WRAP));
        }
        return l;
    }
}
