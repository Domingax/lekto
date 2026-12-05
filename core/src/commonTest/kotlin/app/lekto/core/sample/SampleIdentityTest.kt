package app.lekto.core.sample

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

/**
 * The reserved identity a **Sample book** carries (issue #387): the `sample:`
 * prefix is what makes an id the sample's, whether or not this device holds the
 * file. The seam routes on that identity, so a corrupt or dismissed sample can
 * never be mistaken for a vault book.
 */
class SampleIdentityTest :
    FunSpec({

        test("an id carrying the sample prefix belongs to the sample") {
            Sample.isIdentity("sample:fr") shouldBe true
            Sample.isIdentity("sample:") shouldBe true
            Sample.isIdentity("b1") shouldBe false
            Sample.isIdentity("Sample:fr") shouldBe false
        }

        test("the language is what follows the prefix, and absent otherwise") {
            Sample.languageOf("sample:fr") shouldBe "fr"
            Sample.languageOf("sample:") shouldBe null
            Sample.languageOf("b1") shouldBe null
        }
    })
