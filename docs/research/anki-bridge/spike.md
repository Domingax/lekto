# AnkiDroid bridge spike (ticket #347)

Answers the six open questions in [spec #344](https://github.com/Domingax/lekto/issues/344)
with the calls the Android driver makes. Everything here is verified against
AnkiDroid's current source unless marked otherwise. The production module and
its tests live in `integrations/anki` (tickets #348/#349): the mapping and port
tests under `integrations/anki/src/jvmTest`, the Android driver's lane under
`integrations/anki/src/androidHostTest`.

Upstream files:

- [`FlashCardsContract.kt`](https://github.com/ankidroid/Anki-Android/blob/main/api/src/main/java/com/ichi2/anki/FlashCardsContract.kt)
- [`AddContentApi.kt`](https://github.com/ankidroid/Anki-Android/blob/main/api/src/main/java/com/ichi2/anki/api/AddContentApi.kt)
- [`CardContentProvider.kt`](https://github.com/ankidroid/Anki-Android/blob/main/AnkiDroid/src/main/java/com/ichi2/anki/provider/CardContentProvider.kt)
- [`AdvancedSettingsFragment.kt`](https://github.com/ankidroid/Anki-Android/blob/main/AnkiDroid/src/main/java/com/ichi2/anki/preferences/AdvancedSettingsFragment.kt)
- [`AndroidManifest.xml`](https://github.com/ankidroid/Anki-Android/blob/main/AnkiDroid/src/main/AndroidManifest.xml)

## 1. Artifact — transcribe the contract, add no dependency

| Option | Verdict |
| --- | --- |
| `com.github.ankidroid:Anki-Android:api-v1.1.0` (JitPack) | No. Released 2016-03-24, Java-only AAR built on a 2016 toolchain, LGPL-3.0, and it would force `https://jitpack.io` into `settings.gradle.kts` plus an entry in `config/dependency-licences.txt`. |
| A newer JitPack `2.0.0` build | No. There is no released tag or coordinate we can pin; JitPack builds on demand, so CI is not reproducible. |
| Local copy of `FlashCardsContract` / `AddContentApi` | **Chosen**, in the narrow form below. |

Transcribe the small subset of constants and URIs the bridge uses into
`integrations/anki`, with attribution. `FlashCardsContract.java`'s header
explicitly permits copying and distribution without royalty; `AddContentApi.java`
is LGPL-3.0, so transcribe the **calls**, not the file. No runtime dependency is
added: the licence gate, the module graph and the settings repositories stay as
they are.

This is only safe because the provider protocol is stable: the manifest advertises
`com.ichi2.anki.provider.spec = 2`, and every call below exists in both api-v1.1.0
and current `main`. **Require spec 2**; spec 1 (AnkiDroid 2.5) has neither
persisted custom note types nor `bulkInsert` with a deck, so the bridge cannot
meet the target-deck rule there.

## 2. Availability — resolve the provider, then require spec 2

```kotlin
val provider = context.packageManager.resolveContentProvider("com.ichi2.anki.flashcards", 0)
val spec = provider?.metaData?.getInt("com.ichi2.anki.provider.spec") ?: 1
val isAvailable = provider != null && spec >= 2
```

- "AnkiDroid API enabled" in AnkiDroid's Advanced settings flips the
  `CardContentProvider` component between `COMPONENT_ENABLED_STATE_ENABLED` and
  `..._DISABLED` (`AdvancedSettingsFragment.kt`), so a disabled API makes the
  provider unresolvable. **Installed but disabled** and **not installed** give
  the same answer, which is exactly the single bit the spec needs.
- This is the same check as `AddContentApi.getAnkiDroidPackageName()`, and it
  never prompts.
- Android 11+ package visibility requires the client manifest to declare
  `<queries><package android:name="com.ichi2.anki"/></queries>`; without it the
  resolution always fails.
- If a later screen ever needs to distinguish "not installed" from "disabled",
  `getPackageInfo("com.ichi2.anki", 0)` does it, but the product deliberately
  shows the same disabled **Réglages ▸ Anki** row for both, so the bridge keeps
  one bit.
- Call it off the main thread (or cache the result at the composition root): it
  is a binder-backed package-manager lookup.

## 3. Note type — provider insert plus one update per template

`AddContentApi.addNewCustomModel()` is sugar over exactly these calls; the
spike makes them directly, which is what the integration module will do.

1. `insert content://com.ichi2.anki.flashcards/models` with:

   | Column | Value |
   | --- | --- |
   | `name` | `Lekto` |
   | `field_names` | `Word`, `Translation`, `Context`, `ContextBlank`, `Book`, `Key`, joined by `U+001F` |
   | `num_cards` | `2` |
   | `css` | null (default styling) |
   | `deck_id` | the target deck id; irrelevant to the send because notes use `bulkInsert` |
   | `sort_field_index` | `0` |

   The returned URI's last path segment is the new model id (`null` on failure).
   The provider creates the fields and two placeholder templates; an invalid
   field list or card count throws `IllegalArgumentException`.

2. For ord `0` (Reconnaissance) and `1` (Contexte), `update
   content://com.ichi2.anki.flashcards/models/<mid>/templates/<ord>` with
   `card_template_name`, `question_format`, `answer_format`. The provider rejects
   `mid` or `ord` in the values, and persists the templates through libanki.

Reuse: query `models` with `_id,name,field_names,num_cards`; an existing
`Lekto` is reused. Verify its field list and card count, and report an
incompatible type rather than modifying it (ticket #349 owns that branch).
Schema versioning stays out of scope for v1.

## 4. Duplicate query — browser syntax works; narrow the key client-side

`notes` accepts libanki browser syntax in `selection` (`CardContentProvider` calls
`col.findNotes(selection)`); `notes_v2` is raw SQL and is **not** this path. The
spec's query works as written:

```text
deck:"Lekto::Français" Key:"fr:bonjour"
```

- Escape `\` and `"` inside the quoted terms. Keys are language tags plus
  normalised lemmas; deck names can contain quotes in theory.
- `deck:` includes descendants. `Lekto::Français` is never a prefix of another
  Lekto deck, so the scope is safe.
- Field search is a case-insensitive substring match, so `Key:"fr:bonjour"` can
  also return `fr:bonjourno`. Read `flds` back and compare **field 5 (`Key`)**
  exactly. No tag fallback is needed.
- No match returns a null cursor, not an empty one.
- `note:"Lekto"` is unnecessary: the target deck only contains Lekto notes.

## 5. Suspension — update `schedule` with the note id and ord

```kotlin
ContentValues().apply {
    put("note_id", noteId)
    put("ord", ord)       // 0 recognition, 1 context
    put("suspended", 1)
}
resolver.update(content://com.ichi2.anki.flashcards/schedule, values, null, null)
```

The provider resolves the card through `getCard(noteId, ord)` and calls
`buryOrSuspendCard`; it returns `1` when the card was found. There is no
separate suspended-card URI.

Two constraints follow:

- Create both templates always (the note type is global), then suspend the card
  the setting does not want: ord `0` for "Contexte", ord `1` for
  "Reconnaissance". If `ContextBlank` is empty, Anki creates no context card, so
  **do not suspend ord 1**; skipping is not an error.
- `bulkInsert` returns a **count**, not a note id. The id used by `schedule`
  comes from the duplicate query after the insert. Ticket #350 must do the same;
  the alternative `insert` + move-card path from `AddContentApi.addNote()` lands
  the note in the model's default deck first and is not the target-deck flow.

## 6. Permission and package visibility

In the app manifest (owned by #349/#350, not by this spike):

```xml
<uses-permission android:name="com.ichi2.anki.permission.READ_WRITE_DATABASE" />

<queries>
    <package android:name="com.ichi2.anki" />
</queries>
```

- `READ_WRITE_DATABASE` is a dangerous permission defined by AnkiDroid. Without
  the explicit `<uses-permission>` every insert/update throws
  `SecurityException`; the `<queries>` entry is required on Android 11+ for the
  availability check and the provider itself.
- Availability never requests the permission. The first send checks
  `checkSelfPermission`; if missing it requests `READ_WRITE_DATABASE` through an
  `ActivityResultContracts.RequestPermission` launcher. Denial abandons that send
  with the one-line failure message, leaves the word saved and shows no setup
  screen. "Don't ask again" simply means the next request returns denied.
- All provider calls are synchronous binder calls; run them on `Dispatchers.IO`,
  including the permission-gated first send.

## What the throwaway test proves

`app/src/androidUnitTest/kotlin/app/lekto/anki/AnkiSpikeTest.kt` registers an
in-memory fake provider under the real authority with
`Robolectric.setupContentProvider`. It implements only `models` insert/query and
template update, `decks` insert/query, `notes?deckId=` bulk insert and `notes`
query/read, and `schedule` update. The test:

1. creates `Lekto::Français` (query first, then insert);
2. creates the `Lekto` type (query first, then insert and two template updates);
3. bulk-inserts one note with `deckId`;
4. finds it by `deck:"Lekto::Français" Key:"fr:bonjour"`, with the exact-key
   client-side check also covered by a second test;
5. suspends ord `1`;
6. reads the note back through `notes/<id>`.

It asserts the exact URIs, `ContentValues`, selection and projection the client
sent, plus that a note in another deck does not match. The Robolectric path
worked, so the recording-`ContentResolver` fallback was not needed. The fake is
deliberately permissive where the real provider is defensive (it does not model
permissions or note-type compatibility); the production tests belong in
`integrations/anki`. The throwaway file was deleted with ticket #353, once
`integrations/anki`'s `androidHostTest` owned the same fake and assertions; this
section stays as the record of what the spike proved.

## Constraints for #348-#353

- No JitPack artifact and no new repository: transcribe the constants into
  `integrations/anki` with the upstream attribution; do not copy LGPL code.
- Require provider spec `>= 2` in `availability()`; spec 1 cannot target a deck.
- One global note type; one deck per language. Never `insert` on `notes`: use
  `bulkInsert` on `notes?deckId=<did>`, or the note lands in the model's default
  deck.
- Keep the model's default `deck_id` irrelevant; always pass the target deck.
- The note id is ephemeral: `bulkInsert` gives a count, and the duplicate query
  is the way back to the id for suspension. Never persist it.
- Compare `Key` exactly after the browser query; do not rely on the substring
  match.
- Suspend only a card that exists (skip ord `1` when `ContextBlank` is empty).
- Keep `<uses-permission>` and `<queries>` in the consuming app manifest, and
  request the dangerous permission on the first send, never during availability.
- The spike adds no production source, no module and no manifest entry; #348
  creates `integrations/anki`, #349 provisions the note type and deck (and the
  availability bit), and #350 owns the first send, its permission request and the
  UX.
