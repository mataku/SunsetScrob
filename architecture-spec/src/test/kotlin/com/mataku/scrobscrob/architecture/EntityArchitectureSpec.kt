package com.mataku.scrobscrob.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertTrue
import io.kotest.core.spec.style.DescribeSpec

class EntityArchitectureSpec : DescribeSpec({

  describe("Entity conventions") {

    it("data classes in core.entity are @Immutable") {
      Konsist.scopeFromProduction()
        .classes(includeNested = true)
        .filter { it.resideInPackage("com.mataku.scrobscrob.core.entity") }
        .filter { it.hasDataModifier }
        .assertTrue(
          additionalMessage = "Entities are rendered by Compose; without @Immutable every composable that " +
            "takes one stops skipping. Use ImmutableList for list fields.",
        ) { entity -> entity.annotations.any { it.name == "Immutable" } }
    }
  }
})
