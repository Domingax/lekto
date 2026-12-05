@file:Suppress("TooManyFunctions")
// One guide: its frame, the language list, the page's two beats, the tap's sheet and the band list.

package app.lekto.guide

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lekto.core.CefrLevel
import app.lekto.core.MasteryLevel
import app.lekto.core.dictionary.dictionaryShortcuts
import app.lekto.core.language.OfferedLanguage
import app.lekto.core.text.TextSegmenter
import app.lekto.core.text.baseLanguage
import app.lekto.core.vocabulary.VocabularyEntry
import app.lekto.dictionary.Pronunciation
import app.lekto.dictionary.VocabularyPanel
import app.lekto.dictionary.WordLookupActions
import app.lekto.dictionary.WordLookupPanel
import app.lekto.reader.MasteryPalette
import app.lekto.reader.PageSwipe
import app.lekto.reader.ReaderDocument
import app.lekto.reader.WordTap
import app.lekto.reader.readerColor
import app.lekto.reader.readerSwipeInput
import app.lekto.text.AppMessage
import app.lekto.text.AppTexts
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoRadii
import app.lekto.theme.LektoSpacing
import app.lekto.theme.LocalReduceMotion
import app.lekto.theme.MotionPolicy
import app.lekto.theme.contentColorOn
import app.lekto.ui.FilledAction
import app.lekto.ui.LocalAnnouncer
import app.lekto.ui.SelectablePressable
import app.lekto.ui.TextAction
import app.lekto.ui.icons.ChevronLeft
import app.lekto.ui.icons.ChevronRight
import app.lekto.ui.icons.LektoIcons
import app.lekto.ui.inert
import app.lekto.ui.popTransform
import app.lekto.ui.pushTransform
import app.lekto.ui.rowHover

/** The test tag on the guide's current title, so a test can read the screen it is on. */
internal const val GUIDE_TITLE_TAG: String = "guide-title"

/** The test tag on `Skip`, which sits on every guide screen. */
internal const val GUIDE_SKIP_TAG: String = "guide-skip"

/** The test tag on the chevron that returns to the previous screen. */
internal const val GUIDE_BACK_TAG: String = "guide-back"

/** The test tag on the guide's `Continue`, on the question and on the page. */
internal const val GUIDE_CONTINUE_TAG: String = "guide-continue"

/** The test tag on the embedded page block, so a test can tap a word on it. */
internal const val GUIDE_PAGE_TAG: String = "guide-page"

/** The test tag on the embedded page block's text, so a test can read the words it shows. */
internal const val GUIDE_PAGE_TEXT_TAG: String = "guide-page-text"

/** The test tag on the level screen's filled action. */
internal const val GUIDE_START_READING_TAG: String = "guide-start-reading"

/** The test tag on the five step marks, so a test can tell the guide from the shell. */
internal const val GUIDE_STEPS_TAG: String = "guide-steps"

/** The test tag on the language question's scrolling list. */
internal const val GUIDE_LANGUAGE_LIST_TAG: String = "guide-language-list"

/** The test tag on the coloured page's four notes. */
internal const val GUIDE_NOTES_TAG: String = "guide-notes"

/** The test tag on the level screen's page preview card. */
internal const val GUIDE_LEVEL_PREVIEW_TAG: String = "guide-level-preview"

/** The number of marks in the guide's progress row: the four guide screens plus the arrival. */
private const val GUIDE_STEPS = 5

/**
 * The five places the guide's body stands in, in walking order, so a move knows
 * which way the reader is travelling. The page's two beats are two places of
 * their own: the colour arrives as a screen change, not as a redraw in place.
 */
internal enum class GuideStep {
    LANGUAGE,
    PAGE_PLAIN,
    PAGE_COLOURED,
    TAP,
    LEVEL,
}

/** Which place [this] state shows; the guide bar and its marks stay outside the move. */
internal val GuideUiState.step: GuideStep
    get() = when (stage) {
        GuideStage.LANGUAGE -> GuideStep.LANGUAGE
        GuideStage.PAGE -> if (plain) GuideStep.PAGE_PLAIN else GuideStep.PAGE_COLOURED
        GuideStage.TAP -> GuideStep.TAP
        GuideStage.LEVEL -> GuideStep.LEVEL
    }

