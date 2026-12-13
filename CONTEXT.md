# Lekto

Lekto is a local-first immersive reading app for language learning: the user imports
books, reads them with words coloured by how well they know them, looks up words and
phrases, and saves vocabulary. All user data lives on the user's device in a **Vault**.

## Language

**Vault**:
The collection of everything the user authored or imported (vocabulary, reading
progress, book originals). It is the unit of data ownership, app-private on every
client, and moves between devices by export and import.
_Avoid_: Library, data folder, workspace

**Derived asset**:
Anything Lekto can regenerate or re-download rather than something the user authored —
parsed book text, the dictionary pack. Lives device-local and is never synced.
_Avoid_: Cache, generated data

**App-private document**:
Device-local state Lekto keeps for itself rather than for the reader's library or
as a regenerable asset: the device's own configuration — **App theme**, **Mastery
palette**, **App language**, **Translation language**, **Reading preference**, provider and sync
endpoints — and its bookkeeping, such as the **Guide**'s progress, the last
**Sync** outcome, the installed artifact choices, and the marks that let a
deletion sync. Neither a **Vault** record nor a **Derived asset**: it enters no
export, and a new device starts from its defaults or rebuilds it.
_Avoid_: Setting (as an umbrella), preference, config file, local state

**Dictionary pack**:
The offline reference Lekto derives from Wiktionary for one (Reading language ×
Translation language) pair: the Reading language's words, with their senses and
translations into the Translation language, and enough morphology to collapse an
inflected form onto its lemma — or onto the normalised surface form when it knows
no lemma. A **Derived asset**, versioned so a reader can refuse a pack it does
not understand; never authored by the user and never synced.
_Avoid_: Dictionary, lexicon, word list

**Form index**:
The surface→lemma table for one **Reading language**, built once from its edition
and shared by every **Dictionary pack** and **Difficulty table** of that language,
so the same word resolves to the same **Lemma** whichever translation language the
reader installs (ADR-0045). An intermediate of the dictionary pipeline, never
shipped on its own.
_Avoid_: Morphology table, form map, lemma index

**Difficulty table**:
The per-language **Derived asset** that maps each **Word key** to its **Word
difficulty** band: one per language, built from an open frequency list, and
versioned so a reader can refuse one it does not understand. It is what the
default-mastery rule reads; never authored by the user and never synced.
_Avoid_: Frequency list, word list, difficulty pack

**Sample**:
The short text the first-launch guide demonstrates the reader on, before any book
is imported: one per offered **Reading language**, with a fixed identity
`sample:<language>`, the colours it takes at each CEFR band, the word forms that
key its tappable words, and its meanings in every published **Translation
language**. A **Derived asset**: device-local, never a **Vault** record, never
exported and never synced.
_Avoid_: Demo book, tutorial text, onboarding book

**Sample catalogue**:
The build's set of **Samples**, one per reading language, shipped with the app so
the first launch needs no network. It is a **Derived asset**, produced from the
**Difficulty table** and the **Dictionary packs**; the roster of samples bounds the
roster of languages the guide offers.
_Avoid_: Demo list, sample registry, tutorial catalogue

**Sample book**:
The one **Sample** a device materialises for the first launch, under the stable
identity `sample:<language>`: the text the demonstration and the reader both open,
listed on the **Library** above the vault's books with a `Sample` mark and read as
a normal reading session. A **Derived asset**, never a **Vault** record, so it
appears in no count, export or **Sync**; removing it asks once, and the identity
stays reserved so no later build brings it back.
_Avoid_: Demo book, tutorial book, sample row

**Guide**:
The first-launch sequence that explains Lekto on the **Sample book**: five screens
— the language question, the page in two beats, the tapped word, the reading level
and the arrival on the **Library** — opened once on a device that has no **Book**
and no completed progress document. Its progress is a device-local `guide.json`
that records completion only, never a **Vault** record, so an unfinished guide
starts over; Settings ▸ Application reopens it, and a replay asks the language
question again and replaces the **Sample book**, so the shelf follows the
demonstration. A dismissed **Sample book** is never re-materialised.
_Avoid_: Tutorial, onboarding, walkthrough, tour

