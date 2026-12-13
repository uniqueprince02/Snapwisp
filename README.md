# Snapwisp

**Snapwisp** keeps your Android gallery clean automatically. Right after you capture a screenshot, a translucent **Liquid Glass** overlay asks how long to keep it — pick a timer (such as `45 min`, `10 min`, or `3 days`), tap **Keep**, or **Share & Delete after 1 hour**. When the timer expires, Snapwisp removes the screenshot automatically, tracking how many screenshots and megabytes you have reclaimed.

100% offline. **Zero network permissions. Zero analytics. Zero cloud uploads.**

---

## Features

- **Real-time Screenshot Detection**: User-toggled foreground service (`ScreenshotMonitorService`) using `MediaStore.Images` `ContentObserver` (with a ~320 ms write-completion settle window and duplicate suppression) plus `Activity.ScreenCaptureCallback` on Android 14+.
- **Liquid Glass Overlay Popup**: Anchored bottom `WindowManager` Compose card with frosted gradients, specular rim borders, thumbnail preview, customizable timer chips, **Keep** button, animated **Paper Shredder** bars on timer selection, **Share & Keep**, **Share & Delete after 1 hour**, optional **4-second delay** (so the system scroll-capture toolbar isn't blocked), and configurable **8-second auto-dismiss**.
- **Durable Scheduled Deletion**: Combines `WorkManager` + `AlarmManager.setExactAndAllowWhileIdle`, plus `BOOT_COMPLETED` and `MY_PACKAGE_REPLACED` rescheduling. Uses silent `MANAGE_MEDIA` deletion on Android 11+ when granted, falling back cleanly to `MediaStore.createDeleteRequest()` or `RecoverableSecurityException` (Android 10).
- **Home Dashboard**: Service toggle, editable default duration & two customizable extra chips, queued screenshot count & detail list, cumulative stats (`X screenshots deleted, freeing up Y MB`), and a 5-point **Permission Health Checker**.
- **Screenshots Gallery**: Collapsible date-grouped grid (`Today`, `Yesterday`, dated headers), live countdown badges, long-press multi-select bar (Set Timer, Cancel Timer, Share, Delete Now), and full-screen swipeable viewer.
- **Offline Search + On-Device OCR**: Filter by date (`All`, `Today`, `Last 7 Days`, or custom calendar date) and search text inside screenshots using **ML Kit Text Recognition** entirely on-device.
- **Multilingual & Adaptive**: English, Hindi (`हिन्दी`), and Kannada (`ಕನ್ನಡ`), dark-first Liquid Glass theme + light frosted theme, edge-to-edge layout, haptic feedback, and a 3-screen onboarding + guided permission walkthrough.

---

## Project Structure

```
Snapwisp/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle/libs.versions.toml
└── app/
    ├── build.gradle.kts
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── java/com/example/
        │   │   ├── SnapwispApp.kt
        │   │   ├── MainActivity.kt
        │   │   ├── di/AppModule.kt
        │   │   ├── data/
        │   │   │   ├── local/ (Room entities, DAO, Database, DataStore PreferencesRepository)
        │   │   │   └── media/ (MediaStoreScreenshotScanner, OcrTextExtractor)
        │   │   ├── domain/scheduler/ (DeletionScheduler, DeleteScreenshotWorker, AlarmReceiver, BootAndUpdateReceiver, DeleteConfirmActivity, DurationFormatter)
        │   │   ├── service/ (ScreenshotMonitorService, ScreenshotDetector, OverlayPopupManager)
        │   │   ├── util/ (PermissionHealthChecker, LocaleHelper)
        │   │   └── ui/
        │   │       ├── theme/ (Color, Type, Theme, LiquidGlass)
        │   │       ├── components/ (DurationPickerDialog, PaperShredderAnimation, PermissionHealthDialog)
        │   │       ├── navigation/ (SnapwispNavHost)
        │   │       ├── viewmodel/ (MainViewModel)
        │   │       └── screens/ (onboarding, home, screenshots, search, scheduled, settings)
        │   └── res/
        │       ├── drawable/ (ic_launcher_*, ic_wisp_logo, ic_shredder, ic_timer_glass, img_onboarding_*)
        │       ├── font/ (outfit.ttf, plus_jakarta_sans.ttf, jetbrains_mono.ttf)
        │       ├── values/, values-hi/, values-kn/ (strings.xml)
        │       └── xml/ (locales_config.xml, backup_rules.xml, data_extraction_rules.xml)
        └── test/java/com/example/
            ├── ScreenshotDetectorTest.kt
            ├── SchedulerLogicTest.kt
            └── ExampleRobolectricTest.kt
```

---

## Setup & Build Steps

1. **Open in Android Studio** (Ladybug / Meerkat / Otter or newer with JDK 17+).
2. Sync Gradle (`File > Sync Project with Gradle Files`). No API keys or `.env` secrets are required because Snapwisp is 100% offline.
3. Build and run on a device or emulator running **Android 8.0 (API 26) – Android 15 (API 35)**:
   ```bash
   ./gradlew assembleDebug
   ./gradlew :app:testDebugUnitTest
   ```

---

## How to Test Screenshot Detection & Popup

1. Launch **Snapwisp** and complete the 3-screen onboarding.
2. In the guided permission flow (or via **Home > Permission Health**), grant:
   - **Media & Screenshots** (`READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE`)
   - **Display Over Other Apps** (`SYSTEM_ALERT_WINDOW`)
   - **Notifications** (`POST_NOTIFICATIONS` on Android 13+)
   - **Exact Alarms** (`SCHEDULE_EXACT_ALARM`) and **Silent Deletion** (`MANAGE_MEDIA`, optional)
3. Ensure **Snapwisp Service** is toggled **ON** on the Home screen.
4. Leave Snapwisp (go to the home screen or any app) and take a screenshot using your device's hardware shortcut (`Power + Volume Down`) or the Android Emulator camera/screenshot button.
5. Within ~320 ms (or +4 seconds if *Delay popup 4 seconds* is enabled), the **Liquid Glass** popup slides up from the bottom:
   - Tap a timer chip (e.g., `10 min` or `45 min`) to watch the paper-shredder animation and queue automatic deletion.
   - Check the **Screenshots** tab to see the live countdown badge, or **Home > Scheduled Screenshots** to inspect or cancel the timer.

---

## Google Play Store Readiness Checklist

When submitting Snapwisp to Google Play Console (**Policy > App Content**), include the following declarations:

- **Foreground Service (`FOREGROUND_SERVICE_SPECIAL_USE`)**:
  - *Justification*: Snapwisp is an ephemeral screenshot utility toggled explicitly by the user. A low-priority persistent notification keeps `MediaStore.Images` observation alive so the user immediately receives their timer prompt after capturing a screenshot in any app.
- **Display Over Other Apps (`SYSTEM_ALERT_WINDOW`)**:
  - *Justification*: Core product functionality requires displaying a compact bottom overlay immediately after screenshot capture so the user can assign an auto-delete timer or keep the image without switching away from their current app.
- **Photo/Media Access (`READ_MEDIA_IMAGES` & optional `MANAGE_MEDIA`)**:
  - *Justification*: Snapwisp is a gallery cleanup manager whose primary purpose is indexing, searching (via on-device OCR), and deleting expired screenshots stored in `MediaStore`. Photo Picker cannot observe newly captured screenshots or delete expired files on schedule.
- **Exact Alarms (`SCHEDULE_EXACT_ALARM`)**:
  - *Justification*: Users configure explicit screenshot expiry timers (down to minutes) and expect timely automated cleanup via `AlarmManager.setExactAndAllowWhileIdle` + `WorkManager`.
- **Offline Data Safety**:
  - Declare **No data collected** and **No data shared with third parties**. `INTERNET` permission is intentionally omitted from `AndroidManifest.xml`.

---

## Push to GitHub

```bash
git init
git add .
git commit -m "Initial commit: Snapwisp Android app"
git branch -M main
git remote add origin https://github.com/<your-username>/snapwisp.git
git push -u origin main
```
