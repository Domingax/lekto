package app.lekto.text

/**
 * The identity of one of the app's own visible strings (ADR-0034): the key a
 * per-language table resolves to the reader's **app language**. A screen, a
 * controller or a platform entry point names a [TextKey]; never a literal, so the
 * one place a string is written is its language table, and adding a language is
 * adding a table rather than editing every screen.
 *
 * A key whose text carries a value — a title, a count — holds `{0}`, `{1}`
 * placeholders [AppTexts.message] fills.
 */
enum class TextKey {
    // Navigation and controls shared across screens.
    LIBRARY,
    CATALOGUE,
    SETTINGS,
    VOCABULARY,
    LANGUAGES,
    ATTRIBUTION,
    BACK,
    DISMISS,
    DELETE,
    CANCEL,
    CLOSE,
    SHOW,
    HIDE,

    /** The label a search field carries, on the Library and on Vocabulary. */
    SEARCH,

    /** The action that empties a search field. */
    CLEAR_SEARCH,

    // Platform file dialogs (the native chrome a reader sees on desktop). The
    // system dialog draws its own filter and buttons, so only a title is ours.
    PICK_BOOK_TITLE,
    EXPORT_VAULT_TITLE,
    IMPORT_VAULT_TITLE,

    // Library.

    /** The empty shelf's heading, in the screen title's serif. */
    LIBRARY_EMPTY_TITLE,

    /** The filled action in the empty state; the header's [IMPORT] is a word, this one carries the action. */
    IMPORT_BOOK,

    /**
     * The shelf's sentence over the first **Sample book**: what to do when the
     * vault holds no book and the sample is there (issue #278, docs/design.md §7.1).
     */
    LIBRARY_FIRST_RUN,

    /** The mark a **Sample book**'s row carries, so the reader knows what it is (issue #278). */
    SAMPLE_MARK,

    /** The confirmation that removes the **Sample book** (issue #278): its title and its action. */
    SAMPLE_DELETE_TITLE,
    REMOVE,

    /** The one line a failed materialisation leaves on the shelf (issue #278). */
    LIBRARY_SAMPLE_FAILED,

    /** The one line a failed removal of the **Sample book** leaves (issue #278). */
    LIBRARY_SAMPLE_REMOVE_FAILED,

    /** What the skeleton rows say to a screen reader while the shelf is being read. */
    LIBRARY_LOADING,

    /** The three **Reading state** filter chips under the search field (issue #200). */
    READING_STATE_UNREAD,
    READING_STATE_IN_PROGRESS,
    READING_STATE_FINISHED,

    /** The empty shelf when the filter hides every book, and the action that clears it (issue #200). */
    LIBRARY_ALL_FINISHED,
    LIBRARY_NO_BOOKS_IN_STATE,
    SHOW_ALL_BOOKS,

    /**
     * The resume block's line: the percentage alone when the book names no
     * **Chapter**, and the same percentage after the chapter otherwise, so the
     * chapter can truncate without taking the number with it (issue #288).
     */
    LIBRARY_BLOCK_PROGRESS,
    LIBRARY_BLOCK_PROGRESS_AFTER_CHAPTER,

    /** The block's line while the book's length is still being measured (issue #288). */
    LIBRARY_BLOCK_MEASURING,
    LIBRARY_BLOCK_MEASURING_AFTER_CHAPTER,

    /** The block's filled action, the only filled control on the Library (issue #288). */
    RESUME,

    /** The heading over the books that did not lead: what is left to read. */
    OTHER_BOOKS,

    IMPORT,
    IMPORTING,
    IMPORT_PROGRESS,
    DELETE_BOOK_TITLE,
    ERROR_DETAIL,
    NO_BOOKS_MATCH_QUERY,

    // The row's second line: the Author when it names one, then the Reading state (issue #287).
    LIBRARY_ROW_PROGRESS,
    LIBRARY_ROW_PROGRESS_WITH_AUTHOR,
    LIBRARY_ROW_NOT_STARTED,
    LIBRARY_ROW_NOT_STARTED_WITH_AUTHOR,
    LIBRARY_ROW_MEASURING,
    LIBRARY_ROW_MEASURING_WITH_AUTHOR,
    LIBRARY_ROW_MEASURING_DESCRIPTION,

