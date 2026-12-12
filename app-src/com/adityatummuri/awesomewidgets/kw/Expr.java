package com.adityatummuri.awesomewidgets.kw;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Evaluates KWGT text: literal text with $formula$ parts. Never throws: anything it does not
 * understand becomes an empty string, so a widget always draws.
 */
public final class Expr {

    /** Device values (battery, music, weather...). Return null when unknown. */
    public interface Data {
        Object get(String fn, String key, List<Object> args);
        Calendar now();
    }

    /** A point in time, from si(boot) and similar. */
    public static final class When {
        public final long millis;
        public When(long millis) { this.millis = millis; }
    }

    final Data data;
    public final Map<String, Object> globals = new HashMap<>();
    final Map<String, Object> locals = new HashMap<>();
    private final Map<String, Node> cache = new HashMap<>();

    public Expr(Data data) { this.data = data; }

    // ------------------------------------------------------------------ public api
    public Object eval(String src) {
        if (src == null) return "";
        if (src.indexOf('$') < 0) return src;
        List<Object> out = new ArrayList<>();
        int i = 0;
        StringBuilder lit = new StringBuilder();
        while (i < src.length()) {
            int a = src.indexOf('$', i);
            if (a < 0) { lit.append(src.substring(i)); break; }
            int b = src.indexOf('$', a + 1);
            if (b < 0) { lit.append(src.substring(i)); break; }
            lit.append(src, i, a);
            out.add(lit.toString());
            lit.setLength(0);
            out.add(run(src.substring(a + 1, b)));
            i = b + 1;
        }
        out.add(lit.toString());
        if (out.size() == 3 && "".equals(out.get(0)) && "".equals(out.get(2))) return out.get(1);
        StringBuilder sb = new StringBuilder();
        for (Object o : out) sb.append(str(o));
        return sb.toString();
    }

    public String text(String src) { return str(eval(src)); }

    Object run(String formula) {
        String f = formula.trim();
        if (f.isEmpty()) return "";
        Node n = cache.get(f);
        if (n == null) {
            try {
                Parser p = new Parser(tokenize(f), f);
                n = p.expr();
            } catch (RuntimeException e) {
                n = new Lit("");
            }
            cache.put(f, n);
        }
        try {
            return n.ev(this);
        } catch (RuntimeException e) {
            return "";
        }
    }

    // ------------------------------------------------------------------ values
    public static String str(Object v) {
        if (v == null) return "";
        if (v instanceof Double) {
            double d = (Double) v;
            if (Double.isNaN(d) || Double.isInfinite(d)) return "0";
            if (d == Math.rint(d) && Math.abs(d) < 1e15) return Long.toString((long) d);
            String s = new BigDecimal(d).round(new java.math.MathContext(7)).stripTrailingZeros().toPlainString();
            return s;
        }
        if (v instanceof When) {
            return new SimpleDateFormat("H:mm", Locale.getDefault()).format(((When) v).millis);
        }
        return v.toString();
    }

    public static double num(Object v) {
        if (v instanceof Double) return (Double) v;
        if (v instanceof When) return ((When) v).millis / 1000.0;
        if (v == null) return 0;
        String s = v.toString().trim();
        if (s.isEmpty()) return 0;
        try { return Double.parseDouble(s); } catch (NumberFormatException e) { return Double.NaN; }
    }

    static boolean isNum(Object v) {
        if (v instanceof Double) return true;
        if (v instanceof String) {
            String s = ((String) v).trim();
            if (s.isEmpty()) return false;
            try { Double.parseDouble(s); return true; } catch (NumberFormatException e) { return false; }
        }
        return false;
    }

    static boolean truthy(Object v) {
        if (v instanceof Double) return (Double) v != 0;
        String s = str(v).trim();
        return !(s.isEmpty() || s.equals("0") || s.equalsIgnoreCase("false"));
    }

    // ------------------------------------------------------------------ tokenizer
    static final class Tok {
        final char kind; // s string, o operator, w word
        final String v;
        int start, end;
        Tok(char kind, String v) { this.kind = kind; this.v = v; }
    }

