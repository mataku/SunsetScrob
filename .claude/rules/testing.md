---
paths:
  - "**/*Spec.kt"
  - "**/*Test.kt"
---

# Testing

`TestPresenceArchitectureSpec` requires a spec for every ViewModel and Endpoint and a screenshot test for every Screen.

## Run what you changed

Run a new or modified test before committing it, including instrumentation tests: building the test APK does not show that the test passes.
Skip that only when the user agrees, or when the environment cannot run it (no emulator), and then say so in the report.

| Changed | Command |
|---------|---------|
| Unit spec | `./gradlew <module>:jvmTest -PexcludeScreenshotTest=true` |
| Anything that can alter rendering | `./gradlew verifyRoborazziJvm -PonlyScreenshotTest=true` (plain `jvmTest` does not compare goldens) |
| Smoke tests | see `smoke-testing.md` |

## Unit tests

Kotest `DescribeSpec` + MockK + Turbine, under `src/jvmTest/kotlin` (`:app` uses `src/test/java`).

- ViewModel specs register `extension(CoroutinesListener())` from `:test_helper:unit` to replace the main dispatcher. Repository specs using Turbine do not need it.
- Stub explicitly. `mockk(relaxed = true)` hides a call the test should have known about; use it only for collaborators the test ignores.
- Repository spec conventions are in `repository.md`.

## Screenshot tests (VRT)

JUnit 5 classes rendered through Compose Desktop, not Robolectric. Follow the `create-vrt` skill to add one.

- `@Tag("VRT")` on the class is what `-PonlyScreenshotTest` / `-PexcludeScreenshotTest` filter on.
- Render through `captureScreenshot` from `:test_helper:integration`. It disables ripples so that a click before capturing never leaves a half-faded highlight; do not turn them back on.
- Render the Screen with a real ViewModel on mocked repositories; `*Content` composables are private.
- Goldens go to `<module>/screenshot/<snake_case>.png`, with `_light`, `_landscape` or `_tablet` suffixes.
