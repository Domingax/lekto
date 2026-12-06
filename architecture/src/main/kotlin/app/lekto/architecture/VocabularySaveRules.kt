package app.lekto.architecture

/**
 * Every **Vocabulary entry** save is built by one funnel (issue #388): the
 * reader's panel, the **Guide** and the **Vocabulary** list call
 * `VocabularyWriter`, and no other production file calls
 * `VocabularyEntry.saved(...)`.
 *
 * The compiler cannot see the difference: a second call site compiles, and the
 * duplication that produced three entry constructions before this rule would
 * come back silently. The architecture suite reads the tree, so a stray save
 * fails `check` instead of the next review.
 */
internal object VocabularySaveRules {

    fun check(repository: Repository): List<Violation> = repository.sources
        .filter { source ->
            source.module == Modules.APP &&
                source.isProduction &&
                source.path != FUNNEL &&
                SAVE.containsMatchIn(CursorScan.masked(source.text))
        }
        .map { source ->
            Violation(
                Rules.VOCABULARY_SAVE_FUNNEL,
                source.path,
                "calls VocabularyEntry.saved; every save goes through VocabularyWriter",
            )
        }

    private const val FUNNEL = "app/src/commonMain/kotlin/app/lekto/vocabulary/VocabularyWriter.kt"

    private val SAVE = Regex("""\bVocabularyEntry\s*\.\s*saved\s*\(""")
}