    /** A finished book's row: `Author · Finished` (or `Finished`), with no progress rule (issues #200, #287). */
    LIBRARY_ROW_FINISHED,
    LIBRARY_ROW_FINISHED_WITH_AUTHOR,

    // Catalogue (docs/design.md §7.9).

    /** The count beside the Catalogue title, in the singular and the plural; always visible. */
    CATALOGUE_COUNT_ONE,
    CATALOGUE_COUNT_MANY,

    /** The four states an entry can show (issues #362, #363); one word each, no ellipsis. */
    CATALOGUE_STATE_NOT_DOWNLOADED,
    CATALOGUE_STATE_DOWNLOADING,
    CATALOGUE_STATE_FAILED,
    CATALOGUE_STATE_IN_LIBRARY,

    /** `English · Not downloaded`: the language name and the state word in one line. */
    CATALOGUE_ROW_META,

    /** The row's one accessible label, with and without an Author. */
    CATALOGUE_ROW_DESCRIPTION,
    CATALOGUE_ROW_DESCRIPTION_NO_AUTHOR,

    /** The row's tap, named so a screen reader hears the action rather than an anonymous click. */
    CATALOGUE_OPEN,

    /** The chip row's accessible group name; the screen shows no visible heading for it. */
    CATALOGUE_LANGUAGE_FILTER,

    /** A determinate download's whole percentage, shared by the row and the page. */
    CATALOGUE_PERCENT,

    /** The page's done action, its way back, and its failure block's actions. */
    CATALOGUE_READ,
    CATALOGUE_BACK_TO_CATALOGUE,
    CATALOGUE_DOWNLOAD_FAILED,
    RETRY,

    /** The credit line, built from the entry's licence rather than a fixed promise. */
    CATALOGUE_CREDIT_AUTHOR,
    CATALOGUE_CREDIT_PUBLIC_DOMAIN,
    CATALOGUE_CREDIT_LICENSED,

    /** The progress bar's accessible name, naming the book it belongs to. */
    CATALOGUE_DOWNLOAD_PROGRESS,

    /** The book page's action that opens the edition on its source's page. */
    CATALOGUE_SOURCE_PAGE,

    // Vocabulary.
    VOCABULARY_EMPTY_TITLE,
    VOCABULARY_EMPTY,

    /** The saved-word count beside the screen's title, in the singular and the plural. */
    VOCABULARY_COUNT_ONE,
    VOCABULARY_COUNT_MANY,
    ALL_LEVELS,
    MASTERY_UNKNOWN,
    MASTERY_RECOGNIZED,
    MASTERY_FAMILIAR,
    MASTERY_LEARNED,
    MASTERY_KNOWN,
    NO_WORDS_TO_SHOW,
    NO_WORDS_MATCH_QUERY,
    NO_WORDS_MATCH_QUERY_AT_LEVEL,
    NO_WORDS_AT_LEVEL,

    /** What a search that found nothing covers, under the no-match heading. */
    NO_WORDS_MATCH_DETAIL,
    DELETE_WORD_TITLE,
    DELETE_WORD_MESSAGE,

    /** What a row's tap does, for a screen reader: it opens the word's level sheet. */
    CHANGE_LEVEL,

    /** What the reserved level column is for, while no word is open (desktop). */
    VOCABULARY_LEVEL_HINT,

    // Reader.
    PREVIOUS_PAGE,
    NEXT_PAGE,
    READING_PROGRESS,

    /** The end-of-book state: `THE END`, its two actions and the marked state (issue #200). */
    END_OF_BOOK,
    MARK_AS_FINISHED,
    MARK_AS_UNFINISHED,
    BACK_TO_LIBRARY,

    /** The chapter sheet's heading. */
    CHAPTERS,

    /** What the desktop context column says for a book with no chapter list (issue #199). */
    NO_CHAPTERS,

