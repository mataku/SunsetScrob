# AGENTS.md

SunsetScrob: Last.fm client. Kotlin Multiplatform (android + jvm), Compose Multiplatform, Metro DI, Kotest.
Follow the existing code in the module you are editing.

Checks (all must pass; they encode the project's conventions):
- `./gradlew :architecture-spec:test` — Konsist architecture rules
- `./gradlew detekt` — detekt + compose-rules + ktlint
- `./gradlew jvmTest -PexcludeScreenshotTest=true` — unit tests (narrow with `:module:jvmTest`)
- `./gradlew verifyRoborazziJvm -PonlyScreenshotTest=true` — screenshot tests