**Language manifest**:
The catalogue of what Lekto offers for reading: each **Reading language** and the
artefacts published for it — a **Difficulty table** per reading language, and a
**Dictionary pack** per (Reading language × **Translation language**) pair, each
naming its translation language and carrying the asset's own address, the SHA-256
digest of the bytes behind it and, once the release is compressed, its size in
bytes. A **Derived asset**, versioned so a reader can
refuse one it does not understand, and never authored by the user.
_Avoid_: Catalog, index, registry

**Published artifact**:
An artifact a **Language manifest** names for installation — one **Difficulty
table** or one **Dictionary pack** — carrying its own address, the SHA-256 digest
of its bytes, and a format version a reader can refuse. A **Derived asset**,
device-local and never synced; the **Languages** surface and the **Guide** read
one installation state per published artifact, keyed by the manifest's own
artifact name (ADR-0060).
_Avoid_: Installable, download, manifest entry

**Snapshot**:
One complete run's dictionary data: every **Dictionary pack** and **Difficulty
table** built from the same source refresh, published as one dated release in the
data repository. A **Language manifest** names only the current snapshot; the two
or three most recent are kept.
_Avoid_: Dictionary release, data version, generation

**Tombstone**:
The mark a deleted item leaves behind so the deletion itself can sync: the item's
identity and update metadata without its content. A tombstone with a later update
timestamp beats a live copy, so a deletion does not resurrect on the next sync.
_Avoid_: Delete marker, soft delete, tomb

**Tombstone retention window**:
The longest offline window the product supports: how long a **Tombstone** is kept
before the engine may drop it. A device that has been away longer is treated as
new and restarts from a full resync, so an old live copy cannot resurrect a
deleted item.
_Avoid_: Expiry, TTL, grace period

**Sync**:
Reconciling the **Vault** with a remote copy the user owns, so the same books,
reading positions and vocabulary appear on every device. It is off by default,
turned on by an explicit act, and its status and the time of its last run are
always visible; a failed run says why.
_Avoid_: Folder sync, backup, mirror

**Sync target**:
The remote store Lekto reconciles the **Vault** with, reached over WebDAV and
addressed by a base URL and a username.
_Avoid_: Backend, server, remote

**Application password**:
A per-device credential a self-hosted **Sync target** issues for Lekto, kept in
the **Secret store** and never in the **Vault**. It is not the user's account
password.
_Avoid_: Password, token

**Anki**:
The external spaced-repetition application the reader already uses, reached on
Android through AnkiDroid's local `ContentProvider` API and on desktop through a
local AnkiConnect add-on. A one-way sink: Lekto sends a saved word, Anki owns the
note, its cards, its scheduling and its sync, and no Anki state comes back into
Lekto (ADR-0054, ADR-0068).
_Avoid_: SRS, review app, flashcard app

**Deck**:
The named collection inside **Anki** that receives a send: one per **Reading
language**, named from the language's **Endonym** (`Lekto::Français`). A word is
a duplicate only when the same deck already holds its key, and the reader does
not choose a deck in v1.
_Avoid_: Folder, collection, notebook

**Note type**:
The shape every note Lekto creates in **Anki** has: one `Lekto` type with six
fields — `Word`, `Translation`, `Context`, `ContextBlank`, `Book`, `Key` — and
two card templates, recognition and context. A matching type is reused; one
whose shape differs is reported and never edited.
_Avoid_: Model, card type, template set

**Book**:
An imported piece of reading content — EPUB or TXT as first-class, PDF as best-effort
text extraction. Comprises an original file plus the text Lekto renders, the **Author**
its original names, and, when the original carries one, a **Cover** derived from it.
_Avoid_: Document, text