/**
 * The gap between a beat's heading and the block it introduces (issue #277's third
 * review): a screen title and the thing it demonstrates are one pair, so the step is
 * the panel's, not a screen's whole block gap.
 */
private val HeadingBlockGap: Dp = LektoSpacing.InsidePanel

/**
 * The gap between the page and the notes under it: the notes explain the page, so
 * they stay compact and read as its caption rather than a new block.
 */
private val NoteGap: Dp = LektoSpacing.BetweenRows

/**
 * The gap between a beat's content and the way forward it offers, so the action
 * never floats on a dead zone nor touches the block above it.
 */
private val ActionGap: Dp = LektoSpacing.InsidePanel

/** The test tag on one language row, so a test can choose exactly one. */
internal fun guideLanguageRowTag(language: String): String = "guide-language-$language"

/** The test tag on one coloured page note, so a test can read the level it names. */
internal fun guideNoteTag(level: MasteryLevel): String = "guide-note-${level.name}"

/** The test tag on one CEFR band row, so a test can choose exactly one. */
internal fun guideBandTag(level: CefrLevel): String = "guide-band-${level.name}"

/**
 * The actions the guide raises (issue #277): the language selection, the
 * `Continue` that answers it, the tap on a page word, the sheet's dismissal, the
 * level that saves the word, the band that colours the page, the back affordance,
 * `Skip`, the arrival's start, and the download's `Stop` and retry. The real
 * surfaces raise their own events through these, so a test drives the whole flow
 * with plain lambdas.
 */
data class GuideActions(
    val onSelectLanguage: (String) -> Unit = {},
    val onContinue: () -> Unit = {},
    val onTapWord: (WordTap) -> Unit = {},
    val onDismissLookup: () -> Unit = {},
    val onSaveWord: (MasteryLevel) -> Unit = {},
    val onChooseBand: (CefrLevel) -> Unit = {},
    val onBack: () -> Unit = {},
    val onSkip: () -> Unit = {},
    val onFinish: () -> Unit = {},
    val onStopDownload: () -> Unit = {},
    val onRetryDownload: () -> Unit = {},
    val onResumeDownload: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onSpeakWord: (String, String?) -> Unit = { _, _ -> },
)

/**
 * One guide screen's scene (issue #277): the flow's state, the page and notes it
 * produced, the download's line and the actions the screen raises. Bundled so the
 * same five values do not travel as five parameters through every beat.
 */
private class GuideBeat(
    val state: GuideUiState,
    val document: ReaderDocument?,
    val notes: List<GuideNote>,
    val download: GuideDownloadUiState,
    val actions: GuideActions,
)

/**
 * The first-launch guide's screens (issue #277), after the five satellite tickets
 * landed: the language question, the sample's page in two beats with its four
 * notes, the tap on the real lookup sheet, and the six CEFR bands under the same
 * page. The screens are render-only; [GuideController] owns the flow.
 *
 * The page is the guide's embedded [GuidePageBlock] — the reader's own word layer,
 * underline and retained layout, inside the guide's frame and without the
 * reader's chrome, page turns or **Aa** panel — and the sheet is the reader's own
 * [WordLookupPanel] fed from the sample's glossary, so neither a drawing nor a
 * second implementation can drift from what the product actually shows. The
 * sample's colours come from its own band map. The page and its notes are derived
 * from the state the screen is showing, so the step that leaves a move keeps its
 * own plain or coloured page while the next one arrives.
 *
 * The arrangement is the guide's, not the reader's: the progress marks, the back
 * chevron and `Skip` share one bar, each screen's title is the guide's own, and the
 * one filled action anchors the foot of every beat. The page takes the flexible
 * height on its plain beat; on the coloured one the four notes take the space
 * between the text and the action evenly, and on the level screen the preview takes
 * it. The download card appears on the language question only: that is the
 * download's home, and the shelf the guide hands over to says nothing about it.
 * On desktop the arrow keys page the screens and `Escape` is `Skip` (installed by
 * the composition root).
 */
