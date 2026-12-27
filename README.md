<div align="center">
  <img src="app/src/main/res/drawable/img_splash_logo.png" alt="Techno Board Android Smartboard Logo" width="190" />
  <h1>Techno Board — Android Smartboard &amp; Interactive Whiteboard App</h1>
  <p><strong>Free, Open-Source Interactive Whiteboard APK for Android Smartboards, Tablets &amp; Classroom Displays</strong></p>
  <p>Dark Glass UI • 2–4 Zone Split-Screen • 200+ Geometric &amp; Math Shapes • PDF/Office Annotation • Offline Handwriting-to-Text • Floating Web Browser • SVG &amp; Excalidraw Diagrams • 3D Models</p>

  <p>
    <a href="https://github.com/badrinath8/TechnoBoard-with-3d-models/releases/latest">
      <img src="https://img.shields.io/github/v/release/badrinath8/TechnoBoard-with-3d-models?label=Download%20APK&amp;color=22C55E&amp;style=for-the-badge" alt="Download Latest APK" />
    </a>
    <a href="https://github.com/badrinath8/TechnoBoard-with-3d-models/actions/workflows/ci.yml">
      <img src="https://img.shields.io/github/actions/workflow/status/badrinath8/TechnoBoard-with-3d-models/ci.yml?branch=main&amp;label=Android%20CI&amp;style=for-the-badge" alt="Android CI" />
    </a>
    <a href="https://buymeachai.ezee.li/badri9th">
      <img src="https://img.shields.io/badge/Support-Buy%20Me%20A%20Chai%20(UPI)-F59E0B?style=for-the-badge" alt="Buy Me A Chai (UPI)" />
    </a>
  </p>
  <p>
    <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026--34)-3DDC84?logo=android&amp;logoColor=white" alt="Android 8.0+" />
    <img src="https://img.shields.io/badge/Kotlin-1.9%20%7C%20JVM%2017-7F52FF?logo=kotlin&amp;logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/Version-1.2.0%20(Build%206)-38BDF8" alt="Version 1.2.0" />
    <img src="https://img.shields.io/badge/License-GPL--3.0-blue" alt="GPL-3.0 License" />
  </p>

  <p>
    <a href="#download--install">Download</a> •
    <a href="#screenshots">Screenshots</a> •
    <a href="#key-features">Features</a> •
    <a href="#support-the-developer">Support</a> •
    <a href="#project-architecture">Architecture</a> •
    <a href="#building--testing-locally">Build</a>
  </p>
</div>

---

## About Techno Board

**Techno Board** (`com.techno.whiteboard`) is a native **Android smartboard and digital teaching whiteboard application** purpose-built for 75-inch interactive flat panels, Android tablets, and landscape classroom displays (`sensorLandscape`). Designed for **teachers, presenters, and students**, it combines a refined **Dark Glass UI** and hardware-accelerated infinite canvas with multi-user **split-screen zones**, **200+ precision geometric and math shapes**, **multi-format document import (PDF, DOCX, XLSX, PPTX, CSV)**, a **zone-confined floating web browser**, **interactive 3D models, SVG icons & Excalidraw diagrams**, and **offline AI handwriting & shape recognition** built specifically for buttonless infrared styluses.

| Detail | Info |
| :--- | :--- |
| **Platform** | Android 8.0+ (API 26–34) — universal APK (`TechnoBoard-latest.apk`) |
| **Distribution** | Direct GitHub Releases, **Komi Store** (`komistore.app`), and **Obtainium** compatible |
| **Privacy & Cost** | 100% Free, Open-Source (GPL-3.0), Ad-Free, No Account, Offline AI Engine |
| **Developer** | Badri Nath Choudhary (`@badri9th`) |

---

## Download & Install

