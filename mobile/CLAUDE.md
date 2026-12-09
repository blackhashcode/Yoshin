# mobile/ — Patient Android app

## Stack
- Kotlin, Jetpack Compose, Material 3, Navigation Compose
- MVVM + unidirectional data flow (ViewModel + StateFlow), Hilt for DI
- Room (offline-first local DB), WorkManager (background sync, reminders)
- Retrofit + OkHttp + Kotlinx Serialization; DataStore for settings and tokens
- Min SDK 26 (Android 8.0), target latest stable SDK
- Testing: JUnit 5 / JUnit 4 where required, MockK, Turbine (Flow), MockWebServer,
  Room in-memory tests, Compose UI tests

## Architecture
```
app/src/main/java/com/yoshin/app/
├── data/       # Room entities/DAOs, Retrofit API, repositories, sync
├── domain/     # models, use cases
├── ui/         # screens per feature: checkin/, exercise/, home/, emergency/, settings/
├── sync/       # SyncWorker, conflict handling
└── di/
```

## Offline-first rules
- The UI reads only from Room. The network writes into Room. Never call the API from a screen.
- Records created offline get a UUID on the device and `syncStatus = PENDING`.
- `SyncWorker` pushes pending records to `POST /api/v1/sync/push`, then pulls changes from
  `GET /api/v1/sync/pull?since=<timestamp>`. Retry with exponential backoff; run when
  connectivity returns. Show synced / not-synced state on screen.
- Conflict rule for the prototype: server wins for clinician-owned data (plan, medications);
  check-ins are append-only and never conflict.

## UX rules (low technical literacy)
- One question per screen; large touch targets (min 56dp); big readable text; icons + words.
- Every user-facing string in `strings.xml` for `values/` (English), `values-bn/` (Bangla),
  `values-ja/` (Japanese). No hard-coded text.
- Voice prompt button on each check-in question (pre-recorded audio in `res/raw/`).
- Emergency answers (e.g. chest pain = yes) immediately open the emergency screen with
  one-tap call. This must work offline.

## Local backend
- Emulator: `http://10.0.2.2:8080`. Real phone: laptop LAN IP via `local.properties`
  (`API_BASE_URL`), exposed through `BuildConfig`.
- Cleartext allowed only in the debug `network_security_config`.

## Testing
- ViewModel and repository unit tests for every feature; sync logic tests with MockWebServer.
- Compose UI test for the full check-in flow and the emergency screen.
- `./gradlew test` (and `connectedAndroidTest` when a device is available) before a PR.
