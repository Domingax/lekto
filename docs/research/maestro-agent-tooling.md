# Agent tooling for Maestro: what already exists, and what a project still has to build

**Date:** 2026-12-07
**Scope:** Whether reusable agent tooling for Maestro already exists that a Kotlin Multiplatform, Android-first, Compose project could adopt instead of writing its own. Three needs are assessed separately: **(a)** an agent that can author and repair Maestro YAML flows; **(b)** an agent that can inspect a running emulator (hierarchy, screenshots, taps); **(c)** CI wiring for a pinned Maestro version with a JUnit report. This note does **not** assess whether Maestro is the right E2E tool for the project — only what agent-facing tooling exists around it.
**Method:** Primary sources only — Maestro's documentation site (rendered `.md` pages), its published agent corpus (`llms.txt`, `llms-full.txt`), the `mobile-dev-inc` GitHub organisation and the Maestro repository tree and source at `main`, the GitHub releases API, Anthropic's `skills` repository, and each third-party skill repository opened at its `SKILL.md`, references and `LICENSE`. GitHub repository search was used to find candidates (`maestro` in the name plus `skill`), and every candidate reported here was opened and read; unrelated repositories that merely use the word "maestro" were excluded. Versions, star counts and file lists were read on **2026-12-07** and are point-in-time. Anything I could not verify is in [§Flagged](#flagged--not-verified).

> **Headline:** Maestro does ship reusable agent tooling, but it is a **runtime**, not a skill: `maestro mcp`, a first-party MCP server bundled inside the CLI, exposes device discovery, hierarchy inspection, screenshots, and validated flow execution, and the docs tell agents to use exactly that loop. It does **not** ship a consumer-facing Agent Skill — the only first-party `SKILL.md` files in the repo are release and version-bump workflows for Maestro's own maintainers. Third-party `SKILL.md` skills for Maestro do exist under MIT, but none covers all three needs, none is first-party, and two of the four describe MCP tools that the current server does not expose. The reusable runtime exists; the project-specific skill and CI job do not.

---

## Version snapshot (2026-12-07)

| Component | State | Source |
|---|---|---|
| Maestro CLI | **`cli-2.13.0`**, published 2026-11-27 | [releases/latest](https://api.github.com/repos/mobile-dev-inc/Maestro/releases/latest), [releases page](https://github.com/mobile-dev-inc/Maestro/releases) |
| Maestro MCP server | **Bundled in the CLI**; 9 tools documented, 10 registered in source | [MCP docs](https://docs.maestro.dev/get-started/maestro-mcp.md), [`McpServer.kt`](https://github.com/mobile-dev-inc/Maestro/blob/main/maestro-cli/src/main/java/maestro/cli/mcp/McpServer.kt) |
| First-party consumer Agent Skill | **None** | [repo tree](https://github.com/mobile-dev-inc/Maestro/tree/main/.claude/skills), [docs corpus](https://docs.maestro.dev/llms-full.txt) |
| `mobile-dev-inc/maestro-mcp` (standalone) | **Archived**; superseded by the in-CLI server | [repo](https://github.com/mobile-dev-inc/maestro-mcp) |
| `eagleisbatman/maestro-skill` | Claude Code plugin **1.0.0**, MIT, last push 2026-03-01 | [`plugin.json`](https://github.com/eagleisbatman/maestro-skill/blob/main/.claude-plugin/plugin.json) |
| `raphaelbarbosaqwerty/maestro-dev-skills` | MIT, last push 2026-02-05 | [repo](https://github.com/raphaelbarbosaqwerty/maestro-dev-skills) |
| `ken-ty/maestro-skills` | MIT, Japanese, last push 2026-09-02 | [repo](https://github.com/ken-ty/maestro-skills) |
| `tovimx/maestro-mobile-testing-skill` | MIT declared in frontmatter only, last push 2026-02-08 | [repo](https://github.com/tovimx/maestro-mobile-testing-skill) |
| `anthropics/skills` | 19 skills; **none mobile or Maestro** | [skills directory](https://github.com/anthropics/skills/tree/main/skills) |

---

## 1. First-party: the Maestro MCP server

### What it is

`maestro mcp` starts a Model Context Protocol server over **stdio** from inside the Maestro CLI. It is not a separate package to install: "The Maestro MCP server ships inside the Maestro CLI and exposes Maestro's authoring, device, and Cloud capabilities to your agent over stdio" ([MCP docs](https://docs.maestro.dev/get-started/maestro-mcp.md)). The in-repo design note confirms the placement and the reason — a separate `maestro-mcp` module "would create a circular dependency between `maestro-cli` and the new module", so the server lives in the CLI and exposes "Maestro device and automation commands as MCP tools" ([`maestro-cli/.../mcp/README.md`](https://github.com/mobile-dev-inc/Maestro/blob/main/maestro-cli/src/main/java/maestro/cli/mcp/README.md)).

The repository README tells the same story and no other: "**Built for coding agents** – the Maestro MCP server ships inside the Maestro CLI (`maestro mcp`, nothing else to install)", and the README contains **no occurrence of the word "skill"** ([README](https://github.com/mobile-dev-inc/Maestro/blob/main/README.md), read 2026-12-07).

It is explicitly aimed at the three things this project wants from an agent:

> "Maestro MCP authors, edits and runs UI tests via declarative YAML flows on Android emulators, iOS simulators, Chromium browsers, or Maestro Cloud. Use when the user wants to write, run, or debug a mobile or web UI test, reproduce a bug, or self-validate a user-facing change you just built."
> — server instructions, [`McpServer.kt`](https://github.com/mobile-dev-inc/Maestro/blob/main/maestro-cli/src/main/java/maestro/cli/mcp/McpServer.kt)

### Documented tools

The docs enumerate nine tools ([MCP docs § MCP tools](https://docs.maestro.dev/get-started/maestro-mcp.md)):

| Tool | What it does | Need served |
|---|---|---|
| `list_devices` | Lists local Android emulators, iOS simulators and Chromium targets that can be automated | emulator inspection |
| `inspect_screen` | Returns the current screen's view hierarchy as compact JSON; "Call this before targeting elements, and re-call after any UI change" | emulator inspection |
| `take_screenshot` | Screenshot of the current device screen | emulator inspection |
| `run` | Executes flows; accepts exactly one of `{ yaml }` (inline, "preferred for exploration"), `{ files }`, or `{ dir, include_tags, exclude_tags }`; "Syntax is validated as part of the call" | flow authoring **and** execution |
| `cheat_sheet` | Returns Maestro's command/flow cheat sheet; "The agent should call this before authoring unfamiliar commands" | flow authoring |
| `list_cloud_devices` | Valid `{ device_model, device_os }` pairs on Maestro Cloud | Cloud only |
| `run_on_cloud` | Submits a flow or folder to Maestro Cloud | Cloud only |
| `get_cloud_run_status` | Polls a Cloud run's status and per-flow results | Cloud only |
| `open_maestro_viewer` | Returns the running Maestro Viewer URL | observability |

The server instructions define the intended local loop as **`list_devices` → `inspect_screen` → `run`**, require a `device_id` (obtained from `list_devices`) on every local tool that acts on a device, and tell the agent to prefer "one full flow over many single-command calls" ([`McpServer.kt`](https://github.com/mobile-dev-inc/Maestro/blob/main/maestro-cli/src/main/java/maestro/cli/mcp/McpServer.kt)). Note that taps are **not** a separate tool: interaction happens by writing YAML and calling `run`, not by direct `tap` RPCs. This is a different design from the older standalone MCP package (see §3).

**Docs/source discrepancy:** the source registers a tenth tool, `describe_cloud_run`, which fetches "metadata and artifacts for a single Maestro Cloud run by its `run_id`", including signed artifact URLs ([`DescribeCloudRunTool.kt`](https://github.com/mobile-dev-inc/Maestro/blob/main/maestro-cli/src/main/java/maestro/cli/mcp/tools/DescribeCloudRunTool.kt)). It is absent from the docs table. Anyone writing a skill from the docs alone will miss it.

### The Viewer

The server also starts **Maestro Viewer**, a local web app that embeds a simulator/emulator/physical device, shows the exact commands the MCP server runs, and supports interaction inside the coding agent's browser. It is exposed as `open_maestro_viewer`, can be disabled with `--no-viewer`, and pinned to a port with `--viewer-port` ([MCP docs § How to Use the Maestro Viewer](https://docs.maestro.dev/get-started/maestro-mcp.md), [`mcp/README.md`](https://github.com/mobile-dev-inc/Maestro/blob/main/maestro-cli/src/main/java/maestro/cli/mcp/README.md)).

### Install and pin

- **Claude Code:** `claude mcp add maestro -- maestro mcp`
- **Codex CLI:** `codex mcp add maestro -- maestro mcp`
- **Cursor:** `~/.cursor/mcp.json` (or project `.cursor/mcp.json`) with `{"mcpServers":{"maestro":{"command":"maestro","args":["mcp"]}}}`
- **Gemini CLI:** `gemini mcp add maestro maestro mcp`
- **Anything else:** the generic stdio JSON block; the docs have an "Other Coding Agents / Manual Installation" section for exactly this case.

All of the above are on the [MCP docs page](https://docs.maestro.dev/get-started/maestro-mcp.md). **OpenCode is not named** in the client list, but the generic stdio configuration is documented for agents that are not listed, so the server is usable there without a bespoke integration.

Pinning is the CLI's pinning, because the server is the CLI: "upgrading the CLI upgrades the MCP server". The documented pin is `MAESTRO_VERSION`:

```bash
export MAESTRO_VERSION={version}; curl -Ls "https://get.maestro.mobile.dev" | bash
```

([Update the Maestro CLI § Install a specific version](https://docs.maestro.dev/maestro-cli/how-to-install-maestro-cli/update-the-maestro-cli.md)). After upgrading, the agent must reload/reconnect the MCP connection ([MCP docs § How to Update](https://docs.maestro.dev/get-started/maestro-mcp.md)).

**Licence:** Apache-2.0, the licence of the Maestro repository ([`LICENSE`](https://github.com/mobile-dev-inc/Maestro/blob/main/LICENSE), [repo metadata](https://github.com/mobile-dev-inc/Maestro)). Apache-2.0 is GPLv3-compatible per the FSF ([GNU licence list](https://www.gnu.org/licenses/license-list.html#GPLCompatibleLicenses)), so it is compatible with an AGPL-3.0 project ([ADR-0011](../adr/0011-agpl3-with-separate-ccbysa-pack.md)).

### Coverage

| Need | Covered? | Why |
|---|---|---|
| (a) author/repair flows | **Yes, mechanically** | `cheat_sheet` for syntax, `run` with inline YAML and validation for iteration. It supplies capability, not project conventions. |
| (b) inspect running emulator | **Yes** | `list_devices`, `inspect_screen`, `take_screenshot`, `run`, plus the Viewer. |
| (c) CI + pin + JUnit | **No** | It is a local stdio server; it has no CI wiring, no report generation and no version policy beyond "the CLI you installed". |

---

## 2. First-party: Agent Skills inside the Maestro repository

The repository does contain a `.claude` directory, but it is **maintainer tooling**, not a distributable skill:

- `.claude/skills/release/SKILL.md` — cuts and publishes a Maestro release.
- `.claude/skills/bump-android-version/SKILL.md`, `.claude/skills/bump-ios-version/SKILL.md` — version bumps.
- `.claude/agents/diagnose-maestro-failure.md` — a subagent that diagnoses `test-android` failures from artifacts.

([`.claude/skills` tree](https://github.com/mobile-dev-inc/Maestro/tree/main/.claude/skills), [`.claude/agents` tree](https://github.com/mobile-dev-inc/Maestro/tree/main/.claude/agents))

The release skill is explicitly about Maestro's own publishing policy ("The commit you release must already have been deployed to Maestro Cloud …"), and `AGENTS.md` describes these as "Shared context for any Claude Code skill or subagent operating in this repo" ([`release/SKILL.md`](https://github.com/mobile-dev-inc/Maestro/blob/main/.claude/skills/release/SKILL.md), [`AGENTS.md`](https://github.com/mobile-dev-inc/Maestro/blob/main/AGENTS.md)).

The one genuinely interesting artifact is `diagnose-maestro-failure`: it reads `commands.json`, screenshots, `maestro.log` and `screen-hierarchy/` from a failed run, classifies failures, groups cascades, and returns a structured report **without editing code** ([`diagnose-maestro-failure.md`](https://github.com/mobile-dev-inc/Maestro/blob/main/.claude/agents/diagnose-maestro-failure.md)). That is exactly the repair loop a project wants — but it is hard-wired to Maestro's own repository: its input is a `mobile-dev-inc/Maestro` Actions run and it declares that "Only `<artifact_root>/tests/demo_app/passing/` is signal." It is not packaged, not documented for consumers, and not installable as a skill.

There is no `.claude-plugin`, `cursor`, `opencode` or `plugin` path anywhere in the Maestro tree, and the published documentation corpus contains **zero** occurrences of `SKILL.md`, `Agent Skill` or `Claude Code plugin` (tree search on 2026-12-07; `llms-full.txt` searched on the same date). The docs point agents at the **MCP server**, not at a skill.

**Licence:** Apache-2.0 (same repository). **Install:** not offered. **Coverage:** none of (a)/(b)/(c) for an outside project; `diagnose-maestro-failure` is a useful **pattern**, not a reusable artifact.

---

## 3. First-party: the archived `maestro-mcp` repository

`mobile-dev-inc/maestro-mcp` is a Python package ("An MCP server for Maestro"), MIT-licensed, last pushed 2025-06-23 and now **archived** ([repo](https://github.com/mobile-dev-inc/maestro-mcp), [API metadata](https://api.github.com/repos/mobile-dev-inc/maestro-mcp)). Its README is unambiguous:

> "## This project is being replaced by an implementation directly include on the `maestro` repo and is no longer maintained."

([`maestro-mcp/README.md`](https://github.com/mobile-dev-inc/maestro-mcp/blob/main/README.md))

It is installable with `pip install maestro-mcp`, but adopting it would mean adopting the superseded implementation and a Python runtime alongside the CLI. It should be treated as historical context only: the current server is the in-CLI one described in §1.

---

## 4. Anthropic's skills repository

`anthropics/skills` is the public reference repository for the Agent Skills format. Its 19 skills are `academy-guide`, `algorithmic-art`, `brand-guidelines`, `canvas-design`, `claude-api`, `discernment-nudge`, `doc-coauthoring`, `docx`, `frontend-design`, `internal-comms`, `mcp-builder`, `pdf`, `pptx`, `skill-creator`, `slack-gif-creator`, `theme-factory`, `web-artifacts-builder`, `webapp-testing`, `xlsx` ([skills directory](https://github.com/anthropics/skills/tree/main/skills)).

**There is no mobile, Android, iOS, emulator or Maestro skill.** A tree scan for `maestro|mobile|android|ios|emulator` returns no paths.

The nearest neighbour, `webapp-testing`, is **browser-only and Playwright-based**: its description is "Toolkit for interacting with and testing local web applications using Playwright", and its instructions are about launching Chromium, navigating to `http://localhost:<port>`, and writing Python Playwright scripts ([`webapp-testing/SKILL.md`](https://github.com/anthropics/skills/blob/main/skills/webapp-testing/SKILL.md)). It does not apply to native Android E2E.

- **Form:** Agent Skill (`SKILL.md`).
- **Licence:** per-skill `LICENSE.txt`; `webapp-testing` is Apache-2.0 ([`LICENSE.txt`](https://github.com/anthropics/skills/blob/main/skills/webapp-testing/LICENSE.txt)). The repository itself has no top-level licence, and its README says "Many skills in this repo are open source (Apache 2.0)" ([README](https://github.com/anthropics/skills)).
- **Install:** the repository documents registering it in Claude Code and the API, and skills are otherwise copied as folders ([README](https://github.com/anthropics/skills)).
- **Coverage:** none of (a)/(b)/(c) for Maestro.

Also relevant as a negative: Anthropic's `mcp-builder` skill teaches building MCP servers, not using Maestro. Nothing here substitutes for the Maestro MCP server.

---

## 5. Third-party Agent Skills for Maestro

GitHub repository search for `maestro` + `skill` is noisy — the word covers a Bitcoin API, Keyboard Maestro, and several generic "orchestration" skill collections. After opening the candidates, four are actually about Maestro UI testing:

| Repository | Form | (a) Authoring | (b) Emulator inspection | (c) CI + pin + JUnit | Licence | Install | Last push |
|---|---|---|---|---|---|---|---|
| `eagleisbatman/maestro-skill` | Claude Code plugin containing one `SKILL.md` + 6 references | **Strong** | **Claims MCP, but tool names are stale** | **Yes**: JUnit command, Cloud action, `MAESTRO_VERSION` | MIT | `claude plugin add <git URL>` | 2026-03-01 |
| `raphaelbarbosaqwerty/maestro-dev-skills` | `SKILL.md` + 22 rule files | **Strong** | `maestro hierarchy`, `maestro studio` (no MCP) | **Partial**: JUnit format documented, CI examples; no pin, and no JUnit publish in the workflow | MIT | `npx skills add …` | 2026-02-05 |
| `ken-ty/maestro-skills` | `SKILL.md` + 6 references + pre-push recipe, **Japanese** | **Strong**, with measured pitfalls | `maestro hierarchy` **or MCP `inspect_screen`** | **Yes**: `MAESTRO_VERSION` + JUnit + CI cost guidance | MIT | `npx skills add ken-ty/maestro-skills` | 2026-09-02 |
| `tovimx/maestro-mobile-testing-skill` | One `SKILL.md`, React Native/Expo-focused | **Strong for RN/Expo** | **Claims 47 MCP tools — wrong** | **Partial**: Cloud/CI prose | MIT **declared only**; no `LICENSE` file | copy `SKILL.md` | 2026-02-08 |

### 5.1 `eagleisbatman/maestro-skill`

- **What it is:** a Claude Code plugin (`plugin.json` v1.0.0, `marketplace.json`) whose payload is a single `maestro-testing` skill with per-framework references for React Native, Flutter, native Android, native iOS, hybrid and QA workflows ([repo](https://github.com/eagleisbatman/maestro-skill), [`plugin.json`](https://github.com/eagleisbatman/maestro-skill/blob/main/.claude-plugin/plugin.json)).
- **Authoring (a):** the strongest framework coverage of the four. The native-Android reference maps `testTag`/`resource-id` to Maestro `id:`, and the skill covers project layout, selector strategy, PRD-to-flow generation, tags, sharding and a failure table ([`SKILL.md`](https://github.com/eagleisbatman/maestro-skill/blob/main/skills/maestro-testing/SKILL.md)). It is directly relevant to a Compose app.
- **Inspection (b):** it has an "MCP Server Integration" section, but its tool list is `back`, `cheat_sheet`, `check_flow_syntax`, `input_text`, `inspect_view_hierarchy`, `launch_app`, `list_devices`, `query_docs`, `run_flow`, `run_flow_files`, `start_device`, `stop_app`, `take_screenshot`, `tap_on` ([`SKILL.md` § 10](https://github.com/eagleisbatman/maestro-skill/blob/main/skills/maestro-testing/SKILL.md)). Of these, only `cheat_sheet`, `list_devices` and `take_screenshot` exist in the current server; the current names are `inspect_screen` and `run`, and there are no `tap_on`/`run_flow` tools ([MCP docs](https://docs.maestro.dev/get-started/maestro-mcp.md), [`McpServer.kt`](https://github.com/mobile-dev-inc/Maestro/blob/main/maestro-cli/src/main/java/maestro/cli/mcp/McpServer.kt)). An agent following this section will call tools that are not there.
- **CI (c):** it covers `maestro test --format junit --output build/report.xml`, the Cloud action, tag filtering, sharding, and documents `MAESTRO_VERSION` as "Pin specific version during install" with a rollback example ([`qa-workflows.md`](https://github.com/eagleisbatman/maestro-skill/blob/main/skills/maestro-testing/references/qa-workflows.md), [`SKILL.md` § 11](https://github.com/eagleisbatman/maestro-skill/blob/main/skills/maestro-testing/SKILL.md)). The CI examples are Expo/EAS and Maestro Cloud; there is no worked example of a local Android-emulator job that installs a pinned CLI and publishes JUnit.
- **Licence:** MIT ([`LICENSE`](https://github.com/eagleisbatman/maestro-skill/blob/main/LICENSE)).
- **Install/pin:** `claude plugin add https://github.com/eagleisbatman/maestro-skill.git` ([README](https://github.com/eagleisbatman/maestro-skill)). The README documents no tag, commit or ref pin — installation follows the default branch. The plugin manifest is Claude-specific, but the payload is an ordinary `SKILL.md` directory with references, so other harnesses can consume it by copying the folder.

### 5.2 `raphaelbarbosaqwerty/maestro-dev-skills`

- **What it is:** one `SKILL.md` entry point plus 22 rule files (commands, selectors, assertions, debugging, screenshots, CI integration, platform guides, advanced patterns) ([repo](https://github.com/raphaelbarbosaqwerty/maestro-dev-skills)).
- **Authoring (a):** strong and broad; "40+ Maestro commands", platform-specific guidance, permissions, conditionals, nested flows, JavaScript, waiting, retry ([`SKILL.md`](https://github.com/raphaelbarbosaqwerty/maestro-dev-skills/blob/main/SKILL.md), [rules](https://github.com/raphaelbarbosaqwerty/maestro-dev-skills/tree/main/rules)).
- **Inspection (b):** uses `maestro studio` and `maestro hierarchy` for "UI Hierarchy Inspection", with `grep` filtering and selector-discovery advice ([`debugging.md`](https://github.com/raphaelbarbosaqwerty/maestro-dev-skills/blob/main/rules/debugging.md)). `maestro hierarchy` is real — it is a CLI command, "Print out the view hierarchy of the connected device" ([`PrintHierarchyCommand.kt`](https://github.com/mobile-dev-inc/Maestro/blob/main/maestro-cli/src/main/java/maestro/cli/command/PrintHierarchyCommand.kt)) — though it is missing from the CLI docs index ([CLI commands](https://docs.maestro.dev/maestro-cli/maestro-cli-commands-and-options.md)). It does **not** use the MCP server.
- **CI (c):** GitHub Actions and GitLab examples run `curl -Ls "https://get.maestro.mobile.dev" | bash` with no `MAESTRO_VERSION`, and the Android example runs `maestro test e2e/` without a report ([`ci-integration.md`](https://github.com/raphaelbarbosaqwerty/maestro-dev-skills/blob/main/rules/ci-integration.md)). A later "Output Formats" section does document `maestro test --format junit e2e/`, but the workflow examples neither pin the CLI nor publish the report. So it shows CI shape and the JUnit flag, not the pinned-version + JUnit-report requirement end to end.
- **Licence:** MIT ([`LICENSE`](https://github.com/raphaelbarbosaqwerty/maestro-dev-skills/blob/main/LICENSE)).
- **Install/pin:** `npx skills add raphaelbarbosaqwerty/maestro-dev-skills` or `npm install @raphaelbarbosaqwerty/maestro-skills` ([README](https://github.com/raphaelbarbosaqwerty/maestro-dev-skills)). No version pin is documented.

### 5.3 `ken-ty/maestro-skills`

- **What it is:** a Japanese-language Agent Skill with a deliberately thin `SKILL.md` and six references (`flows`, `platforms`, `setup`, `artifacts`, `ci`, `pitfalls`) plus a `pre-push.sh` recipe ([repo](https://github.com/ken-ty/maestro-skills), [`SKILL.md`](https://github.com/ken-ty/maestro-skills/blob/main/skills/maestro/SKILL.md)).
- **Authoring (a):** strong, and unusually grounded in measured behaviour: it records that `tapOn` taps the element's centre (silently missing elements whose hit area is offset), that `text` is a full regex match rather than a substring match, that successful flows save no screenshots, and that `--flatten-debug-output` suppresses artifacts ([`SKILL.md` § principles](https://github.com/ken-ty/maestro-skills/blob/main/skills/maestro/SKILL.md), [`pitfalls.md`](https://github.com/ken-ty/maestro-skills/blob/main/skills/maestro/references/pitfalls.md)).
- **Inspection (b):** points at `maestro hierarchy` "or MCP's `inspect_screen`" for checking the hierarchy ([`platforms.md`](https://github.com/ken-ty/maestro-skills/blob/main/skills/maestro/references/platforms.md)). This is the only third-party skill I found that names the **current** MCP tool correctly.
- **CI (c):** covers `MAESTRO_VERSION` pinning in setup, JUnit output, and a CI cost/security analysis (public vs private runners, self-hosted risk) ([`setup.md`](https://github.com/ken-ty/maestro-skills/blob/main/skills/maestro/references/setup.md), [`ci.md`](https://github.com/ken-ty/maestro-skills/blob/main/skills/maestro/references/ci.md)).
- **Licence:** MIT ([`LICENSE`](https://github.com/ken-ty/maestro-skills/blob/main/LICENSE)).
- **Install/pin:** `npx skills add ken-ty/maestro-skills`, or copy `skills/maestro/` into `.claude/skills/maestro/` ([README](https://github.com/ken-ty/maestro-skills)). No version pin is documented. **Caveat:** it is written in Japanese, has 0 stars, and is a single-author project; its value is in the content, not in support.

### 5.4 `tovimx/maestro-mobile-testing-skill`

- **What it is:** a single `SKILL.md` (no references) aimed at React Native/Expo, covering YAML flows, `testID` selectors, adaptive auth state, optimistic-update verification, GraalJS scripting, Cloud and CI ([`SKILL.md`](https://github.com/tovimx/maestro-mobile-testing-skill/blob/main/SKILL.md)).
- **Authoring (a):** useful for RN/Expo, but explicitly scoped there; it has no Compose/KMP guidance.
- **Inspection (b):** its MCP section claims "The MCP server exposes 47 tools organized by category", with command-level names such as `tapOn`, `scrollUntilVisible`, `inputText`, `launchApp`, `runFlow` ([`SKILL.md` § Maestro MCP Server](https://github.com/tovimx/maestro-mobile-testing-skill/blob/main/SKILL.md)). That is contradicted by the docs and source: the server exposes 9 documented tools (10 registered), and flows are run through `run`, not command-by-command tools ([MCP docs](https://docs.maestro.dev/get-started/maestro-mcp.md), [`McpServer.kt`](https://github.com/mobile-dev-inc/Maestro/blob/main/maestro-cli/src/main/java/maestro/cli/mcp/McpServer.kt)). This section is stale and would mislead an agent.
- **CI (c):** has CI/CD and Maestro Cloud sections, but no demonstrated pinned version and no JUnit publication.
- **Licence:** **ambiguous.** The frontmatter says `license: MIT`, but the repository has no `LICENSE` file and GitHub reports no licence ([repo contents](https://github.com/tovimx/maestro-mobile-testing-skill), [API metadata](https://api.github.com/repos/tovimx/maestro-mobile-testing-skill)). A frontmatter field is not a licence grant; adoption would require clarification from the author.
- **Install/pin:** no install section; the repository is one file, so installation means copying it. No pin.

### What the third-party skills collectively show

- **Flow authoring is well covered** — all four teach selectors, structure, waits, conditionals and platform specifics. `eagleisbatman` and `ken-ty` are the most useful for a Compose/Android app; `raphaelbarbosaqwerty` is the broadest reference.
- **Emulator inspection is inconsistently covered** — `raphaelbarbosaqwerty` uses the CLI (`hierarchy`/`studio`), `ken-ty` names the current MCP tool, `eagleisbatman` and `tovimx` describe MCP surfaces that do not exist. None defines a reliable inspect → act → re-inspect loop against the current server; the first-party MCP instructions do.
- **CI is fragmented** — JUnit commands appear in `eagleisbatman`, `ken-ty` and `raphaelbarbosaqwerty`; pinning appears in `eagleisbatman` and `ken-ty`. None provides a complete local-emulator job that pins the CLI, runs the flow, and publishes the JUnit report.

---

## 6. CI, version pinning and JUnit: what is first-party

These primitives exist and are documented, but they are **primitives**, not wiring:

- **JUnit XML:** `maestro test --format junit --output build/report.xml ./e2e`. "JUnit is the standard for CI/CD integration and for test reporting." Reports are not written into `--test-output-dir`; `--output` is separate ([Test reports and artifacts](https://docs.maestro.dev/maestro-flows/workspace-management/test-reports-and-artifacts.md)). Flow-level `properties`, plus reserved `junitId`/`junitClassname`, let a project control the `<testcase>` attributes.
- **Pinned version:** `MAESTRO_VERSION` before the install script; documented specifically for "team or CI/CD compatibility" ([Update the Maestro CLI](https://docs.maestro.dev/maestro-cli/how-to-install-maestro-cli/update-the-maestro-cli.md)).
- **Official GitHub Action:** the only first-party action documented in the docs is `mobile-dev-inc/action-maestro-cloud`, which is for **Maestro Cloud** ([repo](https://github.com/mobile-dev-inc/action-maestro-cloud), [CI/CD integration index](https://docs.maestro.dev/maestro-cloud/ci-cd-integration.md)). The organisation also carries an undocumented `action-upload` repository with no description, which I did not verify ([org repos](https://github.com/mobile-dev-inc)). I found **no documented first-party action for running the CLI against a local emulator**.
- **Emulator lifecycle:** the docs' CI guidance is Cloud-centric; for a local emulator the project supplies its own runner/emulator setup (the general Android pattern is documented by GitHub/Android, not Maestro).

So requirement (c) is a **documented set of flags plus a workflow the project writes**, not an artifact anyone can install.

---

## Gaps

What none of the examined artifacts covers, and the project would still have to build:

1. **A first-party, consumer-facing Maestro Agent Skill.** None exists. The repo's skills are maintainer release tooling; the docs corpus never mentions `SKILL.md` or Agent Skills. Everything available is third-party, single-maintainer, and none documents support for Maestro 2.13.0.
2. **KMP / Compose Multiplatform specifics.** No skill mentions Kotlin Multiplatform, Compose Multiplatform, Gradle source sets, `androidDeviceTest`, or the project's testTag conventions. `eagleisbatman` covers native Android/Compose at the selector level; `tovimx` is RN/Expo; `raphaelbarbosaqwerty` and `ken-ty` are framework-agnostic with Flutter/RN notes. The project's own selectors, flow layout, tags and fixtures are not in any of them.
3. **A working repair loop bound to the current MCP server.** The MCP server exposes `inspect_screen`/`take_screenshot`/`run` and states the loop, but no skill encodes it correctly for consumers. Maestro's own `diagnose-maestro-failure` is the right *pattern* (read `commands.json`, screenshots, hierarchy, logs; classify; propose fixes) but is hard-coded to `mobile-dev-inc/Maestro` CI artifacts and its `tests/demo_app/passing/` layout. A project-specific repair skill would have to define its own artifact paths and failure taxonomy.
4. **A local-emulator CI job for GitHub Actions** that: installs a **pinned** CLI (`MAESTRO_VERSION`), boots an emulator with KVM, waits for boot, installs the APK, runs the flow directory, writes JUnit, uploads artifacts, and publishes the report. The first-party action is Cloud-only; the skills show fragments, not this job.
5. **A Maestro version policy and upgrade procedure.** The project would need to choose a pinned version, record it, and define when/how to bump — plus re-verify the MCP surface after each bump, because the tool list changed between the archived Python package, older skills, and 2.13.0. No examined artifact provides this.
6. **OpenCode wiring.** The MCP docs name Claude Code, Claude Desktop, Codex, Copilot CLI, Cursor, Gemini and generic stdio, but not OpenCode. The generic block should work, but the project would document and test it itself. Likewise, only `eagleisbatman` is packaged as a plugin, and that manifest is Claude-specific; the other skills are plain `SKILL.md` folders that must be copied into whatever skills directory the harness uses.
7. **Licence/attribution hygiene for third-party skills.** `tovimx` has no `LICENSE` file (only a frontmatter claim), and none of the skills documents a commit/tag pin. Adopting any of them wholesale would need a provenance record and a decision about tracking upstream.
8. **Documentation parity for the MCP surface.** `describe_cloud_run` exists in source but not in the docs table; the CLI docs omit `maestro hierarchy` even though the command exists. A project writing its own skill must read the source, not only the docs, to enumerate tools accurately.

---

## Verdict

**No off-the-shelf Agent Skill covers the need as specified.** The three requirements are not met by any single artifact, and the closest candidates each fail at least one:

- **Maestro MCP is the reusable runtime that does exist**, and it is first-party, Apache-2.0, and covers (a) and (b) mechanically: `cheat_sheet` and validated `run` for authoring, `list_devices`/`inspect_screen`/`take_screenshot`/`run` for inspection, plus a Viewer. It does not cover (c) at all.
- **`ken-ty/maestro-skills`** is the closest skill: MIT, current MCP tool naming, pinning and JUnit. But it is Japanese-only, single-author, unversioned, and says nothing about KMP/Compose or local-emulator CI.
- **`eagleisbatman/maestro-skill`** has the best Compose/native-Android authoring material and the best CI snippets, but its MCP section is stale enough to be actively wrong, and its CI examples are Expo/Cloud rather than a local pinned emulator job.
- **`raphaelbarbosaqwerty/maestro-dev-skills`** is the best broad reference, uses the CLI rather than MCP, documents `--format junit` but not pinning, and has no complete local-emulator CI job.
- **Anthropic's repository** has nothing mobile or Maestro-related, and **Maestro's own skills** are maintainer-only.

In practical terms: the emulator-inspection layer already exists as the first-party MCP server and is a configuration step; the remaining work is the **thin project-specific skill** (flow conventions, KMP/Compose selectors, Maestro version policy, a repair loop against the current MCP tools, and its own artifact paths) and the **CI workflow** that pins the CLI and publishes JUnit. A third-party skill can serve as source material for the authoring guidance, but none is a drop-in for all three requirements, and the two that mention MCP tool names should not be trusted without checking them against `McpServer.kt`.

---

## Flagged / not verified

- **`npx skills add` semantics.** The `raphaelbarbosaqwerty` and `ken-ty` READMEs document only `npx skills add <owner>/<repo>`; I did not verify whether that CLI supports tags, commits or lockfiles, so "no pin is documented" is not the same as "pinning is impossible".
- **Claude Code plugin portability.** `eagleisbatman` is packaged with `.claude-plugin/plugin.json`; I did not test installing it into OpenCode or any non-Claude harness. The `SKILL.md` payload looks portable, but that is an inference from the file layout, not a verified install.
- **Star counts and last-push dates** are point-in-time GitHub API values from 2026-12-07, not quality signals.
- **`tovimx` licence.** `MIT` appears only in `SKILL.md` frontmatter; there is no `LICENSE` file and GitHub reports `license: null`. Treat the licence as unconfirmed until the author clarifies.
- **Third-party skill correctness beyond MCP tool names.** I verified the MCP tool-name mismatches against Maestro's docs and source. I did not execute the skills' flows, so their YAML examples and platform claims are unverified except where they agree with Maestro's docs.
- **Maestro Cloud tooling.** `describe_cloud_run` is present in source and absent from the docs table; I did not verify its behaviour against a live Cloud account.
- **OpenCode support.** The generic stdio config is documented, but OpenCode is not in Maestro's named client list, and I did not run `maestro mcp` under OpenCode.

---

## References

**Maestro documentation**
- Maestro MCP Server — https://docs.maestro.dev/get-started/maestro-mcp.md
- Documentation index (agent corpus) — https://docs.maestro.dev/llms.txt
- Full documentation corpus — https://docs.maestro.dev/llms-full.txt
- Test reports and artifacts (JUnit, HTML, output dirs) — https://docs.maestro.dev/maestro-flows/workspace-management/test-reports-and-artifacts.md
- Update the Maestro CLI (`MAESTRO_VERSION`) — https://docs.maestro.dev/maestro-cli/how-to-install-maestro-cli/update-the-maestro-cli.md
- Maestro CLI commands and options — https://docs.maestro.dev/maestro-cli/maestro-cli-commands-and-options.md
- CI/CD integration index (Cloud-first) — https://docs.maestro.dev/maestro-cloud/ci-cd-integration.md
- Community projects — https://docs.maestro.dev/extra-materials/community/community-projects.md
- What is Maestro? — https://docs.maestro.dev/get-started/what-is-maestro.md
- Jetpack Compose support (black-box via AccessibilityService) — https://docs.maestro.dev/get-started/supported-platform/android/jetpack.md

**Maestro source and repositories**
- Maestro repository — https://github.com/mobile-dev-inc/Maestro
- Maestro licence (Apache-2.0) — https://github.com/mobile-dev-inc/Maestro/blob/main/LICENSE
- MCP design note — https://github.com/mobile-dev-inc/Maestro/blob/main/maestro-cli/src/main/java/maestro/cli/mcp/README.md
- MCP server registration and instructions — https://github.com/mobile-dev-inc/Maestro/blob/main/maestro-cli/src/main/java/maestro/cli/mcp/McpServer.kt
- `describe_cloud_run` tool — https://github.com/mobile-dev-inc/Maestro/blob/main/maestro-cli/src/main/java/maestro/cli/mcp/tools/DescribeCloudRunTool.kt
- `maestro hierarchy` command — https://github.com/mobile-dev-inc/Maestro/blob/main/maestro-cli/src/main/java/maestro/cli/command/PrintHierarchyCommand.kt
- First-party maintainer skills — https://github.com/mobile-dev-inc/Maestro/tree/main/.claude/skills
- First-party diagnosis subagent — https://github.com/mobile-dev-inc/Maestro/blob/main/.claude/agents/diagnose-maestro-failure.md
- Repository agent guide — https://github.com/mobile-dev-inc/Maestro/blob/main/AGENTS.md
- Release metadata — https://api.github.com/repos/mobile-dev-inc/Maestro/releases/latest
- Archived standalone MCP — https://github.com/mobile-dev-inc/maestro-mcp
- Archived MCP README — https://github.com/mobile-dev-inc/maestro-mcp/blob/main/README.md
- Cloud-only GitHub Action — https://github.com/mobile-dev-inc/action-maestro-cloud
- Organisation repositories — https://github.com/mobile-dev-inc

**Anthropic**
- Skills repository — https://github.com/anthropics/skills
- Skills directory — https://github.com/anthropics/skills/tree/main/skills
- `webapp-testing` skill — https://github.com/anthropics/skills/blob/main/skills/webapp-testing/SKILL.md
- `webapp-testing` licence (Apache-2.0) — https://github.com/anthropics/skills/blob/main/skills/webapp-testing/LICENSE.txt

**Third-party skills**
- `eagleisbatman/maestro-skill` — https://github.com/eagleisbatman/maestro-skill
- `eagleisbatman` `SKILL.md` — https://github.com/eagleisbatman/maestro-skill/blob/main/skills/maestro-testing/SKILL.md
- `eagleisbatman` QA/CI reference — https://github.com/eagleisbatman/maestro-skill/blob/main/skills/maestro-testing/references/qa-workflows.md
- `raphaelbarbosaqwerty/maestro-dev-skills` — https://github.com/raphaelbarbosaqwerty/maestro-dev-skills
- `raphaelbarbosaqwerty` debugging reference — https://github.com/raphaelbarbosaqwerty/maestro-dev-skills/blob/main/rules/debugging.md
- `raphaelbarbosaqwerty` CI reference — https://github.com/raphaelbarbosaqwerty/maestro-dev-skills/blob/main/rules/ci-integration.md
- `ken-ty/maestro-skills` — https://github.com/ken-ty/maestro-skills
- `ken-ty` platform reference — https://github.com/ken-ty/maestro-skills/blob/main/skills/maestro/references/platforms.md
- `ken-ty` CI reference — https://github.com/ken-ty/maestro-skills/blob/main/skills/maestro/references/ci.md
- `ken-ty` setup reference — https://github.com/ken-ty/maestro-skills/blob/main/skills/maestro/references/setup.md
- `tovimx/maestro-mobile-testing-skill` — https://github.com/tovimx/maestro-mobile-testing-skill
- `tovimx` `SKILL.md` — https://github.com/tovimx/maestro-mobile-testing-skill/blob/main/SKILL.md

**Licences**
- GNU licence list, GPL-compatible licences — https://www.gnu.org/licenses/license-list.html#GPLCompatibleLicenses
