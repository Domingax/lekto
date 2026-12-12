# Anki

Lekto can hand a saved word to **Anki**, the spaced-repetition app you already
use: Lekto captures, Anki reviews. It is optional, one-way, and always a
deliberate send. See [Word lookup](/word-lookup) and [Vocabulary](/vocabulary)
for where the action lives.

## What you need

Lekto reaches **Anki** on Android through **AnkiDroid**'s local API, and on the
desktop through the **AnkiConnect** add-on running inside Anki on the same
computer. Either way the send stays on your device: no account, no remote service
and no AnkiWeb.

When Anki cannot be reached, Lekto hides every send action. On Android the
**Anki** row in **Settings** stays visible but greyed and inert, and says why —
**App not available** or **AnkiDroid API disabled**. On the desktop the row says
Anki isn't running or the AnkiConnect extension isn't installed, and still opens
**Settings → Anki**: while Anki cannot be reached, a box there explains what Anki
is and what to install, with links to the official downloads and the AnkiConnect
page. Nothing else in the app changes.

## On the desktop

Installation starts in **Settings → Anki**, never in a search engine:
the box links to the official downloads and to AnkiConnect, and prints the
add-on's code (`2055492159`). Install Anki, add AnkiConnect with that code, and
leave the add-on's API key empty — Lekto does not send one.

Once Anki is open and answers, the send actions appear and stay for the rest of
the session, even if you close Anki later. A send that meets Anki closed says so
rather than pretending the word landed.

## Sending one word

Save the word first: the level chip in the lookup panel is the save. Once the
word is saved and Anki can be reached, the panel offers a **Send to Anki**
button beside the saved state, and the **Vocabulary** panel names the target
**Deck**. One tap sends it.

On Android, the first send asks for AnkiDroid's database permission. Denying it
leaves the word saved in Lekto, shows one line, and opens no setup screen; you can
send again after allowing the permission.

What you see stays inside the panel: `Added to Anki`, `Already in this deck`
when that deck already holds the word, `No context: recognition card created.`
when the **Context** card choice has no sentence to work with, or one line naming
a failure. There is no toast and no undo.

## Sending several words

In **Vocabulary**, long-press a row to start selecting. The title becomes a bar
reading `n selected`, with **Send (n)** disabled while nothing is picked, and
**Select all** takes the words the search, the level filter and the book leave —
never every word you have saved. Tap rows to add or remove them, and the close
icon leaves selection. The long-press hint appears only while Anki can be
reached.

The result is a sheet: how many notes were added, how many were already there and
how many failed, one line for the words that had to fall back to recognition, and
every failure named as `word — reason`.

## Choosing the cards

**Settings → Anki** holds **Cards created**:

- **Both** — a recognition card and a context fill-in-the-blank card.
- **Recognition** — the word, then the translation.
- **Context** — the sentence with a blank; without a context sentence it falls
  back to recognition and says so.

The choice applies to new sends only. **Target deck** is read-only: one deck per
**Reading language**, named from the language's endonym (`Lekto::Français`), and
the one `Lekto` note type is what every note uses. If an existing `Lekto` note
type has a different shape, Lekto reports it rather than editing it.

## Privacy

The send stays on your device: Lekto hands the word, its translation, the
sentence it came from, its book title, the deck and the tags to the platform's
bridge — AnkiDroid on Android, AnkiConnect on the desktop. No Vault file is
exported, copied or uploaded, and no Lekto server is involved.

Anki owns the note from then on. Lekto never reads review state, scheduling or
card data back, so a word you review in Anki keeps the **Mastery level** you gave
it in Lekto. See [Settings and FAQ](/settings-and-faq).