1. **Direct APK Download:** Grab the latest universal installer from [**GitHub Releases (`TechnoBoard-latest.apk`)**](https://github.com/badrinath8/TechnoBoard-with-3d-models/releases/latest/download/TechnoBoard-latest.apk).
2. **Komi Store (GitHub Store App):** Search for **TechnoBoard-with-3d-models** inside **Komi Store** on Android and tap **Install** — all releases share consistent persistent APK signing so future updates upgrade cleanly in place.
3. **Built-In OTA Updater:** Open **Settings → Updates → Check for Update** inside Techno Board to check [`version.json`](version.json) and install newer **Stable** or optional **Beta** builds directly inside the app with structured release highlights and a live progress bar.

---

## Screenshots

*Captured directly from an Android device running the latest Techno Board build.*

| Main Canvas & Dark Glass Toolbars | Split-Screen, Icon-First Bar & Classroom Tools |
| :---: | :---: |
| ![Main Whiteboard Canvas](docs/screenshots/01-main-canvas.png) | ![Split-Screen Mode with Icon-First Toolbar, Scoreboards and Timer](docs/screenshots/05-classroom-tools.png) |
| **200+ Geometric, 3D & Math Shapes Picker** | **SVG Repo & Excalidraw Asset Browser** |
| ![Geometric Shapes Picker](docs/screenshots/02-shapes-picker.png) | ![SVG Icons and Excalidraw Right-Side Panel](docs/screenshots/03-elements-3d.png) |
| **Floating Web Browser (Dark Glass UI)** | **Smart Stylus Gestures & Recognition** |
| ![Redesigned Floating Web Browser](docs/screenshots/07-floating-browser.png) | ![Smart Recognition and Stylus Settings](docs/screenshots/04-settings-panel.png) |
| **In-App OTA Updater & Beta Channel** | **About, Socials & UPI Support** |
| ![Updates Settings with Beta Toggle](docs/screenshots/06-settings-update.png) | ![About and Support Settings Tab](docs/screenshots/08-settings-about.png) |

---

## Key Features

### Refined Dark Glass UI & Infinite Canvas
- **Unified Dark Glass Interface:** Collapsible edge-docked **Side Toolbar** with anchored directional popovers, floating **Bottom Toolbar** with grouped dividers and active Sky Blue highlight, compact **Date Pill** (`27/12/2026` / `Date: dd/MM/yyyy`), and draggable **Zoom Pill** (`50%–200%` & Fit-to-Screen) with live percentage readout.
- **Animated Splash & Signature Reveal:** Smoothly reveals the developer signature inside the board icon alongside a startup progress bar and *"Developed By Badri9th"* credit.
- **Pen, Highlighter & Laser Pointer:** Normal, dotted, and wavy ink styles with live stroke preview, quick size presets, color palette, and an interactive custom color wheel.
- **200+ Geometric Shapes Catalog:** Categorized picker with **Frequently Used**, **2D Shapes (52)**, **Lines & Connectors (50)**, **3D Solids (50)**, and **Math & Graphs (50)** rendered accurately via `CustomShapePathBuilder` with outline or solid fill.
- **Multi-Mode Eraser:** Pixel eraser, single-stroke element eraser, and freehand lasso selection eraser.
- **Board Themes & Auto-Save:** Dark and Light modes with plain board, blackboard, green chalkboard, small/math grid, lined notebook, dotted, isometric, hexagonal, and music staff backgrounds — plus persistent auto-save across restarts (`CanvasAutoSaveManager`) and full multi-step Undo/Redo.

### Smart Stylus Gestures & Offline AI Recognition
Built specifically for **buttonless passive/IR smartboard styluses** — toggle every gesture independently in **Settings → Smart**:
- **Circle-to-Select (Lasso):** Draw a curved loop around strokes or objects and hold briefly (~0.4s) to select, move, scale, rotate, copy, delete, or convert ink to editable text.
- **Scribble-to-Erase:** Draw a quick wavy or zig-zag line over handwritten strokes or text blocks to erase them instantly.
- **Multi-Finger Gestures:** Two-finger tap to Undo; customizable Three-Finger Swipes (Left = Undo, Right = Redo, Down = Clear) plus Palm-to-Erase and Dual-Tip stylus support.
- **Smooth Ink Stabilization:** Real-time jitter reduction for crisp handwriting on large IR touchscreens.
- **Draw & Hold Shape Recognition:** Pause briefly at the end of a rough stroke to snap into clean lines, arrows, curved arrows, polygons, circles, or expandable tables using the downloadable 100-shape recognition pack.
- **Offline Handwriting-to-Text:** Powered by on-device **Google ML Kit Digital Ink (`en-US`)** with a live model download progress bar. Preserves handwritten layout and position cleanly, with optional hands-free auto-convert and double-tap editing.

### Split-Screen Multi-Zone Collaboration
- **2-Way, 3-Way & 4-Way Split Boards:** Divide the display into independent infinite zones (`SplitBoardContainer`) with color-coded zone borders and isolated board state.
- **Icon-First Floating Command Bar:** Minimal grabber handle, dynamic layout icon, **inline 1-tap color-coded Zone Pills** (`● 1`, `● 2`, ...), monochrome stroke icons, and a compact Exit button.
- **Visual Grid & Segmented Popovers:** Anchored Dark Glass popovers directly below each top-bar icon — 2×2 mini-diagram grid for **Split Layout**, visual grid for **Backgrounds**, horizontal segmented pills for **Bottom Toolbars** (`Unified Bar` | `Per-Zone Bars`) and **Scoreboard** (`Off` | `Per-Zone` | `Unified`), and compact zone tiles for **Web Browser**.
- **Strict Zone Confinement & Classroom Tools:** Per-zone Floating Browsers and Scoreboards stay inside their assigned zone bounds, paired with a draggable **Stopwatch / Countdown Timer** and **Winner & Rankings** summary.

### Documents, Floating Browser, Diagrams & 3D Models
- **Document & PDF Import (`PDF`, `DOCX`, `XLSX`, `PPTX`, `CSV`):** Thumbnail page selector, single-page (`1P`) or two-page (`2P`) view, jump-to-page navigation, zoom-preserving page flips, lock/unlock toggle, and full pen/highlighter annotation.
- **Redesigned Floating Web Browser:** Single sleek Dark Glass top bar with quick-access chips (`Images`, `YouTube`, `Wikipedia`, `Color By #`), **Desktop Mode** with persistent zoom, **Overflow Menu**, rounded WebView clipping, **Insert High-Res**, **Crop** guide pill, and single-canvas hide/restore toggle.
- **SVG Repo, Excalidraw & 3D Models:** Right-side slide-out browser for **SVG Repo** icons and bundled **Excalidraw** diagram libraries (with Recent history and one-tap canvas insertion), plus an interactive **Three.js GLTF/OBJ 3D Model Viewer** (`Sketchfab` search support).
- **Redesigned 7-Tab Settings & Updater:** Live auto-save across **Appearance**, **Tools**, **Smart**, **Workspace**, **Admin** (PIN-protected splash customization), **Updates** (redesigned OTA dialog with bullet highlight cards, pinned footer, optional **Beta Releases** toggle, *Download* / *Later* / *Skip*), and **About**.

---

## Support the Developer

**Techno Board** is 100% free, open-source, and ad-free. If it helps your classroom, teaching, or presentations, consider buying me a chai via **UPI**!

<div align="center">
  <a href="https://buymeachai.ezee.li/badri9th" target="_blank" rel="noopener noreferrer">
    <img src="https://buymeachai.ezee.li/assets/images/buymeachai-button.png" alt="Buy Me A Chai" width="210" />
  </a>
  <br />
  <sub>Direct UPI support link: <a href="https://buymeachai.ezee.li/badri9th">https://buymeachai.ezee.li/badri9th</a></sub>
</div>

---

## Project Architecture

```text
app/src/main/java/com/techno/whiteboard/
├── MainActivity.kt                         # Workspace, toolbars, settings, dialogs & updater wiring
├── canvas/
│   ├── WhiteboardCanvasView.kt             # Infinite canvas, touch pipeline, selection & rendering
│   ├── StylusGestureDetector.kt            # Circle-to-Select, Scribble-to-Erase & ink smoothing
│   ├── ShapeRecognizer.kt                  # Draw & Hold geometric shape & table recognizer
│   ├── HandwritingRecognitionManager.kt    # Offline ML Kit Digital Ink (en-US) & layout clustering
│   ├── ConnectorHelper.kt                  # Smart connector endpoint attachment
│   └── CanvasAutoSaveManager.kt            # Persistent board auto-save & restore
├── shapes/
│   ├── ShapeCatalog.kt                     # 200+ shape catalog (Frequent, 2D, Lines, 3D, Math)
│   ├── CustomShapePathBuilder.kt           # Vector Path builder for all custom shapes
│   ├── ShapePackManager.kt                 # Downloadable 100-shape recognition pack manager
│   ├── ShapePickerAdapter.kt               # RecyclerView adapter for shape grid
│   └── ShapeThumbnailView.kt               # Live mini vector shape preview renderer
├── pdf/
│   ├── DocumentImportParser.kt             # PDF, DOCX, XLSX, PPTX & CSV multi-format parser
│   ├── ImportPagesDialog.kt                # Thumbnail page selector & grid/row/stack import
│   └── PdfAnnotationHelper.kt              # Native PdfRenderer page controller
├── elements/
│   ├── Floating3DModelView.kt              # Three.js GLTF/OBJ interactive 3D viewport
│   ├── OnlineAssetsSearchDialog.kt         # Right-side SVG Repo & Excalidraw asset browser
│   ├── ExcalidrawRegistryService.kt        # Excalidraw library catalog & local Recent cache
│   ├── ExcalidrawLibraryParser.kt          # Excalidraw element decoder & renderer
│   ├── SvgIconSearchService.kt             # SVG Repo search & fetch client
│   └── Sketchfab3DDialog.kt                # Sketchfab 3D model search & download
├── search/
│   ├── FloatingBrowserView.kt              # Zone-confined Dark Glass floating WebView browser
│   ├── ImageSearchDialog.kt                # Web image search dialog
│   └── SnipOverlayView.kt                  # Screen region crop overlay with guide pill
├── ui/
│   ├── SplitBoardContainer.kt              # 1/2/3/4-zone split board host & borders
│   ├── SideToolbarPopoverHelper.kt         # Anchored side & top-bar Dark Glass popover builder
│   ├── SettingsDropdownHelper.kt           # Custom Dark Glass dropdown picker for Settings
│   ├── SplashSignatureRevealView.kt        # Animated handwritten signature splash reveal
│   ├── FloatingWindowBoundsHelper.kt       # Zone & screen boundary clamping for floating views
│   ├── FloatingTimerView.kt                # Draggable countdown & stopwatch timer
│   ├── FloatingScoreboardView.kt           # Unified floating team scoreboard
│   ├── ZoneScoreboardView.kt               # Per-zone confined scoreboard badge
│   ├── DraggableEdgeToolbarLayout.kt       # Edge-draggable floating toolbar container
│   └── UiScaleHelper.kt                    # Cross-screen responsive UI scaling
├── model/
│   ├── Models.kt                           # DrawingStroke, WhiteboardImage, WhiteboardText & handles
│   └── ScoreboardManager.kt                # Team score & mode state manager
└── update/
    └── AppUpdateManager.kt                 # GitHub version.json OTA updater & beta channel
```

---

## Building & Testing Locally

### Prerequisites
- Android Studio Hedgehog+ or Android SDK (`compileSdk = 34`, `minSdk = 26`)
- JDK 17

### Commands
```bash
# Run all 90 unit & Robolectric tests across 11 suites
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

### GitHub Repository Signing Secrets
Add these 4 secrets under **Settings → Secrets and variables → Actions** so local and CI builds share the same signature for conflict-free OTA updates:

| Secret Name | Description |
| :--- | :--- |
| `KEYSTORE_BASE64` | Base64-encoded `.jks` signing keystore |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Key alias inside the keystore |
| `KEY_PASSWORD` | Key password |

### Version Bump Helper
Use [`scripts/bump_version.ps1`](scripts/bump_version.ps1) before pushing a new release so [`app/build.gradle.kts`](app/build.gradle.kts) and [`version.json`](version.json) stay synchronized:
```powershell
.\scripts\bump_version.ps1 -VersionName "1.2.1" -ReleaseNotes "• Changelog summary here"
```

---

## Connect & License

<p>
  <a href="https://github.com/Badri9th">GitHub</a> •
  <a href="https://www.instagram.com/badri9th/">Instagram (@badri9th)</a> •
  <a href="mailto:badri9th@gmail.com">badri9th@gmail.com</a> •
  <a href="https://buymeachai.ezee.li/badri9th">Buy Me A Chai (UPI)</a>
</p>

Licensed under the **GNU General Public License v3.0** — see [LICENSE](LICENSE) for full details.
