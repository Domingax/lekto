---
status: accepted
---

# The installed app is proved by black-box flows, in a lane of its own

Robolectric runs Android inside the test process. That is what makes it fast and
what makes it the landing gate — and it is also its ceiling. Five host lanes drive
`core`, the app, WebDAV, Anki and the offline translator through a simulated
runtime, and `docs/development.md` says plainly what they cannot reach: "Device-only
integrations (SAF, TTS, Keystore) are not covered by an instrumented test."

The nightly emulator carried that gap with two assertions: the app launches and
the shell navigates to Vocabulary. Everything else the product promises on a real
device — the system file picker hands back a book, the **Vault** leaves and comes
back, a word saved in the reader is still there after the process dies — was
proved nowhere.

Maestro is the missing layer, and it is a layer, not a replacement. It drives the
*installed* app from outside the process through the platform's accessibility
tree. Its own documentation draws the line the same way: "UI-level automation
without framework intrusion", against "instrumentation-based tools such as
Espresso or Robolectric, which execute inside the app process".

## The decision

### A sixth lane, above the five

`e2e/flows/` holds one flow per **journey**, `e2e/subflows/` the sequences they
share. Five flows start the lane:

| Flow | Proves |
| ---- | ------ |
| `first-run` | the app launches and the shell navigates (`AppInstrumentedTest`'s two assertions, on a fresh install) |
| `read-and-save` | the **Sample book** opens, a word is looked up and saved, and it survives a relaunch |
| `settings-persist` | **App language** and **App theme** are app-private and survive a relaunch (ADR-0034, ADR-0036) |
| `import-saf` | a book imported through the system picker reaches the shelf |
| `vault-transfer` | the **Vault** exports and imports through the system pickers |

Two tags keep the lane honest: `core` on the three that never leave the app, and
`system-ui` on the two that drive DocumentsUI. A platform app's failure then reads
as a platform failure — `--include-tags` excludes it instead of turning the lane
red for a reason that is not the app's.

### A selector is an `id:`, and the id must exist

The app's Compose suites name a `_TAG` constant, so renaming a tag breaks the
build. A flow names the same string literally, so the same rename would break the
nightly lane a day later — or select a different node and pass. Two things close
that hole: `MainActivity` publishes every tag to the platform with
`testTagsAsResourceId`, and the `architecture` suite fails a flow whose `id:` no
production `_TAG` publishes (`e2e-unknown-tag`), plus a flow outside the two
directories, a top-level flow with no `tags:`, a subflow with one, and a
visible-text selector (`e2e-flow-placement`, `e2e-flow-header`,
`e2e-string-selector`).

Visible text is the exception, not the rule. The app's own language is the
device's until the reader chooses one, so a text selector makes a flow depend on
the emulator's locale. Where the copy *is* the subject — the app coming back in
French after a relaunch — the selector stands under a `# text: <reason>` comment,
and the rule requires the reason to be non-empty. That is the one place the lane
may read words.

### The tag is the spine, the label is the prose

`id:` alone makes a flow unreadable: `id: "lib-import"` says nothing to a reader
who does not know the Kotlin. Every step therefore carries a `label:` — the field
its Maestro uses to replace technical output in the console and the JUnit report —
so the file and the report both read as sentences. A Gherkin layer above the YAML
was rejected: it buys a second interface, a step-definition glue with no compiler,
and a debugging path four layers deep, for a readability the labels already give.

### Debug nightly, the signed APK at release

The nightly lane installs `:app:assembleDebug`, the build `check` tests, so a red
flow names a behaviour rather than an obfuscated artefact. The *same* flows join
`release.yml` later, after `apksigner verify` and before the APK is copied into
`dist/`, installed with `adb uninstall` then `adb install -r` because debug and
release share an `appId` and not a key. R8 is exactly what a debug-only lane
cannot see.

### A release gate, never a pull-request gate

`.github/workflows/e2e-android.yml` is a reusable workflow: `nightly.yml` calls it
on the debug APK, and `release.yml` will call it on the signed one. It is on no
pull request. A flow failing on a tag stops the publication; a flow flaking on a
Tuesday costs a rerun. Branch protection does not touch it.

Two guards keep a green run honest. `maestro test` exits zero when
`--include-tags` selects nothing, so the lane reads its JUnit report and fails a
run that played no flow — the same defect `HarnessSelfTest` exists to catch in the
Kotlin suites. A failing step uploads its screenshot and view hierarchy as
`e2e-failure`, because a flow is repaired by looking at the screen it saw.

### The tool is pinned by digest, outside Gradle

`e2e/maestro-version.txt` and `e2e/maestro-sha256.txt` pin the CLI, and
`scripts/maestro-install` refuses an archive whose digest disagrees — the
discipline `tools/packaging/appimage.sh` applies to `appimagetool`. The Gradle
licence gate reads dependency metadata and cannot see a downloaded binary, so the
pin is a hand-reviewed exception, recorded in `dependencies.md`. Maestro is
Apache-2.0 and needs Java 17 or 21; the build pins 21.

## The spike's exit

The lane ships as a spike, measured before it is trusted. Two weeks of nightlies,
then a verdict on three criteria:

1. at least one real defect the host suite does not see;
2. non-deterministic failures under 5 % of runs, measured **without** YAML `retry:`
   so the number means something;
3. the lane stays under ten minutes wall-clock on API 34 alone.

If only the first fails, the lane narrows to the release gate rather than being
deleted: a check that finds nothing on behaviour is still a check that an artefact
installs and starts. If the other two fail, the lane goes, and the second change
removes it rather than leaving it failing quietly.

## What was rejected

- **Replacing Robolectric.** The host lanes are 46 % of the test time and the
  only fast feedback the repository has; a black-box layer on an emulator is
  minutes, not seconds, and cannot see `GetTextLayoutResult` or a golden.
- **Text selectors as the default.** The **App language** is per device, so the
  suite would pass or fail on the emulator's locale.
- **A Gherkin layer.** See above: glue, no compiler, indirection.
- **Maestro in `check`, or on a pull request.** It needs an emulator; that is the
  one thing the repository's gate must never need.
- **A release build signed with the debug key, nightly.** It tests R8 every night
  but ships a third artefact nobody installs, and duplicates the release check.
- **Unit tests with `robolectric` for the reader's word tap.** Maestro cannot tap
  a word by text: the reader draws a page as one `Text` and resolves the word from
  its layout, so the tap is a point in a `geometry` flow, computed on a
  1080×2400 Pixel-class screen. Adding a semantics node per word to suit a test
  tool would change the screen and TalkBack's reading.

## Out of scope

The desktop client has no flow: Maestro drives Android and the browser, not a
Compose Desktop window, so `desktopTest` and the goldens stay its whole guard.
TTS and the **Keystore** produce nothing a black-box flow can assert, and the
**Catalogue** download needs the network; all three are left out deliberately.
`AppInstrumentedTest` stays until the lane has earned the release gate, and is
then deleted rather than run twice.
