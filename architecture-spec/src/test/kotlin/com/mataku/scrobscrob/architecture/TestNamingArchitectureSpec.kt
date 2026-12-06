package com.mataku.scrobscrob.architecture

import com.lemonappdev.konsist.api.Konsist
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty

class TestNamingArchitectureSpec : DescribeSpec({

  val files = Konsist.scopeFromTest().files
    .filterNot { it.path.contains("/architecture-spec/") }

  describe("Test naming conventions") {

    it("Kotest spec files are named `*Spec.kt`") {
      val violations = files
        .filter { file ->
          file.classes().any { cls ->
            cls.parents().any { parent -> parent.name.endsWith("Spec") }
          }
        }
        .filterNot { it.name.endsWith("Spec") }

      withClue(
        "Files defining a Kotest `*Spec` must be named `*Spec.kt`. Offending files:\n" +
          violations.joinToString("\n") { it.path },
      ) { violations.shouldBeEmpty() }
    }

    it("VRT classes live in `*Test.kt` files") {
      val violations = files
        .filter { file ->
          file.classes().any { cls -> cls.annotations.any { it.name == "Tag" && it.text.contains("VRT") } }
        }
        .filterNot { it.name.endsWith("Test") }
      withClue(
        "Screenshot test classes (@Tag(\"VRT\")) are named `*ScreenTest.kt` for screens, `*Test.kt` " +
          "for components. Offending files:\n" + violations.joinToString("\n") { it.path },
      ) { violations.shouldBeEmpty() }
    }

    it("smoke tests never use Thread.sleep") {
      val violations = files
        .filter { it.path.contains("/app/src/androidTest/") }
        .filter { it.text.contains("Thread.sleep") }
      withClue(
        "Wait with waitUntil / Espresso idling instead of Thread.sleep. Offending files:\n" +
          violations.joinToString("\n") { it.path },
      ) { violations.shouldBeEmpty() }
    }
  }
})
