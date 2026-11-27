package com.abolix.gamebooster;

import android.app.ActivityManager;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;

import java.net.InetSocketAddress;
import java.net.Socket;

/** Real device actions used by Boost mode. */
final class Booster {
    static final long MB = 1048576L;
    static final String[] PKEYS = {"window_animation_scale", "transition_animation_scale",
            "animator_duration_scale", "low_power"};
    static final String[] PVALS = {"0.5", "0.5", "0.5", "0"};

    private Booster() {
    }

    static long[] ram(Context c) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        return new long[]{mi.availMem, mi.totalMem};
    }

    /** Requests the system to kill background processes of all user apps (3 passes). */
    static int killBg(Context c, String keep) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        PackageManager pm = c.getPackageManager();
        int n = 0;
        for (int pass = 0; pass < 3; pass++) {
            n = 0;
            for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
                if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
                if (ai.packageName.equals(c.getPackageName()) || ai.packageName.equals(keep)) continue;
                try {
                    am.killBackgroundProcesses(ai.packageName);
                    n++;
                } catch (Exception e) {
                    // ignore
                }
            }
            try {
                Thread.sleep(250);
            } catch (InterruptedException e) {
                // ignore
            }
        }
        return n;
    }

    static int tcpPing(String host, int port) {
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

    static int pingOne() {
        int v = tcpPing("1.1.1.1", 443);
        if (v < 0) v = tcpPing("8.8.8.8", 443);
        return v;
    }

    /** returns {avg, min, jitter} or null */
    static int[] pingTest(int n) {
        pingOne();
        int sum = 0, cnt = 0, mn = Integer.MAX_VALUE, mx = 0;
        for (int i = 0; i < n; i++) {
            int v = pingOne();
            if (v >= 0) {
                sum += v;
                cnt++;
                mn = Math.min(mn, v);
                mx = Math.max(mx, v);
            }
            try {
                Thread.sleep(80);
            } catch (InterruptedException e) {
                // ignore
            }
        }
        if (cnt == 0) return null;
        return new int[]{sum / cnt, mn, mx - mn};
    }

    static float batteryTemp(Context c) {
        Intent i = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (i == null) return -1f;
        int t = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1);
        return t < 0 ? -1f : t / 10f;
    }

    static String thermal(Context c) {
        if (Build.VERSION.SDK_INT < 29) return "";
        try {
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            switch (pm.getCurrentThermalStatus()) {
                case PowerManager.THERMAL_STATUS_NONE:
                    return "عادی";
                case PowerManager.THERMAL_STATUS_LIGHT:
                    return "گرمای سبک";
                case PowerManager.THERMAL_STATUS_MODERATE:
                    return "افت عملکرد";
                case PowerManager.THERMAL_STATUS_SEVERE:
                    return "افت شدید";
                case PowerManager.THERMAL_STATUS_CRITICAL:
                case PowerManager.THERMAL_STATUS_EMERGENCY:
                case PowerManager.THERMAL_STATUS_SHUTDOWN:
                    return "بحرانی";
                default:
                    return "";
            }
        } catch (Exception e) {
            return "";
        }
    }

    static boolean hasSecure(Context c) {
        return c.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED;
    }

    /** Needs the one-time ADB grant. Lowers animation scales and turns battery saver off. */
    static boolean applyPower(Context c, SharedPreferences p) {
        if (!hasSecure(c)) return false;
        if (p.getBoolean("powerOn", false)) return true;
        try {
            ContentResolver cr = c.getContentResolver();
            SharedPreferences.Editor e = p.edit();
            for (int i = 0; i < PKEYS.length; i++) {
                String old = Settings.Global.getString(cr, PKEYS[i]);
                e.putString("old_" + PKEYS[i], old == null ? "" : old);
                Settings.Global.putString(cr, PKEYS[i], PVALS[i]);
            }
            e.putBoolean("powerOn", true).apply();
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    static void restorePower(Context c, SharedPreferences p) {
        if (!p.getBoolean("powerOn", false)) return;
        try {
            ContentResolver cr = c.getContentResolver();
            for (int i = 0; i < PKEYS.length; i++) {
                String old = p.getString("old_" + PKEYS[i], "");
                if (old.isEmpty()) {
                    if (PKEYS[i].equals("low_power")) continue;
                    old = "1.0";
                }
                Settings.Global.putString(cr, PKEYS[i], old);
            }
        } catch (Exception ex) {
            // ignore
        }
        p.edit().putBoolean("powerOn", false).apply();
    }
}
