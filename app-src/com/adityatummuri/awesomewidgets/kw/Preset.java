package com.adityatummuri.awesomewidgets.kw;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** A .kwgt file: preset.json plus the fonts, icon sets and pictures it ships. */
public final class Preset {
    public final String name;
    public final Map<String, Object> root;
    public final Map<String, Object> info;
    final Map<String, byte[]> files = new HashMap<>();
    private final Map<String, Gfx.Font> fonts = new HashMap<>();
    private final Map<String, Gfx.Image> images = new HashMap<>();
    private final Map<String, Map<String, Integer>> iconCodes = new HashMap<>();
    /** Shared fallback icon set (Material), used when a preset names no icon set. */
    public static Preset defaultIcons;

    @SuppressWarnings("unchecked")
    public Preset(String name, InputStream zip) throws IOException {
        this.name = name;
        try (ZipInputStream z = new ZipInputStream(zip)) {
            ZipEntry e;
            byte[] buf = new byte[16384];
            while ((e = z.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                String n = e.getName();
                if (n.endsWith(".jpg") && n.startsWith("preset_thumb")) continue;
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                for (int r; (r = z.read(buf)) > 0; ) out.write(buf, 0, r);
                files.put(n, out.toByteArray());
            }
        }
        byte[] pj = files.remove("preset.json");
        if (pj == null) throw new IOException("no preset.json in " + name);
        Map<String, Object> doc = (Map<String, Object>) Json.parse(new String(pj, StandardCharsets.UTF_8));
        root = (Map<String, Object>) doc.get("preset_root");
        Object i = doc.get("preset_info");
        info = i instanceof Map ? (Map<String, Object>) i : new HashMap<>();
    }

    /** "kfile://org.kustom.provider/fonts/x.ttf" and similar → "fonts/x.ttf". */
    static String local(String uri) {
        if (uri == null) return null;
        String u = uri.trim();
        int k = u.indexOf("kfile://");
        if (k >= 0) {
            u = u.substring(k + 8);
            int slash = u.indexOf('/');
            u = slash >= 0 ? u.substring(slash + 1) : u;
        }
        // icons that point into another preset ("widgets/Other.kwgt/icons/material.ttf") keep only the tail
        int w = u.indexOf(".kwgt/");
        if (w >= 0) u = u.substring(w + 6);
        return u;
    }

    public Gfx.Font font(Gfx g, String uri) {
        String p = local(uri);
        if (p == null || p.isEmpty()) return null;
        if (fonts.containsKey(p)) return fonts.get(p);
        byte[] b = files.get(p);
        Gfx.Font f = null;
        if (b != null) {
            try { f = g.font(b); } catch (RuntimeException ignored) {}
        }
        fonts.put(p, f);
        return f;
    }

    public Gfx.Image image(Gfx g, String uri) {
        String p = local(uri);
        if (p == null || p.isEmpty()) return null;
        if (images.containsKey(p)) return images.get(p);
        byte[] b = files.get(p);
        Gfx.Image im = null;
        if (b != null) {
            try { im = g.decode(b); } catch (RuntimeException ignored) {}
        }
        images.put(p, im);
        return im;
    }

    /** Glyph code for an icon name in an IcoMoon icon set ("icons/x.ttf" + "icons/x.json"). */
    @SuppressWarnings("unchecked")
    public int iconCode(String setUri, String icon) {
        String p = local(setUri);
        if (p == null) return -1;
        Map<String, Integer> codes = iconCodes.get(p);
        if (codes == null) {
            codes = new HashMap<>();
            byte[] js = files.get(p.replaceAll("\\.ttf$", ".json"));
            if (js != null) {
                try {
                    Map<String, Object> m = (Map<String, Object>) Json.parse(new String(js, StandardCharsets.UTF_8));
                    for (Object o : (List<Object>) m.get("icons")) {
                        Map<String, Object> props = (Map<String, Object>) ((Map<String, Object>) o).get("properties");
                        if (props == null) continue;
                        Object code = props.get("code");
                        if (!(code instanceof Double)) continue;
                        for (String nm : String.valueOf(props.get("name")).split(",")) {
                            codes.put(nm.trim().toLowerCase(Locale.ROOT), ((Double) code).intValue());
                        }
                    }
                } catch (RuntimeException ignored) {}
            }
            iconCodes.put(p, codes);
        }
        Integer c = codes.get(icon.trim().toLowerCase(Locale.ROOT));
        return c == null ? -1 : c;
    }

    public boolean has(String uri) {
        String p = local(uri);
        return p != null && files.containsKey(p);
    }

    public int widthHint() {
        Object w = info.get("width");
        return w instanceof Double ? ((Double) w).intValue() : 0;
    }

    public int heightHint() {
        Object h = info.get("height");
        return h instanceof Double ? ((Double) h).intValue() : 0;
    }

    public String title() {
        Object t = info.get("title");
        return t == null ? name : t.toString();
    }

    public String features() {
        Object f = info.get("features");
        return f == null ? "" : f.toString();
    }
}
