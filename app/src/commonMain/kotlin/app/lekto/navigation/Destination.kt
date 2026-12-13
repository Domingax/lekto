package app.lekto.navigation

import app.lekto.core.book.Book
import app.lekto.core.book.ReadingSession
import app.lekto.core.catalogue.CatalogueEntry
import app.lekto.text.TextKey
import app.lekto.vocabulary.VocabularyBook

/**
 * The shell's four sections (docs/design.md §6; ADR-0057): **Library**,
 * **Catalogue**, **Vocabulary** and **Settings**. A section is a place the bar
 * offers, not a screen: the screens a section owns (the **Languages** surface,
 * **Appearance**, the attribution screen) are entries inside it, so the bar marks
 * the section while one of its screens is open.
 *
 * **Import** is deliberately absent: it is the Library's action, not a place to
 * go. The **Catalogue** is a place for the opposite reason — it holds books of its
 * own, browsed and searched (ADR-0057).
 */
enum class ShellSection(val label: TextKey) {
    LIBRARY(TextKey.LIBRARY),
    CATALOGUE(TextKey.CATALOGUE),
    VOCABULARY(TextKey.VOCABULARY),
    SETTINGS(TextKey.SETTINGS),
    ;

    /** The section's first screen, which its bar item opens. */
    val root: Destination
        get() = when (this) {
            LIBRARY -> Destination.Library
            CATALOGUE -> Destination.Catalogue
            VOCABULARY -> Destination.Vocabulary()
            SETTINGS -> Destination.Settings
        }
}

/**
 * Where the app is, one value per place, so the back stack holds values rather
 * than a set of flags.
 *
 * [section] is the section the shell marks current, or `null` for a screen that
 * covers the shell: the reader leaves it and is full-screen (docs/design.md §6).
 */
sealed interface Destination {

    /** The section the shell marks while this destination is shown; `null` when it covers the shell. */
    val section: ShellSection?

    /** The Library: the books, the search, the import and the way into a book. */
    data object Library : Destination {
        override val section: ShellSection = ShellSection.LIBRARY
    }

    /**
     * The **Catalogue**: the public-domain books Lekto offers, searched and
     * narrowed by **Reading language** (ADR-0057; docs/design.md §7.9).
     */
    data object Catalogue : Destination {
        override val section: ShellSection = ShellSection.CATALOGUE
    }

    /**
     * One **Catalogue Entry**'s fourth cover (issue #363; docs/design.md §7.9): a
     * pushed screen inside the **Catalogue** section that tells the book and
     * carries the one action that downloads it. The entry travels by value, so
     * Back returns to the list and focus returns to its row.
     */
    data class CatalogueBook(val entry: CatalogueEntry) : Destination {
        override val section: ShellSection = ShellSection.CATALOGUE
    }

    /**
     * The Vocabulary list: the words the reader saved, and — when it was reached
     * from a book's end state — [book], the book it is narrowed to (issue #280).
     * The filter is the value's own, so leaving for the Library and opening the
     * section from the bar lands on the whole vocabulary.
     */
    data class Vocabulary(val book: VocabularyBook? = null) : Destination {
        override val section: ShellSection = ShellSection.VOCABULARY
    }

    /** Settings: the index of everything else, and the way to the surfaces below. */
    data object Settings : Destination {
        override val section: ShellSection = ShellSection.SETTINGS
    }

    /**
     * The **Languages** surface (issue #146): an entry inside **Settings**, not a
     * section (ADR-0034), so the bar keeps Settings current while it is open.
     */
    data object Languages : Destination {
        override val section: ShellSection = ShellSection.SETTINGS
    }

    /** The **Appearance** screen (ADR-0036): an entry inside **Settings**. */
    data object Appearance : Destination {
        override val section: ShellSection = ShellSection.SETTINGS
    }

    /**
     * The **Mastery colours** screen (ADR-0068): the palette editor one tap below
     * **Appearance**, so Back returns to the paper it belongs to.
     */
    data object MasteryColours : Destination {
        override val section: ShellSection = ShellSection.SETTINGS
    }

    /**
     * The **App language** screen (ADR-0034; issue #214): the languages the app
     * ships, chosen a screen away from the index.
     */
    data object AppLanguage : Destination {
        override val section: ShellSection = ShellSection.SETTINGS
    }

    /** The **LLM provider** screen (issue #213): an entry inside **Settings**. */
    data object ProviderSettings : Destination {
        override val section: ShellSection = ShellSection.SETTINGS
    }

    /**
     * The **Translation** screen (issue #370; spec #367): the engine choice and
     * the **Offline translator**'s model card, an entry inside **Settings**.
     */
    data object TranslationSettings : Destination {
        override val section: ShellSection = ShellSection.SETTINGS
    }

    /**
     * The **Offline model** screen (issue #377; spec #367): the model card and its
     * delete dialog, one tap below **Translation**. The row that opens it is the
     * only door to the card now, so the model's download and its removal live
     * where the reader chose to configure them.
     */
    data object TranslationModel : Destination {
        override val section: ShellSection = ShellSection.SETTINGS
    }

    /** The **Vault and sync** screen (issue #213): an entry inside **Settings**. */
    data object VaultSettings : Destination {
        override val section: ShellSection = ShellSection.SETTINGS
    }

    /**
     * The **Anki** settings screen (issue #344; ticket #352): the card choice and
     * the read-only target decks, an entry inside **Settings**.
     */
    data object AnkiSettings : Destination {
        override val section: ShellSection = ShellSection.SETTINGS
    }

    /**
     * The attribution screen (issue #149), reached from the **Languages** surface
     * for the data it offers and from the Settings index (issue #214).
     */
    data object Attribution : Destination {
        override val section: ShellSection = ShellSection.SETTINGS
    }

    /** The **About** screen (issue #214): the version, the licence and the source. */
    data object About : Destination {
        override val section: ShellSection = ShellSection.SETTINGS
    }

    /**
     * The reader over [book]: it covers the shell and has no section of its own.
     *
     * [session] is the opened text when the caller already has it. A shelf tap
     * pushes the destination with the [book] alone, so the reader's transition
     * starts at once and the text loads inside the screen rather than leaving the
     * shelf still while the vault is read.
     */
    data class Reading(val book: Book, val session: ReadingSession? = null) : Destination {
        constructor(session: ReadingSession) : this(session.book, session)

        override val section: ShellSection? = null
    }
}
