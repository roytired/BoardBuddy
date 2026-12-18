---
description: BoardBuddy repository workflow, architecture guardrails, and verification rules.
---

# BoardBuddy Workspace Guidelines

## Git & Branch Workflow
- Keep all active development on the `beta` branch (do not create extra feature branches unless asked).
- Do not merge `beta` into `main` or push without explicit user approval.
- Before committing, verify with:
  - `.\gradlew.bat :shared:jvmTest --rerun-tasks`
  - `.\gradlew.bat :shared:testAndroidHostTest --rerun-tasks`
  - `.\gradlew.bat :desktopApp:compileKotlinJvm`
  - `.\gradlew.bat :desktopApp:run --args="--smoke-test"` (must output `BOARDBUDDY_SMOKE_TEST_OK` and exit `0`)
  - `$env:JAVA_TOOL_OPTIONS="-Duser.language=tr -Duser.country=TR"; .\gradlew.bat :androidApp:testDebugUnitTest --rerun-tasks --no-configuration-cache`
  - `.\gradlew.bat :androidApp:lintDebug`
  - `.\gradlew.bat :androidApp:assembleDebug`

## Architecture & Product Guardrails
- **Offline-only:** No cloud backend, accounts, or network dependencies. All user data stays in local SQLite (`boardbuddy.db`) and local `attachments/` storage, portable via `.boardbuddy` ZIP backups.
- **Cross-platform `:shared` core:** Keep domain models, engines, validators, SQLDelight repositories, and shared Compose UI in `:shared` (`commonMain`) so Windows Desktop and Android share core logic without duplication.
- **Cross-platform `.boardbuddy` compatibility:** `.boardbuddy` ZIP backups exported on Windows Desktop must restore cleanly on Android, and vice versa (`manifest.json`, schema version, clean SQLite snapshot, and `attachments/`).
- **Database dialect:** SQLDelight targets `sqlite_3_18` (`INSERT OR REPLACE` / `INSERT OR IGNORE`; no `ON CONFLICT ... DO UPDATE`). Any schema change requires a numbered `.sqm` migration and a migration test in `:shared:jvmTest`.
- **v1 & Phase 2 UX / Platform Guardrails:**
  - Notes use a lightweight Markdown editor + formatting toolbar + Edit/Preview toggle with clickable preview checkboxes (no heavy WYSIWYG engine).
  - Enforce the 50 MB per-file attachment guardrail (including unknown-size SAF streams on Android) and orphan-only file cleanup.
  - Gate platform-specific features (System Tray, Windows startup toggle, Open/Reveal in File Explorer, file drag-and-drop, keyboard shortcut hints, Android notification controls) cleanly through `PlatformCapabilities`.
  - Use Compose Desktop's built-in `Tray` API (no fragile third-party JNI/DLLs) and keep Windows startup registration safely disabled in `./gradlew run` dev mode.
  - On Android, build `FileProvider` authority dynamically from `context.packageName` (`"${context.packageName}.fileprovider"`), run offline background reminders via self-rescheduling `WorkManager` `OneTimeWorkRequest`s + `Boot/Time/Timezone` receiver with API 33+ `POST_NOTIFICATIONS` checks, and handle cold/warm notification deep links once on a `singleTop` `MainActivity`.
  - Keep the official Concept 5 emblem pure-vector in `:shared` (`BoardBuddyLogoPainter`, synced with `assets/branding/boardbuddy-logo.svg`, Windows `.ico` packaging, and Android adaptive launcher icon XMLs) rather than downscaling a raster `BitmapPainter` at runtime.
