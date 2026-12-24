---
paths:
  - "app/src/androidTest/**"
  - "app/src/smoke/**"
  - "app/smoke-rules.pro"
---

# Smoke Testing

The tests in `app/src/androidTest/` drive the R8-minified `smoke` build type (release plus the mocks in `app/src/smoke/`) and answer one question: does the app still launch, log in and render its core screens. Anything finer belongs in unit or screenshot tests.
CI behaviour and its reasons are commented in `.github/workflows/smoke_test.yml`.

## Commands

| Action | Command |
|--------|---------|
| Connected emulator | `./gradlew :app:connectedSmokeAndroidTest` |
| Phone managed device (CI) | `./gradlew :app:pixel6Api35SmokeAndroidTest` |
| Tablet managed device, `@LargeScreenSmoke` only | `./gradlew :app:pixelTabletApi35SmokeAndroidTest -PincludeLargeScreenSmoke=true` |
| Build only | `./gradlew :app:assembleSmoke :app:assembleSmokeAndroidTest` |

Without the property, `@LargeScreenSmoke` tests are excluded, so the phone run stays green. Those tests set landscape in `@Before` through `UiDevice`.
Keep that annotation in the app's androidTest source set. Taking it from `:test_helper:integration` puts Roborazzi on the emulator classpath and breaks Espresso's idle checks.

## How the mocks are wired

`app/src/smoke/AndroidManifest.xml` replaces `App` with `SmokeApp`, whose `SmokeAppGraph` excludes three production containers and aggregates the fakes contributed to `SmokeScope`:

| Excluded | Replaced by |
|----------|-------------|
| `HttpEngineModule` | `MockApiModule` (`MockEngine` + `FixtureDispatcher`) |
| `AuthModule` | `FakeWebAuthModule`, returns a fixed token without a browser |
| `ImageLoaderModule` | `FakeImageLoaderModule`, solid colours |

- Fakes contribute to `SmokeScope`, not `AppScope`: the production `AppGraph` is compiled into this variant too and would get duplicate bindings.
- Each excluded container holds a single binding on purpose. Merging one back into `ApiModule` would make the exclusion remove unrelated bindings.
- Swap the application class only in the `src/smoke` manifest. Doing it in an androidTest manifest instantiates the app from the test APK's classloader and fails with `ClassNotFoundException`.

## R8

- `NoClassDefFoundError`, `NoSuchMethodError` or `NoSuchFieldError` in a run means R8 removed something only the tests use. Keep it in `app/smoke-rules.pro`, not `proguard-rules.pro`, so that release is unaffected.
- Keep rules for libraries the tests link against must not use `allowobfuscation`; the reason is commented in that file.

## Adding a fixture

1. Put the JSON in `app/src/test/assets/` when unit tests can share it, otherwise in `app/src/smoke/assets/`. Prefer a captured payload (`data/api/src/jvmTest/resources/`) over a hand-written stub; it catches parsing drift.
2. Map the lowercased API method to the file in `FixtureDispatcher.fixtureName()`. An unmapped method returns 501 with the method name in the body.

`recent_tracks.json` is returned for every page; when editing it, keep `TRACKS_PER_PAGE` in step with its row count.

## Writing a flow

- Assert on text that comes from a fixture (`"PassCode"`), not on a screen title: a title renders even when every API call returned 501.
- Resolve translated strings through `LocalizedLabels.kt`; a literal hangs the test on a non-English device. Text hardcoded in English in the UI (`"Home"`) can be a literal.
- `resetDataStores()` runs in `@Before`. It logs out through the running graph instead of deleting files, because DataStore caches in-process across test classes.
- `TIMEOUT_MS` is deliberately tight on the phone (PR #1112). Raise it only with a measured reason.
- `createAndroidComposeRule` stays on v1: v2 changes coroutine ordering, so migrate it as a change of its own.

## Out of scope

Drift of the real Last.fm API, login error paths, process death and the real browser round-trip. `WebAuthCallbackTest` delivers the App Link through `Instrumentation.callActivityOnNewIntent`, because `startActivity` breaks `ActivityScenario` teardown.
