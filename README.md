## SunsetScrob

Last.fm client on Android (mainly for my portfolio)

- - -


![](./screenshot/features.jpg)

See more: [screenshots](./screenshot/README.md)

## Features

- Show latest scrobbles
- Show top albums
- Show track content details
- Show album content details
- Filter top albums by time range
- Show top artists
- Filter top artists by time range
- Discover charts (top artists / tracks / tags)
- Sign in with Last.fm web auth (the app never sees the password)
- Two-pane list-detail layout on tablets
- Update NowPlaying and Scrobbling (for Apple Music, Spotify, and YouTube Music only)
- Switch themes
- Autofill
- Themed icon

## How to try

Prepare local.properties and run `./gradlew installDebug`

```
API_KEY=YOUR LAST.FM API KEY
SHARED_SECRET=YOUR LAST.FM SHARED SECRET
```

- - -

or try via Google Play

## Libraries and tools

- Compose Multiplatform (android + jvm targets)
- Kotlin Coroutines
- Ktor client
- Coil
- Gradle version catalog
- Gradle convention plugin
- fastlane
- Kotest

## Quality

Conventions are encoded as executable specs and enforced at the CI boundary, so any change is verified the same way before it lands.

| Category     | Tool / Module                      | Trigger         |
|--------------|------------------------------------|-----------------|
| Unit         | Kotest + MockK                     | push / PR       |
| Architecture | Konsist (`:architecture-spec`)     | push / PR       |
| Lint         | Android Lint                       | push / PR       |
| Static analysis | detekt (bundled rules + compose-rules + ktlint formatting, all modules); Kotlin warnings are errors | push / PR |
| VRT          | Roborazzi screenshot tests         | push / PR       |
| Smoke        | Compose instrumentation tests      | PR (build / deps / androidMain paths) / push to `develop` |
| Compose perf | Compose compiler metrics           | weekly          |
| Startup perf | Macrobenchmark                     | weekly          |

### Architecture spec

`:architecture-spec` is a Konsist sensor module.
Conventions that can be checked mechanically are written as `*ArchitectureSpec.kt` tests rather than prose, so violations of module-graph and layering rules fail the build.
Every library module is Kotlin Multiplatform and therefore has no Android Lint task, which makes Konsist the primary mechanical gate for them.
Examples:

- `:feature:*` must not depend on `:data:api` / `:data:db` directly
- Feature-to-feature dependencies are forbidden, except `:feature:home` which acts as the navigation hub
- Repositories must return `Flow`
- Material 3 and `androidx.navigation3.*` may only be imported inside `:ui_common`
- ViewModels outside `:app` stay public, UiState lists are `ImmutableList`, entities are `@Immutable`

### Android Lint

Lint runs with AGP defaults plus targeted disables in `AndroidLintConfiguration` (`build-logic/convention/.../ext/`).
It fails the build only when `CI=true` — locally, issues surface via reports and IDE highlights.
There are no project-specific custom detectors any more; project-specific conventions are enforced instead by Konsist (declaration-level, all modules) and detekt (expression-level, all modules):

- `@Preview` composables must be `private` — Konsist
- `UiState` must be `@Immutable` and exposed as `StateFlow` — Konsist
- Use the project's `Sunset*` wrappers instead of Material3 primitives directly — Konsist blocks importing Material 3 outside `:ui_common`

Since every library module is KMP, Android Lint runs over `:app` only; the equivalent guarantees for library modules come from Konsist and detekt.
It runs in the Lint workflow after detekt (skipped when detekt fails); failures do not fail the job, and a summary is auto-posted as a PR comment.

### UI quality

UI changes are guarded at three layers — pixel-level regression on every render, mock-API end-to-end smoke on the real APK, and a single source of truth for components / navigation in `:ui_common` so call sites don't drift.

#### Visual regression (Roborazzi)

Roborazzi renders every screen to PNG and diffs against goldens checked into each module's `screenshot/`.
Rendering happens on the JVM through Compose Desktop, so no emulator or Robolectric is involved.
The verify task runs on push / PR, so unintended layout shifts fail before review.
Phone and tablet variants both have goldens.
Regenerate intentional changes with the `record` task.

#### Smoke tests against a mocked API

Smoke instrumentation tests in `app/src/androidTest/` drive the real APK against a Ktor `MockEngine` that serves canned JSON fixtures.
CI runs them on Gradle Managed Devices for both phone and tablet form factors on every push to `develop` and on pull requests that touch build configuration, dependencies, `:app` or an `androidMain` source set, so adaptive layout breakage surfaces outside Roborazzi's static renders.
Schema drift against the real Last.fm API is intentionally out of scope.
Setup and fixture conventions live in [`.claude/rules/smoke-testing.md`](.claude/rules/smoke-testing.md).

#### Shared UI primitives in `:ui_common`

Material 3 components and Navigation 3 APIs are fronted by `Sunset*` wrappers in `:ui_common`.
Imports of Material 3 and Navigation 3 outside `:ui_common` are blocked by Konsist specs, so theme tweaks, Material / Nav upgrades, and transition tuning land in one place.
The full component, navigation, and theming spec is in [`DESIGN.md`](DESIGN.md).

<details>
<summary> module graph </summary>

![](./screenshot/module_graph.png)

</details>
