package app.lekto.reader

import androidx.compose.foundation.layout.size
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.lekto.core.MasteryLevel
import app.lekto.core.MasteryLookup
import app.lekto.testkit.WhitespaceTextSegmenter
import app.lekto.theme.LektoTheme
import app.lekto.theme.Light
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The composition local that carries the **Mastery palette** in effect
 * (ADR-0068): the reader's page asks it for its paper's ramp instead of naming
 * the shipped palette itself, so the app root can put the reader's own colours
 * on top without the page knowing a store exists.
 */
@OptIn(ExperimentalTestApi::class)
class ReaderPaletteTest {

    private val renderer = ReaderRenderer(
        segmenter = WhitespaceTextSegmenter(),
        mastery = MasteryLookup { MasteryLevel.UNKNOWN },
    )

    @Test
    fun thePageAsksTheLocalPaletteForItsPaper() = runComposeUiTest {
        var asked: ColorScheme? = null
        setContent {
            LektoTheme(theme = Light) {
                CompositionLocalProvider(
                    LocalMasteryPalette provides MasteryPaletteSource { paper ->
                        asked = paper
                        MasteryPalette.of(paper)
                    },
                ) {
                    ReaderScreen(
                        document = ReaderDocument(SampleChapter.chapter, renderer),
                        modifier = Modifier.size(width = 360.dp, height = 640.dp),
                    )
                }
            }
        }
        waitForIdle()

        assertEquals(Light, asked, "the page asks for the paper it is painting")
    }
}
