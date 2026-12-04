package app.lekto.core.offline

import app.lekto.core.vault.JvmVaultFileSystem
import app.lekto.testkit.TranslationEngineStoreContract
import io.kotest.core.spec.style.FunSpec
import java.io.File
import java.nio.file.Files

/**
 * The [TranslationEngineStoreContract] against the JSON document store over a
 * real app-private directory: the in-memory suite proves the format, and this
 * proves the bytes reach a disk through [JvmVaultFileSystem] as both clients
 * write them (issue #370; ADR-0023's pattern).
 */
class JsonTranslationEngineStoreDirectoryTest :
    FunSpec({

        val roots = mutableListOf<File>()

        afterSpec { roots.forEach(File::deleteRecursively) }

        TranslationEngineStoreContract {
            val root = Files.createTempDirectory("lekto-translation-engine").toFile().also(roots::add)
            JsonTranslationEngineStore(JvmVaultFileSystem(root))
        }.cases().forEach { case -> test(case.name) { case.body() } }
    })
