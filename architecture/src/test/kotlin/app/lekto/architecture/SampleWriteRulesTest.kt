package app.lekto.architecture

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

/**
 * The one-sample-write rule (issue #408): a production source outside
 * `SampleWriter` may not call `Library.materialise`. Each fixture is a
 * deliberate break the rule must catch, so weakening it turns a test red.
 */
class SampleWriteRulesTest :
    FunSpec({

        test("the funnel may materialise the sample") {
            val funnel = source(
                path = "app/src/commonMain/kotlin/app/lekto/library/SampleWriter.kt",
                packageName = "app.lekto.library",
                text = "fun materialise(language: String) = library.materialise(language)",
            )

            SampleWriteRules.check(repository(funnel)) shouldBe emptyList()
        }

        test("another production source may not materialise the sample") {
            val source = appSource("fun materialise(language: String) = environment.library.materialise(language)")

            val violation = SampleWriteRules.check(repository(source)).single()

            violation.rule shouldBe Rules.SAMPLE_WRITE_FUNNEL
            violation.detail shouldBe "calls Library.materialise; every sample write goes through SampleWriter"
        }

        test("a test source is not production") {
            val source = source(
                path = "app/src/desktopTest/kotlin/app/lekto/ProbeTest.kt",
                sourceSet = "desktopTest",
                packageName = "app.lekto",
                text = "fun probe() = library.materialise(\"en\")",
            )

            SampleWriteRules.check(repository(source)) shouldBe emptyList()
        }

        test("a comment naming the call does not trip the rule") {
            val source = appSource("// library.materialise(\"en\")")

            SampleWriteRules.check(repository(source)) shouldBe emptyList()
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
