package app.lekto.architecture

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

/**
 * The one-save-funnel rule (issue #388): a production source outside
 * `VocabularyWriter` may not build a saved **Vocabulary entry**. Each fixture is
 * a deliberate break the rule must catch, so weakening it turns a test red.
 */
class VocabularySaveRulesTest :
    FunSpec({

        test("the funnel may build a saved entry") {
            val funnel = source(
                path = "app/src/commonMain/kotlin/app/lekto/vocabulary/VocabularyWriter.kt",
                packageName = "app.lekto.vocabulary",
                text = "fun save() = VocabularyEntry.saved(key, surface, null, null, level)",
            )

            VocabularySaveRules.check(repository(funnel)) shouldBe emptyList()
        }

        test("another production source may not build a saved entry") {
            val source = appSource("fun save() = VocabularyEntry.saved(key, surface, null, null, level)")

            val violation = VocabularySaveRules.check(repository(source)).single()

            violation.rule shouldBe Rules.VOCABULARY_SAVE_FUNNEL
            violation.detail shouldBe "calls VocabularyEntry.saved; every save goes through VocabularyWriter"
        }

        test("a test source is not production") {
            val source = source(
                path = "app/src/desktopTest/kotlin/app/lekto/ProbeTest.kt",
                sourceSet = "desktopTest",
                packageName = "app.lekto",
                text = "fun probe() = VocabularyEntry.saved(key, surface, null, null, level)",
            )

            VocabularySaveRules.check(repository(source)) shouldBe emptyList()
        }

        test("a comment naming the funnel does not trip the rule") {
            val source = appSource("// VocabularyEntry.saved(key, surface, null, null, level)")

            VocabularySaveRules.check(repository(source)) shouldBe emptyList()
        }
    })

private fun repository(vararg sources: KotlinSource): Repository =
    Repository(modules = emptyList(), sources = sources.toList())

private fun appSource(text: String): KotlinSource = source(
    path = "app/src/commonMain/kotlin/app/lekto/Preview.kt",
    packageName = "app.lekto",
    text = text,
)

private fun source(path: String, packageName: String, text: String, sourceSet: String = "commonMain"): KotlinSource =
    KotlinSource(
        path = path,
        module = Modules.APP,
        sourceSet = sourceSet,
        packageName = packageName,
        imports = emptyList(),
        text = text,
    )
