---
status: accepted
---

# Anki is an optional outbound review sink, and Lekto keeps no Anki state

Lekto saves **Vocabulary entries** in the **Vault** (ADR-0003, ADR-0020) and
colours words by a self-assessed **Mastery level** (ADR-0030); it has no review
loop. Anki is the mature spaced-repetition tool, and the target reader often
already uses it. The integration that fits the local-first product (ADR-0002)
is therefore not a second SRS but a one-way hand-off: Lekto captures, Anki
reviews. Issue #344 specifies the Android bridge.

## The decision

Lekto is a **producer** for Anki, never a consumer. A send is an explicit act on
a saved word or a selection; Anki owns the note, its cards, its scheduling and
its sync. Lekto does not read review state back, does not update or delete an
Anki note, and does not persist an Anki note or card id. The **Vault** is
unchanged: no record, no tombstone, no setting moves because of Anki.

Android ships first through **AnkiDroid's `ContentProvider` API**; desktop
follows through **AnkiConnect** over its local HTTP API. **AnkiWeb is not a
target**: it is closed, has no public API, and its sync protocol is internal.
The bridge lives in `integrations/anki` and depends on `core`; `core` never
names Anki.

A send targets one **deck per reading language**, named from the language's
endonym (`Lekto::Français`), and creates a dedicated **Lekto** note type with
two cards: recognition and a context fill-in-the-blank. The global setting
creates both by default and suspends the card the reader does not want. The
duplicate identity is **per target deck**: a word already in that deck is
skipped, while the same word in another deck is a different card. A note moved
out of the target deck does not block a later send to it, because moving is an
explicit act of the user. Sends are explicit and never automatic.

## Why not the alternatives

**A built-in SRS.** Building review would duplicate a mature tool and add
scheduling, queues, notifications, statistics and a second data model to a
reading app whose centre is the page. It is deferred rather than rejected
forever: the entry already carries the word, translation, context and mastery a
future review mode would need.

**AnkiWeb.** No public API, closed source, and a protocol that moves with
Anki's releases; a client-only app cannot depend on it.

**`.apkg` or CSV as the primary path.** Both work offline and need no add-on,
but they are a manual import with easy duplicates, and an `.apkg` generator
would carry Anki's SQLite schema. A live local API matches the one-tap capture
moment; a file export can return later as a fallback.

**The user's existing note type.** Mapping arbitrary fields is fragile and
produces inconsistent cards; Lekto owns its note type instead.

**Global duplicate detection.** It blocks a legitimate send to a second deck
and produces false positives against the user's other note types. Per-deck is
the identity the user can reason about.

**Note ids in the Vault.** Note ids are collection-local; storing them would
make the Vault depend on one device's Anki collection and break export, sync
and a fresh install.

**Updating an existing note.** It would overwrite edits made in Anki. A later
explicit "update" action can be added; the first release only creates.

**Automatic send on save.** Not every saved word deserves a card, and an
unexpected write in Anki is hard to undo.

## Consequences

Anki is optional: when AnkiDroid is absent or its API is disabled, no send
affordance appears; **Réglages ▸ Anki** stays visible but disabled, and its value
names why — the app is not installed, or its API is switched off — so the reader
knows what to change. Reading, saving, exporting and
syncing a Vault never require Anki.

Because Lekto never reads Anki's scheduling state back, **Mastery level and
Anki review state can diverge**: a word reviewed to maturity in Anki keeps its
Lekto colour until the reader changes it. That is accepted here; closing the
loop would be a separate decision with its own identity and mapping problems.

The bridge is an outbound adapter at the composition root. The Android driver
is the first; a desktop AnkiConnect driver can be added behind the same seam
without touching the Vault or the reader.
