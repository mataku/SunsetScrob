---
paths:
  - "feature/**/*.kt"
  - "ui_common/**/*.kt"
  - "core/**/*.kt"
  - "app/src/main/**/*.kt"
---

# Compose and Kotlin Conventions

detekt's `Compose` rule set covers modifiers, parameter order, `remember` and content emitters, and `:architecture-spec` covers packages, naming and previews. Their messages say what to fix; this file holds the rest.

## Screens

Reference: `feature/scrobble/.../ui/screen/ScrobbleScreen.kt`.

- `FooScreen(viewModel, navigation callbacks, modifier)` is stateful: it collects `uiState` with `collectAsStateWithLifecycle()` and hoists navigation as callbacks. A private `FooContent` takes data only, so it can be previewed.
- Handle one-shot events in the Screen, inside `LaunchedEffect(uiState.events)`, and pop each event after handling it. Popping during composition cancels the effect that shows the snackbar.
- Make a Screen `internal` unless `:feature:home` or `:app` composes it directly.
- Wrap previews in `SunsetThemePreview`; it already provides the background surface.
- Do not use `hashCode()` alone as a lazy-list key: equal items collide and crash the list.

## Data classes

UI-facing data classes are `@Immutable` and use `ImmutableList<T>` for lists (`kotlinx.collections.immutable`).

## Navigation

Reference: `feature/album/.../ui/navigation/AlbumNavigation.kt`. The wrapper design is in `DESIGN.md` under "Navigation wrappers (SunsetNav*)".

- A destination is a `FooKey : SunsetNavKey` in the feature's `ui/navigation`; keys shared by several features live in `:ui_common`'s `CommonKeys.kt`.
- Each feature exposes `fun SunsetNavBuilder.fooGraph()`, and `:app`'s `SunsetMainScreen.kt` composes the graphs. A new graph has to be added there.
- Inside `destination<FooKey> { key -> ... }`, use the scope's own `navigate(...)`, `popBackStack()` and `viewModelFor<FooViewModel>(key)`.
