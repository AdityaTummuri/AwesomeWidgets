<p align="center">
  <img src="docs/assets/banner.png" alt="AwesomeWidgets: Day Ring, Pulse Player, Binary Clock, Chroma Clock, Word Clock, Time Left and Resistor Clock on a home screen" width="100%">
</p>

<h1 align="center">AwesomeWidgets</h1>

<p align="center">
  <b>60 clever, lightweight home-screen widgets in one Android app.</b><br>
  Clocks you have never seen, a terminal for your phone, music players that follow Spotify and YouTube Music,<br>
  dot-matrix, Material You, iOS and Interstellar designs, live weather. No KWGT, no API key, no ads.
</p>

<p align="center">
  <a href="https://github.com/AdityaTummuri/AwesomeWidgets/releases/latest"><img src="https://img.shields.io/badge/Download-APK-3ddc84?style=for-the-badge&logo=android&logoColor=white" alt="Download the APK"></a>
  <a href="https://github.com/AdityaTummuri/AwesomeWidgets/releases/latest"><img src="https://img.shields.io/github/v/release/AdityaTummuri/AwesomeWidgets?style=for-the-badge&label=version&color=ff5a36" alt="Latest version"></a>
  <img src="https://img.shields.io/badge/Android-6.0%2B-3ddc84?style=for-the-badge" alt="Android 6.0+">
  <a href="LICENSE"><img src="https://img.shields.io/github/license/AdityaTummuri/AwesomeWidgets?style=for-the-badge&color=blue" alt="MIT License"></a>
</p>

<p align="center">
  <a href="#-install"><b>Install</b></a> ·
  <a href="#-originals"><b>Originals</b></a> ·
  <a href="#%EF%B8%8F-gallery"><b>Gallery</b></a> ·
  <a href="#-app-widgets"><b>App widgets</b></a> ·
  <a href="#-faq"><b>FAQ</b></a> ·
  <a href="#%EF%B8%8F-build-it-yourself"><b>Build</b></a>
</p>

<table>
  <tr>
    <td align="center" width="25%">🧩<br><b>60 widgets</b><br><sub>Every design in one app</sub></td>
    <td align="center" width="25%">🪶<br><b>Light</b><br><sub>Redraws once a minute, 5 MB app</sub></td>
    <td align="center" width="25%">🎨<br><b>Follows your phone</b><br><sub>Dark mode, wallpaper and Material You colours</sub></td>
    <td align="center" width="25%">🔄<br><b>Updates itself</b><br><sub>New versions from inside the app</sub></td>
  </tr>
</table>

---

## 📲 Install