**Author**:
The person an **EPUB** names as its book's creator, carried on the **Book** beside its
title. It is the name a reader would read on the cover, never a sort key or a placeholder.
A **TXT**, and a book whose original names no author, have none.
_Avoid_: Writer, creator, byline

**Book original**:
The file the user imported — an EPUB or a TXT — stored in the vault as the book's
attachment so export carries it. Parsed text is a **Derived asset** re-derivable from
it; the original is not reproducible and is never left device-local.
_Avoid_: Source file, raw file

**Cover**:
The image an **EPUB** declares as its book's face. A **Derived asset**, re-derived from
the **Book original** and never synced. A **TXT** has none, and a **Book** with no usable
cover shows the **Library**'s language plaque instead.
_Avoid_: Thumbnail, jacket, book art

**Chapter**:
A titled division of a **Book**, beginning at a place in the book's text. A chapter may
contain other chapters.
_Avoid_: Section, division

**Chapter start**:
The place a **Chapter** begins in the text the reader renders, held as a character
offset so a **Reading position** can be mapped to the chapter holding it. A derived
fact, re-derived from the book original and never synced.
_Avoid_: Anchor, chapter offset

**Part**:
A **Chapter** that contains other chapters. It may also have text of its own before its
first child.
_Avoid_: Volume, book

**Chapter list**:
The ordered, nested **Chapters** of a **Book**: the ones its original file declares, or,
when it declares none, the ones inferred from the book's text. A **Derived asset**,
re-derived from the book original and never synced.
_Avoid_: Table of contents, TOC, index

**Reading unit**:
A **Chapter** the reader can read: a leaf, or a **Part** with text before its first
child. A **Part** that only groups is not one. The reader numbers reading units in
reading order, so "Chapter 4" is the fourth reading unit, not the fourth entry of
the **Chapter list**.
_Avoid_: Section, entry, TOC item

**Import**:
Getting a book original into the vault: read the file, parse it to text, store the
book and its original, and list it in the library. An occasional action that reports
progress and surfaces failure rather than blocking.
_Avoid_: Scan, upload, add

**Library**:
The module that owns the shelf (ADR-0064): it lists the vault's books and the
**Sample book** as rows, repairs a **Reading progress**, imports and removes, and
materialises the sample. The rows are narrowed by **Reading state** and by a
title query and ordered with the three most recently read unfinished books
first, most recent first, then every other listed book by title, with the
**Sample book** above them while the device holds one. It opens on **Unread** and
**In progress**; the reader may add **Finished**. Its screen is the app's starting
point and the way back from a reading session. Distinct from the **Vault**, which
is the storage it reads and writes: the library is the module over it, not the
store.
_Avoid_: Shelf, collection

**Book owner**:
Which of the two things holds a book on the **Library**: the **Vault**, for an
imported book whose facts sync, or the **Sample book**, for the one derived text
the first launch demonstrates. A `sample:` identity belongs to the sample for
ever, so it is never routed to the vault; the row's owner is what lets a surface
count or sync the reader's own books without counting the sample.
_Avoid_: Sample flag, sample marker, row kind

**Catalogue**:
The books Lekto offers and does not own: the **Entries** shipped with the app, searched by title
or author and narrowed by **Reading language**, from which the reader downloads a book into the
**Library**. A **Derived asset** — bundled, versioned, never authored by the user, never exported
and never synced. It is a section of the shell, so it is a place rather than an action.
_Avoid_: Store, shop, bookstore, discovery

**Entry**:
One book the **Catalogue** offers: its title, **Author**, **Reading language**, **Catalogue
source**, the synopsis the source supplies for it, the address of the file to download, the page
that describes it, the licence it arrives under, and the source's small portrait cover when it
publishes one. Not a **Book**: it becomes one only when it has been downloaded and imported.
_Avoid_: Item, listing, result, offer

