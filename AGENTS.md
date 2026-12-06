# AGENTS.md

SunsetScrob is a Last.fm client: Kotlin Multiplatform (android + jvm; `:app` is the only Android-only module), Compose Multiplatform, MVVM + Repository, Metro DI, Kotest.
Follow the existing code in the module you are editing. Conventions that can be checked mechanically are checked; read a failing check's message rather than looking for prose.

## Setup and checks

Builds need `API_KEY` and `SHARED_SECRET` in `local.properties`; they reach code through the generated `LastFmApiCredentials`, never hard-coded.

- `./gradlew :architecture-spec:test` — Konsist: module graph, packages, ViewModel / Repository / DI / navigation / entity / test shape, design-system boundaries
- `./gradlew detekt` — detekt + compose-rules + ktlint (`--auto-correct` fixes formatting)
- `./gradlew jvmTest -PexcludeScreenshotTest=true` — unit tests (narrow with `:module:jvmTest`)
- `./gradlew verifyRoborazziJvm -PonlyScreenshotTest=true` — screenshot tests; plain `jvmTest` does not compare goldens

## Where the rest lives

| When | Read |
|---|---|
| Building or changing UI, theming, `:ui_common` components, navigation wrappers, tablet layout, login | `DESIGN.md` (read it explicitly; it is not loaded automatically) |
| Auth gate behaviour | `docs/auth-gate.md` |
| ViewModels, repositories / DI, tests, build logic, smoke tests | `.claude/rules/*.md`, loaded automatically when you open matching files |

## Judgment calls no check catches

- Errors: repositories return `Flow` and never recover; the ViewModel maps failures with `.catch { }` into its state. No `try`/`catch` scattered through ViewModels or composables.
- Screens: a stateful `FooScreen` collects `uiState` with `collectAsStateWithLifecycle()` and owns navigation callbacks; a private `FooContent` takes data only and is what previews and screenshot tests render. One-shot events are handled in the Screen with `LaunchedEffect(uiState.events)` and removed with `viewModel.popEvent(event)`.
- Prefer injecting a platform object or a small interface bound in `androidMain` / `:app` over `expect`/`actual`; use `expect`/`actual` only where the platform API itself differs.
- `:app` classes that differ per build type (today `AppInfoProviderImpl`) are declared once in each of `src/{debug,release,benchmark,smoke}` and not in `main`; change all four.
- Gradle configuration goes in a convention plugin under `build-logic/` (per module type, or `ext/<Tool>Configuration.kt` for cross-cutting tools); a module's `build.gradle.kts` holds only what is specific to it. `feature/home/build.gradle.kts` is the template for a new feature module.

## Adding a convention

Add a check only when a violation would pass the build and tests yet drift from the convention. Declarations (packages, imports, annotations, types) go in a Konsist spec under `:architecture-spec`; expressions inside function bodies go in detekt (`config/detekt/detekt.yml`). Do not duplicate what the compiler, the Metro graph or an existing check already reports, and do not write the rule as prose instead.
