<div align="center">

<img src="app/src/main/res/drawable/smanxp_launcher_fg_1798430418491.jpg" alt="FR-SmanXP PRO Logo" width="88" style="border-radius: 20px;" />

# FR-SmanXP PRO

**Offline scientific formula calculator, interactive 2D grapher, equation solver & math toolkit for Android.**  
Built with Kotlin & Jetpack Compose. **No ads, no account, 100% offline.**

![Version](https://img.shields.io/badge/Release-v4.1.0-F97316?style=flat-square)
![Android](https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square)
![Offline](https://img.shields.io/badge/Network-100%25%20Offline-10B981?style=flat-square)

**[Download APK](https://github.com/FR-Sman/SmanXP-Calculator/raw/main/release/SmanXP-Pro-v4.1.0.apk)** · **[Source ZIP](https://github.com/FR-Sman/SmanXP-Calculator/raw/main/release/SmanXP-Pro-v4.1.0-source.zip)** · **[Releases](https://github.com/FR-Sman/SmanXP-Calculator/releases)** · **[Features](#key-features)** · **[Install Guide](#how-to-install)**

<br />

<img src="docs/screenshots/app-preview.png" alt="FR-SmanXP PRO Android Scientific Calculator Preview" width="290" />

</div>

---

**FR-SmanXP PRO** is a fast, fully offline native Android scientific calculator designed for students, engineers, and everyday math. All formulas, variables, preferences, and calculation history stay privately on your device — the app requests **only** the `VIBRATE` permission (no `INTERNET` permission).

## Contents

- [Download APK & Source](#download-apk--source)
- [Key Features](#key-features)
- [How to Install](#how-to-install)
- [About Android Install Warnings](#about-android-install-warnings)
- [Build from Source](#build-from-source)
- [App Details](#app-details)

---

## Download APK & Source

| File | Purpose | Download |
| :--- | :--- | :--- |
| **`SmanXP-Pro-v4.1.0.apk`** | Ready-to-install universal Android APK (Android 7.0+ / API 24+, ~12 MB) | [Download APK](https://github.com/FR-Sman/SmanXP-Calculator/raw/main/release/SmanXP-Pro-v4.1.0.apk) |
| **`SmanXP-Pro-v4.1.0-source.zip`** | Clean Android Studio / Gradle source archive | [Download ZIP](https://github.com/FR-Sman/SmanXP-Calculator/raw/main/release/SmanXP-Pro-v4.1.0-source.zip) |
| **`README.md`** | Documentation & setup guide | [View README](https://github.com/FR-Sman/SmanXP-Calculator/blob/main/README.md) |

---

## Key Features

- **Scientific Calculator**
  - Live real-time expression evaluation with LCD-style display
  - `CALC`, `SOLVE`, `TABLE`, and step-by-step evaluation modes
  - `S⇔D` toggle: decimal, exact fraction / radical / `π`, polar complex form, and scientific notation (`SCI`)
  - `SHIFT` / `ALPHA`, `DEG` / `RAD` angle modes, cursor navigation & hold-to-repeat backspace
  - Optional keypad-only mode to keep the system keyboard hidden
  - Quick variable strip, one-tap formula saving, and direct plotting
- **Formula Deck (English & বাংলা)**
  - Organized folders for Physics, Higher Math, Chemistry, and Custom formulas
  - Search by name, Bengali subtitle, or variable symbol
  - Shelf filters (`All`, `Pinned`, subjects), collapsible chapters, pin/star, create/rename/delete
  - Offline JSON backup **Export / Import** using Android's document picker
- **Math Tools Hub**
  - **2D Graph** — Multi-curve plotter with drag-to-pan, zoom buttons, tap-to-trace crosshair, range presets, y-intercept & real root markers
  - **Equations** — Quadratic (discriminant, vertex & steps), Cubic, 2×2 & 3×3 linear systems with live curve plots
  - **Calculus** — Numerical `d/dx` derivative with tangent line & Simpson's rule `∫` definite integral with shaded area
  - **Matrix / Vector Lab** — 2×2 & 3×3 matrix operations (`A+B`, `A−B`, `A×B`, `det`, `A⁻¹`, `Aᵀ`) with copy support; 2D/3D vector dot, cross, angle, magnitudes & arrow plot
  - **Complex Numbers** — Arithmetic, conjugate, `√z`, polar form, modulus & Argand plane plot
  - **Constants** — Standard gravity calibration (`9.80665` or custom) plus 16 searchable constants that insert directly into the calculator
- **Unit Converter**
  - Live conversion across Length, Mass, Energy, Pressure, Angle & Time, and custom categories
  - Search, Pinned filter, custom formula creator (`x` as input), reset defaults & one-tap **Use** in calculator
- **Calculation History**
  - Up to 80 locally saved entries with search, tap-to-load & clear confirmation
- **6 Built-in Themes & Settings**
  - Dark: `Obsidian`, `Midnight`, `OLED Black`, `Emerald Lab`
  - Light: `Daylight`, `Paper`
  - Fixed decimal (`FIX`) precision stepper, sound & haptic feedback toggle, step breakdown toggle, keypad-only mode & stored variable manager

---

## How to Install

1. Tap **[Download `SmanXP-Pro-v4.1.0.apk`](https://github.com/FR-Sman/SmanXP-Calculator/raw/main/release/SmanXP-Pro-v4.1.0.apk)** on your Android phone.
2. Open the downloaded `.apk` file from your notifications or **Downloads** folder.
3. If Android asks, allow **Install unknown apps** for your browser / file manager.
4. Tap **Install** and open **SmanXP Pro** — no internet connection required!

---

## About Android Install Warnings

- **"Install unknown apps"**: Android shows this notice for *every* APK downloaded outside the Google Play Store (including major open-source apps).
- **Play Protect notice**: Newly built APKs signed with a debug key may trigger a Play Protect scan prompt. Tap **More details → Install anyway** if you trust the source, or sign releases with your own private release keystore (and optionally submit to Play Console / Play Protect appeal for wide distribution).

---

## Build from Source

Requirements: **JDK 17+**, **Android Studio** (or Gradle 9.x with Android SDK 36).

```bash
unzip SmanXP-Pro-v4.1.0-source.zip
./gradlew :app:assembleRelease
```

Output APK: `app/build/outputs/apk/release/app-release.apk`

---

## App Details

- **App Name:** SmanXP Pro (`FR-SmanXP PRO`)
- **Version:** `4.1.0` (`versionCode = 2`)
- **Min SDK:** `24` (Android 7.0) · **Target / Compile SDK:** `36`
- **Permissions:** `VIBRATE` only (no `INTERNET` permission)
- **Repository:** https://github.com/FR-Sman/SmanXP-Calculator
