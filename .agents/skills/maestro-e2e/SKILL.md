---
name: maestro-e2e
description: Write and repair Lekto's E2E flows (`e2e/`), the black-box Android lane. Use when adding a journey, fixing a red Maestro flow, deciding whether a behaviour belongs in a flow or in a Compose suite, or touching the `e2e` rules in the architecture suite.
---

# The E2E lane

`e2e/flows/` drives the installed app on a real Android runtime. It is a **release
gate**, never a pull-request gate. Read
`docs/adr/0066-the-installed-app-is-proved-by-black-box-flows.md` before changing
its contract.

## When a flow, when a test

A flow is for what Robolectric cannot see: a system surface (file picker,
permission prompt), a process boundary (kill and relaunch, cold start), the
shipped artefact (R8, signature), or a journey across screens. If a Compose
semantics test can prove it, it belongs there.

## The contract

`./gradlew :architecture:test` is the first command after any edit; `E2eFlowRules`
enforces all of this.

- `e2e/flows/<journey>.yaml` is a test, `e2e/subflows/<name>.yaml` a reusable
  sequence. Kebab-case.
- A top-level flow declares `appId: app.lekto` and a non-empty `tags:`. A subflow
  declares no tags, so `--include-tags` cannot run it as a test.
- Select with `id:` only, naming a production `_TAG` constant or a computed prefix
  listed in `E2eFlowRules.kt`. Platform ids (`…:id/…`) are out of
  scope.
- Visible text only under `# text: <reason>`, on the line immediately above.
- Every step carries a `label:`; it is what the JUnit report shows.

Tags: `core` (never leaves the app), `system-ui` (drives DocumentsUI), `geometry`
(taps a point).

## Running it

```sh
scripts/maestro-run --install app/build/outputs/apk/debug/app-debug.apk e2e/flows --include-tags core
```

The wrapper takes a plugged-in phone over an emulator and passes `--device`
explicitly; with nothing attached, `lekto-emulator` starts the API 34 profile.
The CLI is pinned by `scripts/maestro-install`, which checks the release digest.

## Using the lane as an instrument

During a change it answers device questions; the loop is reproduce, read the
hierarchy, change one thing, run again. Scratch flows live in `e2e/spike/`
(gitignored): they become a flow in `e2e/flows/` or they are deleted.

```sh
mkdir -p e2e/spike
scripts/maestro-run e2e/spike/repro.yaml
maestro --device "$(adb devices | awk '$2=="device"{print $1; exit}')" hierarchy
```

`maestro record` renders the run as a video; `maestro mcp` gives an agent the same
eyes.

## Repairing a red flow

1. The JUnit report names the flow and the step, by its `label:`.
2. `build/maestro/` holds the failure's `screenshots/`, `screen-hierarchy/` and
   `device-logcat.txt`; the hierarchy separates an unknown id from a wrong screen,
   the logcat a flake from a crash.
3. Fix the flow, not the app — unless the flow caught a real regression.
4. Never wrap a whole flow in `retry:`: the flakiness budget is measured without it.

## Inspecting instead of guessing

`maestro mcp` is a local stdio MCP server: `list_devices`, `inspect_screen`,
`take_screenshot`, `run`, `cheat_sheet`. Register it in your client's
configuration as `<install dir>/maestro mcp`; `scripts/maestro-install` prints the
directory. Never in CI.

`list_devices` gives the `device_id`. `inspect_screen` returns a compact tree,
cheaper to read than `maestro hierarchy`'s JSON.

The server opens a viewer on port 10000. A client that probes with an extra
process collides on that port and the server exits on the bind; have the client
speak one protocol revision instead.

## Common traps

- `label:` and `optional:` go inside the command's argument map, never beside it.
- Assert the **absence** of the screen you leave, not only the presence of the one
  you enter: a title can be reported visible while the previous screen still
  covers it.
- `optional: true` also swallows an early tap; when the element must be there, wait
  with `extendedWaitUntil` and tap for real.
- The reader draws a page as one `Text`: a word is tapped by point, computed on a
  1080×2400 Pixel-class screen.
- `maestro test` exits 0 when `--include-tags` matches nothing; the lane fails a run
  that played no flow.
- Debug and release share `appId` and not a key: `adb uninstall app.lekto` first.
- DocumentsUI differs by image: package (`com.android` or `com.google.android`),
  search scoped to the open folder, and `tapOn: text` matching the search box you
  just typed into.
