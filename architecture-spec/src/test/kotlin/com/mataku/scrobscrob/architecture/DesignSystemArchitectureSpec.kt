package com.mataku.scrobscrob.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty

class DesignSystemArchitectureSpec : DescribeSpec({

  val files = Konsist.scopeFromProject().files
    .filter { it.path.isProductionSourcePath() }
    .filter { it.path.contains("/feature/") || it.path.contains("/app/src/main/") }

  fun verify(fix: String, violates: (KoFileDeclaration) -> Boolean) {
    val violations = files.filter(violates)
    withClue("$fix See DESIGN.md. Offending files:\n" + violations.joinToString("\n") { it.path }) {
      violations.shouldBeEmpty()
    }
  }

  describe("Design system boundary (DESIGN.md)") {

    it("feature modules and :app load images through SunsetImage") {
      verify("Use SunsetImage from :ui_common, which owns the placeholder, crossfade and error behaviour.") { file ->
        file.imports.any { it.name.startsWith("coil3.compose.") }
      }
    }

    it("feature modules and :app do not hard-code colors") {
      verify("Read the color with LocalAppTheme.current.<role>Color(), or add it to Colors and the theme's ColorScheme.") {
        it.text.contains(Regex("""\bColor\(0x"""))
      }
    }

    it("feature modules and :app do not build TextStyle") {
      verify("Use a SunsetTextStyle entry, or add one there.") {
        it.text.contains(Regex("""\bTextStyle\("""))
      }
    }
  }
})
