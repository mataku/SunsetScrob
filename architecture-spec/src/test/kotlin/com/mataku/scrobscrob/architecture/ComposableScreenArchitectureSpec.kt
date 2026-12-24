package com.mataku.scrobscrob.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.ext.list.withNameEndingWith
import com.lemonappdev.konsist.api.verify.assertTrue
import io.kotest.core.spec.style.DescribeSpec

class ComposableScreenArchitectureSpec : DescribeSpec({

  val scope = Konsist.scopeFromProduction()

  describe("Composable screen conventions (.claude/rules/coding-conventions.md)") {

    it("`*Screen` @Composable functions in feature modules live in `...ui.screen`") {
      scope.functions()
        .withNameEndingWith("Screen")
        .filter { fn -> fn.annotations.any { it.name == "Composable" } }
        .filter { it.resideInPackage("com.mataku.scrobscrob..") }
        // ui_common hosts reusable templates (atomic design), not feature screens.
        .filterNot { it.resideInPackage("..ui_common..") }
        .assertTrue(
          additionalMessage = "`*Screen` composables in feature modules must live in `...ui.screen`. See .claude/rules/coding-conventions.md.",
        ) { it.resideInPackage("..ui.screen..") }
    }

    // Screen visibility (internal) intentionally not enforced — the hub pattern
    // in :feature:home requires TopAlbumsScreen/TopArtistsScreen/ScrobbleScreen
    // to stay public. Revisit if the hub pattern changes.

    it("@Preview composables are private") {
      scope.functions()
        .filter { fn -> fn.annotations.any { it.name == "Preview" } }
        .filterNot { fn -> fn.annotations.any { it.name == "Suppress" && it.text.contains("PreviewNotPrivate") } }
        .assertTrue(additionalMessage = "Make the @Preview composable private. For a genuinely shared preview, annotate it with @Suppress(\"PreviewNotPrivate\").") { it.hasPrivateModifier }
    }
  }
})
