---
name: deliver-spec
description: "Implement the result of /to-spec and /to-tickets in code: one `deliver` subagent per ticket across the frontier, landed as a single PR, closed with a milestone report."
disable-model-invocation: true
---
# Deliver Spec

You have been provided a spec. This spec should have tickets associated with it, describing how to implement the spec.

The issue tracker should have been provided to you. If not, tell the user to run `/setup-matt-pocock-skills`.

The goal is the entire spec implemented on a single **integration branch**, with every ticket resolved the way the issue tracker closes work.

The tickets are not a list of steps. They are a **task graph** with blocking relationships between them. This means there is always a **frontier** of tickets which are ready to be grabbed.

The tracker gives the starting graph but goes stale mid-run: tickets only close when the PR merges, so its blocked-by count lies until the end. Track the tickets merged into the integration branch, and compute the frontier from that.

Start every subagent with a fresh context window, spawned with the model named in the driving prompt, or `opencode-go/deepseek-v4.1-flash#high` when none is named.

Communication to and from subagents should be sparse. Communicate primarily through **context pointers**: to the spec, tickets, research notes, and previous commits. Don't duplicate information already available via pointers.

**Implementer subagents** should be run in the background where possible for maximum concurrency. They use `read`/`grep`/`glob` for files and `shell` for builds, git and GitHub — a `cat`, `ls` or `grep` through the shell spends context on what a dedicated tool returns cleanly.

## Waiting

- **Dispatch and stop.** A `subagent` call returns a session id, not a result. After dispatching, end the turn with one line; the harness reports when a child goes idle. Never `sleep`, poll `ps`, read the child's worktree, or re-run `git status`/`git log` while it runs: those calls spend context without moving the work.
- **Wait for CI with one blocking command.** `scripts/ci-wait <pr>` wraps `gh pr checks --watch` and prints the final table. Use it instead of a `sleep` loop, and before `scripts/sonar-pr --wait`.

## Build budget

A full `check` builds every module and runs every test lane. It is the landing
gate, not an iteration step.

- **Implementers never run `check`.** Iterate with one Gradle invocation per
  step: the touched desktop suite and its same-named Android twin in one call
  (`--tests "<Screen>SemanticsTest"` matches both), then `:architecture:test`,
  `ktlintFormat` and `detekt` in another. A `--tests` filter applies to every
  test task in the call, so only pair tasks that share the filter.
  `scripts/gradlew-locked` refuses `check` on `feat/*` and `fix/*` branches, so
  this is enforced, not advised.
- **The merger runs the full gate once, per ticket, on the integration branch,
  just before pushing.** It runs in the foreground under a `timeout`:

  ```sh
  LEKTO_FINAL_GATE=1 scripts/gradlew-locked check -Proborazzi.test.verify=true
  ```

- **Skip a redundant run.** When the merged tree is identical to a branch that
  already passed the gate (`git diff <branch> HEAD` is empty), push without
  rerunning it.
- **Never background a gate and poll a PID.** A command that reports when it
  exits needs no watcher; a `while kill -0 …` loop is how a merger hangs for an
  hour after its build has finished. A gate runs in the foreground; there is
  nothing to `sleep` for.

## Merge and review

- **Merge directly when it is clean.** If the ticket branch already contains the
  integration tip and `git merge` reports no conflict, merge and push from the
  parent session. Spawn a **merger subagent** only for a conflict, or for a
  branch that has not passed its gate.
- **Freeze before reviewing.** Once the integration branch is pushed, nobody
  edits it. The standards review, the spec review, the docs audit and the Sonar
  read all run read-only against that same commit.
- **Read Sonar as a reviewer, not a second workstream.** `scripts/sonar-pr --wait`
  prints the pull request's open issues once `fast` and the `sonar` lane have
  finished; run it beside the reviews, on the frozen commit. Without `--wait`,
  run `scripts/ci-wait <pr>` first.
- **Aggregate, then fix once.** Hand every review, docs and Sonar finding to one
  implementer, land one commit, then re-run the gate and the scan on that commit.
  Review the delta only. No code changes land while a review is reading the tree.

## Steps

1. Read the spec and tickets to understand the task graph.
2. (optional) Use a writable **exploration subagent** to conduct any exploration required by the tickets - relevant codebase files or external documentation. Use a `general` subagent when the notes must be saved: the `explore` agent is read-only, so with it the parent writes the notes. The notes go in a directory outside the repo, accessible by all future subagents. This lets **implementer subagents** focus on implementation rather than exploration.
3. Create the integration branch. If the issue tracker closes work through PRs, or the user asks for one, open a draft PR after the first merge in step 5 (a branch with no commits ahead of main can't open one), marked as closing the spec and tickets.
4. Use a fresh **implementer subagent** for each ticket, each in its own worktree on its own branch. Each implementer subagent:
   - confirms its worktree is based on the integration branch before starting, and resets onto it if not;
   - calls the Skill tool with `tdd` and `clean-code` to build the ticket;
   - includes its docs in the same branch: a user-visible change updates `guide/` and `docs/design.md`, a new term updates `CONTEXT.md`, a module or arrow updates `ARCHITECTURE.md`. The final docs audit checks the tree; it does not write the guide for the first time;
   - merges the integration branch tip into its own branch before reporting done
5. Once an **implementer subagent** completes, merge its work to the integration branch. A conflict-free merge whose branch contains the integration tip is done directly by the parent; a **merger subagent** handles a conflict. Run the full gate once on the result (see [Build budget](#build-budget)), then push; the `fast` lane validates it again. When you need the lane's answer, use `scripts/ci-wait <pr>` once instead of polling.
6. If this changes the **frontier** of available tickets, kick off more **implementer subagents** to work on the new tickets. This allows for maximum concurrency.
7. Once all tickets are complete, push the integration branch and freeze it. Run the Skill tool with `code-review` and `sync-docs` read-only on that commit, and `scripts/sonar-pr --wait` for the pull request's detailed findings. Aggregate every finding and hand the list to one fresh **implementer subagent**; land one commit, then re-run the gate and the scan on it.
8. If a draft PR exists, mark it ready for review. Otherwise, resolve each ticket the way the issue tracker closes work, and report the integration branch.
9. Clean up all **implementer subagent** worktrees.
10. Close with a novice summary, in the user's language. A short summary a  
non-engineer can follow: what changed, why it matters, and what they must still  
do. Write it in the language the user writes to you in. When the messages are too short to tell the language, fall back to the environment locale (`LANG`/`LC_ALL`); when that is still unclear, ask. 