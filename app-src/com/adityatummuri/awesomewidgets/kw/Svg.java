package com.adityatummuri.awesomewidgets.kw;

/** SVG path data → Gfx.Path. KWGT path shapes use a 0..100 box that is stretched to the shape size. */
final class Svg {
    private Svg() {}

    static Gfx.Path path(String d, float w, float h) {
        Gfx.Path p = new Gfx.Path();
        if (d == null) return p;
        float sx = w / 100f, sy = h / 100f;
        Scanner s = new Scanner(d);
        char cmd = 'M';
        float cx = 0, cy = 0, startX = 0, startY = 0, lcx = 0, lcy = 0;
        while (s.more()) {
            if (s.isCmd()) cmd = s.cmd();
            boolean rel = Character.isLowerCase(cmd);
            float ox = rel ? cx : 0, oy = rel ? cy : 0;
            switch (Character.toUpperCase(cmd)) {
                case 'M': {
                    cx = ox + s.num(); cy = oy + s.num();
                    p.move(cx * sx, cy * sy);
                    startX = cx; startY = cy;
                    cmd = rel ? 'l' : 'L';
                    lcx = cx; lcy = cy;
                    break;
                }
                case 'L': cx = ox + s.num(); cy = oy + s.num(); p.line(cx * sx, cy * sy); lcx = cx; lcy = cy; break;
                case 'H': cx = ox + s.num(); p.line(cx * sx, cy * sy); lcx = cx; lcy = cy; break;
                case 'V': cy = oy + s.num(); p.line(cx * sx, cy * sy); lcx = cx; lcy = cy; break;
                case 'C': {
                    float x1 = ox + s.num(), y1 = oy + s.num(), x2 = ox + s.num(), y2 = oy + s.num();
                    cx = ox + s.num(); cy = oy + s.num();
                    p.cubic(x1 * sx, y1 * sy, x2 * sx, y2 * sy, cx * sx, cy * sy);
                    lcx = x2; lcy = y2;
                    break;
                }
                case 'S': {
                    float x1 = 2 * cx - lcx, y1 = 2 * cy - lcy;
                    float x2 = ox + s.num(), y2 = oy + s.num();
                    cx = ox + s.num(); cy = oy + s.num();
                    p.cubic(x1 * sx, y1 * sy, x2 * sx, y2 * sy, cx * sx, cy * sy);
                    lcx = x2; lcy = y2;
                    break;
                }
                case 'Q': {
                    float x1 = ox + s.num(), y1 = oy + s.num();
                    cx = ox + s.num(); cy = oy + s.num();
                    p.quad(x1 * sx, y1 * sy, cx * sx, cy * sy);
                    lcx = x1; lcy = y1;
                    break;
                }
                case 'T': {
                    float x1 = 2 * cx - lcx, y1 = 2 * cy - lcy;
                    cx = ox + s.num(); cy = oy + s.num();
                    p.quad(x1 * sx, y1 * sy, cx * sx, cy * sy);
                    lcx = x1; lcy = y1;
                    break;
                }
                case 'A': {
                    // approximate an elliptical arc with a straight segment to its end point
                    s.num(); s.num(); s.num(); s.num(); s.num();
                    cx = ox + s.num(); cy = oy + s.num();
                    p.line(cx * sx, cy * sy);
                    lcx = cx; lcy = cy;
                    break;
                }
                case 'Z': p.close(); cx = startX; cy = startY; lcx = cx; lcy = cy; cmd = 0; break;
                default: return p;
            }
            if (cmd == 0 && s.more() && !s.isCmd()) return p;
        }
        return p;
    }

    static final class Scanner {
        final String s;
        int i;
        Scanner(String s) { this.s = s; }

        void skip() {
            while (i < s.length() && (Character.isWhitespace(s.charAt(i)) || s.charAt(i) == ',')) i++;
        }

        boolean more() { skip(); return i < s.length(); }

        boolean isCmd() {
            skip();
            if (i >= s.length()) return false;
            char c = s.charAt(i);
            return Character.isLetter(c) && c != 'e' && c != 'E';
        }

        char cmd() { skip(); return s.charAt(i++); }

        float num() {
            skip();
            int st = i;
            if (i < s.length() && (s.charAt(i) == '-' || s.charAt(i) == '+')) i++;
            boolean dot = false;
            while (i < s.length()) {
                char c = s.charAt(i);
                if (Character.isDigit(c)) { i++; continue; }
                if (c == '.' && !dot) { dot = true; i++; continue; }
                if ((c == 'e' || c == 'E') && i + 1 < s.length()) {
                    i++;
                    if (s.charAt(i) == '-' || s.charAt(i) == '+') i++;
                    continue;
                }
                break;
            }
            if (st == i) { i++; return 0; }
            try { return Float.parseFloat(s.substring(st, i)); } catch (NumberFormatException e) { return 0; }
        }
    }
}