    /** The reader's page says this when the book's text cannot be read. */
    READER_OPEN_FAILED,
    READING_PREFERENCES,
    READING_TEXT,
    READING_FACE,
    READING_FACE_SERIF,
    READING_FACE_SANS_SERIF,
    READING_SIZE,
    READING_SMALLER,
    READING_LARGER,
    READING_MARGINS,
    READING_MARGIN_NARROW,
    READING_MARGIN_COMFORTABLE,
    READING_MARGIN_WIDE,

    // Word lookup panel.
    LISTEN,
    MASTERY,
    NOT_IN_DICTIONARY,
    NO_VOICE_FOR_LANGUAGE,
    NO_VOICE_FOR_UNKNOWN_LANGUAGE,
    TRANSLATE_ONLINE,

    // Phrase lookup panel.
    QUOTED_PHRASE,

    /** The non-blocking prompt shown when no engine is configured, and its way into Settings. */
    NO_ENGINE_PROMPT,

    /** The quiet action that opens the sentence-translation settings from that prompt. */
    CONFIGURE_TRANSLATOR,
    TRANSLATING,
    PROVIDER_RETURNED_NO_TRANSLATION,
    OFFLINE_RETURNED_NO_TRANSLATION,
    NO_TRANSLATION_SERVICE,

    LOADING_MODEL,
    USE_PROVIDER,

    /** The accessible name of the offline header's information icon, which opens the explanation. */
    PHRASE_SENTENCE_INFO,
    WHOLE_SENTENCE_EXPLANATION,

    // The offline translator's panel states (issue #371; #372 refines their next steps).
    TRANSLATION_STOPPED,
    OFFLINE_NOT_INSTALLED,
    OFFLINE_BELOW_FLOOR,
    OFFLINE_LOAD_FAILED,
    OFFLINE_OUT_OF_MEMORY,
    OFFLINE_MODEL_DAMAGED,
    OFFLINE_MODEL_DOWNLOADING,
    OFFLINE_UNAVAILABLE,

    // Settings: sections and their controls.
    SECTION_APPEARANCE,
    SECTION_APP_LANGUAGE,
    SECTION_LANGUAGES,
    SECTION_SYNC,
    SECTION_LLM_PROVIDER,

    /** The **Translation** screen, its configuration rows and its model sub-screen (issue #370; spec #367). */
    SECTION_TRANSLATION,
    SECTION_TRANSLATION_MODEL,
    TRANSLATION_ENGINE_GROUP,
    TRANSLATION_CONFIGURATION_GROUP,
    TRANSLATION_UNAVAILABLE,
    OFFLINE_TRANSLATOR,

    /** The offline engine's line in the phrase panel, naming the answer rather than the engine. */
    OFFLINE_TRANSLATION,
    YOUR_PROVIDER,
    TRANSLATION_INDEX_OFFLINE,
    TRANSLATION_INDEX_BELOW_FLOOR,

    /** An unsupported platform ships no offline services, so the row names the device as the reason. */
    TRANSLATION_INDEX_UNAVAILABLE,
    TRANSLATION_INDEX_CONFIGURE,
    TRANSLATION_PROVIDER_NOT_CONFIGURED,
    TRANSLATION_CONFIGURE_PROVIDER,
    TRANSLATION_MODEL_STATUS_DOWNLOADING,
    TRANSLATION_MODEL_STATUS_CHECKING,
    TRANSLATION_MODEL_STATUS_FAILED,
    TRANSLATION_MODEL_STATUS_NO_SPACE,
    TRANSLATION_MODEL_STATUS_UPDATE,
    MODEL_NOT_DOWNLOADED,
    MODEL_DOWNLOADING_PERCENT,
    MODEL_DOWNLOAD_PROGRESS_DETAIL,
    MODEL_CHECKING,
    MODEL_INSTALLED,
    MODEL_UPDATE_AVAILABLE,
    MODEL_DOWNLOAD_FAILED,
    MODEL_DOWNLOAD_FAILED_DETAIL,
    MODEL_NO_SPACE,
    MODEL_NO_SPACE_DETAIL,
    MODEL_BELOW_FLOOR,
    MODEL_BELOW_FLOOR_DETAIL,
    MODEL_LANGUAGES,
    MODEL_DELETE_TITLE,
    MODEL_DELETE_MESSAGE_PROVIDER,
    MODEL_DELETE_MESSAGE_NO_PROVIDER,
    TRY_AGAIN,

