package com.abolix.gamebooster;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

final class Ui {
    static final int BG = 0xFF060A14, CARD = 0xFF0F1830, BOX = 0xFF0A1224, AC = 0xFF00E5A0, AC2 = 0xFF4D7CFF,
            PINK = 0xFFB44DFF, TX = 0xFFE8ECF7, MUT = 0xFF8A94B2, BAD = 0xFFFF5D6C, WARN = 0xFFFFB84D,
            CHIP = 0xFF1E2848, DARK = 0xFF04121A;
    static Typeface tf;
    static float density = 3f;

    private Ui() {
    }

    static void init(Context c) {
        density = c.getResources().getDisplayMetrics().density;
        try {
            tf = Typeface.createFromAsset(c.getAssets(), "Vazirmatn.ttf");
        } catch (Exception e) {
            tf = null;
        }
    }

    static int dp(float v) {
        return Math.round(v * density);
    }

    static TextView tv(Context c, String s, int size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (tf != null) t.setTypeface(tf, bold ? Typeface.BOLD : Typeface.NORMAL);
        else if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    static GradientDrawable rect(int color, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(r));
        return g;
    }

    static GradientDrawable grad(int a, int b, int r) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{a, b});
        g.setCornerRadius(dp(r));
        return g;
    }

    static void press(final View v) {
        v.setOnTouchListener((x, e) -> {
            int a = e.getAction();
            if (a == MotionEvent.ACTION_DOWN) {
                x.animate().scaleX(0.95f).scaleY(0.95f).setDuration(90).start();
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                x.animate().scaleX(1f).scaleY(1f).setDuration(140).start();
            }
            return false;
        });
    }

    static Button btn(Context c, String s, int bg, int fg) {
        Button b = new Button(c);
        b.setText(s);
        b.setTextColor(fg);
        b.setAllCaps(false);
        b.setTextSize(13);
        b.setMinHeight(dp(44));
        b.setMinimumHeight(dp(44));
        b.setBackground(rect(bg, 14));
        if (tf != null) b.setTypeface(tf, Typeface.BOLD);
        b.setPadding(dp(10), dp(8), dp(10), dp(8));
        press(b);
        return b;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = rect(CARD, 20);
        g.setStroke(dp(1), 0xFF1B2547);
        l.setBackground(g);
        l.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = dp(12);
        l.setLayoutParams(p);
        return l;
    }

    static LinearLayout.LayoutParams lpw() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.setMargins(dp(3), dp(3), dp(3), dp(3));
        return p;
    }

    static LinearLayout row(Context c, View... vs) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        for (View v : vs) r.addView(v, lpw());
        return r;
    }

    static void fadeIn(View v, long delay) {
        v.setAlpha(0f);
        v.setTranslationY(dp(24));
        v.animate().alpha(1f).translationY(0f).setStartDelay(delay).setDuration(450).start();
    }
}
