package app.lekto.core.book

import app.lekto.core.sample.Sample
import app.lekto.core.sample.SampleCatalogContent
import app.lekto.core.text.BlockKind
import app.lekto.core.text.StructuredText
import app.lekto.core.text.TextBlock
import app.lekto.core.text.TextRun
import app.lekto.core.vault.DerivedAssetStore
import app.lekto.core.vault.VaultChangeListener
import app.lekto.core.vault.VaultFileSystem
import app.lekto.testkit.FlakyVaultFileSystem
import app.lekto.testkit.InMemorySampleDismissedStore
import app.lekto.testkit.InMemoryVaultFileSystem
import app.lekto.testkit.SimulatedWriteFailure
import app.lekto.testkit.testSample
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe

/**
 * The one ownership seam over the **Vault** and the **Sample book** (issue
 * #387). Every case proves the same rule: a `sample:` id is the sample's for
 * ever, so a corrupt, dismissed or absent sample can never leak a vault write,
 * and a sample write never raises the sync signal.
 */
class BookSessionsTest :
    FunSpec({

        test("a sample id opens the sample and never asks the vault") {
            val sample = sampleLibrary().apply { materialise("en") }
            val vault = RecordingBookSessions()
            val seam = bookSessions(vault, sample, RecordingVaultChanges())

            val session = seam.open(Sample.identityOf("en"))

            session?.book?.id shouldBe Sample.identityOf("en")
            vault.opened.shouldBeEmpty()
        }

        test("a vault id opens the vault") {
            val vault = RecordingBookSessions()
            val seam = bookSessions(vault, sampleLibrary(), RecordingVaultChanges())

            seam.open("b1")?.book?.id shouldBe "b1"

            vault.opened shouldBe listOf("b1")
        }

        test("a sample id this device does not hold is the sample's, not the vault's") {
            val sample = sampleLibrary().apply { materialise("en") }
            val vault = RecordingBookSessions()
            val seam = bookSessions(vault, sample, RecordingVaultChanges())

            seam.open(Sample.identityOf("fr")) shouldBe null

            vault.opened.shouldBeEmpty()
        }

        test("a sample page turn is kept beside the sample and raises no vault change") {
            val sample = sampleLibrary().apply { materialise("en") }
            val vault = RecordingBookSessions()
            val changes = RecordingVaultChanges()
            val seam = bookSessions(vault, sample, changes)

            seam.savePosition(ReadingPosition(Sample.identityOf("en"), 5), pageBlocks)

            sample.row()?.progress shouldBe BookProgress.Measured(50)
            sample.row()?.state shouldBe ReadingState.IN_PROGRESS
            vault.positions.shouldBeEmpty()
            changes.progress.shouldBeEmpty()
            changes.content.shouldBeEmpty()
        }

        test("a vault page turn is written to the vault and raises the progress signal once") {
            val vault = RecordingBookSessions()
            val changes = RecordingVaultChanges()
            val seam = bookSessions(vault, sampleLibrary(), changes)

            seam.savePosition(ReadingPosition("b1", 5), pageBlocks)

            vault.positions shouldBe listOf(ReadingPosition("b1", 5))
            vault.savedBlocks shouldBe listOf(pageBlocks)
            changes.progress.size shouldBe 1
            changes.content.shouldBeEmpty()
        }

        test("a sample finished declaration stays beside the sample and raises no vault change") {
            val sample = sampleLibrary().apply { materialise("en") }
            val vault = RecordingBookSessions()
            val changes = RecordingVaultChanges()
            val seam = bookSessions(vault, sample, changes)
            val id = Sample.identityOf("en")

            seam.setFinished(id, finished = true)

            sample.row()?.state shouldBe ReadingState.FINISHED
            vault.finished.shouldBeEmpty()
            changes.content.shouldBeEmpty()

            seam.setFinished(id, finished = false)

            sample.open(id)?.finished shouldBe null
            changes.content.shouldBeEmpty()
        }

        test("a vault finished declaration is written to the vault and raises the content signal") {
            val vault = RecordingBookSessions()
            val changes = RecordingVaultChanges()
            val seam = bookSessions(vault, sampleLibrary(), changes)

            seam.setFinished("b1", finished = true)
            seam.setFinished("b1", finished = false)

            vault.finished shouldBe listOf("b1" to true, "b1" to false)
            changes.content.size shouldBe 2
            changes.progress.shouldBeEmpty()
        }

        test("a corrupt sample id is never routed to the vault") {
            val files = InMemoryVaultFileSystem()
            files.writeAtomically("samples/en.json", "not a sample".encodeToByteArray())
            val vault = RecordingBookSessions()
            val changes = RecordingVaultChanges()
            val seam = bookSessions(vault, sampleLibrary(files), changes)
            val id = Sample.identityOf("en")

            seam.open(id) shouldBe null
            seam.savePosition(ReadingPosition(id, 5))
            seam.setFinished(id, finished = true)

            vault.opened.shouldBeEmpty()
            vault.positions.shouldBeEmpty()
            vault.finished.shouldBeEmpty()
            changes.progress.shouldBeEmpty()
            changes.content.shouldBeEmpty()
        }

        test("a dismissed sample id is never routed to the vault") {
            val sample = sampleLibrary().apply {
                materialise("en")
                dismiss(Sample.identityOf("en"))
            }
            val vault = RecordingBookSessions()
            val changes = RecordingVaultChanges()
            val seam = bookSessions(vault, sample, changes)
            val id = Sample.identityOf("en")

            seam.open(id) shouldBe null
            seam.savePosition(ReadingPosition(id, 5))
            seam.setFinished(id, finished = true)

            vault.opened.shouldBeEmpty()
            vault.positions.shouldBeEmpty()
            vault.finished.shouldBeEmpty()
            changes.progress.shouldBeEmpty()
            changes.content.shouldBeEmpty()
        }

        test("with no sample wired a sample id stays unowned and never reaches the vault") {
            val vault = RecordingBookSessions()
            val changes = RecordingVaultChanges()
            val seam = bookSessions(vault, sample = null, changes = changes)
            val id = Sample.identityOf("en")

            seam.open(id) shouldBe null
            seam.savePosition(ReadingPosition(id, 5))
            seam.setFinished(id, finished = true)

            vault.opened.shouldBeEmpty()
            vault.positions.shouldBeEmpty()
            vault.finished.shouldBeEmpty()
            changes.progress.shouldBeEmpty()
            changes.content.shouldBeEmpty()
        }

        test("a failed vault write propagates and raises no signal") {
            val vault = RecordingBookSessions().apply { failure = IllegalStateException("disk full") }
            val changes = RecordingVaultChanges()
            val seam = bookSessions(vault, sampleLibrary(), changes)

            shouldThrow<IllegalStateException> { seam.savePosition(ReadingPosition("b1", 5)) }

            changes.progress.shouldBeEmpty()
        }

        test("a failed vault finished write propagates and raises no signal") {
            val vault = RecordingBookSessions().apply { failure = IllegalStateException("disk full") }
            val changes = RecordingVaultChanges()
            val seam = bookSessions(vault, sampleLibrary(), changes)

            shouldThrow<IllegalStateException> { seam.setFinished("b1", finished = true) }

            changes.content.shouldBeEmpty()
        }

        test("a failed sample finished write propagates and raises no signal") {
            val files = FlakyVaultFileSystem()
            val sample = sampleLibrary(files).apply { materialise("en") }
            files.failOn = { path -> path == "samples/en.json" }
            val vault = RecordingBookSessions()
            val changes = RecordingVaultChanges()
            val seam = bookSessions(vault, sample, changes)

            shouldThrow<SimulatedWriteFailure> { seam.setFinished(Sample.identityOf("en"), finished = true) }

            vault.finished.shouldBeEmpty()
            changes.content.shouldBeEmpty()
        }
    })

