package com.abolix.gamebooster;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Choreographer;
import android.view.Display;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    static final int AC = Ui.AC, AC2 = Ui.AC2, PINK = Ui.PINK, TX = Ui.TX, MUT = Ui.MUT, BAD = Ui.BAD,
            WARN = Ui.WARN, CHIP = Ui.CHIP, DARK = Ui.DARK;
    static final long MB = Booster.MB;

    final String[][] CATS = {
            {"fps", "افزایش FPS"}, {"ping", "پینگ و اینترنت"}, {"ram", "رم"},
            {"cpu", "CPU"}, {"bat", "باتری"}, {"game", "تنظیمات بازی"}};

    final Handler h = new Handler(Looper.getMainLooper());
    SharedPreferences prefs;
    JSONArray tips = new JSONArray();

    FrameLayout content;
    FxView fx;
    View menuV, boostV, dnsV;
    LinearLayout menuList;
    int cur = 0;
    boolean resumed = false;

    // boost screen
    TextView tvFps, tvFpsSub, tvPing, tvPingSub, tvRam, tvRamSub, tvTemp, tvTempSub, tvMode, tvGame, tvPower;
    Button btnFps, btnExit;
    LinearLayout guideCard, guideList, guideTabs;
    String gcat = "fps";
    boolean fpsRun = false, boosting = false, boostMode = false;
    int curFps = 0, frames = 0, sumF = 0, cntF = 0, minF = 999;
    long winStart = 0;
    float hz = 60f;

    // dns screen
    TextView tvDnsInfo, tvDnsProg;
    ProgressBar dnsBar;
    Button btnScan;
    LinearLayout dnsOut;
    boolean scanning = false;

    // ------------------------------------------------------------ lifecycle
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.init(this);
        prefs = getSharedPreferences("gba", MODE_PRIVATE);
        loadTips();
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);

        FrameLayout host = new FrameLayout(this);
        host.setBackgroundColor(Ui.BG);
        host.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        fx = new FxView(this);
        host.addView(fx, new FrameLayout.LayoutParams(-1, -1));
        content = new FrameLayout(this);
        host.addView(content, new FrameLayout.LayoutParams(-1, -1));
        setContentView(host);

        buildMenu();
        buildBoost();
        buildDns();
        show(0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        fx.setRunning(true);
        updatePowerStatus();
        h.removeCallbacks(tick);
        h.post(tick);
        h.removeCallbacks(pingTick);
        h.postDelayed(pingTick, 3000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        if (fpsRun) stopFps();
        fx.setRunning(false);
        h.removeCallbacks(tick);
        h.removeCallbacks(pingTick);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        fpsRun = false;
        h.removeCallbacksAndMessages(null);
    }

    @Override
    public void onBackPressed() {
        if (cur != 0) show(0);
        else super.onBackPressed();
    }

    final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refreshStats();
            h.postDelayed(this, 1000);
        }
    };

    final Runnable pingTick = new Runnable() {
        @Override
        public void run() {
            if (boostMode && cur == 1) {
                new Thread(() -> {
                    final int v = Booster.pingOne();
                    runOnUiThread(() -> {
                        if (v >= 0) tvPing.setText(String.valueOf(v));
                    });
                }).start();
            }
            h.postDelayed(this, 7000);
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

    // ------------------------------------------------------------ helpers
    int dp(float v) {
        return Ui.dp(v);
    }

    TextView tv(String s, int size, int color, boolean bold) {
        return Ui.tv(this, s, size, color, bold);
    }

    Button btn(String s, int bg, int fg) {
        return Ui.btn(this, s, bg, fg);
    }

    LinearLayout card() {
        return Ui.card(this);
    }

    LinearLayout row(View... vs) {
        return Ui.row(this, vs);
    }

    LinearLayout vbox() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout box(TextView big, String label, TextView sub) {
        LinearLayout l = vbox();
        l.setGravity(Gravity.CENTER);
        l.setBackground(Ui.rect(Ui.BOX, 16));
        l.setPadding(dp(4), dp(12), dp(4), dp(12));
        big.setGravity(Gravity.CENTER);
        sub.setGravity(Gravity.CENTER);
        l.addView(big);
        l.addView(tv(label, 12, TX, false));
        l.addView(sub);
        return l;
    }

    LinearLayout topBar(String title) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        Button back = btn("⌂ منو", CHIP, TX);
        back.setOnClickListener(v -> show(0));
        TextView t = tv(title, 18, TX, true);
        t.setPadding(dp(12), 0, dp(12), 0);
        bar.addView(back);
        bar.addView(t);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(10);
        bar.setLayoutParams(p);
        return bar;
    }

    void pulse(View v) {
        ObjectAnimator a = ObjectAnimator.ofFloat(v, "alpha", 1f, 0.5f);
        a.setDuration(900);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.setRepeatMode(ValueAnimator.REVERSE);
        a.start();
    }

    void sl(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            // ignore
        }
    }

    void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    void copy(String s) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("abolix", s));
            toast("کپی شد: " + s);
        } catch (Exception e) {
            toast("کپی نشد");
        }
    }

    void openSettings(String action) {
        try {
            startActivity(new Intent(action));
        } catch (Exception e) {
            toast("این گوشی این صفحه را ندارد");
        }
    }

    static String actionFor(String t) {
        if (t.contains("Developer") || t.contains("توسعه")) return Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS;
        if (t.contains("مزاحم نشوید") || t.contains("DND")) return Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS;
        if (t.contains("صرفه‌جویی باتری")) return Settings.ACTION_BATTERY_SAVER_SETTINGS;
        if (t.contains("حالت پرواز")) return Settings.ACTION_AIRPLANE_MODE_SETTINGS;
        if (t.contains("بلوتوث")) return Settings.ACTION_BLUETOOTH_SETTINGS;
        if (t.contains("NFC")) return Settings.ACTION_NFC_SETTINGS;
        if (t.contains("GPS") || t.contains("Location")) return Settings.ACTION_LOCATION_SOURCE_SETTINGS;
        if (t.contains("DNS") || t.contains("VPN") || t.contains("WiFi") || t.contains("APN")
                || t.contains("پروکسی") || t.contains("شبکه")) return Settings.ACTION_WIRELESS_SETTINGS;
        if (t.contains("Auto-start") || t.contains("حذف یا غیرفعال") || t.contains("RAM Plus"))
            return Settings.ACTION_APPLICATION_SETTINGS;
        if (t.contains("کش") || t.contains("فایل") || t.contains("حافظه")) return Settings.ACTION_INTERNAL_STORAGE_SETTINGS;
        if (t.contains("نرخ نوسازی") || t.contains("نور صفحه") || t.contains("Always-On"))
            return Settings.ACTION_DISPLAY_SETTINGS;
        return null;
    }

    // ------------------------------------------------------------ navigation
    void show(int which) {
        final View next = which == 0 ? menuV : (which == 1 ? boostV : dnsV);
        View old = content.getChildCount() > 0 ? content.getChildAt(0) : null;
        cur = which;
        if (old != null && old != next) {
            old.animate().alpha(0f).setDuration(150).withEndAction(() -> {
                content.removeAllViews();
                attach(next);
            }).start();
        } else {
            content.removeAllViews();
            attach(next);
        }
    }

    void attach(View v) {
        v.setAlpha(0f);
        v.setTranslationY(dp(20));
        content.addView(v, new FrameLayout.LayoutParams(-1, -1));
        v.animate().alpha(1f).translationY(0f).setStartDelay(0).setDuration(300).start();
        if (v == menuV) {
            for (int i = 0; i < menuList.getChildCount(); i++) Ui.fadeIn(menuList.getChildAt(i), 80 + i * 110L);
        }
    }

    // ------------------------------------------------------------ menu
    LinearLayout menuItem(String icon, String title, String sub, int c1, int c2, int fg, final Runnable go) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setBackground(Ui.grad(c1, c2, 24));
        l.setPadding(dp(18), dp(22), dp(18), dp(22));
        TextView ic = tv(icon, 38, fg, true);
        ic.setPadding(0, 0, dp(14), 0);
        LinearLayout col = vbox();
        col.addView(tv(title, 21, fg, true));
        col.addView(tv(sub, 12, fg, false));
        l.addView(ic);
        l.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        l.setOnClickListener(v -> go.run());
        Ui.press(l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(16);
        l.setLayoutParams(p);
        return l;
    }

    void buildMenu() {
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        menuList = vbox();
        menuList.setPadding(dp(20), dp(52), dp(20), dp(28));
        sv.addView(menuList);

        TextView t1 = tv("⚡", 46, AC, true);
        t1.setGravity(Gravity.CENTER);
        TextView t2 = tv("GAME BOOSTER", 24, TX, true);
        t2.setGravity(Gravity.CENTER);
        t2.setLetterSpacing(0.14f);
        TextView t3 = tv("ABOLIX", 38, AC, true);
        t3.setGravity(Gravity.CENTER);
        t3.setLetterSpacing(0.2f);
        t3.getPaint().setShader(new LinearGradient(0, 0, dp(320), 0, AC, AC2, Shader.TileMode.CLAMP));
        TextView t4 = tv("گیم بوستر ابولیکس", 13, MUT, false);
        t4.setGravity(Gravity.CENTER);
        menuList.addView(t1);
        menuList.addView(t2);
        menuList.addView(t3);
        menuList.addView(t4);

        menuList.addView(menuItem("🚀", "۱ · بوستینگ", "آزادسازی RAM، نرخ نوسازی، دما، پینگ و FPS", AC, AC2, DARK, () -> show(1)));
        menuList.addView(menuItem("📡", "۲ · اسکنر DNS", "اسکن DNS ایرانی و خارجی و بهترین ترکیب‌ها", AC2, PINK, 0xFFFFFFFF, () -> show(2)));

        long[] r = Booster.ram(this);
        String info = "RAM " + (r[1] / MB) + " MB · " + Runtime.getRuntime().availableProcessors() + " هسته · "
                + Math.round(getWindowManager().getDefaultDisplay().getRefreshRate()) + " Hz";
        TextView t5 = tv(info, 12, MUT, false);
        t5.setGravity(Gravity.CENTER);
        t5.setPadding(0, dp(26), 0, 0);
        menuList.addView(t5);
        menuV = sv;
    }

    // ------------------------------------------------------------ boost screen
    void buildBoost() {
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout root = vbox();
        root.setPadding(dp(14), dp(30), dp(14), dp(28));
        sv.addView(root);
        root.addView(topBar("🚀 بوستینگ"));

        FrameLayout fr = new FrameLayout(this);
        Reactor rc = new Reactor(this);
        rc.speed = 0.6f;
        fr.addView(rc, new FrameLayout.LayoutParams(dp(230), dp(230)));
        TextView bt = tv("BOOST", 30, TX, true);
        bt.setGravity(Gravity.CENTER);
        bt.setLetterSpacing(0.15f);
        fr.addView(bt, new FrameLayout.LayoutParams(dp(230), dp(230)));
        fr.setOnClickListener(v -> startBoost());
        Ui.press(fr);
        pulse(bt);
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(dp(230), dp(230));
        fp.gravity = Gravity.CENTER_HORIZONTAL;
        fp.topMargin = dp(6);
        root.addView(fr, fp);

        tvMode = tv("آماده‌ی بوست · دکمه را لمس کن", 14, MUT, true);
        tvMode.setGravity(Gravity.CENTER);
        root.addView(tvMode);
        btnExit = btn("خروج از بوستینگ", BAD, 0xFFFFFFFF);
        btnExit.setVisibility(View.GONE);
        btnExit.setOnClickListener(v -> exitBoost());
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(-1, -2);
        ep.topMargin = dp(8);
        ep.bottomMargin = dp(8);
        root.addView(btnExit, ep);

        // live stats
        LinearLayout sc = card();
        LinearLayout.LayoutParams scp = (LinearLayout.LayoutParams) sc.getLayoutParams();
        scp.topMargin = dp(12);
        tvFps = tv("--", 28, AC, true);
        tvFpsSub = tv("میانگین -- · کمینه --", 10, MUT, false);
        tvPing = tv("--", 28, AC2, true);
        tvPingSub = tv("جیتر --", 10, MUT, false);
        tvRam = tv("--", 28, WARN, true);
        tvRamSub = tv("MB آزاد", 10, MUT, false);
        tvTemp = tv("--", 28, AC, true);
        tvTempSub = tv("باتری", 10, MUT, false);
        sc.addView(row(box(tvFps, "FPS", tvFpsSub), box(tvPing, "PING ms", tvPingSub)));
        sc.addView(row(box(tvRam, "RAM MB", tvRamSub), box(tvTemp, "دما °C", tvTempSub)));
        btnFps = btn("تست FPS", CHIP, TX);
        btnFps.setOnClickListener(v -> {
            if (fpsRun) stopFps();
            else startFps();
        });
        Button bp = btn("تست پینگ", CHIP, TX);
        bp.setOnClickListener(v -> runPingOnce());
        Button br = btn("پاک‌سازی رم", CHIP, TX);
        br.setOnClickListener(v -> clearRamOnly());
        sc.addView(row(btnFps, bp, br));
        root.addView(sc);

        // game
        LinearLayout gc = card();
        tvGame = tv("", 13, TX, true);
        updateGameLabel();
        Button pick = btn("انتخاب بازی", CHIP, AC);
        pick.setOnClickListener(v -> pickGame());
        gc.addView(tvGame);
        gc.addView(pick);
        root.addView(gc);

        // power unlock
        LinearLayout pc = card();
        pc.addView(tv("🔓 قدرت بیشتر (اختیاری)", 14, TX, true));
        tvPower = tv("", 12, MUT, false);
        tvPower.setPadding(0, dp(4), 0, dp(6));
        pc.addView(tvPower);
        Button cp = btn("کپی دستور ADB", CHIP, AC);
        cp.setOnClickListener(v -> copy("adb shell pm grant " + getPackageName() + " android.permission.WRITE_SECURE_SETTINGS"));
        pc.addView(cp);
        root.addView(pc);

        // guide (all manual items live inside boosting mode)
        guideCard = card();
        guideCard.setVisibility(View.GONE);
        guideCard.addView(tv("🧭 راهنمای بوستینگ · موارد دستی", 15, TX, true));
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        guideTabs = new LinearLayout(this);
        guideTabs.setOrientation(LinearLayout.HORIZONTAL);
        hs.addView(guideTabs);
        guideCard.addView(hs);
        guideList = vbox();
        guideCard.addView(guideList);
        root.addView(guideCard);
        renderGuideTabs();
        renderGuide();

        TextView note = tv("اندروید به اپ‌ها اجازه‌ی دست‌بردن در CPU و تنظیمات سیستم را نمی‌دهد. BOOST کارهای ممکن را واقعی انجام می‌دهد "
                + "و FPS نمایش‌داده‌شده نرخ رندر همین دستگاه است، نه FPS بازی دیگر.", 11, MUT, false);
        note.setPadding(dp(4), dp(6), dp(4), 0);
        root.addView(note);
        boostV = sv;
    }

    void updatePowerStatus() {
        if (tvPower == null) return;
        boolean ok = Booster.hasSecure(this);
        tvPower.setText(ok ? "✓ فعال است: BOOST انیمیشن‌های سیستم را کم و حالت باتری را خاموش می‌کند."
                : "غیرفعال. یک‌بار دستور ADB را از کامپیوتر (یا Wireless debugging) اجرا کن تا BOOST بتواند انیمیشن‌ها را کم و حالت صرفه‌جویی باتری را خاموش کند.");
        tvPower.setTextColor(ok ? AC : MUT);
    }

    void updateMode() {
        tvMode.setText(boostMode ? "🚀 بوستینگ مود فعال" : "آماده‌ی بوست · دکمه را لمس کن");
        tvMode.setTextColor(boostMode ? AC : MUT);
        btnExit.setVisibility(boostMode ? View.VISIBLE : View.GONE);
        if (boostMode) {
            guideCard.setVisibility(View.VISIBLE);
            Ui.fadeIn(guideCard, 100);
        } else {
            guideCard.setVisibility(View.GONE);
        }
    }

    void renderGuideTabs() {
        guideTabs.removeAllViews();
        for (final String[] c : CATS) {
            boolean on = c[0].equals(gcat);
            Button b = btn(c[1], on ? AC : CHIP, on ? DARK : MUT);
            b.setOnClickListener(v -> {
                gcat = c[0];
                renderGuideTabs();
                renderGuide();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.setMargins(dp(3), dp(6), dp(3), dp(6));
            guideTabs.addView(b, p);
        }
    }

    void renderGuide() {
        guideList.removeAllViews();
        for (int i = 0; i < tips.length(); i++) {
            try {
                JSONArray t = tips.getJSONArray(i);
                if (!t.getString(0).equals(gcat)) continue;
                String text = t.getString(1);
                LinearLayout rw = new LinearLayout(this);
                rw.setOrientation(LinearLayout.HORIZONTAL);
                rw.setGravity(Gravity.CENTER_VERTICAL);
                rw.setPadding(0, dp(8), 0, dp(8));
                TextView tx = tv("• " + text, 14, TX, false);
                tx.setLineSpacing(0, 1.25f);
                rw.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
                final String act = actionFor(text);
                if (act != null) {
                    Button g = btn("باز کردن", CHIP, AC);
                    g.setOnClickListener(v -> openSettings(act));
                    LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-2, -2);
                    gp.setMargins(dp(8), 0, 0, 0);
                    rw.addView(g, gp);
                }
                guideList.addView(rw);
            } catch (Exception e) {
                // skip bad entry
            }
        }
    }

    // ------------------------------------------------------------ game picker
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
        tvGame.setText("🎮 بازی انتخاب‌شده: " + name);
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

    // ------------------------------------------------------------ stats / FPS / ping / RAM
    void refreshStats() {
        long[] r = Booster.ram(this);
        tvRam.setText(String.valueOf(r[0] / MB));
        tvRamSub.setText("آزاد از " + (r[1] / MB));
        float t = Booster.batteryTemp(this);
        tvTemp.setText(t > 0 ? String.format(Locale.US, "%.1f", t) : "--");
        tvTemp.setTextColor(t >= 42 ? BAD : (t >= 38 ? WARN : AC));
        String th = Booster.thermal(this);
        tvTempSub.setText(th.isEmpty() ? "باتری" : th);
    }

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
            final int[] r = Booster.pingTest(5);
            runOnUiThread(() -> showPing(r));
        }).start();
    }

    void clearRamOnly() {
        toast("در حال پاک‌سازی...");
        new Thread(() -> {
            long before = Booster.ram(this)[0];
            int k = Booster.killBg(this, prefs.getString("game", ""));
            sl(600);
            long after = Booster.ram(this)[0];
            long diff = (after - before) / MB;
            final String msg = "درخواست بستن " + k + " برنامه · RAM آزاد: " + (after / MB) + " MB ("
                    + (diff >= 0 ? "+" : "") + diff + ")";
            runOnUiThread(() -> {
                refreshStats();
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    // ------------------------------------------------------------ boost sequence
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

    void exitBoost() {
        boostMode = false;
        stopFps();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.preferredRefreshRate = 0f;
        getWindow().setAttributes(lp);
        Booster.restorePower(this, prefs);
        updateMode();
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
        fr.addView(rc, new FrameLayout.LayoutParams(dp(220), dp(220)));
        final TextView pct = tv("0%", 32, TX, true);
        pct.setGravity(Gravity.CENTER);
        fr.addView(pct, new FrameLayout.LayoutParams(dp(220), dp(220)));
        l.addView(fr, new LinearLayout.LayoutParams(dp(220), dp(220)));

        final String[] names = {"بستن برنامه‌های پس‌زمینه (۳ مرحله)", "اندازه‌گیری RAM آزاد",
                "قدرت سیستم (انیمیشن و باتری)", "نرخ نوسازی بالا + صفحه روشن",
                "بررسی دما و گرمای CPU", "اندازه‌گیری پینگ", "اندازه‌گیری FPS"};
        final TextView[] rows = new TextView[names.length];
        final LinearLayout sb = vbox();
        sb.setPadding(0, dp(22), 0, 0);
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
        final Button fb = btn(gamePkg != null ? "ورود به بازی" : "ادامه", AC, DARK);
        fb.setVisibility(View.GONE);
        fb.setOnClickListener(v -> {
            d.dismiss();
            if (gamePkg != null) {
                Intent li = getPackageManager().getLaunchIntentForPackage(gamePkg);
                if (li != null) startActivity(li);
            }
        });
        l.addView(ft);
        l.addView(fm);
        l.addView(fb, new LinearLayout.LayoutParams(dp(220), -2));

        d.setContentView(l, new ViewGroup.LayoutParams(-1, -1));
        d.show();

        new Thread(() -> {
            try {
                long before = Booster.ram(this)[0];
                String game = prefs.getString("game", "");

                rowRun(rows[0]);
                sl(300);
                int k = Booster.killBg(this, game);
                rowDone(rows[0], names[0], k + " برنامه", pct, 14);

                rowRun(rows[1]);
                sl(300);
                long after = Booster.ram(this)[0];
                long diff = (after - before) / MB;
                rowDone(rows[1], names[1], (after / MB) + " MB (" + (diff >= 0 ? "+" : "") + diff + ")", pct, 28);

                rowRun(rows[2]);
                sl(300);
                boolean pw = Booster.applyPower(this, prefs);
                rowDone(rows[2], names[2], pw ? "فعال" : "نیاز به ADB (اختیاری)", pct, 43);

                rowRun(rows[3]);
                runOnUiThread(this::applyHighRefresh);
                sl(500);
                rowDone(rows[3], names[3], Math.round(hz) + " Hz", pct, 57);

                rowRun(rows[4]);
                sl(300);
                float tt = Booster.batteryTemp(this);
                String th = Booster.thermal(this);
                rowDone(rows[4], names[4], (tt > 0 ? String.format(Locale.US, "%.1f°C", tt) : "--")
                        + (th.isEmpty() ? "" : " · " + th), pct, 71);

                rowRun(rows[5]);
                final int[] pr = Booster.pingTest(4);
                runOnUiThread(() -> showPing(pr));
                rowDone(rows[5], names[5], pr == null ? "قطع" : pr[0] + " ms", pct, 86);

                rowRun(rows[6]);
                runOnUiThread(this::startFps);
                sl(1600);
                rowDone(rows[6], names[6], curFps + " FPS", pct, 100);
                sl(500);
            } catch (Exception e) {
                // continue to finish screen
            }
            runOnUiThread(() -> {
                rc.fin = true;
                pct.setText("✓");
                sb.setVisibility(View.GONE);
                ft.setVisibility(View.VISIBLE);
                fm.setVisibility(View.VISIBLE);
                fb.setVisibility(View.VISIBLE);
                ft.setScaleX(0.5f);
                ft.setScaleY(0.5f);
                ft.animate().scaleX(1f).scaleY(1f).setDuration(500).start();
                l.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                boostMode = true;
                boosting = false;
                updateMode();
                refreshStats();
            });
        }).start();
    }

    // ------------------------------------------------------------ DNS screen
    void buildDns() {
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout root = vbox();
        root.setPadding(dp(14), dp(30), dp(14), dp(28));
        sv.addView(root);
        root.addView(topBar("📡 اسکنر DNS"));

        LinearLayout c1 = card();
        tvDnsInfo = tv("", 13, TX, true);
        dnsBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        dnsBar.setMax(100);
        dnsBar.setProgressTintList(ColorStateList.valueOf(AC));
        tvDnsProg = tv("آماده", 12, MUT, false);
        btnScan = btn("شروع اسکن", AC, DARK);
        btnScan.setBackground(Ui.grad(AC, AC2, 14));
        btnScan.setOnClickListener(v -> startScan());
        Button pir = btn("افزودن لیست ایرانی", CHIP, TX);
        pir.setOnClickListener(v -> importClip(true));
        Button pfo = btn("افزودن لیست خارجی", CHIP, TX);
        pfo.setOnClickListener(v -> importClip(false));
        c1.addView(tvDnsInfo);
        c1.addView(dnsBar);
        c1.addView(tvDnsProg);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = dp(8);
        c1.addView(btnScan, sp);
        c1.addView(row(pir, pfo));
        TextView hint = tv("برای لیست‌های بزرگ (۱۰۰۰ تا هم مشکلی نیست): آی‌پی‌ها را کپی کن و «افزودن لیست» را بزن، یا خطوط "
                + "ir,IP,name را به app/src/main/assets/dns_list.txt اضافه کن.", 11, MUT, false);
        hint.setPadding(dp(4), dp(6), dp(4), 0);
        c1.addView(hint);
        root.addView(c1);

        dnsOut = vbox();
        root.addView(dnsOut);

        LinearLayout hc = card();
        hc.addView(tv("اعمال DNS", 14, TX, true));
        TextView how = tv("WiFi ← نگه‌داشتن روی شبکه ← تغییر شبکه ← تنظیمات IP روی Static ← DNS 1 و DNS 2 را وارد کن.", 12, MUT, false);
        how.setPadding(0, dp(4), 0, dp(6));
        hc.addView(how);
        Button wf = btn("باز کردن تنظیمات WiFi", CHIP, AC);
        wf.setOnClickListener(v -> openSettings(Settings.ACTION_WIFI_SETTINGS));
        hc.addView(wf);
        root.addView(hc);

        dnsV = sv;
        refreshDnsInfo();
    }

    void refreshDnsInfo() {
        List<DnsScanner.Srv> l = DnsScanner.load(this);
        int ir = 0;
        for (DnsScanner.Srv s : l) {
            if (s.ir) ir++;
        }
        tvDnsInfo.setText("سرورها: " + l.size() + " (ایرانی " + ir + " · خارجی " + (l.size() - ir) + ")");
    }

    void importClip(boolean ir) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData cd = cm.getPrimaryClip();
            String text = "";
            if (cd != null && cd.getItemCount() > 0 && cd.getItemAt(0).getText() != null) {
                text = cd.getItemAt(0).getText().toString();
            }
            int n = DnsScanner.importText(this, text, ir);
            toast(n + " سرور جدید اضافه شد");
            refreshDnsInfo();
        } catch (Exception e) {
            toast("خواندن کلیپ‌بورد ممکن نشد");
        }
    }

    void startScan() {
        if (scanning) return;
        scanning = true;
        btnScan.setEnabled(false);
        btnScan.setText("در حال اسکن...");
        dnsOut.removeAllViews();
        dnsBar.setProgress(0);
        final List<DnsScanner.Srv> list = DnsScanner.load(this);
        DnsScanner.scan(list, new DnsScanner.Cb() {
            @Override
            public void onProgress(int done, int total) {
                dnsBar.setProgress(done * 100 / total);
                tvDnsProg.setText(done + " / " + total);
            }

            @Override
            public void onDone(List<DnsScanner.Srv> ok) {
                scanning = false;
                btnScan.setEnabled(true);
                btnScan.setText("اسکن دوباره");
                dnsBar.setProgress(100);
                tvDnsProg.setText(ok.size() + " سرور پاسخ داد از " + list.size());
                renderDns(ok);
            }
        });
    }

    View pairRow(final DnsScanner.Srv a, final DnsScanner.Srv b) {
        LinearLayout rw = new LinearLayout(this);
        rw.setOrientation(LinearLayout.HORIZONTAL);
        rw.setGravity(Gravity.CENTER_VERTICAL);
        rw.setPadding(0, dp(6), 0, dp(6));
        TextView t = tv(a.ip + "  +  " + b.ip + "\n" + a.name + " / " + b.name + " · میانگین " + ((a.ms + b.ms) / 2) + " ms", 12, TX, false);
        rw.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        Button b1 = btn("DNS 1", CHIP, AC);
        b1.setOnClickListener(v -> copy(a.ip));
        Button b2 = btn("DNS 2", CHIP, AC);
        b2.setOnClickListener(v -> copy(b.ip));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMargins(dp(4), 0, 0, 0);
        rw.addView(b1, p);
        rw.addView(b2, p);
        return rw;
    }

    TextView secTitle(String s, int color) {
        TextView t = tv(s, 13, color, true);
        t.setPadding(0, dp(10), 0, dp(2));
        return t;
    }

    void renderDns(List<DnsScanner.Srv> ok) {
        dnsOut.removeAllViews();
        if (ok.isEmpty()) {
            TextView t = tv("هیچ سروری پاسخ نداد. اتصال اینترنت را بررسی کن و دوباره اسکن کن.", 13, WARN, false);
            t.setPadding(dp(4), dp(8), dp(4), dp(8));
            dnsOut.addView(t);
            return;
        }
        List<DnsScanner.Srv> ir = new ArrayList<>(), fo = new ArrayList<>();
        for (DnsScanner.Srv s : ok) {
            if (s.ir) ir.add(s);
            else fo.add(s);
        }
        LinearLayout pc = card();
        pc.addView(tv("🏆 بهترین ترکیب‌ها", 15, TX, true));
        int[][] pp = {{0, 1}, {0, 2}, {1, 2}, {0, 3}, {2, 3}};
        if (ir.size() > 1) {
            pc.addView(secTitle("ایران + ایران", AC));
            for (int[] x : pp) {
                if (x[1] < ir.size()) pc.addView(pairRow(ir.get(x[0]), ir.get(x[1])));
            }
        }
        if (!ir.isEmpty() && !fo.isEmpty()) {
            pc.addView(secTitle("ایران + خارجی", AC2));
            pc.addView(pairRow(ir.get(0), fo.get(0)));
            if (ir.size() > 1 && fo.size() > 1) pc.addView(pairRow(ir.get(1), fo.get(1)));
        }
        if (fo.size() > 1) {
            pc.addView(secTitle("خارجی + خارجی", PINK));
            pc.addView(pairRow(fo.get(0), fo.get(1)));
        }
        dnsOut.addView(pc);
        Ui.fadeIn(pc, 0);

        LinearLayout lc = card();
        lc.addView(tv("⚡ سریع‌ترین‌ها (لمس = کپی)", 15, TX, true));
        for (int i = 0; i < Math.min(15, ok.size()); i++) {
            final DnsScanner.Srv s = ok.get(i);
            TextView t = tv((i + 1) + ". " + s.ms + " ms · " + s.name + " · " + s.ip + (s.ir ? " · ایران" : " · خارجی"), 13, TX, false);
            t.setPadding(dp(4), dp(8), dp(4), dp(8));
            t.setOnClickListener(v -> copy(s.ip));
            lc.addView(t);
        }
        dnsOut.addView(lc);
        Ui.fadeIn(lc, 150);
    }
}