    static List<Tok> tokenize(String src) {
        List<Tok> out = new ArrayList<>();
        int i = 0, n = src.length();
        while (i < n) {
            char c = src.charAt(i);
            if (Character.isWhitespace(c)) { i++; continue; }
            if (c == '"') {
                int j = src.indexOf('"', i + 1);
                if (j < 0) j = n;
                Tok q = new Tok('s', src.substring(i + 1, Math.min(j, n)));
                q.start = i; q.end = Math.min(j + 1, n);
                out.add(q);
                i = j + 1;
                continue;
            }
            if (i + 1 < n) {
                String two = src.substring(i, i + 2);
                if (two.equals("<=") || two.equals(">=") || two.equals("!=") || two.equals("==")
                        || two.equals("~=") || two.equals("&&") || two.equals("||")) {
                    Tok q = new Tok('o', two.equals("==") ? "=" : two.equals("&&") ? "&" : two.equals("||") ? "|" : two);
                    q.start = i; q.end = i + 2;
                    out.add(q);
                    i += 2;
                    continue;
                }
            }
            if ("+-*/%^=<>&|(),".indexOf(c) >= 0) {
                Tok q = new Tok('o', String.valueOf(c));
                q.start = i; q.end = i + 1;
                out.add(q);
                i++;
                continue;
            }
            int j = i;
            while (j < n) {
                char d = src.charAt(j);
                if (Character.isWhitespace(d) || "+*/%^=<>&|(),\"".indexOf(d) >= 0) break;
                if (d == '-' && j > i && !(src.charAt(j - 1) == 'e' && Character.isDigit(src.charAt(i)))) break;
                if (d == '!' && j + 1 < n && src.charAt(j + 1) == '=') break;
                if (d == '~' && j + 1 < n && src.charAt(j + 1) == '=') break;
                j++;
            }
            if (j == i) j = i + 1;
            Tok q = new Tok('w', src.substring(i, j));
            q.start = i; q.end = j;
            out.add(q);
            i = j;
        }
        return out;
    }

    // ------------------------------------------------------------------ parser
    interface Node { Object ev(Expr x); }

    static final class Lit implements Node {
        final Object v;
        Lit(Object v) { this.v = v; }
        public Object ev(Expr x) { return v; }
    }

    static final class Bin implements Node {
        final String op;
        final Node a, b;
        Bin(String op, Node a, Node b) { this.op = op; this.a = a; this.b = b; }
        public Object ev(Expr x) {
            if (op.equals("|")) return truthy(a.ev(x)) || truthy(b.ev(x)) ? 1.0 : 0.0;
            if (op.equals("&")) return truthy(a.ev(x)) && truthy(b.ev(x)) ? 1.0 : 0.0;
            return binop(op, a.ev(x), b.ev(x));
        }
    }

    static final class Neg implements Node {
        final Node a;
        Neg(Node a) { this.a = a; }
        public Object ev(Expr x) { return -num(a.ev(x)); }
    }

    static final class Call implements Node {
        final String name;
        final List<Node> args;
        Call(String name, List<Node> args) { this.name = name.toLowerCase(Locale.ROOT); this.args = args; }
        public Object ev(Expr x) { return x.call(name, args); }
    }

    final class Parser {
        final List<Tok> t;
        final String src;
        int i;
        Parser(List<Tok> t, String src) { this.t = t; this.src = src; }

        Tok peek() { return i < t.size() ? t.get(i) : null; }
        boolean isOp(String v) { Tok k = peek(); return k != null && k.kind == 'o' && k.v.equals(v); }

        Node expr() { return or(); }

        Node or() {
            Node l = and();
            while (isOp("|")) { i++; l = new Bin("|", l, and()); }
            return l;
        }

        Node and() {
            Node l = cmp();
            while (isOp("&")) { i++; l = new Bin("&", l, cmp()); }
            return l;
        }

        Node cmp() {
            Node l = add();
            while (true) {
                Tok k = peek();
                if (k == null || k.kind != 'o') return l;
                if (!(k.v.equals("=") || k.v.equals("!=") || k.v.equals("<") || k.v.equals(">")
                        || k.v.equals("<=") || k.v.equals(">=") || k.v.equals("~="))) return l;
                i++;
                l = new Bin(k.v, l, add());
            }
        }