1. Download **AwesomeWidgets-&lt;version&gt;.apk** from the [latest release](https://github.com/AdityaTummuri/AwesomeWidgets/releases/latest) and open it. Android may ask you to allow installs from your browser.
2. Open **AwesomeWidgets**. Search for your city under **Weather**, and turn on **Music access** if you want the music widgets.
3. Long-press your home screen → **Widgets** → **AwesomeWidgets**, and drag one out. Resize it however you like.

Later versions: tap **Check for updates** in the app. It also checks by itself once a day when you open it.

<details>
<summary><b>Prefer KWGT?</b> All 44 designs are also KWGT presets</summary>
<br>

Every widget in the [gallery](#%EF%B8%8F-gallery) is a `.kwgt` file in [`widgets/`](widgets), fully unlocked, if you want to edit it in [KWGT](https://play.google.com/store/apps/details?id=org.kustom.widget) (importing needs KWGT Pro).

1. Tap a widget in the gallery to download its `.kwgt` file.
2. Add a **KWGT** widget to your home screen, tap it → **Import** → pick the file.
3. Older presets may need a font from [`fonts/`](fonts): copy it to `Kustom/fonts`.

</details>

---

## ✨ Originals

Eight widgets made for AwesomeWidgets. Each one is a few KB, with no bundled images and nothing that redraws every second.

<table>
  <tr>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Day_Ring.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Day_RingDark.kwgt.png"><img src="docs/previews/Day_Ring.kwgt.png" height="150" alt="Day Ring"></picture></a><br>
      <b>Day Ring</b><br>
      <sub>The day as a filling ring, with time left</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Word_Clock.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Word_ClockDark.kwgt.png"><img src="docs/previews/Word_Clock.kwgt.png" height="150" alt="Word Clock"></picture></a><br>
      <b>Word Clock</b><br>
      <sub>“it is twenty to eight in the evening”</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Binary_Clock.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Binary_ClockDark.kwgt.png"><img src="docs/previews/Binary_Clock.kwgt.png" height="150" alt="Binary Clock"></picture></a><br>
      <b>Binary Clock</b><br>
      <sub>Hours and minutes as lit bits</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Chroma_Clock.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Chroma_ClockDark.kwgt.png"><img src="docs/previews/Chroma_Clock.kwgt.png" height="150" alt="Chroma Clock"></picture></a><br>
      <b>Chroma Clock</b><br>
      <sub>Sweeps the colour wheel once a day</sub>
    </td>
  </tr>
  <tr>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Resistor_Clock.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Resistor_ClockDark.kwgt.png"><img src="docs/previews/Resistor_Clock.kwgt.png" height="150" alt="Resistor Clock"></picture></a><br>
      <b>Resistor Clock</b><br>
      <sub>Time as resistor colour bands</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/System_Terminal.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/System_TerminalDark.kwgt.png"><img src="docs/previews/System_Terminal.kwgt.png" height="150" alt="System Terminal"></picture></a><br>
      <b>System Terminal</b><br>
      <sub>Uptime, battery, CPU, RAM, storage, data</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Time_Left.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Time_LeftDark.kwgt.png"><img src="docs/previews/Time_Left.kwgt.png" height="150" alt="Time Left"></picture></a><br>
      <b>Time Left</b><br>
      <sub>Today, week, month and year progress</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Pulse_Player.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Pulse_PlayerDark.kwgt.png"><img src="docs/previews/Pulse_Player.kwgt.png" height="150" alt="Pulse Player"></picture></a><br>
      <b>Pulse Player</b><br>
      <sub>Album-tinted player for any music app</sub>
    </td>
  </tr>
</table>

> [!TIP]
> **Pulse Player** and the other music widgets work with any app that shows media controls: Spotify, YouTube Music, Metrolist and more. Turn on **Music access** in the app (nothing leaves your phone).

---

## 🖼️ Gallery

The other 36 widgets, by type. Tap a group to open it; tap a widget to get its KWGT file. Previews follow GitHub's light or dark theme.

<details>
<summary><b>🕐 Clocks</b> · 19 widgets</summary>
<br>

<table>
  <tr>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Analog.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_AnalogDark.kwgt.png"><img src="docs/previews/Dot_Analog.kwgt.png" height="130" alt="Dot Analog"></picture></a><br>
      <b>Dot Analog</b><br>
      <sub>Dot-matrix analog clock</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Analog_2.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_Analog_2Dark.kwgt.png"><img src="docs/previews/Dot_Analog_2.kwgt.png" height="130" alt="Dot Analog 2"></picture></a><br>
      <b>Dot Analog 2</b><br>
      <sub>Analog clock with tick ring</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Analog_3.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_Analog_3Dark.kwgt.png"><img src="docs/previews/Dot_Analog_3.kwgt.png" height="130" alt="Dot Analog 3"></picture></a><br>
      <b>Dot Analog 3</b><br>
      <sub>Minimal outline hands</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Analog_5.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_Analog_5Dark.kwgt.png"><img src="docs/previews/Dot_Analog_5.kwgt.png" height="130" alt="Dot Analog 5"></picture></a><br>
      <b>Dot Analog 5</b><br>
      <sub>Bold analog face</sub>
    </td>
  </tr>
  <tr>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Analog_5_Transparent.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_Analog_5_TransparentDark.kwgt.png"><img src="docs/previews/Dot_Analog_5_Transparent.kwgt.png" height="130" alt="Dot Analog 5 Transparent"></picture></a><br>
      <b>Dot Analog 5 Transparent</b><br>
      <sub>Analog face with no background</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Digital.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_DigitalDark.kwgt.png"><img src="docs/previews/Dot_Digital.kwgt.png" height="130" alt="Dot Digital"></picture></a><br>
      <b>Dot Digital</b><br>
      <sub>Dot-matrix digital clock</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Digital2.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_Digital2Dark.kwgt.png"><img src="docs/previews/Dot_Digital2.kwgt.png" height="130" alt="Dot Digital 2"></picture></a><br>
      <b>Dot Digital 2</b><br>
      <sub>Digital clock, compact</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Digital3.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_Digital3Dark.kwgt.png"><img src="docs/previews/Dot_Digital3.kwgt.png" height="130" alt="Dot Digital 3"></picture></a><br>
      <b>Dot Digital 3</b><br>
      <sub>Digital clock, large dots</sub>
    </td>
  </tr>
  <tr>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Digital4.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_Digital4Dark.kwgt.png"><img src="docs/previews/Dot_Digital4.kwgt.png" height="130" alt="Dot Digital 4"></picture></a><br>
      <b>Dot Digital 4</b><br>
      <sub>Digital clock, wide</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Digital_Clock.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_Digital_ClockDark.kwgt.png"><img src="docs/previews/Dot_Digital_Clock.kwgt.png" height="130" alt="Dot Digital Clock"></picture></a><br>
      <b>Dot Digital Clock</b><br>
      <sub>Digital and analog in one</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Future_Clock.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_Future_ClockDark.kwgt.png"><img src="docs/previews/Dot_Future_Clock.kwgt.png" height="130" alt="Dot Future Clock"></picture></a><br>
      <b>Dot Future Clock</b><br>
      <sub>Futuristic segmented clock</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Date_Time.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_Date_TimeDark.kwgt.png"><img src="docs/previews/Dot_Date_Time.kwgt.png" height="130" alt="Dot Date Time"></picture></a><br>
      <b>Dot Date Time</b><br>
      <sub>Minimal date and time</sub>
    </td>
  </tr>
  <tr>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Date_Time2.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_Date_Time2Dark.kwgt.png"><img src="docs/previews/Dot_Date_Time2.kwgt.png" height="130" alt="Dot Date Time 2"></picture></a><br>
      <b>Dot Date Time 2</b><br>
      <sub>Date and time, stacked</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Date_Time3.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_Date_Time3Dark.kwgt.png"><img src="docs/previews/Dot_Date_Time3.kwgt.png" height="130" alt="Dot Date Time 3"></picture></a><br>
      <b>Dot Date Time 3</b><br>
      <sub>Date, time, temperature and AQI</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Clean_Time_Date_Info.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Clean_Time_Date_InfoDark.kwgt.png"><img src="docs/previews/Clean_Time_Date_Info.kwgt.png" height="130" alt="Clean Time &amp; Date"></picture></a><br>
      <b>Clean Time &amp; Date</b><br>
      <sub>Time, date and battery at a glance</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Interstellar_Analog_Khaki_Field_Murph_Auto.kwgt"><img src="docs/previews/Interstellar_Analog_Khaki_Field_Murph_Auto.kwgt.png" height="130" alt="Interstellar Khaki Field"></a><br>
      <b>Interstellar Khaki Field</b><br>
      <sub>Hamilton Murph watch face, fully resizable</sub>
    </td>
  </tr>
  <tr>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Interstellar_Endurance.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Interstellar_EnduranceDark.kwgt.png"><img src="docs/previews/Interstellar_Endurance.kwgt.png" height="130" alt="Interstellar Endurance"></picture></a><br>
      <b>Interstellar Endurance</b><br>
      <sub>The rotating Endurance spacecraft</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Interstellar_Endurance_Analog_2.kwgt"><img src="docs/previews/Interstellar_Endurance_Analog_2.kwgt.png" height="130" alt="Interstellar Endurance Analog 2"></a><br>
      <b>Interstellar Endurance Analog 2</b><br>
      <sub>Endurance as the dial; the hour module lights up</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Interstellar_Analog.kwgt"><img src="docs/previews/Interstellar_Analog.kwgt.png" height="130" alt="Interstellar Analog"></a><br>
      <b>Interstellar Analog</b><br>
      <sub>3D-tilted tesseract clock</sub>
    </td>
  </tr>
</table>

</details>

<details>
<summary><b>🎵 Music</b> · 8 widgets</summary>
<br>

<table>
  <tr>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Media_Player.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_Media_PlayerDark.kwgt.png"><img src="docs/previews/Dot_Media_Player.kwgt.png" height="130" alt="Dot Media Player"></picture></a><br>
      <b>Dot Media Player</b><br>
      <sub>Dot-matrix media player</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Media_Player2.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_Media_Player2Dark.kwgt.png"><img src="docs/previews/Dot_Media_Player2.kwgt.png" height="130" alt="Dot Media Player 2"></picture></a><br>
      <b>Dot Media Player 2</b><br>
      <sub>Mini media player</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Media_Player3.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_Media_Player3Dark.kwgt.png"><img src="docs/previews/Dot_Media_Player3.kwgt.png" height="130" alt="Dot Media Player 3"></picture></a><br>
      <b>Dot Media Player 3</b><br>
      <sub>Clean minimalist player</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Material3_Expanded_Media_Player.kwgt"><img src="docs/previews/Material3_Expanded_Media_Player.kwgt.png" height="130" alt="Material 3 Media Player"></a><br>
      <b>Material 3 Media Player</b><br>
      <sub>Wavy seek bar, colours from the cover</sub>
    </td>
  </tr>
  <tr>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Universal_Media_Player.kwgt"><img src="docs/previews/Universal_Media_Player.kwgt.png" height="130" alt="Universal Media Player"></a><br>
      <b>Universal Media Player</b><br>
      <sub>Blurred-cover player with progress ring</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Mini_Media_Player.kwgt"><img src="docs/previews/Mini_Media_Player.kwgt.png" height="130" alt="Mini Media Player"></a><br>
      <b>Mini Media Player</b><br>
      <sub>Small player, colours from the cover</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Minimal_Media_Player.kwgt"><img src="docs/previews/Minimal_Media_Player.kwgt.png" height="130" alt="Minimal Media Player"></a><br>
      <b>Minimal Media Player</b><br>
      <sub>Minimal player in your system colours</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Minimal_Media_Player_3.kwgt"><img src="docs/previews/Minimal_Media_Player_3.kwgt.png" height="130" alt="Minimal Media Player 3"></a><br>
      <b>Minimal Media Player 3</b><br>
      <sub>Minimal player, colours from the cover</sub>
    </td>
  </tr>
</table>

</details>

<details>
<summary><b>🔋 System &amp; info</b> · 9 widgets</summary>
<br>

<table>
  <tr>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Battery.kwgt"><img src="docs/previews/Dot_Battery.kwgt.png" height="130" alt="Dot Battery"></a><br>
      <b>Dot Battery</b><br>
      <sub>Battery level card</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Battery2.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_Battery2Dark.kwgt.png"><img src="docs/previews/Dot_Battery2.kwgt.png" height="130" alt="Dot Battery 2"></picture></a><br>
      <b>Dot Battery 2</b><br>
      <sub>Segmented battery meter</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Battery_Mini.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_Battery_MiniDark.kwgt.png"><img src="docs/previews/Dot_Battery_Mini.kwgt.png" height="130" alt="Dot Battery Mini"></picture></a><br>
      <b>Dot Battery Mini</b><br>
      <sub>Compact battery ring</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/iOS_Battery_Widget.kwgt"><img src="docs/previews/iOS_Battery_Widget.kwgt.png" height="130" alt="iOS Battery"></a><br>
      <b>iOS Battery</b><br>
      <sub>iOS-style battery ring</sub>
    </td>
  </tr>
  <tr>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_CPU.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_CPUDark.kwgt.png"><img src="docs/previews/Dot_CPU.kwgt.png" height="130" alt="Dot CPU"></picture></a><br>
      <b>Dot CPU</b><br>
      <sub>CPU usage: system, user, idle</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Master_Widget.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_Master_WidgetDark.kwgt.png"><img src="docs/previews/Dot_Master_Widget.kwgt.png" height="130" alt="Dot Master Widget"></picture></a><br>
      <b>Dot Master Widget</b><br>
      <sub>All-in-one dashboard</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Mini_Calendar.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_Mini_CalendarDark.kwgt.png"><img src="docs/previews/Dot_Mini_Calendar.kwgt.png" height="130" alt="Dot Mini Calendar"></picture></a><br>
      <b>Dot Mini Calendar</b><br>
      <sub>Five-day calendar strip</sub>
    </td>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Dot_Sun_Info.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Dot_Sun_InfoDark.kwgt.png"><img src="docs/previews/Dot_Sun_Info.kwgt.png" height="130" alt="Dot Sun Info"></picture></a><br>
      <b>Dot Sun Info</b><br>
      <sub>Sunrise and sunset times</sub>
    </td>
  </tr>
  <tr>
    <td align="center" valign="top" width="25%">
      <a href="widgets/Material_Notification.kwgt"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/previews/Material_NotificationDark.kwgt.png"><img src="docs/previews/Material_Notification.kwgt.png" height="130" alt="Material Notification"></picture></a><br>
      <b>Material Notification</b><br>
      <sub>Shows and clears your latest notification</sub>
    </td>
  </tr>
</table>

</details>

<!-- new-widgets: update_readme.py adds newly found widgets below this line -->

---

## 📱 App widgets

16 more widgets made only for the app, with built-in weather from [Open-Meteo](https://open-meteo.com).

<p align="center">
  <img src="screenshots/home-light.jpg" width="24%" alt="App widgets on a light home screen">
  <img src="screenshots/home-dark.jpg" width="24%" alt="App widgets on a dark home screen">
  <img src="screenshots/weather.jpg" width="24%" alt="Weather widgets">
  <img src="screenshots/clock-snake-photo.jpg" width="24%" alt="Clock, Snake and photo widgets">
</p>

| | Widgets |
|---|---|
| 🌦️ **Weather** | Square · Combo · Forecast · Air Quality · Sunrise / Sunset |
| 🕐 **Clocks** | Analog (Bold) · Analog (Scale) · Digital · World Clock · Away Time · Date |
| 🎲 **Fun** | Compass · Photo (Circle) · Photo (Rectangle) · Quotes · Snake |

<details>
<summary><b>Settings</b></summary>
<br>

| Option | What it does |
|---|---|
| Widget style | Black, Translucent or Transparent background for the app widgets. |
| Date font | NType 82 or Lettera Mono. |
| Weather | Search your city; °C or °F. |
| Check for updates | Downloads and installs the newest release from GitHub. |
| Music access | Lets music widgets show and control what is playing. |

</details>

---

## ❓ FAQ

<details>
<summary><b>The music widget doesn't show my song.</b></summary>
<br>

Open AwesomeWidgets → <b>Music access for Pulse Player</b> and allow it. The play and skip buttons work without it, but the title, artist and cover need it. On Android 13 and later, if the switch is greyed out, open the app's info page → ⋮ → <b>Allow restricted settings</b> first.
</details>

<details>
<summary><b>"Check for updates" can't install the update.</b></summary>
<br>

Android asks once to let AwesomeWidgets install apps: tap <b>Settings</b> → allow <b>Install unknown apps</b>, then go back and tap <b>Check for updates</b> again. Your widgets and settings stay.
</details>

<details>
<summary><b>A widget shows the wrong time or stopped updating.</b></summary>
<br>

Some phones (Xiaomi, Samsung, Oppo and others) stop background apps aggressively. Set AwesomeWidgets' battery usage to <b>Unrestricted</b>, then open the app once: it redraws every widget.
</details>

<details>
<summary><b>Weather says nothing or the wrong city.</b></summary>
<br>

Weather uses the city you pick in the app; it never asks for your location. Search for it under <b>Weather</b>. Data refreshes every 30 minutes.
</details>

<details>
<summary><b>Is this download safe?</b></summary>
<br>

Official APKs come only from this repository's [Releases](https://github.com/AdityaTummuri/AwesomeWidgets/releases) and are signed by `CN=AdityaTummuri, O=AwesomeWidgets` with this SHA-256 certificate fingerprint:

```
DE:7F:3A:E9:E8:AF:0F:D1:24:67:24:43:62:3E:3B:6D:35:3D:70:8C:9F:12:69:80:6B:32:68:FF:60:06:FE:FB
```

Check one with `apksigner verify --print-certs AwesomeWidgets-<version>.apk`. If the fingerprint differs, don't install it. The app has no ads or tracking; it only connects to Open-Meteo for weather and GitHub for updates.
</details>

---

## 🛠️ Build it yourself

<details>
<summary><b>Build and sign the app</b></summary>
<br>

The app is built from [`AAWidgets/`](AAWidgets) (the base app) and [`app-src/`](app-src) (the widget engine, updater and music access). Every `.kwgt` in [`widgets/`](widgets) becomes an app widget automatically.

You need Java (`brew install openjdk`), Python 3 with Pillow, and the Android build tools:

```bash
brew install --cask android-commandlinetools
sdkmanager "platforms;android-35" "build-tools;35.0.0"
```

Then:

```bash
tools/app/make-release-key.sh   # once: creates keys/release.p12 (never committed, back it up!)
tools/app/build-apk.sh          # builds + signs dist/AwesomeWidgets-<version>.apk
tools/app/test-engine.sh        # optional: draws every widget next to KWGT's own preview
```

</details>

<details>
<summary><b>Design a new widget</b></summary>
<br>

The originals are generated and tested by a small Python tool in [`tools/kwgt/`](tools/kwgt):

```bash
python3 tools/kwgt/build.py --check   # check every formula and run the logic tests
python3 tools/kwgt/build.py           # rebuild widgets/*.kwgt and docs/previews/*.png
```

The checks read every clock at all 1,440 minutes of a day, test year start, year end and leap days, and fail if anything is drawn outside the widget. Add a design to [`tools/kwgt/widgets.py`](tools/kwgt/widgets.py) and the build does the rest; the next app build picks it up.

</details>

---

## 💬 Community

- 🐞 **[Issues](https://github.com/AdityaTummuri/AwesomeWidgets/issues)**: bug reports and widget ideas.
- ⭐ **[Star the repo](https://github.com/AdityaTummuri/AwesomeWidgets/stargazers)** to hear when new widgets land.

<a href="https://star-history.com/#AdityaTummuri/AwesomeWidgets&Date">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/svg?repos=AdityaTummuri/AwesomeWidgets&type=Date&theme=dark" />
    <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/svg?repos=AdityaTummuri/AwesomeWidgets&type=Date" />
    <img alt="Star History Chart" src="https://api.star-history.com/svg?repos=AdityaTummuri/AwesomeWidgets&type=Date" width="100%" />
  </picture>
</a>

## 🙏 Credits &amp; license

- **Nothing Technology**: NDot, NType and Lettera Mono fonts used by the dot-matrix widgets.
- **[Open-Meteo](https://open-meteo.com)**: free, open-source weather data.

AwesomeWidgets is made by [AdityaTummuri](https://github.com/AdityaTummuri) and released under the [MIT License](LICENSE). It is an unofficial project, not affiliated with or endorsed by Nothing, Apple or Google; brand names, designs and fonts belong to their owners.
