# FR-SmanXP PRO — Offline Scientific Calculator (Android)

A **100% offline** native Android scientific formula calculator, interactive 2D grapher, equation solver, calculus tool, matrix/vector lab, complex number calculator, and unit converter — rewritten in **Kotlin + Jetpack Compose** for [FR-Sman/SmanXP-Calculator](https://github.com/FR-Sman/SmanXP-Calculator).

> No internet permission required. All formulas, variables, preferences, and history are stored privately on your device.

<p align="center">
  <img src="docs/screenshots/app-preview.png" alt="FR-SmanXP PRO Android Scientific Calculator Preview" width="280" />
</p>

---

## Release Downloads

- **Android APK (Offline Install):** [Download `SmanXP-Pro-v4.1.0.apk`](https://github.com/FR-Sman/SmanXP-Calculator/releases/latest/download/SmanXP-Pro-v4.1.0.apk)
- **Source Code Archive (ZIP):** [Download `SmanXP-Pro-v4.1.0-source.zip`](https://github.com/FR-Sman/SmanXP-Calculator/releases/latest/download/SmanXP-Pro-v4.1.0-source.zip)
- **Documentation:** [View `README.md`](https://github.com/FR-Sman/SmanXP-Calculator/blob/main/README.md)

| File | Description |
| :--- | :--- |
| **`README.md`** | Documentation, feature overview, and install instructions |
| **`SmanXP-Pro-v4.1.0.apk`** | Ready-to-install Android APK — runs fully offline on Android 7.0+ (API 24+) |
| **`SmanXP-Pro-v4.1.0-source.zip`** | Clean Android Studio / Gradle source package |

---

## Key Features

- **Scientific Calculator**:
  - Live real-time expression evaluation with LCD display
  - `CALC`, `SOLVE`, `TABLE`, and step-by-step evaluation modes
  - `S⇔D` toggle: decimal, exact fraction / radical / `π`, polar complex form, and scientific notation (`SCI`)
  - `SHIFT` / `ALPHA`, `DEG` / `RAD` angle modes, cursor navigation & backspace hold-to-repeat
  - Optional keypad-only mode to keep the system keyboard hidden
  - Quick variable strip, one-tap formula saving, and direct plotting
- **Formula Deck (English & বাংলা)**:
  - Organized folders for Physics, Higher Math, Chemistry, and Custom formulas
  - Search by name, Bengali subtitle, or variable symbol
  - Shelf filters (`All`, `Pinned`, subjects), collapsible chapters, pin/star, create/rename/delete folders & formulas
  - Offline JSON backup **Export / Import** using Android's document picker
- **Math Tools Hub**:
  - **2D Graph** — Multi-curve plotter with drag-to-pan, zoom buttons, tap-to-trace crosshair, range presets, y-intercept, and real root markers
  - **Equations** — Quadratic (with discriminant, vertex & formula steps), Cubic, 2×2 & 3×3 linear systems with live curve plots
  - **Calculus** — Numerical `d/dx` derivative with tangent line and Simpson's rule `∫` definite integral with shaded area
  - **Matrix / Vector Lab** — 2×2 & 3×3 matrix operations (`A+B`, `A−B`, `A×B`, `det`, `A⁻¹`, `Aᵀ`) with copy support; 2D/3D vector dot, cross, angle, magnitudes & arrow plot
  - **Complex Numbers** — Arithmetic, conjugate, `√z`, polar form, modulus, and Argand plane visualization
  - **Constants** — Standard gravity calibration (`9.80665` or custom) plus 16 searchable constants that insert directly into the calculator
- **Unit Converter**:
  - Live multi-category conversion across Length, Mass, Energy, Pressure, Angle & Time, and more
  - Search, Pinned filter, custom formula creator (`x` as input), reset defaults, and one-tap **Use** in calculator
- **Calculation History**:
  - Up to 80 locally saved entries with search, tap-to-load, and clear confirmation
- **6 Built-in Themes & Settings**:
  - Dark: `Obsidian`, `Midnight`, `OLED Black`, `Emerald Lab`
  - Light: `Daylight`, `Paper`
  - Fixed decimal (`FIX`) precision stepper, sound & haptic feedback toggle, step breakdown toggle, keypad-only mode, and stored variable manager

---

## Install the APK (Offline)

1. Download **`SmanXP-Pro-v4.1.0.apk`** on your Android phone.
2. Tap the downloaded APK and allow **Install unknown apps** if prompted.
3. Open **SmanXP Pro** — no internet connection or account is required.

---

## Build from Source (`SmanXP-Pro-v4.1.0-source.zip`)

Requirements:
- **JDK 17+**
- **Android Studio** (or Gradle 9.x with Android SDK 36)

```bash
unzip SmanXP-Pro-v4.1.0-source.zip
cd SmanXP-Pro
./gradlew :app:assembleRelease
```

The signed APK is generated at `app/build/outputs/apk/release/app-release.apk`.

---

## Project Metadata

- **App Name**: SmanXP Pro (`FR-SmanXP PRO`)
- **Version**: `4.1.0` (`versionCode = 2`)
- **Min SDK**: `24` (Android 7.0)
- **Target / Compile SDK**: `36`
- **Permissions**: `VIBRATE` only (no `INTERNET` permission — 100% offline)
- **Repository**: https://github.com/FR-Sman/SmanXP-Calculator
