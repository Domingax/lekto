---
name: maestro-e2e
description: Write and repair Lekto's E2E flows (`e2e/`), the black-box Android lane. Use when adding a journey, fixing a red Maestro flow, deciding whether a behaviour belongs in a flow or in a Compose suite, or touching the `e2e` rules in the architecture suite.
---

# The E2E lane

`e2e/flows/` drives the installed app on a real Android runtime with Maestro. It
is the sixth lane — above `core`, the app's two Compose lanes, WebDAV, Anki and
the offline translator — and it is a **release gate**, never a pull-request gate.
Read `docs/adr/0066-the-installed-app-is-proved-by-black-box-flows.md` before
changing its contract, and `docs/development.md#e2e-lane-android` for the current
state.

## Before you write a flow

Ask whether the behaviour belongs in a flow at all. The host lanes are seconds and
the only fast feedback the repository has. A flow is for what Robolectric cannot
see because it runs inside the process:

- a system surface: the file picker, the permission prompt, the share sheet;
- a process boundary: a kill and a relaunch, a cold start;
- the shipped artefact: R8, the signature, the APK a user installs;
- a journey across screens, where the assertion is "the product works end to end".

If a Compose semantics test can prove it, it belongs there, not here.

## The contract

`LektoArchitecture` enforces it, so `./gradlew :architecture:test` is the first
command after any edit.

- A flow lives in `e2e/flows/<journey>.yaml`; a reusable sequence in
  `e2e/subflows/<name>.yaml`. Names are kebab-case.
- A top-level flow declares `appId: app.lekto` and a non-empty `tags:`.
- A subflow declares **no** `tags:`, so `--include-tags` can never run it as a
  test.
- Select with `id:` only. The id must be a value a production `_TAG` constant
  publishes, or match one of the computed prefixes the rule lists
  (`shell-section-`, `app-language-`, `appearance-`, `lookup-mastery-`,
  `vocabulary-level-`). A new computed tag means a new prefix in
  `E2eFlowRules.kt`.
- Visible text is an exception. Put the selector under `# text: <reason>` on the
  line immediately above — `justifiedAbove` reads the nearest non-blank line, not
  the nearest comment in the file. The reason must be non-empty.
- Every step carries `label:`. It is what the console and the JUnit report show,
  and it is the only prose a reader gets.

Tags in use: `core` (the three flows that never leave the app), `system-ui` (the
two that drive DocumentsUI), `geometry` (a tap on a point, which moves with the
layout).

## Running it

```sh
scripts/maestro-run --install app/build/outputs/apk/debug/app-debug.apk e2e/flows --include-tags core
```

The wrapper picks the device for you: **a plugged-in phone with USB debugging
wins** over an emulator, because it is the hardware a user holds and needs no
boot. Maestro and `adb` both refuse to guess between two attached devices, so the
choice is made once in the script and passed as `--device`.

With nothing attached, start the pinned API 34 profile and run again:

```sh
lekto-emulator          # the local NixOS command; recreates the AVD if it drifted
scripts/maestro-run e2e/flows --include-tags core
```

The CLI itself is pinned: `bin="$(scripts/maestro-install)"` installs and checks
the digest, once.

A `geometry` flow taps a **point**, computed on a 1080×2400 Pixel-6-class screen —
the local AVD profile and a Pixel 6a are both that. On another device, expect to
adjust the coordinates rather than the tags.

## Using the lane as an instrument

The lane is a release gate, but during a change it is first a **measuring
instrument**: it answers questions about the running app that no host suite can.
Reach for it when the question is about the device or the real artefact, not when
a Compose suite could answer faster.

The loop, which is the one that found every defect in the first spike:

```sh
mkdir -p e2e/spike
scripts/maestro-run e2e/spike/repro.yaml          # reproduce
maestro --device "$(adb devices | awk '$2=="device"{print $1; exit}')" hierarchy
```

1. **Reproduce** in a scratch flow under `e2e/spike/` — no tags, no labels, no
   ceremony.
