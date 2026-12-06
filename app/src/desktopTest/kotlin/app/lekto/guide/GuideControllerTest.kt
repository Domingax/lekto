package app.lekto.guide

import app.lekto.LocalChanges
import app.lekto.core.CefrLevel
import app.lekto.core.MasteryLevel
import app.lekto.core.text.WordKey
import app.lekto.core.text.WordToken
import app.lekto.core.vault.DeviceId
import app.lekto.core.vault.JsonVaultStore
import app.lekto.core.vocabulary.VaultVocabulary
import app.lekto.reader.MasteryController
import app.lekto.reader.WordTap
import app.lekto.testkit.FlakyVaultFileSystem
import app.lekto.testkit.InMemoryReaderLevels
import app.lekto.testkit.InMemoryTombstoneStore
import app.lekto.testkit.WhitespaceTextSegmenter
import app.lekto.testkit.deterministicSeams
import app.lekto.testkit.guideSample
import app.lekto.testkit.inMemoryVocabulary
import app.lekto.testkit.testOfferedLanguage
import app.lekto.vocabulary.VocabularyController
import app.lekto.vocabulary.VocabularyWriter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The guide's flow (issue #277): the language answer materialises the sample and
 * starts the download; the page's two beats advance; the tap opens the real sheet
 * and a level saves the word; the band writes the **Reader level** through the
 * Languages surface's own action. A sheet closed without choosing writes nothing.
 */
@Suppress("TooManyFunctions") // One behaviour per flow step; splitting the flow would hide it.
@OptIn(ExperimentalCoroutinesApi::class)
class GuideControllerTest {

    private val vocabulary = inMemoryVocabulary()
    private val levels = InMemoryReaderLevels()
    private val mastery = MasteryController(
        VocabularyController(vocabulary, LocalChanges()),
        levels,
        { null },
        LocalChanges(),
    )
    private val writer = VocabularyWriter(mastery, UnconfinedTestDispatcher())
    private val materialised = mutableListOf<String>()
    private val downloads = mutableListOf<String>()
    private val languages = listOf(testOfferedLanguage("en"), testOfferedLanguage("fr"))

    private fun controller(
        languages: List<app.lekto.core.language.OfferedLanguage> = this.languages,
        writer: VocabularyWriter = this.writer,
    ): GuideController = GuideController(
        languages = languages,
        sampleOf = { language -> guideSample(language).takeIf { it.language == language } },
        materialise = { language -> materialised += language },
        startDownload = { language -> downloads += language },
        mastery = mastery,
        writer = writer,
        segmenter = WhitespaceTextSegmenter(),
        translationLanguage = { "fr" },
    )

    private fun GuideController.answer(language: String) {
        selectLanguage(language)
        advance()
    }

    /** A tap on [surface] in the sample's first paragraph, keyed as the reader's tokeniser keys it. */
    private fun tap(surface: String): WordTap {
        val paragraph = guideSample().paragraphs.first()
        val start = paragraph.indexOf(surface)
        return WordTap(
            token = WordToken(surface, start, start + surface.length, WordKey("en", surface)),
            contextSentence = paragraph,
        )
    }

    @Test
    fun twoLanguagesOpenOnTheQuestion() {
        val guide = controller()

        assertEquals(GuideStage.LANGUAGE, guide.state.stage)
        assertNull(guide.state.sample)
        assertNull(guide.state.selectedLanguage, "the question has no default answer")
    }

    @Test
    fun selectingALanguageChoosesItWithoutAdvancing() {
        val guide = controller()

        guide.selectLanguage("en")

        assertEquals(GuideStage.LANGUAGE, guide.state.stage)
        assertEquals("en", guide.state.selectedLanguage)
        assertNull(guide.state.sample, "the page waits for Continue")
        assertTrue(materialised.isEmpty(), "a selection writes no sample")
        assertEquals(listOf("en"), downloads, "the selection starts the background download")
    }

    @Test
    fun continuingFromTheQuestionMaterialisesTheChosenLanguage() {
        val guide = controller()
        guide.selectLanguage("en")

        guide.advance()

        assertEquals(listOf("en"), materialised)
        assertEquals(GuideStage.PAGE, guide.state.stage)
        assertEquals("en", guide.state.sample?.language)
        assertTrue(guide.state.plain, "the first beat has no colour")
    }

    @Test
    fun continuingWithoutAChoiceStaysOnTheQuestion() {
        val guide = controller()

        guide.advance()

        assertEquals(GuideStage.LANGUAGE, guide.state.stage)
        assertTrue(materialised.isEmpty())
    }

