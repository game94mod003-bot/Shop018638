package com.abolix.gamebooster;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Real UDP DNS scanner: sends an A query for google.com to each server and measures the response time. */
final class DnsScanner {

    static final class Srv {
        String ip, name;
        boolean ir;
        volatile int ms = -1;
    }

    interface Cb {
        void onProgress(int done, int total);

        void onDone(List<Srv> ok);
    }

    private DnsScanner() {
    }

    static List<Srv> load(Context c) {
        List<Srv> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(c.getAssets().open("dns_list.txt"), "UTF-8"));
            String ln;
            while ((ln = br.readLine()) != null) add(out, seen, ln);
            br.close();
        } catch (Exception e) {
            // ignore
        }
        SharedPreferences sp = c.getSharedPreferences("gba", Context.MODE_PRIVATE);
        for (String s : sp.getStringSet("dnsx", new HashSet<String>())) add(out, seen, s);
        return out;
    }

    static void add(List<Srv> out, Set<String> seen, String line) {
        String ln = line.trim();
        if (ln.isEmpty() || ln.startsWith("#")) return;
        String[] p = ln.split(",", 3);
        if (p.length < 2) return;
        String ip = p[1].trim();
        if (!ip.matches("\\d{1,3}(\\.\\d{1,3}){3}") || !seen.add(ip)) return;
        Srv s = new Srv();
        s.ir = p[0].trim().equals("ir");
        s.ip = ip;
        s.name = p.length > 2 ? p[2].trim() : ip;
        out.add(s);
    }

    static int importText(Context c, String text, boolean ir) {
        SharedPreferences sp = c.getSharedPreferences("gba", Context.MODE_PRIVATE);
        Set<String> cur = new HashSet<>(sp.getStringSet("dnsx", new HashSet<String>()));
        Matcher m = Pattern.compile("\\b(\\d{1,3}(?:\\.\\d{1,3}){3})\\b").matcher(text);
        int n = 0;
        while (m.find()) {
            String ip = m.group(1);
            boolean valid = true;
            for (String part : ip.split("\\.")) {
                if (Integer.parseInt(part) > 255) valid = false;
            }
            if (!valid) continue;
            if (cur.add((ir ? "ir" : "fo") + "," + ip + ",Imported")) n++;
        }
        sp.edit().putStringSet("dnsx", cur).apply();
        return n;
    }

    static int query(String ip) {
        DatagramSocket ds = null;
        try {
            int id = (int) (Math.random() * 65535);
            byte[] q = new byte[]{(byte) (id >> 8), (byte) id, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0,
                    6, 'g', 'o', 'o', 'g', 'l', 'e', 3, 'c', 'o', 'm', 0, 0, 1, 0, 1};
            ds = new DatagramSocket();
            ds.setSoTimeout(1200);
            long t = System.nanoTime();
            ds.send(new DatagramPacket(q, q.length, InetAddress.getByName(ip), 53));
            byte[] buf = new byte[512];
            DatagramPacket r = new DatagramPacket(buf, buf.length);
            ds.receive(r);
            int ms = (int) ((System.nanoTime() - t) / 1000000L);
            if (r.getLength() < 12) return -1;
            if (buf[0] != q[0] || buf[1] != q[1]) return -1;
            if ((buf[3] & 0x0F) != 0) return -1;
            int an = ((buf[6] & 0xFF) << 8) | (buf[7] & 0xFF);
            if (an == 0) return -1;
            return Math.max(ms, 1);
        } catch (Exception e) {
            return -1;
        } finally {
            if (ds != null) ds.close();
        }
    }

    static void scan(final List<Srv> list, final Cb cb) {
        final Handler h = new Handler(Looper.getMainLooper());
        final int total = list.size();
        if (total == 0) {
            h.post(() -> cb.onDone(new ArrayList<Srv>()));
            return;
        }
        new Thread(() -> {
            ExecutorService ex = Executors.newFixedThreadPool(48);
            final AtomicInteger done = new AtomicInteger();
            for (final Srv s : list) {
                ex.execute(() -> {
                    s.ms = query(s.ip);
                    final int d = done.incrementAndGet();
                    if (d % 4 == 0 || d == total) h.post(() -> cb.onProgress(d, total));
                });
            }
            ex.shutdown();
            try {
                ex.awaitTermination(180, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                // ignore
            }
            final List<Srv> ok = new ArrayList<>();
            for (Srv s : list) {
                if (s.ms >= 0) ok.add(s);
            }
            Collections.sort(ok, (a, b) -> a.ms - b.ms);
            h.post(() -> cb.onDone(ok));
        }).start();
    }
}