@Suppress("LongParameterList") // The state, its roster, the segmenter, the download and the actions.
@Composable
fun GuideScreen(
    state: GuideUiState,
    languages: List<OfferedLanguage>,
    segmenter: TextSegmenter,
    download: GuideDownloadUiState = GuideDownloadUiState(),
    translationLanguage: String? = null,
    actions: GuideActions = GuideActions(),
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize()) {
        val announce = LocalAnnouncer.current
        val texts = LocalAppTexts.current
        var previousStep by remember { mutableStateOf<GuideStep?>(null) }
        // A move speaks the screen it has just entered, exactly once, through the
        // app's one live region (issue #339): the first composition is silent, as
        // the shell's root is.
        LaunchedEffect(state.step) {
            val before = previousStep
            previousStep = state.step
            if (before != null) announce?.announce(guideStepTitle(state, texts))
        }
        val swipeBack = rememberUpdatedState<(PageSwipe) -> Unit> { swipe ->
            if (swipe == PageSwipe.PREVIOUS) actions.onBack()
        }
        Column(
            Modifier
                .fillMaxSize()
                // A left-to-right swipe is the back gesture, exactly like the chevron,
                // and never a way forward (the owner's fourth and fifth reviews): the
                // other direction is inert, and the question has no previous step, so
                // there it does nothing.
                .readerSwipeInput(enabled = state.stage != GuideStage.LANGUAGE, onSwipe = swipeBack),
        ) {
            GuideBar(state.stage, actions.onBack, actions.onSkip)
            GuideStepHost(state, languages, segmenter, download, translationLanguage, actions)
        }
        if (state.stage == GuideStage.TAP && state.tapped != null) {
            // The reader's own sheet, including its scrim: a tap that is not on
            // the sheet closes it and reaches nothing else.
            TapSheet(state, actions, state.tapped, translationLanguage, open = state.lookupOpen)
        }
    }
}

/**
 * The guide's body and the move between its steps (docs/design.md §8): a step
 * forward enters from the trailing edge over the push's interval, with the step
 * that leaves travelling the parallax behind it; a step back reverses it. The bar
 * and its five marks stay where they are, like the shell's bar while a screen
 * moves, and the first composition is already at rest. The page's two beats are
 * two steps, so the colour arrives as a screen change rather than a redraw in
 * place. Reduced motion changes the step without travel.
 */
@Suppress("LongParameterList") // The state, its roster, the segmenter, the download and the actions.
@Composable
private fun ColumnScope.GuideStepHost(
    state: GuideUiState,
    languages: List<OfferedLanguage>,
    segmenter: TextSegmenter,
    download: GuideDownloadUiState,
    translationLanguage: String?,
    actions: GuideActions,
) {
    val policy = MotionPolicy(LocalReduceMotion.current)
    AnimatedContent(
        targetState = state,
        modifier = Modifier.fillMaxWidth().weight(1f),
        contentKey = { shown -> shown.step },
        transitionSpec = {
            if (targetState.step > initialState.step) {
                pushTransform(policy)
            } else {
                popTransform(policy)
            }
        },
        label = "guide-step",
    ) { shown ->
        val document = remember(shown.sample, shown.band, shown.plain, shown.savedKey, shown.savedLevel) {
            guideDocumentOf(shown, segmenter)
        }
        val notes = remember(shown.sample, shown.band, translationLanguage) {
            guideNotesOf(shown, segmenter, translationLanguage)
        }
        val beat = GuideBeat(shown, document, notes, download, actions)
        // The step leaving a move is unreachable while it travels, exactly like the
        // shell's base: the live step keeps its controls, the other keeps none.
        val active = shown.step == state.step
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .then(if (active) Modifier else Modifier.inert()),
        ) {
            when (shown.stage) {
                GuideStage.LANGUAGE -> LanguageQuestion(beat, languages)
                GuideStage.PAGE -> PageBeat(beat)
                GuideStage.TAP -> TapBeat(beat)
                GuideStage.LEVEL -> LevelBeat(beat)
            }
        }
    }
}

/** The page [state] shows, with the demonstrated save folded into its colours. */
private fun guideDocumentOf(state: GuideUiState, segmenter: TextSegmenter): ReaderDocument? =
    state.sample?.let { sample ->
        val saved = state.savedKey?.let { key -> state.savedLevel?.let { level -> key to level } }
        guideDocument(sample, state.band, state.plain, segmenter, saved = saved)
    }

/** The four notes [state]'s band produces, in the reader's translation language. */
private fun guideNotesOf(
    state: GuideUiState,
    segmenter: TextSegmenter,
    translationLanguage: String?,
): List<GuideNote> = state.sample?.let { sample ->
    guideNotes(sample, state.band, segmenter, translationLanguage)
}.orEmpty()

