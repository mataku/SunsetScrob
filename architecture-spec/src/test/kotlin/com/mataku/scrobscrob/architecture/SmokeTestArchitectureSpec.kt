package com.mataku.scrobscrob.architecture

import com.lemonappdev.konsist.api.Konsist
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty

class SmokeTestArchitectureSpec : DescribeSpec({

  describe("Smoke test conventions (.claude/rules/smoke-testing.md)") {

    it("instrumentation tests do not pace themselves with Thread.sleep") {
      val violations = Konsist.scopeFromProject().files
        .filter { it.path.contains("/app/src/androidTest/") }
        .filter { it.text.contains("Thread.sleep(") }
      withClue(
        "Wait on a fixture anchor with waitUntilExactlyOneExists(...) instead; Compose already waits for " +
          "idle, so a fixed delay only adds run time. Offending files:\n" + violations.joinToString("\n") { it.path },
      ) { violations.shouldBeEmpty() }
    }
  }
})
