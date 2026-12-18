# BoardBuddy — Architecture, Guardrails & Development Plan

## 1. Overview & Vision
**BoardBuddy** is an offline-first student companion app designed to help students manage and adjust their class schedules, track assignment deadlines, organize markdown notes, safekeep study files/images locally, and receive offline reminders.

- **Phase 1 (v1 MVP):** Windows Desktop application (built first for rapid daily desktop iteration).
- **Phase 2 (Android Port):** Native Android application (`:androidApp` + `:shared` `androidMain`) sharing the same `shared/commonMain` business logic, database schema, `.boardbuddy` backup format, and Compose UI components without a rewrite.
- **Visual & UX Direction (Blackboard Ultra-inspired):**
  - **Tablet / Desktop (`>= 840.dp`):** Dark charcoal left navigation rail (`#1F2124`) with **Today**, **Subjects**, **Schedule**, **Deadlines**, **Notes**, **Whiteboard**, and pinned **Settings** + Sun/Moon toggle.
  - **Compact Phones (`< 840.dp`):** Compact Blackboard-dark Top App Bar (Concept 5 emblem, title, **Quick Search**, **Whiteboard**, **Settings**, Sun/Moon toggle) paired with a 5-tab Material 3 Bottom Navigation Bar (**Today**, **Subjects**, **Schedule**, **Deadlines**, **Notes**).
  - Crisp, high-contrast Light & Dark workspace palettes (`ThemeMode` + 6 curated `ThemePreset`s).
  - Color-coded subject cards with left accent bars.
  - Stacked Blackboard Ultra slide-over detail panels (max 2 layers deep, full-width phone sheet with inset/IME handling on compact screens; `Esc`, system Back, or backdrop click to dismiss one layer at a time).
  - Global Quick Search (top bar button across all platforms + `Ctrl+K` on Desktop) across subjects, deadlines, notes, and saved filenames.
- **Offline-Only:** No accounts, no cloud backend, no external network calls.

---

## 2. Tech Stack & Module Architecture
- **Language & UI:** Kotlin (`2.3.20`) + Compose Multiplatform (`1.13.0`) + Compose Material 3 (`1.13.0`), targeting JVM 17 bytecode across Desktop and Android.
- **Android Build Config:** Android Gradle Plugin (`9.1.0`) with `com.android.kotlin.multiplatform.library` on `:shared` and `com.android.application` on `:androidApp` (`applicationId = "com.boardbuddy.app"`, `minSdk = 26`, `compileSdk = 37`, `targetSdk = 37`).
- **Database:** SQLDelight (`2.3.2`) with local SQLite (`sqlite-driver` on Desktop JVM; `android-driver` on Android).
- **Date/Time & Serialization:** `kotlinx-datetime` (`0.8.0`), `kotlinx-coroutines` (`1.11.0`), `kotlinx-serialization-json` (`1.13.0`).
- **Build System:** Gradle `9.3.1` with Version Catalog (`gradle/libs.versions.toml`).

### Module Layout
- **`shared/` (`commonMain`, `jvmMain`, & `androidMain`):**
  - `model/`: Domain entities (`Subject`, `ScheduleBlock`, `ScheduleOverride`, `Assignment`, `Note`, `Attachment`, `AppSetting`), color palette, `ReminderEngine`, `PlatformCapabilities`, and validators.
  - `db/`: SQLDelight `.sq` schema & queries (`BoardBuddyDatabase`).
  - `data/`: Repositories and cross-platform `.boardbuddy` ZIP backup/restore services (`BackupService.jvm.kt` & `BackupService.android.kt` + shared Archive/Zip-Slip validator).
  - `platform/`: `expect`/`actual` abstractions for local app paths, SQLite driver initialization, UUID/time utilities, SAF/Desktop file pickers, `FileProvider` viewing, and image decoding (`BitmapFactory` EXIF + downsampling on Android).
  - `ui/`: Blackboard Ultra theme, pure-vector Concept 5 emblem (`BoardBuddyLogoPainter`) & icons, responsive rail/bottom-bar navigation, 2-layer `SlideOverHost`, and shared Compose screens/panels.