/** The sentence a step speaks: the screen's own title, which its heading shows. */
private fun guideStepTitle(state: GuideUiState, texts: AppTexts): String = when (state.stage) {
    GuideStage.LANGUAGE -> texts[TextKey.GUIDE_LANGUAGE_TITLE]

    GuideStage.PAGE -> texts[
        if (state.plain) TextKey.GUIDE_PAGE_PLAIN_TITLE else TextKey.GUIDE_PAGE_COLOURED_TITLE,
    ]

    GuideStage.TAP -> texts[TextKey.GUIDE_TAP_TITLE]

    GuideStage.LEVEL -> texts.message(
        AppMessage.of(TextKey.GUIDE_LEVEL_TITLE, state.sample?.language?.let(texts::languageName).orEmpty()),
    )
}

/** The guide's bar: the back chevron at the head, then the step marks, `Skip` at the trailing edge. */
@Composable
private fun GuideBar(stage: GuideStage, onBack: () -> Unit, onSkip: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LektoSpacing.ScreenEdge, vertical = LektoSpacing.InsideLabelPair),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (stage != GuideStage.LANGUAGE) {
            BackAffordance(onBack)
            Spacer(Modifier.width(LektoSpacing.InsidePanel))
        }
        StepMarks(stage)
        Spacer(Modifier.weight(1f))
        SkipAction(onSkip)
    }
}

/** The five marks: the reached screens filled, the rest outlined. */
@Composable
private fun StepMarks(stage: GuideStage) {
    Row(
        modifier = Modifier.testTag(GUIDE_STEPS_TAG),
        horizontalArrangement = Arrangement.spacedBy(LektoSpacing.InsideLabelPair),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(GUIDE_STEPS) { index ->
            Box(
                Modifier
                    .width(18.dp)
                    .height(3.dp)
                    .background(
                        if (index < stage.position) {
                            MaterialTheme.colorScheme.onBackground
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                    ),
            )
        }
    }
}

/** The chevron that returns to the previous screen, beside `Skip`. */
@Composable
private fun BackAffordance(onBack: () -> Unit) {
    val texts = LocalAppTexts.current
    TextAction(onClick = onBack, modifier = Modifier.testTag(GUIDE_BACK_TAG)) {
        Icon(
            imageVector = LektoIcons.ChevronLeft,
            contentDescription = texts[TextKey.BACK],
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(18.dp),
        )
    }
}

/** The guide's way out, on every screen: a link, underlined like every other way elsewhere. */
@Composable
private fun SkipAction(onSkip: () -> Unit) {
    val texts = LocalAppTexts.current
    TextAction(onClick = onSkip, modifier = Modifier.testTag(GUIDE_SKIP_TAG)) {
        Text(
            text = texts[TextKey.GUIDE_SKIP],
            style = MaterialTheme.typography.bodyMedium,
            textDecoration = TextDecoration.Underline,
        )
    }
}

/**
 * Screen 1: the language question. One row per offered language — its code and its
 * name — and no preselection. A row tap selects it and starts the background
 * download, the card names their combined size and offers `Stop`, and the filled
 * `Continue` is present from entry, disabled until a language is chosen. The list
 * is the roster the caller resolved, so
 * it reads no manifest and shows no spinner; eight rows scroll at 320 dp. A build
 * that ships one sample never reaches this screen.
 */
@Composable
private fun ColumnScope.LanguageQuestion(beat: GuideBeat, languages: List<OfferedLanguage>) {
    val texts = LocalAppTexts.current
    val selected = beat.state.selectedLanguage
    Column(Modifier.fillMaxWidth().weight(1f).padding(horizontal = LektoSpacing.ScreenEdge)) {
        GuideHeading(texts[TextKey.GUIDE_LANGUAGE_TITLE], texts[TextKey.GUIDE_LANGUAGE_INTRO])
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f).padding(top = LektoSpacing.BetweenBlocks)
                .testTag(GUIDE_LANGUAGE_LIST_TAG),
        ) {
            items(languages, key = { offered -> offered.language }) { offered ->
                LanguageRow(offered, selected = offered.language == selected, onSelect = beat.actions.onSelectLanguage)
                Hairline()
            }
        }
        GuideDownloadLine(
            beat.download,
            GuideDownloadActions(
                onStop = beat.actions.onStopDownload,
                onRetry = beat.actions.onRetryDownload,
                onResume = beat.actions.onResumeDownload,
            ),
            modifier = Modifier.padding(top = LektoSpacing.BetweenRows),
        )
        FilledAction(
            onClick = beat.actions.onContinue,
            enabled = selected != null,
            modifier = Modifier.fillMaxWidth().padding(top = LektoSpacing.BetweenRows)
                .testTag(GUIDE_CONTINUE_TAG),
        ) {
            Text(texts[TextKey.GUIDE_CONTINUE])
        }
    }
}