private val pageBlocks = listOf(TextBlock(BlockKind.PARAGRAPH, listOf(TextRun("a page"))))

/** A library over [files] shipping one English sample whose text is ten characters, so half way is 50 %. */
private fun sampleLibrary(
    files: VaultFileSystem = InMemoryVaultFileSystem(),
    paragraphs: List<String> = listOf("0123456789"),
): SampleLibrary = SampleLibrary(
    catalogue = SampleCatalogContent(
        listOf(testSample(language = "en", paragraphs = paragraphs)),
    ),
    derived = DerivedAssetStore(files),
    dismissed = InMemorySampleDismissedStore(),
)

/** A vault that records every call, so a test can prove the seam never routed a sample id to it. */
private class RecordingBookSessions : BookSessions {

    val opened = mutableListOf<String>()
    val positions = mutableListOf<ReadingPosition>()
    val savedBlocks = mutableListOf<List<TextBlock>>()
    val finished = mutableListOf<Pair<String, Boolean>>()

    var failure: Throwable? = null

    override fun open(id: String): ReadingSession? {
        failure?.let { throw it }
        opened += id
        return ReadingSession(
            book = Book(id = id, title = id, language = "en", format = BookFormat.TXT, fileName = "$id.txt"),
            text = StructuredText(title = id, language = "en", blocks = emptyList()),
        )
    }

    override fun savePosition(position: ReadingPosition, blocks: List<TextBlock>) {
        failure?.let { throw it }
        positions += position
        savedBlocks += blocks
    }

    override fun setFinished(bookId: String, finished: Boolean) {
        failure?.let { throw it }
        this.finished += bookId to finished
    }
}

/** A listener that records every signal, so a test can prove a sample write raised none. */
private class RecordingVaultChanges : VaultChangeListener {

    val progress = mutableListOf<Unit>()
    val content = mutableListOf<Unit>()

    override fun progressChanged() {
        progress += Unit
    }

    override fun contentChanged() {
        content += Unit
    }
}
