package app.lekto.architecture

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

/**
 * The root-only rule for the platform's bundle (issue #392; ADR-0063): a screen
 * package may not name `AppEnvironment`. Each fixture is a deliberate break the
 * rule must catch, so weakening it turns a test red.
 */
class AppEnvironmentRulesTest :
    FunSpec({

        test("the composition root may name the environment") {
            AppEnvironmentRules.check(
                repository(source("app/src/commonMain/kotlin/app/lekto/App.kt", "app.lekto")),
            ) shouldBe
                emptyList()
        }

        test("the platform package may name the environment") {
            val environment = source(
                path = "app/src/commonMain/kotlin/app/lekto/platform/AppEnvironment.kt",
                packageName = "app.lekto.platform",
            )

            AppEnvironmentRules.check(repository(environment)) shouldBe emptyList()
        }

        test("a screen package may not name the environment") {
            val screen = source(
                path = "app/src/commonMain/kotlin/app/lekto/library/LibraryDestination.kt",
                packageName = "app.lekto.library",
            )

            val violation = AppEnvironmentRules.check(repository(screen)).single()

            violation.rule shouldBe Rules.APP_ENVIRONMENT
            violation.detail shouldBe
                "names AppEnvironment; a screen takes the services it consumes (ADR-0063)"
        }

        test("a fully-qualified use without an import is still a name") {
            val screen = KotlinSource(
                path = "app/src/commonMain/kotlin/app/lekto/library/LibraryDestination.kt",
                module = Modules.APP,
                sourceSet = "commonMain",
                packageName = "app.lekto.library",
                imports = emptyList(),
                text = "fun probe(environment: app.lekto.platform.AppEnvironment) = Unit",
            )

            AppEnvironmentRules.check(repository(screen)).single().rule shouldBe Rules.APP_ENVIRONMENT
        }

        test("a star import of the platform package is a name") {
            val screen = KotlinSource(
                path = "app/src/commonMain/kotlin/app/lekto/reader/ReaderDestination.kt",
                module = Modules.APP,
                sourceSet = "commonMain",
                packageName = "app.lekto.reader",
                imports = listOf("app.lekto.platform.*"),
            )

            AppEnvironmentRules.check(repository(screen)).single().rule shouldBe Rules.APP_ENVIRONMENT
        }

        test("a test source may build an environment") {
            val test = KotlinSource(
                path = "app/src/desktopTest/kotlin/app/lekto/AppSemanticsTest.kt",
                module = Modules.APP,
                sourceSet = "desktopTest",
                packageName = "app.lekto",
                imports = listOf(ENVIRONMENT),
            )

            AppEnvironmentRules.check(repository(test)) shouldBe emptyList()
        }
    })

private const val ENVIRONMENT = "app.lekto.platform.AppEnvironment"

private fun repository(vararg sources: KotlinSource): Repository =
    Repository(modules = emptyList(), sources = sources.toList())

private fun source(path: String, packageName: String): KotlinSource = KotlinSource(
    path = path,
    module = Modules.APP,
    sourceSet = "commonMain",
    packageName = packageName,
    imports = listOf(ENVIRONMENT),
)
