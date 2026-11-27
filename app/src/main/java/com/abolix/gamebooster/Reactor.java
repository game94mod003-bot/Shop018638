package com.abolix.gamebooster;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

/** Animated rotating rings with a pulse wave. */
final class Reactor extends View {
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF r = new RectF();
    boolean fin = false;
    float speed = 1f;

    Reactor(Context c) {
        super(c);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float m = Ui.dp(16);
        long t = SystemClock.uptimeMillis();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);

        float pu = (t % 1500L) / 1500f;
        p.setColor(Ui.AC);
        p.setStrokeWidth(Ui.dp(3));
        p.setAlpha((int) (150 * (1f - pu)));
        float in = m - pu * m;
        r.set(in, in, w - in, w - in);
        c.drawArc(r, 0, 360, false, p);

        p.setStrokeWidth(Ui.dp(4));
        if (fin) {
            p.setColor(Ui.AC);
            for (int i = 0; i < 3; i++) {
                float q = m + i * Ui.dp(18);
                r.set(q, q, w - q, w - q);
                c.drawArc(r, 0, 360, false, p);
            }
        } else {
            float a1 = (t * 0.35f * speed) % 360f;
            float a2 = 360f - ((t * 0.22f * speed) % 360f);
            float a3 = (t * 0.6f * speed) % 360f;
            p.setColor(Ui.AC);
            r.set(m, m, w - m, w - m);
            c.drawArc(r, a1, 110, false, p);
            c.drawArc(r, a1 + 180f, 110, false, p);
            p.setColor(Ui.AC2);
            float q2 = m + Ui.dp(18);
            r.set(q2, q2, w - q2, w - q2);
            c.drawArc(r, a2, 200, false, p);
            p.setColor(Color.WHITE);
            float q3 = m + Ui.dp(36);
            r.set(q3, q3, w - q3, w - q3);
            c.drawArc(r, a3, 70, false, p);
        }
        postInvalidateOnAnimation();
    }
}
