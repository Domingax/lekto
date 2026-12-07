package app.lekto.architecture

/** What a module is for, which decides the packages its sources may name. */
enum class ModuleKind { DOMAIN, INTEGRATION, TEST_SUPPORT, APPLICATION, TOOL }

/**
 * The architecture a module must satisfy: where its packages live, and which
 * sibling modules it may depend on, in production and in test.
 */
data class ModulePolicy(
    val path: String,
    val kind: ModuleKind,
    val packageRoot: String,
    val mainDependencies: Set<String>,
    val testDependencies: Set<String>,
)

/** The stable names a [Violation] carries, so a test can assert which rule broke. */
object Rules {
    const val MODULE_POLICY = "module-policy"
    const val MODULE_DEPENDENCY = "module-dependency"
    const val IMPORT_PURITY = "import-purity"
    const val TESTKIT_LEAK = "testkit-leak"
    const val PACKAGE_PLACEMENT = "package-placement"
    const val PACKAGE_OWNERSHIP = "package-ownership"
    const val SOURCE_PLACEMENT = "source-placement"
    const val TEST_PLACEMENT = "test-placement"
    const val UI_TEST_PARITY = "ui-test-parity"
    const val SCREEN_ACTIONS = "screen-actions"
    const val HAND_CURSOR = "hand-cursor"
    const val PRESS_ANSWER = "press-answer"
    const val VOCABULARY_SAVE_FUNNEL = "vocabulary-save-funnel"
    const val SAMPLE_WRITE_FUNNEL = "sample-write-funnel"
    const val FAILURE_KEY = "failure-key"
    const val APP_ENVIRONMENT = "app-environment"
    const val DEPENDABOT_WATCH = "dependabot-watch"
    const val ENGINE_ISOLATION = "engine-isolation"
    const val E2E_FLOW_PLACEMENT = "e2e-flow-placement"
    const val E2E_FLOW_HEADER = "e2e-flow-header"
    const val E2E_STRING_SELECTOR = "e2e-string-selector"
    const val E2E_UNKNOWN_TAG = "e2e-unknown-tag"
}

/**
 * The Gradle module paths, named once so a policy, a rule and a test can refer
 * to the same module without restating the string. A rename is one edit here.
 */
object Modules {
    const val CORE = ":core"
    const val TESTKIT = ":testkit"
    const val WEBDAV = ":integrations:webdav"
    const val ANKI = ":integrations:anki"
    const val OFFLINE_TRANSLATION = ":integrations:offline-translation"
    const val APP = ":app"
    const val DICTIONARIES = ":tools:dictionaries"
    const val CATALOGUE = ":tools:catalogue"
    const val ARCHITECTURE = ":architecture"
}

/**
 * Lekto's architecture, expressed as checks over a [Repository] (ticket #9;
 * AGENTS.md, "Module boundaries you must not cross").
 *
 * The policies are the single source of truth: a module not named here, a
 * module dependency outside a policy — each is a [Violation]. Adding a module
 * or a dependency is therefore a deliberate edit to this list, not an accident
 * the build lets through. The source-level rules live in [PlacementRules] and
 * [ImportRules].
 *
 * The graph is the one in AGENTS.md: the application is the only composition
 * root and depends on `core` and the integrations; the integrations depend on
 * `core` alone; `core` depends on no other module; `tools` and the test-only
 * modules are leaves. Nothing depends on the application.
 */
object LektoArchitecture {

