package com.adityatummuri.awesomewidgets.aw;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.media.session.MediaController;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.provider.AlarmClock;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.RemoteViews;

import com.adityatummuri.awesomewidgets.kw.Engine;
import com.adityatummuri.awesomewidgets.kw.Expr;
import com.adityatummuri.awesomewidgets.kw.Gfx;
import com.adityatummuri.awesomewidgets.kw.Preset;

import java.io.InputStream;
import java.net.URISyntaxException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Draws the AwesomeWidgets presets as home-screen widgets. */
public final class AwWidgets {
    public static final int NEEDS_MUSIC = 1, NEEDS_WEATHER = 2, NEEDS_NOTIFICATIONS = 4;
    static final String TICK = "com.adityatummuri.awesomewidgets.aw.TICK";
    static final String MUSIC = "com.adityatummuri.awesomewidgets.aw.MUSIC";
    static final int HOTSPOTS = 10;
    /** KWGT editor pixels per KWGT unit (preset_info sizes are editor pixels). */
    static final float EDITOR_PX_PER_UNIT = 1.5f;
    static final int MAX_PIXELS = 800_000;

    private static HandlerThread thread;
    private static Handler worker;
    private static final Map<String, Preset> presets = new HashMap<>();
    private static final Map<String, Integer> needs = new HashMap<>();
    private static Gfx.Font roboto;

    private AwWidgets() {}

    static synchronized Handler worker() {
        if (worker == null) {
            thread = new HandlerThread("aw-widgets");
            thread.start();
            worker = new Handler(thread.getLooper());
        }
        return worker;
    }

    // ------------------------------------------------------------------ refresh
    /** Redraws placed widgets: all when kinds is 0, else only those that use music/weather/notifications. */
    public static void refresh(Context ctx, int kinds) { refresh(ctx, kinds, null); }

    /** done (may be null) runs when the redraw is finished, e.g. to end a goAsync() broadcast. */
    static void refresh(Context ctx, int kinds, Runnable done) {
        final Context app = ctx.getApplicationContext();
        worker().post(() -> { try {
            AppWidgetManager m = AppWidgetManager.getInstance(app);
            boolean any = false;
            for (int i = 0; i < AwList.CLASSES.length; i++) {
                int[] ids = m.getAppWidgetIds(new ComponentName(app, AwList.CLASSES[i]));
                if (ids.length == 0) continue;
                any = true;
                String name = AwList.NAMES[i];
                Integer n = needs.get(name);
                if (kinds != 0 && n != null && (n & kinds) == 0) continue;
                for (int id : ids) draw(app, m, id, name);
            }
            if (any) {
                schedule(app);
                AwWeather.refreshIfStale(app);
            }
        } finally { if (done != null) done.run(); } });
    }

    static void update(Context ctx, int[] ids, String name, Runnable done) {
        final Context app = ctx.getApplicationContext();
        worker().post(() -> {
            try {
                AppWidgetManager m = AppWidgetManager.getInstance(app);
                for (int id : ids) draw(app, m, id, name);
                schedule(app);
                AwWeather.refreshIfStale(app);
            } finally {
                if (done != null) done.run();
            }
        });
    }

