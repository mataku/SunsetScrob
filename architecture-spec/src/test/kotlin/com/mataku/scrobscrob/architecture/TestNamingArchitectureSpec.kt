package com.mataku.scrobscrob.architecture

import com.lemonappdev.konsist.api.Konsist
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty

class TestNamingArchitectureSpec : DescribeSpec({

  val files = Konsist.scopeFromTest().files
    .filterNot { it.path.contains("/architecture-spec/") }

  describe("Test naming conventions (.claude/rules/testing.md)") {

    it("Kotest spec files are named `*Spec.kt`") {
      val violations = files
        .filter { file ->
          file.classes().any { cls ->
            cls.parents().any { parent -> parent.name.endsWith("Spec") }
          }
        }
        .filterNot { it.name.endsWith("Spec") }

      withClue(
        "Files defining a Kotest `*Spec` must be named `*Spec.kt`. See .claude/rules/testing.md. Offending files:\n" +
          violations.joinToString("\n") { it.path },
      ) { violations.shouldBeEmpty() }
    }

    it("Roborazzi screenshot files end with `Test.kt`") {
      val violations = files
        .filter { it.path.contains("/src/jvmTest/") }
        .filter { it.text.contains("captureScreenshot(") }
        .filterNot { it.name.endsWith("Test") }

      withClue(
        "Rename files that call captureScreenshot to `<ComposableName>Test.kt`. Offending files:\n" +
          violations.joinToString("\n") { it.path },
      ) { violations.shouldBeEmpty() }
    }
  }
})
