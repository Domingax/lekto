package app.lekto.architecture

/**
 * The E2E flows are a contract with the installed app (ADR-0066), and nothing
 * compiles it. A Compose suite names a `_TAG` constant, so a rename breaks the
 * build; a Maestro flow names the same string literally, so a rename breaks the
 * nightly lane a day later, or — worse — selects a different node and passes.
 *
 * The flow also runs on a phone whose **App language** the test does not choose:
 * selecting by visible text makes a flow depend on the language the app happens
 * to boot in, which is the language of the device. One flow, one language, until
 * somebody runs it on a French emulator.
 *
 * So the rule pins four facts, each mechanically readable in the YAML text:
 *
 * - a flow lives in `e2e/flows/` (a test) or `e2e/subflows/` (a reusable
 *   sequence), and its file name is kebab-case — the directories are what the
 *   lane runs and what it only ever calls ([Rules.E2E_FLOW_PLACEMENT]);
 * - a top-level flow declares the app it drives and the tags that select it, so
 *   `--include-tags` can never run a file that was meant to be a subflow
 *   ([Rules.E2E_FLOW_HEADER]);
 * - a selector is an `id:`; a visible-text selector is allowed only under a
 *   `# text: <reason>` comment, which keeps each exception a deliberate act
 *   ([Rules.E2E_STRING_SELECTOR]);
 * - every `id:` names a tag the app publishes — a `_TAG` constant's value, or a
 *   tag a screen builds from a documented prefix ([Rules.E2E_UNKNOWN_TAG]).
 */
object E2eFlowRules {

    fun check(repository: Repository): List<Violation> {
        val applicationId = applicationId(repository)
        val tags = publishedTags(repository)
        return repository.textFiles
            // A scratch flow is an instrument, not a test: it is disposable and
            // ignored by git, so policing it would fail `check` for a file the
            // repository does not contain.
            .filterKeys { path -> !path.startsWith("$SPIKE_DIRECTORY/") }
            .flatMap { (path, text) ->
                checkPlacement(path, text, applicationId) +
                    checkSelectors(path, text) +
                    checkTags(path, text, tags)
            }
    }

    /**
     * The `applicationId` the app's build file declares, or `null` when the file
     * is not scanned — a fixture may build a repository without it. The id is
     * read rather than restated so a rename is one edit.
     */
    private fun applicationId(repository: Repository): String? =
        APPLICATION_ID_PATTERN.find(repository.buildFiles[Modules.APP].orEmpty())?.groupValues?.get(1)

    /**
     * Every tag value the app publishes in production code: the `_TAG`
     * constants, plus the prefixes a screen builds a tag from. A computed tag has
     * no literal to find, so its prefix is the contract; the list is the price of
     * the pattern, and a new one is a deliberate edit here.
     */
    private fun publishedTags(repository: Repository): Set<String> = buildSet {
        repository.sources
            .filter { source -> source.module == Modules.APP && source.isProduction }
            .flatMap { source -> TAG_CONSTANT_PATTERN.findAll(source.text).map { it.groupValues[1] } }
            .forEach { tag -> add(tag) }
        addAll(COMPUTED_TAG_PREFIXES)
    }

    private fun checkPlacement(path: String, text: String, applicationId: String?): List<Violation> {
        if (!path.startsWith("$E2E_DIRECTORY/") || !path.endsWith(FLOW_SUFFIX)) return emptyList()
        val tree = when {
            path.startsWith("$FLOWS_DIRECTORY/") -> Tree.FLOW
            path.startsWith("$SUBFLOWS_DIRECTORY/") -> Tree.SUBFLOW
            else -> null
        }
        return when (tree) {
            null -> listOf(
                Violation(
                    Rules.E2E_FLOW_PLACEMENT,
                    path,
                    "sits outside $FLOWS_DIRECTORY/ and $SUBFLOWS_DIRECTORY/, the two trees the lane reads",
                ),
            )

            else -> localisation(path) + header(path, text, applicationId, tree)
        }
    }

    private enum class Tree { FLOW, SUBFLOW }

    private fun localisation(path: String): List<Violation> {
        val name = path.substringAfterLast('/').removeSuffix(FLOW_SUFFIX)
        if (NAME_PATTERN.matches(name)) return emptyList()
        return listOf(Violation(Rules.E2E_FLOW_PLACEMENT, path, "is not named in kebab-case: $name"))
    }

    private fun header(path: String, text: String, applicationId: String?, tree: Tree): List<Violation> = buildList {
        when (tree) {
            Tree.FLOW -> {
                if (!TAGS_PATTERN.containsMatchIn(text)) {
                    add(Violation(Rules.E2E_FLOW_HEADER, path, "declares no tags, so nothing can select it"))
                }
                if (applicationId != null && !text.contains("appId: $applicationId")) {
                    add(Violation(Rules.E2E_FLOW_HEADER, path, "does not declare appId: $applicationId"))
                }
            }

            Tree.SUBFLOW -> if (TAGS_PATTERN.containsMatchIn(text)) {
                add(
                    Violation(
                        Rules.E2E_FLOW_HEADER,
                        path,
                        "is a subflow but declares tags, so --include-tags would run it as a test",
                    ),
                )
            }
        }
    }

