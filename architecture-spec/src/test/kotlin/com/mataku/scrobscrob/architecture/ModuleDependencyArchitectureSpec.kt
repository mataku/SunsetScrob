package com.mataku.scrobscrob.architecture

import com.lemonappdev.konsist.api.Konsist
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty

private const val ROOT = "com.mataku.scrobscrob."
// `:feature:discover` still keeps `DiscoverKey` under the older `chart` package.
private val DISCOVER_SUBPACKAGES = listOf("chart", "discover")
private val FEATURE_SUBPACKAGES = listOf(
  "home", "album", "artist", "scrobble", "auth", "account", "chart", "discover",
)

class ModuleDependencyArchitectureSpec : DescribeSpec({

  val files = Konsist.scopeFromProject().files
    .filterNot { it.path.contains("/architecture-spec/") }
    .filter { it.path.isProductionSourcePath() }

  describe("Module dependency rules") {

    it(":core must not depend on any other project module") {
      val violations = files
        .filter { it.path.contains("/core/src/") }
        .filter { file ->
          file.imports.any { imp ->
            imp.name.startsWith(ROOT) && !imp.name.startsWith("${ROOT}core.")
          }
        }
      withClue(
        ":core is the pure layer. Offending files:\n" +
          violations.joinToString("\n") { it.path },
      ) { violations.shouldBeEmpty() }
    }

    it(":ui_common may depend only on :core") {
      val violations = files
        .filter { it.path.contains("/ui_common/src/") }
        .filter { file ->
          file.imports.any { imp ->
            imp.name.startsWith(ROOT) &&
              !imp.name.startsWith("${ROOT}core.") &&
              !imp.name.startsWith("${ROOT}ui_common.")
          }
        }
      withClue(
        ":ui_common may depend on :core only. Offending files:\n" +
          violations.joinToString("\n") { it.path },
      ) { violations.shouldBeEmpty() }
    }

    it(":data:api and :data:db must not cross-import") {
      val apiViolations = files
        .filter { it.path.contains("/data/api/src/") }
        .filter { file -> file.imports.any { it.name.startsWith("${ROOT}data.db.") } }
      val dbViolations = files
        .filter { it.path.contains("/data/db/src/") }
        .filter { file -> file.imports.any { it.name.startsWith("${ROOT}data.api.") } }
      withClue(
        ":data:api and :data:db are peers and must not cross-import. Offending files:\n" +
          (apiViolations + dbViolations).joinToString("\n") { it.path },
      ) { (apiViolations + dbViolations).shouldBeEmpty() }
    }

    it(":data:repository must not depend on UI layer (ui_common or any feature)") {
      val forbidden = listOf("${ROOT}ui_common.") +
        FEATURE_SUBPACKAGES.map { "${ROOT}$it." }
      val violations = files
        .filter { it.path.contains("/data/repository/src/") }
        .filter { file ->
          file.imports.any { imp -> forbidden.any { imp.name.startsWith(it) } }
        }
      withClue(
        ":data:repository sits below the UI layer. Offending files:\n" +
          violations.joinToString("\n") { it.path },
      ) { violations.shouldBeEmpty() }
    }

    it("feature modules must not depend on :data:api directly") {
      val violations = files
        .filter { it.path.contains("/feature/") && it.path.contains("/src/") }
        .filter { file -> file.imports.any { it.name.startsWith("${ROOT}data.api.") } }
      withClue(
        "Features must go through :data:repository, not :data:api. Offending files:\n" +
          violations.joinToString("\n") { it.path },
      ) { violations.shouldBeEmpty() }
    }

    it("feature modules must not depend on :data:db directly") {
      val violations = files
        .filter { it.path.contains("/feature/") && it.path.contains("/src/") }
        .filter { file -> file.imports.any { it.name.startsWith("${ROOT}data.db.") } }
      withClue(
        "Features must go through :data:repository, not :data:db. Offending files:\n" +
          violations.joinToString("\n") { it.path },
      ) { violations.shouldBeEmpty() }
    }

    it("only :feature:home may depend on another feature module") {
      val violations = files
        .filter { it.path.contains("/feature/") && it.path.contains("/src/") }
        .filterNot { it.path.contains("/feature/home/") }
        .mapNotNull { file ->
          val selfSubs = FEATURE_SUBPACKAGES.filter { sub ->
            file.path.contains("/feature/$sub/") ||
              (sub in DISCOVER_SUBPACKAGES && file.path.contains("/feature/discover/"))
          }
          val crossImports = file.imports.filter { imp ->
            FEATURE_SUBPACKAGES.any { other ->
              other !in selfSubs && imp.name.startsWith("${ROOT}$other.")
            }
          }
          if (crossImports.isEmpty()) null else file to crossImports
        }
      withClue(
        ":feature:home is the only feature that may depend on other features. " +
          " Offending files:\n" +
          violations.joinToString("\n") { (file, imps) ->
            "${file.path} -> ${imps.joinToString { it.name }}"
          },
      ) { violations.shouldBeEmpty() }
    }

    it("only :ui_common and :test_helper:integration may import Material 3") {
      val violations = files
        .filter { file ->
          file.imports.any { imp ->
            imp.name.startsWith("androidx.compose.material3") ||
              imp.name.startsWith("org.jetbrains.compose.material3")
          }
        }
        .filterNot { it.path.contains("/ui_common/src/") }
        .filterNot { it.path.contains("/test_helper/integration/src/") }
      withClue(
        "Material 3 is wrapped by the SunsetX components in :ui_common; " +
          ":test_helper:integration is allowed only so screenshots can disable ripples. " +
          "Use or add a SunsetX wrapper in :ui_common instead. Offending files:\n" +
          violations.joinToString("\n") { it.path },
      ) { violations.shouldBeEmpty() }
    }

    it("only :feature:auth may import androidx.browser") {
      val violations = files
        .filter { file -> file.imports.any { imp -> imp.name.startsWith("androidx.browser") } }
        .filterNot { it.path.contains("/feature/auth/") }
      withClue(
        ":feature:auth is the only module allowed to import androidx.browser (Auth Tab / Custom Tabs). Offending files:\n" +
          violations.joinToString("\n") { it.path },
      ) { violations.shouldBeEmpty() }
    }
    it("only :ui_common may import Coil's Compose API or declare raw colors and text styles") {
      val violations = files
        .filter { it.path.isProductionSourcePath() }
        .filterNot { it.path.contains("/ui_common/src/") }
        .filter { file ->
          file.imports.any { imp ->
            imp.name.startsWith("coil3.compose") ||
              imp.name.matches(Regex("""com\.mataku\.scrobscrob\.ui_common\.style\.(DarkColor|LightColor|LastFmDarkColor)\b.*"""))
          } ||
            file.text.contains("Color(0x") ||
            file.text.contains("TextStyle(")
        }
      withClue(
        "Images go through the :ui_common artwork composables, colors through " +
          "LocalAppTheme.current.<role>Color() (never a theme's raw palette object) and text through " +
          "SunsetTextStyle; add a missing role, style or wrapper to :ui_common. Offending files:\n" +
          violations.joinToString("\n") { it.path },
      ) { violations.shouldBeEmpty() }
    }
  }
})
