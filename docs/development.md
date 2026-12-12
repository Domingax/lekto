# Development

How Lekto is built, tested and gated. Platform packaging is in
[`platforms.md`](platforms.md); the dictionary and catalogue pipelines are in
[`dictionary-pipeline.md`](dictionary-pipeline.md) and
[`catalogue-pipeline.md`](catalogue-pipeline.md).

## Toolchain

The JDK, Gradle, Kotlin, AGP, Compose and dependency versions are pinned in
`gradle/libs.versions.toml` and the wrapper. The wrapper provisions Gradle and
the JDK; a clean checkout needs only a JVM. Change a version in the catalog.

## Commands

```sh
./gradlew check                          # landing gate: build, tests, quality gates
./gradlew :core:jvmTest --tests "app.lekto.core.epub.XhtmlBlocksTest"
./gradlew :app:desktopTest --tests "app.lekto.reader.ReaderTextTest"
./gradlew :core:jvmTest :app:desktopTest :architecture:test   # module pass
./gradlew :core:jvmTest --rerun          # force a re-run
./gradlew check -Plekto.android=false    # JVM/desktop only, no Android SDK
./gradlew checkDependencyLicences        # licence gate, separate task
./gradlew koverXmlReport                 # merged coverage report
./gradlew ktlintFormat                   # format the tree in place
scripts/ci-wait 123                      # block on a PR's checks, then print them
scripts/maestro-install                  # the pinned E2E CLI, digest checked
scripts/maestro-run e2e/flows --include-tags core   # the E2E flows, phone first, emulator else
```

`check` builds every module, runs every JVM suite and enforces ktlint and detekt.
The Android host lanes and `:app:lint` join when an Android SDK is present. It is
the landing gate; the workflow that schedules it lives in
[`deliver-spec`](../.agents/skills/deliver-spec/SKILL.md), not here.

`scripts/gradlew-locked` refuses `check` on a `feat/*` or `fix/*` branch, because
that is the iteration loop where only the touched suites should run. The landing
gate runs it on purpose:

```sh
LEKTO_FINAL_GATE=1 scripts/gradlew-locked check -Proborazzi.test.verify=true
```

Every permitted run is appended to `${TMPDIR:-/tmp}/lekto-final-gates.log`, so a
branch that repeats it is visible; a lock wait of two seconds or more is appended
to `${TMPDIR:-/tmp}/lekto-gradle-waits.log`, so contention between worktrees is
measured. A merge or review of an unchanged tree does not rerun `check`; CI
validates it.

Two Gradle builds on one machine start two daemons, each with its own heap. Run
one build at a time across worktrees and do not enable `--parallel`.

Agent builds go through `scripts/gradlew-locked`: it takes the machine-wide
lock, nices the build, caps workers at two and uses 2 GB for Gradle and 1.5 GB
for Kotlin. Do not call `./gradlew` directly from an agent.

### Waiting for CI

After a push, wait for the pull request's checks with one blocking command:

```sh
scripts/ci-wait <pr>
```

It wraps `gh pr checks --watch` and prints the final table. Do not poll with
`sleep`: the `sonar` lane runs after `fast`, so the Sonar read is only ready once
the whole suite has finished. `scripts/sonar-pr --wait` performs that wait itself.

## Quality gates

`./gradlew check` fails the build on any formatting or static-analysis violation;
neither tool is allowed to degrade to a warning. The gates are wired in the root
`build.gradle.kts` and apply to every project, including the root
`*.gradle.kts` scripts.

- **ktlint** (MIT) formats and lints every Kotlin file. `./gradlew ktlintFormat`
  rewrites the tree in place; `./gradlew ktlintCheck` only reports. The engine is
  pinned in the version catalog so the formatter does not drift under the Gradle
  plugin. It writes one Checkstyle XML report per source set under
  `build/reports/ktlint/`; the build merges them for SonarCloud.
- **detekt** (Apache-2.0) enforces `config/detekt/detekt.yml`, layered on top of
  detekt's defaults. The tuned rules bound cyclomatic and cognitive complexity,
  function and class size, ban dead code and reject orphaned
  `TODO:`/`FIXME:`/`STOPSHIP:` markers. The Analysis-API rules need a classpath,
  so they run once per Kotlin compilation.