    @Test
    fun theLanguageAnswerMaterialisesTheSampleAndOpensThePage() {
        val guide = controller()

        guide.answer("en")

        assertEquals(listOf("en"), materialised)
        assertEquals(GuideStage.PAGE, guide.state.stage)
        assertEquals("en", guide.state.sample?.language)
        assertTrue(guide.state.plain, "the first beat has no colour")
    }

    @Test
    fun thePageAdvanceRevealsTheColoursThenTheTap() {
        val guide = controller()
        guide.answer("en")

        guide.advance()
        assertFalse(guide.state.plain, "the second beat is the same paragraph coloured")

        guide.advance()
        assertEquals(GuideStage.TAP, guide.state.stage)
        assertFalse(guide.state.lookupOpen, "the sheet opens on the reader's tap, not on arrival")
        assertNull(guide.state.tapped)
    }

    @Test
    fun aTapOpensTheSheetForThatWord() {
        val guide = controller()
        guide.answer("en")
        guide.advance()
        guide.advance()

        guide.tapWord(tap("calm"))

        assertTrue(guide.state.lookupOpen)
        assertEquals("calm", guide.state.tapped?.surface)
    }

    @Test
    fun aTapOnAWordWithNoMeaningOpensNothing() {
        val guide = controller()
        guide.answer("en")
        guide.advance()
        guide.advance()

        guide.tapWord(tap("his"))

        assertFalse(guide.state.lookupOpen, "a word the glossary does not answer is not a door")
        assertNull(guide.state.tapped)
    }

    @Test
    fun savingTheTappedWordRecoloursThatWord() = runTest {
        val guide = controller()
        guide.answer("en")
        guide.advance()
        guide.advance()
        guide.tapWord(tap("calm"))

        guide.save(MasteryLevel.LEARNED)

        assertEquals(app.lekto.core.text.WordKey("en", "calm"), guide.state.savedEntry?.key)
        assertEquals(MasteryLevel.LEARNED, guide.state.savedEntry?.mastery)
        assertEquals(
            MasteryLevel.LEARNED,
            vocabulary.entryFor(app.lekto.core.text.WordKey("en", "calm"))?.mastery,
        )
    }

    @Test
    fun aLevelSavesTheWordAndStatesIt() = runTest {
        val guide = controller()
        guide.answer("en")
        guide.advance()
        guide.advance()

        guide.save(MasteryLevel.FAMILIAR)

        assertEquals(MasteryLevel.FAMILIAR, guide.state.savedEntry?.mastery)
        assertFalse(guide.state.saveFailed)
        assertEquals(
            MasteryLevel.FAMILIAR,
            vocabulary.entryFor(app.lekto.core.text.WordKey("en", "fisherman"))?.mastery,
        )
    }

    @Test
    fun theTapStatesAWordThatWasAlreadySaved() {
        val key = app.lekto.core.text.WordKey("en", "fisherman")
        vocabulary.save(
            app.lekto.core.vocabulary.VocabularyEntry(
                key = key,
                surface = "fisherman",
                translation = "pêcheur",
                contextSentence = null,
                mastery = MasteryLevel.LEARNED,
            ),
        )
        mastery.refresh()
        val guide = controller()
        guide.answer("en")

        guide.advance()
        guide.advance()

        assertEquals(MasteryLevel.LEARNED, guide.state.savedEntry?.mastery)
        assertEquals(key, guide.state.savedEntry?.key, "the sheet states the word it is showing")
    }

    @Test
    fun aRefusedWriteStatesTheFailureAndLeavesTheWordUnsaved() = runTest {
        val files = FlakyVaultFileSystem().apply { failOn = { path -> path.startsWith("vocabulary/") } }
        val failing = VaultVocabulary(
            JsonVaultStore(files),
            InMemoryTombstoneStore(),
            deterministicSeams(),
            DeviceId("device-a"),
        )
        val failingMastery = MasteryController(
            VocabularyController(failing, LocalChanges()),
            levels,
            { null },
            LocalChanges(),
        )
        val guide = controller(writer = VocabularyWriter(failingMastery, UnconfinedTestDispatcher()))
        guide.answer("en")
        guide.advance()
        guide.advance()

        val landed = guide.save(MasteryLevel.FAMILIAR)

        assertFalse(landed)
        assertTrue(guide.state.saveFailed)
        assertNull(guide.state.savedEntry)
        assertTrue(failing.all().isEmpty(), "the refused write must not leave an entry")
    }

