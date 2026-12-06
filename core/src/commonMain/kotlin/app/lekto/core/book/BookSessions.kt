package app.lekto.core.book

import app.lekto.core.sample.Sample
import app.lekto.core.text.TextBlock
import app.lekto.core.vault.VaultChangeListener

/**
 * The reader's per-book operations, wherever the book's reading facts live
 * (issue #387): opening a session, saving where the reader is, and declaring it
 * **Finished**. The **Vault** and the **Sample book** are the two owners behind
 * this seam; a caller never learns which one owns a book.
 *
 * Ownership is by identity, not readability: any id carrying the `sample:`
 * prefix belongs to the sample for ever, so it is never routed to the vault —
 * even when the sample is absent, corrupt or dismissed (CONTEXT.md, "Sample
 * book"; ADR-0005).
 *
 * The **Library** module owns the same two owners for the shelf (issue #408) and
 * exposes this seam as [Library.sessions]; the two contracts stay separate so
 * neither grows the other's members.
 */
interface BookSessions {

    /** The reading session for [id], or `null` when its owner does not hold it. */
    fun open(id: String): ReadingSession?

    /**
     * Stores [position] with the owner of `position.bookId`, and [blocks] the
     * reader laid out when the owner is the vault (the **Resume snippet**); the
     * sample keeps no snippet.
     */
    fun savePosition(position: ReadingPosition, blocks: List<TextBlock> = emptyList())

    /** Declares or undoes [bookId]'s **Finished** fact on its owner. */
    fun setFinished(bookId: String, finished: Boolean)

    companion object {
        /** A build or a surface with no reading path: every session is absent and every write is a no-op. */
        val None: BookSessions = object : BookSessions {
            override fun open(id: String): ReadingSession? = null

            override fun savePosition(position: ReadingPosition, blocks: List<TextBlock>) = Unit

            override fun setFinished(bookId: String, finished: Boolean) = Unit
        }
    }
}

/**
 * The one seam over [vault] and the optional [sample] (issue #387). It routes by
 * identity and raises [changes] only for a vault write, so the sample's derived
 * facts never wake **Sync** (ADR-0005).
 */
fun bookSessions(vault: BookSessions, sample: BookSessions?, changes: VaultChangeListener): BookSessions =
    OwnedBookSessions(vault, sample, changes)

private class OwnedBookSessions(
    private val vault: BookSessions,
    private val sample: BookSessions?,
    private val changes: VaultChangeListener,
) : BookSessions {

    override fun open(id: String): ReadingSession? = if (Sample.isIdentity(id)) sample?.open(id) else vault.open(id)

    override fun savePosition(position: ReadingPosition, blocks: List<TextBlock>) {
        if (Sample.isIdentity(position.bookId)) {
            sample?.savePosition(position)
        } else {
            vault.savePosition(position, blocks)
            changes.progressChanged()
        }
    }

    override fun setFinished(bookId: String, finished: Boolean) {
        if (Sample.isIdentity(bookId)) {
            sample?.setFinished(bookId, finished)
        } else {
            vault.setFinished(bookId, finished)
            changes.contentChanged()
        }
    }
}
