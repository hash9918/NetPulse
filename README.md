# NetPulse

An offline-first Android internet speed meter and data usage tracker built with Jetpack Compose and Material 3.

---

## Features

- **Real-time Status Bar Speed Icon** — Renders a crisp two-line speed readout (e.g. `1.0 / KB/s`, `2.4 / MB/s`, or `Mbps`) directly in the status bar and persistent notification shade.
- **Live Dashboard (Home)** — Animated download/upload readout, a 60-second rolling line chart drawn with Compose `Canvas`, and today's Mobile / Wi-Fi / Total usage breakdown.
- **Monthly Usage Table (Usage)** — Month switcher with Year/Month picker, stacked daily Mobile & Wi-Fi `Canvas` bar chart, and a `LazyColumn` spreadsheet table (sticky header, zebra rows, today highlight, zero rows for empty days, and monthly totals footer).
- **CSV Export** — Exports the selected month (`Date`, `Mobile`, `Wi-Fi`, `Total` in raw bytes and formatted units) to `cacheDir` and shares via `FileProvider`.
- **15-Minute Usage Reconciliation** — `UsageSyncWorker` (WorkManager) reconciles today's Room totals against Android's `NetworkStatsManager` (only raising stored totals, never lowering them).
- **Battery-Conscious Monitoring** — Event-driven `NetworkCallback` transport detection, screen-aware polling (`1s`/`2s` while screen is on, `15s` usage-only checkpoints when screen is off), and notification deduplication when idle.
- **Customizable & Private** — Bytes/Bits speed units, Binary (`1024`) / Decimal (`1000`) data units, status bar metric (`Download` / `Upload` / `Total`), lock screen visibility, System/Light/Dark theme, Android 12+ Dynamic Color, and AMOLED true-black mode. **100% offline — no `INTERNET` permission, no ads, no analytics.**

---

## Tech Stack

- **Language:** Kotlin (`2.0.21`)
- **UI:** Jetpack Compose (BOM `2024.10.01`), Material 3, Compose Navigation
- **Architecture:** MVVM + Coroutines / `StateFlow` / `Flow`
- **DI:** Hilt + KSP
- **Persistence:** Room (daily usage history) + Jetpack DataStore Preferences (onboarding & settings)
- **Background Work:** Foreground Service (`specialUse`) + WorkManager + `BootReceiver`
- **SDK:** `minSdk 26` (Android 8.0) · `compileSdk / targetSdk 35` (Android 15)

---

## Project Structure

```text
app/src/main/java/com/netpulse/app/
├── data/        # Room entity, DAO, AppDatabase, UsageRepository, NetworkUsageReader, DataStore repos
├── di/          # Hilt DatabaseModule & SettingsModule
├── domain/      # SpeedSample, SpeedCalculator, CounterDeltaTracker, PermissionState, CheckPermissionsUseCase
├── service/     # SpeedMonitorService, SpeedNotificationBuilder, StatusBarIconRenderer, SpeedRepository, UsageSyncWorker, BootReceiver
├── ui/
│   ├── components/  # AppCard, SectionTitle, StatTile
│   ├── home/        # HomeScreen, HomeViewModel, HomeUiState
│   ├── onboarding/  # 3-step permission onboarding
│   ├── settings/    # Grouped settings screen & ViewModel
│   ├── theme/       # Material 3 dynamic/fallback schemes, AMOLED true black, typography
│   └── usage/       # Monthly Canvas chart, sticky table, CSV export trigger
└── util/        # ByteFormatter, DateUtils, CsvExporter, UsageStatsPermissionChecker
```

---

## Permissions

| Permission | Why it is requested |
|---|---|
| `POST_NOTIFICATIONS` | Show the live speed notification and status bar icon (Android 13+). |
| `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_SPECIAL_USE` | Keep real-time speed monitoring running while active. |
| `PACKAGE_USAGE_STATS` | Optional; lets `NetworkUsageReader` & `UsageSyncWorker` cross-check daily totals with Android's `NetworkStatsManager`. |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Optional; helps prevent Android/OEM battery managers from killing the monitoring service. |
| `ACCESS_NETWORK_STATE` & `ACCESS_WIFI_STATE` | Detect whether active traffic is on Wi-Fi or Mobile. |
| `RECEIVE_BOOT_COMPLETED` | Restart monitoring after device reboot if it was previously enabled. |

> `android.permission.INTERNET` is intentionally omitted — NetPulse never connects to the network.

---

## Build & Test

### Prerequisites
- Android Studio (with Android SDK Platform **35**)
- JDK 17+

### Commands (Windows PowerShell)

```powershell
# Run JVM unit tests
.\gradlew.bat :app:testDebugUnitTest

# Build debug APK -> app\build\outputs\apk\debug\app-debug.apk
.\gradlew.bat :app:assembleDebug

# Install onto a connected device via ADB
.\gradlew.bat :app:installDebug
```

For a minified signed Release APK (`app\build\outputs\apk\release\app-release.apk`), use **Build → Generate Signed Bundle / APK…** in Android Studio.

---

## Known Limitations

- **OEM status-bar & background policies:** Skins such as MIUI/HyperOS or ColorOS may hide third-party ongoing notification icons or block `BOOT_COMPLETED` service starts unless Auto-start and unrestricted battery are enabled manually.
- **Android 8–9 (`API 26–28`) mobile `NetworkStatsManager` queries:** Without `READ_PHONE_STATE`, `NetworkUsageReader` passes `subscriberId = null`; on some API 26–28 devices this may return `0` for mobile totals, in which case `TrafficStats` delta tracking remains the active source.
- **15-second transport attribution:** `SpeedMonitorService` attributes each 15-second `TrafficStats` delta to the active network at checkpoint time; granting Usage Access allows `UsageSyncWorker` to reconcile discrepancies periodically.
- **Export format:** Supports `.csv` export only (opens in Excel, Google Sheets, and LibreOffice Calc).
