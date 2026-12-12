package com.adityatummuri.awesomewidgets.aw;

import android.app.ActivityManager;
import android.app.Notification;
import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;
import android.text.format.DateUtils;
import android.net.TrafficStats;

import com.adityatummuri.awesomewidgets.kw.Expr;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Real device values for widget formulas. Values are read once per redraw. */
final class AwData implements Expr.Data {
    final Context ctx;
    final Calendar now = Calendar.getInstance();
    float rw, rh;
    final Map<String, Object> memo = new HashMap<>();
    private Intent battery;
    private MediaController music;
    private boolean musicRead;
    /** Which kinds of data this preset touched, so we know when to redraw it. */
    int used;

    AwData(Context ctx) { this.ctx = ctx; }

    public Calendar now() { return now; }

    public Object get(String fn, String k, List<Object> args) {
        try {
            switch (fn) {
                case "si": return si(k, args);
                case "bi": return bi(k);
                case "rm": return rm(k);
                case "ts": return ts(k);
                case "nc": return nc(k);
                case "mi": used |= AwWidgets.NEEDS_MUSIC; return mi(k);
                case "bp": return bp(k, args);
                case "ni": return ni(k, args);
                case "wi": case "wf": case "aq": case "ai":
                    used |= AwWidgets.NEEDS_WEATHER;
                    return AwWeather.get(ctx, fn, k);
            }
        } catch (RuntimeException ignored) {}
        return null;
    }

