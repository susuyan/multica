# Multica Mobile (Android)

Native Android client for Multica built with **Kotlin**, **Jetpack Compose**, **Material 3**, **OkHttp**, and **Kotlinx Serialization**, mirroring the feature set, API contract, WebSocket protocol, theme tokens, and localization of `apps/mobile/` (iOS).

## Tech Stack

- **UI**: Jetpack Compose + Material 3 + Navigation Compose + Coil
- **Networking**: OkHttp 4 (HTTP + WebSocket) + Kotlinx Serialization (lenient, drift-safe JSON parsing)
- **State & Async**: Kotlin Coroutines + `StateFlow` / `SharedFlow`
- **Storage**: AndroidX Security `EncryptedSharedPreferences` (Bearer token) + DataStore Preferences (workspace, theme mode)
- **Localization**: English (`values`), Simplified Chinese (`values-zh-rCN`), Traditional Chinese (`values-zh-rTW`)

## Product Flavors

Matching `apps/mobile/` (`APP_ENV`), three flavors can coexist on the same device:

| Flavor | Application ID | Default `API_URL` | Default `WEB_URL` |
|---|---|---|---|
| `dev` | `ai.multica.android.dev` | `http://10.0.2.2:8080` | `http://10.0.2.2:3000` |
| `staging` | `ai.multica.android.staging` | `https://multica-api.copilothub.ai` | `https://multica-app.copilothub.ai` |
| `prod` | `ai.multica.android` | `https://api.multica.ai` | `https://multica.ai` |

Override endpoints locally without touching tracked files by adding keys to `apps/android/local.properties` (gitignored) or environment variables:

```properties
MULTICA_API_URL_DEV=http://192.168.1.42:8080
MULTICA_WEB_URL_DEV=http://192.168.1.42:3000
```

## Build & Test

Prerequisites: JDK 17+ and Android SDK (API 35).

```bash
cd apps/android

# Run unit tests (serialization drift defense + MockWebServer API tests)
./gradlew :app:testDevDebugUnitTest

# Build Debug APKs
./gradlew :app:assembleDevDebug
./gradlew :app:assembleStagingDebug
./gradlew :app:assembleProdDebug

# Install on a connected device or emulator
./gradlew :app:installProdDebug
```
