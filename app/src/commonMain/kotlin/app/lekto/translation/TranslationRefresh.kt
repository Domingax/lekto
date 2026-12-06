package app.lekto.translation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import app.lekto.offline.OfflineTranslationController

/**
 * Opening **Translation** or its **Offline model** screen re-reads the choice and
 * the installed file, and is the one place that fetches the published catalogue:
 * the row's status and the card are current even after the reader changed the
 * engine, downloaded, or re-downloaded in the panel.
 *
 * Both settings destinations call it, so the rule lives once (issue #392): it was
 * a `Destination`-keyed effect in `App.kt`, and the screens that trigger it are the
 * only ones that need to know.
 */
@Composable
internal fun RefreshTranslationOnOpen(translation: OfflineTranslationController?) {
    LaunchedEffect(translation) { translation?.refresh(reloadManifest = true) }
}
