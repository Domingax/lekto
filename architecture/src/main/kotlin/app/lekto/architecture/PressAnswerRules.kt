package app.lekto.architecture

/**
 * Every press in `app/src/commonMain` goes through the interaction layer's
 * `Pressable`, `SelectablePressable` or `ToggleablePressable` (ADR-0053;
 * docs/design.md §8).
 *
 * A Material `Button`, `IconButton` or `DropdownMenuItem` paints its own ripple
 * from the centre of a rectangle, and a raw `.clickable`, `.selectable` or
 * `.toggleable` paints nothing at all. Both are the second press language the ADR
 * rejected: the answer is an ink wash from the finger, and it exists once, in
 * `ui/Pressable.kt`. A call site that bypasses the primitive is a violation here
 * rather than a note for review.
 *
 * The rule reads the same masked text as [HandCursorRules]: comments and string
 * literals are blanked, so a label naming a button cannot trip it.
 */
object PressAnswerRules {

    /**
     * The primitive itself is where the raw gestures live. Any other file here is
     * a deliberate exception and must say why in a comment on the entry.
     */
    private val ALLOWLIST = setOf("app/src/commonMain/kotlin/app/lekto/ui/Pressable.kt")

    fun check(repository: Repository): List<Violation> = repository.sources
        .filter { source -> source.module == Modules.APP && source.sourceSet == COMMON_MAIN }
        .filterNot { source -> source.path in ALLOWLIST }
        .flatMap { source -> bypasses(source) }

    private fun bypasses(source: KotlinSource): List<Violation> {
        if (source.text.isEmpty()) return emptyList()
        val masked = CursorScan.masked(source.text)
        return (controlMarkers(masked) + gestureMarkers(masked)).map { marker ->
            Violation(
                Rules.PRESS_ANSWER,
                source.path,
                "the ${marker.name} at line ${lineOf(masked, marker.offset)} bypasses Pressable",
            )
        }
    }

    private fun controlMarkers(masked: String): List<Marker> = CONTROL_PATTERN.findAll(masked).map { match ->
        Marker(match.value.substringBefore('(').trim(), match.range.first)
    }.toList()

    private fun gestureMarkers(masked: String): List<Marker> = GESTURE_PATTERN.findAll(masked).map { match ->
        Marker(".${match.groupValues[1]}", match.range.first)
    }.toList()

    private fun lineOf(masked: String, offset: Int): Int =
        masked.substring(0, offset).count { char -> char == '\n' } + 1

    private data class Marker(val name: String, val offset: Int)

    private const val COMMON_MAIN = "commonMain"

    private val CONTROL_PATTERN = Regex(
        """(?<![\w.])(Button|OutlinedButton|TextButton|FilledTonalButton|ElevatedButton|IconButton|""" +
            """IconToggleButton|DropdownMenuItem)\s*\(""",
    )
    private val GESTURE_PATTERN = Regex("""\.\s*(clickable|toggleable|selectable)\s*[({]""")
}
