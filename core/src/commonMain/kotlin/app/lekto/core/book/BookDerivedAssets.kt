package app.lekto.core.book

import app.lekto.core.text.BookAsset
import app.lekto.core.text.ChapterStart
import app.lekto.core.text.ParsedBook
import app.lekto.core.text.StructuredText
import app.lekto.core.vault.DerivedAssetStore

/**
 * The one owner of a **Book**'s derived assets (issue #389): the parsed text
 * with its rendered length and chapter starts, the images a parse extracted,
 * the cover and the **Resume snippet**.
 *
 * The set lives under one app-private directory per book ([BookDerivedPaths]),
 * so [remove] is the directory rather than a list of members, and a derived
 * asset added later is removed with its book without editing a caller. The
 * text's versioned envelope stays in [BookTextCache], the deep collaborator for
 * that asset; this class adds the rest and hides the set from
 * [VaultBookLibrary].
 *
 * Writes happen at two moments, because the assets have two sources: a parse
 * writes [putParsed], while the reading position writes [putSnippet]. The cover
 * is decoration, so [putParsed] writes it best-effort; an image or text failure
 * is the caller's to roll back. A derived asset is never a **Vault** record and
 * never syncs (ADR-0005, ADR-0016).
 */
@Suppress("TooManyFunctions") // One function per derived asset and write moment; the set is the contract.
internal class BookDerivedAssets(private val derived: DerivedAssetStore) {

    private val textCache = BookTextCache(derived)

    /** The cached text for [bookId], or `null` when there is none or it is unreadable. */
    fun textOf(bookId: String): StructuredText? = textCache.textOf(bookId)

    /** The cached rendered length for [bookId], or `null` when the text has not been measured. */
    fun lengthOf(bookId: String): Int? = textCache.lengthOf(bookId)

    /** The cached chapter starts for [bookId], or `null` when there is no index yet. */
    fun chaptersOf(bookId: String): List<ChapterStart>? = textCache.chaptersOf(bookId)

    /** The cover bytes for [bookId], or `null` when the book has no cover. */
    fun coverOf(bookId: String): ByteArray? = derived.get(BookDerivedPaths.cover(bookId))

    /** The stored snippet for [bookId], or `null` when there is none. */
    fun snippetOf(bookId: String): String? = derived.get(BookDerivedPaths.snippet(bookId))?.decodeToString()

    /**
     * The app-private address of [bookId]'s stored cover, or `null` when the
     * derived store holds none (issue #408).
     *
     * It measures the stored file rather than reading it, so listing a shelf
     * never loads cover bytes; a book whose cover was never derived — one that
     * arrived by **Sync** — keeps its language plaque until it is opened.
     */
    fun coverPathOf(bookId: String): String? = runCatching {
        val path = BookDerivedPaths.cover(bookId)
        if (derived.size(path) == null) null else derived.storedPath(path)
    }.getOrNull()

    /**
     * Writes everything a parse produced for [bookId]: its images (replacing the
     * directory), its cover best-effort, then its text with its length and
     * chapter starts. The cover is decoration, so its failure never fails the
     * write; an image or text failure is propagated to the caller.
     */
    fun putParsed(bookId: String, parsed: ParsedBook) {
        writeImages(bookId, parsed.assets)
        runCatching { putCover(bookId, parsed.cover) }
        textCache.put(bookId, parsed.text)
    }

    /** Stores [length] as [bookId]'s rendered length, repairing an entry a cache lost. */
    fun putLength(bookId: String, length: Int) {
        textCache.putLength(bookId, length)
    }

    /** Writes [text]'s chapter starts unless [bookId] already has them. */
    fun ensureChapters(bookId: String, text: StructuredText) {
        textCache.ensureChapters(bookId, text)
    }

    /** Writes or removes [bookId]'s cover; `null` removes it. */
    fun putCover(bookId: String, bytes: ByteArray?) {
        putOrRemove(BookDerivedPaths.cover(bookId), bytes)
    }

    /** Writes or removes [bookId]'s **Resume snippet**; `null` removes it. */
    fun putSnippet(bookId: String, snippet: String?) {
        putOrRemove(BookDerivedPaths.snippet(bookId), snippet?.encodeToByteArray())
    }

    /** Removes every derived asset [bookId] has, by removing its directory. */
    fun remove(bookId: String) {
        derived.removeUnder(BookDerivedPaths.directory(bookId))
    }

    /**
     * The app-private platform path of [name]'s image for [bookId], or `null`
     * when the id or the name cannot be a safe derived path. `null` says
     * "unaddressable", not "missing": a safe path is returned even before the
     * image exists, and the platform decoder answers for its bytes.
     */
    fun imagePath(bookId: String, name: String): String? =
        runCatching { derived.storedPath(BookDerivedPaths.image(bookId, name)) }.getOrNull()

    private fun writeImages(bookId: String, assets: List<BookAsset>) {
        derived.removeUnder(BookDerivedPaths.images(bookId))
        assets.forEach { asset -> derived.put(BookDerivedPaths.image(bookId, asset.name), asset.bytes) }
    }

    /** Writes [bytes] at [path], or removes the file when they are `null`. */
    private fun putOrRemove(path: String, bytes: ByteArray?) {
        if (bytes == null) derived.remove(path) else derived.put(path, bytes)
    }
}
