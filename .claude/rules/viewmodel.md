---
paths:
  - "**/*ViewModel.kt"
  - "**/viewmodel/**/*.kt"
---

# ViewModel Conventions

Reference: `feature/account/.../ui/viewmodel/AccountViewModel.kt`; with a navigation key: `feature/album/.../ui/viewmodel/AlbumViewModel.kt`.
`ViewModelArchitectureSpec` checks the Metro annotations, the assisted factory, `@Immutable` on `UiState` and the state / event / coroutine rules below.

- Expose state through an explicit backing field (`-Xexplicit-backing-fields` is on project-wide) named `uiState`:
  ```kotlin
  val uiState: StateFlow<FooUiState>
    field = MutableStateFlow(FooUiState.initialize())
  ```
  `uiState.update { ... }` works inside the class because it smart-casts to the backing field. Do not add a `_uiState` + `asStateFlow()` pair or Compose `mutableStateOf`; `collectAsStateWithLifecycle()` stays the only consumer pattern.
- One-shot events are a `sealed class FooUiEvent` carried in the state as `events: ImmutableList<FooUiEvent>` and removed with `popEvent(event)`, not a separate `SharedFlow`, which drops events while nothing collects.
- Navigation arguments arrive as the destination's `SunsetNavKey` through Metro assisted injection. The key is `@Serializable` and `SunsetNavBackStack` restores it after process death, so do not look arguments up in `SavedStateHandle`; use that only for state the key does not carry, such as edited form values.
- Launch from `viewModelScope` only.
- ViewModels in feature modules must be public. Metro aggregates contributions while compiling `AppGraph` in `:app` and cannot see `internal` classes of other modules, so an `internal` ViewModel drops out silently and fails at runtime with `Unknown model class`. ViewModels in `:app` may be `internal`.
