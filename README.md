<p align="left">
  <img src="assets/branding/boardbuddy-logo.png" width="72" alt="BoardBuddy logo" />
</p>

# BoardBuddy

An offline-first student companion app for **Windows Desktop** and **Android (Android 8.0+ / API 26+)** sharing a Kotlin Multiplatform `:shared` core built with Kotlin, Compose Multiplatform, Material 3, and SQLDelight. No accounts, no cloud backend, and no internet connection required—all schedules, deadlines, Markdown notes, attachments, and preferences stay locally on your device.

## Feature Showcase

- **Adaptive Cross-Platform UI (Windows & Android):** Responsive Compose Multiplatform layout switching between a desktop/tablet Blackboard Ultra navigation rail (`>= 840dp`) and a mobile Top App Bar + 5-tab Bottom Bar (`< 840dp`), full-width mobile slide-over sheets with edge-to-edge & keyboard (`imePadding`) ergonomics, and layered Android predictive Back navigation.
- **Today Dashboard:** Live Activity Stream showing today's scheduled classes (respecting per-date overrides with **Now** and **Up Next** indicators), due and overdue assignments, and quick-add actions.
- **Subjects:** Color-coded subject cards backed by a 10-swatch WCAG-verified palette, 2-layer Blackboard Ultra slide-over detail panels (`Overview`, `Schedule`, `Deadlines`, `Notes & Files`), and full CRUD.
- **Flexible Schedule & Overlap Detection:** Responsive Day view on phones (`< 720dp`) plus an interactive Mon–Sun weekly grid (with a sticky hours gutter on mobile), recurring weekly classes, dated one-off sessions, per-date overrides (edit or cancel a single occurrence vs. the whole series), `±15m` quick time nudges, and live overlap warnings.
- **Deadlines & Assignments:** Unified workspace with status (`To Do`, `In Progress`, `Done`), priority (`Low`, `Medium`, `High`), subject-linked or standalone items, and filtering.
- **Markdown Notes & Interactive Checklists:** Lightweight Markdown editor with a formatting toolbar (`# `, `**`, `- `, `- [ ] `) and an **Edit / Preview** toggle where clicking checkboxes directly toggles `- [ ]` ↔ `- [x]` in the note.
- **Local Attachments & Image Lightbox:** File import via Windows file picker / drag-and-drop (`%APPDATA%\BoardBuddy\attachments\`, with automatic one-time migration from legacy `%LOCALAPPDATA%\BoardBuddy\`) and Android Storage Access Framework (SAF), with a 50 MB per-file cap, SHA-256 deduplication, orphan-only cleanup, EXIF-aware image downsampling on Android, a zoomable in-app image lightbox, and one-click **Open** (Windows default app / Android `FileProvider`) & Windows **Reveal in Explorer**.
- **Quick Search (`Ctrl+K` / Mobile Search):** Instant global search modal across subjects, deadlines, notes (including matching by parent subject name), and saved attachment filenames (`Esc` / Android Back dismisses dialogs and slide-over layers one at a time).
- **Offline Reminders, Windows Tray & Android Background Notifications:** Shared offline reminder engine with global defaults and per-item mute/custom offsets; Windows native system tray (`Open`, `Mute/Resume Reminders`, `Quit`), minimize-to-tray, and packaged-app **Launch on Windows startup** toggle; Android self-rescheduling `WorkManager` background notifications that persist across reboots and time/timezone changes, Android 13+ notification permissions, in-app **Test Notification**, and cold/warm notification deep-linking straight to the relevant item.
- **Cross-Platform `.boardbuddy` Backup & Replace Restore:** Portable ZIP archives bundling a clean SQLite snapshot (`VACUUM INTO` on Desktop & Android 11+; WAL checkpoint fallback on Android 8–10), `manifest.json`, and attachments—supporting seamless **Windows ↔ Android** round-trip transfer, archive & Zip-Slip validation, and automatic pre-restore safety snapshots with rollback.
- **Animated Dark Mode, Native Windows Dark Title Bar & 6 Color Presets:** Pure-vector animated Sun/Moon toggle, automatic Windows 10/11 dark title bar styling synced to the active theme, and 6 paired Light/Dark palettes (`Slate`, `Ocean`, `Forest`, `Sunset`, `Lavender`, `Paper`) persisted locally in SQLite.
- **Lightweight Whiteboard (Sketchpad):** Session-preserved freehand canvas with Pen (drag and click/tap dot), offscreen `BlendMode.Clear` Eraser, Auto-contrast + 5 marker inks, `S`/`M`/`L` brushes, dot-grid canvas, primary-pointer palm-rejection tracking on touch screens, undoable Clear, and desktop `Ctrl+Z` / `Ctrl+Y` / `Ctrl+Shift+Z` shortcuts.

## Download

Pre-built binaries are published on [GitHub Releases](https://github.com/roytired/BoardBuddy/releases):

### Windows (no JDK required)
- **Installer (`.msi`):** Per-user installer with Start Menu and Desktop shortcuts.
- **Portable (`BoardBuddy-windows-portable.zip`):** Extract anywhere and run `BoardBuddy.exe` directly.

> **Note:** Windows releases are currently unsigned, so Windows Defender SmartScreen may show a warning on first launch. Click **More info → Run anyway** to proceed.

### Android (Android 8.0 / API 26+)
- **Signed APK (`BoardBuddy-android-release.apk`):** Download and install on your Android device (allow *Install unknown apps* if prompted).

## Project Architecture & Tech Stack

- **Modules:**
  - `:shared` — Kotlin Multiplatform core (`commonMain`, `jvmCommonMain`, `jvmMain`, `androidMain`): domain models, reminder/schedule/search engines, SQLDelight schema & repositories, `.boardbuddy` backup/restore, platform bridges, and shared Compose UI.
  - `:desktopApp` — Windows JVM entry point, built-in Compose `Tray`, native dark title bar styling, notifications, packaged-only startup toggle, drag-and-drop import, and Explorer reveal.
  - `:androidApp` — Android application, `singleTop` `MainActivity` with edge-to-edge & deep-linking, SAF file picker bridge, `FileProvider`, `WorkManager` background reminders, and adaptive launcher icons.
- **Stack:** Kotlin `2.3.20`, Compose Multiplatform & Material 3 `1.13.0`, SQLDelight `2.3.2`, `kotlinx-coroutines` `1.11.0`, `kotlinx-datetime` `0.8.0`, `kotlinx-serialization-json` `1.13.0`, Gradle `9.3.1`, AGP `9.1.0`, Android `WorkManager` / SAF / `FileProvider` (`minSdk 26`, `compileSdk 37`, `targetSdk 37`).
- **Local Storage:**
  - **Windows:** `%APPDATA%\BoardBuddy\` (`data/boardbuddy.db`, `attachments/`, `backups/`) — automatically migrated once from legacy `%LOCALAPPDATA%\BoardBuddy\`.
  - **Android:** App-private `filesDir` with identical layout for seamless `.boardbuddy` ZIP transfer.

For full architectural details and completed milestone history, see [PLAN.md](PLAN.md) and [docs/HISTORY.md](docs/HISTORY.md).

## Run & Build

### Prerequisites
- **Windows Desktop:** **JDK 17+** (or Android Studio's JBR—`gradlew.bat` automatically detects `%ProgramFiles%\Android\Android Studio\jbr` when `JAVA_HOME` is unset).
- **Android:** Android SDK with **API 37** platform (`platforms;android-37.0`) and build-tools.

### Commands

```powershell
# Launch the Windows desktop app
.\gradlew.bat :desktopApp:run

# Run the automated desktop smoke test (outputs BOARDBUDDY_SMOKE_TEST_OK)
.\gradlew.bat :desktopApp:run --args="--smoke-test"

# Build Android debug and release APKs
.\gradlew.bat :androidApp:assembleDebug
.\gradlew.bat :androidApp:assembleRelease

# Run shared, desktop, and Android unit tests + Android Lint
.\gradlew.bat :shared:jvmTest :shared:testAndroidHostTest :desktopApp:jvmTest :androidApp:testDebugUnitTest :androidApp:lintDebug
```

## AI Transparency

BoardBuddy was **100% vibecoded** with AI assistance (**Google Antigravity**), guided, tested, and directed by Roy.

## License

Licensed under the **MIT License** (`Copyright (c) 2026 Roy`). See [LICENSE](LICENSE) for details.
