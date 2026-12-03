package app.lekto.settings

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.lekto.core.dictionary.PackMetadata
import app.lekto.core.difficulty.DifficultyMetadata
import app.lekto.core.offline.OfflineModel
import app.lekto.core.offline.OfflineModels
import app.lekto.testkit.testDifficultyMetadata
import app.lekto.testkit.testPackMetadata
import kotlin.test.Test

/**
 * The attribution screen (issues #18 and #64; ADR-0011, ADR-0029): with a pack or
 * a difficulty table installed it names the source, the licence and the
 * modifications; without one it still states the licence it carries, so the
 * obligation is never hidden behind a download.
 */
@OptIn(ExperimentalTestApi::class)
class AttributionScreenSemanticsTest {

    @Test
    fun anInstalledPackShowsItsSourceLicenceAndModifications() = runComposeUiTest {
        setContent { Attribution(testPackMetadata()) }

        onNodeWithText("Wiktionary contributors").assertIsDisplayed()
        onNodeWithText("Wiktextract / Kaikki machine-readable extract").assertIsDisplayed()
        onNodeWithText("Extracted, trimmed", substring = true).assertExists()
    }

    @Test
    fun anInstalledDifficultyTableShowsItsWordfreqAttribution() = runComposeUiTest {
        setContent { Attribution(null, testDifficultyMetadata()) }

        onNodeWithText("wordfreq by Robyn Speer").assertIsDisplayed()
    }

    @Test
    fun withoutAPackItStillStatesTheLicence() = runComposeUiTest {
        setContent { Attribution(null) }

        onNodeWithText("Dictionary data is derived from Wiktionary contributors", substring = true)
            .assertIsDisplayed()
        onNodeWithText("Word-difficulty data is derived from wordfreq", substring = true).assertIsDisplayed()
        onNodeWithText("The offline dictionary isn't installed yet", substring = true).assertIsDisplayed()
        onNodeWithText("The word-difficulty data isn't installed yet", substring = true).assertIsDisplayed()
    }

    @Test
    fun theOfflineModelNamesItsAuthorLicenceAndSourceEvenBeforeInstall() = runComposeUiTest {
        setContent { Attribution(null, model = OfflineModels.SHIPPED) }

        // Apache-2.0 requires the notice to travel with the work, so the model's
        // identity is named whether or not its weights have been downloaded.
        onNodeWithText("Hy-MT3-1.8B").performScrollTo().assertIsDisplayed()
        onNodeWithText("Tencent Hunyuan").performScrollTo().assertIsDisplayed()
        onNodeWithText("Apache-2.0 — https://www.apache.org/licenses/LICENSE-2.0")
            .performScrollTo()
            .assertIsDisplayed()
        onNodeWithText("https://huggingface.co/tencent/Hy-MT3-1.8B-GGUF")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun theIconsAndTheMarksLetterNameTheirLicences() = runComposeUiTest {
        setContent { Attribution(null) }

        // The icons ship with the app, so their grant never waits on a download.
        // The Catalogue sources sit above them, so the block is below the fold on
        // a phone-sized screen and the test scrolls to it.
        onNodeWithText("The interface icons come from Lucide", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        onNodeWithText("Noto Serif", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Composable
    private fun Attribution(
        metadata: PackMetadata?,
        difficulty: DifficultyMetadata? = null,
        model: OfflineModel? = null,
    ) {
        MaterialTheme {
            AttributionScreen(
                metadata = metadata,
                difficulty = difficulty,
                model = model,
                modifier = Modifier.size(width = 360.dp, height = 640.dp),
            )
        }
    }
}