    /** The three group labels of the Settings index (issue #214; docs/design.md §7.5). */
    SETTINGS_GROUP_READING,
    SETTINGS_GROUP_DATA,
    SETTINGS_GROUP_APPLICATION,

    /** The index's **Reading languages** row and its empty value (issue #214). */
    SETTINGS_READING_LANGUAGES,
    SETTINGS_NO_READING_LANGUAGES,

    /** A short value for a row whose screen is not wired in this build (issue #214). */
    SETTINGS_NOT_AVAILABLE,

    /** The value under **LLM provider** once a key is stored (issue #214). */
    PROVIDER_CONFIGURED,

    /** The **About** screen (issue #214). */
    ABOUT,
    ABOUT_VERSION,
    ABOUT_LICENCE,
    ABOUT_SOURCE,

    /** The **Vault and sync** screen's title (docs/design.md §7.6; issue #213). */
    VAULT_AND_SYNC,
    LANGUAGES_SECTION_DESCRIPTION,
    LANGUAGES_BY_LANGUAGE,
    VAULT_SECTION_DESCRIPTION,
    VAULT_UNAVAILABLE,
    EXPORT_VAULT,
    IMPORT_VAULT,
    PROVIDER_UNAVAILABLE,
    PROVIDER,
    BASE_URL,
    API_KEY,
    MODEL,
    CHOOSE_A_PROVIDER,
    KEY_STORED,
    REMOVE_KEY,
    CONNECTION,

    // Appearance screen (ADR-0036).
    THEME_SYSTEM,
    THEME_LIGHT,
    THEME_DARK,
    THEME_SEPIA,

    // Mastery colours screen (ADR-0068): the paper it edits, the four level rows,
    // the sample sentence and the two paper-wide actions.
    SECTION_MASTERY_COLOURS,
    MASTERY_COLOURS_PAPER,
    MASTERY_COLOURS_SYSTEM_PAPER,
    MASTERY_COLOURS_PREVIEW,
    MASTERY_COLOURS_LEVEL,
    MASTERY_COLOURS_DEFAULT,
    MASTERY_COLOURS_DEFAULTS,
    MASTERY_COLOURS_CUSTOM,
    MASTERY_COLOURS_RESET_LEVEL,
    MASTERY_COLOURS_RESET_ALL,
    MASTERY_COLOURS_COPY,
    MASTERY_COLOURS_HEX,
    MASTERY_COLOURS_HEX_INVALID,
    MASTERY_COLOURS_PICKER,
    MASTERY_COLOURS_HUE,
    MASTERY_SAMPLE_UNKNOWN,
    MASTERY_SAMPLE_RECOGNIZED,
    MASTERY_SAMPLE_FAMILIAR,
    MASTERY_SAMPLE_LEARNED,
    MASTERY_SAMPLE_KNOWN,
    MASTERY_PREVIEW_SENTENCE,

    // Sync section.
    SYNC_UNAVAILABLE,
    SERVER_ADDRESS,
    USERNAME,
    APPLICATION_PASSWORD,
    SYNC_NOW,
    DISCONNECT,
    SYNC_LAST_JUST_NOW,
    SYNC_LAST_MINUTE,
    SYNC_LAST_MINUTES,
    SYNC_LAST_HOUR,
    SYNC_LAST_HOURS,
    SYNC_LAST_DAY,
    SYNC_LAST_DAYS,
    SYNC_STATUS_ON,
    SYNC_STATUS_OFF,
    SYNC_STATUS_NOT_SET_UP,

