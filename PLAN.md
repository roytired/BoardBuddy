# BoardBuddy — Architecture & Roadmap

Offline-first student companion app for **Windows Desktop** and **Android** sharing a Kotlin Multiplatform `:shared` core (schedules, deadlines, Markdown notes, local attachments, whiteboard, and offline reminders).

> Rules, verification commands, and key file paths live in [AGENTS.md](AGENTS.md). Completed Phase 1 (Milestones 1–6) and Phase 2 (Milestones A1–A6) history is archived in [docs/HISTORY.md](docs/HISTORY.md).

## Stack & Targets
- Kotlin `2.3.20`, Compose Multiplatform & Material 3 `1.13.0`, SQLDelight `2.3.2`, `kotlinx-datetime` `0.8.0`, `kotlinx-coroutines` `1.11.0`, `kotlinx-serialization-json` `1.13.0`, Gradle `9.3.1` (`gradle/libs.versions.toml`).
- JVM 17 bytecode across Desktop and Android; AGP `9.1.0` (`com.android.kotlin.multiplatform.library` on `:shared`, `com.android.application` on `:androidApp`, `applicationId = "com.boardbuddy.app"`, `minSdk = 26`, `compileSdk = 37`, `targetSdk = 37`).
- Local JDK fallback in `gradlew.bat`: `%ProgramFiles%\Android\Android Studio\jbr`.

## Module Layout
- **`shared/` (`commonMain`, `jvmMain`, `androidMain`):**
  - `model/`: Domain entities, color palette, `ReminderEngine`, `PlatformCapabilities`, validators, `WhiteboardReducer`.
  - `db/`: SQLDelight `.sq` schema & queries (`BoardBuddyDatabase`, `sqlite_3_18`).
  - `data/`: Repositories and `.boardbuddy` ZIP backup/restore (`BackupService.jvm.kt`, `BackupService.android.kt`, `BackupArchiveHelper.kt`).
  - `platform/`: `expect`/`actual` paths, SQLite driver factories, UUID/time, file pickers, `FileProvider` viewing, image decoding (EXIF + downsampling on Android).
  - `ui/`: Adaptive shell (`< 840.dp` Top App Bar + 5-tab Bottom Bar; `>= 840.dp` `#1F2124` NavigationRail), 2-layer `SlideOverHost`, Light/Dark theme + 6 presets, pure-vector Concept 5 emblem & icons, shared screens/panels.
- **`desktopApp/` (`jvmMain`):** Windows entry point, built-in `Tray`, notifications, packaged-only startup toggle, drag-and-drop import, native open/reveal.
- **`androidApp/` (`main`, `test`):** `BoardBuddyApplication`, `BoardBuddyAppContainer`, `singleTop` `MainActivity` (edge-to-edge + `adjustResize`), `SafFilePickerBridge`, `FileProvider`, `WorkManager` reminders (`ReminderWorker`, `ReminderScheduler`, `ReminderSystemReceiver`), API 33+ notification permission flow, adaptive vector icons, Compose Previews.

## Local Storage & `.boardbuddy` Backup
- **Data root:** `%APPDATA%\BoardBuddy\` (Windows, with automatic one-time migration from legacy `%LOCALAPPDATA%\BoardBuddy\`) · app-private `filesDir` (Android).
  - `data/boardbuddy.db` — SQLite DB.
  - `attachments/<uuid>.<ext>` — copied files (metadata + SHA-256 in SQLite; 50 MB limit; orphan cleanup).
  - `backups/` — exported `.boardbuddy` ZIPs and automatic pre-restore safety snapshots.
- **Backup format:** Clean SQLite snapshot (`VACUUM INTO` on Desktop & Android 11+; WAL checkpoint + `journal_mode=DELETE` fallback on Android 8–10) + `manifest.json` (schema version, timestamp) + `attachments/`. Replace Restore validates archive/Zip-Slip, takes a safety snapshot, and swaps atomically with rollback.

## Explicitly Deferred (Post-Phase 2)
- Cloud accounts / sync / conflict resolution
- Drag-to-move and edge drag-to-resize on the weekly schedule grid
- Embedded in-app PDF viewer
- Subject archiving and persistent saved whiteboard pages