**Fourth cover**:
The pushed page that shows one **Entry** — its **Catalogue plate** or the source's cover, title,
author and language, the source's synopsis and its `Source` and `Licence` facts — and the one
action the reader can take on it: download it, cancel that transfer, retry it, or, once the
**Library** holds the **Book**, read it. It is where a book is chosen; the reader then opens the
**Book** in a **Reading session**.
_Avoid_: Detail page, book sheet, product page

**Catalogue plate**:
The face the **Catalogue** gives an **Entry** where the source publishes no cover, and the
fallback under every cover while it loads or when it cannot be had: the **Reading language**'s hue
behind the entry's title and its two-letter code. Drawn by the app, never downloaded, and
decoration in the same way the Library's language vignette is — the title and the code are the
information.
_Avoid_: Thumbnail, jacket, cover art

**Catalogue source**:
A site the **Catalogue** names and downloads from, behind one seam: Standard Ebooks for English
and Liber Liber for Italian. Each **Entry** records the licence its source attaches, because the
obligations differ — and a non-commercial one would have to leave on the day Lekto charged for
anything.
_Avoid_: Provider, vendor, partner

**Catalogue origin**:
Where a downloaded **Book** came from: its **Catalogue source**, its identity in that source, the
page that describes it, and the licence of the edition taken. A book imported by hand has none.
Kept on the book so the **Catalogue** recognises a book the **Library** already holds without
asking the network.
_Avoid_: Provenance, source, source metadata

**Reading session**:
The act of opening a book to read it: a book plus the text Lekto renders for it, from
which the reader draws its pages.
_Avoid_: Opening, view

**Reading position**:
Where the user left off in a book: a character offset into the text the reader
renders, chosen so the place survives a reflow onto a different screen size or font.
Saved per book in the vault and restored when the book is reopened.
_Avoid_: Page number, bookmark, scroll position

**Reading progress**:
How far through a **Book** the reader is, held as the book's **Reading position**. A
book with no Reading position has none. Distinct from **Last read**, which records
when the position moved, not how far.
_Avoid_: Percentage, completion, furthest read

**Paragraph**:
A block of a **Book**'s text that is not a heading, a list item, a picture, a table
row, a caption, preformatted text or a scene break, so a block quote and a
definition pair are paragraphs. It is the unit the reader lays out, and the only
kind of block a **Resume snippet** may name.
_Avoid_: Line, section, chunk

**Resume snippet**:
The first **Paragraph** at or after a book's **Reading position**, captured when the
position is saved and kept as a **Derived asset**. It reminds the reader where they
were; a heading, a list item, a picture, a table row, a caption, preformatted text
or a scene break is never the snippet, and a position past the last paragraph holds
none.
_Avoid_: Excerpt, preview, quote

**Resume block**:
The leading item of the **Library**: the most recently read unfinished **Book** shown with its
**Cover**, **Author**, current **Chapter**, **Reading progress** and **Resume snippet**, and the
action that reopens it. It replaces that book's row, and a **Finished** book never becomes it.
_Avoid_: Hero, featured book, continue card

**Last read**:
The moment a book's **Reading position** last moved — a page turned, not the book
opened. It orders the **Library** and is distinct from **Reading progress**, which
says how far. Declaring a book **Finished** is not a page turn and does not move it.
_Avoid_: Last opened, recent, progress

**Reading state**:
The place a **Book** occupies in the reader's **Library**: **Unread**, **In progress** or
**Finished**. Unread and In progress are derived from the **Reading position**; Finished is
declared by the reader. A filter narrows the Library to a set of Reading states; the filter is
view state, not Vault data.
_Avoid_: Status, progress, shelf state

**Finished**:
A **Book** the reader has declared they have read, stored in the **Vault** and independent of
the **Reading position** and of **Reading progress**. Reaching the last page does not declare it,
and reopening the book or turning a page does not revoke it; only an explicit undo does.
_Avoid_: Read, done, complete, ended

**Unread**:
A **Book** that is not **Finished** and has no **Reading position**: the reader has not turned a
page in it. One of the three **Reading states**.
_Avoid_: New, unopened, to read