        Node add() {
            Node l = mul();
            while (isOp("+") || isOp("-")) { String o = t.get(i++).v; l = new Bin(o, l, mul()); }
            return l;
        }

        Node mul() {
            Node l = pow();
            while (isOp("*") || isOp("/") || isOp("%")) { String o = t.get(i++).v; l = new Bin(o, l, pow()); }
            return l;
        }

        Node pow() {
            Node l = unary();
            while (isOp("^")) { i++; l = new Bin("^", l, unary()); }
            return l;
        }

        Node unary() {
            if (isOp("-")) { i++; return new Neg(unary()); }
            if (isOp("+")) { i++; return unary(); }
            return atom();
        }

        Node atom() {
            Tok k = peek();
            if (k == null) return new Lit("");
            i++;
            if (k.kind == 's') return new Lit(k.v);
            if (k.kind == 'o' && k.v.equals("(")) {
                Node e = expr();
                if (isOp(")")) i++;
                return e;
            }
            if (k.kind == 'w') {
                if (isOp("(")) {
                    i++;
                    List<Node> args = new ArrayList<>();
                    if (!isOp(")")) {
                        args.add(expr());
                        while (isOp(",")) { i++; args.add(expr()); }
                    }
                    if (isOp(")")) i++;
                    return new Call(k.v, args);
                }
                // bare words: numbers stay numbers, everything else is text (e.g. #FF00FF00, PLAYING).
                // KWGT allows unquoted text with spaces, like if(a, Good morning, Hi): join those words.
                int end = k.end;
                while (peek() != null && peek().kind == 'w'
                        && !(i + 1 < t.size() && t.get(i + 1).kind == 'o' && t.get(i + 1).v.equals("("))) {
                    end = peek().end;
                    i++;
                }
                String w = src.substring(k.start, end);
                try { return new Lit(Double.valueOf(w)); } catch (NumberFormatException e) { return new Lit(w); }
            }
            return new Lit(k.v);
        }
    }

    static Object binop(String op, Object a, Object b) {
        switch (op) {
            case "=": case "!=": case "<": case ">": case "<=": case ">=": {
                boolean r;
                if (isNum(a) && isNum(b)) {
                    double x = num(a), y = num(b);
                    switch (op) {
                        case "=": r = x == y; break;
                        case "!=": r = x != y; break;
                        case "<": r = x < y; break;
                        case ">": r = x > y; break;
                        case "<=": r = x <= y; break;
                        default: r = x >= y;
                    }
                } else {
                    int c = str(a).trim().compareToIgnoreCase(str(b).trim());
                    switch (op) {
                        case "=": r = c == 0; break;
                        case "!=": r = c != 0; break;
                        case "<": r = c < 0; break;
                        case ">": r = c > 0; break;
                        case "<=": r = c <= 0; break;
                        default: r = c >= 0;
                    }
                }
                return r ? 1.0 : 0.0;
            }
            case "~=":
                return str(a).toLowerCase(Locale.ROOT).contains(str(b).toLowerCase(Locale.ROOT)) ? 1.0 : 0.0;
            case "+":
                if (isNum(a) && isNum(b)) return num(a) + num(b);
                return str(a) + str(b);
            case "-": return num(a) - num(b);
            case "*": return num(a) * num(b);
            case "/": { double y = num(b); return y == 0 ? 0.0 : num(a) / y; }
            case "%": { double y = num(b); return y == 0 ? 0.0 : num(a) % y; }
            case "^": return Math.pow(num(a), num(b));
        }
        return "";
    }

