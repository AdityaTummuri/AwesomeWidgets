#!/usr/bin/env python3
"""Turn every widgets/*.kwgt into an app widget.

Writes, from the presets in widgets/:
  app-src/.../aw/AwList.java, W.java     one provider class per preset
  AAWidgets/assets/kw/*                  slimmed presets + shared icon font + Roboto
  AAWidgets/res/xml/aw_*.xml             widget provider info (size, preview)
  AAWidgets/res/drawable-nodpi/aw_prev_* picker previews (from docs/previews)
  AAWidgets/res/layout/aw_widget.xml     picture + tap areas
  AAWidgets/AndroidManifest.xml          the block between <!-- aw:begin --> and <!-- aw:end -->

Run it again after adding or changing a preset in widgets/.
"""
import io
import json
import math
import os
import re
import shutil
import zipfile
from xml.sax.saxutils import escape as xml_escape

from PIL import Image

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
APP = os.path.join(REPO, "AAWidgets")
SRC = os.path.join(REPO, "app-src", "com", "adityatummuri", "awesomewidgets", "aw")
PKG = "com.adityatummuri.awesomewidgets.aw"
HOTSPOTS = 10
EDITOR_PX_PER_DP = 2.625      # KWGT editor pixels → dp on the phone the presets were made on

LABELS = {
    "Interstellar_Analog_Khaki_Field_Murph_Auto": "Interstellar Khaki Field",
    "iOS_Battery_Widget": "iOS Battery",
    "Material3_Expanded_Media_Player": "Material 3 Media Player",
    "Clean_Time_Date_Info": "Clean Time & Date",
}


def label(name):
    if name in LABELS:
        return LABELS[name]
    s = name.replace("_", " ")
    s = re.sub(r"(?<=[A-Za-z])(\d+)$", r" \1", s)
    return s


def ident(name):
    return re.sub(r"\W", "_", name)


def slim(path):
    """The preset zip without thumbnails, with icon-set JSON cut down to names and codes."""
    out = io.BytesIO()
    with zipfile.ZipFile(path) as zin, zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as zout:
        for it in zin.infolist():
            n = it.filename
            if n.startswith("preset_thumb") or n.endswith("/"):
                continue
            data = zin.read(n)
            if n == "preset.json":
                data = patch(os.path.basename(path)[:-5], data)
            if n.startswith("icons/") and n.endswith(".json"):
                data = slim_icons(data)
            zout.writestr(fixed(n), data)
    return out.getvalue()


def sine_path(width, height, period):
    """An SVG path (KWGT's 0..100 box) for a sine wave `width` long, `height` from crest to trough."""
    pts, steps = [], int(width / period * 24)
    for i in range(steps + 1):
        x = width * i / steps
        y = 50 - 50 * math.sin(2 * math.pi * x / period)
        pts.append(f"{100 * x / width:.2f},{y:.2f}")
    return "M" + pts[0] + " L" + " L".join(pts[1:])


def patch(name, data):
    """App-only fixes for presets whose layout relies on KWGT quirks the engine can't reproduce.
    The .kwgt files in widgets/ stay unchanged for KWGT users."""
    if name != "Material3_Expanded_Media_Player":
        return data
    j = json.loads(data)

    def walk(node):
        for i, child in enumerate(node.get("viewgroup_items") or []):
            if child.get("internal_title") == "Wave Progress":
                # the wavy seek bar is 11 overlapping arcs; draw the same sine as one stroked path
                child.pop("position_padding_bottom", None)
                child["viewgroup_items"] = [{
                    "internal_type": "ShapeModule", "internal_title": "Wave",
                    "shape_type": "PATH", "shape_path": sine_path(256, 8.8, 51.2),
                    "shape_width": 256.0, "shape_height": 8.8,
                    "paint_style": "STROKE", "paint_stroke": 4.5,
                    "position_anchor": "CENTERLEFT",
                    "internal_toggles": {"paint_color": 100}, "internal_globals": {"paint_color": "fg-color"},
                }]
            else:
                walk(child)

    walk(j["preset_root"])
    return json.dumps(j).encode()


def fixed(name):
    """Zip entry with a fixed date, so rebuilding gives byte-identical files."""
    zi = zipfile.ZipInfo(name, date_time=(2020, 1, 1, 0, 0, 0))
    zi.compress_type = zipfile.ZIP_DEFLATED
    return zi


