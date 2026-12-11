"""Small helpers for writing KWGT presets (preset.json inside a .kwgt zip).

Property values passed to module builders can be:
  - a plain value (number / string)      -> stored as-is
  - G("name")                            -> bound to a global (toggle 100)
  - F("expr", default)                   -> formula $expr$ (toggle 10)
"""
import io
import json
import zipfile


class G:
    def __init__(self, name):
        self.name = name


class F:
    def __init__(self, expr, default=None):
        self.expr = expr
        self.default = default


def _module(mtype, title=None, events=None, children=None, **props):
    d = {"internal_type": mtype}
    if title:
        d["internal_title"] = title
    toggles, globs, forms = {}, {}, {}
    for key, val in props.items():
        if val is None:
            continue
        if isinstance(val, G):
            toggles[key] = 100
            globs[key] = val.name
        elif isinstance(val, F):
            toggles[key] = 10
            forms[key] = "$" + val.expr + "$"
            if val.default is not None:
                d[key] = val.default
        else:
            d[key] = val
    if toggles:
        d["internal_toggles"] = toggles
    if globs:
        d["internal_globals"] = globs
    if forms:
        d["internal_formulas"] = forms
    if events:
        d["internal_events"] = events
    if children is not None:
        d["viewgroup_items"] = children
    return d


def shape(kind, w, h=None, color=None, corners=None, stroke=None, title=None, events=None, **kw):
    """kind: RECT / CIRCLE / ..."""
    return _module(
        "ShapeModule", title=title, events=events,
        shape_type=kind, shape_width=w, shape_height=h, shape_corners=corners,
        paint_style="STROKE" if stroke is not None else None, paint_stroke=stroke,
        paint_color=color, **kw)


def text(expr, size, color, align=None, title=None, events=None, **kw):
    return _module("TextModule", title=title, events=events,
                   text_expression=expr, text_size=size, paint_color=color,
                   text_align=align, **kw)


def icon(name, size, color, title=None, events=None, **kw):
    return _module("FontIconModule", title=title, events=events,
                   icon_icon=name, icon_size=size, paint_color=color, **kw)


def bitmap(src, width, title=None, **kw):
    return _module("BitmapModule", title=title, bitmap_bitmap=src, bitmap_width=width, **kw)


def progress(level, maximum, size, thickness, fg, bg, title=None, **kw):
    return _module("ProgressModule", title=title,
                   progress_progress="CUSTOM", progress_max=maximum, progress_level=level,
                   style_style="CIRCLE", style_size=size, style_height=thickness,
                   color_fgcolor=fg, color_bgcolor=bg, **kw)


def ticks(count, size, w, h, color, title=None, **kw):
    return _module("ProgressModule", title=title,
                   progress_progress="CUSTOM", progress_max=float(count), progress_level=float(count),
                   progress_mode="SHAPES", progress_count=float(count),
                   style_style="CIRCLE", style_size=size, style_shape="RECT",
                   style_width=w, style_height=h, color_fgcolor=color, color_bgcolor=color, **kw)


def stack(direction, children, margin=None, title=None, events=None, **kw):
    """direction: VERTICAL_LEFT / VERTICAL_CENTER / HORIZONTAL_CENTER / HORIZONTAL_BOTTOM ..."""
    return _module("StackLayerModule", title=title, events=events, children=children,
                   config_stacking=direction, config_margin=margin, **kw)


def overlap(children, title=None, events=None, **kw):
    return _module("OverlapLayerModule", title=title, events=events, children=children, **kw)


def music(action=None):
    e = {"type": "SINGLE_TAP", "action": "MUSIC"}
    if action:
        e["music_action"] = action
    return [e]


# ---- globals --------------------------------------------------------------

def gnum(name, formula):
    return name, {"type": "NUMBER", "title": name, "min": 0, "max": 720,
                  "toggles": 10, "global_formula": "$" + formula + "$"}


def gcolor(name, value=None, formula=None):
    g = {"type": "COLOR", "title": name}
    if value:
        g["value"] = value
    if formula:
        g["toggles"] = 10
        g["global_formula"] = "$" + formula + "$"
    return name, g


THEME = [
    gcolor("bg", formula="if(si(darkmode)=1, #FF121214, #FFF6F5F2)"),
    gcolor("fg", formula="if(si(darkmode)=1, #FFF2F2F2, #FF141414)"),
    gcolor("sub", formula="if(si(darkmode)=1, #99FFFFFF, #8C000000)"),
    gcolor("dim", formula="if(si(darkmode)=1, #2EFFFFFF, #1F000000)"),
    gcolor("accent", value="#FFFF5A36"),
]


def preset(title, description, globals_, children, features="", root_events=None):
    gl = {}
    for i, (name, g) in enumerate(globals_, start=3):
        g = dict(g)
        g = {"index": i, **g}
        gl[name] = g
    root = {"internal_type": "RootLayerModule", "globals_list": gl}
    if root_events:
        root["internal_events"] = root_events
    root["viewgroup_items"] = children
    return {
        "preset_info": {
            "archive": None, "author": "AdityaTummuri", "description": description,
            "email": "", "features": features, "pflags": 0, "height": 542,
            "locked": False, "release": 377435216, "title": title, "version": 13,
            "width": 415, "xscreens": 0, "yscreens": 0,
        },
        "preset_root": root,
    }


def write_kwgt(path, preset_dict, thumb_portrait: bytes, thumb_landscape: bytes):
    with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("preset.json", json.dumps(preset_dict, indent=2, ensure_ascii=False))
        z.writestr("preset_thumb_portrait.jpg", thumb_portrait)
        z.writestr("preset_thumb_landscape.jpg", thumb_landscape)
