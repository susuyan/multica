# Android App Instructions

Native Android client (`apps/android/`). Kotlin, Jetpack Compose, Material 3, OkHttp, Kotlinx Serialization. Product semantics and API contracts mirror `apps/mobile/` (iOS); UI follows Material/Android conventions rather than iOS form sheets.

## Boundaries

- **Do not** import `@multica/core` or share React Native code with `apps/mobile/`. Reuse server contracts by matching HTTP paths, headers (`Authorization`, `X-Workspace-ID`), JSON shapes, and WebSocket event types defined in `packages/core` / `server` — duplicate lenient parsing in `data/model/` and `MulticaApiClient` when schemas drift.
- Bearer auth + workspace slug header only (no cookie/CSRF). Session token in `EncryptedSharedPreferences`; workspace/theme in DataStore.

## Flavors & URLs

`dev` / `staging` / `prod` product flavors (see `apps/android/README.md`). Override with `local.properties` keys `MULTICA_API_URL_*` / `MULTICA_WEB_URL_*` for LAN backends when testing on a physical device.

## Verification

From `apps/android/` (JDK 17+, Android SDK):

```bash
./gradlew :app:testDevDebugUnitTest
./gradlew :app:assembleProdDebug
./gradlew :app:installProdDebug
```

CI: `.github/workflows/android-release.yml` on changes under `apps/android/**`.

## UX Direction

Prefer Android-native patterns: `ModalBottomSheet`, `DropdownMenu`, `PullToRefreshBox`, predictive back, `imePadding` for composers, swipe-to-reveal (tap to confirm destructive actions — match mobile semantics). Main tabs use `FloatingTabBar` (iOS-style detached capsule) in `ui/components/FloatingTabBar.kt`. Keep EN / zh-Hans / zh-TW strings in sync when adding user-visible copy.