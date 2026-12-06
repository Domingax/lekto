package app.lekto.architecture

/**
 * Every **Sample book** write goes through one funnel (issue #408): the
 * **Guide**'s language answer and the shelf's removal call `SampleWriter`, and
 * no other production file calls `Library.materialise`.
 *
 * The write is a derived-asset write that owns a dispatcher, a failure line and
 * a shelf refresh, so a second call site would duplicate that behaviour and
 * quietly diverge. The compiler cannot see the difference; the architecture
 * suite reads the tree, so a stray write fails `check` instead of the next
 * review.
 */
internal object SampleWriteRules {

    fun check(repository: Repository): List<Violation> = repository.sources
        .filter { source ->
            source.module == Modules.APP &&
                source.isProduction &&
                source.path != FUNNEL &&
                MATERIALISE.containsMatchIn(CursorScan.masked(source.text))
        }
        .map { source ->
            Violation(
                Rules.SAMPLE_WRITE_FUNNEL,
                source.path,
                "calls Library.materialise; every sample write goes through SampleWriter",
            )
        }

    private const val FUNNEL = "app/src/commonMain/kotlin/app/lekto/library/SampleWriter.kt"

    private val MATERIALISE = Regex("""\.\s*materialise\s*\(""")
}