    // ------------------------------------------------------------------ functions
    Object call(String name, List<Node> args) {
        switch (name) {
            case "if": {
                int i = 0;
                while (i + 1 < args.size()) {
                    if (truthy(args.get(i).ev(this))) return args.get(i + 1).ev(this);
                    i += 2;
                }
                return i < args.size() ? args.get(i).ev(this) : "";
            }
            case "gv": {
                Object v = globals.get(str(args.get(0).ev(this)).trim());
                return v == null ? "" : v;
            }
            case "lv": {
                String k = str(args.get(0).ev(this)).trim();
                if (args.size() > 1) { locals.put(k, args.get(1).ev(this)); return ""; }
                Object v = locals.get(k);
                return v == null ? "" : v;
            }
        }
        List<Object> v = new ArrayList<>(args.size());
        for (Node n : args) v.add(n.ev(this));
        String k = v.isEmpty() ? "" : str(v.get(0)).trim();
        switch (name) {
            case "df": return df(k, v.size() > 1 ? v.get(1) : null);
            case "tf": return tf(v.isEmpty() ? null : v.get(0), v.size() > 1 ? str(v.get(1)) : null);
            case "mu": return mu(k, v);
            case "tc": return tc(k, v);
            case "cm": return cm(v);
            case "ce": return ce(v);
        }
        Object r = data.get(name, k, v);
        return r == null ? "" : r;
    }

    Calendar cal(Object date) {
        Calendar c = (Calendar) data.now().clone();
        if (date instanceof When) c.setTimeInMillis(((When) date).millis);
        else if (date != null && isNum(date) && !str(date).isEmpty()) c.setTimeInMillis((long) (num(date) * 1000));
        return c;
    }

