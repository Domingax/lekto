package app.lekto.integrations.anki

/**
 * The libanki browser-search query the duplicate rule runs before an add
 * (issue #344): the target deck and the note's exact `Key`.
 *
 * `deck:` includes the deck's descendants, which is safe here because no Lekto
 * deck is a prefix of another (`Lekto::Français` vs `Lekto::Español`). Field
 * search is a case-insensitive substring match, so the driver still reads the
 * `Key` field back and compares it exactly before reporting
 * [AnkiSendResult.AlreadyThere].
 *
 * The quoted terms escape `\` and `"`, the two characters the browser syntax
 * treats specially inside a quoted term.
 */
fun duplicateQuery(target: AnkiTarget, key: String): String = duplicateQuery(target.deckName, key)

/**
 * The same query when the deck's stored spelling is already known. The desktop
 * driver resolves it from the deck id, because Anki may adopt a parent's casing
 * and the name a send addresses is the one Anki stored (ticket #432).
 */
internal fun duplicateQuery(deckName: String, key: String): String =
    "deck:\"${escapeSearchTerm(deckName)}\" Key:\"${escapeSearchTerm(key)}\""

private fun escapeSearchTerm(value: String): String = value.replace("\\", "\\\\").replace("\"", "\\\"")
