package com.mataku.scrobscrob.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.ext.list.withNameEndingWith
import com.lemonappdev.konsist.api.verify.assertTrue
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty

class ViewModelArchitectureSpec : DescribeSpec({

  val scope = Konsist.scopeFromProduction()

  describe("ViewModel conventions") {

    it("classes ending with ViewModel are annotated with Metro ViewModel or AssistedInject conventions") {
      scope.classes()
        .withNameEndingWith("ViewModel")
        .filter { it.resideInPackage("com.mataku.scrobscrob..") }
        .assertTrue(
          additionalMessage = "All ViewModels must either be annotated with @Inject + @ViewModelKey + @ContributesIntoMap(AppScope::class) (constructor-injected) or with @AssistedInject and expose an inner Factory : ViewModelAssistedFactory annotated with @AssistedFactory + @ViewModelAssistedFactoryKey + @ContributesIntoMap(AppScope::class).",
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
          additionalMessage = "ViewModels must extend ViewModel or AndroidViewModel.",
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
            "out of the graph and `metroViewModel<T>()` fails at runtime.",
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
            "`metroViewModel<T>()` fails at runtime.",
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
          additionalMessage = "UiState classes must be annotated with @Immutable so Compose can skip recomposition. Replaces the UiStateMustBeImmutable lint detector, which no longer runs on KMP modules.",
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
          additionalMessage = "A ViewModel's exposed state must be declared StateFlow<T>, never MutableStateFlow<T>. Keep the mutable instance private, using the explicit backing field (`field = MutableStateFlow(...)`). Replaces the UiStateMustBeStateFlow lint detector, which no longer runs on KMP modules.",
        ) { property ->
          val declaredType = property.type?.name
          if (declaredType == null) {
            property.value?.trimStart()?.startsWith("MutableStateFlow") != true
          } else {
            !declaredType.startsWith("MutableStateFlow")
          }
        }
    }

    it("ViewModels outside :app are public") {
      scope.classes()
        .withNameEndingWith("ViewModel")
        .filter { it.resideInPackage("com.mataku.scrobscrob..") }
        .filterNot { it.path.contains("/app/src/") }
        .assertTrue(
          additionalMessage = "Metro aggregates ViewModel contributions when AppGraph in :app compiles and " +
            "cannot see internal classes of other modules, so an internal feature ViewModel silently drops " +
            "out of the graph and fails at runtime with `Unknown model class`. Keep it public.",
        ) { !it.hasInternalModifier && !it.hasPrivateModifier }
    }

    it("a ViewModel's exposed StateFlow is named uiState") {
      scope.classes()
        .withNameEndingWith("ViewModel")
        .filter { it.resideInPackage("com.mataku.scrobscrob..") }
        .flatMap { it.properties() }
        .filterNot { it.hasPrivateModifier }
        .filter { it.type?.name?.startsWith("StateFlow") == true }
        .assertTrue(
          additionalMessage = "Expose ViewModel state as a single `val uiState: StateFlow<FooUiState>` " +
            "with an explicit backing field (`field = MutableStateFlow(...)`).",
        ) { it.name == "uiState" }
    }

    it("UiState list fields are ImmutableList") {
      val listType = Regex("""^(List|MutableList|ArrayList)\b""")
      val violations = scope.classes(includeNested = true)
        .filter { it.resideInPackage("com.mataku.scrobscrob..") }
        .filter { it.name.endsWith("UiState") }
        .flatMap { uiState ->
          val types = uiState.properties().mapNotNull { it.type?.text } +
            uiState.primaryConstructor?.parameters.orEmpty().map { it.type.text }
          types.filter { listType.containsMatchIn(it) }.map { "${uiState.name}: $it" }
        }
      withClue(
        "UiState list fields must be kotlinx.collections.immutable.ImmutableList so Compose treats " +
          "the state as stable. Offending fields:\n" + violations.joinToString("\n"),
      ) { violations.shouldBeEmpty() }
    }

    it("ViewModels keep state on Flow and launch only in viewModelScope") {
      scope.classes()
        .withNameEndingWith("ViewModel")
        .filter { it.resideInPackage("com.mataku.scrobscrob..") }
        .assertTrue(
          additionalMessage = "Do not create a CoroutineScope(...) or Compose mutableStateOf in a ViewModel: " +
            "launch with viewModelScope / launchIn(viewModelScope) and keep state in uiState.",
        ) { !it.text.contains("CoroutineScope(") && !it.text.contains("mutableStateOf") }
    }
    it("ViewModels carry one-shot events in uiState and leave error handling to the Flow boundary") {
      scope.classes()
        .withNameEndingWith("ViewModel")
        .filter { it.resideInPackage("com.mataku.scrobscrob..") }
        .assertTrue(
          additionalMessage = "Emit one-shot events as `events: List<FooUiEvent>` inside uiState and remove them " +
            "with popEvent(event), not through a SharedFlow; map errors with .catch { } on the Flow instead of try/catch.",
        ) { !it.text.contains("SharedFlow") && !Regex("""\btry\s*\{""").containsMatchIn(it.text) }
    }
  }
})
