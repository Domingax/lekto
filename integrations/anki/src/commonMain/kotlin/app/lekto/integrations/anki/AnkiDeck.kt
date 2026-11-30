package app.lekto.integrations.anki

import app.lekto.core.language.readingLanguageEndonym

/**
 * The deck a language's notes go to: `Lekto::` plus the language's endonym
 * (issue #344), so `fr` is `Lekto::Français`. One deck per **Reading language**;
 * the app offers no override in v1.
 *
 * The endonym is keyed by the base tag (`fr-CA` is `Français`), and an unknown
 * code still produces a deck name from the code itself, so a send never fails
 * because the language table is incomplete.
 */
fun ankiDeckName(language: String): String = "Lekto::${readingLanguageEndonym(language)}"