- **`desktopApp/` (`jvmMain`):**
  - Windows desktop entry point (`Main.kt`), window management, System Tray integration, Windows notifications, startup toggle, drag-and-drop import, and native file open/reveal.
- **`androidApp/` (`main` & `test`):**
  - Android entry point (`BoardBuddyApplication`, `BoardBuddyAppContainer`, `singleTop` `MainActivity` with edge-to-edge + `adjustResize`), `SafFilePickerBridge`, `FileProvider` manifest setup, self-rescheduling `WorkManager` reminders (`ReminderWorker`, `ReminderScheduler`, `ReminderSystemReceiver`), notification channels + API 33+ `POST_NOTIFICATIONS` permission flow, adaptive vector launcher icons synced with Concept 5 SVG, and Compose Preview gallery.

### Local Storage & Portable Backup
- **App Data Root (`%LOCALAPPDATA%\BoardBuddy\` on Windows; app-private `filesDir` on Android):**
  - `data/boardbuddy.db` — local SQLite database.
  - `attachments/<uuid>.<ext>` — copied images, PDFs, and study documents (with original name, MIME type, size, and SHA-256 stored in SQLite; 50 MB guardrail including streaming SAF enforcement; orphan cleanup on unlink/delete).
  - `backups/` — exported `.boardbuddy` archives and automatic pre-restore safety snapshots.
- **Backup Format (`.boardbuddy` ZIP):**
  - Bundles a clean SQLite snapshot (`VACUUM INTO` on Desktop and Android 11+, WAL checkpoint + `journal_mode=DELETE` snapshot fallback on Android 8–10) + `manifest.json` (schema version, timestamp) + `attachments/` directory.
  - **Restore Mode:** Replace Restore — validates archive & Zip-Slip safety, saves an automatic pre-restore safety snapshot, swaps active data cleanly with rollback on failure, and maintains 100% Desktop ↔ Android cross-platform portability.

---

## 3. Verified Environment & v1 Guardrails

1. **Environment Check First:**
   - Verified local JDK: `C:\Program Files\Android\Android Studio\jbr\bin\java.exe` (OpenJDK `25.0.4.1`), paired with Gradle `9.3.1`, Kotlin `2.3.20`, Compose Multiplatform `1.13.0`, and SQLDelight `2.3.2` (compiling to `JVM_17` bytecode).
   - `gradlew.bat` includes an automatic fallback to `%ProgramFiles%\Android\Android Studio\jbr` when `JAVA_HOME` is not set globally.
   - Empty Desktop app compilation and `--smoke-test` launch are verified before implementing feature code.
2. **Simple Markdown Editor for v1:**
   - Standard text editor + lightweight formatting toolbar inserting raw Markdown syntax (`# `, `**...**`, `- `, `- [ ] `) + an **Edit / Preview** toggle.
   - Clicking checkboxes in Preview mode toggles `- [ ]` ↔ `- [x]` directly in the underlying Markdown string. No complex WYSIWYG rich-text engine.
3. **Safe Windows Tray & Startup Handling:**
   - Use Compose Desktop's built-in `Tray` API (`androidx.compose.ui.window.Tray`) and standard JVM/Windows mechanisms without fragile third-party JNI/native DLL dependencies.
   - The **"Launch on Windows startup"** toggle only writes user-level `HKCU\Software\Microsoft\Windows\CurrentVersion\Run` when running as a packaged app; it stays safely disabled with a clear notice when running in `./gradlew run` dev mode and fails gracefully on any OS error.
4. **Attachment Size Guardrail:**
   - Enforce a **50 MB** per-file size limit with a clear warning/error before copying files into `%LOCALAPPDATA%\BoardBuddy\attachments\`, keeping `.boardbuddy` ZIP backups fast and reliable.

---

## 4. Development Roadmap (Milestones 1–6)

Each milestone ends with runnable compilation, automated unit tests, and a desktop smoke-test verification so it can be cleanly committed on `beta`.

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

---

## 5. Phase 2 Development Roadmap — Android Port (Milestones A1–A6)

- **Milestone A1 — Gradle, AGP & KMP Target Setup:** Added `com.android.kotlin.multiplatform.library` to `:shared`, created `:androidApp` (`applicationId = "com.boardbuddy.app"`, `minSdk = 26`, `compileSdk = 37`, `targetSdk = 37`), configured `AndroidManifest.xml`, `FileProvider`, adaptive Concept 5 launcher icons, and verified Android Lint + debug APK assembly.
- **Milestone A2 — Android Platform `expect`/`actual` Layer (`shared/src/androidMain`):** Implemented `AppPaths`, `DatabaseDriverFactory` (`AndroidSqliteDriver` with `PRAGMA foreign_keys = ON`), SAF `OpenDocument`/`CreateDocument` `PlatformFiles` bridge (50 MB streaming cap, SHA-256, EXIF-aware image downsampling, dynamic `FileProvider` authority), and cross-platform `BackupService.android.kt` with host unit tests.
- **Milestone A3 — Adaptive Mobile Shell & Navigation:** Added responsive window classes (`< 840.dp` phone Top App Bar + 5-tab Bottom Bar vs. `>= 840.dp` Blackboard Ultra NavigationRail), full-width phone `SlideOverHost` with edge-to-edge + `imePadding()`, and layered Android predictive Back handling (`ImageLightboxDialog` → `QuickSearchDialog` → `SlideOverStack` → root tab).
- **Milestone A4 — Mobile Screen Ergonomics & Previews:** Adapted `ScheduleScreen` (Day default on `< 720.dp` + scrollable Week with sticky hours gutter), `WhiteboardScreen` (primary `down.id` palm-rejection pointer tracking, `40.dp+` toolbar targets, capability-gated shortcut hints), `NotesScreen`/`NoteEditorSlideOver` keyboard ergonomics, `SettingsScreen` via `PlatformCapabilities`, and Compose Previews across `320dp @ 2.0x`, `411dp` Light/Dark, and `900dp` tablet.
- **Milestone A5 — Offline Background Reminders & Deep-Linking:** Extended `ReminderEngine.findNextReminderTrigger(...)`, implemented notification channels, `ReminderNotifier` (API 33+ `POST_NOTIFICATIONS` + Settings Test Notification), self-rescheduling `WorkManager` `OneTimeWorkRequest`s (`ReminderWorker`/`ReminderScheduler`), `Boot/Time/Timezone` receiver, and one-shot cold/warm deep-linking on `singleTop` `MainActivity` with `ReminderEngineTest` and `ReminderScheduleMathTest` (`tr-TR` locale verified).
- **Milestone A6 — Live Emulator QA, Cross-Platform Round-Trip & CI:** Live `Medium_Phone_API_37.0` emulator QA (including Test Notification shade tap across warm & cold starts and rotation persistence), bidirectional Windows Desktop ↔ Android `.boardbuddy` ZIP backup round-trip verification, updated docs (`PLAN.md`, `AGENTS.md`), and `.github/workflows/build-android.yml`.

---

## 6. Explicitly Deferred (Post-Phase 2)
- Cloud accounts / sync / smart-merge conflict resolution
- Drag-to-move and edge drag-to-resize on the weekly schedule grid
- Embedded in-app PDF viewer
- Subject archiving and persistent saved whiteboard pages

---

## 7. Git Workflow
- Keep active development on the **`beta`** branch (no extra feature branches unless asked; no merge/push without explicit approval).
- Before committing, verify Desktop (`:shared:jvmTest --rerun-tasks`, `:desktopApp:compileKotlinJvm`, `:desktopApp:run --args="--smoke-test"`) and Android (`:shared:testAndroidHostTest --rerun-tasks`, `tr-TR` `:androidApp:testDebugUnitTest --rerun-tasks --no-configuration-cache`, `:androidApp:lintDebug`, `:androidApp:assembleDebug`).