    // ------------------------------------------------------------------ system
    Object si(String k, List<Object> args) {
        switch (k) {
            case "darkmode":
                return (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES ? 1.0 : 0.0;
            case "darkwp": return darkWallpaper() ? 1.0 : 0.0;
            case "rwidth": return (double) rw;
            case "rheight": return (double) rh;
            case "model": return Build.MODEL;
            case "man": return Build.MANUFACTURER;
            case "aver": try { return Double.valueOf(Build.VERSION.RELEASE.split("\\.")[0]); } catch (Exception e) { return (double) Build.VERSION.SDK_INT; }
            case "boot": return new Expr.When(System.currentTimeMillis() - SystemClock.elapsedRealtime());
            case "pkgname": {
                // si(pkgname, <package>) is that app's name; plain si(pkgname) the playing app's package
                if (args.size() > 1) {
                    String pkg = Expr.str(args.get(1)).trim();
                    try {
                        android.content.pm.PackageManager pm = ctx.getPackageManager();
                        return String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
                    } catch (Exception e) {
                        return pkg;
                    }
                }
                MediaController c = controller();
                return c == null ? "" : c.getPackageName();
            }
            case "volmusic": {
                AudioManager a = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
                int max = a.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                return max == 0 ? 0.0 : 100.0 * a.getStreamVolume(AudioManager.STREAM_MUSIC) / max;
            }
            case "wpcolor1": case "wpcolor2": case "wpcolor3": return wallpaperColor(k.charAt(7) - '1');
            case "sysca1": case "sysca2": case "sysca3": case "syscn1": case "syscn2":
                return Expr.colorStr(material(k, args.size() > 1 ? Expr.num(args.get(1)) : 50));
        }
        return null;
    }

    boolean darkWallpaper() {
        Object m = memo.get("darkwp");
        if (m != null) return (Boolean) m;
        boolean dark = true;
        if (Build.VERSION.SDK_INT >= 27) {
            try {
                WallpaperColors w = WallpaperManager.getInstance(ctx).getWallpaperColors(WallpaperManager.FLAG_SYSTEM);
                if (w != null) {
                    if (Build.VERSION.SDK_INT >= 31) dark = (w.getColorHints() & WallpaperColors.HINT_SUPPORTS_DARK_TEXT) == 0;
                    else dark = luminance(w.getPrimaryColor().toArgb()) < 0.5;
                }
            } catch (Exception ignored) {}
        }
        memo.put("darkwp", dark);
        return dark;
    }

    static double luminance(int c) {
        return (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0;
    }

    String wallpaperColor(int i) {
        if (Build.VERSION.SDK_INT >= 27) {
            try {
                WallpaperColors w = WallpaperManager.getInstance(ctx).getWallpaperColors(WallpaperManager.FLAG_SYSTEM);
                if (w != null) {
                    Color c = i == 0 ? w.getPrimaryColor() : i == 1 ? w.getSecondaryColor() : w.getTertiaryColor();
                    if (c != null) return Expr.colorStr(c.toArgb());
                }
            } catch (Exception ignored) {}
        }
        return "#FF6750A4";
    }

    /** Material You colour at a tone (0 black .. 100 white), from the system palette on Android 12+. */
    int material(String k, double tone) {
        if (Build.VERSION.SDK_INT >= 31) {
            String base = k.startsWith("sysca") ? "system_accent" + k.charAt(5) : "system_neutral" + k.charAt(5);
            int[] shades = {0, 10, 50, 100, 200, 300, 400, 500, 600, 700, 800, 900, 1000};
            int want = (int) Math.round(1000 - tone * 10);
            int best = shades[0];
            for (int s : shades) if (Math.abs(s - want) < Math.abs(best - want)) best = s;
            int id = ctx.getResources().getIdentifier(base + "_" + best, "color", "android");
            if (id != 0) return ctx.getColor(id);
        }
        // older Android: a neutral grey or the app accent at that tone
        float[] hsl = {k.startsWith("sysca") ? 14 : 270, k.startsWith("sysca") ? 0.8f : 0.06f, (float) (tone / 100)};
        float[] o = hslToRgb(hsl[0], hsl[1], hsl[2]);
        return Color.rgb(Math.round(o[0] * 255), Math.round(o[1] * 255), Math.round(o[2] * 255));
    }

    static float[] hslToRgb(float h, float s, float l) {
        float c = (1 - Math.abs(2 * l - 1)) * s, x = c * (1 - Math.abs((h / 60) % 2 - 1)), m = l - c / 2;
        float r, g, b;
        if (h < 60) { r = c; g = x; b = 0; } else if (h < 120) { r = x; g = c; b = 0; }
        else if (h < 180) { r = 0; g = c; b = x; } else if (h < 240) { r = 0; g = x; b = c; }
        else if (h < 300) { r = x; g = 0; b = c; } else { r = c; g = 0; b = x; }
        return new float[]{r + m, g + m, b + m};
    }

    // ------------------------------------------------------------------ battery
    Intent battery() {
        if (battery == null) battery = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        return battery;
    }

    Object bi(String k) {
        Intent b = battery();
        if (b == null) return null;
        switch (k) {
            case "level": {
                int l = b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0), s = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                return (double) Math.round(100f * l / Math.max(1, s));
            }
            case "charging": {
                int st = b.getIntExtra(BatteryManager.EXTRA_STATUS, 0);
                return st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL ? 1.0 : 0.0;
            }
            case "tempc": case "temp": return b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0;
            case "volt": return (double) b.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
            case "fullempty": {
                // time when the battery will be full (charging) or empty (estimate from the last hour of use)
                if (Build.VERSION.SDK_INT >= 28 && (Double) bi("charging") == 1.0) {
                    long left = ((BatteryManager) ctx.getSystemService(Context.BATTERY_SERVICE)).computeChargeTimeRemaining();
                    if (left > 0) return new Expr.When(System.currentTimeMillis() + left);
                }
                // discharging: charge left (µAh) divided by the current draw (µA)
                BatteryManager bm = (BatteryManager) ctx.getSystemService(Context.BATTERY_SERVICE);
                long charge = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
                long now = Math.abs(bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW));
                // some phones report mA instead of µA
                if (now > 0 && now < 5000 && charge > 100_000) now *= 1000;
                if (charge > 0 && now > 0 && charge != Long.MIN_VALUE && now != Long.MIN_VALUE) {
                    double hours = Math.min(72, (double) charge / now);
                    return new Expr.When(System.currentTimeMillis() + (long) (hours * 3600_000L));
                }
                return "";
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ memory, storage, cpu
    Object rm(String k) {
        switch (k) {
            case "mused": case "mtot": case "mfree": {
                ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                double mb = 1024.0 * 1024.0;
                if (k.equals("mtot")) return (double) Math.round(mi.totalMem / mb);
                if (k.equals("mfree")) return (double) Math.round(mi.availMem / mb);
                return (double) Math.round((mi.totalMem - mi.availMem) / mb);
            }
            case "fsused": case "fstot": case "fsfree": {
                StatFs s = new StatFs(Environment.getDataDirectory().getPath());
                double mb = 1024.0 * 1024.0;
                long tot = s.getTotalBytes(), free = s.getAvailableBytes();
                if (k.equals("fstot")) return (double) Math.round(tot / mb);
                if (k.equals("fsfree")) return (double) Math.round(free / mb);
                return (double) Math.round((tot - free) / mb);
            }
            case "cused": case "csys": case "cusr": case "cidle": {
                // Android blocks /proc/stat for apps; use how hard the cores are clocked as the load.
                double load = cpuLoad();
                if (k.equals("cidle")) return (double) Math.round(100 - load);
                if (k.equals("csys")) return (double) Math.round(load * 0.35);
                if (k.equals("cusr")) return (double) Math.round(load * 0.65);
                return (double) Math.round(load);
            }
            case "fcur": return (double) Math.round(cpuFreq(false) / 1000.0);
            case "fmax": return (double) Math.round(cpuFreq(true) / 1000.0);
        }
        return null;
    }

    double cpuLoad() {
        Object m = memo.get("cpu");
        if (m != null) return (Double) m;
        double sum = 0;
        int n = 0;
        for (int i = 0; i < 16; i++) {
            long cur = readLong("/sys/devices/system/cpu/cpu" + i + "/cpufreq/scaling_cur_freq");
            long max = readLong("/sys/devices/system/cpu/cpu" + i + "/cpufreq/cpuinfo_max_freq");
            if (cur <= 0 || max <= 0) continue;
            sum += 100.0 * cur / max;
            n++;
        }
        double v = n == 0 ? 0 : sum / n;
        memo.put("cpu", v);
        return v;
    }

    long cpuFreq(boolean max) {
        long best = 0;
        for (int i = 0; i < 16; i++) {
            best = Math.max(best, readLong("/sys/devices/system/cpu/cpu" + i + "/cpufreq/" + (max ? "cpuinfo_max_freq" : "scaling_cur_freq")));
        }
        return best;
    }

    static long readLong(String path) {
        try (BufferedReader r = new BufferedReader(new FileReader(path))) {
            return Long.parseLong(r.readLine().trim());
        } catch (Exception e) {
            return -1;
        }
    }

    Object ts(String k) {
        long v;
        switch (k) {
            case "trx": v = TrafficStats.getTotalRxBytes(); break;
            case "ttx": v = TrafficStats.getTotalTxBytes(); break;
            case "mrx": v = TrafficStats.getMobileRxBytes(); break;
            case "mtx": v = TrafficStats.getMobileTxBytes(); break;
            default: return null;
        }
        if (v < 0) return "0 B";
        return android.text.format.Formatter.formatShortFileSize(ctx, v);
    }

    Object nc(String k) {
        ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkCapabilities nc = cm.getNetworkCapabilities(cm.getActiveNetwork());
        switch (k) {
            case "wifi": return nc != null && nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? "CONNECTED" : "DISCONNECTED";
            case "dtypes": case "dtype":
                if (nc == null) return "";
                if (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "Wi-Fi";
                if (nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return "Mobile";
                return "";
            case "connected": return nc != null ? 1.0 : 0.0;
        }
        return null;
    }

    // ------------------------------------------------------------------ music
    MediaController controller() {
        if (!musicRead) {
            music = AwMusic.controller(ctx);
            musicRead = true;
        }
        return music;
    }

    Object mi(String k) {
        MediaController c = controller();
        PlaybackState ps = c == null ? null : c.getPlaybackState();
        MediaMetadata md = c == null ? null : c.getMetadata();
        switch (k) {
            case "state": {
                if (ps == null) return "NONE";
                switch (ps.getState()) {
                    case PlaybackState.STATE_PLAYING: case PlaybackState.STATE_BUFFERING: return "PLAYING";
                    case PlaybackState.STATE_PAUSED: return "PAUSED";
                    case PlaybackState.STATE_STOPPED: return "STOPPED";
                    default: return md == null ? "NONE" : "PAUSED";
                }
            }
            case "title": return md == null ? "" : str(md.getString(MediaMetadata.METADATA_KEY_TITLE));
            case "artist": {
                if (md == null) return "";
                String a = md.getString(MediaMetadata.METADATA_KEY_ARTIST);
                return str(a == null ? md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) : a);
            }
            case "album": return md == null ? "" : str(md.getString(MediaMetadata.METADATA_KEY_ALBUM));
            case "package": return c == null ? "" : c.getPackageName();
            case "cover": {
                Object m = memo.get("cover");
                if (m != null) return m;
                if (md == null) return "";
                Bitmap b = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                if (b == null) b = md.getBitmap(MediaMetadata.METADATA_KEY_ART);
                if (b == null) b = md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
                if (b == null) return "";
                if (b.getWidth() > 512) b = Bitmap.createScaledBitmap(b, 512, b.getHeight() * 512 / b.getWidth(), true);
                AndroidGfx.AImage im = new AndroidGfx.AImage(b);
                memo.put("cover", im);
                return im;
            }
            case "len": return md == null ? 0.0 : md.getLong(MediaMetadata.METADATA_KEY_DURATION) / 1000.0;
            case "pos": return (double) position(ps) / 1000.0;
            case "percent": {
                long len = md == null ? 0 : md.getLong(MediaMetadata.METADATA_KEY_DURATION);
                return len <= 0 ? 0.0 : Math.max(0, Math.min(100, 100.0 * position(ps) / len));
            }
            case "vol": return si("volmusic", java.util.Collections.emptyList());
        }
        return null;
    }

    static long position(PlaybackState ps) {
        if (ps == null) return 0;
        long p = ps.getPosition();
        if (ps.getState() == PlaybackState.STATE_PLAYING) {
            p += (long) ((SystemClock.elapsedRealtime() - ps.getLastPositionUpdateTime()) * ps.getPlaybackSpeed());
        }
        return Math.max(0, p);
    }

    static String str(String s) { return s == null ? "" : s; }

    /** bp(vibrant|dominant|muted..., image): a colour from a picture. */
    Object bp(String k, List<Object> args) {
        Object src = args.size() > 1 ? args.get(1) : null;
        if (!(src instanceof AndroidGfx.AImage)) return "#FF6750A4";
        Bitmap b = Bitmap.createScaledBitmap(((AndroidGfx.AImage) src).b, 24, 24, true);
        float[] hsv = new float[3];
        long r = 0, g = 0, bl = 0;
        int best = 0;
        float bestScore = -1;
        for (int y = 0; y < 24; y++) for (int x = 0; x < 24; x++) {
            int c = b.getPixel(x, y);
            r += Color.red(c); g += Color.green(c); bl += Color.blue(c);
            Color.colorToHSV(c, hsv);
            float score = k.startsWith("vibrant") ? hsv[1] * hsv[2] : k.startsWith("muted") ? (1 - hsv[1]) * hsv[2] : 0;
            if (score > bestScore) { bestScore = score; best = c; }
        }
        if (k.startsWith("dominant") || bestScore <= 0) best = Color.rgb((int) (r / 576), (int) (g / 576), (int) (bl / 576));
        return Expr.colorStr(best | 0xFF000000);
    }

    // ------------------------------------------------------------------ notifications and app icons
    Object ni(String k, List<Object> args) {
        String key = args.size() > 1 ? Expr.str(args.get(1)).trim().toLowerCase(Locale.ROOT) : "";
        if (k.equals("count")) {
            used |= AwWidgets.NEEDS_NOTIFICATIONS;
            return (double) AwMusic.notes().size();
        }
        if (key.equals("icon") && !k.matches("\\d+")) return appIcon(k);
        if (k.matches("\\d+")) {
            used |= AwWidgets.NEEDS_NOTIFICATIONS;
            List<StatusBarNotification> list = AwMusic.notes();
            int i = Integer.parseInt(k);
            if (i >= list.size()) return "";
            StatusBarNotification n = list.get(i);
            Notification nt = n.getNotification();
            switch (key) {
                case "title": return cs(nt.extras.getCharSequence(Notification.EXTRA_TITLE));
                case "text": {
                    CharSequence t = nt.extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
                    return cs(t != null ? t : nt.extras.getCharSequence(Notification.EXTRA_TEXT));
                }
                case "app": return appName(n.getPackageName());
                case "pkg": return n.getPackageName();
                case "time": return DateUtils.getRelativeTimeSpanString(n.getPostTime(), System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString();
                case "icon": return appIcon(n.getPackageName());
                case "bicon": {
                    Icon large = nt.getLargeIcon();
                    if (large != null) {
                        try {
                            Drawable d = large.loadDrawable(ctx);
                            if (d != null) return new AndroidGfx.AImage(toBitmap(d, 192));
                        } catch (Exception ignored) {}
                    }
                    return appIcon(n.getPackageName());
                }
            }
        }
        return null;
    }

    static String cs(CharSequence c) { return c == null ? "" : c.toString(); }

    String appName(String pkg) {
        try {
            return ctx.getPackageManager().getApplicationLabel(ctx.getPackageManager().getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            return pkg;
        }
    }

    Object appIcon(String pkg) {
        if (pkg == null || pkg.isEmpty()) return "";
        Object m = memo.get("icon:" + pkg);
        if (m != null) return m;
        try {
            Drawable d = ctx.getPackageManager().getApplicationIcon(pkg);
            AndroidGfx.AImage im = new AndroidGfx.AImage(toBitmap(d, 144));
            memo.put("icon:" + pkg, im);
            return im;
        } catch (Exception e) {
            return "";
        }
    }

    static Bitmap toBitmap(Drawable d, int size) {
        if (d instanceof BitmapDrawable && ((BitmapDrawable) d).getBitmap() != null) return ((BitmapDrawable) d).getBitmap();
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        d.setBounds(0, 0, size, size);
        d.draw(c);
        return b;
    }
}
