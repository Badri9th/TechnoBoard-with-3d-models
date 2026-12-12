<div align="center">
  <img src="app/src/main/res/drawable/img_splash_logo.png" alt="Techno Board Logo" width="220" />
  <h1>Techno Board</h1>
  <p><strong>Android Smartboard Whiteboard Application with 3D Models, Floating Web Browser, Smart Stylus Gestures &amp; Offline Handwriting Recognition</strong></p>

  <p>
    <a href="https://github.com/badrinath8/TechnoBoard-with-3d-models/actions/workflows/ci.yml">
      <img src="https://github.com/badrinath8/TechnoBoard-with-3d-models/actions/workflows/ci.yml/badge.svg" alt="Android CI" />
    </a>
    <a href="https://github.com/badrinath8/TechnoBoard-with-3d-models/releases/latest">
      <img src="https://img.shields.io/github/v/release/badrinath8/TechnoBoard-with-3d-models?label=latest%20release" alt="Latest Release" />
    </a>
    <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026--34)-3DDC84?logo=android&logoColor=white" alt="Android 8.0+" />
    <img src="https://img.shields.io/badge/Kotlin-1.9%20%7C%20JVM%2017-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin" />
  </p>
</div>

---

## Overview

**Techno Board** (`com.techno.whiteboard`) is a native Android smartboard whiteboard built for large interactive displays and Android tablets/phones (`sensorLandscape`). It combines a hardware-accelerated infinite 2D canvas with multi-zone split-screen collaboration, an embedded WebView browser with high-resolution image snipping/insertion, interactive 3D models, PDF annotation, and intelligent gesture & handwriting recognition designed for buttonless smartboard styluses.

---

## Screenshots

| Main Canvas & Floating Toolbars | Split-Screen, Scoreboard & Timer |
| :---: | :---: |
| ![Main Whiteboard Canvas](docs/screenshots/01-main-canvas.png) | ![Split Screen & Floating Classroom Tools](docs/screenshots/05-classroom-tools.png) |
| **Shapes, Lines & 3D Solids Picker** | **3D Models & Excalidraw Elements** |
| ![Geometric Shapes Picker](docs/screenshots/02-shapes-picker.png) | ![Elements & 3D Models Picker](docs/screenshots/03-elements-3d.png) |
| **Smart Recognition Settings** | **In-App GitHub Updater** |
| ![Smart Recognition Settings](docs/screenshots/04-settings-panel.png) | ![Software Update Settings](docs/screenshots/06-settings-update.png) |

---

## Key Features

### Infinite Canvas & Drawing Tools
- **Pen, Highlighter & Laser Pointer**: Normal, dotted, and wavy ink styles with live stroke preview, customizable widths, presets, and a custom color wheel.
- **Geometric Shapes**: Quick palette for lines, dashed lines, arrows, double arrows, curved arrows, circles, squares, rectangles, triangles, diamonds, stars, hearts, 3D solids (cube, cylinder, cone, pyramid, sphere), and coordinate/number lines, with fill support.
- **Multi-Mode Eraser**: Pixel eraser, whole-element stroke eraser, and freehand selection eraser.
- **Templates & Themes**: Dark & Light themes with plain whiteboard, blackboard, green chalkboard, math grid, lined notebook, and dotted backgrounds.
- **Full Undo / Redo Stack**: Non-destructive stroke, image, vector text, group transform, and clear-canvas history.

### Smart Stylus & Recognition (Buttonless Stylus Ready)
- **Stylus Gestures (`Stylus` Settings)**:
  - **Circle-to-Select (Lasso)**: Draw a closed loop around existing ink/objects and hold (~0.4s) to select, move, resize, rotate, copy, delete, or convert to text.
  - **Scribble-to-Erase**: Draw a quick zig-zag or wavy scribble across handwritten words or text items to erase them immediately.
  - **Two-Finger Tap Undo**: Quick two-finger tap undoes the last action.
  - **Smooth Ink**: Anti-jitter stabilization for crisp writing on IR smartboards.
  - **Palm-to-Erase & Dual-Tip Support**: Broad palm contact automatically erases; optional dual-tip eraser mode.
- **Smart Recognition (`Recognition` Settings)**:
  - **Draw & Hold Shape Snap**: Pause ~0.4s at the end of a rough stroke on empty space to snap cleanly into straight lines (with 8° axis snap), arrows, circles/ovals, rectangles/squares, diamonds, or triangles.
  - **Offline Handwriting-to-Text**: Powered by Google ML Kit Digital Ink (`en-US`). Pause ~1.5s after writing to reveal a floating **`Abc`** conversion pill (or enable **Auto-Convert** for hands-free conversion). Double-tap any converted `WhiteboardText` block to edit, scale font size, rotate, lasso-select, or scribble-erase it.

