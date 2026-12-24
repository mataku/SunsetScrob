---
paths:
  - "**/*Repository*.kt"
  - "**/repository/**/*.kt"
  - "**/data/**/*.kt"
  - "**/di/*.kt"
---

# Repository & Metro DI

## Repositories

Reference: `data/repository/.../ScrobbleRepository.kt`.

- The interface and its `Impl` live in the same file. Bind on the `Impl` with `@ContributesBinding(AppScope::class)` and `@SingleIn(AppScope::class)`; there is no `RepositoryModule`.
- Wrap async work with `flow { ... }.flowOn(Dispatchers.IO)`.
- Do not catch an error to return a fallback value; the ViewModel's `.catch { }` maps it to a `UiEvent`.
- Call the API through `LastFmService.request(endpoint)`. `rawRequest` is the type-erased hook that lets specs stub the service.

## Metro bindings

- Prefer `@ContributesBinding` on the `Impl` over `@Binds` in a container. Two exceptions:
  - A binding that a graph swaps out as a unit: `AuthModule` keeps its `@Binds` because `SmokeAppGraph` excludes that module.
  - An `Impl` that must stay `internal`: bind it with an `internal` `@Provides` in a container's companion object, as `ApiModule` does for `LastFmServiceImpl`.
- Construction that needs logic or third-party types goes in a `@Provides` on the `companion object` of a `FooModule` interface in `di/`, annotated `@BindingContainer` and `@ContributesTo(AppScope::class)`. Containers in `:app`'s `src/smoke` contribute to `SmokeScope` instead (see `smoke-testing.md`).
- In KMP modules containers live in `androidMain`, because they receive `Context` from `:app`. Interfaces that common code needs stay in `commonMain`.
- Build-time facts are injected (`AppBuildInfo`, `AppInfoProvider`), not read from `BuildConfig` in library modules.

## Repository specs

Reference: `data/repository/src/jvmTest/.../AlbumRepositorySpec.kt`.

- Mock `LastFmService`, capture the endpoint passed to `rawRequest(capture(slot), any())`, and return a hand-built response. URL, method and JSON decoding belong to the `*EndpointSpec` in `:data:api`, which is where `MockEngine` is used.
- Assert the captured endpoint's class and its `params`, and at least one field of the emitted entity so the mapper is exercised. `params` compares value types too (`Int` vs `String` for `page` / `limit`).
- For a branch that must not call the API, assert `coVerify(exactly = 0) { service.rawRequest(any(), any()) }`.
