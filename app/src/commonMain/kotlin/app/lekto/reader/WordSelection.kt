package app.lekto.reader

import app.lekto.core.dictionary.WordLookup

/** The word whose lookup panel is open: the tapped word and its offline result. */
internal data class WordSelection(val tap: WordTap, val result: WordLookup)