### Split-Screen, 3D Models, Browser & Classroom Utilities
- **Split-Screen Zones**: Expand from full-screen canvas into 2, 3, or 4 independent drawing zones (`SplitBoardContainer`).
- **3D Model Viewer & Diagrams**: Bundled Three.js GLTF/OBJ interactive viewer (`assets/3d_viewer/`), Sketchfab 3D search integration, and built-in Excalidraw diagram libraries (`computers`, `software-architecture`).
- **Floating Browser**: Multi-instance floating WebView with configurable default zoom scale (`%`), screenshot/region crop (`SnipOverlayView`), and one-tap **Insert High-Res** directly onto the whiteboard canvas.
- **PDF Import & Annotation**: Load multi-page PDF documents onto the canvas (`PdfAnnotationHelper`).
- **Floating Timer & Scoreboard**: Always-on-top classroom countdown/stopwatch timer with alert tones and per-zone/global scoreboard (`FloatingTimerView`, `FloatingScoreboardView`).
- **Andy Admin Panel**: PIN-protected settings tab to toggle the animated splash screen, configure splash duration, and change the admin PIN.
- **Built-In GitHub OTA Self-Updater**:
  - Checks [`version.json`](version.json) from GitHub both automatically on startup (configurable) and manually via **Settings → Update → Check Update**.
  - Startup prompt includes **Skip Update**, **Later** (reminds on another day, capped at up to 2 reminders per 7-day week), and **Download**.
  - Streams the APK inside the app with a live progress bar, guides Android 8+ *Install Unknown Apps* permission, and launches the system installer via `FileProvider`.

---

## Project Architecture

```text
app/src/main/java/com/techno/whiteboard/
├── MainActivity.kt                      # Main workspace, toolbars, settings, dialogs & updater wiring
├── canvas/
│   ├── WhiteboardCanvasView.kt          # Infinite canvas, touch pipeline, selection chrome & rendering
│   ├── StylusGestureDetector.kt         # Circle-to-Select, Scribble-to-Erase & ink smoothing
│   ├── ShapeRecognizer.kt               # Draw & Hold geometric shape classifier & axis snapping
│   └── HandwritingRecognitionManager.kt # Offline ML Kit Digital Ink (en-US) recognition & clustering
├── model/
│   ├── Models.kt                        # DrawingStroke, WhiteboardImage, WhiteboardText & Group models
│   └── ScoreboardManager.kt             # Scoreboard state & persistence
├── elements/
│   ├── Floating3DModelView.kt           # Three.js GLTF/OBJ interactive floating 3D viewport
│   ├── Sketchfab3DDialog.kt             # 3D model search UI
│   └── ElementsDialog.kt                # Vector diagrams & shape/icon library picker
├── search/
│   ├── FloatingBrowserView.kt           # Floating browser with scale & canvas image capture
│   ├── ImageSearchDialog.kt             # Web image search & high-res insertion
│   └── SnipOverlayView.kt               # Free-crop screen snipping overlay
├── pdf/PdfAnnotationHelper.kt           # Native PdfRenderer page loader
├── ui/                                  # SplitBoardContainer, FloatingTimerView, ColorWheelView, etc.
└── update/AppUpdateManager.kt           # GitHub version.json checker, snooze cadence & APK installer
```

---

## Building & Testing Locally

### Prerequisites
- Android Studio Hedgehog+ or Android SDK (`compileSdk = 34`, `minSdk = 26`)
- JDK 17

### Commands
```bash
# Run all unit & Robolectric tests
./gradlew testDebugUnitTest

# Build Debug APK
./gradlew assembleDebug
```
On Windows PowerShell use `.\gradlew.bat testDebugUnitTest assembleDebug`.

---

## Signed Release & GitHub Actions Setup

This repository includes two workflows under [`.github/workflows/`](.github/workflows):
1. **[`ci.yml`](.github/workflows/ci.yml)** — Runs unit tests and builds `app-debug.apk` on every push or pull request to `main`.
2. **[`release.yml`](.github/workflows/release.yml)** — Builds a consistently signed Release APK, attaches it + [`version.json`](version.json) to a GitHub Release, and updates [`version.json`](version.json) on `main`.

### One-Time Keystore Setup (Prevents Update Signature Conflicts)
Generate a single persistent release keystore **once** (never commit `.jks` or `keystore.properties` — both are in [`.gitignore`](.gitignore)):

```powershell
keytool -genkeypair -v -keystore techno-whiteboard-release.jks -alias techno_release -keyalg RSA -keysize 2048 -validity 10000
```

Encode the keystore to Base64 and copy to clipboard (PowerShell):
```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("techno-whiteboard-release.jks")) | Set-Clipboard
```

Add these 4 secrets in your GitHub repo under **Settings → Secrets and variables → Actions → New repository secret**:

| Secret Name | Value |
| :--- | :--- |
| `KEYSTORE_BASE64` | Base64 string of `techno-whiteboard-release.jks` |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | `techno_release` (or your chosen alias) |
| `KEY_PASSWORD` | Key password |

> [!IMPORTANT]
> If an earlier local **debug** APK is already installed on a device, uninstall it once before installing your first Release APK signed with `techno-whiteboard-release.jks`. Once installed, every future Release built by GitHub Actions shares the exact same signing key and updates in-place cleanly.

### Publishing a New Release
- **Option A (GitHub Web UI)**: Open **Actions → Build & Publish Signed Release APK → Run workflow**, enter `version_name` (e.g. `1.0.1`), `version_code` (e.g. `2`), and release notes.
- **Option B (Git Tag)**: Bump `versionCode` / `versionName` in `app/build.gradle.kts`, then push a tag:
  ```bash
  git tag v1.0.1
  git push origin v1.0.1
  ```

---

## License

This project is licensed under the GNU General Public License v3.0 — see [LICENSE](LICENSE) for details.
