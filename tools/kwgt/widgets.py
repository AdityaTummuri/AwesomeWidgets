"""The AwesomeWidgets originals. Each entry: (file_name, size_hint, preset_dict).

size_hint is the preview canvas in kustom points: (rwidth, rheight).
All widgets use only KWGT's built-in font and Material icons: no bundled
fonts, icons or images, so every .kwgt stays a few KB.
"""
from kwgt import (F, G, THEME, bitmap, gcolor, gnum, icon, music, overlap,
                  preset, progress, shape, stack, text, ticks)

S = "gv(side)"
W = "gv(w)"
H = "gv(h)"
SIDE = gnum("side", "if(si(rwidth)>si(rheight), si(rheight), si(rwidth))")
WH = [gnum("w", "si(rwidth)"), gnum("h", "si(rheight)")]

MINUTES = "(df(H)*60+df(m))"          # minutes since midnight, 0..1439
YEAR_DAYS = "if(df(yyyy)/4=mu(floor, df(yyyy)/4), 366, 365)"


def sz(base, k):
    """formula for a size: base * k (with a sane default)."""
    return F(f"{base}*{k}", 10.0)


def card(w, h, radius, color=G("bg")):
    return shape("RECT", sz(w, 1) if isinstance(w, str) else w,
                 sz(h, 1) if isinstance(h, str) else h,
                 color=color, corners=F(radius, 20.0), title="Card")


# ---------------------------------------------------------------- Day Ring
def day_ring():
    children = [
        card(S, S, f"{S}*0.22"),
        ticks(24, sz(S, 0.6), 12.0, sz(S, 0.03), G("dim"), title="Hour ticks"),
        progress(F(MINUTES, 0.0), 1440.0, sz(S, 0.8), sz(S, 0.07),
                 G("accent"), G("dim"), title="Day progress"),
        stack("VERTICAL_CENTER", margin=F(f"{S}*0.012", 4.0), title="Center", children=[
            text("$df(h:mm)$", sz(S, 0.19), G("fg"), align="CENTER", title="Time"),
            text(f"$mu(floor, {MINUTES}/14.4)$% of today", sz(S, 0.06), G("sub"),
                 align="CENTER", title="Percent"),
            text("$23-df(H)$h $59-df(m)$m left", sz(S, 0.055), G("accent"),
                 align="CENTER", title="Left"),
        ]),
    ]
    return ("Day_Ring", (360, 360), preset(
        "DayRing", "A ring that fills as the day goes by.", [SIDE, *THEME], children))


# --------------------------------------------------------------- Word Clock
def word_clock():
    r = "(mu(round, df(m)/5)*5)"                       # minutes rounded to 5
    x = f"(df(H)+if({r}>=35, 1, 0))"                   # hour we talk about
    h12 = f"({x}-12*mu(floor, {x}/12))"
    words = ["twelve", "one", "two", "three", "four", "five", "six",
             "seven", "eight", "nine", "ten", "eleven"]
    hour_word = "if(" + ", ".join(f'{h12}={i}, "{wd}"' for i, wd in enumerate(words[1:], 1)) + ', "twelve")'
    mins = [(5, "five"), (10, "ten"), (15, "quarter"), (20, "twenty"), (25, "twenty-five"),
            (30, "half"), (35, "twenty-five"), (40, "twenty"), (45, "quarter"),
            (50, "ten"), (55, "five")]
    min_word = "if(" + ", ".join(f'{r}={m}, "{wd}"' for m, wd in mins) + ', "exactly")'
    rel = f'if({r}<35, "past", "to")'
    exact = f"({r}=0 | {r}=60)"
    period = ('if(df(H)<5, "at night", df(H)<12, "in the morning", '
              'df(H)<17, "in the afternoon", df(H)<21, "in the evening", "at night")')
    children = [
        card(S, S, f"{S}*0.22"),
        stack("VERTICAL_LEFT", margin=F(f"{S}*0.004", 1.0), title="Words",
              position_anchor="CENTERLEFT", position_padding_left=F(f"{S}*0.11", 30.0), children=[
            text("it is", sz(S, 0.07), G("sub"), title="It is"),
            text(f"${min_word}$", sz(S, 0.11), G("fg"), title="Minutes"),
            text(f"${rel}$", sz(S, 0.07), G("sub"), title="Past / to",
                 config_visible=F(f"if({exact}, REMOVE, ALWAYS)", "ALWAYS")),
            text(f"${hour_word}$", sz(S, 0.2), G("accent"), title="Hour"),
            text(f"${period}$", sz(S, 0.065), G("sub"), title="Period"),
        ]),
    ]
    return ("Word_Clock", (360, 360), preset(
        "WordClock", "Tells the time in words, to the nearest five minutes.",
        [SIDE, *THEME], children))


