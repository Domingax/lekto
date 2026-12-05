package app.lekto.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.lekto.catalogue.CatalogueSourceFacts
import app.lekto.catalogue.catalogueSources
import app.lekto.core.artifact.ArtifactMetadata
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.core.offline.OfflineModel
import app.lekto.text.LocalAppTexts
import app.lekto.text.TextKey
import app.lekto.theme.LektoSpacing
import app.lekto.ui.ScreenHeader

/** The test tag on the way back, so a UI test can click exactly it. */
internal const val ATTRIBUTION_BACK_TAG: String = "attribution-back"

/** The test tag on the screen's title, so a test can tell the screen from the shell's bar. */
internal const val ATTRIBUTION_TITLE_TAG: String = "attribution-title"

/**
 * The mandatory attribution screen (issues #18, #64, #149 and #177; ADR-0011,
 * ADR-0029): the dictionary pack and the word-difficulty table are CC BY-SA 4.0
 * works — the pack derived from Wiktionary, the table from wordfreq — so each
 * source, licence, modification and ShareAlike obligation must be visible in the
 * app. It is reached from the **Languages** surface, which owns the data it
 * describes.
 *
 * It also names the licences of what the app draws: the Lucide icon set it ships
 * as code, and the Noto Serif glyph the launcher mark's letter is an outline of.
 * Their full notices travel in `THIRD-PARTY-NOTICES.md`; this screen is what a
 * reader of an installed copy can see, and an installed copy carries no root
 * files.
 *
 * When an artifact is installed its metadata comes from inside it; when none is,
 * the screen still states the licence it will carry, so the obligation is never
 * hidden behind a download.
 */
@Composable
@Suppress("LongParameterList") // One parameter per artifact the screen attributes, each owned by a different surface.
fun AttributionScreen(
    metadata: ArtifactMetadata?,
    difficulty: ArtifactMetadata? = null,
    catalogue: List<CatalogueEntry> = emptyList(),
    model: OfflineModel? = null,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(vertical = LektoSpacing.InsidePanel),
        verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRows),
    ) {
        ScreenHeader(
            title = LocalAppTexts.current[TextKey.ATTRIBUTION],
            backTag = ATTRIBUTION_BACK_TAG,
            titleTag = ATTRIBUTION_TITLE_TAG,
            onBack = onBack,
        )
        Column(
            Modifier.fillMaxWidth().padding(horizontal = LektoSpacing.ScreenEdge),
            verticalArrangement = Arrangement.spacedBy(LektoSpacing.BetweenRows),
        ) {
            ArtifactAttribution(
                grant = TextKey.ATTRIBUTION_DICTIONARY_GRANT,
                notInstalled = TextKey.ATTRIBUTION_DICTIONARY_NOT_INSTALLED,
                metadata = metadata,
            )
            ArtifactAttribution(
                grant = TextKey.ATTRIBUTION_DIFFICULTY_GRANT,
                notInstalled = TextKey.ATTRIBUTION_DIFFICULTY_NOT_INSTALLED,
                metadata = difficulty,
            )
            CatalogueAttribution(catalogueSources(catalogue))
            ModelAttribution(model)
            IconAttribution()
        }
    }
}

/**
 * One published artifact's block: its kind's grant, and its metadata when the
 * artifact is installed. The **Dictionary pack** and the **Difficulty table**
 * share the fields [ArtifactMetadata] exposes, so one block renders both and only
 * the grant and the not-installed sentence differ (issue #386).
 */
@Composable
private fun ArtifactAttribution(grant: TextKey, notInstalled: TextKey, metadata: ArtifactMetadata?) {
    val texts = LocalAppTexts.current
    Text(
        texts[grant],
        style = MaterialTheme.typography.bodyMedium,
    )
    if (metadata == null) {
        Text(
            texts[notInstalled],
            style = MaterialTheme.typography.bodyMedium,
        )
    } else {
        Fields(metadata)
    }
}

/**
 * The **Catalogue** sources' block (issue #362; docs/design.md §7.9): the grant
 * that names where the entries come from, then each source-and-licence fact the
 * shipped entries support, with the source's own page. It has no installed-or-not
 * state, because the catalogue ships with the app, and no list of its own: a
 * source or a licence the pipeline adds appears here without an app edit.
 */
@Composable
private fun CatalogueAttribution(sources: List<CatalogueSourceFacts>) {
    val texts = LocalAppTexts.current
    Text(
        texts[TextKey.ATTRIBUTION_CATALOGUE_GRANT],
        style = MaterialTheme.typography.bodyMedium,
    )
    sources.forEach { source ->
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(source.name, style = MaterialTheme.typography.titleSmall)
            Field(texts[TextKey.FIELD_LICENCE], license(source.licence, source.licenceUrl))
            Field(texts[TextKey.FIELD_SOURCE], source.pageUrl)
        }
    }
}

/**
 * The **Offline translator** model's block (issue #373; spec #367): the model's
 * author, licence and source, shown from the shipped catalogue whether or not the
 * weights have been downloaded. Apache-2.0 requires the notice to travel with the
 * work, so the block never waits behind an install; it is absent only where the
 * platform ships no offline translator.
 */
@Composable
private fun ModelAttribution(model: OfflineModel?) {
    if (model == null) return
    val texts = LocalAppTexts.current
    Text(
        texts[TextKey.ATTRIBUTION_MODEL_GRANT],
        style = MaterialTheme.typography.bodyMedium,
    )
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(model.name, style = MaterialTheme.typography.titleSmall)
        Field(texts[TextKey.FIELD_AUTHOR], model.author)
        Field(texts[TextKey.FIELD_LICENCE], license(model.license, model.licenseUrl))
        Field(texts[TextKey.FIELD_SOURCE], model.sourceUrl)
    }
}

/**
 * The icons' block (issue #177): Lucide's ISC grant, the Feather icons inside it,
 * and the Noto Serif outline the launcher mark's letter is. It has no
 * installed-or-not state, because the icons ship with the app itself.
 */
@Composable
private fun IconAttribution() {
    Text(
        LocalAppTexts.current[TextKey.ATTRIBUTION_ICONS_GRANT],
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** One artifact's source, data, licence and modifications, with its notice when it carries one. */
@Composable
private fun Fields(metadata: ArtifactMetadata) {
    val texts = LocalAppTexts.current
    Field(texts[TextKey.FIELD_SOURCE], metadata.attribution)
    Field(texts[TextKey.FIELD_DATA], metadata.sourceData)
    Field(texts[TextKey.FIELD_LICENCE], license(metadata.license, metadata.licenseUrl))
    Field(texts[TextKey.FIELD_MODIFICATIONS], metadata.modifications)
    metadata.notice?.let { text -> Text(text, style = MaterialTheme.typography.bodySmall) }
}

private fun license(name: String?, url: String?): String = listOfNotNull(name, url).joinToString(" — ")

@Composable
private fun Field(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