    Object df(String f, Object date) {
        Calendar d = cal(date);
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < f.length()) {
            char c = f.charAt(i);
            int j = i;
            while (j < f.length() && f.charAt(j) == c) j++;
            int n = j - i;
            if (!Character.isLetter(c)) { out.append(f, i, j); i = j; continue; }
            switch (c) {
                case 'y': out.append(n == 2 ? String.format(Locale.ROOT, "%02d", d.get(Calendar.YEAR) % 100) : String.valueOf(d.get(Calendar.YEAR))); break;
                case 'M': {
                    int m = d.get(Calendar.MONTH) + 1;
                    if (n == 1) out.append(m);
                    else if (n == 2) out.append(String.format(Locale.ROOT, "%02d", m));
                    else out.append(new SimpleDateFormat(n == 3 ? "MMM" : "MMMM", Locale.getDefault()).format(d.getTime()));
                    break;
                }
                case 'd': out.append(n > 1 ? String.format(Locale.ROOT, "%02d", d.get(Calendar.DAY_OF_MONTH)) : String.valueOf(d.get(Calendar.DAY_OF_MONTH))); break;
                case 'D': out.append(d.get(Calendar.DAY_OF_YEAR)); break;
                case 'E': out.append(new SimpleDateFormat(n >= 4 ? "EEEE" : "EEE", Locale.getDefault()).format(d.getTime())); break;
                case 'H': pad(out, d.get(Calendar.HOUR_OF_DAY), n); break;
                case 'k': pad(out, d.get(Calendar.HOUR_OF_DAY) == 0 ? 24 : d.get(Calendar.HOUR_OF_DAY), n); break;
                case 'h': { int h = d.get(Calendar.HOUR) == 0 ? 12 : d.get(Calendar.HOUR); pad(out, h, n); break; }
                case 'm': pad(out, d.get(Calendar.MINUTE), n); break;
                case 's': pad(out, d.get(Calendar.SECOND), n); break;
                case 'a': out.append(d.get(Calendar.AM_PM) == Calendar.AM ? "AM" : "PM"); break;
                case 'o': out.append(d.getActualMaximum(Calendar.DAY_OF_MONTH)); break;
                case 'f': out.append(((d.get(Calendar.DAY_OF_WEEK) + 5) % 7) + 1); break;
                case 'e': out.append(d.get(Calendar.DAY_OF_WEEK)); break;
                case 'w': out.append(d.get(Calendar.WEEK_OF_YEAR)); break;
                case 'S': out.append(d.getTimeInMillis() / 1000); break;
                case 'A': out.append(d.get(Calendar.AM_PM) == Calendar.AM ? "am" : "pm"); break;
                default: out.append(f, i, j);
            }
            i = j;
        }
        String s = out.toString();
        if (digits(s)) return Double.valueOf(s);
        return s;
    }

    static boolean digits(String s) {
        if (s.isEmpty() || s.length() > 15) return false;
        for (int i = 0; i < s.length(); i++) if (!Character.isDigit(s.charAt(i))) return false;
        return true;
    }

    static void pad(StringBuilder b, int v, int n) {
        if (n > 1 && v < 10) b.append('0');
        b.append(v);
    }

    Object tf(Object v, String f) {
        double secs;
        if (v instanceof When) secs = (((When) v).millis - data.now().getTimeInMillis()) / 1000.0;
        else secs = num(v);
        long s = (long) Math.abs(secs);
        if (f == null || f.trim().isEmpty()) {
            long d = s / 86400, h = s % 86400 / 3600, m = s % 3600 / 60;
            if (d > 0) return d + "d " + h + "h " + m + "m";
            if (h > 0) return h + "h " + m + "m";
            return m + "m";
        }
        f = f.trim();
        long hh = s / 3600, mm = s % 3600 / 60, ss = s % 60, dd = s / 86400;
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < f.length()) {
            char c = f.charAt(i);
            int j = i;
            while (j < f.length() && f.charAt(j) == c) j++;
            int n = j - i;
            switch (c) {
                case 'd': pad(out, (int) dd, n); break;
                case 'h': case 'H': pad(out, (int) (f.indexOf('d') >= 0 ? hh % 24 : hh), n); break;
                case 'm': pad(out, (int) (f.indexOf('h') >= 0 || f.indexOf('H') >= 0 ? mm : s / 60), n); break;
                case 's': pad(out, (int) ss, n); break;
                case 'M': pad(out, (int) (s / 60), n); break;
                case 'S': out.append(s); break;
                default: out.append(f, i, j);
            }
            i = j;
        }
        return out.toString();
    }

    Object mu(String fn, List<Object> v) {
        double[] n = new double[Math.max(0, v.size() - 1)];
        for (int i = 1; i < v.size(); i++) n[i - 1] = num(v.get(i));
        double a = n.length > 0 ? n[0] : 0, b = n.length > 1 ? n[1] : 0;
        switch (fn) {
            case "floor": return Math.floor(a);
            case "ceil": return Math.ceil(a);
            case "round": {
                if (n.length > 1) { double p = Math.pow(10, b); return Math.round(a * p) / p; }
                return (double) Math.round(a);
            }
            case "min": { double m = a; for (double x : n) m = Math.min(m, x); return m; }
            case "max": { double m = a; for (double x : n) m = Math.max(m, x); return m; }
            case "abs": return Math.abs(a);
            case "sqrt": return Math.sqrt(a);
            case "pow": return Math.pow(a, b);
            case "sin": return Math.sin(Math.toRadians(a));
            case "cos": return Math.cos(Math.toRadians(a));
            case "tan": return Math.tan(Math.toRadians(a));
            case "asin": return Math.toDegrees(Math.asin(a));
            case "acos": return Math.toDegrees(Math.acos(a));
            case "atan": return Math.toDegrees(Math.atan(a));
            case "log": return Math.log10(a);
            case "ln": return Math.log(a);
            case "rnd": return Math.floor(a + Math.random() * (b - a + 1));
            case "h2d": try { return (double) Long.parseLong(str(v.get(1)).trim(), 16); } catch (Exception e) { return 0.0; }
            case "d2h": return Long.toHexString((long) a);
        }
        return 0.0;
    }

    Object tc(String mode, List<Object> v) {
        String t = v.size() > 1 ? str(v.get(1)) : "";
        double a = v.size() > 2 ? num(v.get(2)) : 0;
        switch (mode) {
            case "up": return t.toUpperCase(Locale.getDefault());
            case "low": return t.toLowerCase(Locale.getDefault());
            case "cap": {
                StringBuilder b = new StringBuilder();
                boolean start = true;
                for (char c : t.toCharArray()) {
                    b.append(start ? Character.toUpperCase(c) : c);
                    start = Character.isWhitespace(c);
                }
                return b.toString();
            }
            case "len": return (double) t.length();
            case "ell": {
                int n = (int) a;
                return t.length() <= n ? t : t.substring(0, Math.max(0, n)) + "…";
            }
            case "cut": {
                int st = (int) a;
                if (v.size() > 3) {
                    int len = (int) num(v.get(3));
                    st = Math.max(0, Math.min(st, t.length()));
                    return t.substring(st, Math.max(st, Math.min(t.length(), st + len)));
                }
                if (st < 0) return t.substring(Math.max(0, t.length() + st));
                return t.substring(0, Math.min(t.length(), st));
            }
            case "ord": {
                int n = (int) num(t);
                int m100 = n % 100, m10 = n % 10;
                String suf = (m100 >= 11 && m100 <= 13) ? "th" : m10 == 1 ? "st" : m10 == 2 ? "nd" : m10 == 3 ? "rd" : "th";
                return suf;
            }
            case "reg": return v.size() > 3 ? t.replaceAll(str(v.get(2)), str(v.get(3))) : t;
            case "rep": return v.size() > 3 ? t.replace(str(v.get(2)), str(v.get(3))) : t;
            case "split": {
                String[] parts = t.split(java.util.regex.Pattern.quote(v.size() > 2 ? str(v.get(2)) : " "));
                int idx = v.size() > 3 ? (int) num(v.get(3)) : 0;
                return idx >= 0 && idx < parts.length ? parts[idx] : "";
            }
            case "count": return (double) (t.isEmpty() ? 0 : t.split(java.util.regex.Pattern.quote(v.size() > 2 ? str(v.get(2)) : " "), -1).length - 1);
            case "nfmt": return t;
            case "utf": try { return String.valueOf(Character.toChars(Integer.parseInt(t.trim(), 16))); } catch (Exception e) { return ""; }
            case "lines": return (double) t.split("\n", -1).length;
            case "n2w": return t;
        }
        return t;
    }

    // ------------------------------------------------------------------ colors
    /** Parses #RGB, #RRGGBB or #AARRGGBB. Returns transparent black when it cannot. */
    public static int color(Object v) {
        String s = str(v).trim();
        if (!s.startsWith("#")) {
            if (s.isEmpty()) return 0;
            s = "#" + s;
        }
        String h = s.substring(1);
        try {
            if (h.length() == 3) h = "" + h.charAt(0) + h.charAt(0) + h.charAt(1) + h.charAt(1) + h.charAt(2) + h.charAt(2);
            if (h.length() == 6) return (int) (0xFF000000L | Long.parseLong(h, 16));
            if (h.length() == 8) return (int) Long.parseLong(h, 16);
        } catch (NumberFormatException ignored) {}
        return 0;
    }

    public static String colorStr(int c) {
        return String.format(Locale.ROOT, "#%08X", c);
    }

    static int clamp(double v) { return (int) Math.max(0, Math.min(255, Math.round(v))); }

    static int argb(double a, double r, double g, double b) {
        return (clamp(a) << 24) | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    Object cm(List<Object> v) {
        List<Object> a = new ArrayList<>(v);
        String mode = "r";
        if (!a.isEmpty()) {
            String last = str(a.get(a.size() - 1)).trim().toLowerCase(Locale.ROOT);
            if (last.equals("r") || last.equals("h")) { mode = last; a.remove(a.size() - 1); }
        }
        double[] n = new double[a.size()];
        for (int i = 0; i < n.length; i++) n[i] = num(a.get(i));
        if (n.length == 3) n = new double[]{255, n[0], n[1], n[2]};
        if (n.length != 4) return "#00000000";
        if (mode.equals("h")) {
            float[] rgb = hsvToRgb((float) (((n[1] % 360) + 360) % 360), (float) (n[2] / 100), (float) (n[3] / 100));
            return colorStr(argb(n[0], rgb[0] * 255, rgb[1] * 255, rgb[2] * 255));
        }
        return colorStr(argb(n[0], n[1], n[2], n[3]));
    }

    Object ce(List<Object> v) {
        int c = color(v.isEmpty() ? "" : v.get(0));
        String mode = v.size() > 1 ? str(v.get(1)).trim().toLowerCase(Locale.ROOT) : "";
        double amt = v.size() > 2 ? num(v.get(2)) : 0;
        int a = c >>> 24, r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        switch (mode) {
            case "alpha": return colorStr(argb(255 * amt / 100, r, g, b));
            case "invert": return colorStr(argb(a, 255 - r, 255 - g, 255 - b));
            case "comp": {
                float[] hsl = rgbToHsl(r, g, b);
                hsl[0] = (hsl[0] + 180) % 360;
                float[] o = hslToRgb(hsl[0], hsl[1], hsl[2]);
                return colorStr(argb(a, o[0] * 255, o[1] * 255, o[2] * 255));
            }
            case "contrast": {
                double lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255;
                return lum > 0.5 ? "#FF000000" : "#FFFFFFFF";
            }
            case "lum": case "sat": {
                // Kustom edits colours in HSV: "lum" is the brightness (value), "sat" the HSV saturation
                float[] hsv = rgbToHsv(r, g, b);
                float t = (float) Math.max(0, Math.min(1, amt / 100));
                if (mode.equals("lum")) hsv[2] = t; else hsv[1] = t;
                float[] o = hsvToRgb(hsv[0], hsv[1], hsv[2]);
                return colorStr(argb(a, o[0] * 255, o[1] * 255, o[2] * 255));
            }
        }
        if (v.size() > 2 && str(v.get(1)).trim().startsWith("#")) {
            // ce(c1, c2, amount): blend
            int c2 = color(v.get(1));
            double t = amt / 100;
            return colorStr(argb(a + ((c2 >>> 24) - a) * t, r + (((c2 >> 16) & 255) - r) * t,
                    g + (((c2 >> 8) & 255) - g) * t, b + ((c2 & 255) - b) * t));
        }
        return colorStr(c);
    }

    static float[] hsvToRgb(float h, float s, float v) {
        float c = v * s, x = c * (1 - Math.abs((h / 60) % 2 - 1)), m = v - c;
        float r, g, b;
        if (h < 60) { r = c; g = x; b = 0; }
        else if (h < 120) { r = x; g = c; b = 0; }
        else if (h < 180) { r = 0; g = c; b = x; }
        else if (h < 240) { r = 0; g = x; b = c; }
        else if (h < 300) { r = x; g = 0; b = c; }
        else { r = c; g = 0; b = x; }
        return new float[]{r + m, g + m, b + m};
    }

    static float[] rgbToHsv(int ri, int gi, int bi) {
        float r = ri / 255f, g = gi / 255f, b = bi / 255f;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min, h = 0;
        if (d > 0) {
            if (max == r) h = (g - b) / d + (g < b ? 6 : 0);
            else if (max == g) h = (b - r) / d + 2;
            else h = (r - g) / d + 4;
            h *= 60;
        }
        return new float[]{h % 360, max == 0 ? 0 : d / max, max};
    }

    static float[] rgbToHsl(int ri, int gi, int bi) {
        float r = ri / 255f, g = gi / 255f, b = bi / 255f;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        float l = (max + min) / 2, h = 0, s = 0;
        if (max != min) {
            float d = max - min;
            s = l > 0.5f ? d / (2 - max - min) : d / (max + min);
            if (max == r) h = (g - b) / d + (g < b ? 6 : 0);
            else if (max == g) h = (b - r) / d + 2;
            else h = (r - g) / d + 4;
            h *= 60;
        }
        return new float[]{h, s, l};
    }

    static float[] hslToRgb(float h, float s, float l) {
        float c = (1 - Math.abs(2 * l - 1)) * s;
        return hsvToRgbFromChroma(h, c, l - c / 2);
    }

    static float[] hsvToRgbFromChroma(float h, float c, float m) {
        float x = c * (1 - Math.abs((h / 60) % 2 - 1));
        float r, g, b;
        if (h < 60) { r = c; g = x; b = 0; }
        else if (h < 120) { r = x; g = c; b = 0; }
        else if (h < 180) { r = 0; g = c; b = x; }
        else if (h < 240) { r = 0; g = x; b = c; }
        else if (h < 300) { r = x; g = 0; b = c; }
        else { r = c; g = 0; b = x; }
        return new float[]{r + m, g + m, b + m};
    }
}