**In progress**:
A **Book** that is not **Finished** and has a **Reading position**. One of the three
**Reading states**.
_Avoid_: Reading, started, current

**Word token**:
A single tappable unit of text in the reader — the unit of lookup and colouring.
Each carries its **Word key**, the identity mastery and vocabulary hang off.
_Avoid_: Word, term

**Word key**:
A word's identity: `(language, lemma)` when the dictionary pack knows the lemma,
and `(language, normalised surface form)` otherwise. Two spellings that share a
key share one mastery level and one vocabulary entry.
_Avoid_: Word id, hash


**Mastery level**:
How well the user knows a word, on a five-point scale: 0 unknown, 1 recognized,
2 familiar, 3 learned, 4 known. The names read in the order a reader acquires a word:
you recognize it before it becomes familiar, and it is learned before it is known.
Levels 0–3 are highlighted; level 4 is invisible
(normal text). Held per **Word key**, so inflected forms share one level, and stored on
the **Vocabulary entry** that key names.
_Avoid_: Confidence level, difficulty, proficiency

**Mastery palette**:
The four colours that carry the highlighted **Mastery levels** on a page: blue
unknown, gold recognized, red familiar, green learned. Level 4 has none, because
a known word is normal text. Every **App theme** has its own palette, because a
colour is read against the paper it sits on, and Lekto ships a measured **Default
ramp** for each. A reader may replace any coloured level's colour on this device,
paper by paper, so the palette in effect is that paper's ramp with their choices
applied.
_Avoid_: Colour scheme, theme, highlight colour, colour map

**Default ramp**:
The **Mastery palette** Lekto ships for one paper, measured so every coloured
level reads against that paper and any two levels stay distinguishable. It is
what a reader who has changed nothing sees, what resetting a level returns to,
and the only palette whose measurements the app promises.
_Avoid_: Base palette, original colours, factory colours

**Word difficulty**:
How hard a word is for a learner of its language: the frequency band it falls in,
on the same six-point CEFR scale as the **Reader level**, so the two compare
directly. A property of the word, derived from the **Difficulty table**, not of the
user; distinct from **Mastery level**, which is how well this user knows it.
_Avoid_: Frequency, rarity, difficulty score

**Reading language**:
The language a **Book** is read in, reduced to its base language tag (`en-US` → `en`).
A **Reader level** is declared per Reading language, and a **Difficulty table** is
held per Reading language.
_Avoid_: Source language, book language

**Endonym**:
The name a language calls itself — `Français`, `Deutsch`, `日本語` — keyed by base
language tag. It names a **Deck** (`Lekto::Français`) so the target is readable on
its own terms, and falls back to the English name, then the tag.
_Avoid_: Native name, autonym, local name

**Translation language**:
The language the reader wants translations in — the language a **Dictionary pack**
translates a **Reading language** into. Chosen once per device, app-private and
never synced, and separate from the **App language**; a pack is keyed by the
(Reading language × Translation language) pair.
_Avoid_: Target language, output language, user language, native language

**App language**:
The language the reader wants the app in: the language of its own texts. One
choice per device, app-private and never synced, so it does not travel with the
**Vault** (ADR-0034). Distinct from the **Translation language**, the language the
app translates into.
_Avoid_: Locale, UI language, device language

**App theme**:
The colours the app paints itself in: **Light**, **Dark** or **Sepia**. One choice per
device, app-private and never synced, so it does not travel with the **Vault**; it is not
a **Reading preference**, because it recolours the whole app rather than a book's text
(ADR-0036). Light and Dark are also what the device may choose, so the setting names a
fourth possibility, **System**, which resolves to one of those two and never to Sepia.
_Avoid_: Colour scheme, dark mode, skin, reading theme

**Reader level**:
The level a reader declares in a language they read, on the six-point CEFR scale
A1–C2, held per **Reading language** in the **Vault** so it exports and syncs with it. The
reader's own level, on the same scale as a word's **Word difficulty**, and
user-authored data rather than app configuration.
_Avoid_: Proficiency, language level, user level

