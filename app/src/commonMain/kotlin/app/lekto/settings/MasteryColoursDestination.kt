package app.lekto.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import app.lekto.core.reading.ReadingPreferences
import app.lekto.core.theme.AppTheme
import app.lekto.core.theme.MasteryPaletteChoices
import app.lekto.reader.MasteryPalette
import app.lekto.reader.rememberMasteryRamp

/**
 * The **Mastery colours** screen (ADR-0068): the paper in effect, its resolved
 * ramp, the choices stored for that paper and the reader's own text size. The
 * paper is the one the app is painting — **System** already resolved — so the
 * editor and the page behind it cannot name different colours.
 */
@Composable
internal fun MasteryColoursDestination(session: SettingsSession, navigation: SettingsNavigation) {
    val paper = activePaper()
    MasteryColoursScreen(
        theme = session.appTheme?.theme ?: AppTheme.DEFAULT,
        paper = paper,
        ramp = rememberMasteryRamp(),
        choices = session.masteryPalette?.choices ?: MasteryPaletteChoices.None,
        textSize = (session.readingPreferences?.preferences ?: ReadingPreferences.DEFAULT).size,
        actions = MasteryColoursActions(
            onChooseColour = { level, hex -> session.masteryPalette?.choose(paper, level, hex) },
            onResetLevel = { level -> session.masteryPalette?.reset(paper, level) },
            onResetAll = { session.masteryPalette?.reset(paper) },
            onCopyToOtherPapers = { session.masteryPalette?.copyToOtherPapers(paper) },
            onBack = navigation.onBack,
        ),
    )
}

/** The physical paper the app is painting, with **System** already resolved. */
@Composable
internal fun activePaper(): AppTheme = MasteryPalette.paperOf(MaterialTheme.colorScheme.background)
