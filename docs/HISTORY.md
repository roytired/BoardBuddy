# BoardBuddy — Completed Milestone History

Archived from `PLAN.md` to keep active context files concise. For current architecture and guardrails, see [PLAN.md](../PLAN.md) and [AGENTS.md](../AGENTS.md).

## Phase 1 — Windows Desktop (Milestones 1–6)

### Milestone 1 — Scaffold, Blackboard Ultra Shell & Subjects
- Environment check & Gradle 9.3.1 + Compose Multiplatform 1.13.0 + SQLDelight 2.3.2 scaffold with empty app launch verification.
- Full SQLDelight v1 core schema (`subject`, `schedule_block`, `schedule_override`, `assignment`, `note`, `attachment`, `attachment_link`, `app_setting`) with foreign keys and safe file-backed reopen behavior.
- Blackboard Ultra shell: `#1F2124` dark left navigation rail (6 destinations), `#F4F5F7` workspace canvas, and 2-layer stacked `SlideOverHost` (`Esc` / backdrop click to pop one layer).
- **Subjects CRUD:** Adaptive color-coded subject cards, 10-swatch WCAG-verified color palette, Subject Detail slide-over (Layer 1) with inner tabs (`Overview`, `Schedule`, `Deadlines`, `Notes & Files`), Edit Subject slide-over (Layer 2), and Delete confirmation.

### Milestone 2 — Flexible Weekly Schedule
- Interactive Mon–Sun weekly schedule grid with clickable empty time slots to add blocks.
- Recurring weekly classes + dated one-off blocks + per-date overrides (*"Edit/cancel this occurrence only"* vs. *"Edit whole weekly series"*).
- Slide-over block editor with quick time-nudge buttons (`±15m`) and live overlap warnings.
- Subject Detail `Schedule` tab integration.

### Milestone 3 — Assignments, Deadlines & Live `Today` Stream
- Unified `Deadlines` workspace with status (`To Do` / `In Progress` / `Done`), priority (`Low` / `Medium` / `High`), subject link or standalone mode, and filters.
- Live `Today` Activity Stream dashboard showing today's scheduled classes (respecting overrides), due/overdue assignments, and quick-add actions.
- Subject Detail `Deadlines` tab integration.