    /** Every module the repository is allowed to have, and what it may reach. */
    val policies: List<ModulePolicy> = listOf(
        ModulePolicy(
            path = Modules.CORE,
            kind = ModuleKind.DOMAIN,
            packageRoot = "app.lekto.core",
            mainDependencies = emptySet(),
            testDependencies = setOf(Modules.TESTKIT),
        ),
        ModulePolicy(
            path = Modules.TESTKIT,
            kind = ModuleKind.TEST_SUPPORT,
            packageRoot = "app.lekto.testkit",
            // The fakes drive the seams they stand in for, and the Anki fake
            // needs the port's types. `testkit` is itself test-scoped, so this
            // edge never reaches production (ARCHITECTURE.md).
            mainDependencies = setOf(Modules.CORE, Modules.ANKI),
            testDependencies = emptySet(),
        ),
        ModulePolicy(
            path = Modules.WEBDAV,
            kind = ModuleKind.INTEGRATION,
            packageRoot = "app.lekto.integrations.webdav",
            mainDependencies = setOf(Modules.CORE),
            testDependencies = setOf(Modules.TESTKIT),
        ),
        ModulePolicy(
            path = Modules.ANKI,
            kind = ModuleKind.INTEGRATION,
            packageRoot = "app.lekto.integrations.anki",
            mainDependencies = setOf(Modules.CORE),
            testDependencies = setOf(Modules.TESTKIT),
        ),
        ModulePolicy(
            path = Modules.OFFLINE_TRANSLATION,
            kind = ModuleKind.INTEGRATION,
            packageRoot = "app.lekto.integrations.offlinetranslation",
            mainDependencies = setOf(Modules.CORE),
            testDependencies = setOf(Modules.TESTKIT),
        ),
        ModulePolicy(
            path = Modules.APP,
            kind = ModuleKind.APPLICATION,
            packageRoot = "app.lekto",
            mainDependencies = setOf(Modules.CORE, Modules.WEBDAV, Modules.ANKI, Modules.OFFLINE_TRANSLATION),
            testDependencies = setOf(Modules.TESTKIT),
        ),
        ModulePolicy(
            path = Modules.DICTIONARIES,
            kind = ModuleKind.TOOL,
            packageRoot = "app.lekto.tools.dictionaries",
            mainDependencies = emptySet(),
            testDependencies = emptySet(),
        ),
        ModulePolicy(
            path = Modules.CATALOGUE,
            kind = ModuleKind.TOOL,
            packageRoot = "app.lekto.tools.catalogue",
            mainDependencies = emptySet(),
            testDependencies = emptySet(),
        ),
        ModulePolicy(
            path = Modules.ARCHITECTURE,
            kind = ModuleKind.TEST_SUPPORT,
            packageRoot = "app.lekto.architecture",
            mainDependencies = emptySet(),
            testDependencies = emptySet(),
        ),
    )

    /**
     * The desktop `*SemanticsTest` files whose Android twin has not landed yet
     * (issue #73). The parity rule below would otherwise fail while the
     * per-screen twins are written, so this is the explicit burn-down list:
     * each twin PR deletes its own entry, and an empty set means the rule has no
     * exceptions. A path here is a deliberate exception, not a silent one.
     */
    val uiTestParityAllowlist: Set<String> = emptySet()

    /** Runs every rule over [repository]; an empty result means it conforms. */
    fun check(repository: Repository): List<Violation> = buildList {
        addAll(checkModulePolicies(repository))
        addAll(checkModuleDependencies(repository))
        addAll(PlacementRules.check(repository))
        addAll(ImportRules.check(repository))
        addAll(UiTestParityRules.check(repository))
        addAll(ScreenActionRules.check(repository))
        addAll(VocabularySaveRules.check(repository))
        addAll(SampleWriteRules.check(repository))
        addAll(FailureKeyRules.check(repository))
        addAll(AppEnvironmentRules.check(repository))
        addAll(HandCursorRules.check(repository))
        addAll(PressAnswerRules.check(repository))
        addAll(EngineIsolationRules.check(repository))
        addAll(E2eFlowRules.check(repository))
    }

    private fun checkModulePolicies(repository: Repository): List<Violation> {
        val declared = repository.modules.map { module -> module.path }.toSet()
        val known = policies.map { policy -> policy.path }.toSet()
        return buildList {
            repository.modules
                .filter { module -> module.path !in known }
                .forEach { module ->
                    add(Violation(Rules.MODULE_POLICY, module.path, "is declared but has no architecture policy"))
                }
            policies
                .filter { policy -> policy.path !in declared }
                .forEach { policy ->
                    add(
                        Violation(
                            Rules.MODULE_POLICY,
                            policy.path,
                            "has a policy but the repository has no such module",
                        ),
                    )
                }
        }
    }

    private fun checkModuleDependencies(repository: Repository): List<Violation> =
        repository.modules.flatMap { module ->
            val policy = policy(module.path) ?: return@flatMap emptyList()
            module.dependencies.mapNotNull { dependency -> dependencyViolation(policy, dependency) }
        }

    private fun dependencyViolation(policy: ModulePolicy, dependency: DeclaredDependency): Violation? {
        val allowed = if (dependency.testScoped) policy.testDependencies else policy.mainDependencies
        if (dependency.path in allowed) return null
        val scope = if (dependency.testScoped) "test" else "production"
        return Violation(
            Rules.MODULE_DEPENDENCY,
            policy.path,
            "$scope dependency on ${dependency.path} is not allowed",
        )
    }

    /** The policy for [module], or null if the module is not part of the architecture. */
    fun policy(module: String): ModulePolicy? = policies.firstOrNull { it.path == module }
}
