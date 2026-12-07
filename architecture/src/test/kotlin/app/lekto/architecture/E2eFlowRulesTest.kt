package app.lekto.architecture

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe

/**
 * The four facts [E2eFlowRules] pins, each against a repository that breaks it
 * (ticket #9: a deliberate violation fails the suite). The fixtures are values,
 * so a broken flow never has to exist on disk to be caught.
 */
class E2eFlowRulesTest :
    FunSpec({

        test("a conforming flow has no violations") {
            E2eFlowRules.check(repository(flows = mapOf(FLOW to conformingFlow()))) shouldBe emptyList()
        }

        test("a flow outside the two trees is a violation") {
            val repository = repository(flows = mapOf("e2e/loose.yaml" to conformingFlow()))

            rules(repository) shouldContain Rules.E2E_FLOW_PLACEMENT
        }

        test("a flow file name that is not kebab-case is a violation") {
            val repository = repository(flows = mapOf("e2e/flows/FirstRun.yaml" to conformingFlow()))

            rules(repository) shouldContain Rules.E2E_FLOW_PLACEMENT
        }

        test("a top-level flow without tags is a violation") {
            val untagged = conformingFlow().replace("tags:\n  - core\n", "")

            rules(repository(flows = mapOf(FLOW to untagged))) shouldContain Rules.E2E_FLOW_HEADER
        }

        test("a top-level flow naming another app is a violation") {
            val other = conformingFlow().replace("appId: app.lekto", "appId: app.other")

            rules(repository(flows = mapOf(FLOW to other))) shouldContain Rules.E2E_FLOW_HEADER
        }

        test("a subflow must not declare tags, so no tag can run it as a test") {
            val tagged = "appId: app.lekto\ntags:\n  - core\n---\n- tapOn:\n    id: \"library-title\"\n"

            rules(repository(flows = mapOf("e2e/subflows/given-library.yaml" to tagged))) shouldContain
                Rules.E2E_FLOW_HEADER
        }

        test("a subflow without tags conforms") {
            val subflow = "appId: app.lekto\n---\n- tapOn:\n    id: \"library-title\"\n"

            E2eFlowRules.check(repository(flows = mapOf("e2e/subflows/given-library.yaml" to subflow))) shouldBe
                emptyList()
        }

        test("a visible-text selector is a violation") {
            val flow = conformingFlow().replace("- tapOn:\n    id: \"library-title\"", "- tapOn: \"Library\"")

            rules(repository(flows = mapOf(FLOW to flow))) shouldContain Rules.E2E_STRING_SELECTOR
        }

        test("a visible-text selector in the map form is a violation") {
            val flow = conformingFlow().replace(
                "- tapOn:\n    id: \"library-title\"",
                "- tapOn:\n    text: \"Library\"",
            )

            rules(repository(flows = mapOf(FLOW to flow))) shouldContain Rules.E2E_STRING_SELECTOR
        }

        test("a visible-text selector under a reason is the one exception") {
            val flow = conformingFlow().replace(
                "- tapOn:\n    id: \"library-title\"",
                "# text: the app language is the subject of this flow\n- tapOn: \"Library\"",
            )

            rules(repository(flows = mapOf(FLOW to flow))) shouldNotContain Rules.E2E_STRING_SELECTOR
        }

        test("a comment that states no reason is not an exception") {
            val flow = conformingFlow().replace(
                "- tapOn:\n    id: \"library-title\"",
                "# text:\n- tapOn: \"Library\"",
            )

            rules(repository(flows = mapOf(FLOW to flow))) shouldContain Rules.E2E_STRING_SELECTOR
        }

        test("a scratch flow is an instrument and is not policed") {
            val scratch = "appId: app.lekto\n---\n- tapOn: \"Library\"\n"

            E2eFlowRules.check(repository(flows = mapOf("e2e/spike/repro.yaml" to scratch))) shouldBe emptyList()
        }

        test("an id no _TAG constant publishes is a violation") {
            val flow = conformingFlow().replace("library-title", "library-titel")

            rules(repository(flows = mapOf(FLOW to flow))) shouldContain Rules.E2E_UNKNOWN_TAG
        }

        test("a platform resource id belongs to another app and is not ours to publish") {
            val flow = conformingFlow().replace(
                "- tapOn:\n    id: \"library-title\"",
                "- tapOn:\n    id: \"com.android.documentsui:id/searchbar_title\"",
            )

            rules(repository(flows = mapOf(FLOW to flow))) shouldNotContain Rules.E2E_UNKNOWN_TAG
        }

        test("an id a screen builds from a documented prefix conforms") {
            val flow = conformingFlow().replace("library-title", "shell-section-vocabulary")

            rules(repository(flows = mapOf(FLOW to flow))) shouldNotContain Rules.E2E_UNKNOWN_TAG
        }

        test("only the app's production sources publish tags") {
            val testOnly = KotlinSource(
                path = "app/src/androidUnitTest/kotlin/app/lekto/FixtureTest.kt",
                module = Modules.APP,
                sourceSet = "androidUnitTest",
                packageName = "app.lekto",
                imports = emptyList(),
                text = "const val FIXTURE_TAG: String = \"fixture-only\"",
            )
            val flow = conformingFlow().replace("library-title", "fixture-only")

            rules(repository(flows = mapOf(FLOW to flow), sources = listOf(testOnly))) shouldContain
                Rules.E2E_UNKNOWN_TAG
        }
    }) {
    companion object {
        private const val FLOW = "e2e/flows/first-run.yaml"

        private fun conformingFlow(): String = """
            appId: app.lekto
            tags:
              - core
            ---
            - tapOn:
                id: "library-title"
        """.trimIndent() + "\n"

        private fun repository(
            flows: Map<String, String>,
            sources: List<KotlinSource> = listOf(appTagSource()),
            buildFiles: Map<String, String> = mapOf(Modules.APP to APP_BUILD_FILE),
        ): Repository = Repository(
            modules = emptyList(),
            sources = sources,
            buildFiles = buildFiles,
            textFiles = flows,
        )

        private fun appTagSource(): KotlinSource = KotlinSource(
            path = "app/src/commonMain/kotlin/app/lekto/library/LibraryScreen.kt",
            module = Modules.APP,
            sourceSet = "commonMain",
            packageName = "app.lekto.library",
            imports = emptyList(),
            text = "internal const val LIBRARY_TITLE_TAG: String = \"library-title\"",
        )

        private fun rules(repository: Repository): List<String> =
            E2eFlowRules.check(repository).map { violation -> violation.rule }

        private const val APP_BUILD_FILE = "android {\n    defaultConfig { applicationId = \"app.lekto\" }\n}"
    }
}
