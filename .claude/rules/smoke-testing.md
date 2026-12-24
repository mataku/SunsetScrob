---
paths:
  - "app/src/androidTest/**"
  - "app/src/smoke/**"
---

# Smoke Testing

Smoke-level instrumentation tests that drive the R8-minified `smoke` build of the app against a mocked Last.fm API.
The goal is "does the app still launch, log in, and render core screens" — anything finer-grained belongs in unit tests or Roborazzi screenshot tests (see [`testing.md`](testing.md)).

The tests live in `app/src/androidTest/`; the mocked graph and fixtures they run against live in the `smoke` build type's source set, `app/src/smoke/`.
Runs on CI via `.github/workflows/smoke_test.yml`: on pull requests that touch build configuration, dependencies, `:app`, any `androidMain` source set or the smoke harness itself (see the path filters of the `changes` job in the workflow), on every push to `develop`, and on demand via `workflow_dispatch`.
The push run is not path-filtered, on purpose: it refreshes the caches that PR runs restore, it covers the `commonMain` changes the PR path filter lets through, and it catches breakage that only appears once several branches are merged.
There is no scheduled run, so drift in the runner image or emulator that happens while `develop` is idle surfaces on the next push or PR rather than on its own.

## Commands

| Action | Command |
|--------|---------|
| Run locally on a connected emulator | `./gradlew :app:connectedSmokeAndroidTest` |
| Run locally on the phone GMD used by CI | `./gradlew :app:pixel6Api35SmokeAndroidTest` |
| Run only the tablet (`@LargeScreenSmoke`) tests on the tablet GMD | `./gradlew :app:pixelTabletApi35SmokeAndroidTest -PincludeLargeScreenSmoke=true` |
| Build the smoke APK and the test APK | `./gradlew :app:assembleSmoke :app:assembleSmokeAndroidTest` |

`pixel6Api35` and `pixelTabletApi35` are declared in `ApplicationConventionPlugin.kt` via `testOptions.managedDevices.allDevices` (Pixel 6 / Pixel Tablet, API 35, AOSP-ATD x86_64).
First local run downloads the system image and creates the AVD; subsequent runs reuse it.

GMD stores its AVDs under `~/.android/avd/gradle-managed/`, and the setup phase boots each one once to write a `default_boot` snapshot so later runs resume instead of cold booting.
CI restores that directory per device via `.github/actions/restore-avd-cache` and refreshes it via `.github/actions/save-avd-cache`.
The AVD cache and the smoke Gradle build cache are written only by the push run on `develop` and are read-only everywhere else, so the repository stays inside the 10 GB Actions cache budget.
The cache key is fixed (`gmd-avd-<os>-<device>-develop`); when a device definition in `ApplicationConventionPlugin.kt` changes, the stale AVD is restored but `cleanManagedDevices --unused-only` (run at the top of each `scripts/run_smoke_*.sh`) deletes it and GMD recreates it, so the cache is self-healing.

## `@LargeScreenSmoke` — tablet-only tests

Tests annotated `@com.mataku.scrobscrob.app.testing.LargeScreenSmoke` require a tablet-sized device and would otherwise fail / no-op on the phone GMD.
The annotation lives in the app's androidTest source set (`app/src/androidTest/.../LargeScreenSmoke.kt`) — NOT in `:test_helper:integration`.
Pulling that module onto the androidTest classpath would drag Robolectric / Roborazzi onto the real-emulator classpath and break Espresso's idle checks.
The `defaultConfig` in `ApplicationConventionPlugin.kt` toggles `testInstrumentationRunnerArguments` based on the Gradle property `includeLargeScreenSmoke`:

- **default** (no property): `notAnnotation = ...LargeScreenSmoke` — excludes large-screen tests, so the phone CI run keeps working.
- **`-PincludeLargeScreenSmoke=true`**: `annotation = ...LargeScreenSmoke` — includes only large-screen tests. Pair with the tablet GMD task.

Inside the test class, request landscape via UiAutomator before composition reads window dimensions:

```kotlin
@Before
fun setUp() {
  val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
  device.setOrientationLandscape()
}
```

Reference: `app/src/androidTest/java/.../LargeScreenSmokeTest.kt`.

### The `smoke` build type

`ApplicationConventionPlugin.kt` declares `smoke` with `initWith(release)` and sets `testBuildType = "smoke"`, so every instrumentation task (`*SmokeAndroidTest`) runs against a build that R8 shrinks and optimizes exactly as it does release.
A keep rule missing from `proguard-rules.pro` therefore fails the smoke suite instead of the shipped app.

