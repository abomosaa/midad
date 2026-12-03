# مداد · Midad

**من النقطة إلى اللوحة — From the dot to the masterpiece**

Native Android calligraphy practice in Kotlin/Jetpack Compose. Arabic first, English secondary; paper-and-ink light/dark themes. All included packs/tools are free. No accounts, analytics, billing, advertising or AI service. Writing, scoring, progress, artwork and backups are local.

This is an **evaluation build**. Original practice paths are unreviewed and are not a certified curriculum. Reem Kufi/Aref Ruqaa are licensed visual typeface examples, not stroke-order data. Exact files, OFL notices, sources and hashes: `LICENSES_CONTENT.md`.

## Included

- Onboarding, script/input choice, measured line/circle/zigzag calibration.
- Two experimental packs: 224 guides total (14 drills,56 isolated,144 contextual forms,2lam-alif,8words). Ruqah paths are simplified Ruqah-inspired practice.
- Trace/Recall/Free, animated ghost pen/order, pressure/history input, flat nib, undo/redo/clear, background scoring, patterned deviation overlay, correction animation and localized tips.
- Journey, family unlocks at70%, Free mastery on two different days, Leitner intervals1/2/4/8/16, due queue, practice-day streak and unrestricted Library exploration.
- Lawha Studio: finite page with pan/zoom, three layers, per-stroke nib/ink, papers, grid/circle/golden guides, snapping, mirror/2/4/8symmetry, autosave and gallery reopening/deletion.
- Android file picker/sharing: PNG3000px maximum edge, PDF, square/wallpaper page format.
- Room and DataStore, last20 attempts/guide, validated bounded JSON backup/transactional restore, optional daily reminder with contextual notification permission.
- Debug-only original guide authoring and JSON export.

## Build

JDK21, Python3, AndroidSDK37.0 and BuildTools36.0.0. Checked-in Gradle9.3.1 wrapper; AGP9.1.1, built-in Kotlin with documented2.4.0 override, ComposeBOM2026.08.00, KSP2.3.14, Room2.8.4. Exact pins are in `gradle/libs.versions.toml`. No kotlin-android plugin. Use Android Studio or:

```bash
./gradlew validateTemplates lint test assembleDebug
./gradlew assembleDebugAndroidTest
./gradlew connectedDebugAndroidTest
```

On Windows use `gradlew.bat`; template validation defaults to `python` on Windows and `python3` elsewhere. Override with `-PpythonExecutable=/path/to/python` when needed. Set the local SDK via Android Studio, `local.properties` or `ANDROID_HOME`. Template checks use jsonschema if installed and an audited offline subset otherwise; no pip install needed. Build tooling requires dependency downloads; the app operates offline.

APK: `app/build/outputs/apk/debug/app-debug.apk`. Android8/API26+; current placeholder ID `com.example.midad`. Production signing/name/package review and store publication remain separate release work.

## Architecture

```mermaid
flowchart TD
    UI["Compose screens and drawing"] --> VM["ViewModel state and events"]
    UI --> CORE["Pure Kotlin scoring and review"]
    VM --> REPO["Local repositories"]
    REPO --> DB["Room: progress, attempts, artwork"]
    REPO --> PREF["DataStore settings"]
    REPO --> PACKS["Versioned JSON practice packs"]
```

## How scoring works

The pure JVM core cleans and resamples paths, keeps fixed guide coordinates in Trace, and applies uniform scale/translation in Recall/Free. It compares shape, direction, order, proportions, angles and calibrated steadiness. Explicit letter contacts support word baseline/spacing. Missing/misplaced/extra dots cannot be diluted by many correct word strokes. The renderer/input uses logical units independent of screen pixels and RTL layout.

No model, recognition API or image upload is used. Scores measure guide match, never artistic beauty. Near-identical shapes may remain ambiguous; provisional tolerances and original guides need expert/real-user calibration. There is no identity-specific classifier pretending to solve ambiguity.

## Verification and limits

`TEST_REPORT.md` summarizes the archived evaluation checks. CI is prepared in `.github/workflows/android.yml`; no remote CI/store approval is claimed. Current verification results are in TEST_REPORT.md; historical results are not counted as current acceptance results.

External gates: calligrapher review, consented ten-person calibration, physical finger/stylus latency/a11y audits, production signing and Play testing/release. Optional MLKit/JetpackInk experiments, AGSL shaders, Macrobenchmark/BaselineProfile packages are not enabled. Studio uses a bounded page with pan/zoom, not an infinite world; calibration stores separate finger and stylus noise profiles. See `docs/USER_GUIDE_AR.md` for evaluation steps.

## Preview

![Arabic journey — earlier evaluation baseline on API26](docs/screenshots/home-ar-api26.png)

## Version 0.2 evaluation release

Added dailygoals5/10/20, favorite/search Library, retained attempt history and per-guide trends, guideopacity/grid controls and input-specific calibration. Loading the lessonpacks no longer blocks the welcome flow. Atomic preference writes prevent rapid independent changes from clobbering each other; timestamp-tied history ordering survives backups. Current executed checks and remaining external gates are documented in TEST_REPORT.md.

Gradle creates a local evaluation signing key on first build. Keep the key outside version control for updates signed on the same machine. The older0.1key is unavailable; follow the backup-before-uninstall steps in docs/USER_GUIDE_AR.md when replacing an olderinstalledAPK.