# ------------------------------------------------------------- Binary Clock
def binary_clock():
    digits = {
        "H1": "mu(floor, df(H)/10)", "H2": "(df(H)-10*mu(floor, df(H)/10))",
        "M1": "mu(floor, df(m)/10)", "M2": "(df(m)-10*mu(floor, df(m)/10))",
    }
    bits = {"H1": [2, 1], "H2": [8, 4, 2, 1], "M1": [4, 2, 1], "M2": [8, 4, 2, 1]}

    def column(key):
        d = digits[key]
        dots = [shape("CIRCLE", sz(S, 0.1), color=F(
            f"if(mu(floor, {d}/{b})-2*mu(floor, {d}/{2 * b})=1, gv(accent), gv(dim))", "#FF888888"),
            title=f"{key} bit {b}") for b in bits[key]]
        label = text(f"${d}$", sz(S, 0.07), G("sub"), align="CENTER", title=f"{key} digit")
        return stack("VERTICAL_CENTER", dots + [label], margin=F(f"{S}*0.035", 8.0), title=key)

    children = [
        card(S, S, f"{S}*0.22"),
        stack("VERTICAL_CENTER", margin=F(f"{S}*0.05", 10.0), title="Clock", children=[
            text("B I N A R Y", sz(S, 0.05), G("sub"), align="CENTER", title="Header"),
            stack("HORIZONTAL_BOTTOM", margin=F(f"{S}*0.1", 20.0), title="Grid", children=[
                stack("HORIZONTAL_BOTTOM", [column("H1"), column("H2")], margin=F(f"{S}*0.045", 10.0), title="Hours"),
                stack("HORIZONTAL_BOTTOM", [column("M1"), column("M2")], margin=F(f"{S}*0.045", 10.0), title="Minutes"),
            ]),
        ]),
    ]
    return ("Binary_Clock", (360, 360), preset(
        "BinaryClock", "24h time as binary-coded decimal: each lit dot adds 8, 4, 2 or 1.",
        [SIDE, *THEME], children))


# ------------------------------------------------------------- Chroma Clock
def chroma_clock():
    hue = f"mu(round, {MINUTES}/4)"                    # 0..360 over the day

    def color_at(offset_deg, val_light=93, val_dark=40, sat=45):
        v = f"({hue}+{offset_deg})"
        wrapped = f"({v}-360*mu(floor, {v}/360))"
        return f"cm(255, {wrapped}, {sat}, if(si(darkmode)=1, {val_dark}, {val_light}), h)"

    swatches = [shape("CIRCLE", sz(S, 0.075), color=F(color_at(k * 45, 80, 70, 65), "#FF888888"),
                      title=f"+{k * 3}h") for k in range(5)]
    children = [
        shape("RECT", sz(S, 1), sz(S, 1), color=F(color_at(0), "#FFEEEEEE"),
              corners=F(f"{S}*0.22", 20.0), title="Card"),
        stack("VERTICAL_CENTER", margin=F(f"{S}*0.03", 8.0), title="Center", children=[
            text("$df(h:mm)$", sz(S, 0.22), G("ink"), align="CENTER", title="Time"),
            text(f"hue ${hue}$°", sz(S, 0.065), G("inksub"), align="CENTER", title="Hue"),
            stack("HORIZONTAL_CENTER", swatches, margin=F(f"{S}*0.025", 6.0), title="Next hours"),
            text("now  →  +12h", sz(S, 0.045), G("inksub"), align="CENTER", title="Legend"),
        ]),
    ]
    globals_ = [SIDE, *THEME,
                gcolor("ink", formula="if(si(darkmode)=1, #F2FFFFFF, #E6000000)"),
                gcolor("inksub", formula="if(si(darkmode)=1, #A6FFFFFF, #8C000000)")]
    return ("Chroma_Clock", (360, 360), preset(
        "ChromaClock", "The whole widget slowly sweeps the colour wheel once a day.",
        globals_, children))


