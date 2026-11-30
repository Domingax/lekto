package app.lekto.vocabulary

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.lekto.core.text.WordKey
import app.lekto.core.vocabulary.VocabularyEntry

/**
 * The Vocabulary list's selection mode (issue #344; ticket #351): whether a long
 * press has entered it, which words it holds, and the gestures that move it.
 *
 * It is view state beside the screen's query and filter, and it dies with the
 * screen, so leaving the list leaves selection. [available] is the Anki bridge
 * read once: without it a long press does nothing at all, because there is nothing
 * to select for. The picks are cleared when a filter narrows the list and pruned
 * when a picked word stops being a row, so a send can only take what the reader
 * can see.
 */
internal class SelectionMode(private val available: Boolean) {

    /** Whether the bar and the checkboxes are showing. */
    var selecting by mutableStateOf(false)
        private set

    /** The picked words, in the order they were picked. */
    var selected by mutableStateOf<Set<WordKey>>(emptySet())
        private set

    /**
     * The long press that is the only way in: it enters the mode and picks the
     * pressed row. [onEnter] runs only for a press that landed, so a bridge-less
     * list does nothing at all — not even close a word that was open beside it.
     */
    fun longPress(entry: VocabularyEntry, onEnter: () -> Unit = {}) {
        if (!available) return
        onEnter()
        selecting = true
        selected = selected + entry.key
    }

    /** A tap while selecting: it adds a word or takes it out, and never opens one. */
    fun toggle(entry: VocabularyEntry) {
        selected = if (entry.key in selected) selected - entry.key else selected + entry.key
    }

    /** `Select all`: exactly the filtered rows the screen is showing, never the whole Vault. */
    fun selectAll(entries: List<VocabularyEntry>) {
        selected = entries.mapTo(mutableSetOf()) { entry -> entry.key }
    }

    /** Drops every pick and stays in the mode, so Send (0) is disabled and still in place. */
    fun clear() {
        selected = emptySet()
    }

    /** The close action: the list is a list of words again. */
    fun exit() {
        selecting = false
        selected = emptySet()
    }

    /**
     * Keeps the picks true to the rows. A word the list no longer shows — deleted,
     * levelled out of the filter, or removed by a sync — is dropped; and a list
     * left with no row at all leaves the mode, because an empty or no-match state
     * has its own shape and nothing to pick.
     */
    fun sync(entries: List<VocabularyEntry>) {
        if (entries.isEmpty()) {
            exit()
            return
        }
        val visible = entries.mapTo(mutableSetOf()) { entry -> entry.key }
        if (selected.any { key -> key !in visible }) selected = selected.intersect(visible)
    }
}