    @Test
    fun theSaveWaitsForTheInjectedDispatcher() = runTest {
        val guide = controller(writer = VocabularyWriter(mastery, StandardTestDispatcher(testScheduler)))
        guide.answer("en")
        guide.advance()
        guide.advance()

        launch(UnconfinedTestDispatcher(testScheduler)) { guide.save(MasteryLevel.FAMILIAR) }

        assertNull(guide.state.savedEntry, "the Guide states nothing before the write lands")
        advanceUntilIdle()
        assertNotNull(guide.state.savedEntry)
    }

    @Test
    fun closingTheSheetWithoutChoosingWritesNothing() {
        val guide = controller()
        guide.answer("en")
        guide.advance()
        guide.advance()
        guide.tapWord(tap("calm"))

        guide.dismissLookup()

        assertFalse(guide.state.lookupOpen)
        assertNull(guide.state.savedEntry)
        assertTrue(vocabulary.all().isEmpty(), "dismissing the sheet is not a save")
    }

    @Test
    fun theBandWritesThroughTheLanguagesAction() {
        val guide = controller()
        guide.answer("en")
        guide.advance()
        guide.advance()
        guide.dismissLookup()
        guide.advance()

        assertEquals(GuideStage.LEVEL, guide.state.stage)
        guide.chooseBand(CefrLevel.C1)

        assertEquals(CefrLevel.C1, guide.state.band)
        assertEquals(CefrLevel.C1, levels.levelFor("en"), "the level is the stored fact")
    }

    @Test
    fun a1IsTheStandingBandAndNothingIsWrittenUntilTheEnd() {
        val guide = controller()
        guide.answer("en")
        guide.advance()
        guide.advance()
        guide.dismissLookup()
        guide.advance()

        assertEquals(GuideStage.LEVEL, guide.state.stage)
        assertEquals(GUIDE_DEFAULT_BAND, guide.state.band, "the page colours at the standing band")
        assertEquals(GUIDE_DEFAULT_BAND, guide.state.chosenBand, "A1 carries the selected treatment from entry")
        assertNull(levels.levelFor("en"), "the standing choice is written by Start reading, not on arrival")

        guide.chooseBand(CefrLevel.C1)

        assertEquals(CefrLevel.C1, guide.state.chosenBand)
    }

    @Test
    fun startingToReadWritesTheStandingBand() {
        val guide = controller()
        guide.answer("en")
        guide.advance()
        guide.advance()
        guide.dismissLookup()
        guide.advance()

        guide.startReading()

        assertEquals(CefrLevel.A1, levels.levelFor("en"), "Start reading writes the standing A1")
    }

    @Test
    fun startingToReadWritesTheTappedBandInstead() {
        val guide = controller()
        guide.answer("en")
        guide.advance()
        guide.advance()
        guide.dismissLookup()
        guide.advance()
        guide.chooseBand(CefrLevel.B2)

        guide.startReading()

        assertEquals(CefrLevel.B2, levels.levelFor("en"), "a tapped band supersedes the standing A1")
    }

    @Test
    fun theLeftArrowWalksBackToTheQuestion() {
        val guide = controller()
        guide.answer("en")
        guide.advance()
        guide.advance()

        guide.back()
        assertEquals(GuideStage.PAGE, guide.state.stage)
        assertFalse(guide.state.plain)

        guide.back()
        assertTrue(guide.state.plain)

        guide.back()
        assertEquals(GuideStage.LANGUAGE, guide.state.stage)
    }

    @Test
    fun aRelaunchMidGuideStartsOverOnTheQuestion() {
        val guide = controller()
        guide.answer("en")
        guide.advance()

        val relaunch = controller()

        assertEquals(GuideStage.LANGUAGE, relaunch.state.stage, "the document records completion only")
        assertNull(relaunch.state.selectedLanguage, "a relaunch asks the question again")
    }

    @Test
    fun aReplayAsksTheLanguageQuestionAgain() {
        val guide = controller()
        guide.answer("en")

        guide.restart()

        assertEquals(GuideStage.LANGUAGE, guide.state.stage)
        assertNull(guide.state.selectedLanguage)
        assertNull(guide.state.sample)
    }

    @Test
    fun theReplayAnswerGoesThroughTheMaterialisingSeamAgain() {
        val guide = controller()
        guide.answer("en")

        guide.restart()
        guide.answer("fr")

        assertEquals(
            listOf("en", "fr"),
            materialised,
            "the answer re-runs the materialisation that replaces the sample",
        )
    }

    @Test
    fun oneLanguageSkipsTheQuestionAndNamesItsPage() {
        val guide = controller(listOf(testOfferedLanguage("fr")))

        assertEquals(GuideStage.PAGE, guide.state.stage)
        assertEquals("fr", guide.state.sample?.language)
        assertEquals(listOf("fr"), materialised, "a single-language build materialises its sample at once")
    }
}