    static void schedule(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, 71, new Intent(ctx, AwReceiver.class).setAction(TICK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        long next = (System.currentTimeMillis() / 60000 + 1) * 60000 + 200;
        // RTC (not RTC_WAKEUP): no ticks while the screen is off, so it costs no battery then.
        try {
            am.setExact(AlarmManager.RTC, next, pi);
        } catch (SecurityException e) {
            am.set(AlarmManager.RTC, next, pi);
        }
    }

    static void cancelIfUnused(Context ctx) {
        AppWidgetManager m = AppWidgetManager.getInstance(ctx);
        for (Class<?> c : AwList.CLASSES) if (m.getAppWidgetIds(new ComponentName(ctx, c)).length > 0) return;
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        am.cancel(PendingIntent.getBroadcast(ctx, 71, new Intent(ctx, AwReceiver.class).setAction(TICK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    // ------------------------------------------------------------------ drawing
    static Preset preset(Context ctx, String name) throws Exception {
        Preset p = presets.get(name);
        if (p == null) {
            if (Preset.defaultIcons == null) {
                try (InputStream in = ctx.getAssets().open("kw/_icons.zip")) { Preset.defaultIcons = new Preset("_icons", in); }
            }
            try (InputStream in = ctx.getAssets().open("kw/" + name + ".kwgt")) { p = new Preset(name, in); }
            presets.put(name, p);
        }
        return p;
    }

    static void draw(Context ctx, AppWidgetManager m, int id, String name) {
        try {
            Preset p = preset(ctx, name);
            DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
            Bundle o = m.getAppWidgetOptions(id);
            int wdp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
            int hdp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
            if (wdp <= 0 || hdp <= 0) {
                AppWidgetProviderInfo info = m.getAppWidgetInfo(id);
                wdp = info != null ? Math.round(info.minWidth / dm.density) : 180;
                hdp = info != null ? Math.round(info.minHeight / dm.density) : 180;
            }
            float wpx = wdp * dm.density, hpx = hdp * dm.density;
            // keep the picture small enough to send to the launcher
            float shrink = (float) Math.min(1, Math.sqrt(MAX_PIXELS / (double) (wpx * hpx)));
            int bw = Math.max(1, Math.round(wpx * shrink)), bh = Math.max(1, Math.round(hpx * shrink));

            float dw = p.widthHint() > 0 ? p.widthHint() / EDITOR_PX_PER_UNIT : 360;
            float dh = p.heightHint() > 0 ? p.heightHint() / EDITOR_PX_PER_UNIT : 360;
            float k = Math.min(bw / dw, bh / dh);            // bitmap px per KWGT unit
            float rw = bw / k, rh = bh / k;

            Bitmap bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            AndroidGfx g = new AndroidGfx(canvas, ctx.getCacheDir());
            AwData data = new AwData(ctx);
            data.rw = rw;
            data.rh = rh;
            Expr x = new Expr(data);
            Engine e = new Engine(p, x, g);
            e.defaultFont = roboto(ctx, g);
            e.loadGlobals();
            canvas.scale(k, k);
            e.render(rw, rh);
            needs.put(name, data.used);

            RemoteViews rv = new RemoteViews(ctx.getPackageName(), res(ctx, "layout", "aw_widget"));
            int img = res(ctx, "id", "aw_img");
            rv.setImageViewBitmap(img, bmp);
            rv.setContentDescription(img, AwList.label(name));
            hotspots(ctx, rv, e.hits, id, name, wpx / (rw), hpx / (rh), Math.round(wpx), Math.round(hpx), data);
            m.updateAppWidget(id, rv);
        } catch (Throwable t) {
            android.util.Log.w("AwesomeWidgets", "widget " + name + " failed", t);
        }
    }

    static Gfx.Font roboto(Context ctx, AndroidGfx g) {
        if (roboto == null) {
            try (InputStream in = ctx.getAssets().open("kw/_roboto.ttf")) {
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                for (int r; (r = in.read(buf)) > 0; ) out.write(buf, 0, r);
                roboto = g.font(out.toByteArray());
            } catch (Exception ex) {
                roboto = new AndroidGfx.AFont(android.graphics.Typeface.DEFAULT);
            }
        }
        return roboto;
    }

    static int res(Context c, String type, String name) {
        return c.getResources().getIdentifier(name, type, c.getPackageName());
    }

    // ------------------------------------------------------------------ taps
    /** Lays transparent tap areas over the picture for each part of the design that has a tap action. */
    static void hotspots(Context ctx, RemoteViews rv, List<Engine.Hit> hits, int id, String name,
                         float sx, float sy, int W, int H, AwData data) {
        int img = res(ctx, "id", "aw_img");
        rv.setOnClickPendingIntent(img, appIntent(ctx, id * 16 + 15));
        int slot = 0;
        // the whole-widget action goes on the picture itself; the others are the last (top-most) hits
        int start = 0;
        if (!hits.isEmpty() && hits.get(0).w * sx >= W - 2 && hits.get(0).h * sy >= H - 2) {
            PendingIntent pi = action(ctx, hits.get(0).events, id * 16 + 14, name, data);
            if (pi != null) rv.setOnClickPendingIntent(img, pi);
            start = 1;
        }
        int from = Math.max(start, hits.size() - HOTSPOTS);
        for (int i = from; i < hits.size() && slot < HOTSPOTS; i++) {
            Engine.Hit h = hits.get(i);
            PendingIntent pi = action(ctx, h.events, id * 16 + slot, name, data);
            if (pi == null) continue;
            int box = res(ctx, "id", "aw_h" + slot), tap = res(ctx, "id", "aw_t" + slot);
            int l = clamp(Math.round(h.x * sx), W), t = clamp(Math.round(h.y * sy), H);
            int r = clamp(W - Math.round((h.x + h.w) * sx), W), b = clamp(H - Math.round((h.y + h.h) * sy), H);
            if (W - l - r < 8 || H - t - b < 8) continue;
            rv.setViewVisibility(box, View.VISIBLE);
            rv.setViewPadding(box, l, t, r, b);
            rv.setOnClickPendingIntent(tap, pi);
            slot++;
        }
        for (int i = slot; i < HOTSPOTS; i++) rv.setViewVisibility(res(ctx, "id", "aw_h" + i), View.GONE);
    }

    static int clamp(int v, int max) { return Math.max(0, Math.min(max, v)); }

    static PendingIntent appIntent(Context ctx, int code) {
        Intent i = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
        if (i == null) return null;
        return PendingIntent.getActivity(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @SuppressWarnings("unchecked")
    static PendingIntent action(Context ctx, List<Object> events, int code, String name, AwData data) {
        if (events == null) return null;
        for (Object o : events) {
            if (!(o instanceof Map)) continue;
            Map<String, Object> ev = (Map<String, Object>) o;
            String type = ev.get("type") == null ? "SINGLE_TAP" : String.valueOf(ev.get("type"));
            if (!type.equals("SINGLE_TAP")) continue;
            String act = String.valueOf(ev.get("action")).toUpperCase(Locale.ROOT);
            switch (act) {
                case "MUSIC": {
                    String m = (ev.get("music_action") == null ? "PLAY_PAUSE" : String.valueOf(ev.get("music_action"))).toUpperCase(Locale.ROOT);
                    if (m.equals("OPEN_APP") || m.equals("LAUNCH_PLAYER")) return activity(ctx, code, playerIntent(ctx, data));
                    Intent i = new Intent(ctx, AwReceiver.class).setAction(MUSIC).putExtra("cmd", m)
                            .setData(Uri.parse("aw://music/" + code));
                    return PendingIntent.getBroadcast(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                }
                case "LAUNCH_APP": case "LAUNCH_ACTIVITY": case "LAUNCH_SHORTCUT": case "OPEN_LINK": {
                    Intent i = parse(ctx, ev, name, data);
                    return i == null ? null : activity(ctx, code, i);
                }
                case "NONE": case "DISABLED": return null;
            }
        }
        return null;
    }

    static PendingIntent activity(Context ctx, int code, Intent i) {
        if (i == null) return null;
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static Intent playerIntent(Context ctx, AwData data) {
        MediaController c = data.controller();
        if (c != null) {
            Intent l = ctx.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
            if (l != null) return l;
        }
        return Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC);
    }

    static Intent parse(Context ctx, Map<String, Object> ev, String name, AwData data) {
        Object uri = ev.get("intent");
        if (uri == null) uri = ev.get("url");
        Intent i = null;
        if (uri != null) {
            String s = uri.toString();
            try {
                i = s.startsWith("intent:") ? Intent.parseUri(s, Intent.URI_INTENT_SCHEME) : new Intent(Intent.ACTION_VIEW, Uri.parse(s));
                i.setSelector(null);
            } catch (URISyntaxException e) {
                i = null;
            }
        }
        boolean generic = i == null || (i.getComponent() == null && i.getPackage() == null && i.getData() == null);
        if (generic) {
            // The preset was saved without a chosen app: pick the natural one for this widget.
            String n = name.toLowerCase(Locale.ROOT);
            if (n.contains("media") || n.contains("player") || n.contains("music")) return playerIntent(ctx, data);
            if (n.contains("battery")) return new Intent(Intent.ACTION_POWER_USAGE_SUMMARY);
            if (n.contains("calend")) return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR);
            if (n.contains("notification")) return null;
            return new Intent(AlarmClock.ACTION_SHOW_ALARMS);
        }
        if (i.getComponent() != null) {
            // the saved app may not be installed here
            if (ctx.getPackageManager().resolveActivity(i, 0) == null) {
                Intent l = ctx.getPackageManager().getLaunchIntentForPackage(i.getComponent().getPackageName());
                if (l != null) return l;
                return new Intent(AlarmClock.ACTION_SHOW_ALARMS);
            }
        }
        return i;
    }
}