**Reading preference**:
How Lekto renders a book's text for the reader on this device: the face, size,
leading and margins. One choice per device and not per **Reading language**,
app-private and never synced, so it does not travel with the **Vault** the way
the **Reader level** does (ADR-0035).
_Avoid_: Reading settings, reader style, font settings, typography

**Lemma**:
The dictionary form of a word — "manger" for "mangeais". Used as the canonical key for
mastery when known; otherwise the normalised surface form is used. The dictionary
pack stores lemmas already canonicalised, so the domain uses one as-is.
_Avoid_: Root, stem, base form

**Vocabulary**:
The reader's list of **Vocabulary entries**: the saved words, searchable, filtered
by **Mastery level** and by the **Book** they were saved from, and ordered by when
they were last modified. It is a view of the **Vault**, parallel to the
**Library**: the entries live in the Vault, the list does not.
_Avoid_: Word list, dictionary, glossary

**Vocabulary entry**:
A word or phrase the user saved, with its translation, a context sentence, a
mastery level, and the **Books** whose reading sessions saved it — each book named
once, newest last. Keyed by the word's **Word key**, so inflected forms share one
entry; stored per record in the **Vault**, so a save survives a restart. Its book
history is part of the word: deleting a book never removes it, and only deleting
the word does. The stored
translation is the offline fallback the word was saved with; the translation the
list shows is derived from the installed **Dictionary pack** (ADR-0032).
_Avoid_: Card, item, saved word

**Context sentence**:
The sentence a vocabulary entry was saved from, kept so the word can be reviewed in
context. Cut from the reader's chapter text, so it is not truncated by a page break.
_Avoid_: Example, snippet

**Dictionary source**:
An external reference service (WordReference, Reverso, Google Translate, Linguee) used
to look up a single word.
_Avoid_: Provider

**Dictionary shortcut**:
An outbound link from the lookup panel to a word's canonical page on a
**Dictionary source**. Lekto never embeds or scrapes the source; opening the
shortcut hands the page to the platform browser.
_Avoid_: Dictionary tab, deep link

**Offline translator**:
A translation model that runs inside the app, on the device, downloaded by the reader
and kept outside the **Vault**. It needs no **API key** and no network, so a selected
phrase or sentence is translated without anything leaving the device.
_Avoid_: Local model, on-device model, embedded AI

**Memory floor**:
The device memory below which the **Offline translator** is shown but not offered,
because the model could not run there. It is compared with the platform's reported
total memory, not the number printed on the device's box, and the interface states the
requirement in the round figure a reader recognizes — a device with 5 GB of memory.
_Avoid_: Minimum RAM, device requirement

**Translation shortcut**:
An outbound link from the lookup panel that opens an external translation service with
a selected phrase or sentence already filled in. Like a **Dictionary shortcut**, Lekto
never embeds or scrapes the service; opening it hands the page to the platform browser,
and it is what the panel offers when neither an **Offline translator** nor an
**LLM provider** can answer.
_Avoid_: Deep link, machine translation

**Pronunciation**:
Playing a selected word or phrase aloud through the platform's own speech engine,
never a network service and never stored. A language with no installed voice is
reported to the reader rather than failing.
_Avoid_: TTS, speech, audio

**Secret store**:
The device's own secure storage for a value that must never enter the **Vault**,
an export, or a log — an API key, say. A device with no usable one reports it
unavailable rather than writing the value in the clear.
_Avoid_: Keystore, keychain, credential store

**API key**:
The user's own credential for their **LLM provider**, kept in the **Secret store**
and never in the **Vault**.
_Avoid_: Token, secret key

**LLM provider**:
The user's own language-model service, connected by the user's own API key, that
translates a selected phrase or sentence in context. Lekto reaches it directly, with no
Lekto server in between.
_Avoid_: AI, model
