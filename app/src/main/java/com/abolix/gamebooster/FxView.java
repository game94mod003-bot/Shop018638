package com.abolix.gamebooster;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import java.util.Random;

/** Animated background: gradient + drifting light particles. */
final class FxView extends View {
    static final int N = 34;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final float[] x = new float[N], y = new float[N], v = new float[N], s = new float[N];
    final Random rnd = new Random();
    Shader sh;
    boolean ready = false, running = true;
    long last = 0;

    FxView(Context c) {
        super(c);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        sh = new LinearGradient(0, 0, 0, h, new int[]{0xFF0B1A38, 0xFF070C1A, 0xFF04060C}, null, Shader.TileMode.CLAMP);
        for (int i = 0; i < N; i++) {
            x[i] = rnd.nextFloat() * w;
            y[i] = rnd.nextFloat() * h;
            v[i] = 0.015f + rnd.nextFloat() * 0.05f;
            s[i] = Ui.dp(1) + rnd.nextFloat() * Ui.dp(2.5f);
        }
        ready = true;
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        p.setShader(sh);
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        if (!ready) return;
        long now = SystemClock.uptimeMillis();
        float dt = last == 0 ? 16f : Math.min(40f, (float) (now - last));
        last = now;
        for (int i = 0; i < N; i++) {
            y[i] -= v[i] * dt;
            if (y[i] < -10) {
                y[i] = h + 10;
                x[i] = rnd.nextFloat() * w;
            }
            p.setColor(i % 3 == 0 ? Ui.AC : (i % 3 == 1 ? Ui.AC2 : 0xFFFFFFFF));
            p.setAlpha(40 + (int) (v[i] * 2000));
            c.drawCircle(x[i], y[i], s[i], p);
        }
        if (running) postInvalidateOnAnimation();
    }

    void setRunning(boolean r) {
        if (r && !running) {
            running = true;
            last = 0;
            postInvalidateOnAnimation();
        } else if (!r) {
            running = false;
        }
    }
}
