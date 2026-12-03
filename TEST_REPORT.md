# Verification for Midad 0.2.0

The Android evaluation build from 18 November 2026 passed 75 JVM tests and 32 instrumentation tests on an API 26 emulator. Android Lint reported 0 errors and 13 warnings. The validator checked 224 guides and rejected 21 malformed samples.

The publication source preserves the tested app logic and guide geometry. It uses project-level author labels and generates a local evaluation signing key on first build. Review of the calligraphy guides and verification on physical devices are pending.

Run `./gradlew test lint assembleDebug` and `./gradlew connectedDebugAndroidTest` to reproduce these checks with an Android SDK and emulator.
