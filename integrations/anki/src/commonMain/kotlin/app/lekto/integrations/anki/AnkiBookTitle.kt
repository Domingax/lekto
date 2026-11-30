package app.lekto.integrations.anki

/**
 * The `Book` field's value: the title of the **most recent** book in an entry's
 * history, or `null` when that book is gone (issue #344, "multiple books").
 *
 * [bookIds] is newest last (`VocabularyEntry.bookIds`), so only the last id is
 * consulted. A deleted newest book yields `null` — never an earlier book's
 * title, which would attribute the word to a book it was not last read in — and
 * the caller sends an empty `Book` field.
 */
fun mostRecentBookTitle(bookIds: List<String>, titleOf: (String) -> String?): String? =
    bookIds.lastOrNull()?.let(titleOf)
