package app.lekto.architecture

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe

/**
 * The screen-action convention is text the compiler cannot check (issue #391;
 * docs/development.md, "Naming and placement"): a settings screen's type is
 * named after it, declared beside it, and passed with no default. Each fixture
 * is a deliberate break the rule must catch, so weakening the rule turns a test
 * red.
 */
class ScreenActionRulesTest :
    FunSpec({

        test("a settings screen takes its own actions type without a default") {
            val source = settingsSource(
                "data class VaultSettingsActions()\n" +
                    "fun VaultSettingsScreen(actions: VaultSettingsActions) {}",
            )

            ScreenActionRules.check(repository(source)) shouldBe emptyList()
        }

        test("a settings screen taking another screen's actions is a violation") {
            val source = settingsSource(
                "data class VaultSettingsActions()\n" +
                    "data class SettingsActions()\n" +
                    "fun VaultSettingsScreen(actions: SettingsActions) {}",
            )

            val violation = ScreenActionRules.check(repository(source)).single()

            violation.rule shouldBe Rules.SCREEN_ACTIONS
            violation.detail shouldBe
                "VaultSettingsScreen takes SettingsActions; a screen's actions type is VaultSettingsActions"
        }

        test("a settings screen whose actions has a default is a violation") {
            val source = settingsSource(
                "data class VaultSettingsActions()\n" +
                    "fun VaultSettingsScreen(actions: VaultSettingsActions = VaultSettingsActions()) {}",
            )

            ScreenActionRules.check(repository(source)).map { it.rule } shouldContain Rules.SCREEN_ACTIONS
        }

        test("a settings screen whose actions type lives in another package is a violation") {
            val screen = settingsSource("fun VaultSettingsScreen(actions: VaultSettingsActions) {}")
            val declaration = source(
                path = "app/src/commonMain/kotlin/app/lekto/elsewhere/Probe.kt",
                packageName = "app.lekto.elsewhere",
                text = "data class VaultSettingsActions()",
            )

            ScreenActionRules.check(repository(screen, declaration)).map { it.rule } shouldContain Rules.SCREEN_ACTIONS
        }

        test("a screen outside settings may keep its actions default") {
            val source = source(
                path = "app/src/commonMain/kotlin/app/lekto/library/Probe.kt",
                packageName = "app.lekto.library",
                text = "fun LibraryScreen(actions: LibraryActions = LibraryActions()) {}",
            )

            ScreenActionRules.check(repository(source)) shouldBe emptyList()
        }

        test("a screen with no actions parameter is not a violation") {
            val source = settingsSource("fun AttributionScreen(onBack: () -> Unit = {}) {}")

            ScreenActionRules.check(repository(source)) shouldBe emptyList()
        }

        test("a comment naming a default actions bundle does not trip the rule") {
            val source = settingsSource(
                "data class VaultSettingsActions()\n" +
                    "// fun VaultSettingsScreen(actions: VaultSettingsActions = VaultSettingsActions())\n" +
                    "fun VaultSettingsScreen(actions: VaultSettingsActions) {}",
            )

            ScreenActionRules.check(repository(source)) shouldBe emptyList()
        }
    })

private fun repository(vararg sources: KotlinSource): Repository =
    Repository(modules = emptyList(), sources = sources.toList())

private fun settingsSource(text: String): KotlinSource =
    source("app/src/commonMain/kotlin/app/lekto/settings/Probe.kt", "app.lekto.settings", text)

private fun source(path: String, packageName: String, text: String): KotlinSource = KotlinSource(
    path = path,
    module = Modules.APP,
    sourceSet = "commonMain",
    packageName = packageName,
    imports = emptyList(),
    text = text,
)