    private fun checkSelectors(path: String, text: String): List<Violation> {
        val lines = text.lines()
        return lines.indices.flatMap { index ->
            val match = COMMAND_PATTERN.find(lines[index]) ?: return@flatMap emptyList()
            val inline = match.groupValues[3]
            val indent = match.groupValues[1].length
            val selectsByText = if (inline.startsWith("'") || inline.startsWith("\"")) {
                true
            } else {
                blockSelectsByText(lines, index, indent)
            }
            if (!selectsByText || justifiedAbove(lines, index)) return@flatMap emptyList()
            listOf(
                Violation(
                    Rules.E2E_STRING_SELECTOR,
                    path,
                    "selects by text on line ${index + 1}; use an id: or a `# text: <reason>` comment",
                ),
            )
        }
    }

    /** True when a command's own block carries a `text:` key, the map form of a text selector. */
    private fun blockSelectsByText(lines: List<String>, headerIndex: Int, headerIndent: Int): Boolean = lines
        .subList(headerIndex + 1, lines.size)
        .asSequence()
        .filter { line -> line.isNotBlank() }
        .takeWhile { line -> line.length - line.trimStart().length > headerIndent }
        .any { line -> TEXT_KEY_PATTERN.matches(line.trim()) }

    /** True when the nearest non-blank line above carries the exception and its reason. */
    private fun justifiedAbove(lines: List<String>, index: Int): Boolean {
        for (above in (index - 1) downTo 0) {
            val line = lines[above].trim()
            if (line.isEmpty()) continue
            return line.startsWith(TEXT_EXCEPTION) && line.length > TEXT_EXCEPTION.length
        }
        return false
    }

    private fun checkTags(path: String, text: String, published: Set<String>): List<Violation> =
        ID_PATTERN.findAll(text).mapNotNull { match ->
            val tag = match.groupValues[1]
            // A platform resource id belongs to another app (DocumentsUI's search
            // bar), so no _TAG of ours could publish it and no rename here can
            // break it. The rule polices the tags this repository owns.
            if (tag.startsWith(PLATFORM_ID_PREFIX) || tag.contains(PLATFORM_ID_MARKER)) return@mapNotNull null
            val computed = published.any { candidate -> candidate.endsWith("-") && tag.startsWith(candidate) }
            if (computed || tag in published) return@mapNotNull null
            Violation(
                Rules.E2E_UNKNOWN_TAG,
                path,
                "selects id '$tag', which no app _TAG constant publishes",
            )
        }.toList()

    private const val E2E_DIRECTORY = "e2e"
    private const val FLOWS_DIRECTORY = "e2e/flows"
    private const val SUBFLOWS_DIRECTORY = "e2e/subflows"

    /** The disposable flows a developer writes to answer a question on a device. */
    private const val SPIKE_DIRECTORY = "e2e/spike"
    private const val FLOW_SUFFIX = ".yaml"
    private const val TEXT_EXCEPTION = "# text:"

    /** The prefix every Android resource id outside this app starts with. */
    private const val PLATFORM_ID_PREFIX = "com."

    /** How every Android resource id is qualified, whatever package owns it. */
    private const val PLATFORM_ID_MARKER = ":id/"

    /** Tags a screen builds from a prefix instead of holding as a literal. */
    private val COMPUTED_TAG_PREFIXES = setOf(
        "shell-section-",
        "app-language-",
        "appearance-",
        "guide-band-",
        "guide-language-",
        "library-row-",
        "lookup-mastery-",
        "vocabulary-level-",
    )

    private val NAME_PATTERN = Regex("[a-z0-9]+(-[a-z0-9]+)*")
    private val TAGS_PATTERN = Regex("(?m)^tags:\\s*\\n\\s+-\\s*\\S")
    private val COMMAND_PATTERN = Regex(
        """^(\s*)- (tapOn|assertVisible|assertNotVisible|longPressOn|scrollUntilVisible):\s*(.*)$""",
    )
    private val TEXT_KEY_PATTERN = Regex("""text:\s*["'].*""")
    private val ID_PATTERN = Regex("""\bid:\s*["']?([A-Za-z0-9.*][A-Za-z0-9.:_/*-]*)""")
    private val TAG_CONSTANT_PATTERN = Regex("const val [A-Z0-9_]+_TAG\\b[^\"\\n]*=\\s*\"([^\"]+)\"")
    private val APPLICATION_ID_PATTERN = Regex("applicationId\\s*=\\s*\"([^\"]+)\"")
}
