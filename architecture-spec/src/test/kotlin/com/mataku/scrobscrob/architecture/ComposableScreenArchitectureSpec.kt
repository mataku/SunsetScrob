package com.mataku.scrobscrob.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.ext.list.withNameEndingWith
import com.lemonappdev.konsist.api.verify.assertTrue
import io.kotest.core.spec.style.DescribeSpec

class ComposableScreenArchitectureSpec : DescribeSpec({

  val scope = Konsist.scopeFromProduction()

  describe("Composable screen conventions") {

    it("`*Screen` @Composable functions in feature modules live in `...ui.screen`") {
      scope.functions()
        .withNameEndingWith("Screen")
        .filter { fn -> fn.annotations.any { it.name == "Composable" } }
        .filter { it.resideInPackage("com.mataku.scrobscrob..") }
        // ui_common hosts reusable templates (atomic design), not feature screens.
        .filterNot { it.resideInPackage("..ui_common..") }
        .assertTrue(
          additionalMessage = "`*Screen` composables in feature modules must live in `...ui.screen`.",
        ) { it.resideInPackage("..ui.screen..") }
    }

    // Screen visibility (internal) intentionally not enforced — the hub pattern
    // in :feature:home requires TopAlbumsScreen/TopArtistsScreen/ScrobbleScreen
    // to stay public. Revisit if the hub pattern changes.

    it("@Preview composables are private") {
      scope.functions()
        .filter { fn -> fn.annotations.any { it.name == "Preview" } }
        .filterNot { fn -> fn.annotations.any { it.name == "Suppress" && it.text.contains("PreviewNotPrivate") } }
        .assertTrue(additionalMessage = "@Preview composables must be private.") { it.hasPrivateModifier }
    }

    it("lazy-list keys never use hashCode()") {
      val keyFromHash = Regex("""key\s*=\s*\{[^}]*hashCode\(\)""")
      scope.files
        .filter { it.path.isProductionSourcePath() }
        .assertTrue(
          additionalMessage = "hashCode() collides for equal items and changes when items are reordered; " +
            "key lazy items by a stable id such as a URL or name.",
        ) { !keyFromHash.containsMatchIn(it.text) }
    }

    it("@Preview composables render inside SunsetThemePreview") {
      scope.functions()
        .filter { fn -> fn.annotations.any { it.name == "Preview" } }
        .assertTrue(
          additionalMessage = "Wrap previews in SunsetThemePreview { }; it already provides a SunsetSurface, " +
            "so do not add another Surface.",
        ) { it.text.contains("SunsetThemePreview") }
    }
  }
})

