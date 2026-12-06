---
paths:
  - "app/src/androidTest/**"
  - "app/src/smoke/**"
---

# Smoke Testing

Instrumentation tests in `app/src/androidTest/` drive the R8-minified `smoke` build against a mocked Last.fm API (`SmokeApp` → `SmokeAppGraph`, fakes in `app/src/smoke/`).
They answer "does the app still launch, log in and render core screens"; anything finer belongs in unit or screenshot tests.

## Commands

| Action | Command |
|---|---|
| Phone GMD (what CI runs) | `./gradlew :app:pixel6Api35SmokeAndroidTest` |
| Tablet GMD, `@LargeScreenSmoke` only | `./gradlew :app:pixelTabletApi35SmokeAndroidTest -PincludeLargeScreenSmoke=true` |
| Connected emulator | `./gradlew :app:connectedSmokeAndroidTest` |

Run a new or changed smoke test on the GMD before committing; `assembleSmokeAndroidTest` only proves it compiles.

## Rules

- Fakes contribute to `SmokeScope`, not `AppScope`: the production `AppGraph` is compiled into the smoke variant too, and an `AppScope` fake would be a duplicate binding.
- Swap the application class only in `src/smoke/AndroidManifest.xml`. An androidTest `tools:replace` instantiates the application from the test APK's classloader, which cannot see `App`.
- Anything only the tests call is removed by R8. When a run fails with `NoClassDefFoundError` / `NoSuchMethodError`, add the keep rule to `app/smoke-rules.pro` (never `proguard-rules.pro`, so release is unaffected) and never with `allowobfuscation`: `-applymapping` does not remap every member reference.
- A binding the smoke graph must replace lives in its own binding container (`HttpEngineModule`, `ImageLoaderModule`, `AuthModule`) so the exclusion stays surgical.
- `@LargeScreenSmoke` lives in the androidTest source set, not `:test_helper:integration`, which would pull Roborazzi onto the device classpath. Request landscape in `@Before` before composition reads the window size.

## Writing a flow

- Assert on text that comes from a fixture, never on a screen title: a title renders even when every call returned 501, so it proves nothing about decoding or mapping.
- Anchor on hard-coded English only where the UI has it. A translated Compose Resources string goes through `LocalizedLabels.kt`; a literal wedges the test on a non-English device.
- Keep `TIMEOUT_MS` tight (`2_000L` on phone); raise it only with a measured reason.
- `resetDataStores()` logs out through the running graph's `SessionRepository` because DataStore caches across test classes; deleting files does not reset it.
- New endpoint fixture: put real captured JSON in `app/src/test/assets/` (shared with unit tests) or `app/src/smoke/assets/`, and map the lowercased method in `FixtureDispatcher.fixtureName()`. An unmapped method returns `501` with the method name.

## Not covered on purpose

Production API schema drift, login error paths, the real browser round-trip (`WebAuthCallbackTest` delivers the App Link intent directly) and process death.
