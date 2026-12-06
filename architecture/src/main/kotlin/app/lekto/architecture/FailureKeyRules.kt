package app.lekto.architecture

/**
 * A core failure reaches copy only through its typed mapping (ADR-0065): in `app`
 * production code no file outside the text tables and `FailureKey.kt` may name a
 * `CORE_*` `TextKey` directly.
 *
 * The compiler cannot see the difference — indexing a key compiles — and the
 * defect the rule protects against is a surface that skips the mapping and
 * renders a phrase that no language table agreed to. The architecture suite reads
 * the tree, so a stray index fails `check` instead of the next review.
 */
internal object FailureKeyRules {

    fun check(repository: Repository): List<Violation> = repository.sources
        .filter { source ->
            source.module == Modules.APP &&
                source.isProduction &&
                source.path !in ALLOWED &&
                namesACoreKey(source.text)
        }
        .map { source ->
            Violation(
                Rules.FAILURE_KEY,
                source.path,
                "indexes a CORE_* key; a core failure goes through its typed mapping in FailureKey.kt",
            )
        }

    /** Whether [text] names a `CORE_*` key bare, by import, or by `valueOf`. */
    private fun namesACoreKey(text: String): Boolean =
        CORE_KEY.containsMatchIn(CursorScan.masked(text)) || CORE_KEY_BY_NAME.containsMatchIn(text)

    /** The mapping itself and the two tables (plus the enum declaration) are where the keys live. */
    private val ALLOWED: Set<String> = setOf(
        "app/src/commonMain/kotlin/app/lekto/text/FailureKey.kt",
        "app/src/commonMain/kotlin/app/lekto/text/TextKey.kt",
        "app/src/commonMain/kotlin/app/lekto/text/EnglishTexts.kt",
        "app/src/commonMain/kotlin/app/lekto/text/FrenchTexts.kt",
    )

    private val CORE_KEY = Regex("""\bCORE_""")

    /** A key named through `TextKey.valueOf("CORE_…")`; the string is masked, so match the call raw. */
    private val CORE_KEY_BY_NAME = Regex("""valueOf\s*\(\s*["']CORE_""")
}
