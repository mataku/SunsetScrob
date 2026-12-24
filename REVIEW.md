# Review guide

Read the file under `.claude/rules/` whose `paths` match the changed files, and `DESIGN.md` for UI changes.
CI already runs `:architecture-spec`, detekt and the screenshot tests. Do not report what they fail on. Besides correctness, review the three areas below.

## Project-specific

- A feature ViewModel declared `internal`: it compiles, then fails at runtime with `Unknown model class`.
- A one-shot event popped during composition instead of inside `LaunchedEffect`: the snackbar is cancelled.
- A repository that hides a failure behind a fallback value, for example with `.catch { emit(...) }`.
- State that has to react to login or logout but reads the username once instead of collecting `usernameFlow()` (`docs/auth-gate.md`).
- A class that differs per build type, changed in only some of `src/debug`, `src/release`, `src/benchmark` and `src/smoke`.
- A new `SunsetNavBuilder.fooGraph()` that `SunsetMainScreen.kt` does not register.
- A change to the web auth callback URL or its intent filter without the matching change in the `sunsetscrob.mataku.com` repository.
- A repository spec that only checks the result is not empty, so the mapper is never exercised.

## Security

- A credential (API key, shared secret, session key, auth token) in source, a fixture or a log. HTTP body logging stays limited to debug builds.
- The session key stored outside `EncryptedSessionKeyDataStore`.
- An intent, deep link or web auth callback used without checking its host, path and parameters; a component newly `exported`.
- A `WebView` that gains JavaScript, file access or a JavaScript interface, or loads a URL that is not HTTPS.
- A new permission, or a dependency that sends listening history or the username to a third party.

## Performance

- Scroll, animation or other fast-changing state read during composition instead of in `graphicsLayer`, a draw or layout lambda, or `derivedStateOf`.
- Sorting, filtering or object creation in a composable body without `remember`, especially inside lazy-list items.
- Lazy lists without a stable `key` and `contentType`.
- Disk, database or network work on the main thread, including during app startup.
- The same API request sent repeatedly: one per list row, one per recomposition, or paging that fires again while a page is loading.
- A `Flow`, listener or coroutine that keeps running after its screen or service is gone.