def slim_icons(data):
    d = json.loads(data)
    icons = []
    for ic in d.get("icons", []):
        p = ic.get("properties", {})
        if "code" in p and "name" in p:
            icons.append({"properties": {"name": p["name"], "code": p["code"]}})
    return json.dumps({"icons": icons}, separators=(",", ":")).encode()


def cells(px):
    dp = px / EDITOR_PX_PER_DP
    return dp


def main():
    names = sorted(f[:-5] for f in os.listdir(os.path.join(REPO, "widgets")) if f.endswith(".kwgt"))
    kw_assets = os.path.join(APP, "assets", "kw")
    shutil.rmtree(kw_assets, ignore_errors=True)
    os.makedirs(kw_assets)
    xml_dir = os.path.join(APP, "res", "xml")
    prev_dir = os.path.join(APP, "res", "drawable-nodpi")
    os.makedirs(prev_dir, exist_ok=True)
    for d in (xml_dir, prev_dir):
        for f in os.listdir(d):
            if f.startswith(("aw_", "aw_prev_")):
                os.remove(os.path.join(d, f))

    receivers = []
    for name in names:
        src = os.path.join(REPO, "widgets", name + ".kwgt")
        with open(os.path.join(kw_assets, name + ".kwgt"), "wb") as f:
            f.write(slim(src))
        with zipfile.ZipFile(src) as z:
            info = json.loads(z.read("preset.json"))["preset_info"]
        wpx, hpx = info.get("width") or 415, info.get("height") or 542
        wdp, hdp = wpx / EDITOR_PX_PER_DP, hpx / EDITOR_PX_PER_DP
        cw = max(1, min(5, round(wdp / 90)))
        ch = max(1, min(5, round(hdp / 100)))
        low = "aw_" + ident(name).lower()

        prev = os.path.join(REPO, "docs", "previews", name + ".kwgt.png")
        drawable = None
        if os.path.exists(prev):
            im = Image.open(prev).convert("RGBA")
            # trim transparent margins, then keep the picker preview small
            bbox = im.getbbox()
            if bbox:
                im = im.crop(bbox)
            scale = min(1.0, 360 / im.width, 360 / im.height)
            im = im.resize((max(1, round(im.width * scale)), max(1, round(im.height * scale))), Image.LANCZOS)
            im.save(os.path.join(prev_dir, f"aw_prev_{ident(name).lower()}.webp"), "WEBP", quality=82, method=6)
            drawable = f"@drawable/aw_prev_{ident(name).lower()}"

        attrs = [
            'android:minWidth="%ddp"' % (70 * cw - 30),
            'android:minHeight="%ddp"' % (70 * ch - 30),
            'android:minResizeWidth="40dp"',
            'android:minResizeHeight="40dp"',
            'android:targetCellWidth="%d"' % cw,
            'android:targetCellHeight="%d"' % ch,
            'android:updatePeriodMillis="0"',
            'android:resizeMode="horizontal|vertical"',
            'android:widgetCategory="home_screen"',
            'android:initialLayout="@layout/aw_widget"',
        ]
        if drawable:
            attrs.append('android:previewImage="%s"' % drawable)
        with open(os.path.join(xml_dir, low + ".xml"), "w") as f:
            f.write('<?xml version="1.0" encoding="utf-8"?>\n<appwidget-provider xmlns:android="http://schemas.android.com/apk/res/android"\n    '
                    + "\n    ".join(attrs) + " />\n")
        receivers.append(
            f'        <receiver android:exported="true" android:label="{xml_escape(label(name))}" android:name="{PKG}.W${ident(name)}">\n'
            f'            <intent-filter>\n'
            f'                <action android:name="android.appwidget.action.APPWIDGET_UPDATE"/>\n'
            f'            </intent-filter>\n'
            f'            <meta-data android:name="android.appwidget.provider" android:resource="@xml/{low}"/>\n'
            f'        </receiver>\n')

    # shared assets: Material icon font (presets without an icon set) and Roboto (KWGT's default font)
    with zipfile.ZipFile(os.path.join(REPO, "widgets", "Mini_Media_Player.kwgt")) as z, \
            zipfile.ZipFile(os.path.join(kw_assets, "_icons.zip"), "w", zipfile.ZIP_DEFLATED) as out:
        out.writestr(fixed("icons/material.ttf"), z.read("icons/material.ttf"))
        out.writestr(fixed("icons/material.json"), slim_icons(z.read("icons/material.json")))
    with zipfile.ZipFile(os.path.join(REPO, "widgets", "Universal_Media_Player.kwgt")) as z:
        with open(os.path.join(kw_assets, "_roboto.ttf"), "wb") as f:
            f.write(z.read("fonts/Roboto.ttf"))

    # layout: the picture, then tap areas positioned with padding at draw time
    spots = "".join(
        f'    <FrameLayout android:id="@+id/aw_h{i}" android:layout_width="match_parent" android:layout_height="match_parent" android:visibility="gone">\n'
        f'        <ImageView android:id="@+id/aw_t{i}" android:layout_width="match_parent" android:layout_height="match_parent" />\n'
        f'    </FrameLayout>\n' for i in range(HOTSPOTS))
    with open(os.path.join(APP, "res", "layout", "aw_widget.xml"), "w") as f:
        f.write('<?xml version="1.0" encoding="utf-8"?>\n'
                '<FrameLayout xmlns:android="http://schemas.android.com/apk/res/android"\n'
                '    android:layout_width="match_parent" android:layout_height="match_parent">\n'
                '    <ImageView android:id="@+id/aw_img" android:layout_width="match_parent" android:layout_height="match_parent"\n'
                '        android:scaleType="fitXY" android:importantForAccessibility="yes" />\n'
                + spots + '</FrameLayout>\n')

    # Java: one tiny provider class per preset
    with open(os.path.join(SRC, "W.java"), "w") as f:
        f.write("package %s;\n\n/** Generated by tools/app/gen-widgets.py: one widget provider per preset. */\npublic final class W {\n    private W() {}\n" % PKG)
        for n in names:
            f.write(f'\n    public static final class {ident(n)} extends AwProvider {{\n        @Override protected String preset() {{ return "{n}"; }}\n    }}\n')
        f.write("}\n")
    with open(os.path.join(SRC, "AwList.java"), "w") as f:
        f.write("package %s;\n\n/** Generated by tools/app/gen-widgets.py. */\nfinal class AwList {\n    private AwList() {}\n\n" % PKG)
        f.write("    static final String[] NAMES = {\n" + "".join(f'        "{n}",\n' for n in names) + "    };\n\n")
        f.write("    static final String[] LABELS = {\n" + "".join(f'        "{label(n)}",\n' for n in names) + "    };\n\n")
        f.write("    static final Class<?>[] CLASSES = {\n" + "".join(f"        W.{ident(n)}.class,\n" for n in names) + "    };\n\n")
        f.write("    static String label(String name) {\n        for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equals(name)) return LABELS[i];\n        return name;\n    }\n}\n")

    # manifest block
    mpath = os.path.join(APP, "AndroidManifest.xml")
    m = open(mpath, encoding="utf-8").read()
    block = ("        <!-- aw:begin (generated by tools/app/gen-widgets.py) -->\n" + "".join(receivers) +
             f'        <receiver android:exported="false" android:name="{PKG}.AwReceiver">\n'
             '            <intent-filter>\n'
             '                <action android:name="com.adityatummuri.awesomewidgets.aw.TICK"/>\n'
             '                <action android:name="android.intent.action.BOOT_COMPLETED"/>\n'
             '                <action android:name="android.intent.action.MY_PACKAGE_REPLACED"/>\n'
             '                <action android:name="android.intent.action.USER_PRESENT"/>\n'
             '                <action android:name="android.intent.action.TIME_SET"/>\n'
             '                <action android:name="android.intent.action.TIMEZONE_CHANGED"/>\n'
             '                <action android:name="android.intent.action.DATE_CHANGED"/>\n'
             '                <action android:name="android.intent.action.LOCALE_CHANGED"/>\n'
             '            </intent-filter>\n'
             '        </receiver>\n'
             f'        <service android:exported="true" android:label="AwesomeWidgets music &amp; notifications" android:name="{PKG}.AwMusic" android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE">\n'
             '            <intent-filter>\n'
             '                <action android:name="android.service.notification.NotificationListenerService"/>\n'
             '            </intent-filter>\n'
             '        </service>\n'
             "        <!-- aw:end -->\n")
    if "<!-- aw:begin" in m:
        m = re.sub(r"[ \t]*<!-- aw:begin.*?<!-- aw:end -->\n", lambda _: block, m, flags=re.S)
    else:
        m = m.replace("    </application>", block + "    </application>", 1)
    open(mpath, "w", encoding="utf-8").write(m)

    total = sum(os.path.getsize(os.path.join(kw_assets, f)) for f in os.listdir(kw_assets))
    print(f"{len(names)} widgets; assets {total / 1e6:.1f} MB")


if __name__ == "__main__":
    main()
