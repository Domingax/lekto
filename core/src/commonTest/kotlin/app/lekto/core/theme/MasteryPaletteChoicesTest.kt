package app.lekto.core.theme

import app.lekto.core.MasteryLevel
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

/**
 * The reader's own **Mastery palette** colours (ADR-0068): a choice belongs to
 * one level on one paper, an untouched level has no choice at all, and **Known**
 * — normal text — can never carry one. The store tests prove the document; these
 * prove the value the document holds.
 */
class MasteryPaletteChoicesTest :
    FunSpec({

        test("a fresh palette has no choices, so every level keeps its Default ramp") {
            val choices = MasteryPaletteChoices.None

            choices.isEmpty shouldBe true
            MasteryLevel.entries.forEach { level ->
                AppTheme.entries.forEach { theme -> choices.colourOf(theme, level) shouldBe null }
            }
        }

        test("a choice belongs to its own level and paper") {
            val choices = MasteryPaletteChoices.None.choosing(AppTheme.LIGHT, MasteryLevel.UNKNOWN, "#123456")

            choices.colourOf(AppTheme.LIGHT, MasteryLevel.UNKNOWN) shouldBe "#123456"
            choices.colourOf(AppTheme.DARK, MasteryLevel.UNKNOWN) shouldBe null
            choices.colourOf(AppTheme.LIGHT, MasteryLevel.RECOGNIZED) shouldBe null
            choices.isEmpty shouldBe false
        }

        test("papers do not contaminate each other") {
            val choices = MasteryPaletteChoices.None
                .choosing(AppTheme.LIGHT, MasteryLevel.UNKNOWN, "#111111")
                .choosing(AppTheme.DARK, MasteryLevel.UNKNOWN, "#222222")
                .choosing(AppTheme.SEPIA, MasteryLevel.UNKNOWN, "#333333")

            choices.colourOf(AppTheme.LIGHT, MasteryLevel.UNKNOWN) shouldBe "#111111"
            choices.colourOf(AppTheme.DARK, MasteryLevel.UNKNOWN) shouldBe "#222222"
            choices.colourOf(AppTheme.SEPIA, MasteryLevel.UNKNOWN) shouldBe "#333333"
        }

        test("Known stays colourless: a choice for it is refused") {
            val choices = MasteryPaletteChoices.None.choosing(AppTheme.LIGHT, MasteryLevel.KNOWN, "#123456")

            choices.isEmpty shouldBe true
            choices.colourOf(AppTheme.LIGHT, MasteryLevel.KNOWN) shouldBe null
        }

        test("resetting a level clears only that level") {
            val choices = MasteryPaletteChoices.None
                .choosing(AppTheme.LIGHT, MasteryLevel.UNKNOWN, "#111111")
                .choosing(AppTheme.LIGHT, MasteryLevel.FAMILIAR, "#222222")
                .resetting(AppTheme.LIGHT, MasteryLevel.UNKNOWN)

            choices.colourOf(AppTheme.LIGHT, MasteryLevel.UNKNOWN) shouldBe null
            choices.colourOf(AppTheme.LIGHT, MasteryLevel.FAMILIAR) shouldBe "#222222"
        }

        test("resetting a paper clears only that paper") {
            val choices = MasteryPaletteChoices.None
                .choosing(AppTheme.LIGHT, MasteryLevel.UNKNOWN, "#111111")
                .choosing(AppTheme.DARK, MasteryLevel.UNKNOWN, "#222222")
                .resetting(AppTheme.LIGHT)

            choices.colourOf(AppTheme.LIGHT, MasteryLevel.UNKNOWN) shouldBe null
            choices.colourOf(AppTheme.DARK, MasteryLevel.UNKNOWN) shouldBe "#222222"
        }

        test("resetting a paper with no choices keeps the palette unchanged") {
            MasteryPaletteChoices.None.resetting(AppTheme.LIGHT) shouldBe MasteryPaletteChoices.None
        }

        test("copying a paper's choices replaces the choices on the other papers") {
            val choices = MasteryPaletteChoices.None
                .choosing(AppTheme.LIGHT, MasteryLevel.UNKNOWN, "#111111")
                .choosing(AppTheme.LIGHT, MasteryLevel.LEARNED, "#333333")
                .choosing(AppTheme.DARK, MasteryLevel.UNKNOWN, "#222222")
                .copyToOtherPapers(AppTheme.LIGHT)

            choices.colourOf(AppTheme.LIGHT, MasteryLevel.UNKNOWN) shouldBe "#111111"
            choices.colourOf(AppTheme.LIGHT, MasteryLevel.LEARNED) shouldBe "#333333"
            listOf(AppTheme.DARK, AppTheme.SEPIA).forEach { other ->
                choices.colourOf(other, MasteryLevel.UNKNOWN) shouldBe "#111111"
                choices.colourOf(other, MasteryLevel.LEARNED) shouldBe "#333333"
            }
            choices.colourOf(AppTheme.DARK, MasteryLevel.FAMILIAR) shouldBe null
            // System is the platform's choice, never a paper a level can be stored against.
            choices.colourOf(AppTheme.SYSTEM, MasteryLevel.UNKNOWN) shouldBe null
        }

        test("a stored colour is canonicalised on read and on write") {
            val chosen = MasteryPaletteChoices.None.choosing(AppTheme.LIGHT, MasteryLevel.UNKNOWN, "#abcdef")
            val stored = MasteryPaperChoices(unknown = "#0a0b0c")

            chosen.colourOf(AppTheme.LIGHT, MasteryLevel.UNKNOWN) shouldBe "#ABCDEF"
            stored.colourOf(MasteryLevel.UNKNOWN) shouldBe "#0A0B0C"
        }

        test("an unreadable stored colour reads as no choice") {
            val paper = MasteryPaperChoices(unknown = "not-a-colour", recognized = "#12345678")

            paper.colourOf(MasteryLevel.UNKNOWN) shouldBe null
            paper.colourOf(MasteryLevel.RECOGNIZED) shouldBe null
            paper.isEmpty shouldBe true
        }

        test("copying a paper with no choices copies nothing") {
            val choices = MasteryPaletteChoices.None
                .choosing(AppTheme.DARK, MasteryLevel.UNKNOWN, "#222222")

            choices.copyToOtherPapers(AppTheme.LIGHT) shouldBe choices
        }

        test("copying carries only the reader's choices, not the untouched levels") {
            val choices = MasteryPaletteChoices.None
                .choosing(AppTheme.LIGHT, MasteryLevel.FAMILIAR, "#444444")
                .copyToOtherPapers(AppTheme.LIGHT)

            choices.colourOf(AppTheme.DARK, MasteryLevel.FAMILIAR) shouldBe "#444444"
            choices.colourOf(AppTheme.DARK, MasteryLevel.UNKNOWN) shouldBe null
            choices.colourOf(AppTheme.SEPIA, MasteryLevel.LEARNED) shouldBe null
        }
    })
