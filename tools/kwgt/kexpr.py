"""A tiny evaluator for the KWGT formula subset used by our presets.

It is not KWGT: it exists to (1) catch syntax mistakes and logic bugs in our
formulas before they reach a phone, and (2) render preview images. Device data
(battery, RAM, music...) comes from the fake `Env` below.
"""
import colorsys
import datetime as dt
import math
import re


class KErr(Exception):
    pass


TOKEN = re.compile(r'\s*(?:(?P<str>"[^"]*")|(?P<op><=|>=|!=|[-+*/=<>&|(),])|(?P<word>[A-Za-z0-9_#:.°]+))')


def tokenize(src):
    pos, out = 0, []
    while pos < len(src):
        if src[pos:].strip() == "":
            break
        m = TOKEN.match(src, pos)
        if not m or m.end() == pos:
            raise KErr(f"cannot parse near: {src[pos:pos + 25]!r}")
        pos = m.end()
        for kind in ("str", "op", "word"):
            if m.group(kind) is not None:
                out.append((kind, m.group(kind)))
                break
    return out


def is_num(v):
    return isinstance(v, (int, float)) and not isinstance(v, bool)


def to_num(v):
    if is_num(v):
        return v
    try:
        return float(v)
    except (TypeError, ValueError):
        raise KErr(f"not a number: {v!r}")


def fmt(v):
    if is_num(v):
        if float(v).is_integer():
            return str(int(v))
        return f"{v:.6g}"
    if isinstance(v, dt.datetime):
        return v.strftime("%H:%M")
    return "" if v is None else str(v)


class Parser:
    def __init__(self, tokens, env):
        self.t, self.i, self.env = tokens, 0, env

    def peek(self):
        return self.t[self.i] if self.i < len(self.t) else (None, None)

    def take(self, val=None):
        tok = self.peek()
        if val is not None and tok[1] != val:
            raise KErr(f"expected {val!r}, got {tok[1]!r}")
        self.i += 1
        return tok

    # Parsing builds closures so if() can be lazy.
    def expr(self):
        return self.or_()

    def binary(self, sub, ops):
        left = sub()
        while self.peek()[0] == "op" and self.peek()[1] in ops:
            op = self.take()[1]
            right = sub()
            left = (lambda l, r, o: (lambda: binop(o, l(), r())))(left, right, op)
        return left

    def or_(self):
        return self.binary(self.and_, {"|"})

    def and_(self):
        return self.binary(self.cmp, {"&"})

    def cmp(self):
        return self.binary(self.add, {"=", "!=", "<", ">", "<=", ">="})

    def add(self):
        return self.binary(self.mul, {"+", "-"})

    def mul(self):
        return self.binary(self.unary, {"*", "/"})

    def unary(self):
        if self.peek() == ("op", "-"):
            self.take()
            inner = self.unary()
            return lambda: -to_num(inner())
        return self.atom()

    def atom(self):
        kind, val = self.take()
        if kind == "str":
            return lambda: val[1:-1]
        if kind == "op" and val == "(":
            e = self.expr()
            self.take(")")
            return e
        if kind == "word":
            if self.peek() == ("op", "("):
                self.take()
                args = []
                if self.peek() != ("op", ")"):
                    args.append(self.expr())
                    while self.peek() == ("op", ","):
                        self.take()
                        args.append(self.expr())
                self.take(")")
                name = val
                return lambda: self.env.call(name, args)
            try:
                num = float(val)
                return lambda: num
            except ValueError:
                return lambda: val
        raise KErr(f"unexpected token {val!r}")


def binop(op, a, b):
    if op == "|":
        return 1 if truthy(a) or truthy(b) else 0
    if op == "&":
        return 1 if truthy(a) and truthy(b) else 0
    if op in ("=", "!=", "<", ">", "<=", ">="):
        try:
            x, y = to_num(a), to_num(b)
        except KErr:
            x, y = str(fmt(a)).lower(), str(fmt(b)).lower()
        res = {"=": x == y, "!=": x != y, "<": x < y, ">": x > y, "<=": x <= y, ">=": x >= y}[op]
        return 1 if res else 0
    if op == "+":
        if is_num(a) and is_num(b):
            return a + b
        return fmt(a) + fmt(b)
    a, b = to_num(a), to_num(b)
    if op == "-":
        return a - b
    if op == "*":
        return a * b
    if op == "/":
        if b == 0:
            raise KErr("division by zero")
        return a / b
    raise KErr(op)


