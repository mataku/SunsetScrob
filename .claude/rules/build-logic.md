---
paths:
  - "build-logic/**"
  - "config/detekt/**"
  - "**/build.gradle.kts"
  - "gradle.properties"
---

# Build Logic and Code Quality Tooling

## Convention plugins

Per-module-type plugins are `build-logic/convention/src/main/java/*ConventionPlugin.kt`. A tool that applies to every module gets an `ext/<Tool>Configuration.kt` applied from one of them; `DetektConfiguration.kt` is the worked example.
`BuildScriptArchitectureSpec` rejects only `subprojects { }` and `allprojects { }` in the root script. Other configuration there (`tasks.withType { }`, `dependencies { }`) is equally unwanted but not detected.

Material 3 is declared per module, not by `sunsetscrob.compose`, so that feature modules cannot reach it.

## detekt

- detekt runs without type resolution, so a rule that needs it cannot be turned on.
- `buildUponDefaultConfig` is on: a rule missing from `detekt.yml` runs with detekt's default. Keep every rule of an active rule set listed with an explicit `active` flag.
- Config validation does not check rule keys under plugin rule sets (`Compose:`, `ktlint:`). A renamed or removed rule passes silently, so read the release notes when upgrading either plugin.

## Android Lint

Android Lint covers `:app` only, because KMP modules have no lint task, and it does not block CI (`lint.yml`). Konsist and detekt are the gates for library modules. Kotlin warnings are errors in every module.

## `:architecture-spec`

Konsist reads every module's sources at runtime, so `architecture-spec/build.gradle.kts` declares them as inputs of the `test` task. Keep that declaration: without it Gradle reports `UP-TO-DATE` and the specs never run.
