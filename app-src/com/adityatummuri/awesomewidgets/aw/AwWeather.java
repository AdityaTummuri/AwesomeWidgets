package com.adityatummuri.awesomewidgets.aw;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/**
 * Weather for widget formulas (wi, wf, aq, ai), from Open-Meteo for the city picked in the app.
 * Cached for 30 minutes; widgets redraw when fresh data arrives.
 */
final class AwWeather {
    static final long FRESH_MS = 30 * 60 * 1000L;
    private static volatile boolean loading;

    private AwWeather() {}

    static SharedPreferences cache(Context c) { return c.getSharedPreferences("aw_weather", Context.MODE_PRIVATE); }

    static boolean hasPlace(Context c) {
        SharedPreferences p = c.getSharedPreferences("op_weather", Context.MODE_PRIVATE);
        return p.contains("lat") && p.contains("lon");
    }

    static boolean fahrenheit(Context c) {
        return c.getSharedPreferences("op_weather", Context.MODE_PRIVATE).getBoolean("fahrenheit", false);
    }

    /** Starts a refresh in the background when the cache is old. */
    static void refreshIfStale(final Context ctx) {
        if (!hasPlace(ctx) || loading) return;
        SharedPreferences c = cache(ctx);
        SharedPreferences p = ctx.getSharedPreferences("op_weather", Context.MODE_PRIVATE);
        float lat = p.getFloat("lat", 0), lon = p.getFloat("lon", 0);
        String key = lat + "," + lon + "," + fahrenheit(ctx);
        if (key.equals(c.getString("key", "")) && System.currentTimeMillis() - c.getLong("at", 0) < FRESH_MS) return;
        loading = true;
        final Context app = ctx.getApplicationContext();
        new Thread(() -> {
            try {
                String unit = fahrenheit(app) ? "&temperature_unit=fahrenheit" : "";
                String q = String.format(Locale.ROOT, "latitude=%.4f&longitude=%.4f", lat, lon);
                JSONObject w = new JSONObject(AwUpdate.get("https://api.open-meteo.com/v1/forecast?" + q
                        + "&current=temperature_2m,weather_code,is_day&daily=temperature_2m_max,temperature_2m_min,sunrise,sunset"
                        + "&timezone=auto&forecast_days=1" + unit));
                JSONObject cur = w.getJSONObject("current");
                JSONObject daily = w.getJSONObject("daily");
                SharedPreferences.Editor e = cache(app).edit()
                        .putString("key", key)
                        .putLong("at", System.currentTimeMillis())
                        .putFloat("temp", (float) cur.optDouble("temperature_2m"))
                        .putInt("code", cur.optInt("weather_code"))
                        .putInt("isday", cur.optInt("is_day", 1))
                        .putFloat("max", (float) first(daily.optJSONArray("temperature_2m_max")))
                        .putFloat("min", (float) first(daily.optJSONArray("temperature_2m_min")));
                try {
                    JSONObject a = new JSONObject(AwUpdate.get("https://air-quality-api.open-meteo.com/v1/air-quality?" + q + "&current=us_aqi"));
                    e.putInt("aqi", a.getJSONObject("current").optInt("us_aqi", -1));
                } catch (Exception ignored) {}
                e.apply();
                AwWidgets.refresh(app, AwWidgets.NEEDS_WEATHER);
            } catch (Exception ignored) {
            } finally {
                loading = false;
            }
        }).start();
    }

    static double first(JSONArray a) { return a == null || a.length() == 0 ? 0 : a.optDouble(0); }

    static Object get(Context ctx, String fn, String key) {
        SharedPreferences c = cache(ctx);
        if (!c.contains("at")) return null;
        switch (fn) {
            case "wi":
                switch (key) {
                    case "temp": return (double) Math.round(c.getFloat("temp", 0));
                    case "tempu": return Math.round(c.getFloat("temp", 0)) + (fahrenheit(ctx) ? "°F" : "°C");
                    case "cond": return condition(c.getInt("code", 0));
                    case "code": return (double) c.getInt("code", 0);
                    case "updated": return new com.adityatummuri.awesomewidgets.kw.Expr.When(c.getLong("at", 0));
                }
                return null;
            case "wf":
                if (key.equals("max")) return (double) Math.round(c.getFloat("max", 0));
                if (key.equals("min")) return (double) Math.round(c.getFloat("min", 0));
                return null;
            case "aq": {
                int a = c.getInt("aqi", -1);
                return a < 0 ? null : (double) a;
            }
            case "ai":
                if (key.equals("isday")) return (double) c.getInt("isday", 1);
                return null;
        }
        return null;
    }

    static String condition(int code) {
        if (code == 0) return "Clear";
        if (code <= 2) return "Partly cloudy";
        if (code == 3) return "Cloudy";
        if (code <= 48) return "Fog";
        if (code <= 57) return "Drizzle";
        if (code <= 67) return "Rain";
        if (code <= 77) return "Snow";
        if (code <= 82) return "Showers";
        if (code <= 86) return "Snow showers";
        return "Thunderstorm";
    }
}
