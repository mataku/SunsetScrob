---
paths:
  - "build-logic/**"
  - "config/detekt/**"
  - "**/build.gradle.kts"
  - "gradle.properties"
---

# Build logic and code-quality tooling

The root `build.gradle.kts` holds only `plugins { ... apply false }` (checked by `BuildScriptArchitectureSpec`).

- detekt validates keys of its bundled rule sets but not keys under `Compose:` or `ktlint:`. After upgrading either plugin, check its release notes: a renamed or removed rule passes silently.
- In `detekt.yml`, list every rule of an active bundled rule set explicitly: `buildUponDefaultConfig` runs an unlisted rule at detekt's shipped default.
- detekt runs without type resolution, so a rule that needs it cannot be enabled.
