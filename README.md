<div align="center">
  <img src="app/src/main/res/drawable/img_splash_logo.png" alt="Techno Board Android Smartboard Logo" width="190" />
  <h1>Techno Board — Android Smartboard &amp; Interactive Whiteboard App</h1>
  <p><strong>Free, Open-Source Interactive Whiteboard APK for Android Smartboards, Tablets &amp; Classroom Displays</strong></p>
  <p>Infinite 2D Canvas • 2–4 Zone Split-Screen • 200+ Geometric &amp; Math Shapes • PDF/Office Annotation • Offline Handwriting-to-Text • Floating Web Browser • 3D Models &amp; Excalidraw</p>

  <p>
    <a href="https://github.com/badrinath8/TechnoBoard-with-3d-models/releases/latest">
      <img src="https://img.shields.io/github/v/release/badrinath8/TechnoBoard-with-3d-models?label=Download%20APK&amp;color=22C55E" alt="Download Latest APK" />
    </a>
    <a href="https://github.com/badrinath8/TechnoBoard-with-3d-models/actions/workflows/ci.yml">
      <img src="https://github.com/badrinath8/TechnoBoard-with-3d-models/actions/workflows/ci.yml/badge.svg" alt="Android CI" />
    </a>
    <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026--34)-3DDC84?logo=android&amp;logoColor=white" alt="Android 8.0+" />
    <img src="https://img.shields.io/badge/Kotlin-1.9%20%7C%20JVM%2017-7F52FF?logo=kotlin&amp;logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/License-GPL--3.0-blue" alt="GPL-3.0 License" />
  </p>
</div>

---

## About Techno Board

**Techno Board** (`com.techno.whiteboard`) is a native **Android smartboard and digital teaching whiteboard application** purpose-built for 75-inch interactive flat panels, Android tablets, and landscape displays (`sensorLandscape`). Designed for **teachers, presenters, and students**, it combines an infinite hardware-accelerated drawing canvas with multi-user **split-screen zones**, **200+ precision geometric and math shapes**, **multi-format document import (PDF, DOCX, XLSX, PPTX, CSV)**, an **embedded floating web browser**, **interactive 3D models & Excalidraw diagrams**, and **offline AI handwriting & shape recognition** engineered specifically for buttonless infrared styluses.

* **Platform:** Android 8.0+ (API 26–34) — universal APK (`TechnoBoard-latest.apk`)
* **Distribution:** Direct GitHub Releases, **Komi Store** (`komistore.app`), and **Obtainium** compatible
* **Privacy & Cost:** 100% Free, Open-Source (GPL-3.0), Ad-Free, Offline Handwriting & Shape Engine

---

## Download & Install (Komi Store / GitHub / Obtainium)

