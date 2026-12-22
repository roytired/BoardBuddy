---
description: BoardBuddy workflow, guardrails, key paths, and verification.
---

# BoardBuddy Guidelines

## Git & Verify
- Stay on `beta`; no extra branches, merge to `main`, or push without approval.
- Verify before commit (`--rerun-tasks` for pre-merge/CI only; `gradle.properties` sets `configuration-cache=false` and `kotlin.mpp.applyDefaultHierarchyTemplate=false`):
  - `.\gradlew.bat :shared:jvmTest :shared:testAndroidHostTest :desktopApp:compileKotlinJvm :androidApp:lintDebug :androidApp:assembleDebug :androidApp:assembleRelease --console=plain -q`
  - `$env:JAVA_TOOL_OPTIONS="-Duser.language=tr -Duser.country=TR"; .\gradlew.bat :androidApp:testDebugUnitTest --console=plain -q; Remove-Item Env:JAVA_TOOL_OPTIONS -ErrorAction SilentlyContinue`
  - `.\gradlew.bat :desktopApp:run --args="--smoke-test" --console=plain` (expect `BOARDBUDDY_SMOKE_TEST_OK`, exit `0`)

## Guardrails
- **Offline-only:** Local SQLite (`boardbuddy.db`) + `attachments/` + `.boardbuddy` ZIP backups; no cloud, accounts, or network.
- **Shared core:** Keep models, engines, validators, repositories (`BoardBuddyRepositories`), and shared Compose UI in `:shared` (`commonMain`), and shared JVM+Android pure-Java helpers (`PlatformUtil`, `JvmFileHelpers`, `BackupArchiveHelper`) in `jvmCommonMain`. Keep fast-changing/transient state (clock ticks, live whiteboard strokes, overlays) outside `@Immutable WorkspaceSnapshot`, and keep shared UI primitive APIs in `CommonUiComponents.kt` minimal (no forced boolean flags).
- **Backups:** Desktop ↔ Android `.boardbuddy` ZIPs must round-trip (`manifest.json`, schema version, SQLite snapshot, `attachments/`).
- **SQLDelight (`sqlite_3_18`):** Use `INSERT OR REPLACE`/`IGNORE` (no `ON CONFLICT ... DO UPDATE`). Schema changes need a numbered `.sqm` migration + test in `:shared:jvmTest`.
- **Notes & files:** Lightweight Markdown editor + toolbar + Edit/Preview clickable checkboxes (no WYSIWYG). 50 MB per-file cap (incl. unknown-size SAF streams) + orphan-only cleanup.
- **Platform gating:** Gate Tray, Windows startup, Explorer open/reveal, drag-and-drop, shortcut hints, and Android notification controls via `PlatformCapabilities`.
- **Desktop:** Built-in Compose `Tray` (no third-party JNI/DLLs); disable Windows startup registration in `./gradlew run` dev mode.
- **Android:** Dynamic `FileProvider` (`"${context.packageName}.fileprovider"`); self-rescheduling `WorkManager` `OneTimeWorkRequest`s + `Boot/Time/Timezone` receiver + API 33+ `POST_NOTIFICATIONS`; one-shot cold/warm deep links on `singleTop` `MainActivity`; preserve R8 full-mode keep rules in `androidApp/proguard-rules.pro` (`RoomDatabase.<init>()`, `InputMerger.<init>()`, `ReminderWorker.doWork`).
- **Logo:** Keep Concept 5 pure-vector (`BoardBuddyLogo.kt`, synced with `assets/branding/boardbuddy-logo.svg`, `.ico`, adaptive XMLs).

## Key Paths
- DB/tests: `shared/src/commonMain/sqldelight/com/boardbuddy/db/BoardBuddy.sq` · `shared/src/{jvmTest,androidHostTest}/` · `androidApp/src/test/` (no `commonTest`)
- Backup/platform: `shared/src/{commonMain,jvmMain,androidMain}/kotlin/com/boardbuddy/data/BackupService*.kt` · `shared/src/jvmCommonMain/kotlin/com/boardbuddy/{data/BackupArchiveHelper.kt,platform/JvmFileHelpers.kt,platform/PlatformUtil.jvmCommon.kt}`
- UI/theme: `shared/src/commonMain/kotlin/com/boardbuddy/ui/{BoardBuddyApp.kt,components/CommonUiComponents.kt,theme/BoardBuddyTheme.kt,theme/LocalPlatformCapabilities.kt,navigation/SlideOverHost.kt}` · `shared/src/commonMain/kotlin/com/boardbuddy/data/BoardBuddyRepositories.kt`
- Reminders: `shared/src/commonMain/kotlin/com/boardbuddy/model/ReminderEngine.kt` · `androidApp/src/main/kotlin/com/boardbuddy/android/reminders/`
- Entries: `desktopApp/src/jvmMain/kotlin/com/boardbuddy/desktop/Main.kt` · `androidApp/src/main/kotlin/com/boardbuddy/android/{MainActivity,BoardBuddyAppContainer,SafFilePickerBridge}.kt`
- Docs/deps: `gradle/libs.versions.toml` · `PLAN.md` · `docs/HISTORY.md` (past milestones only)
