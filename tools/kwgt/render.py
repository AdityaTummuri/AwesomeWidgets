"""Approximate KWGT layout + PIL renderer for previews and overflow checks."""
import json
import math
import os

from PIL import Image, ImageDraw, ImageFont

from kexpr import Env, KErr, evaluate, fmt, parse_color

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(HERE))
# Preview font: San Francisco on macOS is close to KWGT's default Roboto; fall back to the repo font.
FONT = next(f for f in ("/System/Library/Fonts/SFNS.ttf",
                        os.path.join(REPO, "fonts", "ProductSans-Regular.ttf")) if os.path.exists(f))
ICON_SOURCE = os.path.join(REPO, "widgets", "Mini_Media_Player.kwgt")  # ships the Material icon font


def _icon_assets():
    import io
    import zipfile
    if not os.path.exists(ICON_SOURCE):
        return {}, None
    with zipfile.ZipFile(ICON_SOURCE) as z:
        data = json.loads(z.read("icons/material.json"))
        font_bytes = z.read("icons/material.ttf")
    codes = {}
    for ic in data.get("icons", []):
        p = ic.get("properties", {})
        for n in str(p.get("name", "")).split(","):
            codes[n.strip().lower()] = p.get("code")
    return codes, font_bytes


ICONS, ICON_FONT_BYTES = _icon_assets()


