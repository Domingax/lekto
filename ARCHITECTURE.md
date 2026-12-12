# Architecture

Lekto is a Kotlin Multiplatform project: `core` is the domain and `app` is the
Compose Multiplatform client for Android and desktop. There is no backend; user
data lives in the **Vault** on the device (ADR-0002).

## Modules

| Module | What it is |
| ------ | ---------- |
| `core` | The domain: vault, records, merge, tokenisation, word identity, vocabulary, import and library, sync engine, parsers, dictionary-pack reader. Production code depends on no other Lekto module. |
| `testkit` | Contract suites and in-memory fakes for the other modules' tests. Test-scoped; never production. |
| `integrations/webdav` | The WebDAV sync driver (JVM and Android) behind one `WebDavTransport` seam. |
| `integrations/anki` | The outbound Anki bridge and its pure note mapping, behind one `AnkiBridge` port: AnkiDroid's provider on Android, AnkiConnect's local HTTP API on desktop. |
| `integrations/offline-translation` | The on-device translation engine adapter behind `core`'s `OfflineTranslator` port: Android and desktop Linux x86-64, Windows x86-64 and macOS arm64 (macOS Intel and Linux arm64 report the engine unavailable). |
| `app` | The Compose Multiplatform application (Android + desktop). |
| `tools/dictionaries` | The standalone dictionary-pack pipeline and sample catalogue. |
| `tools/catalogue` | The standalone catalogue pipeline: walks each book source and writes the bundled Catalogue asset. |
| `architecture` | The architecture tests: module boundaries and naming conventions. Test-only; reads the tree and depends on no module. |

`tools/icons`, `tools/packaging` and `guide/` are not modules. `guide/` is the
end-user VitePress site, built by its own npm toolchain (ADR-0051).

## Allowed dependencies

```text
app ──────────────► core
app ──────────────► integrations/*
integrations/* ───► core
testkit ──────────► core
testkit ──────────► integrations/*   (test-scoped with testkit; never production)
core (production) ─► nothing
nothing ──────────► app
architecture        (reads the tree; depends on no module)
tools/dictionaries  (standalone)
tools/catalogue     (standalone)
```

- `core` production code depends on no Lekto module. Its tests may depend on
  `testkit`; that edge is test-only.
- `integrations/*` depend on `core` through its published seams; `core` never
  names an integration.
- Only `integrations/offline-translation` names the on-device engine
  (`com.llamatik`; the Android AAR for `androidMain`, the JVM artefact for
  `jvmMain`); an architecture rule fails any other module that declares it.
- Both composition roots wire the adapter: Android unconditionally, and desktop
  only on Linux x86-64, Windows x86-64 and macOS arm64. On macOS Intel and Linux
  arm64 the desktop root wires no offline services at all, so the screen keeps its
  honest unavailable state (ADR-0067).
- Only `app` may depend on an integration in production; it is the composition
  root. `testkit` may depend on one for the shared fakes it hosts, under
  `testkit`'s own test-only scope, and that edge never reaches the shipped app.
- Nothing depends on `app`.
- `testkit` is test-scoped and must never reach production. Its fakes may
  depend on the integration ports they stand in for; that edge inherits
  `testkit`'s scope.
- `architecture` sits outside the graph it polices.

`./gradlew check` runs `:architecture:test`, so a violation fails the build
rather than waiting for review. Naming and placement rules are in
[`docs/development.md#naming-and-placement`](docs/development.md#naming-and-placement);
the decisions are ADR-0007 and ADR-0013.
