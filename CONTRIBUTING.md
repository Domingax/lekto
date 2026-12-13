# Contributing

Lekto is built in the open. Issues and pull requests live on
[GitHub](https://github.com/Domingax/lekto), and the rules agents and humans
follow are the same.

This page is the front door. The canonical documents are:

| Document | Answers |
| -------- | ------- |
| [`docs/development.md`](docs/development.md) | How the project is built, tested and gated |
| [`docs/contributing.md`](docs/contributing.md) | Commits, pull requests, ADRs and `CONTEXT.md` |
| [`ARCHITECTURE.md`](ARCHITECTURE.md) | Which modules exist and which dependencies are allowed |
| [`docs/dependencies.md`](docs/dependencies.md) | Which licences are accepted and how alerts are triaged |
| [`docs/agents/issue-tracker.md`](docs/agents/issue-tracker.md) | Where issues and specs live |
| [`guide/AGENTS.md`](guide/AGENTS.md) | How the end-user guide is kept in step |

## Before you start

Install the commit hook once per clone:

```sh
./scripts/setup.sh
```

Commits are [Conventional Commits](https://www.conventionalcommits.org/), in the
shape `<type>(<scope>): <description>`; the hook checks the shape and a reviewer
reads the prose.

## Build and check

```sh
./gradlew check                          # build, tests, ktlint and detekt
./gradlew :app:run                       # the desktop client
./gradlew :app:assembleDebug             # the Android debug APK
```

`check` is the landing gate. Run it on the final diff of a pull request: CI's
`fast` lane also verifies the Roborazzi goldens, which a local `check` alone does
not. Without an Android SDK the project builds as a desktop/JVM project.

## A pull request

Keep the change small and single-purpose, link the issue with `Closes #<n>`, and
open it with evidence: the smallest view that makes the change clear, and the red
→ green that proves it works. The pull request title becomes the squash commit, so
it keeps the commit shape.
