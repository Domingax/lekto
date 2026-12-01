package app.lekto.tools.catalogue

/** The project's contact User-Agent, which both catalogue sources accept (ticket #360, #364). */
internal object Contact {

    const val USER_AGENT: String = "Lekto/0.1 (+https://github.com/Domingax/lekto; domingax@etik.com)"
}

private val WHITESPACE = Regex("[\\s\\u00A0]+")

/** The text with runs of whitespace (including a no-break space) collapsed to one space. */
internal fun String?.collapsed(): String = orEmpty()
    .replace(WHITESPACE, " ")
    .trim { character -> character.isWhitespace() || character == '\u00A0' }
