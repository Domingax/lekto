package app.lekto.core.document

import app.lekto.core.vault.JvmVaultFileSystem
import app.lekto.testkit.JsonDocumentContract
import io.kotest.core.spec.style.FunSpec
import java.io.File
import java.nio.file.Files

/**
 * The same document cases over a real directory (ADR-0061): the byte seam the
 * clients actually use, so the atomic write and the delete are proved there too.
 */
class JsonDocumentDirectoryTest :
    FunSpec({
        val roots = mutableListOf<File>()

        fun newRoot(): File = Files.createTempDirectory("lekto-document").toFile().also(roots::add)

        afterSpec { roots.forEach(File::deleteRecursively) }

        JsonDocumentContract { JvmVaultFileSystem(newRoot()) }.cases().forEach { case ->
            test(case.name) { case.body() }
        }
    })
