package app.lekto.architecture

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

/**
 * The one-mapping rule (ADR-0065): a core failure reaches copy through its typed
 * mapping, and no other production source indexes a `CORE_*` key. Each fixture is
 * a deliberate break the rule must catch, so weakening it turns a test red.
 */
class FailureKeyRulesTest :
    FunSpec({

        test("the mapping may name a CORE_* key") {
            val mapping = source(
                path = "app/src/commonMain/kotlin/app/lekto/text/FailureKey.kt",
                text = "fun LlmFailure.textKey() = TextKey.CORE_LLM_REJECTED_KEY",
            )

            FailureKeyRules.check(repository(mapping)) shouldBe emptyList()
        }

        test("a text table may name a CORE_* key") {
            val table = source(
                path = "app/src/commonMain/kotlin/app/lekto/text/EnglishTexts.kt",
                text = "TextKey.CORE_LLM_REJECTED_KEY to \"The provider rejected the API key.\"",
            )

            FailureKeyRules.check(repository(table)) shouldBe emptyList()
        }

        test("another production source may not index a CORE_* key") {
            val source = appSource("val line = texts[TextKey.CORE_LLM_REJECTED_KEY]")

            val violation = FailureKeyRules.check(repository(source)).single()

            violation.rule shouldBe Rules.FAILURE_KEY
            violation.detail shouldBe
                "indexes a CORE_* key; a core failure goes through its typed mapping in FailureKey.kt"
        }

        test("an imported enum entry is no escape hatch") {
            val source = appSource(
                "import app.lekto.text.TextKey.CORE_LLM_REJECTED_KEY\n\nval line = texts[CORE_LLM_REJECTED_KEY]",
            )

            FailureKeyRules.check(repository(source)).single().rule shouldBe Rules.FAILURE_KEY
        }

        test("a key named through valueOf is no escape hatch") {
            val source = appSource("val line = texts[TextKey.valueOf(\"CORE_LLM_REJECTED_KEY\")]")

            FailureKeyRules.check(repository(source)).single().rule shouldBe Rules.FAILURE_KEY
        }

        test("a test source is not production") {
            val source = source(
                path = "app/src/desktopTest/kotlin/app/lekto/ProbeTest.kt",
                sourceSet = "desktopTest",
                text = "val line = texts[TextKey.CORE_LLM_REJECTED_KEY]",
            )

            FailureKeyRules.check(repository(source)) shouldBe emptyList()
        }

        test("a comment naming a CORE_* key does not trip the rule") {
            val source = appSource("// TextKey.CORE_LLM_REJECTED_KEY is indexed by the mapping")

            FailureKeyRules.check(repository(source)) shouldBe emptyList()
        }
    })

private fun repository(vararg sources: KotlinSource): Repository =
    Repository(modules = emptyList(), sources = sources.toList())

private fun appSource(text: String): KotlinSource = source(
    path = "app/src/commonMain/kotlin/app/lekto/Preview.kt",
    text = text,
)

private fun source(path: String, text: String, sourceSet: String = "commonMain"): KotlinSource = KotlinSource(
    path = path,
    module = Modules.APP,
    sourceSet = sourceSet,
    packageName = "app.lekto",
    imports = emptyList(),
    text = text,
)