/** One language: its code in the muted ink, its name, the chevron, and the ink rule when selected. */
@Composable
private fun LanguageRow(offered: OfferedLanguage, selected: Boolean, onSelect: (String) -> Unit) {
    val texts = LocalAppTexts.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    SelectablePressable(
        selected = selected,
        onClick = { onSelect(offered.language) },
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
            .rowHover(hovered)
            .testTag(guideLanguageRowTag(offered.language)),
        role = Role.Button,
        interactionSource = interaction,
    ) {
        Row(
            modifier = Modifier.padding(vertical = LektoSpacing.BetweenRows),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
        ) {
            InkRule(selected)
            LanguageCode(offered.language)
            Text(
                text = texts.languageName(offered.language),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = LektoIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** The language's code, in the muted ink, in the fixed column every row shares. */
@Composable
private fun LanguageCode(language: String) {
    Text(
        text = language.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.width(28.dp),
    )
}

/** The 2 dp ink rule that marks a chosen row, transparent when the row is not chosen. */
@Composable
private fun InkRule(selected: Boolean) {
    Box(
        Modifier
            .width(2.dp)
            .height(24.dp)
            .background(if (selected) MaterialTheme.colorScheme.onBackground else Color.Transparent),
    )
}

/**
 * Screen 2: the page in two beats. The first shows the paragraph with no colour at
 * all and promises no gesture; the second paints the same paragraph from the
 * sample's own map and explains four of its words, one per level, under it. The
 * coloured beat's notes sit in the middle between the text and the way forward
 * (the owner's fifth review): the page block keeps the flexible weight on the plain
 * beat, and on the coloured one two equal spacers take that weight so the notes
 * breathe as far from the text as from the action instead of hanging off a tall
 * empty block. The download card is not here: it lives on the question and on the
 * arrival.
 */
@Composable
private fun ColumnScope.PageBeat(beat: GuideBeat) {
    val state = beat.state
    val texts = LocalAppTexts.current
    val title = if (state.plain) TextKey.GUIDE_PAGE_PLAIN_TITLE else TextKey.GUIDE_PAGE_COLOURED_TITLE
    val intro = texts[
        if (state.plain) TextKey.GUIDE_PAGE_PLAIN_INTRO else TextKey.GUIDE_PAGE_COLOURED_INTRO,
    ]
    val explains = !state.plain
    Column(
        Modifier.fillMaxWidth().weight(1f)
            .padding(horizontal = LektoSpacing.ScreenEdge),
    ) {
        GuideHeading(texts[title], intro)
        beat.document?.let { page ->
            val pageModifier = if (explains) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().weight(1f)
            GuidePageBlock(page, pageModifier.padding(top = HeadingBlockGap))
        }
        if (explains) {
            Spacer(Modifier.weight(1f))
            GuideNotes(beat.notes, Modifier.padding(vertical = NoteGap))
            Spacer(Modifier.weight(1f))
        }
        GuideContinue(beat.actions.onContinue)
    }
}

/**
 * Screen 3: the tap. One word carries the selection wash, and the real sheet is
 * raised only when the reader taps a word the sample's glossary answers — the
 * demonstrated word is the natural target, but any word with a meaning answers and
 * a tap on empty space does nothing. A level saves **that** word into the real
 * **Vocabulary** and recolours it on the page; closing the sheet writes nothing.
 * `Continue` remains the way forward and, while the sheet is open, is absent: the
 * sheet is the interaction, so nothing of the guide's sits under it.
 */
@Composable
private fun ColumnScope.TapBeat(beat: GuideBeat) {
    val state = beat.state
    val texts = LocalAppTexts.current
    val washed = state.tapped ?: beat.notes.firstOrNull()
    val marked = beat.document?.let { page ->
        when (val note = washed) {
            null -> page
            else -> page.copy(selectedRange = note.start until note.end)
        }
    }
    Column(
        Modifier.fillMaxWidth().weight(1f)
            .padding(horizontal = LektoSpacing.ScreenEdge),
    ) {
        GuideHeading(texts[TextKey.GUIDE_TAP_TITLE], texts[TextKey.GUIDE_TAP_INTRO])
        marked?.let { page ->
            GuidePageBlock(
                page,
                Modifier.fillMaxWidth().weight(1f).padding(top = HeadingBlockGap),
                selectedRange = page.selectedRange,
                onWordTap = beat.actions.onTapWord,
            )
        }
        if (!state.lookupOpen) {
            GuideContinue(
                beat.actions.onContinue,
                Modifier.padding(top = ActionGap),
            )
        }
    }
}

/** The real sheet over the tap screen, for the word the reader tapped and the sample's answer. */
@Suppress("LongParameterList") // Its state, its actions, the word, the language and its open flag are independent.
@Composable
private fun TapSheet(
    state: GuideUiState,
    actions: GuideActions,
    note: GuideNote?,
    translationLanguage: String?,
    open: Boolean,
) {
    val sample = state.sample ?: return
    if (note == null) return
    val lookup = remember(sample, note, translationLanguage) { guideLookup(sample, note, translationLanguage) }
    val shortcuts = remember(note, translationLanguage) {
        dictionaryShortcuts(note.surface, baseLanguage(sample.language), translationLanguage)
    }
    WordLookupPanel(
        result = lookup,
        term = note.surface,
        shortcuts = shortcuts,
        actions = WordLookupActions(onOpenShortcut = {}, onDismiss = actions.onDismissLookup),
        pronunciation = Pronunciation(
            onSpeak = { actions.onSpeakWord(note.surface, note.key.language) },
        ),
        vocabulary = VocabularyPanel(
            entry = state.savedLevel?.takeIf { state.savedKey == note.key }?.let { level ->
                savedEntry(note, level)
            },
            onSave = actions.onSaveWord,
            saveFailed = state.saveFailed,
        ),
        context = note.context,
        onOpenSettings = actions.onOpenSettings,
        modifier = Modifier.fillMaxSize(),
        open = open,
    )
}

/** The entry the footer reads its saved level from; the vault holds the real one. */
private fun savedEntry(note: GuideNote, level: MasteryLevel): VocabularyEntry = VocabularyEntry.saved(
    key = note.key,
    surface = note.surface,
    translation = note.meaning,
    contextSentence = note.context,
    mastery = level,
)

/**
 * Screen 4: the same page above the six CEFR bands, one line each. Choosing a band
 * writes the **Reader level** through the Languages surface's own action and
 * repaints the page; the filled action anchors the very bottom and finishes the
 * guide onto the shelf, the same button in the same place as every other beat's way
 * forward. The preview takes whatever the heading, the six bands and the bottom bar
 * leave (the owner's fifth review), so a taller screen shows more of the sample's
 * coloured words — the point of a screen that recolours on every choice. The bands
 * stay compact, so the screen still fits a 320 dp phone without scrolling. The
 * download card is not here either.
 */
@Composable
private fun ColumnScope.LevelBeat(beat: GuideBeat) {
    val state = beat.state
    val texts = LocalAppTexts.current
    val language = state.sample?.language
    val title = texts.message(
        AppMessage.of(TextKey.GUIDE_LEVEL_TITLE, language?.let(texts::languageName).orEmpty()),
    )
    Column(
        Modifier.fillMaxWidth().weight(1f)
            .padding(horizontal = LektoSpacing.ScreenEdge),
    ) {
        GuideHeading(title, texts[TextKey.GUIDE_LEVEL_INTRO])
        PreviewCard(beat.document, Modifier.fillMaxWidth().weight(1f).padding(top = NoteGap))
        BandList(state.chosenBand, beat.actions.onChooseBand)
        GuideFilledAction(
            label = texts[TextKey.GUIDE_START_READING],
            tag = GUIDE_START_READING_TAG,
            onClick = beat.actions.onFinish,
            modifier = Modifier.padding(top = ActionGap),
        )
    }
}

/**
 * The level screen's card: the embedded page at the band being chosen. Its height is
 * the flexible middle the caller gives it; the block is clipped by the card, so a
 * taller card shows more of the paragraph and more of its coloured words.
 */
@Composable
private fun PreviewCard(document: ReaderDocument?, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.testTag(GUIDE_LEVEL_PREVIEW_TAG),
        shape = LektoRadii.Surface,
        color = MaterialTheme.colorScheme.background,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.padding(LektoSpacing.BetweenRelatedLines)) {
            document?.let { page ->
                GuidePageBlock(page, Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

/**
 * The six bands: code, name, the one thing each reads, and the chosen one washed
 * and ruled. A1 starts as the choice because the page previews at A1; another band
 * tapped by the reader replaces it.
 */
@Composable
private fun BandList(chosen: CefrLevel, onChoose: (CefrLevel) -> Unit) {
    val texts = LocalAppTexts.current
    Column(Modifier.fillMaxWidth().padding(top = NoteGap)) {
        CefrLevel.entries.forEachIndexed { index, level ->
            BandRow(level, selected = level == chosen, name = texts.bandName(level), line = texts.bandLine(level)) {
                onChoose(level)
            }
            if (index != CefrLevel.entries.lastIndex) Hairline()
        }
    }
}

/** One band row: its code, its name, what it reads, and the ink rule that marks the choice. */
@Suppress("LongParameterList") // The band, its choice, its name, its one line and the tap.
@Composable
private fun BandRow(level: CefrLevel, selected: Boolean, name: String, line: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    SelectablePressable(
        selected = selected,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
            .rowHover(hovered)
            .testTag(guideBandTag(level)),
        role = Role.Button,
        interactionSource = interaction,
    ) {
        Row(
            modifier = Modifier.padding(vertical = LektoSpacing.BetweenRelatedLines),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InkRule(selected)
            Text(
                text = level.name,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = LektoSpacing.BetweenRelatedLines).width(32.dp),
            )
            Text(text = name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(
                text = line,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The coloured page's four notes, one per level: its chip and number, the word, the level, the meaning. */
@Composable
private fun GuideNotes(notes: List<GuideNote>, modifier: Modifier = Modifier) {
    val texts = LocalAppTexts.current
    val ramp = MasteryPalette.of(MaterialTheme.colorScheme)
    Column(
        modifier.fillMaxWidth().testTag(GUIDE_NOTES_TAG),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRows),
    ) {
        notes.forEach { note ->
            NoteRow(note, texts.masteryName(note.level), note.level.readerColor(ramp))
        }
    }
}

/** One note: the level's coloured number beside the word, its name and the meaning. */
@Composable
private fun NoteRow(note: GuideNote, levelName: String, colour: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().testTag(guideNoteTag(note.level)),
        horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines),
    ) {
        Box(
            modifier = Modifier.size(28.dp).background(colour, LektoRadii.Control),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = note.level.level.toString(),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = contentColorOn(colour),
            )
        }
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRelatedLines)) {
                Text(
                    text = note.surface,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = levelName.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = note.meaning,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A screen's big title and, when it has one, its one supporting line. */
@Composable
private fun GuideHeading(title: String, intro: String?, topPadding: Dp = LektoSpacing.InsidePanel) {
    Column(Modifier.fillMaxWidth().padding(top = topPadding)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.testTag(GUIDE_TITLE_TAG),
        )
        if (intro != null) {
            Text(
                text = intro,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = LektoSpacing.BetweenRelatedLines),
            )
        }
    }
}

/** The screen's one way forward: a real, filled, full-width button, centred under the content. */
@Composable
private fun GuideContinue(onClick: () -> Unit, modifier: Modifier = Modifier) {
    GuideFilledAction(
        label = LocalAppTexts.current[TextKey.GUIDE_CONTINUE],
        tag = GUIDE_CONTINUE_TAG,
        onClick = onClick,
        modifier = modifier,
    )
}

/**
 * The filled action every beat ends with: `Continue` on the question and the page
 * beats, `Start reading` on the level beat. One composable so the button, its
 * width and its place in the bottom bar cannot drift between screens.
 */
@Composable
private fun GuideFilledAction(label: String, tag: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledAction(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().testTag(tag),
    ) {
        Text(label)
    }
}

/** The 1 dp hairline that parts two rows, never the first from the bar. */
@Composable
private fun Hairline() {
    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
}