class Renderer:
    def __init__(self, preset, env, scale=1.0, problems=None):
        self.root = preset["preset_root"]
        self.env, self.k = env, scale
        self.problems = problems if problems is not None else []
        for name, g in sorted(self.root.get("globals_list", {}).items(), key=lambda kv: kv[1]["index"]):
            if "global_formula" in g:
                env.globals[name] = self.ev(g["global_formula"], f"global {name}")
            else:
                env.globals[name] = g.get("value", 0)

    def ev(self, src, where):
        try:
            return evaluate(src, self.env)
        except KErr as e:
            self.problems.append(f"{where}: {e}")
            return 0

    def prop(self, node, key, default=None):
        title = node.get("internal_title", node["internal_type"])
        if key in node.get("internal_globals", {}):
            return self.env.globals[node["internal_globals"][key]]
        if key in node.get("internal_formulas", {}):
            return self.ev(node["internal_formulas"][key], f"{title}.{key}")
        v = node.get(key, default)
        if key == "text_expression" and isinstance(v, str) and "$" in v:
            return fmt(self.ev(v, f"{title}.{key}"))
        return v

    def num(self, node, key, default=0.0):
        v = self.prop(node, key, default)
        try:
            return float(v)
        except (TypeError, ValueError):
            self.problems.append(f"{node.get('internal_title')}.{key}: not a number ({v!r})")
            return default

    def color(self, node, key, default="#FF000000"):
        v = self.prop(node, key, default)
        try:
            a, r, g, b = parse_color(v)
            return (r, g, b, a)
        except KErr as e:
            self.problems.append(f"{node.get('internal_title')}.{key}: {e}")
            return (255, 0, 255, 255)

    def font(self, size):
        return ImageFont.truetype(FONT, max(1, int(size * self.k)))

    # ---- measuring ------------------------------------------------------
    def pads(self, n):
        return tuple(self.num(n, "position_padding_" + s, 0.0) for s in ("left", "top", "right", "bottom"))

    def size(self, n):
        t = n["internal_type"]
        if t == "ShapeModule":
            w = self.num(n, "shape_width", 10.0)
            h = self.num(n, "shape_height", w) if n.get("shape_type") == "RECT" else w
            return w, h
        if t == "TextModule":
            s = str(self.prop(n, "text_expression", ""))
            f = self.font(self.num(n, "text_size", 12.0))
            lines = s.split("\n") or [""]
            w = max(f.getlength(l) for l in lines) / self.k
            asc, desc = f.getmetrics()
            return w, (asc + desc) * len(lines) / self.k
        if t == "FontIconModule":
            s = self.num(n, "icon_size", 24.0)
            return s, s
        if t == "BitmapModule":
            s = self.num(n, "bitmap_width", 24.0)
            return s, s
        if t == "ProgressModule":
            s = self.num(n, "style_size", 100.0)
            return s, s
        if t in ("StackLayerModule", "OverlapLayerModule"):
            return self.layout(n)[0]
        raise KErr(f"unsupported module {t}")

    def layout(self, n, forced=None):
        kids = [c for c in n.get("viewgroup_items", [])
                if str(self.prop(c, "config_visible", "ALWAYS")).upper() != "REMOVE"]
        boxes = []
        for c in kids:
            w, h = self.size(c)
            pl, pt, pr, pb = self.pads(c)
            boxes.append((c, w, h, pl, pt, pr, pb))
        mode = n.get("config_stacking")
        margin = self.num(n, "config_margin", 0.0)
        placed = []
        if n["internal_type"] == "StackLayerModule" and mode:
            vertical = mode.startswith("VERTICAL")
            align = mode.split("_", 1)[1]
            if vertical:
                W = max((b[1] + b[3] + b[5] for b in boxes), default=0)
                H = sum(b[2] + b[4] + b[6] for b in boxes) + margin * max(0, len(boxes) - 1)
                y = 0
                for c, w, h, pl, pt, pr, pb in boxes:
                    x = {"LEFT": pl, "RIGHT": W - w - pr}.get(align, (W - w) / 2 + (pl - pr) / 2)
                    placed.append((c, x, y + pt, w, h))
                    y += h + pt + pb + margin
            else:
                W = sum(b[1] + b[3] + b[5] for b in boxes) + margin * max(0, len(boxes) - 1)
                H = max((b[2] + b[4] + b[6] for b in boxes), default=0)
                x = 0
                for c, w, h, pl, pt, pr, pb in boxes:
                    y = {"TOP": pt, "BOTTOM": H - h - pb}.get(align, (H - h) / 2 + (pt - pb) / 2)
                    placed.append((c, x + pl, y, w, h))
                    x += w + pl + pr + margin
        else:
            W = max((b[1] + b[3] + b[5] for b in boxes), default=0)
            H = max((b[2] + b[4] + b[6] for b in boxes), default=0)
            if forced:
                W, H = forced
            for c, w, h, pl, pt, pr, pb in boxes:
                a = c.get("position_anchor", "CENTER")
                if "LEFT" in a:
                    x = pl
                elif "RIGHT" in a:
                    x = W - w - pr
                else:
                    x = (W - w) / 2 + (pl - pr) / 2
                if a.startswith("TOP"):
                    y = pt
                elif a.startswith("BOTTOM"):
                    y = H - h - pb
                else:
                    y = (H - h) / 2 + (pt - pb) / 2
                placed.append((c, x, y, w, h))
        return (W, H), placed

    # ---- drawing --------------------------------------------------------
    def draw_tree(self, img, n, x, y, w, h, bounds):
        t = n["internal_type"]
        title = n.get("internal_title", t)
        k = self.k
        layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
        d = ImageDraw.Draw(layer)
        bx = (x * k, y * k, (x + w) * k, (y + h) * k)
        if str(self.prop(n, "config_visible", "ALWAYS")).upper() == "NEVER":
            return
        if t not in ("StackLayerModule", "OverlapLayerModule"):
            W, H = bounds
            tol = 1.0
            if x < -tol or y < -tol or x + w > W + tol or y + h > H + tol:
                self.problems.append(f"{title}: drawn outside the widget ({x:.0f},{y:.0f} {w:.0f}x{h:.0f})")
        if t == "ShapeModule":
            kind = n.get("shape_type", "RECT")
            col = self.color(n, "paint_color", "#FFFFFFFF")
            stroke = self.num(n, "paint_stroke", 0.0) if n.get("paint_style") == "STROKE" else 0
            if n.get("fx_gradient") == "BITMAP" and self.env.music:
                col = None
            if kind == "CIRCLE":
                if col is None:
                    d.ellipse(bx, fill=(120, 60, 140, 255))
                elif stroke:
                    d.ellipse(bx, outline=col, width=max(1, int(stroke * k)))
                else:
                    d.ellipse(bx, fill=col)
            else:
                r = min(self.num(n, "shape_corners", 0.0), w / 2, h / 2) * k
                if col is None:
                    self.fake_cover(layer, bx, r)
                else:
                    d.rounded_rectangle(bx, radius=r, fill=None if stroke else col,
                                        outline=col if stroke else None, width=max(1, int(stroke * k)) if stroke else 0)
        elif t == "TextModule":
            s = str(self.prop(n, "text_expression", ""))
            f = self.font(self.num(n, "text_size", 12.0))
            col = self.color(n, "paint_color", "#FFFFFFFF")
            align = n.get("text_align", "LEFT").lower()
            d.multiline_text((bx[0] if align != "center" else (bx[0] + bx[2]) / 2, bx[1]), s, font=f, fill=col,
                             anchor="la" if align != "center" else "ma", align="center" if align == "center" else "left")
        elif t == "FontIconModule":
            name = str(self.prop(n, "icon_icon", "")).lower()
            col = self.color(n, "paint_color", "#FFFFFFFF")
            if name not in ICONS:
                self.problems.append(f"{title}: icon {name!r} not in Material set")
            elif col[3] > 0:
                import io
                f = ImageFont.truetype(io.BytesIO(ICON_FONT_BYTES), max(1, int(w * k)))
                d.text(((bx[0] + bx[2]) / 2, (bx[1] + bx[3]) / 2), chr(ICONS[name]), font=f, fill=col, anchor="mm")
        elif t == "BitmapModule":
            d.rounded_rectangle(bx, radius=w * k / 4, fill=(30, 215, 96, 255))
        elif t == "ProgressModule":
            size, th = w * k, self.num(n, "style_height", 4.0) * k
            if n.get("progress_mode") == "SHAPES":
                cnt = int(self.num(n, "progress_count", 12))
                col = self.color(n, "color_fgcolor")
                # style_width is a percentage of each shape's slot along the circle
                slot = math.pi * self.num(n, "style_size", 100.0) / max(1, cnt)
                sw = slot * self.num(n, "style_width", 50.0) / 100 * k
                cx, cy = (bx[0] + bx[2]) / 2, (bx[1] + bx[3]) / 2
                for i in range(cnt):
                    ang = 2 * math.pi * i / cnt
                    r1, r2 = size / 2, size / 2 - th
                    d.line([(cx + r1 * math.sin(ang), cy - r1 * math.cos(ang)),
                            (cx + r2 * math.sin(ang), cy - r2 * math.cos(ang))], fill=col, width=max(1, int(sw)))
            else:
                lvl = self.num(n, "progress_level", 0.0) / max(1e-9, self.num(n, "progress_max", 100.0))
                if not 0 <= lvl <= 1.0001:
                    self.problems.append(f"{title}: progress level out of range ({lvl:.2f})")
                d.ellipse(bx, outline=self.color(n, "color_bgcolor"), width=max(1, int(th)))
                d.arc(bx, -90, -90 + 360 * lvl, fill=self.color(n, "color_fgcolor"), width=max(1, int(th)))
        else:
            _, placed = self.layout(n)
            for c, cx, cy, cw, ch in placed:
                self.draw_tree(img, c, x + cx, y + cy, cw, ch, bounds)
            return
        img.alpha_composite(layer)

    def fake_cover(self, img, bx, r):
        x0, y0, x1, y1 = [int(v) for v in bx]
        g = Image.new("RGBA", (x1 - x0, y1 - y0))
        gd = ImageDraw.Draw(g)
        for i in range(g.height):
            t = i / max(1, g.height - 1)
            gd.line([(0, i), (g.width, i)], fill=(int(230 - 120 * t), int(70 + 30 * t), int(60 + 120 * t), 255))
        gd.ellipse((g.width * 0.25, g.height * 0.25, g.width * 0.75, g.height * 0.75), fill=(255, 210, 120, 200))
        mask = Image.new("L", g.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, g.width - 1, g.height - 1), radius=r, fill=255)
        img.paste(g, (x0, y0), mask)

    def render(self, rw, rh):
        img = Image.new("RGBA", (int(rw * self.k), int(rh * self.k)), (0, 0, 0, 0))
        _, placed = self.layout(self.root, forced=(rw, rh))
        for c, x, y, w, h in placed:
            self.draw_tree(img, c, x, y, w, h, (rw, rh))
        return img
