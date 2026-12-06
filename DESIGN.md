# DESIGN.md

Read this before building or changing UI: layout, theming, `:ui_common` components, navigation wrappers, tablet layout, or the login flow.
It holds the intent and the judgment calls; the mechanical rules (Material 3 / Navigation 3 / adaptive imports, raw colors, `TextStyle(...)`, Coil, previews) are Konsist checks in `:architecture-spec` and fail with a message that says what to use instead.
Tokens live in code: `ui_common/.../style/` (`Colors.kt`, `SunsetTheme.kt`, `SunsetTextStyle.kt`) and `core/.../entity/AppTheme.kt`.
Where this doc and code disagree, code wins; fix the doc.

## Visual identity

The mood is **dark-first, artwork-forward, low-chrome**: album art is the hero on most surfaces, and bars, headers and dividers recede so artwork and text carry the page.

- Design against `AppTheme.DARK` (the default); light is supported but secondary.
- Don't introduce a new bottom bar, top bar or back button. Reuse `SunsetNavigationBar`, `NavigationHeader` / `ContentHeader` and `CircleBackButton` (translucent, for artwork heroes).
- Theme through `MaterialTheme` with our `ColorScheme`s; never add a parallel theming layer.

## Colors and text

- Read colors through `LocalAppTheme.current.<role>Color()`. If a role is missing, add a `<role>Color()` extension in `SunsetTheme.kt` instead of reaching into `MaterialTheme.colorScheme` or a palette object.
- `accentColor()` is not part of `ColorScheme`; use it for theme-specific highlights (selected indicators) where `primary` / `tertiary` do not fit.
- Raw `Colors.X` is for `style/` definitions and theme-agnostic constants only (heart color, status-bar overlays).
- A new theme that needs its own scheme gets a named `*Color` object next to `DarkColor` / `LightColor` / `LastFmDarkColor` and is wired into `accentColor()` and `colorScheme()`. `FOLLOW_SYSTEM` intentionally has no scheme; it resolves to `DARK` / `LIGHT`, and `LocalAppTheme` always receives the resolved theme.
- Ripple alpha is chosen once in `SunsetTheme` per `isLight`; never override `LocalRippleConfiguration` locally.
- Text uses `SunsetTextStyle`; add a role there when one is missing. The plain styles inherit `LocalContentColor`, so set color on the parent or the `SunsetText` when you need a non-default.

## Choosing a component

| Need | Use |
|---|---|
| Remote image | `SunsetImage` (placeholder, crossfade and error stay uniform) |
| Screen title / top bar | `NavigationHeader` or `ContentHeader` |
| Filtering a pageable list | `FilteringBottomSheet` + `FilteringFloatingButton` |
| Loading inside a page / paging tail | `LoadingIndicator` / `InfiniteLoadingIndicator` |
| Wiki or bio block | `SimpleWiki` or `WikiCell` |
| Embedded web content | `WebViewScreen` |
| Snackbar | `LocalSnackbarHostState.current`; the host is rendered once at the `:app` scaffold, so never create a state per screen |

- When a widget appears in a second module, promote it to `:ui_common` instead of copying it: Material 3 wrappers under `component/designsystem/`, app-specific shared widgets under `component/`, full-screen composables under `screen/`.

## Writing a wrapper (SunsetX / SunsetNav*)

When `:ui_common` does not expose a Material 3 or Navigation 3 API you need, add a wrapper there first; never import it in a feature module, even temporarily.

- Pick the shape from the call sites: a single function when there is one canonical usage (`SunsetButton`, `SunsetSurface`); an `object` with `operator fun invoke` plus named variants when short variants repeat (`SunsetText.Body`, `SunsetText.Title`).
- Keep the API minimal: add a parameter only when a second call site needs it, and not when `SunsetTextStyle.X.copy(...)` already absorbs the difference.
- A wrapper whose defaults differ from Material's (e.g. `SunsetText` defaulting to `SunsetTextStyle.body`) changes goldens: run `verifyRoborazziJvm -PonlyScreenshotTest=true` and expect to rebase.
- If a navigation wrapper introduces a constraint that must hold project-wide, add it to `NavigationArchitectureSpec`.
- `SunsetNavEntry` and `NavKeyExtras` are internal plumbing; feature code never references them.

## Tablet and adaptive layout

Phone-first; list-then-detail flows become two panes on wider windows.

- Branch on `isCompactWidth()`. The compact path pushes the detail with Nav3; the expanded path uses `SunsetListDetailScaffold` with `rememberSunsetListDetailScaffoldState`.
- A detail screen in the scaffold ships a `*PaneScreen` next to its `*Screen` in the same file: a fixed `sheetPeekHeight = 280.dp` and a translucent sheet (`backgroundColor().copy(alpha = 0.85f)`), because the pane has a fixed-ish width and must not use screen-relative peek math. Both take `AnimatedVisibilityScope` so they work under Nav3 and under `AnimatedPane`.
- Inside the scaffold pass `useSharedElement = false` to the list and `id = ""` to the `*PaneScreen`: shared elements animate across pane boundaries and break. The compact path keeps them.
- Never pass `scaffoldDirective` to `rememberListDetailPaneScaffoldNavigator` to flip partitions on selection: its `navigateTo` is `suspend` while the directive flip is synchronous, which flashes a single-pane detail on real tablets even though VRTs look right. For a multi-level detail back stack, add a new wrapper shape in `:ui_common` rather than mixing both approaches.
- Verify with `ScreenshotDevice.PixelTablet` VRTs (`*_screen_tablet.png`, `*_pane_screen_tablet.png`) and the `@LargeScreenSmoke` tests on the tablet GMD.

## Authentication (Last.fm web auth)

The app never sees the password: `LoginScreen` opens Last.fm's web auth in a Partial Custom Tab and receives a token on an App Link callback. See `docs/auth-gate.md` for why `LoginScreen` never navigates to Home.

- The callback URL (`sunsetscrob.mataku.com/auth/lastfm`) is a contract with the Cloudflare Worker in the `sunsetscrob.mataku.com` repository, which serves `assetlinks.json` for `com.mataku.scrobscrob` and `.dev`. The `cb` URL and the manifest intent-filter `data` change together with that repository.
- Launch the tab for a result, not with `launchUrl`: Chrome honours the fixed partial height only when it can identify the caller, and a plain `startActivity` silently falls back to full screen. Auth Tab (`AuthTabIntent`) was dropped because it has no partial-height API.
- `LoginScreen` draws its own 32% scrim while the sheet is open, because Chrome does not dim the app behind a fixed-height partial tab. Any launcher result clears it; dismissing without authorizing only removes the scrim.
- The token is consumed exactly once: `WebAuthCallbackChannel` is a conflated, consume-once channel, and `MainActivity` reads the launch intent only when `savedInstanceState == null`.
- `LastFmWebAuthLauncher` is the test seam; the smoke graph swaps it for a fake so instrumentation never opens a browser.