1. **Komi Store (GitHub Store App):** Search for **TechnoBoard-with-3d-models** inside **Komi Store** on Android and tap **Install** — releases ship with consistent persistent APK signing so future updates upgrade cleanly in place.
2. **Direct APK Download:** Grab the latest universal installer from [**GitHub Releases (`TechnoBoard-latest.apk`)**](https://github.com/badrinath8/TechnoBoard-with-3d-models/releases/latest/download/TechnoBoard-latest.apk).
3. **Built-In Auto-Updater:** Open **Settings → Update → Check Update** inside Techno Board to check [`version.json`](version.json) and install newer releases directly from GitHub with live progress tracking.

---

## Screenshots

| Main Canvas & Floating Toolbars | Split-Screen, Scoreboard & Timer |
| :---: | :---: |
| ![Main Whiteboard Canvas](docs/screenshots/01-main-canvas.png) | ![Split Screen & Floating Classroom Tools](docs/screenshots/05-classroom-tools.png) |
| **200+ Shapes, Lines, 3D & Math Picker** | **3D Models, SVG Icons & Excalidraw Elements** |
| ![Geometric Shapes Picker](docs/screenshots/02-shapes-picker.png) | ![Elements & 3D Models Picker](docs/screenshots/03-elements-3d.png) |
| **Smart Recognition & Stylus Settings** | **In-App GitHub OTA Updater** |
| ![Smart Recognition Settings](docs/screenshots/04-settings-panel.png) | ![Software Update Settings](docs/screenshots/06-settings-update.png) |

---

## Key Features

### Infinite Whiteboard Canvas & Precision Drawing Tools
- **Pen, Highlighter & Laser Pointer:** Smooth normal, dotted, and wavy ink styles with live stroke preview, quick size presets, color palette, and an interactive custom color wheel.
- **200+ Geometric Shapes Catalog:** Categorized picker with **Frequently Used**, **2D Shapes (52)**, **Lines & Connectors (50)**, **3D Solids (50)**, and **Math & Graphs (50)** rendered accurately via `CustomShapePathBuilder` with outline or solid fill.
- **Multi-Mode Eraser:** Pixel eraser, single-stroke element eraser, and freehand lasso selection eraser.
- **Classroom Themes & Templates:** Dark and Light modes with plain board, blackboard, green chalkboard, small/math grid, lined notebook, dotted, isometric, hexagonal, and music staff backgrounds.
- **Classroom Convenience:** Persistent auto-save across app restarts (`CanvasAutoSaveManager`), full multi-step Undo/Redo history, zoom HUD (`50%–200%` & Fit-to-Screen), and a configurable top-right date badge (`Date: dd/MM/yyyy`).

### Smart Stylus Gestures & Offline AI Recognition
Built specifically for **buttonless passive/IR smartboard styluses**—toggle every gesture independently in **Settings → Stylus** and **Settings → Recognition**:
- **Circle-to-Select (Lasso):** Draw a curved loop around existing ink or objects and hold briefly (~0.4s) to select, move, scale, rotate, copy, delete, or convert ink to editable text (rectangular pen drawings remain normal ink).
- **Scribble-to-Erase:** Draw a quick wavy or zig-zag line over handwritten strokes or text blocks to erase them instantly.
- **Multi-Finger Gestures:** Two-finger tap to Undo; customizable Three-Finger Swipes (Left = Undo, Right = Redo, Down = Clear) plus Palm-to-Erase and Dual-Tip stylus support.
- **Smooth Ink:** Real-time jitter reduction for clean handwriting on large IR touchscreens.
- **Draw & Hold Shape Recognition:** Pause briefly at the end of a rough stroke to snap into clean lines, arrows, curved arrows, polygons, circles, or table dividers using the downloadable 100-shape recognition pack.
- **Offline Handwriting-to-Text:** Powered by on-device **Google ML Kit Digital Ink (`en-US`)** with a live model download progress bar. Preserves your handwritten single-line/wide layout and position cleanly, with optional hands-free auto-convert and double-tap editing.

### Split-Screen Multi-Zone Collaboration
- **2-Way, 3-Way & 4-Way Split Boards:** Divide the display into independent infinite boards (`SplitBoardContainer`) with color-coded active zone borders and a top-center floating command bar featuring modern dropdown menus.
- **Flexible Toolbars:** Choose between **1 Unified Bar** or **Per-Zone Toolbars** inside each split section; drag left, bottom, and top toolbars freely and adjust scale independently.
- **Strict Zone Confinement:** Per-zone Floating Browsers and Zone Scoreboards automatically stay inside their assigned zone when spawned, dragged, resized, or switched across split layouts.
- **Classroom Utilities:** Always-on-top **Scoreboard / Winner Counter** (Unified or Per-Zone) and draggable **Countdown / Stopwatch Timer** with alert duration controls.

### Documents, Floating Browser, 3D Models & Diagrams
- **Document & PDF Import (`PDF`, `DOCX`, `XLSX`, `PPTX`, `CSV`):** Preview pages with thumbnail selection, single-page (`1P`) or two-page (`2P`) view, direct jump-to-page navigation, zoom-preserving page flips, and full pen/highlighter annotation.
- **Floating Web Browser:** Multi-window floating WebView with **Desktop Mode** toggle, custom zoom `%`, **Draw** / **Copy** / **Crop** image actions, and top-bar **Insert High-Res** directly onto the active zone canvas.
- **3D Models & Diagram Elements:** Interactive **Three.js GLTF/OBJ 3D Model Viewer** (`Sketchfab` search support), **SVG Repo** icon search sidebar, and bundled **Excalidraw** diagram libraries with Recent history and one-tap canvas insertion.
- **Andy Admin Panel & GitHub OTA Updater:** PIN-protected settings for splash intro customization, plus built-in GitHub [`version.json`](version.json) self-updates with *Download*, *Later* (up to 2 reminders/week), and *Skip Update*.

---

## Project Architecture

```text
app/src/main/java/com/techno/whiteboard/
├── MainActivity.kt                         # Main workspace, toolbars, settings, dialogs & updater wiring
├── canvas/
│   ├── WhiteboardCanvasView.kt             # Infinite canvas, touch pipeline, selection & rendering
│   ├── StylusGestureDetector.kt            # Circle-to-Select, Scribble-to-Erase & ink smoothing
│   ├── ShapeRecognizer.kt                  # Draw & Hold geometric shape classifier & snapping
│   ├── HandwritingRecognitionManager.kt    # Offline ML Kit Digital Ink (en-US) recognition & clustering
│   ├── ConnectorHelper.kt                  # Smart connector endpoint attachment
│   └── CanvasAutoSaveManager.kt            # Persistent board auto-save & restore
├── shapes/
│   ├── ShapeCatalog.kt                     # 200+ shape catalog (Frequent, 2D, Lines, 3D, Math)
│   ├── CustomShapePathBuilder.kt           # Vector Path builder for all custom catalog shapes
│   ├── ShapePackManager.kt                 # Downloadable 100-shape recognition pack manager
│   └── ShapePickerAdapter.kt               # RecyclerView adapter & live ShapeThumbnailView previews
├── pdf/
│   ├── DocumentImportParser.kt             # PDF, DOCX, XLSX, PPTX & CSV multi-format parser
│   ├── ImportPagesDialog.kt                # Thumbnail page selector & grid/row/stack import
│   └── PdfAnnotationHelper.kt              # Native PdfRenderer page controller
├── elements/
│   ├── Floating3DModelView.kt              # Three.js GLTF/OBJ interactive 3D viewport
│   ├── OnlineAssetsSearchDialog.kt         # SVG Repo & Excalidraw right-side asset browser
│   └── ExcalidrawRegistryService.kt        # Excalidraw library catalog & local Recent cache
├── search/
│   ├── FloatingBrowserView.kt              # Zone-confined floating WebView browser & capture
│   ├── ImageSearchDialog.kt                # Web image search dialog
│   └── SnipOverlayView.kt                  # Screen region crop overlay
├── ui/
│   ├── SplitBoardContainer.kt              # 1/2/3/4-zone split board host & borders
│   ├── TopToolbarDropdownHelper.kt         # Unified modern glass dropdown menu builder
│   ├── FloatingWindowBoundsHelper.kt       # Zone & screen boundary clamping for floating views
│   ├── FloatingTimerView.kt                # Draggable countdown & stopwatch timer
│   ├── FloatingScoreboardView.kt           # Unified floating team scoreboard
│   ├── ZoneScoreboardView.kt               # Per-zone confined scoreboard badge
│   └── UiScaleHelper.kt                    # Cross-screen responsive UI scaling
├── model/
│   ├── Models.kt                           # DrawingStroke, WhiteboardImage, WhiteboardText & handles
│   └── ScoreboardManager.kt                # Team score & mode state manager
└── update/
    └── AppUpdateManager.kt                 # GitHub version.json OTA updater & FileProvider installer
```

---

## Building & Testing Locally

### Prerequisites
- Android Studio Hedgehog+ or Android SDK (`compileSdk = 34`, `minSdk = 26`)
- JDK 17

### Commands
```bash
# Run all 73 unit & Robolectric tests
./gradlew testDebugUnitTest

# Build APK
./gradlew assembleDebug
```
On Windows PowerShell: `.\gradlew.bat testDebugUnitTest assembleDebug`.

---

## Automated Releases & Consistent Signing

GitHub Actions workflows in [`.github/workflows/`](.github/workflows):
1. **[`ci.yml`](.github/workflows/ci.yml)** — Runs unit tests on pushes/PRs to `main`, builds the persistently signed APK (when signing secrets are configured), and publishes **`TechnoBoard-vX.Y.Z.apk`** + **`TechnoBoard-latest.apk`** to GitHub Releases under tag `vX.Y.Z`.
2. **[`release.yml`](.github/workflows/release.yml)** — Supports manual `workflow_dispatch` or `v*` tag releases with custom release notes and signed Release APK output.

### GitHub Repository Signing Secrets (Same Signature Across PC & CI)
Add these 4 repository secrets under **Settings → Secrets and variables → Actions**:

| Secret Name | Description |
| :--- | :--- |
| `KEYSTORE_BASE64` | Base64-encoded `.jks` signing keystore |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Key alias inside the keystore |
| `KEY_PASSWORD` | Key password |

### Version Bump Helper
Use [`scripts/bump_version.ps1`](scripts/bump_version.ps1) before pushing a new release so [`app/build.gradle.kts`](app/build.gradle.kts) and [`version.json`](version.json) stay synchronized:
```powershell
.\scripts\bump_version.ps1 -VersionName "1.1.2" -ReleaseNotes "• Changelog summary here"
```

---

## License

Licensed under the **GNU General Public License v3.0** — see [LICENSE](LICENSE) for full details.