def truthy(v):
    if is_num(v):
        return v != 0
    return v not in ("", "0", None, "false")


# ---------------------------------------------------------------- colors
def parse_color(c):
    c = str(c).strip()
    if not re.fullmatch(r"#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})", c):
        raise KErr(f"bad color {c!r}")
    h = c[1:]
    if len(h) == 6:
        h = "FF" + h
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4, 6))  # a, r, g, b


def color_str(a, r, g, b):
    clamp = lambda v: max(0, min(255, int(round(v))))
    return "#%02X%02X%02X%02X" % (clamp(a), clamp(r), clamp(g), clamp(b))


# ---------------------------------------------------------------- environment
WORDS = "zero one two three four five six seven eight nine ten eleven twelve".split()


class Env:
    def __init__(self, now, dark=False, rwidth=360, rheight=360, music=True):
        self.now, self.dark = now, dark
        self.rwidth, self.rheight = rwidth, rheight
        self.music = music
        self.globals = {}
        self.calls = set()

    def call(self, name, args):
        self.calls.add(name)
        if name == "if":
            i = 0
            while i + 1 < len(args):
                if truthy(args[i]()):
                    return args[i + 1]()
                i += 2
            return args[i]() if i < len(args) else ""
        vals = [a() for a in args]
        fn = getattr(self, "f_" + name, None)
        if fn is None:
            raise KErr(f"unknown function {name}()")
        return fn(*vals)

    # --- date / time
    def f_df(self, f, date=None):
        d = date if isinstance(date, dt.datetime) else self.now
        out = []
        for run in re.findall(r"(([A-Za-z])\2*)|([^A-Za-z]+)", str(f)):
            tok, lit = run[0], run[2]
            if lit:
                out.append(lit)
                continue
            c, n = tok[0], len(tok)
            if c == "y":
                out.append(str(d.year))
            elif c == "M":
                out.append([str(d.month), f"{d.month:02d}", d.strftime("%b"), d.strftime("%B")][min(n, 4) - 1])
            elif c == "d":
                out.append(f"{d.day:02d}" if n > 1 else str(d.day))
            elif c == "D":
                out.append(str(d.timetuple().tm_yday))
            elif c == "E":
                out.append(d.strftime("%A") if n >= 4 else d.strftime("%a"))
            elif c == "H":
                out.append(f"{d.hour:02d}" if n > 1 else str(d.hour))
            elif c == "h":
                h = d.hour % 12 or 12
                out.append(f"{h:02d}" if n > 1 else str(h))
            elif c == "m":
                out.append(f"{d.minute:02d}" if n > 1 else str(d.minute))
            elif c == "s":
                out.append(f"{d.second:02d}" if n > 1 else str(d.second))
            elif c == "a":
                out.append("AM" if d.hour < 12 else "PM")
            elif c == "o":
                nxt = (d.replace(day=28) + dt.timedelta(days=4)).replace(day=1)
                out.append(str((nxt - dt.timedelta(days=1)).day))
            elif c == "f":
                out.append(str(d.isoweekday()))
            elif c == "S":
                out.append(str(int(d.timestamp())))
            else:
                raise KErr(f"df token {tok!r} not supported by checker")
        s = "".join(out)
        return float(s) if re.fullmatch(r"\d+", s) else s

    def f_tf(self, v, f=None):
        secs = int(to_num(v))
        if f == "mm:ss":
            return f"{secs // 60:02d}:{secs % 60:02d}"
        if f is None:
            d, rem = divmod(secs, 86400)
            h, rem = divmod(rem, 3600)
            return (f"{d}d " if d else "") + f"{h}h {rem // 60}m"
        raise KErr(f"tf format {f!r} not supported by checker")

    # --- math / text
    def f_mu(self, fn, *a):
        n = [to_num(x) for x in a]
        table = {
            "floor": lambda: math.floor(n[0]), "ceil": lambda: math.ceil(n[0]),
            "round": lambda: round(n[0], int(n[1])) if len(n) > 1 else math.floor(n[0] + 0.5),
            "min": lambda: min(n), "max": lambda: max(n), "abs": lambda: abs(n[0]),
            "sqrt": lambda: math.sqrt(n[0]), "pow": lambda: n[0] ** n[1],
        }
        if fn not in table:
            raise KErr(f"mu({fn}) not supported by checker")
        return float(table[fn]())

    def f_tc(self, mode, t, *a):
        t = fmt(t)
        if mode == "ell":
            n = int(to_num(a[0]))
            return t if len(t) <= n else t[:n] + "…"
        if mode == "len":
            return float(len(t))
        if mode == "up":
            return t.upper()
        if mode == "low":
            return t.lower()
        raise KErr(f"tc({mode}) not supported by checker")

    def f_gv(self, name):
        if name not in self.globals:
            raise KErr(f"unknown global {name!r}")
        return self.globals[name]

    # --- system
    def f_si(self, k, *a):
        table = {"darkmode": 1.0 if self.dark else 0.0, "rwidth": float(self.rwidth),
                 "rheight": float(self.rheight), "model": "Pixel 9", "aver": 15.0, "man": "Google",
                 "boot": self.now - dt.timedelta(days=3, hours=4, minutes=12)}
        if k == "pkgname":
            return "Spotify" if self.music else ""
        if k not in table:
            raise KErr(f"si({k}) not supported by checker")
        return table[k]

    def f_bi(self, k):
        table = {"level": 78.0, "tempc": 31.0, "temp": 31.0, "volt": 4123.0, "charging": 0.0, "current": -312.0}
        return table[k]

    def f_rm(self, k, *a):
        table = {"cused": 23.0, "fcur": 1804.0, "mused": 5321.0, "mtot": 7811.0,
                 "fsused": 81234.0, "fstot": 116000.0}
        return table[k]

    def f_ts(self, k, *a):
        return {"trx": "1.2 GB", "ttx": "84 MB", "tt": "1.3 GB"}[k]

    def f_nc(self, k, *a):
        return {"wifi": "CONNECTED", "dtypes": "5G", "ssid": "home"}[k]

    # --- music
    def f_mi(self, k):
        if not self.music:
            return {"state": "NONE", "percent": 0.0, "pos": 0.0, "len": 0.0}.get(k, "")
        table = {"state": "PLAYING", "title": "Midnight Drive", "artist": "Neon Harbor",
                 "package": "com.spotify.music", "cover": "<cover>", "percent": 37.0,
                 "pos": 83.0, "len": 224.0}
        return table[k]

    def f_ni(self, pkg, k):
        return "<icon>"

    def f_bp(self, k, img):
        return {"vibrant": "#FFE0463A", "dominant": "#FF6C3A8C"}.get(k, "#FF6C3A8C")

    # --- colors
    def f_cm(self, *a):
        mode = "r"
        a = list(a)
        if a and isinstance(a[-1], str) and a[-1] in ("r", "h"):
            mode = a.pop()
        n = [to_num(x) for x in a]
        if len(n) == 3:
            n = [255.0] + n
        if len(n) != 4:
            raise KErr("cm() needs 3 or 4 numbers")
        if mode == "h":
            if not (0 <= n[1] <= 360 and 0 <= n[2] <= 100 and 0 <= n[3] <= 100):
                raise KErr(f"cm() HSV out of range: {n}")
            r, g, b = colorsys.hsv_to_rgb(n[1] / 360.0 % 1.0, n[2] / 100.0, n[3] / 100.0)
            return color_str(n[0], r * 255, g * 255, b * 255)
        return color_str(*n)

    def f_ce(self, c, mode, amount=None):
        a, r, g, b = parse_color(c)
        amt = to_num(amount) if amount is not None else 0
        if mode == "alpha":
            return color_str(255 * amt / 100, r, g, b)
        # Kustom edits colours in HSV: "lum" is the brightness (value), "sat" the HSV saturation
        hh, ss, vv = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
        t = max(0.0, min(1.0, amt / 100))
        if mode == "lum":
            vv = t
        elif mode == "sat":
            ss = t
        else:
            raise KErr(f"ce({mode}) not supported by checker")
        r, g, b = colorsys.hsv_to_rgb(hh, ss, vv)
        return color_str(a, r * 255, g * 255, b * 255)


def evaluate(src, env):
    """Evaluate a full KWGT text: literal text with $formula$ parts."""
    if src.count("$") % 2:
        raise KErr(f"unbalanced $ in {src!r}")
    parts = src.split("$")
    out = []
    for i, p in enumerate(parts):
        if i % 2 == 0:
            out.append(p)
        else:
            p = p.strip()
            if not p:
                continue
            parser = Parser(tokenize(p), env)
            fn = parser.expr()
            if parser.i != len(parser.t):
                raise KErr(f"trailing tokens in {p!r}")
            out.append(fn())
    if len(out) == 3 and out[0] == "" and out[2] == "":
        return out[1]          # a single formula keeps its type (number/color)
    return "".join(fmt(x) for x in out)
