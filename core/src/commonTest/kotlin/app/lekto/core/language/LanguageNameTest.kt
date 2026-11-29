package app.lekto.core.language

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The fixed language-name tables (issue #146; ADR-0034): the English name the
 * surfaces show and the endonym an Anki deck is named from (issue #344). Both
 * are locale-independent, so the assertions read the same on every machine.
 */
class LanguageNameTest {

    @Test
    fun `a known language has an English name and an endonym`() {
        assertEquals("French", readingLanguageName("fr"))
        assertEquals("Français", readingLanguageEndonym("fr"))
        assertEquals("Japanese", readingLanguageName("ja"))
        assertEquals("日本語", readingLanguageEndonym("ja"))
    }

    @Test
    fun `a regional tag folds to its base before it is named`() {
        assertEquals("French", readingLanguageName("fr-CA"))
        assertEquals("Français", readingLanguageEndonym("fr-CA"))
        assertEquals("Portuguese", readingLanguageName("pt_BR"))
        assertEquals("Português", readingLanguageEndonym("pt_BR"))
    }

    @Test
    fun `every offered language has an endonym`() {
        // The deck names are user-visible, so a missing entry would silently turn
        // one into its English name; the table is pinned whole instead.
        val expected = mapOf(
            "ar" to "العربية",
            "cs" to "Čeština",
            "da" to "Dansk",
            "de" to "Deutsch",
            "el" to "Ελληνικά",
            "en" to "English",
            "es" to "Español",
            "fi" to "Suomi",
            "fr" to "Français",
            "he" to "עברית",
            "hi" to "हिन्दी",
            "hu" to "Magyar",
            "id" to "Bahasa Indonesia",
            "it" to "Italiano",
            "ja" to "日本語",
            "ko" to "한국어",
            "nl" to "Nederlands",
            "no" to "Norsk",
            "pl" to "Polski",
            "pt" to "Português",
            "ro" to "Română",
            "ru" to "Русский",
            "sv" to "Svenska",
            "th" to "ไทย",
            "tr" to "Türkçe",
            "uk" to "Українська",
            "vi" to "Tiếng Việt",
            "zh" to "中文",
        )

        assertEquals(expected, expected.keys.associateWith(::readingLanguageEndonym))
    }

    @Test
    fun `an unknown code falls back to the tag`() {
        assertEquals("tlh", readingLanguageEndonym("tlh"))
        assertEquals("xx-YY", readingLanguageEndonym("xx-YY"))
        assertEquals("xx-YY", readingLanguageName("xx-YY"))
    }
}
