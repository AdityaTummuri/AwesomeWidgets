package com.adityatummuri.awesomewidgets.aw;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** "Check for updates" for the app: reads the latest GitHub release and installs its APK. */
public final class AwUpdate {
    static final String REPO = "AdityaTummuri/AwesomeWidgets";
    static final String API = "https://api.github.com/repos/" + REPO + "/releases/latest";
    static final int ACCENT = 0xFFFF5A36;
    static final int TEXT = 0xFFF3F1F7;
    static final int SUB = 0xFF8A8494;

    private AwUpdate() {}

    /** Adds the "AWESOMEWIDGETS" section (updates + music access) to the settings screen. */
    public static void addSection(final Activity a, LinearLayout root) {
        root.addView(header(a, "APP & UPDATES"));
        final TextView status = note(a, "Version " + currentVersion(a));
        root.addView(row(a, "Check for updates", "Downloads and installs the newest version from GitHub", v -> check(a, status, true)));
        root.addView(status);
        root.addView(row(a, "Music access for Pulse Player",
                "Lets Pulse Player show and control Spotify, YouTube Music, Metrolist and others",
                v -> openMusicAccess(a)));
    }

    /** Called when the app opens: redraw placed widgets and check for an update. */
    public static void onOpen(Activity a) {
        AwWidgets.refresh(a, 0);
        checkOnLaunch(a);
    }

    /** Quiet check when the app opens, at most once a day. Only speaks up if there is an update. */
    public static void checkOnLaunch(final Activity a) {
        SharedPreferences p = a.getSharedPreferences("aw_update", Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        if (now - p.getLong("last", 0) < 24L * 3600 * 1000) return;
        p.edit().putLong("last", now).apply();
        check(a, null, false);
    }

    static void openMusicAccess(Activity a) {
        try {
            a.startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            Toast.makeText(a, "Turn on AwesomeWidgets", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(a, "Open Settings → Notifications → Device & app notifications", Toast.LENGTH_LONG).show();
        }
    }

    static void check(final Activity a, final TextView status, final boolean manual) {
        if (status != null) status.setText("Checking…");
        new Thread(() -> {
            String tag = null, apkUrl = null, notes = "";
            String error = null;
            try {
                JSONObject rel = new JSONObject(get(API));
                tag = rel.optString("tag_name", "");
                notes = rel.optString("body", "");
                JSONArray assets = rel.optJSONArray("assets");
                for (int i = 0; assets != null && i < assets.length(); i++) {
                    JSONObject as = assets.getJSONObject(i);
                    if (as.optString("name").endsWith(".apk")) apkUrl = as.optString("browser_download_url");
                }
            } catch (Exception e) {
                error = "Couldn't reach GitHub. Check your connection.";
            }
            final String fTag = tag, fUrl = apkUrl, fErr = error, fNotes = notes;
            a.runOnUiThread(() -> {
                if (a.isFinishing()) return;
                if (fErr != null) {
                    if (status != null) status.setText(fErr);
                    return;
                }
                String latest = fTag.startsWith("v") ? fTag.substring(1) : fTag;
                String current = currentVersion(a);
                if (fUrl == null || compare(latest, current) <= 0) {
                    if (status != null) status.setText("You're up to date (version " + current + ").");
                    return;
                }
                if (status != null) status.setText("Version " + latest + " is available.");
                new AlertDialog.Builder(a)
                        .setTitle("Update to " + latest + "?")
                        .setMessage("You have " + current + ".\n\n" + shorten(fNotes))
                        .setPositiveButton("Update", (d, w) -> download(a, fUrl, latest, status))
                        .setNegativeButton("Later", null)
                        .show();
            });
        }).start();
    }

    static void download(final Activity a, String url, String version, final TextView status) {
        final DownloadManager dm = (DownloadManager) a.getSystemService(Context.DOWNLOAD_SERVICE);
        DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url))
                .setTitle("AwesomeWidgets " + version)
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                .setDestinationInExternalFilesDir(a, Environment.DIRECTORY_DOWNLOADS, "AwesomeWidgets-" + version + ".apk");
        final long id = dm.enqueue(r);
        if (status != null) status.setText("Downloading " + version + "…");
        final Context app = a.getApplicationContext();
        BroadcastReceiver done = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                if (i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1) != id) return;
                try { app.unregisterReceiver(this); } catch (Exception ignored) {}
                Uri apk = dm.getUriForDownloadedFile(id);
                if (apk == null) {
                    Toast.makeText(app, "Download failed. Try again.", Toast.LENGTH_LONG).show();
                    return;
                }
                Intent install = new Intent(Intent.ACTION_VIEW)
                        .setDataAndType(apk, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    app.startActivity(install);
                } catch (Exception e) {
                    Toast.makeText(app, "Open the downloaded file to install it.", Toast.LENGTH_LONG).show();
                }
            }
        };
        IntentFilter f = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
        if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(done, f, Context.RECEIVER_EXPORTED);
        else app.registerReceiver(done, f);
    }

    // ---- helpers -----------------------------------------------------------

    static String get(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(15000);
        c.setRequestProperty("Accept", "application/vnd.github+json");
        c.setRequestProperty("User-Agent", "AwesomeWidgets-app");
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    static String currentVersion(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "0";
        }
    }

    /** Compares dotted versions: "3.1" > "3.0.2". */
    static int compare(String a, String b) {
        String[] x = a.split("[^0-9]+"), y = b.split("[^0-9]+");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length && !x[i].isEmpty() ? Integer.parseInt(x[i]) : 0;
            int q = i < y.length && !y[i].isEmpty() ? Integer.parseInt(y[i]) : 0;
            if (p != q) return p < q ? -1 : 1;
        }
        return 0;
    }

    static String shorten(String notes) {
        String s = notes.replaceAll("(?m)^#+\\s*", "").replaceAll("\\*\\*", "").replaceAll("<[^>]+>", "").trim();
        return s.length() > 400 ? s.substring(0, 400) + "…" : s;
    }

    static int dp(Context c, int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    static Typeface font(Context c, String name) {
        try { return Typeface.createFromAsset(c.getAssets(), "fonts/" + name); } catch (Exception e) { return Typeface.DEFAULT; }
    }

    static TextView header(Context c, String s) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextColor(ACCENT);
        t.setTextSize(13);
        t.setLetterSpacing(0.12f);
        t.setTypeface(font(c, "nt_lettera_mono.otf"));
        t.setPadding(0, dp(c, 28), 0, dp(c, 10));
        return t;
    }

    static TextView note(Context c, String s) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextColor(SUB);
        t.setTextSize(13);
        t.setTypeface(font(c, "nt_inter.ttf"));
        t.setPadding(0, dp(c, 4), 0, dp(c, 8));
        return t;
    }

    static View row(Context c, String title, String sub, View.OnClickListener click) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        int pad = dp(c, 14);
        box.setPadding(pad, pad, pad, pad);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1B1822);
        bg.setCornerRadius(dp(c, 16));
        box.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, 8);
        box.setLayoutParams(lp);
        TextView t = new TextView(c);
        t.setText(title);
        t.setTextColor(TEXT);
        t.setTextSize(16);
        t.setTypeface(font(c, "nt_inter.ttf"));
        TextView s = new TextView(c);
        s.setText(sub);
        s.setTextColor(SUB);
        s.setTextSize(13);
        s.setTypeface(font(c, "nt_inter.ttf"));
        box.addView(t);
        box.addView(s);
        box.setClickable(true);
        box.setOnClickListener(click);
        return box;
    }

}