2. **Read the hierarchy** rather than guessing: which screen is actually up, which
   id exists, what the tree calls the node. A failure's `screen-hierarchy/*.json`
   under `build/maestro/` answers the same question after the fact.
3. **Change one thing** — the flow or the app — and run again.
4. **Leave the scratch behind.** Either the question was about the device and the
   flow is worth keeping (move it to `e2e/flows/`, where the rule polices it), or
   it is deleted. `e2e/spike/` is gitignored for exactly that reason.

`maestro record e2e/spike/repro.yaml` renders the run as a video: that is the
material for a design review or a pull request body, and it replaces a manual
demo.

For an agent driving a change, `maestro mcp` is the same instrument with eyes:
inspect the screen, tap, assert, before claiming the change works.

Two things this must not become: a substitute for a targeted Compose suite during
iteration (seconds against tens of seconds, on a question the host lane already
answers), and a home for flows nobody maintains.

## Repairing a red flow

1. Read the JUnit report first. `--format junit --output build/maestro/report.xml`
   names the flow and the step that failed, by its `label:`.
2. Open the failure's `screen-hierarchy/*.json` and `screenshots/step-*.png`
   under `build/maestro/`; the hierarchy is what tells an unknown id from a wrong
   screen, and the logcat separates a flake from a crash.
3. Fix the flow, not the app — unless the flow caught a real regression, in which
   case the regression test is the flow and the app changes.
4. Never wrap a whole flow in `retry:`. The lane's flakiness budget is measured
   without retries, so hiding one under a retry falsifies the number ADR-0066
   sets its verdict on.

## Inspecting instead of guessing

`maestro mcp` starts Maestro's own MCP server (`list_devices`,
`inspect_screen`, `take_screenshot`, `run`, `cheat_sheet`). In development, use it
to read the real screen before writing a selector. It is never wired into CI.

Register it once per machine, from the repository so the path is the pinned CLI:

```sh
bin="$(scripts/maestro-install)"
opencode mcp add maestro --global -- "$bin/maestro" mcp
```

Then set `"protocol": "legacy"` on the `maestro` entry in
`~/.config/opencode/opencode.json`. The server opens a viewer on port 10000, and
opencode's 2026-07-28 protocol probe starts a second process that collides on it:
the server dies with a Netty bind error and `/mcp` reports `failed`. `legacy`
skips the probe, and `/mcp` then shows `connected`.

`list_devices` names the phone or emulator to pass as `device_id`, and points at
the live viewer (usually `http://127.0.0.1:9999/`). `inspect_screen` returns a
compact tree with a schema of abbreviations — much cheaper than
`maestro hierarchy`'s raw JSON, which is why it is the one to use mid-task.

## Common traps

- The reader draws a page as **one** `Text`; there is no node per word. A word is
  tapped by point, and the flow carries `geometry`.
- `maestro test` exits 0 when `--include-tags` matches nothing. The lane greps the
  report for a `<testcase` count for exactly that reason; do the same locally.
- Debug and release share `appId` and not a signing key: `adb uninstall app.lekto`
  before installing the other build, or the install fails with
  `INSTALL_FAILED_UPDATE_INCOMPATIBLE`.
- `label:` and `optional:` go **inside** the command's argument map, never beside
  it; `- tapOn: "x"` with a sibling `label:` is a syntax error.
- Assert the **absence** of the screen you are leaving, not only the presence of
  the one you are entering: `library-title` can be reported visible while the
  Guide still covers it, and the next tap then lands on the Guide.
- `optional: true` swallows an early tap as well as a missing element. When the
  element must be there, wait for it with `extendedWaitUntil` and tap for real.
- DocumentsUI (SAF) is three traps in one: its package differs by image
  (`com.android.documentsui` vs `com.google.android.documentsui`), its search is
  scoped to the folder already open, and `tapOn: text` matches the search box you
  just typed into. `import-saf` and `vault-transfer` are the flows that pay for
  this, which is what `system-ui` marks.
