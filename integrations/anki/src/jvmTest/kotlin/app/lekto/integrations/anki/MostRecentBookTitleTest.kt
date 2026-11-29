package app.lekto.integrations.anki

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The `Book` field's source (issue #344): the newest book in the entry's history
 * wins, and a deleted newest book yields an empty field rather than a stale
 * earlier title.
 */
class MostRecentBookTitleTest {

    @Test
    fun `the last id is the most recent book`() {
        val titles = mapOf("first" to "First Book", "newest" to "Newest Book")

        assertEquals("Newest Book", mostRecentBookTitle(listOf("first", "newest"), titles::get))
    }

    @Test
    fun `a deleted newest book yields nothing rather than an earlier title`() {
        val remaining = mapOf("first" to "First Book")

        assertNull(mostRecentBookTitle(listOf("first", "deleted"), remaining::get))
    }

    @Test
    fun `an entry with no book history yields nothing`() {
        assertNull(mostRecentBookTitle(emptyList()) { "unused" })
    }
}
