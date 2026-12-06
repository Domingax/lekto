package app.lekto.architecture

/**
 * The platform's bundle stays at the root (issue #392; ADR-0063): a screen
 * package names the services it consumes, never the whole `AppEnvironment`.
 *
 * Before the rule, `LibraryDestination`, `VocabularyDestination`, `ReaderLoaded`
 * and `GuideDestination` all took `environment: AppEnvironment`, so every screen
 * received all 31 services and nothing said what it used. Handing it down again
 * would compile silently, and the locality the screen modules gained would rot
 * one screen at a time.
 *
 * The root (`app.lekto`: `App.kt` and the platform entry points) and the
 * `app.lekto.platform` package are the two places allowed to name it. Tests are
 * exempt: a suite may build one.
 *
 * The **Guide** is the one screen still naming it: it is composed in `App.kt` and
 * does not own a destination yet (ADR-0063), so the root exemption covers it.
 */
internal object AppEnvironmentRules {

    fun check(repository: Repository): List<Violation> = repository.sources
        .filter { source ->
            source.module == Modules.APP &&
                source.isProduction &&
                !source.packageName.isAllowedToName() &&
                source.namesEnvironment()
        }
        .map { source ->
            Violation(
                Rules.APP_ENVIRONMENT,
                source.path,
                "names AppEnvironment; a screen takes the services it consumes (ADR-0063)",
            )
        }

    private fun KotlinSource.namesEnvironment(): Boolean =
        imports.any { import -> import == ENVIRONMENT || import == "$PLATFORM.*" } ||
            QUALIFIED.containsMatchIn(CursorScan.masked(text))

    private fun String.isAllowedToName(): Boolean = this == ROOT || this == PLATFORM || startsWith("$PLATFORM.")

    private const val ENVIRONMENT = "app.lekto.platform.AppEnvironment"

    private val QUALIFIED = Regex("""\bapp\.lekto\.platform\.AppEnvironment\b""")

    private const val ROOT = "app.lekto"

    private const val PLATFORM = "app.lekto.platform"
}
