<p align="left">
  <img src="assets/branding/boardbuddy-logo.png" width="64" alt="BoardBuddy logo" />
</p>

# BoardBuddy

An offline-first student companion for **Windows** and **Android**. Keep your schedule, deadlines, notes, files, and reminders locally on your device—no accounts, no cloud, no internet required.

## Features

- **Today Dashboard** — At-a-glance view of today's classes, upcoming deadlines, and overdue items.
- **Subjects & Schedule** — Color-coded subjects, weekly timetables, one-off sessions, per-date overrides, and overlap warnings.
- **Deadlines** — Track assignments by status, priority, and subject.
- **Notes & Attachments** — Markdown notes with clickable checklists, local file attachments, and an in-app image viewer.
- **Offline Reminders** — Local notifications via Windows system tray and Android background reminders.
- **Portable Backups** — Export and restore `.boardbuddy` backups seamlessly between Windows and Android.
- **Themes, Search & Whiteboard** — Light/dark mode with 6 color presets, quick search (`Ctrl+K`), and a built-in sketchpad.

## Download

Download the latest release from [GitHub Releases](https://github.com/roytired/BoardBuddy/releases):

- **Windows:** `.msi` installer or portable `.zip` *(unsigned — select **More info → Run anyway** if SmartScreen prompts)*.
- **Android (8.0+):** Signed `.apk`.

## Build from Source

Built with Kotlin Multiplatform, Compose Multiplatform, and SQLDelight. Requires **JDK 17+** (plus the **Android SDK** for Android builds).

```powershell
# Run on Windows
.\gradlew.bat :desktopApp:run

# Build Android release APK
.\gradlew.bat :androidApp:assembleRelease

# Run tests
.\gradlew.bat :shared:jvmTest :shared:testAndroidHostTest :desktopApp:jvmTest :androidApp:testDebugUnitTest
```

See [PLAN.md](PLAN.md) and [docs/HISTORY.md](docs/HISTORY.md) for architecture and project history.

## AI Transparency

BoardBuddy was **100% vibecoded** with AI assistance (**Google Antigravity**), guided, tested, and directed by Roy.

## License

MIT — see [LICENSE](LICENSE).
