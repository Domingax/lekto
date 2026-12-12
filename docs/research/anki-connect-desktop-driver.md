# AnkiConnect as the desktop Anki driver: what the primary sources establish

**Date:** 2026-12-12
**Scope:** The facts a desktop (JVM, Compose Desktop) driver behind `AnkiBridge` needs from AnkiConnect: installation and reachability, availability detection, note-type creation and comparison, deck creation, adding notes and controlling which cards exist, duplicate identity, the error envelope and batching, and the two alternatives ADR-0054 rejected. This note does **not** choose the driver's internal design; it records what the sources say and marks what they do not.
**Method:** Primary sources only — AnkiConnect's own documentation and plugin source at `master`, the tagged READMEs that bracket behaviour changes, Anki's user manual, and Anki's Rust source for deck naming, search parsing, the on-disk schema and `.apkg` writing. AnkiConnect docs and source were read on **2026-12-12** at commit `97979f0a0629fedca75748874742c481af98958a`; Anki at commit `2f4046bf069d729c3ca9607769e57045b29647f1`; the manual at commit `5e42c2c4bfc6ef3af87a995920137c8d4ca6771e`. Versions and tag dates are point-in-time. Anything I could not verify is in [§ Open questions](#open-questions).

> **Headline:** AnkiConnect is a user-installed Anki add-on, not part of Anki. It is an HTTP listener on `127.0.0.1:8765`, speaks a legacy action protocol whose `version` action reports **6**, and additionally exposes a newer JSON-RPC API at `/api/v1` only in the 26.10+ line. The legacy API is the only protocol present across the whole Anki 2.1.15+ history, and it is sufficient for Lekto: `createModel`, `createDeck`, `addNote`, `findCards`, `cardsInfo`, `suspend`. Two things are weaker than the Android path assumes: native duplicate detection compares the **first field** (Lekto's `Word`), not `Key`, so the desktop driver must disable it with `allowDuplicate: true` and run the `Key` query itself; and there is **no per-card creation switch**, so "recognition only" or "context only" is always add-then-suspend.

---

## Version snapshot (2026-12-12)

| Component | State | Source |
|---|---|---|
| AnkiConnect add-on | Third-party add-on, AnkiWeb code **`2055492159`**; newest repository tag **`26.12.7.0`** | [README — Install and run](https://github.com/FooSoft/anki-connect/blob/master/README.md#install-and-run), [AnkiWeb listing](https://ankiweb.net/shared/info/2055492159), [tags](https://github.com/FooSoft/anki-connect/tags) |
| Legacy API | Action protocol, reports **version 6**; root path `/` (any path except `/api/v1`) | [legacy API — quick start](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#quick-start) |
| v1 API | JSON-RPC 2.0 at `POST /api/v1`; present from the 26.10 line, absent in 25.11 | [README](https://github.com/FooSoft/anki-connect/blob/master/README.md), [API v1](https://github.com/FooSoft/anki-connect/blob/master/API_V1.md), [25.11.9.0 tree](https://github.com/FooSoft/anki-connect/tree/25.11.9.0) |
| Default listener | **`127.0.0.1:8765`**, IPv4 socket | [`config.json`](https://github.com/FooSoft/anki-connect/blob/master/plugin/config.json), [`web.py` `listen`](https://github.com/FooSoft/anki-connect/blob/master/plugin/web.py) |
| Minimum Anki | **2.1.15** | [README](https://github.com/FooSoft/anki-connect/blob/master/README.md#install-and-run), [`plugin/__init__.py`](https://github.com/FooSoft/anki-connect/blob/master/plugin/__init__.py) |
| Anki on-disk schema (for §8) | SQLite, schema versions **11–18** with upgrade/downgrade scripts | [`storage/upgrades/mod.rs`](https://github.com/ankitects/anki/blob/main/rslib/src/storage/upgrades/mod.rs) |

---

## 1. Installation and reachability

### 1.1 It is an add-on, not a bundled server

AnkiConnect is installed by the user from AnkiWeb: Anki → **Tools → Add-ons → Get Add-ons** → code `2055492159` → restart Anki. The README's install section gives exactly those steps and links the AnkiWeb entry ([README — Install and run](https://github.com/FooSoft/anki-connect/blob/master/README.md#install-and-run), [AnkiWeb](https://ankiweb.net/shared/info/2055492159)). The architecture note says the add-on "runs inside Anki Desktop 2.1.15 or later" — it is a plugin process inside Anki, not a separate service ([ARCHITECTURE.md](https://github.com/FooSoft/anki-connect/blob/master/ARCHITECTURE.md)).

Two consequences follow directly:

- **No add-on, no listener.** The socket is created by AnkiConnect's `startWebServer` → `WebServer.listen`, not by Anki ([`plugin/__init__.py` `startWebServer`](https://github.com/FooSoft/anki-connect/blob/master/plugin/__init__.py), [`web.py` `listen`](https://github.com/FooSoft/anki-connect/blob/master/plugin/web.py)). Anki itself does not open a port for this.
- **Anki must stay running**, with the profile the application should use selected; "requests operate on the active profile's collection" ([README — Install and run](https://github.com/FooSoft/anki-connect/blob/master/README.md#install-and-run)).

The minimum Anki is **2.1.15**, and the check is real code: `required_anki_version = (2, 1, 15)` raises at load on an older Anki ([`plugin/__init__.py`](https://github.com/FooSoft/anki-connect/blob/master/plugin/__init__.py)). Some methods need newer native features and answer `unsupportedCapability`; `api.describe` reports what the running instance supports ([README — Install and run](https://github.com/FooSoft/anki-connect/blob/master/README.md#install-and-run), [API v1 error table](https://github.com/FooSoft/anki-connect/blob/master/API_V1.md#requests-authentication-and-errors)).

### 1.2 What it listens on

The shipped defaults are:

| Setting | Default | Meaning |
|---|---|---|
| `webBindAddress` | `127.0.0.1` | listener address |
| `webBindPort` | `8765` | HTTP port |
| `apiKey` | `null` | optional authentication key |
| `webCorsOriginList` | `["http://localhost"]` | allowed browser origins |
| `ignoreOriginList` | `[]` | origins whose permission prompts are suppressed |

Source: [README — Configuration](https://github.com/FooSoft/anki-connect/blob/master/README.md#configuration), [`config.json`](https://github.com/FooSoft/anki-connect/blob/master/plugin/config.json), and the same defaults in [`plugin/util.py`](https://github.com/FooSoft/anki-connect/blob/master/plugin/util.py).

`webBindAddress` is passed straight to `socket.bind((webBindAddress, webBindPort))` on a `socket.AF_INET` socket ([`web.py` `listen`](https://github.com/FooSoft/anki-connect/blob/master/plugin/web.py)). So it is the interface the listener binds to; `127.0.0.1` is loopback-only, and any non-loopback value exposes the API on that interface. The docs describe the setting only as "listener address, normally `127.0.0.1` for local applications" and do not discuss the security implication ([`config.md`](https://github.com/FooSoft/anki-connect/blob/master/plugin/config.md)). Two practical notes from the source, not the prose:

- The socket is **IPv4-only**. A client that resolves `localhost` to `::1` can fail to connect even though AnkiConnect is healthy; connecting to `127.0.0.1` avoids that ([`web.py` `listen`](https://github.com/FooSoft/anki-connect/blob/master/plugin/web.py)).
- The current line also lets `ANKICONNECT_BIND_ADDRESS` override the configured address, but that is an environment detail, not a documented user setting ([`plugin/util.py`](https://github.com/FooSoft/anki-connect/blob/master/plugin/util.py)).

### 1.3 Which protocol, and what version it reports

There are two protocols in the current add-on:

- **Legacy**, at `POST http://127.0.0.1:8765/` (any request path other than `/api/v1`, including query strings). Every request is `{"action": ..., "version": 6, "params": {...}}` plus an optional `"key"`. The `version` action "Return the configured legacy API version, normally `6`" ([legacy — `version`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#version), [legacy — quick start](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#quick-start)).
- **v1**, at `POST http://127.0.0.1:8765/api/v1`, JSON-RPC 2.0 with string entity IDs and operation handles. It is the README's recommendation for new integrations, but it is **not present in 25.11.9.0** — the 25.11 README has no v1 guide and no `API_V1.md` ([README](https://github.com/FooSoft/anki-connect/blob/master/README.md), [25.11.9.0 README](https://github.com/FooSoft/anki-connect/blob/25.11.9.0/README.md)). Both endpoints operate on the same collection ([README](https://github.com/FooSoft/anki-connect/blob/master/README.md)).

One envelope trap: **omitting `version` selects version 4**, and versions 4 and below return a bare JSON result without the `{"result": ..., "error": ...}` envelope ([legacy — Authentication and response versions](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#authentication-and-response-versions)). A driver must send `"version": 6` explicitly.

There is also an undocumented convenience in the transport: a request with an empty body gets `{"apiVersion": "AnkiConnect v.6"}` before the permission and API-key checks ([`web.py` `handlerWrapper`](https://github.com/FooSoft/anki-connect/blob/master/plugin/web.py)). It is not in the README or either API guide, so it is a source-level detail, not a contract to build on.

### 1.4 OS-specific setup

- **Windows:** allow Anki through the firewall if prompted; nothing else ([README — Configuration](https://github.com/FooSoft/anki-connect/blob/master/README.md#configuration)).
- **macOS:** AnkiConnect suppresses App Nap automatically after the listener starts, for the process lifetime, and still allows normal system sleep. "No `defaults write` commands or separate App Nap add-on are needed" ([README — Install and run](https://github.com/FooSoft/anki-connect/blob/master/README.md#install-and-run), [ARCHITECTURE.md](https://github.com/FooSoft/anki-connect/blob/master/ARCHITECTURE.md)).
- **Linux:** no OS-specific step is documented.
- **All platforms:** restart Anki after installing the add-on or changing listener settings ([README — Configuration](https://github.com/FooSoft/anki-connect/blob/master/README.md#configuration), [`config.md`](https://github.com/FooSoft/anki-connect/blob/master/plugin/config.md)).

No launcher change is needed on any OS for the defaults. The only "configuration" is the add-on's JSON config (edited through **Tools → Add-ons → Anki-Connect → Config**), and only if the user wants a non-default bind address/port or an API key.

### 1.5 `apiKey`, `webCorsOriginList`, `webBindAddress` for a non-browser JVM client

**`apiKey` does matter.** It defaults to `null` (authentication disabled), but if the user sets it, every action except `requestPermission` must present it: the legacy protocol uses the request body's `"key"`, v1 uses `Authorization: Bearer <key>`. A missing or wrong key in the legacy path produces an ordinary error envelope (`"valid api key must be provided"`), not an HTTP 401 ([README — Configuration](https://github.com/FooSoft/anki-connect/blob/master/README.md#configuration), [`plugin/__init__.py` `dispatch_legacy`](https://github.com/FooSoft/anki-connect/blob/master/plugin/__init__.py), [legacy — Authentication](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#authentication-and-response-versions)). A desktop driver therefore needs an optional key setting if it wants to work against a key-protected instance.

**`webCorsOriginList` does not matter for a normal JVM client.** It is the allowed **browser** origin list. The transport computes `allowed = not origin or origin in origins` and only rejects with 403 when an `Origin` header is present and not allowed ([`web.py` `allowOrigin`](https://github.com/FooSoft/anki-connect/blob/master/plugin/web.py), [README — Configuration](https://github.com/FooSoft/anki-connect/blob/master/README.md#configuration)). A JVM HTTP client that sends no `Origin` header is allowed regardless of the list. If a library or a proxy adds an `Origin`, the list applies. `ignoreOriginList` is only about suppressing permission prompts for origins, not about API access ([`config.md`](https://github.com/FooSoft/anki-connect/blob/master/plugin/config.md)).

**`webBindAddress` is only about where the socket listens.** Default loopback is exactly what a local desktop driver needs; a user who changes it to a LAN interface is deliberately exposing the API (subject to `apiKey`), and the docs do not otherwise constrain it ([README — Configuration](https://github.com/FooSoft/anki-connect/blob/master/README.md#configuration), [`web.py` `listen`](https://github.com/FooSoft/anki-connect/blob/master/plugin/web.py)).

---

## 2. Availability detection

### 2.1 The cheapest call that proves something

The legacy `version` action is the cheapest documented probe: it returns the configured API version (normally `6`), does no collection work, and is explicitly in the set of actions that "never wait" for collection lifecycle work ([legacy — `version`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#version), [legacy — Compatibility and completion](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#compatibility-and-completion), [`plugin/__init__.py` `LEGACY_LIFECYCLE_EXEMPT`](https://github.com/FooSoft/anki-connect/blob/master/plugin/__init__.py)).

But `version` proves only that the **add-on** is answering. It does not prove that a collection is open. For "a usable Anki", follow it with a read-only collection call such as `deckNames` (array of deck names). If no collection is open, that call fails with the documented `collection is not available` error (§2.2c). The pair `version` → `deckNames` is the smallest documented sequence that proves both the add-on and the collection.

`requestPermission` is exempt from the API key, but it is for browser origins, may display an Anki dialog, and its reply is a permission object rather than a health signal; it is not the right probe for a JVM client ([legacy — `requestPermission`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#requestpermission)).

### 2.2 The three "not available" states

| State | Transport result | JSON/result | Source |
|---|---|---|---|
| **(a) Nothing listens on the address/port** — Anki closed, or the add-on disabled/not installed, or the port changed | TCP connect fails ("Connection refused"); there is no HTTP response and therefore no JSON | none | [README — Troubleshooting](https://github.com/FooSoft/anki-connect/blob/master/README.md#troubleshooting) |
| **(b) Anki is running but the add-on is missing/disabled** | Indistinguishable from (a): no listener, so connection refused | none | [README — Troubleshooting](https://github.com/FooSoft/anki-connect/blob/master/README.md#troubleshooting); the listener is created by the add-on ([`plugin/__init__.py` `startWebServer`](https://github.com/FooSoft/anki-connect/blob/master/plugin/__init__.py)) |
| **(c) Add-on answers, but no collection is open** | HTTP 200 (legacy action error) | `{"result":null,"error":"collection is not available"}` | [`web.py` `format_exception_reply`](https://github.com/FooSoft/anki-connect/blob/master/plugin/web.py); v1 code `1004 collectionUnavailable` ([API v1 error table](https://github.com/FooSoft/anki-connect/blob/master/API_V1.md#requests-authentication-and-errors)) |

The important correction to the question's framing is (b): **Anki never listens on 8765 by itself**. "Anki is running but AnkiConnect is disabled" is not a server that answers and refuses; it is simply a closed port, identical to "Anki is not running". Over HTTP, those two states are one bit. Distinguishing them would require inspecting the Anki process/add-on directory, which AnkiConnect does not expose as an API.

A fourth state the driver will meet if the user set a key: the add-on answers, but the request has no/wrong key. Legacy returns HTTP 200 with `{"result":null,"error":"valid api key must be provided"}`; v1 returns HTTP 401 with an empty body ([`plugin/__init__.py` `dispatch_legacy`](https://github.com/FooSoft/anki-connect/blob/master/plugin/__init__.py), [API v1 — Requests](https://github.com/FooSoft/anki-connect/blob/master/API_V1.md#requests-authentication-and-errors)).

### 2.3 Modal dialogs, stalls and timeouts

The docs are precise about some waits and silent about others.

Documented waits:

- Legacy requests that need the collection **wait up to 30 seconds** for active collection/lifecycle work (sync, profile switch, import, a previous request's write), then fail with `Collection lifecycle operation is active.` or `A collection operation is active.` ([legacy — Compatibility and completion](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#compatibility-and-completion); `LEGACY_WAIT_SECONDS = 30` in [`plugin/__init__.py`](https://github.com/FooSoft/anki-connect/blob/master/plugin/__init__.py)).
- Before a legacy write, open editors are asked to save pending input; an editor that does not save within **30 seconds** fails the write with `An open editor did not save its note.` ([legacy — Compatibility and completion](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#compatibility-and-completion)).
- A sync that needs a full-sync direction asks the user before replying; v1 models this as `waitingForUser` ([legacy — `sync`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#sync), [API v1 — Operations](https://github.com/FooSoft/anki-connect/blob/master/API_V1.md#operations-and-ordered-commands)).

Transport timing:

- The server closes a connection that has no pending request after **10 seconds** (`IDLE_TIMEOUT_SECONDS = 10` in [`web.py`](https://github.com/FooSoft/anki-connect/blob/master/plugin/web.py); v1 docs say "Socket read/write idle timeout is ten seconds; accepted work has no implicit execution timeout" — [API v1 — Notes and media](https://github.com/FooSoft/anki-connect/blob/master/API_V1.md#notes-and-media)). Once a request is accepted, it is **not** killed by an execution timeout.
- The README's summary is "Anki must remain running and responsive for requests to complete" ([README — Configuration](https://github.com/FooSoft/anki-connect/blob/master/README.md#configuration)).

**Open question:** the docs do not describe what a generic **modal dialog** (Preferences, Add Card, a warning box) does to API requests. The transport is non-blocking and keeps accepting while work is pending ([`web.py`](https://github.com/FooSoft/anki-connect/blob/master/plugin/web.py), [ARCHITECTURE.md](https://github.com/FooSoft/anki-connect/blob/master/ARCHITECTURE.md)), but collection/GUI actions are dispatched through Qt and Anki's task manager, and the docs only promise the specific 30-second wait above for editors/lifecycle and "user must choose" for full sync. Do not assume "a modal blocks everything"; do assume a request can hang past any client-side patience. A client-side connect/read timeout is mandatory in practice, because no execution timeout exists.

---

## 3. Note type (model) creation

### 3.1 `createModel`

The documented legacy signature is:

```
createModel(modelName, inOrderFields, cardTemplates, css=None, isCloze=False)
```

- `modelName` — the name to create.
- `inOrderFields` — array of field names in ordinal order.
- `cardTemplates` — array of objects with `Name` (optional), `Front`, `Back`. If `Name` is omitted, the templates are called `Card 1`, `Card 2`, and so on.
- `css` — optional; omitted means Anki's default CSS.
- `isCloze` — optional; default `false`.

Source: [legacy — `createModel`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#createmodel). The LaTeX header/footer default to Anki's new-note-type defaults. Field or template names that Anki considers repeats (Unicode NFC, case-insensitive; field names also ignore surrounding whitespace and some punctuation) return an error rather than being saved with a `+` suffix ([legacy — `createModel`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#createmodel), [API v1 — `noteTypes.create`](https://github.com/FooSoft/anki-connect/blob/master/API_V1.md#notetypescreate)).

The return is a **legacy note-type dictionary**, not a bare ID — it includes `id`, `name`, `flds` (each with `name`/`ord`), `tmpls` (each with `name`/`ord`/`qfmt`/`afmt`), `css`, and `sortf` ([legacy — `createModel` example result](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#createmodel); the historical sample result has the same shape: [22.2.19.0 README](https://github.com/FooSoft/anki-connect/blob/22.2.19.0/README.md#createmodel)). The current implementation projects the created note type and returns it ([`plugin/legacy.py` `model_action`](https://github.com/FooSoft/anki-connect/blob/master/plugin/legacy.py)).

For Lekto, the call is therefore: `modelName = "Lekto"`, `inOrderFields = ["Word","Translation","Context","ContextBlank","Book","Key"]`, `isCloze = false`, and two `cardTemplates` entries in ordinal order (`Reconnaissance` then `Contexte`), each with the `Front`/`Back` bodies from `LektoNoteType.TEMPLATES`.

### 3.2 Detecting an existing model and comparing its shape

The documented legacy surface has a full read (`findModelsByName`) plus narrower readers for one aspect at a time. `modelNames` is the cheap existence check; `findModelsByName` is the one call that returns the whole shape, including template ordinals:

| Call | Returns | Use |
|---|---|---|
| `modelNames()` | array of all note-type names | cheap existence check; names compare case-insensitively (see below) |
| `modelNamesAndIds()` | object name → numeric ID | name/id resolution |
| `findModelsByName(modelNames)` | array of full legacy note-type dictionaries (`flds` with `ord`, `tmpls` with `ord`, `css`, `sortf`, `id`) | **the one call that gives the full shape**, including template ordinals |
| `modelFieldNames(modelName)` | field names in ordinal order | field-order comparison |
| `modelTemplates(modelName)` | object template name → `{Front, Back}` | template-body comparison, **without ordinals** |
| `modelStyling(modelName)` | `{css}` | CSS comparison if desired |
| `modelFieldsOnTemplates(modelName)` | object template name → `[questionFields, answerFields]` | confirms which fields each template actually references |

Sources: [legacy — Model actions](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#model-actions) (`modelNames`, `modelNamesAndIds`, `findModelsByName`, `modelFieldNames`, `modelTemplates`, `modelStyling`, `modelFieldsOnTemplates`). The shape of `flds`/`tmpls` in `findModelsByName` is the same legacy note-type dictionary shown in the `createModel` example result, which contains `ord` for both ([legacy — `createModel` example result](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#createmodel)).

`modelTemplates` is keyed by template **name** and does not expose `ord`; `findModelsByName` does. For an exact "same six fields, same two templates, same bodies, same ordinals" check, read `findModelsByName` once and compare `flds[*].name`, `tmpls[*].ord`, `tmpls[*].name`, `tmpls[*].qfmt`, `tmpls[*].afmt`. That is the desktop equivalent of the Android driver's `fieldNames == LektoNoteType.FIELD_NAMES && cardCount == 2 && templates(...).matches(...)` check in [`AnkiDroidBridge.kt`](https://github.com/Domingax/lekto/blob/main/integrations/anki/src/androidMain/kotlin/app/lekto/integrations/anki/AnkiDroidBridge.kt).

`modelFieldNames`, `modelTemplates` and `modelStyling` report `model was not found: NAME` for a missing model, so existence must be established first (`modelNames`) or the error handled ([legacy — Compatibility and completion](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#compatibility-and-completion)).

### 3.3 What happens when the name exists but the shape differs

`createModel` does **not** compare shapes. The current implementation checks `models.by_name(modelName)` and raises a conflict: `Model name already exists` ([`plugin/legacy.py` `model_action`](https://github.com/FooSoft/anki-connect/blob/master/plugin/legacy.py)). It does not inspect fields or templates; an existing `Lekto` with different fields/templates produces the same error as an identical one. The prose docs mention the field/template repeat errors but not this model-name conflict ([legacy — `createModel`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#createmodel)).

Note-type names, like deck names, are stored with the `unicase` collation and a unique index on the current schema (`notetypes.name text NOT NULL COLLATE unicase`), so the conflict is case-insensitive there: `lekto` and `Lekto` are the same note type for lookup and uniqueness ([`rslib/src/storage/upgrades/schema15_upgrade.sql`](https://github.com/ankitects/anki/blob/main/rslib/src/storage/upgrades/schema15_upgrade.sql); the pre-schema-15 caveat is in §9). Matching the exact `Lekto` spelling remains the simplest driver rule.

So the driver must do what the Android driver does: if `Lekto` exists, compare its shape itself and either reuse it or fail with `INCOMPATIBLE_NOTE_TYPE`; never call `createModel` to "repair" it. `createModel` is for the absent case only. The error string is a source-level fact, not a documented one, so match on `error != null` rather than on the exact prose.

### 3.4 Two templates, one deliberate unreferenced `Key` field

This is supported, and the sources say why:

- A non-cloze model with **two** `cardTemplates` is an ordinary normal note type; `isCloze: false` is the default and the template array length is not limited to one ([legacy — `createModel`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#createmodel)).
- Anki generates cards **per template**, and "Anki will not create cards with empty front sides. Thus if 'My Field' was empty, and one card's front template included only that field, the card would not be created." Card generation "only looks at the front side" ([Anki manual — Card Generation & Deletion](https://docs.ankiweb.net/templates/generation.html#card-generation--deletion)). A field that no template references therefore generates no card and simply stores data.
- Nothing in the documented `createModel` contract requires every field to appear in a template. The implementation's field/template cross-check is one-directional — a template must not name a field the note type lacks (`first_unknown_field_name` in [`rslib/src/notetype/mod.rs`](https://github.com/ankitects/anki/blob/main/rslib/src/notetype/mod.rs)); I found no check that rejects an **unused** field. This is a source-inspection conclusion, not an empirically tested one; treat it as high-confidence but verify with a real `createModel` call.
- `Key` is field ordinal 5, so it is not the sort field (the legacy sample result has `sortf: 0`, i.e. `Word`) and not the first field. That matters for §6: Anki's native duplicate check uses the first field, so `Key` cannot be the native duplicate identity.

`modelFieldsOnTemplates("Lekto")` should show `Key` in neither template's question/answer field list if the driver wants to assert this shape at reuse time ([legacy — `modelFieldsOnTemplates`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#modelfieldsontemplates)).

Two related generation facts the driver inherits:

- A note whose `ContextBlank` is empty makes the `Contexte` template's front empty, so Anki creates **no ord-1 card**. This is exactly the existing `AnkiNote.hasContextCard` rule ([`AnkiNote.kt`](https://github.com/Domingax/lekto/blob/main/integrations/anki/src/commonMain/kotlin/app/lekto/integrations/anki/AnkiNote.kt), [Anki manual — Card Generation & Deletion](https://docs.ankiweb.net/templates/generation.html#card-generation--deletion)).
- If **every** template renders empty, v1 `notes.create` rejects the note by default (`rejectEmptyQuestions: true`), while legacy `addNote` preserves the historical fallback card ([API v1 — `notes.create`](https://github.com/FooSoft/anki-connect/blob/master/API_V1.md#notescreate), [legacy — Note input](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#note-input-and-inline-media)). Lekto always has a non-empty `Word`, so this is not the normal path.

---

## 4. Deck creation

`createDeck(deck)` creates a deck and returns its **numeric deck ID**; it "will not overwrite a deck that exists with the same name" ([legacy — `createDeck`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#createdeck)). The v1 equivalent is explicit: `decks.create` returns "the existing deck for an exact existing name" ([API v1 — `decks.create`](https://github.com/FooSoft/anki-connect/blob/master/API_V1.md#deckscreate)). The legacy implementation is a thin call to that service ([`plugin/legacy.py` `deck_action`](https://github.com/FooSoft/anki-connect/blob/master/plugin/legacy.py)), and the underlying Anki operation is `get_or_create_normal_deck`: look up the normalized machine name, return the existing deck, otherwise add it ([`rslib/src/decks/mod.rs`](https://github.com/ankitects/anki/blob/main/rslib/src/decks/mod.rs)). So `createDeck` is idempotent for an existing normalized name — and "existing" is **case-insensitive**, because the `decks.name` column uses the `unicase` collation (§9).

`::` is the hierarchy separator: "a deck called 'Chinese::Hanzi' refers to a 'Hanzi' deck, which is part of a 'Chinese' deck" ([Anki manual — Decks](https://docs.ankiweb.net/getting-started.html#decks)). The example request uses `Japanese::Tokyo` ([legacy — `createDeck`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#createdeck)). Missing parents are created automatically when the deck is added (`match_or_create_parents` → `create_missing_parents` in [`rslib/src/decks/addupdate.rs`](https://github.com/ankitects/anki/blob/main/rslib/src/decks/addupdate.rs)).

`deckNames()` returns the complete list of deck names, with `::` paths ([legacy — `deckNames`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#decknames)); `deckNamesAndIds()` gives name → ID, and `deckNameFromId(deckId)` gives the name for an ID ([legacy — Deck actions](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#deck-actions)).

One source-level wrinkle matters for "the deck already exists": Anki's `ensure_deck_name_unique` appends `+` to a colliding name (collisions are case-insensitive under the `unicase` collation), and `match_or_create_parents` rewrites a new child's **parent** components to match the existing parent's case ([`rslib/src/decks/name.rs`](https://github.com/ankitects/anki/blob/main/rslib/src/decks/name.rs), [`rslib/src/decks/addupdate.rs`](https://github.com/ankitects/anki/blob/main/rslib/src/decks/addupdate.rs)). `get_or_create_normal_deck` normally prevents the `+` case by returning the existing deck first, but if a parent `lekto` already exists, `createDeck("Lekto::Français")` stores `lekto::Français`. The returned deck ID is correct, and `addNote` still resolves either casing because of the same collation; it is the **stored spelling** that differs from the request. The docs do not mention this; §9 gives the details and the driver consequence.

---

## 5. Adding notes and controlling which cards exist

### 5.1 `addNote` parameters

The legacy input object is:

| Property | Required | Notes |
|---|---|---|
| `note.deckName` | yes | target deck |
| `note.modelName` | yes | target note type |
| `note.fields` | yes (object) | field name → HTML string; omitted fields start empty; unknown field names are ignored on creation |
| `note.tags` | no | array of strings (legacy also accepts a whitespace-separated string; empty strings are ignored) |
| `note.options` | no | duplicate policy, see below |
| `note.audio`, `note.video`, `note.picture` | no | media objects with `filename` plus `data`/`path`/`url`; not used by Lekto |

`options`:

| Property | Default | Meaning |
|---|---|---|
| `allowDuplicate` | `false` | when `true`, Anki's duplicate check is disabled |
| `duplicateScope` | collection | `"deck"` or anything else (collection) |
| `duplicateScopeOptions.deckName` | creation deck | which deck the deck-scoped check uses; a nonexistent named deck cannot contain duplicates and is not created |
| `duplicateScopeOptions.checkChildren` | `false` | include child decks |
| `duplicateScopeOptions.checkAllModels` | `false` | check across note types, not just the same model |

Sources: [legacy — Note input and inline media](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#note-input-and-inline-media), [legacy — `addNote`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#addnote). Fields are HTML strings; `fields` is an object keyed by field name, not a positional array ([legacy — `addNote` example](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#addnote)).

### 5.2 What `addNote` returns

`addNote` itself is stable: **success returns the numeric note ID; failure returns the standard error envelope** (`result:null` with an `error` string), including a duplicate or an empty first field. The older READMEs' phrase "and `null` on failure" describes the `result` field, not a null ID in a successful array; the 22.x, 24.x and 25.11 implementations all raise, and the API wrapper turns that into `{"result":null,"error":"..."}` ([current `addNote`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#addnote), [22.2.19.0 source](https://github.com/FooSoft/anki-connect/blob/22.2.19.0/plugin/__init__.py), [25.11.9.0 source](https://github.com/FooSoft/anki-connect/blob/25.11.9.0/plugin/__init__.py)). The current README's "Invalid content or missing references return an error" says the same thing. A robust driver treats `error != null` or `result == null` as failure.

`addNotes(notes)` is the version-dependent one:

| Line | Result |
|---|---|
| **Current (26.x)** | "one native atomic collection batch"; success returns numeric IDs in input order; **any** failed preflight rejects the whole batch with a top-level legacy error containing the stringified list of errors in input order (including within-batch duplicates); no notes are added |
| **24.11–25.11** | success returns IDs; on any error the implementation deletes the notes it already added (`self.deleteNotes(results)`) and raises the gathered error list, so the reply is `result:null` plus a top-level error. That is a best-effort rollback, not a native transaction |
| **24.6 and earlier** | array of IDs in input order, with **`null`** for each note that could not be created; successful notes remain |

Sources: [current `addNotes`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#addnotes), [24.11.5.1 `addNotes` README](https://github.com/FooSoft/anki-connect/blob/24.11.5.1/README.md#addnotes), [24.11.5.1 `addNotes` source](https://github.com/FooSoft/anki-connect/blob/24.11.5.1/plugin/__init__.py), [24.6.17.0 `addNotes`](https://github.com/FooSoft/anki-connect/blob/24.6.17.0/README.md#addnotes), [22.2.19.0 `addNotes` sample](https://github.com/FooSoft/anki-connect/blob/22.2.19.0/README.md#addnotes).

The current `addNotes` atomicity conflicts with the port's `sendAll` contract, which is explicitly "keep going past a per-word failure" and report every failed word ([`AnkiBridge.kt`](https://github.com/Domingax/lekto/blob/main/integrations/anki/src/commonMain/kotlin/app/lekto/integrations/anki/AnkiBridge.kt)). One bad note aborts the whole batch on a current AnkiConnect; the 24.11–25.11 rollback has the same practical effect.

### 5.3 There is no per-card creation switch

The complete documented `addNote` input has **no** field/template/card selector, and `addNotes` is just an array of the same objects ([legacy — `addNote`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#addnote), [legacy — `addNotes`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#addnotes)). Neither `createModel` nor `addNote` offers a "create only card ord 1" option. The only documented controls over which cards exist are:

1. **Template rendering.** A template whose front side is empty generates no card ([Anki manual — Card Generation & Deletion](https://docs.ankiweb.net/templates/generation.html#card-generation--deletion)). That is why an empty `ContextBlank` yields no context card. It cannot suppress the recognition card without changing the template to a conditional that Lekto's fixed template does not have.
2. **Suspend after creation.** Cards that exist can be suspended; suspension does not delete them.

So "recognition only" and "context only" are necessarily **add both, then suspend one**, matching the Android driver's `suspendUnwantedCard` design ([`AnkiDroidBridge.kt`](https://github.com/Domingax/lekto/blob/main/integrations/anki/src/androidMain/kotlin/app/lekto/integrations/anki/AnkiDroidBridge.kt)).

### 5.4 The follow-up path: `findCards` → `cardsInfo` → `suspend`

The documented sequence is:

1. **`findCards(query)`** — returns numeric card IDs for an Anki search; `nid:<noteId>` selects the cards of one note ([legacy — `findCards`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#findcards), [Anki manual — Object IDs](https://docs.ankiweb.net/searching.html#object-ids)).
2. **`cardsInfo(cards)`** — returns, per card, a record including `ord` (the template ordinal), `note`, `deckName`, `queue`, `type`, and the rendered question/answer ([legacy — `cardsInfo`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#cardsinfo)). Read `ord` to know which card is which.
3. **`suspend(cards, suspend=True)`** — takes **card IDs**, not note IDs; returns `true` if at least one distinct card changed, `false` otherwise ([legacy — `suspend`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#suspend)). **`unsuspend(cards)`** also takes card IDs, returns `null`, and missing cards raise the historical card-not-found error ([legacy — `unsuspend`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#unsuspend)).
4. **`suspended(card)`** / **`areSuspended(cards)`** exist if the driver wants to confirm state; they take card IDs too ([legacy — `suspended`, `areSuspended`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#suspended)).

The docs do **not** document a way to pass note IDs to `suspend`; the parameter is `cards`. A note ID used as a card ID may silently target nothing or the wrong card, so always resolve through `findCards`/`cardsInfo` first.

The v1 equivalent is richer in one respect: `notes.create` returns `{noteId, cardIds}` (the cards that were actually generated), and `cards.get`/`cards.getMany` report `templateIndex` (the v1 name for `ord`); `cards.setSuspended(ids, suspended)` takes card IDs and is idempotent ([API v1 — `notes.create`](https://github.com/FooSoft/anki-connect/blob/master/API_V1.md#notescreate), [API v1 — `Card`](https://github.com/FooSoft/anki-connect/blob/master/API_V1.md#card), [API v1 — `cards.setSuspended`](https://github.com/FooSoft/anki-connect/blob/master/API_V1.md#cardssetsuspended)). It still does not create a subset of cards at note-creation time.

### 5.5 `canAddNotes`

`canAddNotes(notes)` accepts the same note objects as `addNote` and returns an array of booleans: whether each candidate could be created ([legacy — `canAddNotes`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#canaddnotes)). It runs the same validation and duplicate policy as `addNote`; with `allowDuplicate: true` it will report `true` for a note that would otherwise be a first-field duplicate. It does **not** know about Lekto's `Key` identity, so it cannot answer "is this key already in this deck?" — that is `findNotes` (§6). `canAddNotesWithErrorDetail` returns `{canAdd, error}` objects, with `"cannot create note because it is a duplicate"` for an existing duplicate ([legacy — `canAddNotesWithErrorDetail`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#canaddnoteswitherrordetail)).

---

## 6. Duplicate identity

### 6.1 What `duplicateScope: "deck"` actually compares

It compares the note's **first field**, not a configurable field. Two sources state the rule, and a third shows there is no field option:

- Anki's manual: "Anki checks the first field for uniqueness ... The uniqueness check is limited to the current note type" and "Anki does not check for duplicates in other fields automatically for efficiency reasons" ([Anki manual — Duplicate Check](https://docs.ankiweb.net/editing.html#duplicate-check)).
- AnkiConnect's current validation code derives the duplicate source from `note.fields[0]` and compares normalized first fields, regardless of scope; `duplicateScope` only selects **which decks** and **which note types** are searched ([`plugin/services.py` `validation`](https://github.com/FooSoft/anki-connect/blob/master/plugin/services.py)).
- The documented `duplicateScopeOptions` keys are only `deckName`, `checkChildren`, `checkAllModels` — there is no field-name option ([legacy — Note input](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#note-input-and-inline-media), [22.2.19.0 `addNote`](https://github.com/FooSoft/anki-connect/blob/22.2.19.0/README.md#addnote)).

For a Lekto note, the first field is `Word`. So `duplicateScope: "deck"` says "no note in this deck (and optionally its children) has the same `Word`", not "same `Key`". It cannot be pointed at `Key` with `duplicateScopeOptions`. Also note the default `checkChildren: false`: `duplicateScope: "deck"` does **not** include subdecks by default, unlike the browser `deck:` operator.

`allowDuplicate: true` disables the native duplicate check entirely (`if not policy.get('allow', False)` in [`plugin/services.py`](https://github.com/FooSoft/anki-connect/blob/master/plugin/services.py)). That is the only documented way to prevent Anki's first-field rule from rejecting a legitimate Lekto send (same `Word`, different `Key`, or the same word saved twice with different senses).

### 6.2 The `Key` query with `findNotes`

`findNotes(query)` returns note IDs for an Anki search query; the docs link the manual's search syntax ([legacy — `findNotes`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#findnotes)). The manual documents field-qualified searches:

- `front:dog` finds notes with a Front field of **exactly** `dog`; `front:*dog*` is the substring form ([Anki manual — Limiting to a field](https://docs.ankiweb.net/searching.html#limiting-to-a-field)).
- A field name containing spaces is quoted: `"animal front:a dog"` ([same](https://docs.ankiweb.net/searching.html#limiting-to-a-field)).
- `nid:123` is a note ID search ([Anki manual — Object IDs](https://docs.ankiweb.net/searching.html#object-ids)).
- `deck:"french words"` quotes a deck name with spaces; `deck:french` matches "French" and its subdecks, so deck matching is case-insensitive and inclusive of children ([Anki manual — Tags, decks, cards and notes](https://docs.ankiweb.net/searching.html#tags-decks-cards-and-notes)).

So `deck:"Lekto::Français" Key:"fr:mot"` is a valid shape. On current Anki, `Key:` is an **exact** field match (then the driver still reads the value back and compares exactly, which also protects against older substring behaviour and case-insensitive Latin matching). `deck:` includes descendants, which is safe for Lekto because no Lekto deck name is a prefix of another (`Lekto::Français` vs `Lekto::Español`), exactly as the Android comment says.

**Are `:` and `::` safe inside the quoted value?** Yes, per Anki's search parser, not just the prose: `partially_quoted_term` parses the key up to the first colon and then hands the rest to `quoted_term_str`, which takes everything between the quotes literally except for backslash escapes ([`rslib/src/search/parser.rs` `partially_quoted_term` / `quoted_term_str`](https://github.com/ankitects/anki/blob/main/rslib/src/search/parser.rs)). A colon inside the quotes is therefore part of the value, so `Key:"fr:mot"` and `deck:"Lekto::Français"` parse as intended. The manual's `w:3:30` example is consistent with this ([Anki manual — Matching special characters](https://docs.ankiweb.net/searching.html#matching-special-characters)).

**Escaping.** Inside a quoted term, the parser treats `\` as the escape character, so `\` must be doubled and `"` escaped; the repo's `escapeSearchTerm` does exactly those two ([`AnkiDuplicateQuery.kt`](https://github.com/Domingax/lekto/blob/main/integrations/anki/src/commonMain/kotlin/app/lekto/integrations/anki/AnkiDuplicateQuery.kt)). The manual also treats `*` and `_` as wildcards and prescribes a backslash to match them literally; the repo does **not** escape those ([Anki manual — Matching special characters](https://docs.ankiweb.net/searching.html#matching-special-characters)). A `Key` containing `*` or `_` could therefore over-match; the exact read-back comparison still prevents a false "already there", but it can return extra candidates. `&`, `<`, `>` are HTML in search, and Lekto stores fields HTML-escaped ([Anki manual — Matching special characters](https://docs.ankiweb.net/searching.html#matching-special-characters), [`AnkiNoteMapping.kt`](https://github.com/Domingax/lekto/blob/main/integrations/anki/src/commonMain/kotlin/app/lekto/integrations/anki/AnkiNoteMapping.kt)).

### 6.3 The Android rule, quoted

`AnkiDuplicateQuery.kt` is the rule the desktop path should match:

```kotlin
/**
 * The libanki browser-search query the duplicate rule runs before an add
 * (issue #344): the target deck and the note's exact `Key`.
 *
 * `deck:` includes the deck's descendants, which is safe here because no Lekto
 * deck is a prefix of another (`Lekto::Français` vs `Lekto::Español`). Field
 * search is a case-insensitive substring match, so the driver still reads the
 * `Key` field back and compares it exactly before reporting
 * [AnkiSendResult.AlreadyThere].
 *
 * The quoted terms escape `\` and `"`, the two characters the browser syntax
 * treats specially inside a quoted term.
 */
fun duplicateQuery(target: AnkiTarget, key: String): String =
    "deck:\"${escapeSearchTerm(target.deckName)}\" Key:\"${escapeSearchTerm(key)}\""

private fun escapeSearchTerm(value: String): String = value.replace("\\", "\\\\").replace("\"", "\\\"")
```

Sources: [`AnkiDuplicateQuery.kt`](https://github.com/Domingax/lekto/blob/main/integrations/anki/src/commonMain/kotlin/app/lekto/integrations/anki/AnkiDuplicateQuery.kt). Two corrections for the desktop copy:

- The comment's "case-insensitive substring match" is **not** what the current manual says; it says field search is exact by default ([Anki manual — Limiting to a field](https://docs.ankiweb.net/searching.html#limiting-to-a-field)). Older Anki versions may have differed; the driver should not depend on either, and should read the `Key` field back and compare exactly, as the comment already requires.
- The comment says only `\` and `"` are special inside a quoted term; the manual also names `*` and `_` ([Anki manual — Matching special characters](https://docs.ankiweb.net/searching.html#matching-special-characters)). This is an edge case for exotic keys, not for normal `fr:mot` values.

The read-back is `notesInfo(noteIds)` and its `fields["Key"]["value"]`, compared to the note's escaped key ([legacy — `notesInfo`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#notesinfo)). Because `findNotes` can return more than one candidate (wildcards, case-insensitive Latin), the driver should iterate candidates and compare exactly before deciding `AlreadyThere`.

---

## 7. Errors and bulk

### 7.1 The envelope and HTTP status

For legacy version 6, success is `{"result": <value>, "error": null}` and failure is `{"result": null, "error": "<message>"}` ([legacy — Authentication and response versions](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#authentication-and-response-versions)). Action errors are **HTTP 200**: the transport only uses non-200 for transport-level rejections.

| Status | When (legacy) | Body |
|---|---|---|
| 200 | normal success and normal action errors (including bad API key) | JSON envelope |
| 400 | malformed HTTP (bad request line, duplicate framing headers, chunked body) | empty |
| 403 | request carries a disallowed `Origin` | empty |
| 413 | body exceeds the limit (128 MiB legacy) | legacy error envelope with CORS headers |
| 500 | internal transport/serialization failure while writing the reply | empty |

Source: [`web.py` `WebClient.advance` / `handlerWrapper`](https://github.com/FooSoft/anki-connect/blob/master/plugin/web.py), [legacy — Quick start / Compatibility](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#compatibility-and-completion). For v1 the docs summarise the same rule: "JSON-RPC results and errors use HTTP 200, including parse errors. Transport rejections have empty bodies: 401 for an invalid key, 403 for a rejected origin, 405 for a non-POST request, and 413 for an oversized body" ([API v1 — Requests](https://github.com/FooSoft/anki-connect/blob/master/API_V1.md#requests-authentication-and-errors)).

So: parse the JSON envelope on 200; treat a non-200 as a bridge/transport failure, not as a note validation failure.

### 7.2 Per-note failures inside `addNotes`

There are no per-note error **objects** in the legacy protocol. The shape is version-dependent (§5.2):

- Current: one top-level error string containing a stringified list of per-index errors; `result:null`; nothing added.
- 24.11–25.11: one top-level error string; the implementation deletes the notes it already added before raising, so nothing remains; `result:null`. This is a rollback by deletion, not a native transaction ([24.11.5.1 source](https://github.com/FooSoft/anki-connect/blob/24.11.5.1/plugin/__init__.py)).
- 24.6 and earlier: `result` is an array with `null` at each failed index; successful notes are added.

v1 `notes.createMany` is the only place with structured per-item results: with `atomic:false` it returns `items`, each either `{index, result: {noteId, cardIds}}` or `{index, error}`; with `atomic:true` any failure is a top-level error and no collection changes ([API v1 — `notes.createMany`](https://github.com/FooSoft/anki-connect/blob/master/API_V1.md#notescreatemany), [API v1 — `NoteCreationItem`](https://github.com/FooSoft/anki-connect/blob/master/API_V1.md#notecreationitem)).

For `AnkiBridge.sendAll`'s per-word failure list, this is the relevant fact: on current legacy, `addNotes` is all-or-nothing; per-note `addNote` is the only way to get one result per word without v1.

### 7.3 `multi`

`multi(actions)` runs complete legacy request objects in order, waits for each final outcome, continues after an item error, and returns an array of each item's own reply envelope, preserving each item's version ([legacy — `multi`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#multi), [legacy — Compatibility and completion](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#compatibility-and-completion)). It has no database or media transaction; nesting is limited to 16 levels; there is no action-count limit; the outer request does not supply missing credentials or versions to children ([same](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#compatibility-and-completion)).

What the docs do **not** define is any way for one item to reference a previous item's result. Each item is a complete request body; there is no variable interpolation or result binding. So `multi` cannot express "add this note, then suspend its ord-1 card" in one round trip: the card IDs are only known after the add, and the suspend item would need them up front. It can batch independent calls (for example, N `addNote`s, then N `findCards` using IDs returned from the first multi), but it does not remove the add → find → suspend sequencing, and it does not make a batch transactional.

A second, source-level caution: the server is a single non-blocking listener with `webBacklog: 5` and serialized native work ([`plugin/util.py`](https://github.com/FooSoft/anki-connect/blob/master/plugin/util.py), [ARCHITECTURE.md](https://github.com/FooSoft/anki-connect/blob/master/ARCHITECTURE.md)). Opening many parallel connections is not the way to speed up a batch; sequential requests (or one `multi`) match the server's design. This is an engineering inference from the server architecture, not a documented performance guarantee.

### 7.4 `canAddNotes` and preflight

Covered in §5.5: same validation and duplicate policy as `addNote`, first-field identity, no `Key` awareness, booleans (or `{canAdd, error}` with the `WithErrorDetail` variant) ([legacy — `canAddNotes`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#canaddnotes), [legacy — `canAddNotesWithErrorDetail`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#canaddnoteswitherrordetail)).

---

## 8. ADR-0054's rejected alternatives, checked against the sources

ADR-0054 rejects a client-generated `.apkg` because "an `.apkg` generator would carry Anki's SQLite schema", and rejects direct writes to the collection because Anki owns it ([ADR-0054](https://github.com/Domingax/lekto/blob/main/docs/adr/0054-anki-is-an-optional-outbound-review-sink.md)). Both concerns are supported.

### 8.1 `.apkg` from a client

The manual describes what a package **is**, not how it is encoded: "A 'packaged deck' consists of cards, notes, note types, and any sounds or images bundled up into a file ending with .apkg or .colpkg" ([Anki manual — Packaged Decks](https://docs.ankiweb.net/exporting.html#packaged-decks)). It documents user-level import/export behaviour, scheduling inclusion, media inclusion and legacy compatibility, but no container layout, file names, manifest or database schema ([Anki manual — Exporting](https://docs.ankiweb.net/exporting.html)). Anki's implementation is a ZIP containing a collection file built with `CollectionBuilder` and a media stream, with the schema version carried in the package metadata ([`rslib/src/import_export/package/apkg/export.rs`](https://github.com/ankitects/anki/blob/main/rslib/src/import_export/package/apkg/export.rs), [`package/mod.rs`](https://github.com/ankitects/anki/blob/main/rslib/src/import_export/package/mod.rs)). So a client generator would have to reproduce an undocumented, versioned package contract. The ADR's reason stands.

One nuance: AnkiConnect itself can export a deck with `exportPackage(deck, path, includeSched=False)`, but that runs **inside the running Anki**, writes to the machine running Anki, and exports a whole deck (not a one-note append) ([legacy — `exportPackage`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#exportpackage)). It is not the same as a client-side `.apkg` writer, but it is a possible fallback if Anki is running anyway.

### 8.2 Direct writes to `collection.anki2`

`collection.anki2` is SQLite, and the schema is internal and versioned: `schema11.sql` defines the tables, and Anki upgrades/downgrades between schema versions 11 and 18 with dedicated SQL scripts and Rust migration code ([`rslib/src/storage/schema11.sql`](https://github.com/ankitects/anki/blob/main/rslib/src/storage/schema11.sql), [`rslib/src/storage/upgrades/mod.rs`](https://github.com/ankitects/anki/blob/main/rslib/src/storage/upgrades/mod.rs)). The manual is explicit about the hazard:

- "You should never copy or move your collection while Anki is open. Doing so could cause your collection to become corrupt. Please do not move or modify the other files in the folder either." ([Anki manual — Managing Files and Your Collection](https://docs.ankiweb.net/files.html#managing-files-and-your-collection))
- "it's still possible for your collection to become corrupt if the files are modified while Anki is open" ([Anki manual — Corrupt Collections](https://docs.ankiweb.net/files.html#corrupt-collections))

So a client that writes `collection.anki2` directly while Anki is running is doing the thing Anki's own manual warns against; it would also race Anki's in-memory state. The ADR's rejection stands.

---

## 9. Deck per language, Unicode and normalisation

**The workflow is supported; AnkiConnect has no language concept.** "Deck per language" is just multiple deck names, one per reading language, created with `createDeck` and used as `note.deckName`. The API accepts arbitrary UTF-8 strings in JSON ([legacy — Quick start](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#quick-start)), and deck names are Unicode: the manual's own examples include non-ASCII deck names ([Anki manual — Decks](https://docs.ankiweb.net/getting-started.html#decks)). There is no per-deck language metadata to set; the deck name is the whole identity.

**Casing and whitespace are normalised by Anki, not by AnkiConnect.** The manual is silent on the rules; the implementation is in `NativeDeckName` ([`rslib/src/decks/name.rs`](https://github.com/ankitects/anki/blob/main/rslib/src/decks/name.rs)). The rules below are from the current schema-15+ tables (`decks`, `notetypes`, `fields`, `templates`); Anki 2.1.15-era collections stored decks and note types as JSON blobs in `col`, and I did not verify the older behaviour (see [§ Open questions](#open-questions)):

- The name is split on `::` into components and each component is **NFC-normalised** (`normalize_to_nfc`), so `é` as `e` + combining accent becomes the precomposed `é` ([`name.rs` `from_human_name` / `normalized_deck_name_component`](https://github.com/ankitects/anki/blob/main/rslib/src/decks/name.rs)).
- ASCII control characters are removed.
- Leading and trailing **whitespace and colons** are trimmed from each component; internal whitespace is preserved.
- An empty component becomes the literal `blank`.
- **Case is preserved in storage but ignored for identity.** The `decks.name` column is declared `text NOT NULL COLLATE unicase` with a unique index, and `unicase` is registered as a `UniCase` comparison; SQLite's `=` and the unique index therefore compare case-insensitively ([`rslib/src/storage/upgrades/schema15_upgrade.sql`](https://github.com/ankitects/anki/blob/main/rslib/src/storage/upgrades/schema15_upgrade.sql), [`rslib/src/storage/sqlite.rs` `unicase_compare`](https://github.com/ankitects/anki/blob/main/rslib/src/storage/sqlite.rs), [`rslib/src/storage/deck/mod.rs` `get_deck_id`](https://github.com/ankitects/anki/blob/main/rslib/src/storage/deck/mod.rs)). `Lekto::Français` and `lekto::Français` are the **same** deck; the first stored spelling wins and `createDeck` returns it.
- **Parent adoption** still applies when a child is newly created under an existing parent: Anki "rewrite[s] name to match their case" ([`rslib/src/decks/addupdate.rs` `match_or_create_parents`](https://github.com/ankitects/anki/blob/main/rslib/src/decks/addupdate.rs)). Creating `Lekto::Français` under an existing `lekto` therefore stores `lekto::Français`.
- `ensure_deck_name_unique` appends `+` to a colliding name; because the column is `unicase`, a case-variant collides too ([`rslib/src/decks/name.rs` `ensure_deck_name_unique`](https://github.com/ankitects/anki/blob/main/rslib/src/decks/name.rs)). `get_or_create_normal_deck` normally returns the existing deck before that path is reached ([`rslib/src/decks/mod.rs`](https://github.com/ankitects/anki/blob/main/rslib/src/decks/mod.rs)).

Search is case-insensitive as well: `deck:french` matches a deck called "French", and `deck:"french words"` matches a name with a space ([Anki manual — Tags, decks, cards and notes](https://docs.ankiweb.net/searching.html#tags-decks-cards-and-notes)). `addNote`'s `deckName` resolution uses the same `unicase` column, so a casing mismatch still finds the deck; it is the **stored spelling**, not the requested one, that `deckNames` reports.

Practical consequence: after `createDeck`, take the **returned deck ID** and, if the driver wants the canonical spelling for display or for a later `deck:` query, resolve it with `deckNameFromId(deckId)` (or match the ID in `deckNamesAndIds`) ([legacy — Deck actions](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#deck-actions)). `addNote` itself will resolve either spelling, because of the `unicase` collation.

---

## Open questions

These are the places where the primary sources are silent, ambiguous, or where I could not test against a live Anki. They are not guesses.

1. **A generic modal dialog's effect on API requests.** The docs document 30-second waits for editors/lifecycle and a user choice for full sync, but say nothing about Preferences, Add Card, or warning dialogs. The transport keeps accepting; whether a specific action is delayed is not documented ([`web.py`](https://github.com/FooSoft/anki-connect/blob/master/plugin/web.py), [legacy — Compatibility and completion](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#compatibility-and-completion)).
2. **The exact Anki version where field search became exact.** The current manual says exact by default; the only nearby version note is about special characters and 2.1.36 ([Anki manual — Limiting to a field](https://docs.ankiweb.net/searching.html#limiting-to-a-field), [Matching special characters](https://docs.ankiweb.net/searching.html#matching-special-characters)). The repo's "substring" comment may describe an older Anki. Read back and compare exactly regardless.
3. **`*` and `_` inside a quoted field value.** The manual prescribes backslashes for literal `*`/`_`; it does not say whether quoting alone disables wildcards ([Anki manual — Matching special characters](https://docs.ankiweb.net/searching.html#matching-special-characters)). Edge case for keys containing those characters.
4. **Whether `createModel` accepts an unused field in practice.** The documented contract has no all-fields-used rule, and the source check is one-directional, but I did not run it against Anki ([legacy — `createModel`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#createmodel), [`notetype/mod.rs`](https://github.com/ankitects/anki/blob/main/rslib/src/notetype/mod.rs)).
5. **The exact AnkiConnect release where `addNotes` changed.** The tags bracket it: 24.6 returns an array with `null` entries and keeps the successes; 24.11 deletes the successes and raises a gathered error list; 26.x is a native atomic batch. The precise commit is not documented ([tags](https://github.com/FooSoft/anki-connect/tags)). `addNote` raised on failure in every tagged implementation checked (22.2.19 through 25.11); only its README wording changed.
6. **`createDeck` in a race.** `ensure_deck_name_unique` can append `+`; `get_or_create` normally prevents it, and the server serialises work, but the docs do not promise the returned ID's name equals the requested name in every interleaving ([`name.rs`](https://github.com/ankitects/anki/blob/main/rslib/src/decks/name.rs)).
7. **`version` with no collection open.** `version` is documented as never waiting and the implementation runs it directly, but I did not verify on a live Anki that it answers before a profile/collection is loaded ([legacy — `version`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#version), [`plugin/__init__.py` `LEGACY_DIRECT`](https://github.com/FooSoft/anki-connect/blob/master/plugin/__init__.py)).
8. **An `.apkg` format specification.** I found none in Anki's manual or AnkiConnect's docs; the only definition is the implementation. "Not documented" is a finding about the manual, not proof that no external specification exists.
9. **AnkiWeb listing metadata.** The listing is a JavaScript app; I could not read its rendered fields (version, supported Anki range, download count). The add-on code, install steps and minimum Anki are taken from the project's README instead ([README](https://github.com/FooSoft/anki-connect/blob/master/README.md#install-and-run), [AnkiWeb URL](https://ankiweb.net/shared/info/2055492159)).
10. **Name collation on pre-schema-15 collections.** The `unicase` collation and the `decks`/`notetypes`/`fields`/`templates` tables are current-schema facts; the schema-11 layout stored decks and note types as JSON in `col` ([`schema11.sql`](https://github.com/ankitects/anki/blob/main/rslib/src/storage/schema11.sql)). I did not verify whether Anki 2.1.15-era lookups compared names case-insensitively. AnkiConnect supports 2.1.15+, so a driver claiming that whole range should test an old collection.

---

## Primary sources read

- AnkiConnect README, legacy guide, v1 guide, architecture, config and plugin source at `master`, commit `97979f0a0629fedca75748874742c481af98958a` — <https://github.com/FooSoft/anki-connect>.
- AnkiConnect tagged READMEs used to bracket behaviour changes: `22.2.19.0`, `24.6.17.0`, `24.11.5.1`, `25.11.9.0`; the `26.10.11.0` tag was inspected only to date the arrival of `API_V1.md` — <https://github.com/FooSoft/anki-connect/tags>.
- AnkiConnect AnkiWeb listing (add-on code `2055492159`) — <https://ankiweb.net/shared/info/2055492159>.
- Anki manual: Searching, Card Generation, Adding/Editing, Exporting, Managing Files, Getting Started — <https://docs.ankiweb.net/>, source at commit `5e42c2c4bfc6ef3af87a995920137c8d4ca6771e`.
- Anki source at commit `2f4046bf069d729c3ca9607769e57045b29647f1`: `rslib/src/decks/name.rs`, `rslib/src/decks/addupdate.rs`, `rslib/src/decks/mod.rs`, `rslib/src/storage/deck/mod.rs`, `rslib/src/storage/sqlite.rs`, `rslib/src/storage/upgrades/schema15_upgrade.sql`, `rslib/src/notetype/mod.rs`, `rslib/src/search/parser.rs`, `rslib/src/storage/schema11.sql`, `rslib/src/storage/upgrades/mod.rs`, `rslib/src/import_export/package/apkg/export.rs`, `rslib/src/import_export/package/colpkg/export.rs` — <https://github.com/ankitects/anki>.
- Repository files quoted for the Android rule and port: `integrations/anki/src/commonMain/.../AnkiDuplicateQuery.kt`, `AnkiBridge.kt`, `AnkiNote.kt`, `AnkiNoteMapping.kt`, `integrations/anki/src/androidMain/.../AnkiDroidBridge.kt`.

---

## What this means for the driver

Only conclusions the sources above support:

- **Use legacy v6 as the baseline.** It is the only protocol present across the whole 2.1.15+ AnkiConnect history; v1 is a 26.10+ addition ([README](https://github.com/FooSoft/anki-connect/blob/master/README.md), [25.11.9.0](https://github.com/FooSoft/anki-connect/blob/25.11.9.0/README.md)). Send `"version": 6` explicitly; omitting it selects the bare-result v4 envelope ([legacy — Authentication](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#authentication-and-response-versions)).
- **Availability is a connection plus two calls.** `version` proves the add-on; `deckNames` proves a collection. "Anki running, add-on missing" and "Anki not running" are the same closed port and cannot be separated over HTTP ([README — Troubleshooting](https://github.com/FooSoft/anki-connect/blob/master/README.md#troubleshooting)). Add a client-side connect/read timeout: the server has no execution timeout ([API v1 — Notes and media](https://github.com/FooSoft/anki-connect/blob/master/API_V1.md#notes-and-media)).
- **`apiKey` is the only setting a local JVM client must be able to carry**, if the user configured one; `webCorsOriginList` is irrelevant without an `Origin` header ([README — Configuration](https://github.com/FooSoft/anki-connect/blob/master/README.md#configuration), [`web.py` `allowOrigin`](https://github.com/FooSoft/anki-connect/blob/master/plugin/web.py)). Connect to `127.0.0.1`, not `localhost`, because the listener is IPv4-only ([`web.py` `listen`](https://github.com/FooSoft/anki-connect/blob/master/plugin/web.py)).
- **Create the model once, compare the full shape on reuse.** `createModel` with six fields and two templates, `isCloze: false`; on an existing name, compare `findModelsByName`'s `flds`/`tmpls` (including `ord`) and report `INCOMPATIBLE_NOTE_TYPE` rather than calling `createModel` again. `createModel` says only `Model name already exists`; it never checks whether the shape matches ([`plugin/legacy.py`](https://github.com/FooSoft/anki-connect/blob/master/plugin/legacy.py), [legacy — `createModel`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#createmodel)).
- **`Key` being unused by both templates is allowed.** No documented rule requires every field in a template; card generation only looks at each template's front ([legacy — `createModel`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#createmodel), [Anki manual — Card Generation & Deletion](https://docs.ankiweb.net/templates/generation.html#card-generation--deletion)). `modelFieldsOnTemplates` is the shape check for this.
- **A deck per language works; `addNote` resolves the name case-insensitively.** `createDeck("Lekto::Français")` is idempotent and returns the deck ID. Deck identity uses the `unicase` collation, so a stored `lekto::Français` and a requested `Lekto::Français` are the same deck, and a newly created child under an existing `lekto` parent is stored as `lekto::Français`. `addNote.deckName` still resolves either spelling; use `deckNameFromId(deckId)` only when the driver needs the canonical stored spelling ([legacy — `createDeck`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#createdeck), [`rslib/src/storage/upgrades/schema15_upgrade.sql`](https://github.com/ankitects/anki/blob/main/rslib/src/storage/upgrades/schema15_upgrade.sql)).
- **Native duplicate detection cannot express Lekto's identity.** `duplicateScope: "deck"` compares the first field (`Word`), and `duplicateScopeOptions` has no field-name option ([`plugin/services.py`](https://github.com/FooSoft/anki-connect/blob/master/plugin/services.py), [Anki manual — Duplicate Check](https://docs.ankiweb.net/editing.html#duplicate-check)). To match the Android `Key` rule, set `allowDuplicate: true`, run `findNotes` with the quoted `deck:`/`Key:` query, read `Key` back exactly, and only then add. Otherwise the desktop and Android drivers will disagree about what "already there" means.
- **Which cards exist is not selectable at add time.** Add the note, then `findCards("nid:<id>")`, `cardsInfo` to read `ord`, and `suspend` the unwanted card IDs. Do not suspend ord 1 when `ContextBlank` is empty, because no such card was generated ([legacy — `suspend`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#suspend), [Anki manual — Card Generation & Deletion](https://docs.ankiweb.net/templates/generation.html#card-generation--deletion)).
- **Do not use `addNotes` for `sendAll` on current AnkiConnect.** It is atomic on 26.x and returns a single top-level error; per-note `addNote` is what produces one result per word. On 24.6 and earlier, `addNotes` returned an array with `null` entries, so the behaviour is also version-dependent ([current `addNotes`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#addnotes), [24.6.17.0 `addNotes`](https://github.com/FooSoft/anki-connect/blob/24.6.17.0/README.md#addnotes)).
- **`multi` does not solve add → suspend.** It has no result passing and no transaction; it only removes HTTP round trips for independent calls ([legacy — `multi`](https://github.com/FooSoft/anki-connect/blob/master/API_LEGACY.md#multi)). The server is a single listener with `webBacklog: 5` and serialized native work, so parallel connections are not a shortcut ([`plugin/util.py`](https://github.com/FooSoft/anki-connect/blob/master/plugin/util.py), [ARCHITECTURE.md](https://github.com/FooSoft/anki-connect/blob/master/ARCHITECTURE.md)).
- **A client-generated `.apkg` and direct `collection.anki2` writes are both outside the supported surface.** The package format is undocumented outside Anki's source, and Anki's manual warns against modifying the collection while Anki is open; the schema is internal and versioned 11–18 ([Anki manual — Files](https://docs.ankiweb.net/files.html#managing-files-and-your-collection), [`storage/upgrades/mod.rs`](https://github.com/ankitects/anki/blob/main/rslib/src/storage/upgrades/mod.rs), [`package/apkg/export.rs`](https://github.com/ankitects/anki/blob/main/rslib/src/import_export/package/apkg/export.rs)).