    // Languages surface.
    RELOAD_LIST,
    TRANSLATION_LANGUAGE,
    NOT_SET,
    LANGUAGES_EMPTY_AVAILABLE,
    LANGUAGES_EMPTY_UNAVAILABLE,
    LOADING_LANGUAGES,
    LANGUAGES_LIST_NOT_LOADED,
    DIFFICULTY_NOT_PUBLISHED,
    DOWNLOAD,
    DOWNLOAD_SIZE,
    DOWNLOADING,
    DOWNLOAD_AGAIN,
    DOWNLOAD_DIFFICULTY,
    DOWNLOAD_DICTIONARY,
    DICTIONARY_NOT_PUBLISHED,
    SIZE_KILOBYTES,
    SIZE_MEGABYTES,
    SIZE_GIGABYTES,
    READER_LEVEL,
    SET_READER_LEVEL,
    DICTIONARY_STATUS_NOT_INSTALLED,
    DICTIONARY_STATUS_READY,
    DICTIONARY_STATUS_INCOMPATIBLE,
    DICTIONARY_STATUS_CORRUPT,
    DIFFICULTY_STATUS_NOT_INSTALLED,
    DIFFICULTY_STATUS_READY,
    DIFFICULTY_STATUS_INCOMPATIBLE,
    DIFFICULTY_STATUS_CORRUPT,

    // Attribution screen.
    ATTRIBUTION_DICTIONARY_GRANT,
    ATTRIBUTION_DICTIONARY_NOT_INSTALLED,
    ATTRIBUTION_DIFFICULTY_GRANT,
    ATTRIBUTION_DIFFICULTY_NOT_INSTALLED,
    ATTRIBUTION_CATALOGUE_GRANT,
    ATTRIBUTION_ICONS_GRANT,
    ATTRIBUTION_MODEL_GRANT,
    FIELD_SOURCE,
    FIELD_DATA,
    FIELD_LICENCE,
    FIELD_MODIFICATIONS,
    FIELD_AUTHOR,

    // Messages the app's own controllers produce.
    MESSAGE_IMPORT_FAILED,
    MESSAGE_BOOK_DELETE_FAILED,
    MESSAGE_SAVED,
    MESSAGE_VAULT_EXPORTED,
    MESSAGE_VAULT_IMPORTED,
    MESSAGE_VAULT_EXPORT_FAILED,
    MESSAGE_NOT_A_VAULT,
    MESSAGE_VAULT_UNREADABLE,
    MESSAGE_VAULT_IMPORT_FAILED,
    MESSAGE_PROVIDER_CONNECTED,
    MESSAGE_KEY_REMOVED,
    MESSAGE_SYNC_CONNECTED,
    MESSAGE_SYNC_DISCONNECTED,
    MESSAGE_SYNC_NOT_CONFIGURED,
    MESSAGE_SYNC_NO_PASSWORD,
    MESSAGE_SYNC_PROBE_FAILED,
    MESSAGE_SYNC_PROBE_FAILED_UNKNOWN,
    MESSAGE_SYNC_RUN_FAILED,
    MESSAGE_SYNC_RUN_FAILED_UNKNOWN,
    MESSAGE_DICTIONARY_DOWNLOAD_FAILED,
    MESSAGE_DIFFICULTY_DOWNLOAD_FAILED,
    MESSAGE_LANGUAGES_LOAD_FAILED,

    // The last sync's outcome, in plain language.
    REPORT_SYNCED,
    REPORT_NOTHING,
    REPORT_UP_TO_DATE,
    REPORT_DOWNLOADED,
    REPORT_UPLOADED,
    REPORT_REMOVED,
    REPORT_CARRIED_ONE,
    REPORT_CARRIED_MANY,
    REPORT_RESYNCED,
    REPORT_UNSETTLED,

    // Domain outcomes whose text the app renders (ADR-0034): the keys a core
    // constant is mapped to, so an honest failure reads in the reader's language.
    CORE_SECRET_UNAVAILABLE,
    CORE_LLM_INCOMPLETE,
    CORE_LLM_UNREACHABLE,
    CORE_LLM_REJECTED_KEY,
    CORE_LLM_NOT_FOUND,
    CORE_LLM_RATE_LIMITED,
    CORE_LLM_BAD_REQUEST,
    CORE_LLM_UNKNOWN_MODEL,
    CORE_LLM_MISSING_SESSION,
    CORE_LLM_NO_FUNDS,
    CORE_LLM_SERVER_ERROR,
    CORE_MODELS_INCOMPLETE,
    CORE_MODELS_MISSING_KEY,
    CORE_MODELS_UNSUPPORTED,
    CORE_MODELS_EMPTY,
    CORE_DICTIONARY_NOT_INSTALLED,
    CORE_DICTIONARY_UNKNOWN_LANGUAGE,
    CORE_SPEECH_UNKNOWN_LANGUAGE,
    CORE_SPEECH_NO_ENGINE,
    CORE_SPEECH_FAILED,
    CORE_SPEECH_STARTING,