# ----------------------------------------------------------- Resistor Clock
BAND = ["#FF1A1A1A", "#FF7B4A2A", "#FFD32F2F", "#FFF57C00", "#FFFBC02D",
        "#FF388E3C", "#FF1E63D6", "#FF7B3FD1", "#FF8A8A8A", "#FFF5F5F5"]
BAND_NAMES = ["black", "brown", "red", "orange", "yellow", "green", "blue", "violet", "grey", "white"]


def resistor_clock():
    digits = ["mu(floor, df(H)/10)", "(df(H)-10*mu(floor, df(H)/10))",
              "mu(floor, df(m)/10)", "(df(m)-10*mu(floor, df(m)/10))"]

    def pick(d, values, quote=False):
        q = (lambda v: f'"{v}"') if quote else (lambda v: v)
        return "if(" + ", ".join(f"{d}={i}, {q(v)}" for i, v in enumerate(values[:-1])) + f", {q(values[-1])})"

    bh = f"{H}*0.34"
    bw = f"{H}*0.34*3.2"
    bands = [shape("RECT", F(f"{bw}*0.075", 8.0), F(bh, 40.0), color=F(pick(d, BAND), "#FF000000"),
                   title=f"Band {i + 1}") for i, d in enumerate(digits)]
    lead = lambda t: shape("RECT", F(f"{bw}*0.32", 30.0), sz(H, 0.035), color=G("lead"), title=t)
    names = " · ".join(f"${pick(d, BAND_NAMES, quote=True)}$" for d in digits)
    children = [
        card(W, H, f"{H}*0.3"),
        stack("VERTICAL_CENTER", margin=F(f"{H}*0.09", 12.0), title="Content", children=[
            stack("HORIZONTAL_CENTER", margin=0.0, title="Resistor", children=[
                lead("Lead L"),
                overlap(title="Body", children=[
                    shape("RECT", F(bw, 100.0), F(bh, 40.0), color=G("body"), corners=F(f"{bh}*0.45", 10.0), title="Body"),
                    stack("HORIZONTAL_CENTER", bands, margin=F(f"{bw}*0.09", 10.0), title="Bands"),
                ]),
                lead("Lead R"),
            ]),
            text(f"$df(HH)$:$df(mm)$   {names}", sz(H, 0.1), G("sub"), align="CENTER", title="Legend"),
        ]),
    ]
    globals_ = [*WH, *THEME,
                gcolor("body", formula="if(si(darkmode)=1, #FFC9B08A, #FFE3CCA4)"),
                gcolor("lead", formula="if(si(darkmode)=1, #FF8F8F8F, #FFA8A8A8)")]
    return ("Resistor_Clock", (720, 240), preset(
        "ResistorClock", "24h time as resistor colour bands: HH MM, one band per digit.",
        globals_, children))


