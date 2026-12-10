# Yoshin patient app (Android)

Kotlin, Jetpack Compose + Material 3, Navigation, Hilt, Room, WorkManager, Retrofit +
Kotlinx Serialization, DataStore. Min SDK 26, target SDK 37 (compiled against API 37.1).
Rules for working here: [CLAUDE.md](CLAUDE.md).

## Setup

1. Android SDK with `platforms;android-37.1` and `build-tools;37.0.0`, and JDK 21.
2. `mobile/local.properties` (gitignored):
   ```properties
   sdk.dir=D\:\\Android\\Sdk
   # Emulator: 10.0.2.2 is the host machine. A real phone: use the laptop's LAN IP.
   API_BASE_URL=http\://10.0.2.2\:8080/
   # Optional, defaults to 999 (Bangladesh)
   EMERGENCY_NUMBER=999
   ```
3. Start the backend with the `local` profile (see "Local development" in the root CLAUDE.md). Sample patient logins
   are listed at the top of `backend/src/main/resources/db/seed/R__seed_sample_data.sql`.
   The app accepts local numbers (`017…`) and converts them to `+880…`.

## Commands

```
./gradlew testDebugUnitTest      # all tests (JVM; Room, sync and Compose UI via Robolectric)
./gradlew lintDebug              # Android lint
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug           # onto a running emulator or USB phone
```

Robolectric's downloads go under the Gradle user home (`robolectric-m2/`) and its temp files
under `app/build/tmp/unit-tests/`, so nothing large lands in the user profile.

## How it works

- **Offline first.** Screens read only from Room. A check-in is saved to Room with a
  device-made UUID and `syncStatus = PENDING`, then `SyncWorker` is queued.
- **Sync.** `SyncWorker` → `SyncRepository`: push pending check-ins (oldest first, batches of
  500), mark each accepted one `SYNCED` and each rejected one `REJECTED` with the server's
  reason, then pull `/sync/pull?since=<last serverTime>` and apply it (server wins; soft
  deletes remove rows). The work needs a network connection, so a sync requested offline runs
  when connectivity returns; failures retry with exponential backoff (30 s start, 10 attempts).
  An hourly periodic sync picks up clinician changes.
- **Auth.** Patient login (phone + PIN). Tokens live in DataStore. A 401 triggers one refresh
  (single-use refresh tokens are rotated); if that fails the session ends but unsent check-ins
  stay and go out after the same patient signs in again. A different patient signing in, or
  signing out, wipes local data.
- **Home** shows today's check-in status (patient's timezone), unsent / offline / rejected
  counts, last sync time and a "Send now" button.
- **Emergency.** See FR-7 in `docs/requirements.md`.

## Not built yet

Medication yes/no per dose (FR-2), exercise screens, in-app language picker (the app follows
the phone language; Android 13+ also has a per-app language setting), voice prompts, and
the Stitch visual design (prompt 9). Bangla strings are drafts and need a native speaker's
review; Japanese strings are placeholder drafts. Tokens are stored unencrypted in app-private
storage; encrypt them with a Keystore key before a pilot.
