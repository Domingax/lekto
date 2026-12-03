# Word lookup

Tap a **Word token** while reading to open the lookup panel for that word.

## What the panel shows

The panel rises from the bottom of the page and takes only as much room as its
answer needs, up to three fifths of the screen. A word with a single sense opens
a short panel; a long answer rises to that limit and scrolls inside it. The page
slides up under the panel just enough to keep the word you touched in view, and
that word stays highlighted. The page does not change: it is not split again, and
the top of it is hidden for as long as the panel is open.

On a desktop with a wide window the panel is not raised over the page at all: it
takes the reader's right-hand column, and the page keeps its width. The line that
states whether the word is saved stands above the chips there, because five chips
leave no room for it beside them. Close it and the column returns to the chapter
list. See [Reading](/reading#on-a-desktop).

- The word in the reading serif, with its part of speech and pronunciation under
  it.
- The word's **Lemma** when the form you touched is an inflection, so you can see
  the dictionary form that mastery and vocabulary hang off.
- Its senses, numbered, each with a translation when an offline dictionary pack is
  installed for your **Translation language**.
- A speaker icon that plays the word's **Pronunciation**, and a close icon that
  closes the panel.
- The word's **Mastery level**, and the external references at the end of the
  panel's body.

## Translating a phrase

Press and hold a word, then drag to the last word of the phrase and release. The
same sheet opens in phrase mode: the phrase in the reading serif, the engine that
answered, and the answer in the body size. The engine is named by name only —
`Offline translator` or your provider's — and the answer is labelled for what it
is: `The sentence, translated` when the **Offline translator** answers, `The
phrase, translated` when your provider does. The offline engine translates the
sentence that contains the phrase, so it shows that whole sentence in the header,
with the part you selected in bold; a quiet **Why the whole sentence?** action
explains that a word's meaning depends on its context. Your provider keeps the
phrase in the header.

The first offline translation says `Loading the model…` while the model gets
ready; later ones start at once. An answer in progress offers `Cancel`, and
stopping it leaves the panel at `Translation stopped.` rather than half an
answer.

A failure never closes the panel or moves your page. If the model is not
installed, the panel says so and offers **Translation** settings, `Use your
provider` when one is configured, and the **Translation shortcut** below. A
damaged model says `The model file is damaged.` and offers `Download again`
first: the new copy replaces the file and the phrase is translated once it is
installed. A model that did not start, or that ran out of memory, says so and
offers `Try again`; both failures also offer `Use your provider` when one is
configured. If the system ended the model under memory pressure, the next time
you open the book the panel reports that it ran out of memory and offers
`Try again`, so you are never left guessing. A phone below the 6 GB memory floor
is told so before anything is downloaded. See
[LLM provider and privacy](/llm-provider).

## Setting the level saves the word

The level is the save. Tap one of the five level chips — 0 unknown to 4 known —
and Lekto stores the **Vocabulary entry** at that level, with the **Context
sentence** it appeared in and a translation to fall back on. One tap, one
intention.

The footer states the word's state, never an intention: it reads `Not saved`
before you save, or `Likely Recognized` when the level Lekto derived from the word
and your **Reader level** suggests one. Once the word is stored it reads `Saved ·
Recognized` and the saved level's chip carries a ring, so a suggestion is never
mistaken for a fact and the numbers never need a legend. Tapping another chip
changes the level of a word you already saved, and the word's colour in the page
follows at once. If the vault cannot take the write, the footer says `Couldn't
save` and the word stays unsaved. There is no separate Save button.

See [Vocabulary](/vocabulary) for the list of saved words.

## Sending the word to Anki

On Android, a saved word also offers **Send to Anki** beside its saved state — a
quiet action, not a second save. It appears only when AnkiDroid is installed and
its API is on. The reader's panel keeps to the action; the Vocabulary panel is
where the target deck is named under it. The outcome stays inside the panel:
added, already in this deck, the recognition fallback when there is no context,
or one line naming a failure. See [Anki](/anki).

## Dictionary shortcuts

When you want a fuller answer than the offline pack gives, the end of the panel's
body is a single muted line of **Dictionary shortcuts**: the word's page on an
external **Dictionary source** such as WordReference, Reverso, Linguee or Google
Translate. The shortcuts follow the pair the reader chose: the book's language
into your **Translation language**. They scroll with the answer, so a long line
never takes room from the definition above it.

A dictionary shortcut is an ordinary outbound link. Lekto never embeds or scrapes
the source; opening the shortcut hands the page to your device's own browser.

## When the offline dictionary is missing

If no **Dictionary pack** is installed for the pair, the panel says so and still
lets you set the word's level. It also offers one quiet action, `Install the
offline dictionary`, which opens Settings ▸ Languages and leaves the book behind
— the pack is downloaded there, never inside the reader. Back from Settings
returns you to the Library.

## Closing the panel

Close the panel with its close icon, by dragging its handle down, by tapping the
page outside it, or with `Escape` on a desktop or Back on Android. A tap outside
the panel only closes it: it does not look up the word under your finger or turn
the page.

## Screenshots

Tapping a word opens the panel over the reader:

![Tapping a word and opening the lookup panel](/images/lookup-flow.gif)

### Desktop

![The lookup panel on desktop](/images/lookup-desktop.png)

### Android

![The lookup panel on Android](/images/lookup-android.png)
