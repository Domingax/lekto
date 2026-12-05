package app.lekto.architecture

/**
 * A settings screen's actions are its own: the type is named after the screen,
 * declared beside it, and a settings screen is composed with its actions, never
 * without them (issue #391; docs/development.md, "Naming and placement").
 *
 * The compiler enforces the type at a call site but not the convention: a screen
 * can keep taking another screen's actions through its `actions` parameter, its
 * type can live in another package, and a parameter default lets it render with
 * dead controls. All three are text this rule can read, so the convention fails
 * `check` rather than a review.
 */
internal object ScreenActionRules {

    fun check(repository: Repository): List<Violation> {
        val declared = declaredActions(repository)
        return repository.sources
            .filter { source ->
                source.module == Modules.APP &&
                    source.sourceSet == COMMON_MAIN &&
                    source.packageName == SETTINGS_PACKAGE
            }
            .flatMap { source -> violations(source, declared) }
    }

    /** The `*Actions` types the settings package declares, with the package that holds them. */
    private fun declaredActions(repository: Repository): Set<Pair<String, String>> = repository.sources
        .filter { source -> source.isProduction && source.packageName == SETTINGS_PACKAGE && source.text.isNotEmpty() }
        .flatMap { source ->
            DECLARATION.findAll(CursorScan.masked(source.text)).map { match ->
                source.packageName to match.groupValues[1]
            }
        }
        .toSet()

    private fun violations(source: KotlinSource, declared: Set<Pair<String, String>>): List<Violation> {
        if (source.text.isEmpty()) return emptyList()
        val masked = CursorScan.masked(source.text)
        return SCREEN.findAll(masked).flatMap { match ->
            val name = match.groupValues[1]
            val open = match.range.last
            val close = CursorScan.matchingDelimiter(masked, open, '(', ')')
            val actions = ACTION_PARAM.find(masked.substring(open + 1, close)) ?: return@flatMap emptyList()
            val type = actions.groupValues[1]
            val expected = name.removeSuffix("Screen") + ACTIONS_SUFFIX
            buildList {
                if (type != expected) {
                    add(
                        Violation(
                            Rules.SCREEN_ACTIONS,
                            source.path,
                            "$name takes $type; a screen's actions type is $expected",
                        ),
                    )
                }
                if ((source.packageName to type) !in declared) {
                    add(Violation(Rules.SCREEN_ACTIONS, source.path, "declares no $type beside $name"))
                }
                if (actions.groupValues[2].isNotEmpty()) {
                    add(
                        Violation(
                            Rules.SCREEN_ACTIONS,
                            source.path,
                            "$name gives its actions a default; compose it with its actions",
                        ),
                    )
                }
            }
        }.toList()
    }

    private const val COMMON_MAIN = "commonMain"
    private const val SETTINGS_PACKAGE = "app.lekto.settings"
    private const val ACTIONS_SUFFIX = "Actions"

    private val SCREEN = Regex("""fun\s+(\w+Screen)\s*\(""")
    private val DECLARATION = Regex("""data\s+class\s+(\w+Actions)\b""")
    private val ACTION_PARAM = Regex("""(?<![\w.])actions\s*:\s*(\w+Actions)\s*(=\s*[^,)]*)?""")
}
