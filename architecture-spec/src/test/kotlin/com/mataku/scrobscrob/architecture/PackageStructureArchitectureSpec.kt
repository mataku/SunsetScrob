package com.mataku.scrobscrob.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.ext.list.withNameEndingWith
import com.lemonappdev.konsist.api.verify.assertTrue
import io.kotest.core.spec.style.DescribeSpec

class PackageStructureArchitectureSpec : DescribeSpec({

  val scope = Konsist.scopeFromProduction()

  describe("Package structure rules (.claude/rules/architecture.md)") {

    it("ViewModels reside in a `...ui.viewmodel` package") {
      scope.classes()
        .withNameEndingWith("ViewModel")
        .filter { it.resideInPackage("com.mataku.scrobscrob..") }
        .assertTrue(
          additionalMessage = "ViewModels must live in `...ui.viewmodel`. See .claude/rules/viewmodel.md.",
        ) { it.resideInPackage("..ui.viewmodel..") }
    }

    it("Metro binding containers reside in a `...di` package") {
      scope.interfaces()
        .filter { intf -> intf.annotations.any { it.name == "ContributesTo" } }
        .filter { it.resideInPackage("com.mataku.scrobscrob..") }
        .filterNot { it.name.endsWith("Graph") }
        .assertTrue(
          additionalMessage = "Metro binding containers must live in `...di`. See .claude/rules/repository.md.",
        ) { it.resideInPackage("..di..") }
    }
  }
})
