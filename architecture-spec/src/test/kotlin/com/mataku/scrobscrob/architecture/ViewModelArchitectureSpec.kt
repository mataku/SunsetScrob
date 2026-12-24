package com.mataku.scrobscrob.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.ext.list.withNameEndingWith
import com.lemonappdev.konsist.api.verify.assertTrue
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty

class ViewModelArchitectureSpec : DescribeSpec({

  val scope = Konsist.scopeFromProduction()

  describe("ViewModel conventions (.claude/rules/viewmodel.md)") {

    it("classes ending with ViewModel are annotated with Metro ViewModel or AssistedInject conventions") {
      scope.classes()
        .withNameEndingWith("ViewModel")
        .filter { it.resideInPackage("com.mataku.scrobscrob..") }
        .assertTrue(
          additionalMessage = "All ViewModels must either be annotated with @Inject + @ViewModelKey + @ContributesIntoMap(AppScope::class) (constructor-injected) or with @AssistedInject and expose an inner Factory : ViewModelAssistedFactory annotated with @AssistedFactory + @ViewModelAssistedFactoryKey + @ContributesIntoMap(AppScope::class). See .claude/rules/viewmodel.md.",
        ) { vm ->
          val names = vm.annotations.map { it.name }
          val plain = "Inject" in names && "ViewModelKey" in names && "ContributesIntoMap" in names
          val assisted = "AssistedInject" in names
          plain || assisted
        }
    }

    it("classes ending with ViewModel extend ViewModel or AndroidViewModel") {
      scope.classes()
        .withNameEndingWith("ViewModel")
        .filter { it.resideInPackage("com.mataku.scrobscrob..") }
        .assertTrue(
          additionalMessage = "ViewModels must extend ViewModel or AndroidViewModel. See .claude/rules/viewmodel.md.",
        ) { vm ->
          vm.hasParent { parent ->
            parent.name == "ViewModel" || parent.name == "AndroidViewModel"
          }
        }
    }

    it("AndroidViewModel-derived ViewModels pin the bound type via `binding = binding<ViewModel>()`") {
      scope.classes()
        .withNameEndingWith("ViewModel")
        .filter { it.resideInPackage("com.mataku.scrobscrob..") }
        .filter { vm -> vm.hasParent { parent -> parent.name == "AndroidViewModel" } }
        .assertTrue(
          additionalMessage = "ViewModels extending AndroidViewModel must declare " +
            "`@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())`. Without " +
            "the `binding` argument Metro contributes them into a `Map<_, AndroidViewModel>` " +
            "multibinding that `MetroViewModelFactory` never reads, so the VM silently drops " +
            "out of the graph and `metroViewModel<T>()` fails at runtime. See .claude/rules/viewmodel.md.",
        ) { vm ->
          val annotation = vm.annotations.firstOrNull { it.name == "ContributesIntoMap" }
            ?: return@assertTrue false
          annotation.arguments.any { it.name == "binding" }
        }
    }

    it("`@AssistedInject` ViewModels expose a Factory : ViewModelAssistedFactory with the required annotations") {
      scope.classes()
        .withNameEndingWith("ViewModel")
        .filter { it.resideInPackage("com.mataku.scrobscrob..") }
        .filter { vm -> vm.annotations.any { it.name == "AssistedInject" } }
        .assertTrue(
          additionalMessage = "AssistedInject ViewModels must declare a nested " +
            "`Factory : ViewModelAssistedFactory` annotated with `@AssistedFactory`, " +
            "`@ViewModelAssistedFactoryKey(<this>::class)`, and " +
            "`@ContributesIntoMap(AppScope::class)`. Missing any of the three causes the " +
            "Factory to drop out of the assisted-factory multibinding and " +
            "`metroViewModel<T>()` fails at runtime. See .claude/rules/viewmodel.md.",
        ) { vm ->
          val factory = vm.interfaces(includeNested = true)
            .firstOrNull { intf ->
              intf.hasParent { parent -> parent.name == "ViewModelAssistedFactory" }
            }
            ?: return@assertTrue false
          val annotationNames = factory.annotations.map { it.name }
          "AssistedFactory" in annotationNames &&
            "ViewModelAssistedFactoryKey" in annotationNames &&
            "ContributesIntoMap" in annotationNames
        }
    }

    it("UiState classes are annotated with @Immutable") {
      scope.classes(includeNested = true)
        .filter { it.resideInPackage("com.mataku.scrobscrob..") }
        .filter { it.name == "UiState" || it.name.endsWith("UiState") }
        .assertTrue(
          additionalMessage = "UiState classes must be annotated with @Immutable so Compose can skip recomposition.",
        ) { uiState ->
          uiState.annotations.any { it.name == "Immutable" }
        }
    }

    it("ViewModels do not expose mutable state") {
      scope.classes()
        .withNameEndingWith("ViewModel")
        .filter { it.resideInPackage("com.mataku.scrobscrob..") }
        .flatMap { it.properties() }
        .filterNot { it.hasPrivateModifier }
        .assertTrue(
          additionalMessage = "A ViewModel's exposed state must be declared StateFlow<T>, never MutableStateFlow<T>. Keep the mutable instance private, using the explicit backing field (`field = MutableStateFlow(...)`).",
        ) { property ->
          val declaredType = property.type?.name
          if (declaredType == null) {
            property.value?.trimStart()?.startsWith("MutableStateFlow") != true
          } else {
            !declaredType.startsWith("MutableStateFlow")
          }
        }
    }

    it("ViewModels do not create coroutine scopes, shared flows, backing-property flows or Compose state") {
      val forbidden = mapOf(
        "kotlinx.coroutines.CoroutineScope" to "launch from viewModelScope",
        "kotlinx.coroutines.MainScope" to "launch from viewModelScope",
        "kotlinx.coroutines.flow.MutableSharedFlow" to
          "carry one-shot events in the UiState as `events` and remove them with popEvent(event)",
        "kotlinx.coroutines.channels.Channel" to
          "carry one-shot events in the UiState as `events` and remove them with popEvent(event)",
        "kotlinx.coroutines.flow.asStateFlow" to
          "use an explicit backing field (`field = MutableStateFlow(...)`)",
        "androidx.compose.runtime.mutableStateOf" to
          "hold state in a StateFlow with an explicit backing field",
      )
      val violations = scope.files
        .filter { it.name.endsWith("ViewModel") }
        .flatMap { file ->
          file.imports.mapNotNull { imp -> forbidden[imp.name]?.let { fix -> "${file.path}: ${imp.name} -> $fix" } }
        }
      withClue("See .claude/rules/viewmodel.md. Offending imports:\n" + violations.joinToString("\n")) {
        violations.shouldBeEmpty()
      }
    }
  }
})
