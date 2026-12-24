---
name: create-vrt
description: >-
  Generate a Roborazzi visual-regression test (VRT) class for a Compose composable in the
  sunsetscrob project: a JUnit 5 class under src/jvmTest tagged @Tag("VRT") that calls the
  captureScreenshot function from :test_helper:integration and renders on the JVM through Compose
  Desktop. Use this skill whenever the user asks to add or create a VRT, a Roborazzi test, a
  screenshot test, a visual regression test, スクリーンショットテスト, スクショテスト, or VRT 追加 /
  VRT 作って — or points at a composable and asks for a visual regression test.
allowed-tools:
  - Read
  - Write
  - Grep
  - Glob
  - Bash(./gradlew:*)
---

# Create VRT (Roborazzi screenshot test)

Start from the closest sibling test and adapt it:

| Target | Sample |
|---|---|
| Component without a ViewModel | `feature/home/src/jvmTest/.../HomeTabsTest.kt` |
| Screen with a ViewModel | `feature/artist/src/jvmTest/.../ArtistScreenTest.kt` |
| Screen pinned to one state | `feature/account/src/jvmTest/.../ThemeSelectorScreenTest.kt` (mocked ViewModel) |
| Interaction before capturing | `actionsBeforeCapturing` in `feature/album/src/jvmTest/.../TopAlbumsScreenTest.kt` |

## Conventions

- The class is `<ComposableName>Test` in the composable's package under `<module>/src/jvmTest/kotlin`, with `@Tag("VRT")` and JUnit 5 annotations.
- Build the real ViewModel on `mockk` repositories with explicit stubs. A relaxed repository mock renders a blank state instead of failing when the ViewModel starts collecting a new flow; keep `relaxed = true` for animation scopes.
- Use the fixtures in `:test_helper:integration` (`sampleArtistInfo`, ...) before writing entities by hand.
- Write `layout()` (`AppTheme.DARK`) and `layout_light()` (`AppTheme.LIGHT`). Add `layout_landscape()` (`ScreenshotDevice.Pixel7Landscape`) or `layout_tablet()` (`ScreenshotDevice.PixelTablet`) only when the layout branches for that device; every golden costs CI time and upkeep.
- `fileName` is the snake_case composable name, with `_light`, `_landscape` or `_tablet`. Do not reuse one across tests: the later capture overwrites the earlier.

## Verify

```bash
./gradlew <module>:jvmTest -PonlyScreenshotTest=true
```

Check that `<module>/build/test-results/jvmTest/` has a `TEST-*` file for the new class; if it is missing, the tag is wrong.

Do not record goldens. Whether the picture is right is the user's call: ask them to run `./gradlew <module>:recordRoborazziJvm -PonlyScreenshotTest=true`, then `verifyRoborazziJvm` with the same flag.
