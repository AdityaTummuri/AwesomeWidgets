"""Build, check and preview the AwesomeWidgets originals.

    python3 tools/kwgt/build.py           # check + write widgets/*.kwgt and docs/previews/*.png
    python3 tools/kwgt/build.py --check   # checks only, writes nothing

Exits non-zero if any formula fails to parse, a logic test fails, or
something is drawn outside the widget.
"""
import datetime as dt
import io
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from PIL import Image  # noqa: E402

from kexpr import Env, KErr, evaluate  # noqa: E402
from render import REPO, Renderer  # noqa: E402
import widgets  # noqa: E402

NOW = dt.datetime(2026, 12, 12, 19, 42)
SAMPLE_TIMES = [dt.datetime(2026, 1, 1, 0, 0), dt.datetime(2026, 12, 31, 23, 59),
                dt.datetime(2028, 2, 29, 12, 30), dt.datetime(2026, 6, 15, 9, 5), NOW]


def walk(node, path=""):
    yield node, path
    for c in node.get("viewgroup_items", []):
        yield from walk(c, path + "/" + c.get("internal_title", c["internal_type"]))


def render(preset, size, when, dark, music=True, problems=None, scale=1.0):
    env = Env(when, dark=dark, rwidth=size[0], rheight=size[1], music=music)
    r = Renderer(preset, env, scale=scale, problems=problems)
    return r.render(*size), env


def texts_at(preset, size, when, **kw):
    """Evaluate every text in the widget at a time; returns {title: text}."""
    problems = []
    env = Env(when, rwidth=size[0], rheight=size[1], **kw)
    r = Renderer(preset, env, problems=problems)
    out = {}
    for node, path in walk(preset["preset_root"]):
        if node["internal_type"] == "TextModule":
            vis = str(r.prop(node, "config_visible", "ALWAYS")).upper()
            out[path] = "" if vis == "REMOVE" else str(r.prop(node, "text_expression", ""))
        for key in ("paint_color",):
            if key in node.get("internal_formulas", {}):
                out[path + "#" + key] = r.prop(node, key)
    if problems:
        raise KErr("; ".join(problems))
    return out


# ---------------------------------------------------------------- logic tests
def every_minute():
    t = dt.datetime(2026, 3, 4, 0, 0)
    for i in range(1440):
        yield t + dt.timedelta(minutes=i)


def test_word_clock(p, size):
    hours = "twelve one two three four five six seven eight nine ten eleven".split()
    for t in every_minute():
        tx = texts_at(p, size, t)
        words = [v for k, v in tx.items() if "#" not in k and v]
        sentence = " ".join(words)
        r = int((t.minute / 5) + 0.5) * 5
        h = (t.hour + (1 if r >= 35 else 0)) % 12
        assert hours[h] in sentence.split(), (t, sentence)
        if r in (0, 60):
            assert "exactly" in sentence and " past " not in sentence and " to " not in sentence, (t, sentence)
        else:
            assert ("past" if r < 35 else "to") in sentence.split(), (t, sentence)
    return "1440 minutes read correctly"