    // The words a finished book gave the reader (issue #280): the two counts on
    // the end state and the way into the list narrowed to that book.
    END_OF_BOOK_WORDS_ONE,
    END_OF_BOOK_WORDS_MANY,
    END_OF_BOOK_WORDS_KNOWN_ONE,
    END_OF_BOOK_WORDS_KNOWN_MANY,
    SEE_THE_WORDS,

    // The lookup footer's state line (issue #279): a fact when the word is saved,
    // a suggestion when it is not, and an honest failure. The saved and likely
    // texts interpolate the level's name.
    LOOKUP_STATE_SAVED,
    LOOKUP_STATE_LIKELY,
    LOOKUP_STATE_NOT_SAVED,
    LOOKUP_STATE_FAILED,

    // The offline sheet's door out (issue #282): the one quiet action that names
    // where a missing Dictionary pack is installed.
    LOOKUP_INSTALL_DICTIONARY,

    // Sending a saved word to Anki (issue #344; ticket #350): the secondary
    // action, its transient outcomes, one line per typed failure, and the target
    // deck the Vocabulary panel names. ANKI_DECK interpolates the deck's name.
    ANKI_SEND,
    ANKI_SENT,
    ANKI_ALREADY_THERE,
    ANKI_FALLBACK,
    ANKI_FAILED,
    ANKI_FAILED_UNAVAILABLE,
    ANKI_FAILED_PERMISSION,
    ANKI_FAILED_INCOMPATIBLE,
    ANKI_DECK,

    // The Settings index's Anki row when the library holds several Reading
    // languages: it summarises the target decks instead of naming one of them.
    ANKI_DECKS_ONE,
    ANKI_DECKS,

    // Why the Settings index's Anki row cannot be used, in place of the card
    // choice: AnkiDroid itself is missing, or its API is switched off. The
    // desktop line names both causes a local AnkiConnect cannot tell apart — a
    // closed Anki and a missing add-on (tickets #433, #436).
    ANKI_APP_UNAVAILABLE,
    ANKI_API_DISABLED,
    ANKI_UNAVAILABLE,

    // What the desktop Anki screen explains while AnkiConnect cannot be reached
    // (ticket #436): a title, what Anki is, what to install on a computer and on
    // Android — the add-on code is printed, not only linked — the two link
    // labels, and the API-key line the add-on's own setting would otherwise
    // leave unexplained. The box exists nowhere else, and Android supplies no
    // copy for it.
    ANKI_INSTALL_TITLE,
    ANKI_INSTALL_INTRO,
    ANKI_INSTALL_PLATFORMS,
    ANKI_INSTALL_DOWNLOAD,
    ANKI_INSTALL_CONNECT,
    ANKI_INSTALL_API_KEY,

    // Bulk send by long-press selection (issue #344; ticket #351): the selection
    // bar's count and send action, the select-all row with what it covers, the
    // hint under the filters, the two names a row's tap takes while selecting,
    // the way out of selection, and the result sheet's title, three counts,
    // footnote and the one sentence the live region speaks.
    ANKI_SELECTED_COUNT_ONE,
    ANKI_SELECTED_COUNT,
    ANKI_SEND_COUNT,
    ANKI_SELECT_ALL,
    ANKI_FILTERED_COUNT_ONE,
    ANKI_FILTERED_COUNT,
    ANKI_SELECTION_HINT,
    ANKI_SELECT,
    ANKI_DESELECT,
    ANKI_EXIT_SELECTION,
    ANKI_RESULT_TITLE,
    ANKI_RESULT_ADDED_ONE,
    ANKI_RESULT_ADDED,
    ANKI_RESULT_SKIPPED_ONE,
    ANKI_RESULT_SKIPPED,
    ANKI_RESULT_FAILED_ONE,
    ANKI_RESULT_FAILED,
    ANKI_RESULT_ANNOUNCED,

