---
status: accepted
---

# Desktop Anki is discovered through a local AnkiConnect, and Lekto says what to install

ADR-0054 decides that desktop reaches **Anki** through **AnkiConnect** but
leaves the desktop experience unstated; this ADR fixes it. The desktop driver
speaks the legacy action protocol (`version` 6) to `127.0.0.1:8765` only, with no
address or key setting; availability rises within a desktop session on every
probe and is never re-hidden because a probe failed, while a send that meets an
unreachable bridge takes the actions back; and because AnkiConnect is a
user-installed add-on rather than an installed application, **Réglages ▸ Anki**
explains what Anki is and links to `apps.ankiweb.net` and the add-on page instead
of staying mute.

## Considered options

**The v1 JSON-RPC API at `/api/v1`.** Better shaped for Lekto — `notes.create`
returns the generated `cardIds`, `notes.createMany` reports a result per note —
but it exists only from the AnkiConnect 26.10 line, while the legacy protocol
spans Anki 2.1.15+. Taking it would make the feature fail silently for every
reader still on Anki 24.x or 25.x. Revisit when 26.10+ is the norm.

**A configurable address, or a LAN AnkiConnect.** AnkiConnect has no
authentication by default, so a reachable non-loopback address is an
unauthenticated write API for the reader's collection; supporting it would need
`apiKey`, which Lekto does not store. The loopback default is fixed instead. The
listener is an IPv4 socket, so the driver dials `127.0.0.1` and never resolves
`localhost`.

**Hiding every affordance until Anki answers** (the Android rule). On desktop
Anki is an application the reader opens and closes while reading, so a failed
probe usually means "Anki is closed" — a state that would make the send action
vanish and reappear. A probe therefore only ever raises the session; the send
action does not follow Anki's door as it opens and closes. The action still has
to stop promising what it cannot do: a send the reader actually made, and which
met an unreachable bridge, lowers availability, because that is evidence the
reader produced rather than a probe they did not see. A per-note failure or an
unusable note type does not lower it — Anki answered, so the next send may work.
Android keeps the opposite rule, since AnkiDroid is an app that can be removed or
disabled while Lekto runs.

**`modelNames` as the existence probe.** The driver must create its note
type only when it is absent, but asking AnkiConnect `findModelsByName` for a type
it does not have is an error envelope (`model was not found`), not an empty list.
Reading that message would be exactly the provider-text matching ADR-0065
forbids. The driver therefore asks the outbound `modelNames` list first: absent
means `createModel` without a lookup, present means `findModelsByName` and the
full shape comparison. A present type with a different shape is
`INCOMPATIBLE_NOTE_TYPE`, never repaired.

**Native duplicate detection** (`duplicateScope: "deck"`). It compares the first
field, `Word`, while the identity ADR-0054 defines is the note's `Key` in the
target **Deck**: `Word` is the surface form and `Key` the lexical one, so the
native check would create two notes for "manges" and "mange" where Android
creates one. The driver disables it with `allowDuplicate` and runs the same
`Key` query the Android driver runs, reading the field back before reporting a
duplicate.

## Consequences

- **AnkiConnect is a prerequisite, not a dependency**: without it nothing else
  in the app changes, and no send affordance appears outside **Réglages ▸ Anki**.
- **The add-on install steps live in one place**, the info box in **Réglages ▸
  Anki**; `guide/anki.md` keeps the behaviour and stops restating them.
- **Availability rises on a probe and falls on a failed send**: opening Anki
  reveals the actions without the reader re-entering the screen, and a send that
  meets a closed Anki takes them back instead of leaving a promise the next send
  cannot keep. A probe after that can raise them again.
- **Sends are one note at a time**: current AnkiConnect's `addNotes` is an atomic
  batch, which contradicts `AnkiBridge.sendAll`'s per-word failures.
- **No per-card creation exists**, so "recognition only" is add-then-suspend. A
  send whose note landed but whose suspension failed reports the note as added
  and says the card was not suspended — in the panel's line and in the batch
  sheet — never as a failure.
- **`PERMISSION_DENIED` and `API_DISABLED` stay Android-only reasons**; desktop
  reports an unreachable bridge and ordinary failures.
- **A reader who set `apiKey` is not served**; the info box says to leave it
  empty, and the failure stays the generic one rather than matching its message.
- **The Settings row is no longer inert on desktop**: this record amends
  ADR-0054's consequence that the row stays visible with no explanation. On
  desktop the row keeps its place and opens the screen that says what to install,
  while Android keeps its own rule: the row stays visible, inert, and its value
  names why.