The code style is declared once in the committed **`.editorconfig`**
(`ktlint_code_style = intellij_idea`); editors that understand EditorConfig pick
it up with no further setup, and ktlint reads it as its source of truth. Both
tools are AGPL-compatible (ADR-0011).

### Architecture tests

The `architecture` module turns the module boundaries and naming conventions into
tests, so a violation fails `check` instead of waiting for review. The rules and
allowed arrows are in [`ARCHITECTURE.md`](../ARCHITECTURE.md); the naming and
placement rules are in [naming and placement](#naming-and-placement).
The suite adds no dependency: it reads `settings.gradle.kts`, each module's
`build.gradle.kts`, every Kotlin file and the dependency manifests into a pure
model. ADR-0013 records the decision.

### Dependency licences

`./gradlew checkDependencyLicences` reads every dependency's declared licence and
fails on one that is not allowed. The policy, the test-only exceptions and the
hand-reviewed overrides live in `config/dependency-licences.txt`; the verdict per
dependency is written to `build/reports/dependency-licences.txt`. It is a task of
its own, not part of `check`, because it resolves dependency metadata at execution
time, which the configuration cache cannot store. See
[`dependencies.md`](dependencies.md).

The gate reads Gradle metadata, so it does not see a copy of third-party work
checked into the tree. The icon set is such a copy: it adds no coordinate, and
its ISC and Feather/MIT notices live in `THIRD-PARTY-NOTICES.md`.

### Coverage and the quality gate

Coverage is measured with **Kover** (Apache-2.0), JetBrains' Kotlin coverage
engine and the KMP-native alternative to JaCoCo. The root project is Kover's
*merging* module, so one report covers `core`, `integrations/webdav`,
`integrations/anki`, `integrations/offline-translation` and `app`.
The `koverXmlReport` task runs the JVM tests it needs and writes a
JaCoCo-compatible report to
`build/reports/kover/report.xml`. Applying Kover instruments the JVM test runs, so
`./gradlew check` measures coverage as it goes; the report is written only when
the report task is invoked. `testkit`, `tools/dictionaries`, `tools/catalogue` and
`architecture` are not aggregated — the first three never ship or are standalone,
and the last is test scaffolding.

**SonarCloud** ingests that coverage report plus the ktlint and detekt findings,
then evaluates its **quality gate on new code** — new-code coverage, duplicated
lines and code smells. The `fast` CI job generates all three reports and uploads
them; the `sonar` job downloads them and runs the scan, so the build and its tests
happen once.

`sonar-project.properties` names the merged reports;
`verifySonarReportPaths` checks them in `check`. `sonar.qualitygate.wait=true`
makes the scan wait for the gate, and the job blocks a pull request once branch
protection on `main` requires it.

The scanner runs as a GitHub action, not a Gradle plugin, so nothing SonarCloud
owns enters the build; Kover is the only new build dependency (AGPL-compatible,
ADR-0011). A fork carries no `SONAR_TOKEN`, so the scan is skipped there and only
the reports are produced. ADR-0012 records the decision.

`scripts/sonar-pr` reads the pull request's quality gate and open issues from the
SonarCloud API. It never scans or edits anything: it is the detailed read that
belongs beside the reviews, on the frozen commit, so every finding is fixed in one
commit instead of one push per finding. `--wait` blocks on the pull request's
checks first, so the read never sees a stale scan. The project key comes from
`sonar-project.properties`; the script exits non-zero when the API call fails,
never when it finds issues.

## What runs where

| Suite | Source set | Task | Needs |
| ----- | ---------- | ---- | ----- |
| Domain + properties | `core/commonTest` | `:core:jvmTest` | a JVM |
| Android host tests | `core/androidHostTest` | `:core:testAndroidHostTest` | a JVM + an Android SDK |
| UI semantics and desktop composition | `app/desktopTest` | `:app:desktopTest` | a JVM |
| UI on Android | `app/androidUnitTest` | `:app:testDebugUnitTest` | a JVM + an Android SDK |
| UI goldens | `app/desktopTest` | `:app:desktopTest` with `-Proborazzi.test.verify=true`, or `:app:verifyRoborazziDesktop` | a JVM |
| Architecture | `architecture/src/test` | `:architecture:test` | a JVM |
| Dictionary pack | `tools/dictionaries/src/test` | `:tools:dictionaries:test` | a JVM |
| Catalogue pipeline | `tools/catalogue/src/test` | `:tools:catalogue:test` | a JVM |
| Catalogue asset | `tools/catalogue/src/test`, `core/jvmTest` | `:tools:catalogue:test` (its source goldens and the built-twice byte identity), `:core:jvmTest` (the shipped asset still reads) | a JVM |
| WebDAV integration | `integrations/webdav/src/jvmTest` | `:integrations:webdav:jvmTest` | a JVM; the container cases add Docker and skip without |
| WebDAV on Android | `integrations/webdav/src/androidHostTest` | `:integrations:webdav:testAndroidHostTest` | a JVM + an Android SDK |
| Anki integration | `integrations/anki/src/jvmTest` | `:integrations:anki:jvmTest` | a JVM |
| Anki on Android | `integrations/anki/src/androidHostTest` | `:integrations:anki:testAndroidHostTest` | a JVM + an Android SDK |
| Offline translator | `integrations/offline-translation/src/jvmTest` | `:integrations:offline-translation:jvmTest` | a JVM |
| Offline translator native smoke | `integrations/offline-translation/src/jvmTest` | the same task with `-Plekto.native.smoke=true` | a JVM; opt-in, no network |
| Offline translator on Android | `integrations/offline-translation/src/androidHostTest` | `:integrations:offline-translation:testAndroidHostTest` | a JVM + an Android SDK |
| Android instrumented | `app/androidInstrumentedTest` | `:app:connectedCheck` | an emulator (nightly) |
| E2E flows | `e2e/flows` | `maestro test` in `e2e-android.yml` | an emulator (API 34) |

The Android host lanes require the SDK. Without one, the modules build as JVM-only
and those lanes are skipped; `check` still runs the rest.

## Lane schedule

The table above is the whole matrix. Which columns run depends on where the change
is:

| Moment | Lanes | How |
| ------ | ----- | --- |
| Iteration | touched desktop suite, its Android twin class, architecture, ktlint and detekt — plus `scripts/maestro-run` when the question is about the device | targeted `--tests` calls |
| Landing | every lane plus the goldens | `LEKTO_FINAL_GATE=1 scripts/gradlew-locked check -Proborazzi.test.verify=true` |
| CI | every lane plus coverage and the unsigned release APK | the `fast` lane in `.github/workflows/ci.yml` |
| Nightly | instrumented Android, and the E2E `core` flows | `nightly.yml` on an emulator |

The Android host lanes are 46 % of the test time (161 s of 351 s on the last full
run), so iteration runs only the twin class of the screen it touched, not the
whole lane. The full lane still runs at landing and in CI: an Android-only
constraint is caught there, not on every edit. The `check` task remains the one
landing gate; its schedule is in
[`deliver-spec`](../.agents/skills/deliver-spec/SKILL.md).

## The native smoke lane

The desktop **Offline translator** needs a proof that Llamatik's native library
loads and generates on each OS it ships, which no fake can give. The proof is one
opt-in JVM test, `LlamaBridgeEngineSmokeTest`, in
`integrations/offline-translation/src/jvmTest`: it loads the committed 1.13 MiB
`stories260K` fixture under `src/jvmTest/resources/gguf/` and asserts non-empty
generation. Its output is nonsense by design, so the test proves the native, not
a translation.

The test is disabled unless `-Plekto.native.smoke=true` is passed; the build
forwards the property to the test JVM, so `jvmTest` and `check` skip it before
the native library loads. It needs no network: the fixture is committed, and its
URL, commit, SHA-256 and licence are in the README beside it. It skips on macOS
x64, which the JVM artefact does not cover.

```sh
scripts/gradlew-locked :integrations:offline-translation:jvmTest \
    --tests "*LlamaBridgeEngineSmokeTest" -Plekto.native.smoke=true
```

The CI `native-smoke` job runs that line on `ubuntu-latest`, `windows-latest` and
`macos-15` (arm64), after `fast`. It is not part of `check` and is not required
for merging until it has a green history.

## UI lanes

The UI-semantics suite lives in `desktopTest`, not `commonTest`, because the
Compose Multiplatform common test API cannot run under Android's local host test
configuration; the desktop composition test sits beside it in the same source set.
The same screens run under Robolectric in `app/androidUnitTest`
(`:app:testDebugUnitTest`, wired into `check`), so an Android-only constraint is
not left to the desktop lane.

Every `*SemanticsTest.kt` under `app/src/desktopTest` has a same-named twin under
`app/src/androidUnitTest`; the architecture suite enforces the pair. The
`LektoArchitecture.uiTestParityAllowlist` names screens whose twin has not landed
yet; it is empty.

## Android host lane

Five host lanes run platform code on a simulated Android runtime through
Robolectric, on the host JVM and with no emulator:

- `core/androidHostTest` (`:core:testAndroidHostTest`);
- `app/androidUnitTest` (`:app:testDebugUnitTest`);
- `integrations/webdav/androidHostTest`
  (`:integrations:webdav:testAndroidHostTest`);
- `integrations/anki/androidHostTest`
  (`:integrations:anki:testAndroidHostTest`);
- `integrations/offline-translation/androidHostTest`
  (`:integrations:offline-translation:testAndroidHostTest`).

All five are part of `check` when the Android SDK is present, and the `fast` CI
lane runs them. The app's release unit-test variant is disabled: the Compose test
rule's host Activity is debug-only.

`core`'s lane drives the whole `EpubParser` pipeline through Android's own XML
parser (`org.apache.harmony.xml.parsers.DocumentBuilderFactoryImpl`) and imports
a real book (`pg1952.epub`). Robolectric does not shadow `javax.*`, so the test
instantiates Android's factory explicitly; the host JDK's Xerces would hide the
difference. The lane is the platform guard for the parser hardening:
`XmlHardening` must tolerate a feature the platform rejects, and a plain
`setFeature` fails this lane.

The `app` lane renders the Compose UI on the runtime Android uses. It catches
constraints the desktop lane cannot, such as a `LazyColumn` key that must be
Bundle-saveable. The reader page and the whole application's flows
(`AppSemanticsTest`, `AppVaultSemanticsTest`) run there through the same `App()`
composable; taps are taken from the text layout (`GetTextLayoutResult`), not from
guessed pixels.

The `integrations/anki` lane drives the AnkiDroid `ContentProvider` driver
against a fake provider registered under AnkiDroid's authority. It proves the
provisioning sequence — deck, `Lekto` note type, note insert, duplicate search
and card suspension — without AnkiDroid installed and without an emulator. The
module and its lanes are in
[`integrations/anki`](../integrations/anki/src/androidHostTest/kotlin/app/lekto/integrations/anki/AnkiDroidBridgeTest.kt);
a device run stays manual.

The desktop driver's contract is proved in
`integrations/anki/src/jvmTest` (`:integrations:anki:jvmTest`): a scripted
transport covers the action sequence and the failure mapping, and one real
`HttpServer` on an ephemeral port pins the wire format, a refused port and a
timeout. What CI cannot prove is behaviour against a real collection, so that
stays manual. `scripts/anki-spike.sh` posts version-6 requests to
`127.0.0.1:8765`, records what a real collection does, and asks before removing
anything it created; it covers the facts the docs do not settle — a note type
with a field no template references, exactness of a `Key` search, the
add-then-suspend round trip, and deck-name case adoption — and writes its
findings to
[`docs/research/anki-connect-spike-findings.md`](research/anki-connect-spike-findings.md).
The spike's cleanup was declined during the recorded run, so the findings state
what was removed afterwards and what stayed behind.

Robolectric (MIT) and JUnit 4 (EPL-1.0) are test-scope and never linked into the
shipped application. The first host run downloads Robolectric's `android-all`
runtime from Maven Central; later runs reuse it.

## E2E lane (Android)

Maestro (Apache-2.0) drives the **installed app** on a real Android runtime through
the platform's accessibility tree (ADR-0066). It reaches what Robolectric cannot:
the system file picker, a kill and a relaunch, the signed APK.

`e2e/flows/` holds one flow per journey, `e2e/subflows/` the shared sequences. Tags:
`core` (never leaves the app), `system-ui` (drives DocumentsUI), `geometry` (taps a
point). A selector is an `id:` naming a Compose `testTag`, published by
`MainActivity` with `testTagsAsResourceId`; visible text needs a `# text: <reason>`
comment; every step carries a `label:`. `:architecture:test` enforces all of it.

- a word is tapped by **point**: the reader draws a page as one `Text`, and the
  point is computed on a 1080×2400 Pixel-class screen;
- `maestro test` exits zero when no flow matches, so the lane fails a run that
  played no flow;
- a failing step leaves screenshots, the hierarchy and the logcat under
  `build/maestro/`.

`e2e/maestro-version.txt` and `e2e/maestro-sha256.txt` pin the CLI;
`scripts/maestro-install` checks the digest. It sits outside the Gradle licence
gate, so the pin is reviewed by hand ([dependencies.md](dependencies.md)).

Nightly runs `core` on the debug APK; `release.yml` will run the same flows on the
signed one. Never a pull-request gate. Locally, `scripts/maestro-run` takes a
plugged-in phone over an emulator, and `lekto-emulator` starts the API 34 profile
otherwise. A scratch flow under `e2e/spike/` is an instrument, not a test: it
becomes a flow in `e2e/flows/` or is deleted.

## Golden images

The goldens are Roborazzi images recorded from `app/desktopTest` and committed
under `app/src/desktopTest/goldens/`. The desktop target renders with the host's
Skia, so the goldens are deliberately text-free: a golden that renders text would
depend on the fonts installed where it was recorded and would not verify on
another machine. The committed set is the theme, mastery, reader, library, lookup,
vocabulary, settings, languages, guide and launcher plates, plus the interaction
layer's own `pressable-*`, `screen-host-*`, `sheet-*`, `scroll-edge-*` and
`snackbar-*` families; that directory is the catalogue.

Record or update one family with
`scripts/gradlew-locked :app:recordRoborazziDesktop --tests "<GoldenTest>"`;
verify one with
`scripts/gradlew-locked :app:desktopTest -Proborazzi.test.verify=true --tests "<GoldenTest>"`.
The CI `fast` lane instead passes `-Proborazzi.test.verify=true` to `check`, so
every golden is compared in the `desktopTest` run `check` already triggers.
Recording the whole task re-records every plate and pays for the whole suite;
name the class you changed. `app/build.gradle.kts` sets `separateOutputDirs`, so
the record and verify tasks cannot race.

A still golden pins one frame; the `pressable-frame-*` family pins the motion
itself, sampling the press at 0, 60, 120 and 240 ms and the release at 0, 80, 160
and 240 ms. Read the eight plates in order as the contact sheet of a tap before
reviewing a change to the interaction layer — the eye catches a jump that no
single state plate shows.

A golden pins a colour; `MasteryPaletteContrastTest` pins its readability. The
shipped mastery ramps keep a 4.5:1 floor against the paper and a 1.25:1 floor
between any two coloured levels, on every **App theme**; the reader's own palette
(ADR-0068) is exempt from both and measured by nothing.

## WebDAV integration lane

`integrations/webdav/src/jvmTest` runs the `SyncTarget` contract against:

- an Apache `mod_dav` server through Testcontainers. The image is pinned by
  digest. The class is annotated `@Testcontainers(disabledWithoutDocker = true)`,
  so a machine or runner without Docker skips it instead of failing.
- `testkit`'s `FakeWebDavServer`, an in-process server that speaks `MKCOL`,
  `PROPFIND`, `GET`, `HEAD`, `PUT`, `DELETE`, Basic auth, ETags and the
  conditional headers (`If-None-Match`, `If-Match`, and the DAV `If`). It also
  covers the driver's fallbacks: a `PUT` without an ETag forces `HEAD`; a
  configurable `MKCOL` status pins collection existence; a mode refuses the DAV
  `If` header while honouring `If-Match`; and the `GET` count pins the listing's
  re-read avoidance.

The Android host lane runs the same contract through the OkHttp transport against
the same fake, under Robolectric. The fake's `com.sun.net.httpserver` is a
host-JVM API; because Robolectric runs on the host JVM, the fake stays one
implementation.

The nightly instrumented lane runs `AppInstrumentedTest` on an emulator: the app
launches on the real Android runtime, opens the Library and navigates to
Vocabulary. It stays off the critical path. Device-only integrations (SAF, TTS,
Keystore) are not covered by an instrumented test.

## The framework

- **`kotlin.test`** — assertions everywhere, as the baseline. On the JVM it maps
  to JUnit 5.
- **Kotest** — the spec style (`FunSpec`), matchers (`shouldBe`), and property
  testing (`forAll`/`checkAll`). It runs on the JUnit Platform.
- **Turbine** — flow assertions (`flow.test { … }`) that fail instead of hanging
  and assert the flow is complete.
- **`kotlinx-coroutines-test`** — `runTest`, `TestScope` and virtual time.

All four are test-scope. JUnit Platform / Jupiter are EPL-2.0 and not
GPL-compatible; they are safe only because they are never linked into the shipped
app. Keep every JUnit type out of production code. See
[`dependencies.md`](dependencies.md).

## Deterministic seams

Time, identifiers and randomness are the only ways non-determinism enters the
domain. Each is an injected parameter, never an ambient global:

| Seam | Production | Test (in `testkit`) |
| ---- | ---------- | ------------------- |
| Time | `Clock.System` | `TestClock` |
| Identifiers | `UuidIdGenerator` | `SequentialIdGenerator` |
| Randomness | `Random.Default` | `Random(seed)` |

`app.lekto.core.Seams` bundles the three so they can be threaded as one value;
`Seams.system()` is the production wiring and `deterministicSeams()` is the test
wiring. The domain never reads a wall clock or a global RNG directly.

Dispatchers are the same kind of seam. The sync engine takes none of its own:
`sync` is a `suspend` function that runs on the caller's context, so
`kotlinx-coroutines-test` supplies the virtual time. Code that must move work off
the caller's thread takes a `CoroutineDispatcher` parameter.

A test must also wait for the work it means to observe. A surface that renders a
provisional state lets a test run ahead of it; the suite waits for the settled
state with `AWAIT_DISPATCHED_WORK_MILLIS`, and `testkit`'s fakes can hold work in
flight (`InMemoryLanguageCatalog.whileInFlight`) so the race is proved on an idle
machine.

Every assertion after an asynchronous write waits for the fact first: a
`performClick()` that saves or sends is followed by `waitUntil { … }` on the
settled text or state, never by an immediate `assertIsDisplayed()`. The display
assertion comes after the wait, so it still proves the fact is visible; it just
no longer races the write.

The window insets are a seam of the same kind: `App` takes a `WindowInsets` that
defaults to `WindowInsets.safeDrawing`. `AppWindowInsetsSemanticsTest` injects a
known strip and asserts every screen's chrome clears it, on both lanes.

## Test levels

Every change lands with a test at the level its surface demands.

| Change surface | Level | Where |
| -------------- | ----- | ----- |
| A domain invariant — merge, identity, tokenisation, serialise/parse | property test over generated data | `core/commonTest` |
| A seam — `SyncTarget`, `VaultStore`, a provider adapter | contract suite + in-memory fake | `testkit/commonMain` |
| A store that delegates wholly to a tested seam | binding test over its default and one round-trip | the store's test source set |
| A driver under `integrations/` | the tests its seam demands — a contract suite, a containerised run or the Android host lane | `integrations/<name>/jvmTest`, `integrations/<name>/androidHostTest` |
| A parser — EPUB, TXT, PDF | golden over a generated corpus, plus one awkward real fixture | `jvmTest` |
| UI behaviour in `app` | Compose UI-semantics test on desktop and the same-named Android host twin | `app/desktopTest`, `app/androidUnitTest` |
| Logic in `app` with no Compose — a controller or holder | plain JVM test, no Android twin (the twin rule covers `*SemanticsTest` only) | `app/desktopTest` |
| A visual or layout change | + screenshot golden | `app`, on the PR lane |
| Android platform glue | Robolectric host test | `androidHostTest` (core), `androidUnitTest` (app) |
| A journey across screens, or a device-only integration — SAF, the picker, a restart | E2E flow over `id:` tags | `e2e/flows` |
| An architectural boundary or naming convention | architecture rule test, plus a synthetic violation | `architecture/src/test` |
| A bug | regression test at the seam where it occurs | wherever that seam lives |
| The dictionary-pack transform | canonical golden + built-twice byte hash | `tools/dictionaries/src/test` |
| A generated, committed asset (icons) | contract test over the generated output | `app/desktopTest` |

A seam that only delegates to another tested seam — an app-private store over
`JsonDocument` — does not repeat that seam's contract. One binding test proves its
path, serializer and default, and the underlying seam is tested once over both
filesystems (ADR-0061).

## Naming and placement

The `architecture` suite asserts conventions the compiler cannot check, so drift
fails `check` rather than the next review:

- A Kotlin file lives at `<module>/src/<sourceSet>/kotlin/<package path>.kt`.
- A package matches its directory and sits under its module's package root
  (`core` under `app.lekto.core`, an integration under
  `app.lekto.integrations.<name>`, the application under `app.lekto`).
- A test class lives in a test source set and its file is named `<Class>Test.kt`;
  a production file is never named `*Test.kt`. Shared fakes and fixtures belong in
  `testkit`, not in a test source set.
- A desktop `*SemanticsTest` has a same-named twin under `app/src/androidUnitTest`,
  same package, different lane.
- In `app` production code, only `VocabularyWriter` calls
  `VocabularyEntry.saved`; every vocabulary save goes through the one funnel
  (ADR-0062).
- In `app` production code, only `SampleWriter` calls `Library.materialise`;
  every **Sample book** write goes through the one funnel (ADR-0064).
- In `app` production code, no file outside the text tables and
  `FailureKey.kt` names a `CORE_*` `TextKey`; a core failure reaches copy only
  through its typed mapping (ADR-0065).
- Every clickable control carries the hand cursor.
- Every press goes through `Pressable` or its two variants: a raw Material
  `Button`, `IconButton`, `DropdownMenuItem` or a raw `clickable`/`toggleable`/
  `selectable` outside `app/src/commonMain/kotlin/app/lekto/ui/Pressable.kt` is a
  violation (ADR-0053).
- A settings screen that takes an `actions` parameter declares its own
  `*Actions` type beside it, named after the screen, and takes it with no
  default, so the screen cannot be composed without its actions.
- In `app` production code, only the composition root (`App.kt`) and the
  `platform` package name `AppEnvironment`; a screen takes the services it
  consumes (ADR-0063).
- Every manifest the repository ships has a `.github/dependabot.yml` entry.

A settings action type keeps `= {}` on its callbacks, so a test names only the
action it exercises.

`tools/dictionaries` is standalone and cannot depend on `testkit`, so its shared
fixture lives beside its tests.

## Test data

The parser fixtures live under `core/src/commonTest/resources` and are read
through `TestResources` in `testkit`: a generated awkward EPUB, a real Project
Gutenberg book (`pg1952.epub`), and an awkward TXT
(`les-trois-mousquetaires.txt`). The extraction goldens under
`resources/golden/` pin the parser's output; a change that alters the text fails
until the golden is deliberately updated.

The reader's UI tests drive the word layer with `WhitespaceTextSegmenter` in
`testkit` — a deterministic letter/digit splitter — so they do not depend on the
machine's ICU dictionaries. Production segmentation stays behind the
`TextSegmenter` seam (`IcuTextSegmenter`, the ICU4J implementation). The
platform-backed implementations live in `core/src/jvmSharedMain`, shared by the
JVM and Android targets.

## Reproducing a failure

A property failure prints the seed it used and writes it to
`~/.kotest/seeds/<spec>/<testname>`. The next run replays that seed automatically
until the test passes; a seed passed to a `PropTestConfig` takes precedence.
`HarnessSelfTest` pins both guarantees.

A KMP build can silently compile zero tests, or run them under a runner that
never discovers them, and still report success. `HarnessSelfTest` exercises each
capability so the wiring cannot regress unnoticed.

## CI lanes

The workflows live in `.github/workflows/`. Every pull request, and every push to
`main`, runs the fast lane and the licence gate; the `sonar` lane reuses the fast
lane's reports instead of building a second time. The emulator lane is nightly and
never on the critical path.

A push to a feature branch starts no workflow of its own: the pull request runs
the same commit, so an unfiltered `push` trigger would double every pipeline. The
same filter keeps the lanes off a release tag, which `release.yml` covers.

| Lane | Trigger | Command |
| ---- | ------- | ------- |
| `fast` | pull request, push to `main` | `./gradlew check koverXmlReport -Proborazzi.test.verify=true`, then `./gradlew :app:assembleRelease -Plekto.android=true` unsigned |
| `licences` | pull request, push to `main` | `./gradlew checkDependencyLicences --no-configuration-cache` |
| `native-smoke` (`ci.yml`) | pull request, push to `main` | `./gradlew :integrations:offline-translation:jvmTest --tests "*LlamaBridgeEngineSmokeTest" -Plekto.native.smoke=true` on Ubuntu, Windows and arm64 macOS |
| `sonar` | pull request, push to `main` | the SonarCloud scan over the reports `fast` uploaded |
| `guide` | pull request; push to `main` when the guide changed | `npm ci`, `npm test`, `npm run check:licences` and `npm run build` in `guide/` |
| `release` (`release.yml`) | version tag, manual | jpackage on Windows and both macOS architectures, `createDistributable` + `appimage.sh` on Linux, the signed Android APK on Linux, then `gh release create` |
| `instrumented` (`nightly.yml`) | schedule, manual | `./gradlew :app:connectedCheck` on an emulator |
| `e2e` (`e2e-android.yml`) | nightly, via `nightly.yml`; the release lane joins it | `maestro test e2e/flows --include-tags core` on API 34 |
| `catalogue` (`catalogue-refresh.yml`) | schedule monthly, manual | `./gradlew :tools:catalogue:run`, then a pull request with the rewritten asset; see [`catalogue-pipeline.md`](catalogue-pipeline.md#monthly-refresh) |

`fast`, `licences`, `sonar` and `guide` gate merging: branch protection on `main`
must require them. `fast` builds and tests the change once and uploads the merged
coverage XML and the merged ktlint and detekt reports (`sonar-reports`); `sonar`
downloads them and only runs the scanner, so no lane repeats the build. The
`sonar` lane needs the `SONAR_TOKEN` repository secret; a fork pull request has no
secret, so the scan is skipped there.

`fast` runs every JVM suite, which includes the WebDAV driver's container cases
and the committed UI goldens. The container cases need Docker, present on GitHub's
runners; where it is absent they skip rather than fail, so the lane still passes.
The goldens are compared inside the `desktopTest` run `check` already triggers
(`-Proborazzi.test.verify=true`); the `verifyRoborazziDesktop` task would run that
whole suite a second time. The lane also runs the Android host suites —
`core`'s `:core:testAndroidHostTest`, the app's `:app:testDebugUnitTest` and
`integrations/webdav`'s `:integrations:webdav:testAndroidHostTest` — which need
the Android SDK the GitHub runners carry, and no emulator.

The `guide` lane builds the end-user guide and its npm licence gate on every pull
request, and deploys the site to GitHub Pages only on a push to `main` that
touches the guide. The `instrumented` lane is the only one that needs an
emulator; it is scheduled, so it never slows a change, and it runs the app's
launch smoke test (`app/androidInstrumentedTest`).

The `catalogue` lane is not a gate: it runs the hand-run Catalogue pipeline on a
schedule, checks the asset still opens, and opens a pull request for the diff. Its
pull request is reviewed like any other; the lane never pushes to `main`.

`tools/dictionaries` builds and publishes by the reusable dictionary-data
workflow. The tool's fast unit tests run in `check`; the publication workflow does
not gate application CI. The architecture suite pins the workflow's four layers,
its sample validation and its data-repository split. See
[`dictionary-pipeline.md`](dictionary-pipeline.md).

## Prerequisites

- **A JVM to run the wrapper.** Everything else (Gradle, the pinned JDK) is
  provisioned by the build.
- **The Android SDK — optional.** It is needed for the Android client. The build
  detects an SDK in `ANDROID_HOME`, `ANDROID_SDK_ROOT`, `local.properties`
  (`sdk.dir`) or `~/Android/Sdk`. When one is present the Android targets
  activate — the `app` client and `core`'s Android target, which brings the
  `androidHostTest` Robolectric lane into `check` — and when none is present the
  project still builds and tests as a desktop/JVM project. Force either behaviour
  with `-Plekto.android=true` or `-Plekto.android=false`.
- **The packaging tools — only to build an installer.** jpackage ships with the
  pinned JDK, but Windows installers need WiX; macOS images use the tools the
  operating system carries. The Linux AppImage needs
  `tools/packaging/appimage.sh` and `appimagetool`, which the release lane
  downloads at the pinned version and digest. `./gradlew check` needs none of
  them, and jpackage cannot cross-compile. See [`platforms.md`](platforms.md).