- Signed with the debug keystore and suffixed `.dev`, so it matches the dev entry in `google-services.json`. It installs over a hand-installed debug build of the same id.
- Crashlytics mapping upload is disabled for it in `app/build.gradle.kts`.
- AGP leaves every library the app already ships out of the instrumentation APK and shrinks the instrumentation APK against the smoke build's mapping (`minifySmokeAndroidTestWithR8`, `-applymapping`). Whatever the tests call that the app itself never calls would be removed or merged away by R8, so `app/smoke-rules.pro`, applied only to the `smoke` build type, keeps it:
  - the `App.appGraph` → `SessionRepository.logout()` path used by `resetDataStores()`;
  - the libraries that compose-ui-test, androidx.test and the tests link against (`androidx.compose.runtime` / `ui`, `androidx.activity` / `collection` / `concurrent.futures` / `core` / `lifecycle` / `tracing`, Guava's `util.concurrent`, `kotlin`, `kotlinx.coroutines`), kept whole and unrenamed. Without them R8 full mode removes or merges more than a hundred classes the tests call, such as `kotlinx.coroutines.BuildersKt` and `androidx.compose.runtime.Composer`. They must not use `allowobfuscation`: `-applymapping` remaps the instrumentation APK's class references but not every member reference, and a renamed `ContinuationInterceptor$DefaultImpls.releaseInterceptedContinuation` crashed every test with `NoSuchMethodError`.
  - the generated `Res` accessors of `:feature:auth` and `:feature:account` and `org.jetbrains.compose.resources`, which `LocalizedLabels.kt` uses to resolve translated anchors;
  - Everything else, including our code, Material 3, foundation, Ktor, kotlinx.serialization, Metro, Navigation 3 and Coil, is shrunk and optimized as in release, which is where missing keep rules actually bite.
- `src/smoke/` also carries an `AppInfoProviderImpl`, because that class is provided per build type (`debug`, `release`, `benchmark`, `smoke`).

## Architecture

The smoke build replaces the production `App` with `SmokeApp` through `app/src/smoke/AndroidManifest.xml` (`tools:replace="android:name"`).
`SmokeApp` builds a `SmokeAppGraph` that excludes the production `HttpClientEngine`, auth launcher and image loader bindings and aggregates the fakes contributed to `SmokeScope`.

```
app/src/smoke/AndroidManifest.xml (android:name = SmokeApp)
  └─ SmokeApp.newAppGraph() ─► SmokeAppGraph (scope AppScope, additionalScopes SmokeScope)
                                 ├─ excludes HttpEngineModule, AuthModule, ImageLoaderModule
                                 ├─ MockApiModule (MockEngine)
                                 │     └─ FixtureDispatcher
                                 │           └─ the app's own assets/*.json
                                 ├─ FakeWebAuthModule (LastFmWebAuthLauncher → fixed token)
                                 └─ FakeImageLoaderModule (Coil FakeImageLoaderEngine, solid colour)
```

The fakes contribute to `SmokeScope` rather than `AppScope` because the production `AppGraph` is compiled into the smoke variant as well; contributing to `AppScope` would give it a duplicate `HttpClientEngine` binding.
`SmokeScope` is the one exception to the `@ContributesTo(AppScope::class)` rule in `repository.md`.

Production-side hooks that make this possible:

- **`AppGraphContract`** (in `app/.../di/AppGraph.kt`) — neutral supertype shared by `AppGraph` and `SmokeAppGraph`. `App.appGraph` is typed against this contract so the two graphs are interchangeable.
- **`App.newAppGraph()`** is `internal open` — `SmokeApp` overrides it.
- **`HttpEngineModule`** (in `data/api/.../di/`) is a separate `@ContributesTo(AppScope::class)` interface whose only job is to provide `HttpClientEngine`. Keeping it in its own binding container is what lets `SmokeAppGraph` exclude *only* the engine binding without touching the rest of `ApiModule`.
- **`AuthModule`** (in `feature/auth/.../di/`) — binds `LastFmWebAuthLauncher`. Excluding it lets `FakeWebAuthModule` return `smoke_token` synchronously instead of opening a Custom Tab, so no test touches Chrome, last.fm, or `sunsetscrob.mataku.com`.
- **`ImageLoaderModule`** (in `data/api/.../di/`) — a separate `@ContributesTo(AppScope::class)` interface whose only job is to provide the Coil `ImageLoader`, split out of `ApiModule` for the same surgical- exclusion reason as `HttpEngineModule`. Excluding it lets `FakeImageLoaderModule` bind Coil's `FakeImageLoaderEngine`, so artwork renders as a solid colour instead of being fetched from `lastfm.freetls.fastly.net`.

## Adding a fixture for a new endpoint

1. Find the Last.fm API method string the endpoint sends. e.g. `chart.getTopTracks` → `chart.gettoptracks` (lowercased URL parameter).
2. Drop a JSON file under one of these locations; both are asset directories of the `smoke` source set (`ApplicationConventionPlugin.kt`), so the fixture ships inside the smoke APK:
   - `app/src/test/assets/` — preferred when the same fixture is also useful for unit tests.
   - `app/src/smoke/assets/` — smoke-only fixtures.

   For realistic data, prefer copying from an existing `*RepositorySpec.kt` or `data/api/src/jvmTest/resources/`.
   Real captured payloads catch parsing drift that a hand-written stub won't.

3. Map the method to the file in `FixtureDispatcher.fixtureName()`:
   ```kotlin
   "chart.gettoptracks" -> "chart_top_tracks.json"
   ```
4. Comparisons use `lowercase()`, so the URL casing (`getTopTracks` vs `gettoptracks`) doesn't matter — match against the lowercased form.

If a request hits an unmapped method, the dispatcher returns `501 Not Implemented` with the method name in the body.
That surfaces in the test as a parse failure / empty UI, which is usually loud enough to find.

## Adding a new flow to `AppSmokeTest`

```kotlin
@Test
fun some_flow() {
  composeRule.waitUntilExactlyOneExists(hasText("anchor"), TIMEOUT_MS)
  // interactions
}
```

Conventions used by the existing flow:

- `@Before resetState()` calls `resetDataStores()` so previous runs don't leak a logged-in session into the next test. It calls the running graph's `SessionRepository.logout()` rather than deleting files, because DataStore caches in-process across test classes.
- Anchor on **hardcoded English** strings (`"Home"`, `"Album"`) where the UI has them. A string that comes from translated Compose Resources (`"Sign in with Last.fm"`, `"Privacy policy"`) must not be written as a literal: it wedges the test on a device whose locale is not English. Resolve it through `LocalizedLabels.kt` (`signInLabel()`, `privacyPolicyLabel()`), which calls Compose Resources' `getString` on the module's generated `Res`. Reading from another module needs its `generated.resources` package kept in `app/smoke-rules.pro`.
- Assert on text that comes from the fixture (`"PassCode"`, `"My Love Mine All Mine"`, `"smoke_user"`, `"About PassCode"`), not on a screen title such as `"Discover"`. A title renders even when every API call returned 501, so it proves nothing about parsing or the data flow; a fixture value only appears once the response was decoded and mapped.
- `AppSmokeTest` calls `composeRule.activityRule.scenario.recreate()` on a detail screen and re-asserts the same anchor. This covers Activity recreation (configuration change), where `SunsetNavBackStack` must restore the `@Serializable` key and the ViewModel survives via the retained store. It does not cover process death; that would need separate tooling and is out of scope.
- `AppSmokeTest` finishes with Account → Logout → confirm, and waits for the sign-in button. `resetDataStores()` logs out behind the UI, so this is the only place the dialog, `AccountViewModel.logout` and the authentication gate run end to end.
- Before that, `AppSmokeTest` opens Account → Privacy policy. It is the only step that constructs a real `android.webkit.WebView`; the JVM screenshot tests render `SunsetWebView` as an empty `Box`. The page is remote, so the test asserts only that the screen is reached (back icon, title) and never waits for the page to load.
- `AppSmokeTest` scrolls the Scrobble list to its loading footer twice, covering paging. `recent_tracks.json` is returned for every page and declares `totalPages` 3; when editing it, keep `TRACKS_PER_PAGE` in step with its row count.
- Never pace a flow with `Thread.sleep`. `performClick` and the `waitUntil*` helpers already synchronise with Compose's idle state, so a fixed delay only adds run time; wait on a fixture anchor instead.
- `TIMEOUT_MS` is `2_000L` in `AppSmokeTest` and `5_000L` in the tablet / web-auth tests. The phone value is deliberately tight (see PR #1112); raise it only with a measured reason.

## Running on CI

`.github/workflows/smoke_test.yml`:
- Triggers: every `pull_request`, an unfiltered `push` to `develop`, and `workflow_dispatch` — for the manual run, pick the target branch via "Use workflow from" in the GitHub Actions UI.
- The workflow has no trigger-level `paths` filter. The `changes` job (`dorny/paths-filter`) decides whether a pull request touches dependency / build-logic / `:app` / `androidMain` / harness paths; if not, the `phone` and `tablet` jobs are skipped. Pushes to `develop` and manual runs always run the suite.
- `Smoke test result` is the job to mark as a required status check, not `Phone` / `Tablet`. It runs on every pull request with `if: always()`, passes when the suite succeeded or was correctly skipped, and fails otherwise. A trigger-level `paths` filter must not come back: a required check that never starts blocks the merge forever, while this job always reports.
- Discord notification fires only for non-PR runs; a PR failure is already visible on the PR.
- Two parallel jobs, `phone` and `tablet`, whose check names are just `Phone` and `Tablet` because the workflow name already says `Smoke test`. They share their steps through a YAML anchor and differ only in their job-level `env`; being separate jobs, a tablet failure doesn't cancel the phone run and vice versa. They are not one `strategy.matrix` job on purpose: a matrix job skipped by `if` is never expanded, so its check would show up under the literal name `matrix.name`:
  - `pixel6Api35` (variant `phone`) — runs the default `:app:pixel6Api35SmokeAndroidTest` task. The `notAnnotation` runner arg auto-skips `@LargeScreenSmoke` tests.
  - `pixelTabletApi35` (variant `tablet`) — runs `:app:pixelTabletApi35SmokeAndroidTest -PincludeLargeScreenSmoke=true`, so only `@LargeScreenSmoke` tests run.
- Gradle/UTP owns the emulator lifecycle (boot, install, run, tear down) instead of `reactivecircus/android-emulator-runner`. The previous runner was prone to "device offline" failures mid-test under combined `adb screenrecord` + UTP load.
- The AVD cache is handled by the `restore-avd-cache` / `save-avd-cache` composite actions described above, keyed per variant (`phone` / `tablet`). Gradle caches go through `restore-gradle-cache` / `save-gradle-cache` with `cache-key: smoke`.
- Failures upload `**/build/reports/androidTests/**`, `**/build/outputs/androidTest-results/**`, and `**/build/intermediates/managed_device_android_test_additional_output/**` as artifacts named `smoke-test-reports-{phone|tablet}` (7-day retention).
- On a failure the additional output holds `<TestClass>-<method>-failed.png` from `TestScreenshotRule` and `<nanoTime>_ui.txt`, the View and Compose semantics hierarchy that Compose UI test writes because `ApplicationConventionPlugin` passes `androidx.compose.ui.test.failure.isUiHierarchyCaptureEnabled`. Compose's own screenshot capture stays off, since it would duplicate the first file.

## Gotchas worth remembering

- **Swap the application class in `src/smoke/AndroidManifest.xml`, never in an androidTest manifest.** An androidTest `tools:replace` makes the test APK instantiate the application from its own classloader, which can't see `App` in the app APK (`ClassNotFoundException: ...App`). The smoke manifest is merged into the app APK itself, so `SmokeApp` loads from the same classloader as `App`.
- **A test that calls into the app or a new library may need a keep rule.** If an instrumentation run fails with `NoClassDefFoundError` / `NoSuchMethodError` / `NoSuchFieldError`, R8 removed something only the tests use; keep it in `app/smoke-rules.pro`, not in `proguard-rules.pro`, so release is unaffected.
- **Don't share `HttpClientEngine` provider with `ApiModule`'s other bindings.** If `provideHttpClientEngine` lived inside `ApiModule`, excluding it would also kill `provideOkhttpClient` / `provideLastFmService` / `provideImageLoader`. The split into `HttpEngineModule` is what keeps the exclusion surgical.
- **Compose's `createAndroidComposeRule` (v1)** is deprecated in favour of v2 but still works. The v2 API uses `StandardTestDispatcher` which changes coroutine ordering — migrate intentionally, not casually.

## What's intentionally not covered

- Production API drift. The mock returns whatever JSON we last captured; if Last.fm changes a schema, this suite happily passes. Catching that needs a separate, opt-in job that hits the real API.
- Login error paths, edge cases, deep-linked navigation. Those live in unit / screenshot tests where they're cheaper.
- The real browser round-trip (Partial Custom Tab, Digital Asset Links verification, Chrome fallback). `WebAuthCallbackTest` covers the App Link path by delivering the callback `Intent` directly via `Instrumentation.callActivityOnNewIntent` — not `startActivity`, due to an `ActivityScenario` teardown issue with `setIntent`; install-time `autoVerify` is OS behaviour and is not asserted.
- `feature:account` Play Store / file-system dependencies. They aren't mocked — the screen happens to render fine without `appUpdateInfo`, but if a future account flow blocks on Play Core, plan to provide a fake `AppUpdateManager` in `MockApiModule`.
