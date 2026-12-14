# Contributing

Lekto is built in the open. Issues and pull requests live on
[GitHub](https://github.com/Domingax/lekto), and the rules agents and humans
follow are the same.

Install the commit hook once per clone:

```sh
./scripts/setup.sh
```

The reference documents:

| Document | Answers |
| -------- | ------- |
| [`docs/development.md`](docs/development.md) | How the project is built, tested and gated |
| [`ARCHITECTURE.md`](ARCHITECTURE.md) | Which modules exist and which dependencies are allowed |
| [`docs/dependencies.md`](docs/dependencies.md) | Which licences are accepted and how alerts are triaged |
| [`docs/agents/issue-tracker.md`](docs/agents/issue-tracker.md) | Where issues and specs live |
| [`guide/AGENTS.md`](guide/AGENTS.md) | How the end-user guide is kept in step |

## Commits

Conventional Commits, enforced by `.githooks/commit-msg`:

```text
<type>(<scope>): <description>
```

Types: `feat`, `fix`, `docs`, `style`, `refactor`, `perf`, `test`, `build`, `ci`,
`chore`, `revert`. The scope is optional and names the module or area. A breaking
change takes `!` before the colon and a `BREAKING CHANGE:` footer. The subject is
imperative, lower-case and has no trailing period; the hook checks the shape, a
reviewer checks the prose.

## Build and check

```sh
./gradlew check                          # build, tests, ktlint and detekt
./gradlew :app:run                       # the desktop client
./gradlew :app:assembleDebug             # the Android debug APK
```

`check` is the landing gate. Run it on the final diff of a pull request: CI's
`fast` lane also runs `koverXmlReport` and verifies the Roborazzi goldens, which
a local `check` alone does not. Without an Android SDK the project builds as a
desktop/JVM project. See
[docs/development.md#commands](docs/development.md#commands) for the rest of the
commands.

## Pull requests

A pull request's title becomes its commit when the branch is squash-merged, so it
keeps the same `<type>(<scope>): <description>` shape as a commit.

Keep the change small and single-purpose. Link the issue with `Closes #<n>` and
follow `.github/pull_request_template.md`:

- **Summary** — the smallest view that makes the change clear.
- **Evidence** — the red → green.
- **Merge Danger** — one-way or two-way door, and blast radius.

The pull request is ready when CI is green.

## ADRs

Write an ADR in `docs/adr/NNNN-slug.md` when a decision is hard to reverse,
surprising without context, and the result of a real trade-off: a module
boundary, the on-disk format, the sync contract, the reader substrate, the
licence, or a reversal of an existing ADR. Number new ADRs in sequence (the next
free number); supersede a merged ADR rather than editing it.

## CONTEXT.md

Update `CONTEXT.md` in the same change that resolves or renames a domain term.
It holds definitions only, never implementation detail. If code uses a term the
glossary does not define, one of the two is wrong.