def test_binary(p, size):
    for t in every_minute():
        tx = texts_at(p, size, t)
        digits = [t.hour // 10, t.hour % 10, t.minute // 10, t.minute % 10]
        for key, d in zip(("H1", "H2", "M1", "M2"), digits):
            val = 0
            for k, v in tx.items():
                m = re.search(rf"/{key}/{key} bit (\d+)#paint_color$", k)
                if m and v == tx_global(p, "accent"):
                    val += int(m.group(1))
            assert val == d, (t, key, val, d)
    return "1440 minutes decode to the right time"


def tx_global(p, name):
    return p["preset_root"]["globals_list"][name]["value"]


def test_resistor(p, size):
    names = widgets.BAND_NAMES
    for t in every_minute():
        tx = texts_at(p, size, t)
        legend = next(v for k, v in tx.items() if k.endswith("/Legend"))
        want = [names[d] for d in (t.hour // 10, t.hour % 10, t.minute // 10, t.minute % 10)]
        assert legend.endswith(" · ".join(want)), (t, legend)
        bands = [v for k, v in tx.items() if "/Band " in k]
        assert bands == [widgets.BAND[n] for n in (t.hour // 10, t.hour % 10, t.minute // 10, t.minute % 10)], (t, bands)
    return "1440 minutes give the right bands"


def test_time_left(p, size):
    for t in SAMPLE_TIMES + list(every_minute())[::37]:
        tx = texts_at(p, size, t)
        for k, v in tx.items():
            if k.endswith("/Percent"):
                n = float(v.rstrip("%"))
                assert 0 <= n <= 100, (t, k, v)
    jan1 = texts_at(p, size, dt.datetime(2026, 1, 1, 0, 0))
    dec31 = texts_at(p, size, dt.datetime(2026, 12, 31, 23, 59))
    assert all(v == "0%" for k, v in jan1.items() if k.endswith("/Percent") and "week" not in k), jan1
    assert any(k.endswith("/Label") and v == "2026" for k, v in jan1.items()), jan1
    assert all(v == "99%" for k, v in dec31.items() if k.endswith("/Percent") and "week" not in k), dec31
    return "percentages stay in 0–100% (year start, year end, leap day)"


def test_day_ring(p, size):
    for t in every_minute():
        tx = texts_at(p, size, t)
        left = next(v for k, v in tx.items() if k.endswith("/Left"))
        h, m = map(int, re.match(r"(\d+)h (\d+)m", left).groups())
        assert 0 <= h <= 23 and 0 <= m <= 59 and (h * 60 + m) == 1439 - (t.hour * 60 + t.minute), (t, left)
    return "time left is exact for all 1440 minutes"


def test_chroma(p, size):
    for t in every_minute():
        texts_at(p, size, t)          # raises if any cm() is out of range
    return "colours valid for all 1440 minutes"


def test_player(p, size):
    playing = texts_at(p, size, NOW, music=True)
    idle = texts_at(p, size, NOW, music=False)
    assert any("Midnight Drive" in v for v in playing.values())
    assert any("Play something" in v for v in idle.values())
    return "playing + nothing-playing states render"


def test_terminal(p, size):
    tx = texts_at(p, size, NOW)
    assert any("GB" in v for v in tx.values())
    return "all readouts evaluate"


TESTS = {"Word_Clock": test_word_clock, "Binary_Clock": test_binary, "Resistor_Clock": test_resistor,
         "Time_Left": test_time_left, "Day_Ring": test_day_ring, "Chroma_Clock": test_chroma,
         "Pulse_Player": test_player, "System_Terminal": test_terminal}


# ---------------------------------------------------------------- output
def preview(p, size, dark):
    target_w = 415 if size[0] <= size[1] else 830
    k = target_w / size[0]
    img, _ = render(p, size, NOW, dark, scale=k)
    return img


def thumb(img, portrait):
    W, H = (392, 512) if portrait else (512, 392)
    bg = Image.new("RGB", (W, H), (205, 208, 214))
    im = img.copy()
    im.thumbnail((int(W * 0.86), int(H * 0.86)))
    bg.paste(im, ((W - im.width) // 2, (H - im.height) // 2), im)
    buf = io.BytesIO()
    bg.save(buf, "JPEG", quality=80, optimize=True)
    return buf.getvalue()


def main():
    check_only = "--check" in sys.argv
    failed = False
    for make in widgets.ALL:
        name, size, p = make()
        # KWGT and the app read the design size from preset_info (editor pixels = 1.5 x KWGT units)
        p["preset_info"]["width"], p["preset_info"]["height"] = round(size[0] * 1.5), round(size[1] * 1.5)
        problems = []
        for when in SAMPLE_TIMES:
            for dark in (False, True):
                for music in (True, False):
                    render(p, size, when, dark, music=music, problems=problems)
        problems = sorted(set(problems))
        try:
            result = TESTS[name](p, size)
        except (AssertionError, KErr, AttributeError, StopIteration, ValueError) as e:
            problems.append(f"logic test failed: {e}")
            result = None
        status = "FAIL" if problems else "ok"
        failed |= bool(problems)
        print(f"[{status}] {name}: {result or ''}")
        for pr in problems[:12]:
            print("    -", pr)
        if problems or check_only:
            continue
        light, dark = preview(p, size, False), preview(p, size, True)
        light.save(os.path.join(REPO, "docs", "previews", f"{name}.kwgt.png"), optimize=True)
        dark.save(os.path.join(REPO, "docs", "previews", f"{name}Dark.kwgt.png"), optimize=True)
        from kwgt import write_kwgt
        write_kwgt(os.path.join(REPO, "widgets", f"{name}.kwgt"), p, thumb(light, True), thumb(light, False))
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()
