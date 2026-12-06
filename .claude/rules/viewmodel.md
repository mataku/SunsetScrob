---
paths:
  - "**/*ViewModel.kt"
  - "**/viewmodel/**/*.kt"
---

# ViewModels

Shape, annotations, visibility, `uiState` exposure and scopes are checked by `ViewModelArchitectureSpec`; copy `ArtistViewModel` (navigation argument) or `ThemeSelectorViewModel` (none).

- Navigation arguments come from the destination's `SunsetNavKey` through assisted injection. Never look them up by `String` key in `SavedStateHandle`; use `SavedStateHandle` only for VM-internal state that must survive process death and is not in the key.
- One-shot events are a `sealed class FooUiEvent` held in `uiState.events` and removed by `popEvent(event)`. Older VMs use `consumeEvent`; new code uses `popEvent`.
- Map failures with `.catch { }` on the Flow into state or an event. Loads that are independent of each other stay independent, so one failure does not blank the other's data.
