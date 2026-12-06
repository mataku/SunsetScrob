---
paths:
  - "**/*Spec.kt"
  - "**/*Test.kt"
---

# Testing

Test presence, naming, `@Tag("VRT")`, JUnit 5 for screenshots and where `MockEngine` may appear are checked by `:architecture-spec`. Copy a neighbouring spec (`ArtistViewModelSpec`, `ArtistRepositorySpec`, `ArtistTopAlbumsEndpointSpec`, `ArtistScreenTest`).

- Run every new or changed test before committing. A change that can affect rendering needs `verifyRoborazziJvm -PonlyScreenshotTest=true`; plain `jvmTest` does not compare goldens.
- Never record goldens on your own initiative; a person approves new or changed images.
- Prefer explicit `mockk<T>()` stubs; `relaxed = true` only when unused members genuinely do not matter (e.g. animation scopes), so new calls fail loudly.
- Screenshot tests default to `AppTheme.DARK` and `LIGHT`; add tablet or landscape variants only where the layout branches. Never re-enable ripples in a screenshot test.
- Render the data-only `FooContent` when the screen can be fed directly; render the real Screen with a ViewModel over mocked repositories (as `ArtistScreenTest` does) when the screen's behaviour depends on the ViewModel.
