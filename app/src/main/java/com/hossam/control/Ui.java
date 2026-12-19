package com.hossam.control;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Small helpers for building the screens in code. */
public final class Ui {
    private Ui() {}

    public static final int BG = 0xFFF4F6FA;
    public static final int CARD = 0xFFFFFFFF;
    public static final int PRIMARY = 0xFF1E5BD8;
    public static final int PRIMARY_DARK = 0xFF1E3A8A;
    public static final int TEXT = 0xFF1B1F2A;
    public static final int MUTED = 0xFF6B7280;
    public static final int RED = 0xFFE5484D;
    public static final int GREEN = 0xFF16A34A;
    public static final int KEY = 0xFFEEF1F6;

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    public static void setupWindow(Activity a) {
        Window w = a.getWindow();
        w.setStatusBarColor(PRIMARY_DARK);
        if (Build.VERSION.SDK_INT >= 27) w.setNavigationBarColor(BG);
        w.getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    }

    public static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    public static void clickable(View v, int color, float radiusPx) {
        GradientDrawable mask = round(Color.WHITE, radiusPx);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33000000), round(color, radiusPx), mask));
        v.setClickable(true);
        v.setFocusable(true);
    }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    /** Coloured top bar with a title and an optional back arrow. Returns the page container. */
    public static LinearLayout page(Activity a, String title, boolean back) {
        setupWindow(a);
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(PRIMARY_DARK);
        int p = dp(a, 14);
        bar.setPadding(p, p, p, p);
        if (back) {
            TextView b = text(a, "→", 24, Color.WHITE, true);
            b.setPadding(0, 0, dp(a, 14), 0);
            b.setOnClickListener(v -> a.finish());
            bar.addView(b);
        }
        TextView t = text(a, title, 20, Color.WHITE, true);
        t.setSingleLine(true);
        bar.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        a.setContentView(root);
        return root;
    }

    public static LinearLayout scrollBody(Activity a, LinearLayout root) {
        ScrollView sv = new ScrollView(a);
        sv.setFillViewport(true);
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = dp(a, 14);
        body.setPadding(p, p, p, p);
        sv.addView(body, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        return body;
    }

    public static TextView button(Context c, String label, int bg, int fg, View.OnClickListener l) {
        TextView b = text(c, label, 16, fg, true);
        b.setGravity(Gravity.CENTER);
        int p = dp(c, 14);
        b.setPadding(p, p, p, p);
        clickable(b, bg, dp(c, 16));
        b.setOnClickListener(l);
        return b;
    }

    public static LinearLayout.LayoutParams lp(int w, int h, float weight, int marginPx) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(w, h, weight);
        l.setMargins(marginPx, marginPx, marginPx, marginPx);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER);
        return r;
    }
}
