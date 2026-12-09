---
status: accepted
---

# The installed app is proved by black-box flows, in a lane of its own

Robolectric runs inside the test process, so the system file picker, a permission
prompt, a kill and a relaunch, and the signed APK were proved nowhere. The nightly
carried two assertions: the app launches, and the shell navigates.

Maestro drives the installed app from outside, through the platform's
accessibility tree. It is a sixth lane, not a replacement.

## The decision

### Five journeys

| Flow | Proves |
| ---- | ------ |
| `first-run` | the app launches and the shell navigates, on a fresh install |
| `read-and-save` | the Sample book opens, a word is saved, and it survives a relaunch |
| `settings-persist` | App language and App theme survive a relaunch |
| `import-saf` | a book imported through the system picker reaches the shelf |
| `vault-transfer` | the Vault exports and imports through the system pickers |

`core` tags the three that never leave the app, `system-ui` the two that drive
DocumentsUI, and `geometry` a flow that taps a point.

### A selector is an `id:`

The Compose suites name a `_TAG` constant, so a rename breaks the build; a flow
names the string literally, so the architecture suite enforces the same contract.
An `id:` no production `_TAG` publishes fails `check`, as does a flow outside the
two directories, a top-level flow without `tags:`, a subflow with one, and a
visible-text selector.

Text is the exception, under a `# text: <reason>` comment: **App language** is the
device's, so text makes a flow depend on the device's locale.

`MainActivity` publishes the tags to the platform with `testTagsAsResourceId`.

### Every step carries a label

`id:` alone says nothing to a reader; `label:` is what the console and the JUnit
report show. Gherkin was rejected: a second interface, glue with no compiler, and
a debugging path four layers deep.

### Debug nightly, the signed APK at release

The nightly installs the debug APK. The same flows join `release.yml` after
`apksigner verify`, on the signed file: R8 is what a debug-only lane cannot see.

### A release gate, never a pull-request gate

`e2e-android.yml` is a reusable workflow; `nightly.yml` calls it. A failing flow
stops a publication, never a branch.

Two guards keep a green run honest. `maestro test` exits zero when
`--include-tags` selects nothing, so the lane fails a run that played no flow. A
failing step uploads its screenshot and view hierarchy.

### The CLI is pinned outside Gradle

`e2e/maestro-version.txt` and `e2e/maestro-sha256.txt`, checked by
`scripts/maestro-install`. The licence gate reads dependency metadata and cannot
see a downloaded binary, so the pin is reviewed by hand
([dependencies.md](../dependencies.md)).

## The spike's exit

Two weeks, three criteria: a real defect the host suite misses; non-deterministic
failures under 5 % without `retry:`; under ten minutes on API 34.

If only the first fails, the lane narrows to the release gate rather than being
deleted.

## What was rejected

- **Replacing Robolectric**: the host lanes are the fast feedback.
- **Text selectors as the default**: the App language is per device.
- **Gherkin**: glue, no compiler, indirection.
- **Maestro in `check`**: it needs an emulator.
- **A release build signed with the debug key, nightly**: a third artefact nobody
  ships, duplicating the release check.
- **A semantics node per word**: it would change the screen and TalkBack's reading.

## Out of scope

Desktop has no flow: Maestro drives Android and browsers, not a Compose Desktop
window. TTS, the **Keystore** and the **Catalogue** download are left out
deliberately. `AppInstrumentedTest` stays until the lane earns the release gate.
