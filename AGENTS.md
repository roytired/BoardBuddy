---
description: BoardBuddy repository workflow, architecture guardrails, and verification rules.
---

# BoardBuddy Workspace Guidelines

## Git & Branch Workflow
- Keep all active development on the `beta` branch (do not create extra feature branches unless asked).
- Do not merge `beta` into `main` or push without explicit user approval.
- Before committing, verify with:
  - `.\gradlew.bat :shared:jvmTest --rerun-tasks`
  - `.\gradlew.bat :desktopApp:compileKotlinJvm`
  - `.\gradlew.bat :desktopApp:run --args="--smoke-test"` (must output `BOARDBUDDY_SMOKE_TEST_OK` and exit `0`)

## Architecture & Product Guardrails
- **Offline-only:** No cloud backend, accounts, or network dependencies. All user data stays in local SQLite (`boardbuddy.db`) and local `attachments/` storage, portable via `.boardbuddy` ZIP backups.
- **Cross-platform `:shared` core:** Keep domain models, engines, validators, SQLDelight repositories, and shared Compose UI in `:shared` (`commonMain`) so Phase 2 Android builds cleanly without rewriting core logic.
- **Database dialect:** SQLDelight targets `sqlite_3_18` (`INSERT OR REPLACE` / `INSERT OR IGNORE`; no `ON CONFLICT ... DO UPDATE`). Any schema change requires a numbered `.sqm` migration and a migration test in `:shared:jvmTest`.
- **v1 UX guardrails:**
  - Notes use a lightweight Markdown editor + formatting toolbar + Edit/Preview toggle with clickable preview checkboxes (no heavy WYSIWYG engine).
  - Enforce the 50 MB per-file attachment guardrail and orphan-only file cleanup.
  - Use Compose Desktop's built-in `Tray` API (no fragile third-party JNI/DLLs) and keep Windows startup registration safely disabled in `./gradlew run` dev mode.
  - Keep the official Concept 5 emblem pure-vector in `:shared` (`BoardBuddyLogoPainter`, synced with `assets/branding/boardbuddy-logo.svg` and Windows `.ico` packaging) rather than downscaling a raster `BitmapPainter` at runtime.
