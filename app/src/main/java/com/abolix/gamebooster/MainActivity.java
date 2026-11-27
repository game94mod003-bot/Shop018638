package com.abolix.gamebooster;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Choreographer;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MainActivity extends Activity {

    static final int BG = 0xFF070B16, CARD = 0xFF111830, BOX = 0xFF0C1226, AC = 0xFF00E5A0,
            AC2 = 0xFF4D7CFF, TX = 0xFFE8ECF7, MUT = 0xFF8A94B2, BAD = 0xFFFF5D6C, CHIP = 0xFF222C47;
    static final long MB = 1048576L;

    final String[][] CATS = {
            {"fps", "افزایش FPS"}, {"ping", "پینگ و اینترنت"}, {"ram", "خالی‌کردن رم"},
            {"cpu", "سبک‌کردن CPU"}, {"bat", "باتری و شبکه"}, {"game", "تنظیمات بازی"}};

    final Handler h = new Handler(Looper.getMainLooper());
    Typeface tf;
    SharedPreferences prefs;
    JSONArray tips = new JSONArray();
    String cat = "fps";

    LinearLayout listBox, tabsBox;
    TextView tvFps, tvFpsSub, tvPing, tvPingSub, tvRam, tvRamSub, tvProg, tvMode, tvGame;
    ProgressBar pb;
    Button btnFps, btnExit;

    boolean fpsRun = false, boosting = false, boostMode = false;
    int curFps = 0, frames = 0, sumF = 0, cntF = 0, minF = 999;
    long winStart = 0;
    float hz = 60f;

    // ---------------------------------------------------------------- lifecycle
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("gba", MODE_PRIVATE);
        try {
            tf = Typeface.createFromAsset(getAssets(), "Vazirmatn.ttf");
        } catch (Exception e) {
            tf = null;
        }
        loadTips();
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildUi();
        refreshRam();
        h.postDelayed(ramTick, 3000);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        fpsRun = false;
        h.removeCallbacksAndMessages(null);
    }

    final Runnable ramTick = new Runnable() {
        @Override
        public void run() {
            refreshRam();
            h.postDelayed(this, 3000);
        }
    };

    void loadTips() {
        try {
            InputStream is = getAssets().open("tips.json");
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
            is.close();
            tips = new JSONArray(bo.toString("UTF-8"));
        } catch (Exception e) {
            tips = new JSONArray();
        }
    }

    // ---------------------------------------------------------------- ui helpers
    int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    TextView tv(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (tf != null) t.setTypeface(tf, bold ? Typeface.BOLD : Typeface.NORMAL);
        else if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    GradientDrawable rect(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    Button btn(String s, int bg, int fg) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextColor(fg);
        b.setAllCaps(false);
        b.setTextSize(13);
        b.setBackground(rect(bg, 12));
        if (tf != null) b.setTypeface(tf, Typeface.BOLD);
        b.setPadding(dp(10), dp(8), dp(10), dp(8));
        return b;
    }

    LinearLayout.LayoutParams lpw() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.setMargins(dp(3), dp(3), dp(3), dp(3));
        return p;
    }

    LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(rect(CARD, 18));
        l.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = dp(12);
        l.setLayoutParams(p);
        return l;
    }

    LinearLayout row(View... vs) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        for (View v : vs) r.addView(v, lpw());
        return r;
    }

    LinearLayout box(TextView big, String label, TextView sub) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setBackground(rect(BOX, 14));
        l.setPadding(dp(4), dp(12), dp(4), dp(12));
        big.setGravity(Gravity.CENTER);
        sub.setGravity(Gravity.CENTER);
        l.addView(big);
        l.addView(tv(label, 12, TX, false));
        l.addView(sub);
        return l;
    }

    // ---------------------------------------------------------------- main ui
    void buildUi() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        sv.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(34), dp(14), dp(24));
        sv.addView(root);

        root.addView(tv("⚡ GAME BOOSTER ABOLIX", 19, AC, true));
        TextView sub = tv("گیم بوستر ابولیکس · +۱۰۰ روش افزایش FPS و کاهش پینگ", 12, MUT, false);
        sub.setPadding(0, dp(2), 0, dp(12));
        root.addView(sub);

        // BOOST button
        Button boost = new Button(this);
        boost.setText("BOOST");
        boost.setTextSize(22);
        boost.setTextColor(0xFF04121A);
        boost.setTypeface(null, Typeface.BOLD);
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{AC, AC2});
        gd.setCornerRadius(dp(16));
        boost.setBackground(gd);
        boost.setOnClickListener(v -> startBoost());
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64));
        bp.bottomMargin = dp(12);
        root.addView(boost, bp);

        // game + mode
        LinearLayout gc = card();
        tvGame = tv("", 13, TX, false);
        updateGameLabel();
        Button pick = btn("انتخاب بازی", CHIP, TX);
        pick.setOnClickListener(v -> pickGame());
        tvMode = tv("حالت عادی", 13, MUT, true);
        btnExit = btn("خروج از بوست", BAD, Color.WHITE);
        btnExit.setVisibility(View.GONE);
        btnExit.setOnClickListener(v -> exitBoost());
        gc.addView(tvGame);
        gc.addView(row(pick, btnExit));
        gc.addView(tvMode);
        root.addView(gc);

        // stats
        LinearLayout sc = card();
        tvFps = tv("--", 26, AC, true);
        tvFpsSub = tv("میانگین -- · کمینه --", 10, MUT, false);
        tvPing = tv("--", 26, AC2, true);
        tvPingSub = tv("جیتر --", 10, MUT, false);
        tvRam = tv("--", 26, 0xFFFFB84D, true);
        tvRamSub = tv("MB آزاد", 10, MUT, false);
        sc.addView(row(box(tvFps, "FPS", tvFpsSub), box(tvPing, "PING ms", tvPingSub), box(tvRam, "RAM MB", tvRamSub)));
        btnFps = btn("تست FPS", CHIP, TX);
        btnFps.setOnClickListener(v -> {
            if (fpsRun) stopFps();
            else startFps();
        });
        Button bp2 = btn("تست پینگ", CHIP, TX);
        bp2.setOnClickListener(v -> runPingOnce());
        Button br = btn("پاک‌سازی رم", CHIP, TX);
        br.setOnClickListener(v -> clearRamOnly());
        sc.addView(row(btnFps, bp2, br));
        root.addView(sc);

        // quick settings
        LinearLayout qc = card();
        TextView qt = tv("میان‌بر تنظیمات سیستم", 14, TX, true);
        qt.setPadding(dp(4), 0, 0, dp(6));
        qc.addView(qt);
        qc.addView(row(qb("WiFi", Settings.ACTION_WIFI_SETTINGS), qb("شبکه و DNS خصوصی", Settings.ACTION_WIRELESS_SETTINGS)));
        qc.addView(row(qb("گزینه‌های توسعه‌دهنده", Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS), qb("صرفه‌جویی باتری", Settings.ACTION_BATTERY_SAVER_SETTINGS)));
        qc.addView(row(qb("مزاحم نشوید", Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS), qb("حالت پرواز", Settings.ACTION_AIRPLANE_MODE_SETTINGS)));
        root.addView(qc);

        // progress
        LinearLayout pc = card();
        tvProg = tv("پیشرفت چک‌لیست: 0%", 13, TX, true);
        pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        pb.setProgressTintList(ColorStateList.valueOf(AC));
        pc.addView(tvProg);
        pc.addView(pb);
        root.addView(pc);

        // tabs + list
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        tabsBox = new LinearLayout(this);
        tabsBox.setOrientation(LinearLayout.HORIZONTAL);
        hs.addView(tabsBox);
        root.addView(hs);
        listBox = card();
        root.addView(listBox);
        renderTabs();
        renderList();

        Button reset = btn("ریست چک‌لیست", CHIP, TX);
        reset.setOnClickListener(v -> {
            SharedPreferences.Editor e = prefs.edit();
            for (String k : new ArrayList<>(prefs.getAll().keySet())) {
                if (k.startsWith("d")) e.remove(k);
            }
            e.apply();
            renderList();
        });
        root.addView(reset);

        TextView note = tv("توجه: اندروید به برنامه‌ها اجازه‌ی دست‌بردن در CPU و تنظیمات سیستم را نمی‌دهد. "
                + "BOOST برنامه‌های پس‌زمینه را می‌بندد، RAM و پینگ و FPS را واقعی اندازه می‌گیرد، "
                + "صفحه را روشن نگه می‌دارد و بالاترین نرخ نوسازی را درخواست می‌کند. "
                + "FPS نمایش‌داده‌شده نرخ رندر همین دستگاه است، نه FPS بازی دیگر.", 11, MUT, false);
        note.setPadding(dp(4), dp(12), dp(4), 0);
        root.addView(note);

        setContentView(sv);
    }

    Button qb(String label, final String action) {
        Button b = btn(label, CHIP, TX);
        b.setOnClickListener(v -> {
            try {
                startActivity(new Intent(action));
            } catch (Exception e) {
                Toast.makeText(this, "این گوشی این صفحه را ندارد", Toast.LENGTH_SHORT).show();
            }
        });
        return b;
    }

    void renderTabs() {
        tabsBox.removeAllViews();
        for (final String[] c : CATS) {
            boolean on = c[0].equals(cat);
            Button b = btn(c[1], on ? AC : CHIP, on ? 0xFF04121A : MUT);
            b.setOnClickListener(v -> {
                cat = c[0];
                renderTabs();
                renderList();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMargins(dp(3), 0, dp(3), dp(8));
            tabsBox.addView(b, p);
        }
    }

    void styleCb(CheckBox cb, boolean on) {
        cb.setTextColor(on ? MUT : TX);
        if (on) cb.setPaintFlags(cb.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        else cb.setPaintFlags(cb.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
    }

    void renderList() {
        listBox.removeAllViews();
        for (int i = 0; i < tips.length(); i++) {
            try {
                JSONArray t = tips.getJSONArray(i);
                if (!t.getString(0).equals(cat)) continue;
                final int idx = i;
                final CheckBox cb = new CheckBox(this);
                cb.setText(t.getString(1));
                cb.setTextSize(14);
                cb.setLineSpacing(0, 1.3f);
                cb.setPadding(dp(6), dp(8), dp(6), dp(8));
                cb.setButtonTintList(ColorStateList.valueOf(AC));
                if (tf != null) cb.setTypeface(tf);
                boolean on = prefs.getBoolean("d" + idx, false);
                cb.setChecked(on);
                styleCb(cb, on);
                cb.setOnCheckedChangeListener((v, checked) -> {
                    prefs.edit().putBoolean("d" + idx, checked).apply();
                    styleCb(cb, checked);
                    updateProg();
                });
                listBox.addView(cb);
            } catch (Exception e) {
                // skip bad entry
            }
        }
        updateProg();
    }

    void updateProg() {
        int n = 0;
        for (String k : prefs.getAll().keySet()) {
            if (k.startsWith("d") && prefs.getBoolean(k, false)) n++;
        }
        int total = Math.max(1, tips.length());
        int p = n * 100 / total;
        tvProg.setText("پیشرفت چک‌لیست: " + p + "% (" + n + "/" + tips.length() + ")");
        pb.setProgress(p);
    }

    // ---------------------------------------------------------------- game picker
    void updateGameLabel() {
        String pkg = prefs.getString("game", null);
        String name = "—";
        if (pkg != null) {
            try {
                PackageManager pm = getPackageManager();
                name = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
            } catch (Exception e) {
                name = pkg;
            }
        }
        tvGame.setText("بازی انتخاب‌شده: " + name);
    }

    void pickGame() {
        PackageManager pm = getPackageManager();
        Intent q = new Intent(Intent.ACTION_MAIN);
        q.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> ris = pm.queryIntentActivities(q, 0);
        final List<String[]> items = new ArrayList<>();
        for (ResolveInfo ri : ris) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            items.add(new String[]{ri.loadLabel(pm).toString(), pkg});
        }
        Collections.sort(items, (x, y) -> x[0].compareToIgnoreCase(y[0]));
        String[] names = new String[items.size()];
        for (int i = 0; i < names.length; i++) names[i] = items.get(i)[0];
        new AlertDialog.Builder(this)
                .setTitle("انتخاب بازی")
                .setItems(names, (di, which) -> {
                    prefs.edit().putString("game", items.get(which)[1]).apply();
                    updateGameLabel();
                })
                .show();
    }

    // ---------------------------------------------------------------- FPS
    final Choreographer.FrameCallback fcb = new Choreographer.FrameCallback() {
        @Override
        public void doFrame(long ns) {
            if (!fpsRun) return;
            if (winStart == 0) {
                winStart = ns;
                frames = 0;
            }
            frames++;
            long dt = ns - winStart;
            if (dt >= 500000000L) {
                int f = (int) Math.round(frames * 1e9 / dt);
                curFps = f;
                tvFps.setText(String.valueOf(f));
                sumF += f;
                cntF++;
                if (f < minF) minF = f;
                tvFpsSub.setText("میانگین " + (sumF / cntF) + " · کمینه " + minF);
                frames = 0;
                winStart = ns;
            }
            Choreographer.getInstance().postFrameCallback(this);
        }
    };

    void startFps() {
        if (fpsRun) return;
        fpsRun = true;
        winStart = 0;
        frames = 0;
        sumF = 0;
        cntF = 0;
        minF = 999;
        btnFps.setText("توقف FPS");
        Choreographer.getInstance().postFrameCallback(fcb);
    }

    void stopFps() {
        fpsRun = false;
        btnFps.setText("تست FPS");
    }

    // ---------------------------------------------------------------- ping
    int tcpPing(String host, int port) {
        Socket s = new Socket();
        long t = System.nanoTime();
        try {
            s.connect(new InetSocketAddress(host, port), 2000);
            return (int) ((System.nanoTime() - t) / 1000000L);
        } catch (Exception e) {
            return -1;
        } finally {
            try {
                s.close();
            } catch (Exception e) {
                // ignore
            }
        }
    }

    int pingOne() {
        int v = tcpPing("1.1.1.1", 443);
        if (v < 0) v = tcpPing("8.8.8.8", 443);
        return v;
    }

    void sl(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            // ignore
        }
    }

    int[] pingTest(int n) {
        pingOne(); // warm-up
        int sum = 0, cnt = 0, mn = Integer.MAX_VALUE, mx = 0;
        for (int i = 0; i < n; i++) {
            int v = pingOne();
            if (v >= 0) {
                sum += v;
                cnt++;
                mn = Math.min(mn, v);
                mx = Math.max(mx, v);
            }
            sl(80);
        }
        if (cnt == 0) return null;
        return new int[]{sum / cnt, mn, mx - mn};
    }

    void showPing(int[] r) {
        if (r == null) {
            tvPing.setText("×");
            tvPingSub.setText("اینترنت در دسترس نیست");
        } else {
            tvPing.setText(String.valueOf(r[0]));
            tvPingSub.setText("کمینه " + r[1] + " · جیتر " + r[2]);
        }
    }

    void runPingOnce() {
        tvPing.setText("...");
        new Thread(() -> {
            final int[] r = pingTest(5);
            runOnUiThread(() -> showPing(r));
        }).start();
    }

    // ---------------------------------------------------------------- RAM
    long[] ram() {
        ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        return new long[]{mi.availMem, mi.totalMem};
    }

    void refreshRam() {
        long[] r = ram();
        tvRam.setText(String.valueOf(r[0] / MB));
        tvRamSub.setText("آزاد از " + (r[1] / MB));
    }

    int killBg() {
        ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        PackageManager pm = getPackageManager();
        String game = prefs.getString("game", "");
        int n = 0;
        for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
            if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
            if (ai.packageName.equals(getPackageName()) || ai.packageName.equals(game)) continue;
            try {
                am.killBackgroundProcesses(ai.packageName);
                n++;
            } catch (Exception e) {
                // ignore
            }
        }
        return n;
    }

    void clearRamOnly() {
        Toast.makeText(this, "در حال پاک‌سازی...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            long before = ram()[0];
            int k = killBg();
            sl(900);
            long after = ram()[0];
            long diff = (after - before) / MB;
            final String msg = "درخواست بستن " + k + " برنامه · RAM آزاد: " + (after / MB) + " MB ("
                    + (diff >= 0 ? "+" : "") + diff + ")";
            runOnUiThread(() -> {
                refreshRam();
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    // ---------------------------------------------------------------- boost
    void applyHighRefresh() {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        try {
            Display dsp = getWindowManager().getDefaultDisplay();
            float best = dsp.getRefreshRate();
            for (Display.Mode m : dsp.getSupportedModes()) {
                if (m.getRefreshRate() > best) best = m.getRefreshRate();
            }
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.preferredRefreshRate = best;
            getWindow().setAttributes(lp);
            hz = best;
        } catch (Exception e) {
            // ignore
        }
    }

    void updateMode() {
        tvMode.setText(boostMode ? "🚀 بوستینگ مود فعال" : "حالت عادی");
        tvMode.setTextColor(boostMode ? AC : MUT);
        btnExit.setVisibility(boostMode ? View.VISIBLE : View.GONE);
    }

    void exitBoost() {
        boostMode = false;
        stopFps();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.preferredRefreshRate = 0f;
        getWindow().setAttributes(lp);
        updateMode();
    }

    class Reactor extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF r = new RectF();
        boolean fin = false;

        Reactor(Context c) {
            super(c);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth();
            long t = SystemClock.uptimeMillis();
            p.setStrokeWidth(dp(4));
            if (fin) {
                p.setColor(AC);
                for (int i = 0; i < 3; i++) {
                    float in = dp(4) + i * dp(18);
                    r.set(in, in, w - in, w - in);
                    c.drawArc(r, 0, 360, false, p);
                }
                return;
            }
            float a1 = (t * 0.35f) % 360f;
            float a2 = 360f - ((t * 0.22f) % 360f);
            float a3 = (t * 0.6f) % 360f;
            p.setColor(AC);
            r.set(dp(4), dp(4), w - dp(4), w - dp(4));
            c.drawArc(r, a1, 110, false, p);
            c.drawArc(r, a1 + 180f, 110, false, p);
            p.setColor(AC2);
            r.set(dp(22), dp(22), w - dp(22), w - dp(22));
            c.drawArc(r, a2, 200, false, p);
            p.setColor(Color.WHITE);
            r.set(dp(40), dp(40), w - dp(40), w - dp(40));
            c.drawArc(r, a3, 70, false, p);
            postInvalidateOnAnimation();
        }
    }

    void rowRun(final TextView r) {
        runOnUiThread(() -> r.setTextColor(TX));
    }

    void rowDone(final TextView r, final String name, final String res, final TextView pct, final int p) {
        runOnUiThread(() -> {
            r.setText("✓ " + name + "  " + res);
            r.setTextColor(AC);
            pct.setText(p + "%");
        });
    }

    void startBoost() {
        if (boosting) return;
        boosting = true;

        final Dialog d = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        d.setCancelable(false);

        final LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setPadding(dp(24), dp(24), dp(24), dp(24));
        l.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF0F2A4A, 0xFF050810}));
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        FrameLayout fr = new FrameLayout(this);
        final Reactor rc = new Reactor(this);
        fr.addView(rc, new FrameLayout.LayoutParams(dp(200), dp(200)));
        final TextView pct = tv("0%", 32, TX, true);
        pct.setGravity(Gravity.CENTER);
        fr.addView(pct, new FrameLayout.LayoutParams(dp(200), dp(200)));
        l.addView(fr, new LinearLayout.LayoutParams(dp(200), dp(200)));

        final String[] names = {"بستن برنامه‌های پس‌زمینه", "اندازه‌گیری RAM آزاد",
                "نرخ نوسازی بالا + صفحه روشن", "اندازه‌گیری پینگ", "اندازه‌گیری FPS"};
        final TextView[] rows = new TextView[names.length];
        final LinearLayout sb = new LinearLayout(this);
        sb.setOrientation(LinearLayout.VERTICAL);
        sb.setPadding(0, dp(24), 0, 0);
        for (int i = 0; i < names.length; i++) {
            rows[i] = tv(names[i] + "  ···", 14, 0xFF4A5578, false);
            rows[i].setPadding(0, dp(6), 0, dp(6));
            sb.addView(rows[i]);
        }
        l.addView(sb);

        final TextView ft = tv("BOOST MODE", 28, AC, true);
        ft.setGravity(Gravity.CENTER);
        ft.setVisibility(View.GONE);
        final TextView fm = tv("شما در بوستینگ مود هستید 🚀", 19, TX, true);
        fm.setGravity(Gravity.CENTER);
        fm.setPadding(0, dp(8), 0, dp(16));
        fm.setVisibility(View.GONE);
        final String gamePkg = prefs.getString("game", null);
        final Button fb = btn(gamePkg != null ? "ورود به بازی" : "بستن", AC, 0xFF04121A);
        fb.setVisibility(View.GONE);
        fb.setOnClickListener(v -> {
            d.dismiss();
            if (gamePkg != null) {
                Intent li = getPackageManager().getLaunchIntentForPackage(gamePkg);
                if (li != null) startActivity(li);
            }
        });
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(dp(200), ViewGroup.LayoutParams.WRAP_CONTENT);
        fp.topMargin = dp(8);
        l.addView(ft);
        l.addView(fm);
        l.addView(fb, fp);

        d.setContentView(l, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        d.show();

        new Thread(() -> {
            try {
                long before = ram()[0];
                rowRun(rows[0]);
                sl(500);
                int k = killBg();
                sl(800);
                rowDone(rows[0], names[0], k + " برنامه", pct, 20);

                rowRun(rows[1]);
                sl(400);
                long after = ram()[0];
                long diff = (after - before) / MB;
                rowDone(rows[1], names[1], (after / MB) + " MB (" + (diff >= 0 ? "+" : "") + diff + ")", pct, 40);

                rowRun(rows[2]);
                runOnUiThread(this::applyHighRefresh);
                sl(600);
                rowDone(rows[2], names[2], Math.round(hz) + " Hz", pct, 60);

                rowRun(rows[3]);
                final int[] pr = pingTest(4);
                runOnUiThread(() -> showPing(pr));
                rowDone(rows[3], names[3], pr == null ? "قطع" : pr[0] + " ms", pct, 80);

                rowRun(rows[4]);
                runOnUiThread(this::startFps);
                sl(1600);
                rowDone(rows[4], names[4], curFps + " FPS", pct, 100);
                sl(500);
            } catch (Exception e) {
                // continue to finish screen
            }
            runOnUiThread(() -> {
                rc.fin = true;
                rc.invalidate();
                pct.setText("✓");
                sb.setVisibility(View.GONE);
                ft.setVisibility(View.VISIBLE);
                fm.setVisibility(View.VISIBLE);
                fb.setVisibility(View.VISIBLE);
                ft.setScaleX(0.6f);
                ft.setScaleY(0.6f);
                ft.animate().scaleX(1f).scaleY(1f).setDuration(500).start();
                boostMode = true;
                boosting = false;
                updateMode();
                refreshRam();
            });
        }).start();
    }
}
