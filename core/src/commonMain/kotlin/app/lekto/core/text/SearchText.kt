package app.lekto.core.text

/**
 * [text] folded for search: its canonical form and lower case, both from
 * [normaliseSurface], with the Latin diacritics a reader usually omits dropped,
 * so `miserables` finds `Les Misérables` and `EMILE` finds `Émile`.
 *
 * The fold is shared by the **Library**'s title search and the **Catalogue**'s
 * title-and-author search, so the two screens answer a query the same way.
 */
internal fun foldForSearch(text: String): String = buildString(text.length) {
    normaliseSurface(text.trim()).forEach { character -> append(FOLDED_LATIN[character] ?: character) }
}

/**
 * The Latin letters an accented or ligated character folds to. Casing is folded
 * by [normaliseSurface] first, so only the lower-case forms are named here.
 */
private val FOLDED_LATIN: Map<Char, String> = mapOf(
    'à' to "a", 'á' to "a", 'â' to "a", 'ã' to "a", 'ä' to "a", 'å' to "a",
    'ç' to "c",
    'è' to "e", 'é' to "e", 'ê' to "e", 'ë' to "e",
    'ì' to "i", 'í' to "i", 'î' to "i", 'ï' to "i",
    'ñ' to "n",
    'ò' to "o", 'ó' to "o", 'ô' to "o", 'õ' to "o", 'ö' to "o",
    'ù' to "u", 'ú' to "u", 'û' to "u", 'ü' to "u",
    'ý' to "y", 'ÿ' to "y",
    'æ' to "ae", 'œ' to "oe", 'ß' to "ss",
)
