package app.lekto.core.language

import app.lekto.core.text.baseLanguage

/**
 * The English name this build shows for a language — a **Reading language** or a
 * **Translation language** (issue #146; ADR-0034) — falling back to the tag
 * itself when the language is unknown. It is deliberately a fixed,
 * locale-independent table rather than the JVM locale, so the surface and its
 * tests read the same on every machine.
 *
 * The app's UI is English today, so the names are English; a localised name would
 * be the platform's, not the domain's, to supply.
 */
fun readingLanguageName(code: String): String = READING_LANGUAGE_NAMES[baseLanguage(code)] ?: code

/**
 * The name a language calls **itself** — the endonym — keyed like
 * [readingLanguageName] by the base tag, so `fr-CA` reads `Français`. Anki decks
 * are named from it (`Lekto::Français`, issue #344), which keeps one deck per
 * reading language readable whichever language the app's own surface is in.
 *
 * A code with no endonym falls back to its English name, then to the tag itself:
 * an unknown language still names a deck rather than failing a send.
 */
fun readingLanguageEndonym(code: String): String {
    val base = baseLanguage(code)
    return READING_LANGUAGE_ENDONYMS[base] ?: READING_LANGUAGE_NAMES[base] ?: code
}

private val READING_LANGUAGE_NAMES: Map<String, String> = mapOf(
    "ar" to "Arabic",
    "cs" to "Czech",
    "da" to "Danish",
    "de" to "German",
    "el" to "Greek",
    "en" to "English",
    "es" to "Spanish",
    "fi" to "Finnish",
    "fr" to "French",
    "he" to "Hebrew",
    "hi" to "Hindi",
    "hu" to "Hungarian",
    "id" to "Indonesian",
    "it" to "Italian",
    "ja" to "Japanese",
    "ko" to "Korean",
    "nl" to "Dutch",
    "no" to "Norwegian",
    "pl" to "Polish",
    "pt" to "Portuguese",
    "ro" to "Romanian",
    "ru" to "Russian",
    "sv" to "Swedish",
    "th" to "Thai",
    "tr" to "Turkish",
    "uk" to "Ukrainian",
    "vi" to "Vietnamese",
    "zh" to "Chinese",
)

private val READING_LANGUAGE_ENDONYMS: Map<String, String> = mapOf(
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
