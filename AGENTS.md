# AGENTS.md

SunsetScrob is a Last.fm client for Android: a modular Kotlin app using Compose Multiplatform, MVVM + Repository and Metro DI.
Every library module is KMP (android + jvm); `:app` is the only Android-only module. The jvm target exists for tests and screenshots, not for a desktop app.

This file and `.claude/rules/` hold only what code and checks cannot tell you.
Mechanical rules live in `:architecture-spec` (Konsist) and `config/detekt/detekt.yml`, and their failure messages say how to fix the violation.

## Read before you change

Claude Code loads the path-scoped rules by itself when a matching file is read. When planning such work, or when using another agent, open them explicitly.

| Before changing                                             | Read                                  |
|-------------------------------------------------------------|---------------------------------------|
| Module boundaries, source sets, a new module                | `.claude/rules/architecture.md` (always loaded) |
| Composables, previews, navigation                           | `.claude/rules/coding-conventions.md` |
| Theme, colors, a `Sunset*` wrapper, tablet layout, web auth | `DESIGN.md` (never loaded by itself)  |
| ViewModels                                                  | `.claude/rules/viewmodel.md`          |
| Repositories, Metro bindings                                | `.claude/rules/repository.md`         |
| Build scripts, convention plugins, detekt, Android Lint     | `.claude/rules/build-logic.md`        |
| Unit and screenshot tests                                   | `.claude/rules/testing.md`            |
| Smoke tests, `app/src/smoke`                                | `.claude/rules/smoke-testing.md`      |
| Login / logout transition                                   | `docs/auth-gate.md`                   |

## Commands

Builds need `local.properties` with `API_KEY` and `SHARED_SECRET` (Last.fm API credentials).

- `./gradlew :architecture-spec:test` — architecture rules
- `./gradlew detekt` — static analysis and formatting on every module (`--auto-correct` applies the formatting fixes)
- `./gradlew jvmTest -PexcludeScreenshotTest=true` — unit tests
- `./gradlew verifyRoborazziJvm -PonlyScreenshotTest=true` — screenshot tests (`recordRoborazziJvm` updates the goldens)
- `./gradlew installDebug` — install the debug build

## Security

Never write credentials into a source file: this repository is public. Details are in `.claude/rules/security.md` (always loaded).

## Adding a convention

1. If a tool can decide it, write a check and put the fix in its failure message: Konsist for declarations (packages, imports, annotations, supertypes), detekt for expressions inside function bodies. Do not repeat the rule in `.claude/rules/`; one sentence is enough where the reason matters.
2. Skip the check when the compiler, the Metro graph or an existing test already fails on the violation. A check earns its place when the build passes and the app seems to work while the code has drifted.
3. If no tool can decide it, write it in the path-scoped rule file for the code it concerns.
