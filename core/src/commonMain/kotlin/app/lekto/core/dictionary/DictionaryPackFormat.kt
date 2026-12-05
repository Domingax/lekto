package app.lekto.core.dictionary

import app.lekto.core.artifact.ArtifactFormat
import app.lekto.core.artifact.ArtifactMetadata
import app.lekto.core.text.baseLanguage

/**
 * The **Dictionary pack**'s [ArtifactFormat], one per (Reading language ×
 * **Translation language**) pair (issue #149): where its SQLite file lives in the
 * derived store, the format this build reads, and how to open it (issue #18;
 * ADR-0005, ADR-0017).
 *
 * The lifecycle itself — status, download, refusal, close — is
 * [app.lekto.core.artifact.ArtifactInstaller]'s, shared with the **Difficulty
 * table**. This class owns only what makes a pack a pack.
 */
class DictionaryPackFormat(
    private val databases: PackDatabaseFactory,
    readingLanguage: String,
    translationLanguage: String,
) : ArtifactFormat<DictionaryPack> {

    override val relativePath: String = pathOf(readingLanguage, translationLanguage)

    override val expectedVersion: Int = DictionaryPack.FORMAT_VERSION

    override val unreadableReason: String = UNREADABLE

    override val checksumMismatchReason: String = CHECKSUM_MISMATCH

    override fun open(path: String): DictionaryPack = SqlDictionaryPack(databases.open(path))

    override fun metadataOf(opened: DictionaryPack): ArtifactMetadata = opened.metadata

    companion object {
        /**
         * The derived-asset path a pair's pack lives at; app-private and never
         * exported (ADR-0005, ADR-0017). Keyed by the two base tags, like the
         * difficulty table and the level record (ADR-0018).
         */
        fun pathOf(readingLanguage: String, translationLanguage: String): String =
            "dictionary/${baseLanguage(readingLanguage)}-${baseLanguage(translationLanguage)}/pack.sqlite"

        private const val UNREADABLE = "The dictionary pack could not be read."
        private const val CHECKSUM_MISMATCH =
            "The downloaded dictionary pack does not match the SHA-256 the manifest published."
    }
}
