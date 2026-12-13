---
status: accepted
---

# One JSON document module for app-private documents

Eleven app-private documents — the device's own state, neither a **Vault** record
nor a **Derived asset** — hand-wrote the same load: read the bytes, decode them,
fall back to a default on anything unreadable, and write the whole document back
atomically. Only the path, the serialised type and the default varied.
[ADR-0023](0023-provider-configuration-is-app-private-settings.md) established the
pattern for the provider configuration; it was copied ten more times, each copy
with its own interface and, for most of them, an in-memory fake, a contract suite
and a file-layout test.

The copies had already drifted. `JsonAnkiSettingsStore` reported a refused write as
`false` while the others threw; `JsonLanguageSettingsStore` mapped a wire document
to a domain value; two stores read `null` instead of a default; every store took a
`json: Json = Json` parameter that no caller ever supplied.

## The decision

### `core.document`

`JsonDocument<T>` in `app.lekto.core.document` owns one JSON document over a
`VaultFileSystem`: its path, its `KSerializer<T>`, and its `default: T`. `read()`
returns the decoded document, or `default` when the file is absent, corrupt, or
written in a shape this build cannot read. `write(value)` encodes and calls
`writeAtomically`; a failure propagates. `delete()` removes the file, and removing
an absent file is not an error.

The class is public because `integrations/anki` is a separate Gradle module, and
`core` production code cannot share an internal type across that boundary.

It owns one strict `Json` instance and exposes no parameter for it. The document
records choices, not defaults: encoding omits defaulted fields, so a change to a
default reaches a reader who never overrode it. A shape this build cannot fully
read degrades to `default` rather than being partially interpreted. Tolerating
additive fields is a separate decision with its own behaviour change; the strict
instance keeps this extraction neutral.

### The stores keep their interfaces

Each of the eleven stores stays an interface with its own KDoc and fake; its
platform implementation becomes a path, a serializer, a default and a delegation.
The depth now lives in `JsonDocument`, not in the store. A generic
`DocumentStore<T>` would replace the domain seam with an infrastructure type and
would still need exceptions for `AnkiSettingsStore`'s `Boolean`, for
`LanguageSettings`' document mapping, and for the nullable documents.

### Scope: eleven documents

In scope: the theme, guide progress, language settings, reading preferences, sync
settings, sync outcome, LLM settings, translation engine, offline run marker,
sample dismissal, and Anki settings.

Out of scope, each for its own reason:

- `JsonVaultStore` is the **Vault**: one file per record (ADR-0003), not one
  document.
- `JsonRemoteIndexStore` and `JsonTombstoneStore` are multi-record sync
  bookkeeping. They differ from the settings in what a corrupt document must do:
  the remote index falls back to empty because a full listing rebuilds it, while
  the tombstones fail loudly because emptying the memory of deletion can
  resurrect deleted records. One document module cannot own both policies without
  pretending they are the same. The tombstone failure is pinned by a regression
  test; before this record it was accidental.

### Tests

`JsonDocumentTest` covers the document seam over the in-memory filesystem, and
`JsonDocumentDirectoryTest` repeats it over a real directory: absent, corrupt,
unknown enum value, round-trip, replacement, a refused write, and `delete` present
and absent. Each store keeps one binding test — its default when absent, and one
round-trip — so a wrong path, serializer or default is still caught. The
behaviour-specific tests stay: the language document mapping, Anki's `Boolean`,
and the nullable documents with their `clear`.

The nine duplicated contract suites in `testkit`, their `commonTest` runners and
their `jvmTest` directory twins are deleted. The in-memory fakes stay: they are
test doubles the application uses, not copies of the JSON logic.
`docs/development.md` now says that a seam which delegates wholly to a tested seam
needs a binding test, not a duplicated contract.

## Consequences

- One implementation of the settings corruption policy, one write seam, one place
  where a document's format is decided. A new app-private document is a small
  class, a serializer and a default, with no duplicated body and no contract
  suite.
- The two sync bookkeeping documents keep their own corruption policies, now
  named and tested rather than accidental.
- The `json` constructor parameter disappears from the eleven stores; no caller
  passed it.
- Deleting the contracts removes the guard that the in-memory fakes match their
  platform stores. The fakes are `var`-backed doubles whose fidelity the
  application tests already depend on, and the risk is accepted.

## Rejected

- **One generic `DocumentStore<T>` replacing the named interfaces.** It leaks an
  infrastructure type into the application and still needs exceptions for the
  three stores whose behaviour is not a plain load/save.
- **One `VaultCodec` for every document.** The vault's codec is pretty-printed and
  tolerant of unknown keys for exports that cross versions; a setting has neither
  need, and adopting it would silently change every setting's format and its
  documented degrade rule.
- **Including the two sync bookkeeping documents.** Their corruption policies are
  different on purpose; a shared module would either flatten the difference or
  expose a policy parameter for two callers.
- **Tolerating unknown keys now.** It is the better end state for additive fields,
  but it changes behaviour and deserves its own change with its own tests.
- **Keeping the contract suites.** After the extraction they test the same
  delegation eleven times over two filesystems.

## Update — the mastery palette is the twelfth document

ADR-0068 adds the reader's **Mastery palette** as a twelfth app-private document,
`mastery-palette.json` under the settings root. It is an ordinary caller of this
module — a path, a serializer and a default — so neither the decision nor the
implementation above changes. The counts in the history above record the state
ADR-0061 was accepted in; the current number is twelve.
