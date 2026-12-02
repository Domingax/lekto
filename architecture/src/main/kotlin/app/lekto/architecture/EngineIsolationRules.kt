package app.lekto.architecture

/**
 * The offline translator's engine is named by one module and no other (spec
 * #367; ticket #369). [ImportRules] only polices `app.lekto.*` and `android.*`,
 * so it cannot stop `core` from adding `com.llamatik:core-android`; this rule
 * reads each module's build file and fails any module but
 * `:integrations:offline-translation` that names the engine.
 *
 * Both the coordinate and the version-catalog alias are caught: a module can
 * reach Llamatik either way, and the catalog `libs.llamatik.*` is just a
 * shorthand for the same dependency.
 */
object EngineIsolationRules {

    /** Every module but the adapter that names the engine, as [Violation]s. */
    fun check(repository: Repository): List<Violation> = repository.buildFiles.mapNotNull { (module, buildFile) ->
        if (module == Modules.OFFLINE_TRANSLATION) return@mapNotNull null
        if (!namesEngine(buildFile)) return@mapNotNull null
        Violation(
            Rules.ENGINE_ISOLATION,
            module,
            "names the Llamatik engine; only ${Modules.OFFLINE_TRANSLATION} may declare it",
        )
    }

    private fun namesEngine(buildFile: String): Boolean {
        val withoutComments = GradleBuildFile.stripComments(buildFile)
        return ENGINE_MARKERS.any { marker -> withoutComments.contains(marker, ignoreCase = true) }
    }

    private val ENGINE_MARKERS = listOf("com.llamatik", "libs.llamatik")
}