    // The words the context setting had to send as recognition: one line in the
    // sheet and one sentence for the live region (ticket #353).
    ANKI_RESULT_FALLBACK_ONE,
    ANKI_RESULT_FALLBACK,
    ANKI_RESULT_FALLBACK_ANNOUNCED,

    // The cards an unwanted suspension left active: one line in the sheet,
    // because the note landed and the fact is stated once, not once per card
    // (ticket #434).
    ANKI_RESULT_LEFT_ACTIVE_ONE,
    ANKI_RESULT_LEFT_ACTIVE,

    // The Anki settings surface (issue #344; ticket #352): the card choice and
    // its two detail lines, the read-only target deck and note type, and the two
    // notes that say what the choice covers. Route label is SECTION_ANKI.
    SECTION_ANKI,
    ANKI_CARDS_TITLE,
    ANKI_CARDS_BOTH,
    ANKI_CARDS_BOTH_DETAIL,
    ANKI_CARDS_RECOGNITION,
    ANKI_CARDS_RECOGNITION_DETAIL,
    ANKI_CARDS_CONTEXT,
    ANKI_CARDS_CONTEXT_DETAIL,
    ANKI_TARGET_DECK,
    ANKI_TARGET_DECK_NOTE,
    ANKI_NOTE_TYPE,
    ANKI_NOTE_TYPE_VALUE,
    ANKI_SETTINGS_NOTE,
    ANKI_NO_READING_LANGUAGE,

    // The app's one live region (issue #339): a screen change to the reader, which
    // is not one of the shell's places, and a chosen theme. The other three
    // messages reuse the words the screen already shows — a level's name, the
    // Reading progress and "Finished" — so the region and the page cannot drift.
    ANNOUNCE_READING,
    ANNOUNCE_THEME,

    // The first-launch guide (issue #277): the language question, the page's two
    // beats and its four notes, the tap, the reading level, the background
    // download's line, and the shelf's "level not set" reminder.
    GUIDE,
    GUIDE_SKIP,
    GUIDE_CONTINUE,
    GUIDE_LANGUAGE_TITLE,
    GUIDE_LANGUAGE_INTRO,
    GUIDE_PAGE_PLAIN_TITLE,
    GUIDE_PAGE_PLAIN_INTRO,
    GUIDE_PAGE_COLOURED_TITLE,
    GUIDE_PAGE_COLOURED_INTRO,
    GUIDE_TAP_TITLE,
    GUIDE_TAP_INTRO,
    GUIDE_LEVEL_TITLE,
    GUIDE_LEVEL_INTRO,
    GUIDE_START_READING,
    GUIDE_DOWNLOAD_ASSETS,
    GUIDE_DOWNLOAD_TITLE,
    GUIDE_DOWNLOAD_BACKGROUND,
    GUIDE_DOWNLOAD_PREPARING,
    GUIDE_DOWNLOAD_STOP,
    GUIDE_DOWNLOAD_INSTALLED,
    GUIDE_DOWNLOAD_STOPPED,
    GUIDE_DOWNLOAD_FAILED,
    GUIDE_DOWNLOAD_UNAVAILABLE,
    GUIDE_DOWNLOAD_REFUSED,
    GUIDE_DOWNLOAD_LANGUAGE_NOT_OFFERED,
    GUIDE_DOWNLOAD_RETRY,
    GUIDE_DOWNLOAD_RESUME,
    GUIDE_LEVEL_NOT_SET,
    GUIDE_BAND_A1,
    GUIDE_BAND_A2,
    GUIDE_BAND_B1,
    GUIDE_BAND_B2,
    GUIDE_BAND_C1,
    GUIDE_BAND_C2,
    GUIDE_BAND_A1_LINE,
    GUIDE_BAND_A2_LINE,
    GUIDE_BAND_B1_LINE,
    GUIDE_BAND_B2_LINE,
    GUIDE_BAND_C1_LINE,
    GUIDE_BAND_C2_LINE,
}
