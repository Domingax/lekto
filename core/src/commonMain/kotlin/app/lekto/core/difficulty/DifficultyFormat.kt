package app.lekto.core.difficulty

import app.lekto.core.artifact.ArtifactFormat
import app.lekto.core.artifact.ArtifactMetadata
import app.lekto.core.dictionary.PackDatabaseFactory
import app.lekto.core.text.baseLanguage

/**
 * The **Difficulty table**'s [ArtifactFormat], one per reading language
 * (ADR-0029): where its SQLite file lives in the derived store, the format this
 * build reads, and how to open it (issue #148).
 *
 * The lifecycle itself — status, download, refusal, close — is
 * [app.lekto.core.artifact.ArtifactInstaller]'s, shared with the **Dictionary
 * pack**. This class owns only what makes a table a table.
 */
class DifficultyFormat(private val databases: PackDatabaseFactory, language: String) :
    ArtifactFormat<WordDifficulty> {

    override val relativePath: String = pathOf(language)

    override val expectedVersion: Int = WordDifficulty.FORMAT_VERSION

    override val unreadableReason: String = UNREADABLE

    override val checksumMismatchReason: String = CHECKSUM_MISMATCH

    override fun open(path: String): WordDifficulty = SqlWordDifficulty(databases.open(path))

    override fun metadataOf(opened: WordDifficulty): ArtifactMetadata = opened.metadata

    companion object {
        /**
         * The derived-asset path a language's table lives at; app-private and
         * never exported (ADR-0005, ADR-0017). Keyed by the base tag, like the
         * level record and the pack (ADR-0018).
         */
        fun pathOf(language: String): String = "difficulty/${baseLanguage(language)}/table.sqlite"

        private const val UNREADABLE = "The reading-level data could not be read."
        private const val CHECKSUM_MISMATCH =
            "The downloaded reading-level data does not match the SHA-256 the manifest published."
    }
}
