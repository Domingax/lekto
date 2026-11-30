package app.lekto.integrations.anki

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

/**
 * The duplicate rule's browser query (issue #344, spike §4): the target deck and
 * the note's exact `Key`, with the two characters libanki treats specially inside
 * a quoted term escaped.
 */
class AnkiDuplicateQueryTest {

    @Test
    fun `the query names the target deck and the key`() {
        assertEquals(
            "deck:\"Lekto::Français\" Key:\"fr:antichambre\"",
            duplicateQuery(AnkiTarget("fr"), "fr:antichambre"),
        )
    }

    @Test
    fun `quotes and backslashes are escaped inside both quoted terms`() {
        // An unknown language falls back to its tag, so the deck name can carry the
        // characters the escape is about even though no endonym does.
        val target = AnkiTarget("we\"ird\\x")

        assertEquals(
            "deck:\"Lekto::we\\\"ird\\\\x\" Key:\"fr:we\\\"ird\\\\x\"",
            duplicateQuery(target, "fr:we\"ird\\x"),
        )
    }
}
