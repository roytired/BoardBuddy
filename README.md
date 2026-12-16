<p align="left">
  <img src="assets/branding/boardbuddy-logo.png" width="72" alt="BoardBuddy logo" />
</p>

# BoardBuddy

An offline-first student companion app for **Windows Desktop** (with **Android** planned for Phase 2 sharing the `:shared` core) built with Kotlin, Compose Multiplatform, Material 3, and SQLDelight. No accounts, no cloud backend, and no internet connection required—all schedules, deadlines, markdown notes, attachments, and preferences stay locally on your device.

## Feature Showcase

- **Today Dashboard:** Live Activity Stream showing today's scheduled classes (respecting per-date overrides with **Now** and **Up Next** indicators), due and overdue assignments, and quick-add actions.
- **Subjects:** Color-coded subject cards backed by a 10-swatch WCAG-verified palette, 2-layer Blackboard Ultra slide-over detail panels (`Overview`, `Schedule`, `Deadlines`, `Notes & Files`), and full CRUD.
- **Weekly Schedule & Overlap Detection:** Interactive Mon–Sun timetable supporting recurring weekly classes, dated one-off sessions, per-date overrides (edit or cancel a single occurrence vs. the whole series), `±15m` quick time nudges, and live overlap warnings.
- **Deadlines & Assignments:** Unified workspace with status (`To Do`, `In Progress`, `Done`), priority (`Low`, `Medium`, `High`), subject-linked or standalone items, and filtering.
- **Markdown Notes & Interactive Checklists:** Lightweight Markdown editor with a formatting toolbar (`# `, `**`, `- `, `- [ ] `) and an **Edit / Preview** toggle where clicking checkboxes directly toggles `- [ ]` ↔ `- [x]` in the note.
- **Local Attachments & Image Lightbox:** File picker and drag-and-drop import into `%LOCALAPPDATA%\BoardBuddy\attachments\` with a 50 MB per-file guardrail, SHA-256 deduplication, orphan-only cleanup, a zoomable in-app image lightbox, and one-click **Open** / **Reveal in Explorer**.
- **Quick Search (`Ctrl+K`):** Instant global search modal across subjects, deadlines, notes, and saved attachment filenames (`Esc` dismisses dialogs and slide-over panels one layer at a time).
- **Offline Reminders & Windows System Tray:** Local class and deadline notifications with global defaults and per-item mute/custom reminder offsets, minimize-to-tray support (`Open`, `Mute/Resume Reminders`, `Quit`), and a packaged-app **Launch on Windows startup** toggle.
- **Lock-Safe `.boardbuddy` Backup & Replace Restore:** Portable ZIP archives bundling a `VACUUM INTO` SQLite snapshot, `manifest.json`, and attachments, complete with archive validation and automatic pre-restore safety snapshots.
- **Animated Dark Mode & 6 Curated Color Presets:** Pure-vector animated Sun/Moon toggle pinned in the navigation rail plus 6 paired Light/Dark palettes (`Slate`, `Ocean`, `Forest`, `Sunset`, `Lavender`, `Paper`) persisted locally in SQLite.
- **Lightweight Whiteboard (Sketchpad):** Session-preserved freehand canvas with Pen (drag and click dot), offscreen `BlendMode.Clear` Eraser, Auto-contrast + 5 marker inks, `S`/`M`/`L` brushes, dot-grid canvas, undoable Clear, and scoped `Ctrl+Z` / `Ctrl+Y` / `Ctrl+Shift+Z` shortcuts.

## Download (Windows)

Pre-built Windows executables (no JDK required) are published on [GitHub Releases](https://github.com/roytired/BoardBuddy/releases):

- **Installer (`.msi`):** Installs BoardBuddy with Start Menu and Desktop shortcuts.
- **Portable (`BoardBuddy-windows-portable.zip`):** Extract anywhere and run `BoardBuddy.exe` directly.

> **Note:** Releases are currently unsigned, so Windows Defender SmartScreen may show a warning on first launch. Click **More info → Run anyway** to proceed.

## Run & Build (Windows)

### Prerequisites
- **JDK 17+** (or Android Studio's JBR—`gradlew.bat` automatically detects `%ProgramFiles%\Android\Android Studio\jbr` when `JAVA_HOME` is unset).

### Commands

```powershell
# Launch the Windows desktop app
.\gradlew.bat :desktopApp:run

# Run unit tests and compile the desktop target
.\gradlew.bat :shared:jvmTest --rerun-tasks :desktopApp:compileKotlinJvm

# Run the automated desktop smoke test (outputs BOARDBUDDY_SMOKE_TEST_OK)
.\gradlew.bat :desktopApp:run --args="--smoke-test"
```

## AI Transparency

BoardBuddy was **100% vibecoded** with AI assistance (**Google Antigravity**), guided, tested, and directed by Roy.

## License

Licensed under the **MIT License** (`Copyright (c) 2026 Roy`). See [LICENSE](LICENSE) for details.
