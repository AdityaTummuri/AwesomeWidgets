package com.adityatummuri.awesomewidgets.kw;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lays out and draws a KWGT preset. All sizes are KWGT units; the caller scales the canvas.
 * The engine is forgiving: anything unknown is skipped, so a widget always draws.
 */
public final class Engine {

    /** A tappable area, in widget units, with the KWGT event list for it. */
    public static final class Hit {
        public final float x, y, w, h;
        public final List<Object> events;
        Hit(float x, float y, float w, float h, List<Object> events) {
            this.x = x; this.y = y; this.w = w; this.h = h; this.events = events;
        }
    }

    final Preset preset;
    final Expr x;
    final Gfx g;
    public final List<Hit> hits = new ArrayList<>();
    /** Default font for text without a font, or whose font is missing. */
    public Gfx.Font defaultFont;
    /** Fallback Material icon font + preset holding its codes. */
    public Gfx.Font iconFont;
    float rootW, rootH;

    public Engine(Preset preset, Expr x, Gfx g) {
        this.preset = preset;
        this.x = x;
        this.g = g;
    }

    // =================================================================== properties
    @SuppressWarnings("unchecked")
    static Map<String, Object> map(Map<String, Object> n, String k) {
        Object o = n.get(k);
        return o instanceof Map ? (Map<String, Object>) o : Collections.<String, Object>emptyMap();
    }

    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> kids(Map<String, Object> n) {
        Object o = n.get("viewgroup_items");
        if (!(o instanceof List)) return Collections.emptyList();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object c : (List<Object>) o) if (c instanceof Map) out.add((Map<String, Object>) c);
        return out;
    }

    static String type(Map<String, Object> n) {
        Object t = n.get("internal_type");
        return t == null ? "" : t.toString();
    }

    Object prop(Map<String, Object> n, String key, Object def) {
        Map<String, Object> toggles = map(n, "internal_toggles");
        Map<String, Object> globals = map(n, "internal_globals");
        Map<String, Object> forms = map(n, "internal_formulas");
        Object t = toggles.get(key);
        int tg = t == null ? -1 : (int) Expr.num(t);
        if (globals.containsKey(key) && (tg == 100 || (tg == -1 && !forms.containsKey(key)))) {
            Object v = x.globals.get(String.valueOf(globals.get(key)));
            if (v != null) return v;
        }
        if (forms.containsKey(key) && (tg == 10 || tg == -1)) {
            return x.eval(String.valueOf(forms.get(key)));
        }
        Object v = n.get(key);
        if (v == null) return def;
        if (v instanceof String && ((String) v).indexOf('$') >= 0) return x.eval((String) v);
        return v;
    }

    float num(Map<String, Object> n, String key, float def) {
        Object v = prop(n, key, null);
        if (v == null) return def;
        if (v instanceof Boolean) return (Boolean) v ? 1 : 0;
        double d = Expr.num(v);
        return Double.isNaN(d) ? def : (float) d;
    }

    String str(Map<String, Object> n, String key, String def) {
        Object v = prop(n, key, null);
        if (v == null) return def;
        String s = Expr.str(v).trim();
        return s.isEmpty() ? def : s;
    }

    int color(Map<String, Object> n, String key, int def) {
        Object v = prop(n, key, null);
        if (v == null) return def;
        String s = Expr.str(v).trim();
        if (s.isEmpty()) return def;
        return Expr.color(s);
    }

    // =================================================================== globals
    public void loadGlobals() { loadGlobals(preset.root); }

    /** A Komponent has its own globals: swap them in while measuring/drawing it. */
    java.util.Map<String, Object> enter(Map<String, Object> n) {
        if (!type(n).equals("KomponentModule")) return null;
        java.util.Map<String, Object> saved = new java.util.HashMap<>(x.globals);
        loadGlobals(n);
        return saved;
    }

    void leave(java.util.Map<String, Object> saved) {
        if (saved == null) return;
        x.globals.clear();
        x.globals.putAll(saved);
    }

    @SuppressWarnings("unchecked")
    void loadGlobals(Map<String, Object> owner) {
        Map<String, Object> gl = map(owner, "globals_list");
        List<Map.Entry<String, Object>> list = new ArrayList<>(gl.entrySet());
        Collections.sort(list, (a, b) -> Double.compare(Expr.num(((Map<String, Object>) a.getValue()).get("index")),
                Expr.num(((Map<String, Object>) b.getValue()).get("index"))));
        for (Map.Entry<String, Object> e : list) {
            Map<String, Object> gv = (Map<String, Object>) e.getValue();
            Object v = gv.get("value");
            if (v instanceof Boolean) v = (Boolean) v ? 1.0 : 0.0;
            x.globals.put(e.getKey(), v == null ? "" : v);
        }
        // two passes so a global can use one defined after it
        for (int pass = 0; pass < 2; pass++) {
            for (Map.Entry<String, Object> e : list) {
                Map<String, Object> gv = (Map<String, Object>) e.getValue();
                Object f = gv.get("global_formula");
                Object tg = gv.get("toggles");
                if (f != null && (tg == null || ((int) Expr.num(tg) & 10) == 10 || (int) Expr.num(tg) == 10)) {
                    x.globals.put(e.getKey(), x.eval(f.toString()));
                } else {
                    Object v = gv.get("value");
                    if (v instanceof String && ((String) v).indexOf('$') >= 0) x.globals.put(e.getKey(), x.eval((String) v));
                }
            }
        }
    }

    // =================================================================== layout
    static final class Box {
        Map<String, Object> n;
        float w, h;          // outer size used by the parent (after 90° turns and scale)
        float cw, ch;        // content size before rotation
        float pl, pt, pr, pb;
        float x, y;          // placement inside the parent
    }

    boolean visible(Map<String, Object> n) {
        String v = str(n, "config_visible", "ALWAYS").toUpperCase(Locale.ROOT);
        return !v.equals("REMOVE") && !v.equals("0") && !v.equals("FALSE") && !v.equals("HIDDEN") && !v.startsWith("REMOVE");
    }

    boolean hidden(Map<String, Object> n) {
        String v = str(n, "config_visible", "ALWAYS").toUpperCase(Locale.ROOT);
        return v.equals("NEVER") || v.equals("INVISIBLE");
    }

    String rotPrefix(String t) {
        switch (t) {
            case "ShapeModule": return "shape_rotate_";
            case "TextModule": case "CurvedTextModule": return "text_rotate_";
            case "FontIconModule": return "icon_rotate_";
            case "ProgressModule": return "progress_rotate_";
            case "BitmapModule": return "bitmap_rotate_";
            default: return "config_rotate_";
        }
    }

    float angle(Map<String, Object> n) {
        String pre = rotPrefix(type(n));
        String mode = str(n, pre + "mode", "NONE").toUpperCase(Locale.ROOT);
        float off = num(n, pre + "offset", 0);
        Calendar c = x.data.now();
        float h = c.get(Calendar.HOUR), m = c.get(Calendar.MINUTE), s = c.get(Calendar.SECOND);
        switch (mode) {
            case "NONE": return 0;
            case "MANUAL": return off;
            case "DEG90": return 90;
            case "DEG180": return 180;
            case "DEG270": return 270;
            case "CLOCK_HOUR": return h * 30 + off;
            case "CLOCK_HOUR_SMOOTH": return h * 30 + m / 2f + off;
            case "CLOCK_HOUR24": return c.get(Calendar.HOUR_OF_DAY) * 15 + off;
            case "CLOCK_HOUR24_SMOOTH": return c.get(Calendar.HOUR_OF_DAY) * 15 + m / 4f + off;
            case "CLOCK_MINUTE": return m * 6 + off;
            case "CLOCK_MINUTE_SMOOTH": return m * 6 + s / 10f + off;
            case "CLOCK_SECOND": return s * 6 + off;
            case "INVERTED_CLOCK_HOUR": return -(h * 30) + off;
            case "INVERTED_CLOCK_MINUTE": return -(m * 6) + off;
        }
        return 0;
    }

    boolean quarterTurn(Map<String, Object> n) {
        String mode = str(n, rotPrefix(type(n)) + "mode", "NONE").toUpperCase(Locale.ROOT);
        return mode.equals("DEG90") || mode.equals("DEG270");
    }

    String flip(Map<String, Object> n) {
        String mode = str(n, rotPrefix(type(n)) + "mode", "NONE").toUpperCase(Locale.ROOT);
        return mode.equals("FLIP_X") || mode.equals("FLIP_Y") ? mode : null;
    }

    Box measure(Map<String, Object> n) {
        Box b = new Box();
        b.n = n;
        float[] s = contentSize(n);
        b.cw = s[0];
        b.ch = s[1];
        if (quarterTurn(n)) { b.w = b.ch; b.h = b.cw; } else { b.w = b.cw; b.h = b.ch; }
        b.pl = num(n, "position_padding_left", 0);
        b.pt = num(n, "position_padding_top", 0);
        b.pr = num(n, "position_padding_right", 0);
        b.pb = num(n, "position_padding_bottom", 0);
        return b;
    }

    float groupScale(Map<String, Object> n) {
        float s = num(n, "config_scale_value", 100) / 100f;
        return s > 0 ? s : 1;
    }

    float[] contentSize(Map<String, Object> n) {
        String t = type(n);
        switch (t) {
            case "ShapeModule": {
                String kind = str(n, "shape_type", "RECT").toUpperCase(Locale.ROOT);
                float w = num(n, "shape_width", 20);
                boolean square = kind.equals("CIRCLE") || kind.equals("EXAGON") || kind.equals("SQUIRCLE") || kind.equals("ARC") || kind.equals("SLICE");
                float h = square ? w : num(n, "shape_height", w);
                if (kind.equals("ARC")) {
                    // an arc's box is only as tall as the arc itself (it is centred on the top of its circle)
                    double half = Math.toRadians(Math.min(360, Math.abs(num(n, "shape_angle", 90))) / 2);
                    h = (float) (w / 2 * (1 - Math.cos(half)));
                }
                return new float[]{Math.max(0, w), Math.max(0, h)};
            }
            case "TextModule": case "CurvedTextModule": {
                Text tx = text(n);
                return new float[]{tx.w, tx.h};
            }
            case "FontIconModule": {
                float s = num(n, "icon_size", 20);
                return new float[]{s, s};
            }
            case "BitmapModule": {
                float w = num(n, "bitmap_width", 100);
                Gfx.Image im = bitmap(n);
                float h;
                if (n.containsKey("bitmap_height") || map(n, "internal_formulas").containsKey("bitmap_height")) h = num(n, "bitmap_height", w);
                else if (im != null && im.width() > 0) h = w * im.height() / im.width();
                else h = w;
                return new float[]{w, h};
            }
            case "ProgressModule": return progressSize(n);
            case "StackLayerModule": case "OverlapLayerModule": case "KomponentModule": {
                java.util.Map<String, Object> saved = enter(n);
                Group gr = layout(n, -1, -1);
                float sc = groupScale(n);
                leave(saved);
                return new float[]{gr.w * sc, gr.h * sc};
            }
        }
        return new float[]{0, 0};
    }

    static final class Group {
        float w, h;
        final List<Box> items = new ArrayList<>();
    }

    Group layout(Map<String, Object> n, float forcedW, float forcedH) {
        Group gr = new Group();
        for (Map<String, Object> c : kids(n)) {
            if (!visible(c)) continue;
            gr.items.add(measure(c));
        }
        String t = type(n);
        String mode = t.equals("StackLayerModule") ? str(n, "config_stacking", "VERTICAL_LEFT").toUpperCase(Locale.ROOT) : "";
        float margin = num(n, "config_margin", 0);
        if (mode.startsWith("VERTICAL") || mode.startsWith("HORIZONTAL")) {
            boolean vertical = mode.startsWith("VERTICAL");
            String align = mode.contains("_") ? mode.substring(mode.indexOf('_') + 1) : "CENTER";
            int cnt = gr.items.size();
            if (vertical) {
                float W = 0, H = 0;
                for (Box b : gr.items) { W = Math.max(W, b.w + b.pl + b.pr); H += b.h + b.pt + b.pb; }
                H += margin * Math.max(0, cnt - 1);
                float y = 0;
                for (Box b : gr.items) {
                    if (align.equals("LEFT")) b.x = b.pl;
                    else if (align.equals("RIGHT")) b.x = W - b.w - b.pr;
                    else b.x = (W - b.w) / 2 + (b.pl - b.pr) / 2;
                    b.y = y + b.pt;
                    y += b.h + b.pt + b.pb + margin;
                }
                gr.w = W;
                gr.h = H;
            } else {
                float W = 0, H = 0;
                for (Box b : gr.items) { H = Math.max(H, b.h + b.pt + b.pb); W += b.w + b.pl + b.pr; }
                W += margin * Math.max(0, cnt - 1);
                float xx = 0;
                for (Box b : gr.items) {
                    if (align.equals("TOP")) b.y = b.pt;
                    else if (align.equals("BOTTOM")) b.y = H - b.h - b.pb;
                    else b.y = (H - b.h) / 2 + (b.pt - b.pb) / 2;
                    b.x = xx + b.pl;
                    xx += b.w + b.pl + b.pr + margin;
                }
                gr.w = W;
                gr.h = H;
            }
            return gr;
        }
        float W = 0, H = 0;
        for (Box b : gr.items) { W = Math.max(W, b.w + b.pl + b.pr); H = Math.max(H, b.h + b.pt + b.pb); }
        if (forcedW >= 0) { W = forcedW; H = forcedH; }
        for (Box b : gr.items) {
            String a = str(b.n, "position_anchor", "CENTER").toUpperCase(Locale.ROOT);
            if (a.contains("LEFT")) b.x = b.pl;
            else if (a.contains("RIGHT")) b.x = W - b.w - b.pr;
            else b.x = (W - b.w) / 2 + (b.pl - b.pr) / 2;
            if (a.startsWith("TOP")) b.y = b.pt;
            else if (a.startsWith("BOTTOM")) b.y = H - b.h - b.pb;
            else b.y = (H - b.h) / 2 + (b.pt - b.pb) / 2;
        }
        gr.w = W;
        gr.h = H;
        return gr;
    }

    // =================================================================== render
    /** Draws the preset into a widget of rw x rh units. */
    public void render(float rw, float rh) {
        hits.clear();
        rootW = rw;
        rootH = rh;
        x.locals.clear();
        float sc = groupScale(preset.root);
        // Presets are made for one widget size; shrink the design when the widget is smaller than it.
        Group natural = layout(preset.root, -1, -1);
        if (natural.w * sc > rw + 0.5f || natural.h * sc > rh + 0.5f) {
            sc *= Math.min(rw / (natural.w * sc), rh / (natural.h * sc));
        }
        g.save();
        g.scale(sc, sc, 0, 0);
        Group gr = layout(preset.root, rw / sc, rh / sc);
        drawChildren(gr, 0, 0, sc);
        g.restore();
        Object ev = preset.root.get("internal_events");
        if (ev instanceof List && !((List<?>) ev).isEmpty()) {
            @SuppressWarnings("unchecked") List<Object> l = (List<Object>) ev;
            hits.add(0, new Hit(0, 0, rw, rh, l));
        }
    }

    void drawChildren(Group gr, float ax, float ay, float sc) {
        List<Box> items = gr.items;
        for (int i = 0; i < items.size(); i++) {
            Box b = items.get(i);
            String mask = type(b.n).equals("ShapeModule") ? str(b.n, "fx_mask", "NONE").toUpperCase(Locale.ROOT) : "NONE";
            if (mask.startsWith("CLIP") && i + 1 < items.size()) {
                boolean all = mask.equals("CLIP_ALL");
                g.beginLayer(Gfx.OVER, 1);
                drawItem(b, ax, ay, sc, true);
                g.beginLayer(Gfx.SRC_IN, 1);
                // CLIP_NEXT clips the next item that is actually drawn (hidden ones are skipped)
                int end = i + 2;
                if (all) end = items.size();
                else while (end < items.size() && hidden(items.get(end - 1).n)) end++;
                for (int j = i + 1; j < end; j++) drawItem(items.get(j), ax, ay, sc, false);
                g.endLayer();
                g.endLayer();
                i = end - 1;
                continue;
            }
            if (mask.startsWith("CLIP")) continue;
            drawItem(b, ax, ay, sc, false);
        }
    }

    void drawItem(Box b, float ax, float ay, float sc, boolean asMask) {
        Map<String, Object> n = b.n;
        if (hidden(n)) return;
        String t = type(n);
        float ox = num(n, "position_offset_x", 0), oy = num(n, "position_offset_y", 0);
        float bx = b.x + ox, by = b.y + oy;
        float ang = angle(n);
        String fl = flip(n);
        g.save();
        g.translate(bx, by);
        g.translate(b.w / 2, b.h / 2);
        if (ang != 0) g.rotate(ang, 0, 0);
        if (fl != null) g.scale(fl.equals("FLIP_X") ? -1 : 1, fl.equals("FLIP_X") ? 1 : -1, 0, 0);
        g.translate(-b.cw / 2, -b.ch / 2);

        Object ev = n.get("internal_events");
        if (ev instanceof List && !((List<?>) ev).isEmpty()) {
            @SuppressWarnings("unchecked") List<Object> l = (List<Object>) ev;
            hits.add(new Hit((ax + bx) * sc, (ay + by) * sc, b.w * sc, b.h * sc, l));
        }

        float alpha = num(n, "config_alpha", 100) / 100f;
        switch (t) {
            case "StackLayerModule": case "OverlapLayerModule": case "KomponentModule": {
                java.util.Map<String, Object> saved = enter(n);
                float gs = groupScale(n);
                Group gr = layout(n, -1, -1);
                boolean layer = alpha < 0.999f || needsLayer(gr);
                if (layer) g.beginLayer(Gfx.OVER, Math.max(0, Math.min(1, alpha)));
                g.save();
                g.scale(gs, gs, 0, 0);
                drawChildren(gr, ax + bx, ay + by, sc * gs);
                g.restore();
                if (layer) g.endLayer();
                leave(saved);
                break;
            }
            case "ShapeModule": drawShape(n, b.cw, b.ch, asMask); break;
            case "TextModule": case "CurvedTextModule": drawText(n, b.cw, b.ch); break;
            case "FontIconModule": drawIcon(n, b.cw); break;
            case "BitmapModule": drawBitmap(n, b.cw, b.ch); break;
            case "ProgressModule": drawProgress(n, b.cw, b.ch); break;
        }
        g.restore();
    }

    boolean needsLayer(Group gr) {
        for (Box b : gr.items) {
            String pm = str(b.n, "paint_mode", "NORMAL").toUpperCase(Locale.ROOT);
            if (!pm.equals("NORMAL")) return true;
        }
        return false;
    }

    int paintMode(Map<String, Object> n) {
        switch (str(n, "paint_mode", "NORMAL").toUpperCase(Locale.ROOT)) {
            case "CLEAR": return Gfx.CLEAR;
            case "MULTIPLY": return Gfx.MULTIPLY;
            case "LIGHTEN": return Gfx.LIGHTEN;
            case "DARKEN": return Gfx.DARKEN;
            case "SCREEN": return Gfx.SCREEN;
        }
        return Gfx.OVER;
    }

    void shadow(Map<String, Object> n, Gfx.Paint p) {
        String fx = str(n, "fx_shadow", "NONE").toUpperCase(Locale.ROOT);
        if (!fx.equals("OUTER")) return;
        p.shadowColor = color(n, "fx_shadow_color", 0x80000000);
        p.shadowRadius = Math.max(0.5f, num(n, "fx_shadow_blur", 5));
        float dist = num(n, "fx_shadow_distance", 5), dir = num(n, "fx_shadow_direction", 45);
        p.shadowDx = (float) (dist * Math.cos(Math.toRadians(dir)));
        p.shadowDy = (float) (dist * Math.sin(Math.toRadians(dir)));
    }

    // ------------------------------------------------------------------- shapes
    Gfx.Path shapePath(String kind, float w, float h, Map<String, Object> n) {
        Gfx.Path p = new Gfx.Path();
        switch (kind) {
            case "CIRCLE": case "OVAL": return p.oval(0, 0, w, h);
            case "TRIANGLE": return p.move(w / 2, 0).line(w, h).line(0, h).close();
            case "RTRIANGLE": return p.move(0, 0).line(w, h).line(0, h).close();
            case "EXAGON": {
                for (int i = 0; i < 6; i++) {
                    double a = Math.toRadians(60 * i - 90);
                    float px = (float) (w / 2 + w / 2 * Math.cos(a)), py = (float) (h / 2 + h / 2 * Math.sin(a));
                    if (i == 0) p.move(px, py); else p.line(px, py);
                }
                return p.close();
            }
            case "SLICE": {
                float sweep = num(n, "shape_angle", 90);
                p.move(w / 2, h / 2);
                p.arc(0, 0, w, h, -90, sweep);
                return p.close();
            }
            case "ARC": {
                // the arc is centred on the top of the circle
                float sweep = num(n, "shape_angle", 90);
                return p.arc(0, 0, w, w, -90 - sweep / 2, sweep);
            }
            case "PATH": return Svg.path(str(n, "shape_path", ""), w, h);
            case "SQUIRCLE": return p.roundRect(0, 0, w, h, Math.min(w, h) * 0.3f);
            default: {
                float r = num(n, "shape_corners", 0);
                return p.roundRect(0, 0, w, h, r);
            }
        }
    }

    void drawShape(Map<String, Object> n, float w, float h, boolean asMask) {
        if (w <= 0 || h <= 0) return;
        String kind = str(n, "shape_type", "RECT").toUpperCase(Locale.ROOT);
        Gfx.Paint p = new Gfx.Paint();
        p.color = color(n, "paint_color", 0xFFFFFFFF);
        boolean stroke = str(n, "paint_style", "FILL").toUpperCase(Locale.ROOT).equals("STROKE") || kind.equals("ARC");
        if (stroke) p.stroke = Math.max(0.1f, kind.equals("ARC") ? num(n, "shape_height", num(n, "paint_stroke", 2))
                : num(n, "paint_stroke", 2));
        if (asMask) {
            p.color = 0xFFFFFFFF;
            g.draw(shapePath(kind, w, h, n), p);
            return;
        }
        p.mode = paintMode(n);
        shadow(n, p);
        String grad = str(n, "fx_gradient", "NONE").toUpperCase(Locale.ROOT);
        Gfx.Path path = shapePath(kind, w, h, n);
        if (grad.equals("BITMAP")) {
            Object src = prop(n, "fx_gradient_bitmap", null);
            Gfx.Image im = src instanceof Gfx.Image ? (Gfx.Image) src : preset.image(g, Expr.str(src));
            if (im != null) {
                p.image = im;
                p.stroke = 0;
                String filter = str(n, "fx_bitmap_filter", "NONE").toUpperCase(Locale.ROOT);
                if (filter.equals("BW")) p.bw = true;
                if (filter.equals("COLORIZE")) p.tint = color(n, "fx_bitmap_filter_color", 0);
                float dim = num(n, "fx_bitmap_dim", 0);
                g.draw(path, p);
                if (dim > 0) {
                    Gfx.Paint d = new Gfx.Paint();
                    d.color = ((int) (Math.min(100, dim) * 2.55f) << 24);
                    g.draw(path, d);
                }
                return;
            }
        } else if (!grad.equals("NONE")) {
            p.color2 = color(n, "fx_gradient_color", 0x00000000);
            float off = num(n, "fx_gradient_offset", 50) / 100f;
            float gw = num(n, "fx_gradient_width", 100) / 100f;
            switch (grad) {
                case "HORIZONTAL":
                    p.gradient = Gfx.GRAD_LINEAR;
                    p.gx0 = w * (off - gw / 2); p.gx1 = w * (off + gw / 2); p.gy0 = p.gy1 = 0;
                    break;
                case "VERTICAL":
                    p.gradient = Gfx.GRAD_LINEAR;
                    p.gy0 = h * (off - gw / 2); p.gy1 = h * (off + gw / 2); p.gx0 = p.gx1 = 0;
                    break;
                case "RADIAL":
                    p.gradient = Gfx.GRAD_RADIAL;
                    p.gx0 = w * num(n, "fx_gradient_offset_x", 50) / 100f;
                    p.gy0 = h * num(n, "fx_gradient_offset_y", 50) / 100f;
                    p.gx1 = Math.max(1, Math.max(w, h) / 2 * gw * 2 * off);
                    break;
                case "SWEEP":
                    p.gradient = Gfx.GRAD_SWEEP;
                    p.gx0 = w / 2; p.gy0 = h / 2;
                    break;
            }
        }
        g.draw(path, p);
    }

    // ------------------------------------------------------------------- text
    static final class Text {
        String[] lines;
        Gfx.Font font;
        float size, w, h, asc, desc, lineH;
    }

    Gfx.Font fontFor(Map<String, Object> n, String key) {
        String fam = str(n, key, "");
        Gfx.Font f = fam.isEmpty() ? null : preset.font(g, fam);
        return f != null ? f : defaultFont;
    }

    Text text(Map<String, Object> n) {
        Text t = new Text();
        String s = Expr.str(prop(n, "text_expression", ""));
        t.font = fontFor(n, "text_family");
        t.size = Math.max(0.5f, num(n, "text_size", 20));
        String sizeType = str(n, "text_size_type", "FIXED_SIZE").toUpperCase(Locale.ROOT);
        float tw = num(n, "text_width", 0);
        int maxLines = (int) num(n, "text_lines", 0);
        List<String> lines = new ArrayList<>();
        for (String l : s.split("\n", -1)) lines.add(l);
        if (sizeType.equals("FIXED_WIDTH") && tw > 0) {
            float widest = 0;
            for (String l : lines) widest = Math.max(widest, g.textWidth(l, t.font, t.size));
            if (widest > 0) t.size = t.size * tw / widest;
        } else if (tw > 0) {
            List<String> wrapped = new ArrayList<>();
            for (String l : lines) wrap(l, t.font, t.size, tw, wrapped);
            lines = wrapped;
        }
        if (maxLines > 0 && lines.size() > maxLines) {
            List<String> cut = new ArrayList<>(lines.subList(0, maxLines));
            String last = cut.get(maxLines - 1);
            cut.set(maxLines - 1, last.isEmpty() ? "…" : last + "…");
            lines = cut;
        }
        float[] m = g.metrics(t.font, t.size);
        t.asc = m[0];
        t.desc = m[1];
        t.lineH = t.asc + t.desc;
        float w = 0;
        for (String l : lines) w = Math.max(w, g.textWidth(l, t.font, t.size));
        t.lines = lines.toArray(new String[0]);
        t.w = tw > 0 && !sizeType.equals("FIXED_WIDTH") ? tw : w;
        t.h = t.lineH * Math.max(1, t.lines.length);
        if (s.isEmpty()) t.w = 0;
        return t;
    }

    void wrap(String line, Gfx.Font f, float size, float width, List<String> out) {
        if (g.textWidth(line, f, size) <= width) { out.add(line); return; }
        StringBuilder cur = new StringBuilder();
        for (String word : line.split(" ")) {
            String trial = cur.length() == 0 ? word : cur + " " + word;
            if (g.textWidth(trial, f, size) <= width || cur.length() == 0) {
                cur.setLength(0);
                cur.append(trial);
            } else {
                out.add(cur.toString());
                cur.setLength(0);
                cur.append(word);
            }
        }
        out.add(cur.toString());
    }

    void drawText(Map<String, Object> n, float w, float h) {
        Text t = text(n);
        Gfx.Paint p = new Gfx.Paint();
        p.color = color(n, "paint_color", 0xFFFFFFFF);
        p.mode = paintMode(n);
        shadow(n, p);
        String align = str(n, "text_align", "LEFT").toUpperCase(Locale.ROOT);
        float y = t.asc;
        for (String l : t.lines) {
            float lw = g.textWidth(l, t.font, t.size);
            float lx = align.equals("CENTER") ? (w - lw) / 2 : align.equals("RIGHT") ? w - lw : 0;
            g.text(l, lx, y, t.font, t.size, p);
            y += t.lineH;
        }
    }

    // ------------------------------------------------------------------- icons
    void drawIcon(Map<String, Object> n, float size) {
        String name = str(n, "icon_icon", "");
        if (name.isEmpty()) return;
        String set = str(n, "icon_set", "");
        Gfx.Font f = null;
        int code = -1;
        if (!set.isEmpty()) {
            f = preset.font(g, set);
            code = preset.iconCode(set, name);
        }
        if ((f == null || code < 0) && Preset.defaultIcons != null) {
            f = Preset.defaultIcons.font(g, "icons/material.ttf");
            code = Preset.defaultIcons.iconCode("icons/material.ttf", name);
        }
        if (f == null || code < 0) return;
        Gfx.Paint p = new Gfx.Paint();
        p.color = color(n, "paint_color", 0xFFFFFFFF);
        p.mode = paintMode(n);
        shadow(n, p);
        String glyph = new String(Character.toChars(code));
        float gw = g.textWidth(glyph, f, size);
        float[] m = g.metrics(f, size);
        // IcoMoon glyphs sit on the baseline with the em box = size
        float baseline = size / 2 + (m[0] - m[1]) / 2;
        g.text(glyph, (size - gw) / 2, baseline, f, size, p);
    }

    // ------------------------------------------------------------------- bitmaps
    Gfx.Image bitmap(Map<String, Object> n) {
        Object src = prop(n, "bitmap_bitmap", null);
        if (src instanceof Gfx.Image) return (Gfx.Image) src;
        String s = Expr.str(src);
        if (s.isEmpty()) {
            Object svg = prop(n, "bitmap_svg", null);
            if (svg instanceof Gfx.Image) return (Gfx.Image) svg;
            return null;
        }
        return preset.image(g, s);
    }

    void drawBitmap(Map<String, Object> n, float w, float h) {
        Gfx.Image im = bitmap(n);
        if (im == null || w <= 0 || h <= 0) return;
        Gfx.Paint p = new Gfx.Paint();
        String filter = str(n, "bitmap_filter", "NONE").toUpperCase(Locale.ROOT);
        if (filter.equals("BW")) p.bw = true;
        if (filter.equals("COLORIZE")) p.tint = color(n, "bitmap_filter_color", 0);
        p.alpha = num(n, "bitmap_alpha", 100) / 100f;
        g.image(im, 0, 0, w, h, p);
    }

    // ------------------------------------------------------------------- progress
    float progressValue(Map<String, Object> n) {
        String src = str(n, "progress_progress", "CUSTOM").toUpperCase(Locale.ROOT);
        float max = num(n, "progress_max", 100), min = num(n, "progress_min", 0);
        float lvl;
        switch (src) {
            case "MUSIC": lvl = (float) Expr.num(x.data.get("mi", "percent", Collections.emptyList())); max = 100; min = 0; break;
            case "BATTERY": lvl = (float) Expr.num(x.data.get("bi", "level", Collections.emptyList())); max = 100; min = 0; break;
            case "MUSIC_VOLUME": lvl = (float) Expr.num(x.data.get("si", "volmusic", Collections.emptyList())); max = 100; min = 0; break;
            case "HOURS": lvl = x.data.now().get(Calendar.HOUR); max = 12; min = 0; break;
            case "MINUTES": lvl = x.data.now().get(Calendar.MINUTE); max = 60; min = 0; break;
            case "SECONDS": lvl = x.data.now().get(Calendar.SECOND); max = 60; min = 0; break;
            default: lvl = num(n, "progress_level", 50);
        }
        if (Float.isNaN(lvl)) lvl = 0;
        float f = max > min ? (lvl - min) / (max - min) : 0;
        return Math.max(0, Math.min(1, f));
    }

    float[] progressSize(Map<String, Object> n) {
        String style = str(n, "style_style", "FLAT").toUpperCase(Locale.ROOT);
        float size = num(n, "style_size", 100);
        if (style.equals("CIRCLE") || style.equals("ARC")) return new float[]{size, size};
        return new float[]{size, shapeThickness(n, size)};
    }

    /** Thickness of a flat bar, or of each shape in SHAPES mode. */
    float shapeThickness(Map<String, Object> n, float size) {
        boolean shapes = str(n, "progress_mode", "NORMAL").toUpperCase(Locale.ROOT).equals("SHAPES");
        boolean hasH = n.containsKey("style_height") || map(n, "internal_formulas").containsKey("style_height");
        if (shapes && !hasH) {
            // round dots: as thick as they are long
            String style = str(n, "style_style", "FLAT").toUpperCase(Locale.ROOT);
            int count = Math.max(1, (int) num(n, "progress_count", 100));
            float slot = style.equals("CIRCLE") ? (float) (Math.PI * size / count) : size / count;
            return slot * num(n, "style_width", 50) / 100f;
        }
        return num(n, "style_height", 10);
    }

    void drawProgress(Map<String, Object> n, float w, float h) {
        String style = str(n, "style_style", "FLAT").toUpperCase(Locale.ROOT);
        String mode = str(n, "progress_mode", "NORMAL").toUpperCase(Locale.ROOT);
        float lvl = progressValue(n);
        int fg = color(n, "color_fgcolor", 0xFFFFFFFF);
        int bgc = color(n, "color_bgcolor", 0x66FFFFFF);
        boolean clearBg = str(n, "color_mode", "NORMAL").toUpperCase(Locale.ROOT).equals("CLEAR");
        float th = num(n, "style_height", 10);
        boolean circle = style.equals("CIRCLE") || style.equals("ARC");
        if (mode.equals("SHAPES")) {
            // KWGT: `count` slots along the line or circle; each shape is style_width % of its slot long
            // and style_height thick. Filled shapes use the foreground colour.
            int count = Math.max(1, (int) num(n, "progress_count", 100));
            String shape = str(n, "style_shape", "CIRCLE").toUpperCase(Locale.ROOT);
            float size = circle ? w : w;
            float slot = circle ? (float) (Math.PI * size / count) : size / count;
            float len = slot * num(n, "style_width", 50) / 100f;
            float thick = shapeThickness(n, size);
            int on = Math.round(lvl * count);
            for (int i = 0; i < count; i++) {
                boolean filled = i < on;
                if (!filled && clearBg) continue;
                Gfx.Paint p = new Gfx.Paint();
                p.color = filled ? fg : bgc;
                Gfx.Path path = new Gfx.Path();
                if (circle) {
                    g.save();
                    g.translate(w / 2, h / 2);
                    g.rotate(360f * i / count, 0, 0);
                    float r = w / 2;
                    if (shape.equals("RECT")) path.roundRect(-len / 2, -r, len, thick, 0);
                    else path.oval(-len / 2, -r, len, thick);
                    g.draw(path, p);
                    g.restore();
                } else {
                    float cx = slot * (i + 0.5f);
                    if (shape.equals("RECT")) path.roundRect(cx - len / 2, (h - thick) / 2, len, thick, 0);
                    else path.oval(cx - len / 2, (h - thick) / 2, len, thick);
                    g.draw(path, p);
                }
            }
            return;
        }
        if (circle) {
            float sweepAll = style.equals("ARC") ? 270 : 360;
            float start = style.equals("ARC") ? 135 : -90;
            float inset = th / 2;
            Gfx.Paint bp = new Gfx.Paint();
            bp.color = bgc;
            bp.stroke = th;
            if (!clearBg) g.draw(new Gfx.Path().arc(inset, inset, w - inset, h - inset, start, sweepAll), bp);
            Gfx.Paint fp = new Gfx.Paint();
            fp.color = fg;
            fp.stroke = th;
            if (lvl > 0) g.draw(new Gfx.Path().arc(inset, inset, w - inset, h - inset, start, sweepAll * lvl), fp);
            return;
        }
        Gfx.Paint bp = new Gfx.Paint();
        bp.color = bgc;
        if (!clearBg) g.draw(new Gfx.Path().roundRect(0, 0, w, h, 0), bp);
        Gfx.Paint fp = new Gfx.Paint();
        fp.color = fg;
        if (lvl > 0) g.draw(new Gfx.Path().roundRect(0, 0, w * lvl, h, 0), fp);
    }
}
