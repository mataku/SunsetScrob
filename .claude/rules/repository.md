---
paths:
  - "**/*Repository*.kt"
  - "**/repository/**/*.kt"
  - "**/data/**/*.kt"
---

# Repositories and Metro DI

Return types, binding-container shape and the `LastFmService.request(endpoint)` entry point are checked by `:architecture-spec`; error swallowing via try/catch by detekt. Copy `ArtistRepository` for a new method.

- A repository never recovers from an error: no fallback value, no `.catch { }`. The ViewModel decides what a failure means.
- Bind with `@ContributesBinding(AppScope::class)` (plus `@SingleIn` for singletons) on the `Impl`. Use a binding container only for third-party types, construction logic, an `internal` Impl (an `internal` companion `@Provides`, see `ApiModule`), or a binding a graph must exclude as a unit (`AuthModule`'s `@Binds`, swapped by the smoke graph).

## Repository specs

- Mock `LastFmService` and capture the endpoint passed to `rawRequest`; `MockEngine` belongs in the `:data:api` endpoint spec.
- Assert the endpoint's concrete type, the exact `params` map (value types as production sends them, e.g. `"5"` not `5`) and at least one mapped field of the emitted entity.
- Branches that must not call the API assert `coVerify(exactly = 0) { service.rawRequest(any(), any()) }`.
- Stub collaborators explicitly; `mockk(relaxed = true)` hides a newly collected flow instead of failing.
