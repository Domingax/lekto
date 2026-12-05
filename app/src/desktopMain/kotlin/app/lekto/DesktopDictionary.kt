package app.lekto

import app.lekto.core.artifact.ArtifactInstaller
import app.lekto.core.dictionary.DictionaryPack
import app.lekto.core.dictionary.DictionaryPackFormat
import app.lekto.core.dictionary.JvmPackDownloader
import app.lekto.core.dictionary.SqlitePackDatabaseFactory
import app.lekto.core.difficulty.DifficultyFormat
import app.lekto.core.difficulty.WordDifficulty
import app.lekto.core.vault.DerivedAssetStore
import app.lekto.core.vault.JvmVaultFileSystem
import app.lekto.dictionary.DictionaryServices
import app.lekto.difficulty.DifficultyServices
import java.io.File

/**
 * The desktop wiring of the dictionary (issues #18, #149): one pack per (Reading
 * language × **Translation language**) pair, each living under the app-private
 * derived root, opened by `sqlite-jdbc`, and downloaded from the address the
 * **Language manifest** names. The `derived` root is the sibling of the vault the
 * reading loop already uses, so the pack is structurally outside the vault and
 * any export (ADR-0005). A pair's installer is built on demand from the pair the
 * manifest offers a pack for.
 *
 * @param root the vault root, defaulting to [desktopVaultRoot]; the parameter is
 *   the test seam, so production never passes one.
 */
fun desktopDictionary(root: File = desktopVaultRoot()): DictionaryServices {
    val derived = DerivedAssetStore(JvmVaultFileSystem(File(root.parentFile, "derived")))
    return DictionaryServices { reading, translation ->
        ArtifactInstaller<DictionaryPack>(
            derived = derived,
            downloader = JvmPackDownloader(),
            format = DictionaryPackFormat(SqlitePackDatabaseFactory, reading, translation),
        )
    }
}

/**
 * The desktop wiring of the difficulty table (issue #64; ADR-0029): one table per
 * reading language, each living under the same app-private derived root as the
 * pack, opened by `sqlite-jdbc`, and downloaded from the published release. A
 * language's installer is built on demand from the language the **Language
 * manifest** offers a table for (issue #148). Being a derived asset, the table is
 * structurally outside the vault and any export (ADR-0005).
 *
 * @param root the vault root, defaulting to [desktopVaultRoot]; the parameter is
 *   the test seam, so production never passes one.
 */
fun desktopDifficulty(root: File = desktopVaultRoot()): DifficultyServices {
    val derived = DerivedAssetStore(JvmVaultFileSystem(File(root.parentFile, "derived")))
    return DifficultyServices { language ->
        ArtifactInstaller<WordDifficulty>(
            derived = derived,
            downloader = JvmPackDownloader(),
            format = DifficultyFormat(SqlitePackDatabaseFactory, language),
        )
    }
}