# ---------------------------------------------------------- System Terminal
def system_terminal():
    rows = [
        ("host", "$si(model)$ · Android $si(aver)$"),
        ("up", "$tf(df(S)-df(S, si(boot)))$"),
        ("bat", '$bi(level)$% · $bi(tempc)$°C · $mu(round, bi(volt)/1000, 2)$V · '
                '$if(bi(charging)=1, "charging", "on battery")$'),
        ("cpu", "$rm(cused)$% · $rm(fcur)$ MHz"),
        ("mem", "$mu(round, rm(mused)/1024, 1)$ / $mu(round, rm(mtot)/1024, 1)$ GB"),
        ("disk", "$mu(round, rm(fsused, int)/1024)$ / $mu(round, rm(fstot, int)/1024)$ GB"),
        ("net", '$if(nc(wifi)=CONNECTED, "Wi-Fi", nc(dtypes))$ · '
                "↓ $ts(trx, a, r0d)$  ↑ $ts(ttx, a, r0d)$ today"),
    ]
    ts = sz(H, 0.068)
    lines = [stack("HORIZONTAL_CENTER", margin=F(f"{H}*0.03", 6.0), title=k, children=[
        text(f"{k}", ts, G("accent"), title="Key"),
        text(v, ts, G("fg"), title="Value"),
    ]) for k, v in rows]
    lines.append(text("› _", ts, G("accent"), title="Cursor"))
    dots = [shape("CIRCLE", sz(H, 0.04), color=c, title="Dot")
            for c in (G("accent"), G("sub"), G("dim"))]
    children = [
        card(W, H, f"{H}*0.08", color=G("term")),
        stack("VERTICAL_LEFT", margin=F(f"{H}*0.022", 4.0), title="Screen",
              position_anchor="CENTERLEFT", position_padding_left=F(f"{W}*0.05", 30.0), children=[
            stack("HORIZONTAL_CENTER", dots + [text("  sysinfo — sh", sz(H, 0.055), G("sub"))],
                  margin=F(f"{H}*0.02", 4.0), title="Title bar"),
            *lines,
        ]),
    ]
    globals_ = [*WH, *THEME, gcolor("term", formula="if(si(darkmode)=1, #FF0D1015, #FFFBFBF8)")]
    return ("System_Terminal", (720, 360), preset(
        "SystemTerminal", "A shell-style readout of your phone: uptime, battery, CPU, RAM, storage and data.",
        globals_, children))


# ---------------------------------------------------------------- Time Left
def time_left():
    bw = f"{W}*0.84"
    rows = [
        ("Today", f"{MINUTES}/14.4"),
        ("This week", f"((df(f)-1)*1440+{MINUTES})/100.8"),
        ("This month", f"((df(d)-1)*1440+{MINUTES})/(df(o)*14.4)"),
        ("$df(yyyy)$", f"((df(D)-1)*1440+{MINUTES})/({YEAR_DAYS}*14.4)"),
    ]

    def row(label, pct):
        ts = sz(H, 0.07)
        return stack("VERTICAL_CENTER", margin=F(f"{H}*0.018", 3.0), title=label, children=[
            overlap(title="Header", children=[
                shape("RECT", F(bw, 300.0), F(f"{H}*0.09", 20.0), color="#00000000", title="Spacer"),
                text(label, ts, G("fg"), position_anchor="CENTERLEFT", title="Label"),
                text(f"$mu(floor, {pct})$%", ts, G("sub"), position_anchor="CENTERRIGHT", title="Percent"),
            ]),
            overlap(title="Bar", children=[
                shape("RECT", F(bw, 300.0), sz(H, 0.045), color=G("dim"), corners=F(f"{H}*0.0225", 4.0), title="Track"),
                shape("RECT", F(f"{bw}*({pct})/100", 100.0), sz(H, 0.045), color=G("accent"),
                      corners=F(f"{H}*0.0225", 4.0), position_anchor="CENTERLEFT", title="Fill"),
            ]),
        ])

    children = [
        card(W, H, f"{H}*0.12"),
        stack("VERTICAL_CENTER", margin=F(f"{H}*0.04", 8.0), title="Rows", children=[
            *[row(l, p) for l, p in rows],
            text(f"${YEAR_DAYS}-df(D)$ days left in $df(yyyy)$", sz(H, 0.06), G("sub"),
                 align="CENTER", title="Footer"),
        ]),
    ]
    return ("Time_Left", (720, 400), preset(
        "TimeLeft", "How much of today, this week, this month and this year is already gone.",
        [*WH, *THEME], children))


