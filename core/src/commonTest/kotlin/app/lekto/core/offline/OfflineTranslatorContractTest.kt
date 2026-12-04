package app.lekto.core.offline

import app.lekto.testkit.FakeOfflineTranslator
import app.lekto.testkit.FakeOfflineTranslatorContract
import app.lekto.testkit.OfflineTranslatorContract
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.string.shouldEndWith
import io.kotest.matchers.string.shouldStartWith

/**
 * The shared [OfflineTranslatorContract] run against the scripted fake: the
 * offline-translator seam's specification, proved with no model file and no
 * engine (spec #367; ticket #369). The adapter that maps the real engine onto
 * this port has its own tests in `integrations/offline-translation`.
 */
class OfflineTranslatorContractTest :
    FunSpec({

        val contract = FakeOfflineTranslatorContract { FakeOfflineTranslator() }

        contract.cases().forEach { case ->
            test(case.name) { case.body() }
        }

        contract.translationCases().forEach { case ->
            test(case.name) { case.body() }
        }

        // The port's own promises, driven through the interface the real adapter
        // also implements.
        val port = OfflineTranslatorContract { FakeOfflineTranslator() }

        port.cases().forEach { case ->
            test("the port: ${case.name}") { case.body() }
        }

        port.translationCases().forEach { case ->
            test("the port: ${case.name}") { case.body() }
        }

        test("the prompt wraps the containing sentence, never a phrase") {
            val sentence = "She sat on the bank and watched the river."
            val prompt = offlineTranslationPrompt(sentence, "French")

            prompt shouldStartWith
                "Translate the following text into French. Note that you should only output the " +
                "translated result without any additional explanation:\n\n"
            prompt shouldEndWith sentence
        }
    })