### Milestone 4 — Simple Markdown Notes, File Safekeeping & Quick Search (`Ctrl+K`)
- Standalone, subject-linked, and item-attached Markdown notes with formatting toolbar (`# `, `**`, `- `, `- [ ] `) and interactive Preview checklist toggling.
- File & image safekeeping: file picker + drag-and-drop import into `%LOCALAPPDATA%\BoardBuddy\attachments\` with **50 MB** per-file limit, SHA-256 tracking, and orphan cleanup.
- In-app image thumbnails + zoomable lightbox; one-click **Open in Default App** / **Reveal in Explorer** for PDFs and documents.
- Global Quick Search (`Ctrl+K`) modal across subjects, deadlines, notes, and saved filenames.

### Milestone 5 — Offline Reminders, Windows Tray, Startup Toggle & `.boardbuddy` Backup
- Offline reminder scheduler with global defaults (e.g., 15 min before class; 1 day + 1 hour before deadline) and per-item mute/custom offset overrides.
- Compose Desktop System Tray (`Open`, `Mute/Resume Reminders`, `Quit`) when closing the window, plus safe packaged-only Windows Startup toggle in `Settings`.
- `.boardbuddy` ZIP export and Replace Restore (with validation + automatic pre-restore safety snapshot).

### Milestone 6 — Theme Engine, Curated Color Presets & Lightweight Whiteboard
- **Theme Engine & 6 Curated Color Presets:**
  - `ThemeMode` (`LIGHT`, `DARK`) and 6 paired Light/Dark `ThemePreset` palettes (`Slate` default, `Ocean`, `Forest`, `Sunset`, `Lavender`, `Paper`) driving Material 3 `ColorScheme` and extended semantic tokens via `CompositionLocal` (`LocalBoardBuddyColors`).
  - Persisted via `theme_mode` and `theme_preset` keys in `app_setting` with safe fallback defaults for missing/unknown keys and seamless `.boardbuddy` backup/restore compatibility.
  - Full UI color audit replacing hardcoded light-only colors across screens, slide-overs, dialogs, badges, and overlap warnings, plus dark-mode readability adjustments for subject accents.
- **Animated Sun/Moon Toggle & Appearance Picker:**
  - Pure-vector animated Sun/Moon dark-mode toggle button pinned in the left navigation rail footer with hover tooltip.
  - **Appearance & Theme** card in `Settings` with Light/Dark selector and visual preset swatch cards with instant live preview.
- **Lightweight Whiteboard (Sketchpad):**
  - New `Whiteboard` workspace destination in the left navigation rail with state hoisted in `BoardBuddyApp` so switching tabs preserves the active sketch.
  - Pure-Kotlin stroke model and snapshot-based undo/redo/clear reducer (`WhiteboardState` / `WhiteboardReducer`) unit-tested in `:shared:jvmTest` without Skiko graphics dependencies.
  - Freehand Pen (drag + single-click dot), offscreen-composited `BlendMode.Clear` Eraser (~2.5x brush width) over a theme-aware dot-grid surface with `clipToBounds()`, Auto-contrast default ink + 5 marker colors, 3 brush sizes (`S`/`M`/`L`), Undo, Redo, and undoable Clear.
  - Scoped `Ctrl+Z` / `Ctrl+Y` / `Ctrl+Shift+Z` shortcuts active only when Whiteboard is open with no modal, slide-over, or text input focused, preserving `Ctrl+K` and `Esc`.

## Phase 2 — Android Port (Milestones A1–A6)
- **Milestone A1 — Gradle, AGP & KMP Target Setup:** Added `com.android.kotlin.multiplatform.library` to `:shared`, created `:androidApp` (`applicationId = "com.boardbuddy.app"`, `minSdk = 26`, `compileSdk = 37`, `targetSdk = 37`), configured `AndroidManifest.xml`, `FileProvider`, adaptive Concept 5 launcher icons, and verified Android Lint + debug APK assembly.
- **Milestone A2 — Android Platform `expect`/`actual` Layer (`shared/src/androidMain`):** Implemented `AppPaths`, `DatabaseDriverFactory` (`AndroidSqliteDriver` with `PRAGMA foreign_keys = ON`), SAF `OpenDocument`/`CreateDocument` `PlatformFiles` bridge (50 MB streaming cap, SHA-256, EXIF-aware image downsampling, dynamic `FileProvider` authority), and cross-platform `BackupService.android.kt` with host unit tests.
- **Milestone A3 — Adaptive Mobile Shell & Navigation:** Added responsive window classes (`< 840.dp` phone Top App Bar + 5-tab Bottom Bar vs. `>= 840.dp` Blackboard Ultra NavigationRail), full-width phone `SlideOverHost` with edge-to-edge + `imePadding()`, and layered Android predictive Back handling (`ImageLightboxDialog` → `QuickSearchDialog` → `SlideOverStack` → root tab).
- **Milestone A4 — Mobile Screen Ergonomics & Previews:** Adapted `ScheduleScreen` (Day default on `< 720.dp` + scrollable Week with sticky hours gutter), `WhiteboardScreen` (primary `down.id` palm-rejection pointer tracking, `40.dp+` toolbar targets, capability-gated shortcut hints), `NotesScreen`/`NoteEditorSlideOver` keyboard ergonomics, `SettingsScreen` via `PlatformCapabilities`, and Compose Previews across `320dp @ 2.0x`, `411dp` Light/Dark, and `900dp` tablet.
- **Milestone A5 — Offline Background Reminders & Deep-Linking:** Extended `ReminderEngine.findNextReminderTrigger(...)`, implemented notification channels, `ReminderNotifier` (API 33+ `POST_NOTIFICATIONS` + Settings Test Notification), self-rescheduling `WorkManager` `OneTimeWorkRequest`s (`ReminderWorker`/`ReminderScheduler`), `Boot/Time/Timezone` receiver, and one-shot cold/warm deep-linking on `singleTop` `MainActivity` with `ReminderEngineTest` and `ReminderScheduleMathTest` (`tr-TR` locale verified).
- **Milestone A6 — Live Emulator QA, Cross-Platform Round-Trip & CI:** Live `Medium_Phone_API_37.0` emulator QA (including Test Notification shade tap across warm & cold starts and rotation persistence), bidirectional Windows Desktop ↔ Android `.boardbuddy` ZIP backup round-trip verification, updated docs (`PLAN.md`, `AGENTS.md`), and `.github/workflows/build-android.yml`.
