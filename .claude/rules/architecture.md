# Architecture

## Modules

```
feature/* ──→ data/repository ──→ data/api ──→ core
    │                │
    │                └──→ data/db ──→ core
    │
    └──→ ui_common ──→ core
```

The graph is strictly directional and checked by `ModuleDependencyArchitectureSpec`.

- `:feature:home` integrates the other features and is the only feature module that may depend on another one.
- `:app` holds the Metro `AppGraph` and the navigation root, and may depend on anything.
- `:architecture-spec` and `:test_helper:*` are outside the production graph.
- Material 3, Navigation 3 and `androidx.browser` are each confined to one module (`:ui_common`, `:ui_common`, `:feature:auth`) so that an upgrade touches one place. Need something from them elsewhere? Extend the wrapper; see `DESIGN.md`.

## Packages

The package does not always equal the module name: `:feature:discover` is mostly `com.mataku.scrobscrob.discover`, but `DiscoverKey` sits in the older `com.mataku.scrobscrob.chart.ui.navigation`. Follow the existing package in the module.

## Source sets

- Library modules have no `src/main` or `src/test`; use `src/{commonMain,androidMain,jvmMain,jvmTest}/kotlin`. Only `:app` and `:benchmark` keep `src/main/java`.
- `:app` has `src/debug`, `src/release`, `src/benchmark` and `src/smoke` next to `src/main`. A class that differs per build type is declared once in each of the four and not in `main` (today `AppInfoProviderImpl`), so a search limited to `src/main` misses it and a change has to be made in all four.
- `androidMain` holds Android-only code and the Metro binding containers, because `:app` provides `Context`. There is no `res/`: drawables, strings and fonts live in `commonMain/composeResources` and are read through the generated `Res`.
- Prefer injecting a platform object (`SqlDriver`, `DataStore<Preferences>`, `AppBuildInfo`) or a small interface bound in `androidMain` / `:app` (`LastFmWebAuthLauncher`, `InAppUpdateManager`) over `expect` declarations; an interface needs no JVM actual when only Android will ever implement it.

## Build scripts

Gradle configuration goes in a convention plugin under `build-logic/convention/src/main/java/`, never in the root `build.gradle.kts`, which only declares plugins. A module's own script holds only what is specific to that module. For a new feature module, copy `feature/album/build.gradle.kts` and register it in `settings.gradle.kts`.

## Error handling

Repositories return a raw `Flow<T>` and let it fail; the ViewModel's `.catch { }` maps the error to a `UiEvent`. Do not add `try`/`catch` in ViewModels or composables. `SunsetResult` in `:core` is not the default pattern.