# ------------------------------------------------------------- Pulse Player
def pulse_player():
    cs = f"{H}*0.7"
    pw = f"({W}-{cs}-{W}*0.16)"
    # KWGT's ce() works in HSV: "lum" is brightness, so a soft card is low sat + high lum
    tint = ("if(mi(state)=NONE, gv(bg), ce(ce(bp(dominant, mi(cover)), sat, if(si(darkmode)=1, 40, 12)), lum, "
            "if(si(darkmode)=1, 16, 96)))")
    playing_accent = ("if(mi(state)=NONE, #FFFF5A36, ce(ce(bp(vibrant, mi(cover)), sat, if(si(darkmode)=1, 65, 80)), lum, "
                      "if(si(darkmode)=1, 90, 74)))")
    on_accent = "if(si(darkmode)=1, #FF101010, #FFFFFFFF)"
    children = [
        shape("RECT", sz(W, 1), sz(H, 1), color=F(tint, "#FF202020"), corners=F(f"{H}*0.12", 20.0), title="Card"),
        stack("HORIZONTAL_CENTER", margin=F(f"{W}*0.045", 20.0), title="Player", children=[
            overlap(title="Cover", events=music("OPEN_APP"), children=[
                shape("RECT", F(cs, 200.0), F(cs, 200.0), color=G("dim"), corners=F(f"{cs}*0.14", 20.0),
                      fx_gradient="BITMAP", fx_gradient_bitmap=F("mi(cover)"), title="Art"),
                icon("music_note", F(f"{cs}*0.4", 60.0),
                     F("if(mi(state)=NONE, gv(sub), #00000000)", "#00000000"), title="No art"),
            ]),
            stack("VERTICAL_LEFT", margin=F(f"{H}*0.025", 4.0), title="Info", children=[
                stack("HORIZONTAL_CENTER", margin=F(f"{H}*0.02", 4.0), title="Source", children=[
                    bitmap(F("ni(mi(package), icon)"), F(f"{H}*0.07", 20.0), title="App icon"),
                    text('$if(mi(state)=NONE, "Not playing", si(pkgname, mi(package)))$',
                         sz(H, 0.058), G("sub"), title="App"),
                ]),
                text('$if(tc(len, mi(title))=0, "Play something", tc(ell, mi(title), 22))$',
                     sz(H, 0.1), G("fg"), title="Title"),
                text("$tc(ell, mi(artist), 30)$", sz(H, 0.068), G("sub"), title="Artist"),
                overlap(title="Seek", children=[
                    shape("RECT", F(pw, 300.0), sz(H, 0.022), color=G("dim"), corners=F(f"{H}*0.011", 2.0), title="Track"),
                    shape("RECT", F(f"{pw}*mi(percent)/100", 100.0), sz(H, 0.022), color=G("pa"),
                          corners=F(f"{H}*0.011", 2.0), position_anchor="CENTERLEFT", title="Fill"),
                ]),
                overlap(title="Times", children=[
                    shape("RECT", F(pw, 300.0), sz(H, 0.06), color="#00000000", title="Spacer"),
                    text("$tf(mi(pos), mm:ss)$", sz(H, 0.052), G("sub"), position_anchor="CENTERLEFT", title="Pos"),
                    text("$tf(mi(len), mm:ss)$", sz(H, 0.052), G("sub"), position_anchor="CENTERRIGHT", title="Len"),
                ]),
                stack("HORIZONTAL_CENTER", margin=F(f"{W}*0.05", 20.0), title="Controls", children=[
                    icon("skip_previous", sz(H, 0.13), G("fg"), events=music("PREVIOUS"), title="Previous"),
                    overlap(title="Play/Pause", events=music(), children=[
                        shape("CIRCLE", sz(H, 0.2), color=G("pa"), title="Button"),
                        icon(F('if(mi(state)=PLAYING, "pause", "play_arrow")', "play_arrow"),
                             sz(H, 0.12), F(on_accent, "#FFFFFFFF"), title="Icon"),
                    ]),
                    icon("skip_next", sz(H, 0.13), G("fg"), events=music("NEXT"), title="Next"),
                ]),
            ]),
        ]),
    ]
    globals_ = [*WH, *THEME, gcolor("pa", formula=playing_accent)]
    return ("Pulse_Player", (720, 360), preset(
        "PulsePlayer", "Album-tinted media player that controls whatever app is playing.",
        globals_, children, features="MUSIC", root_events=[{"action": "MUSIC", "music_action": "OPEN_APP"}]))


ALL = [day_ring, word_clock, binary_clock, chroma_clock, resistor_clock,
       system_terminal, time_left, pulse_player]
