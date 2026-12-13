# Lekto design language

How Lekto looks, and the rules that keep it looking like itself. It is written for whoever
changes a screen next — a person or an agent — and it is the reference the code answers to.

The mockups this document records are on the `prototype/visual-identity` branch, under
`docs/prototype/visual-identity/`; each image answers one question and is named after it. They
are throwaway; the decisions are here. The interaction layer's prototype is on
`prototype/interaction-layer`, under `docs/prototype/interaction-layer/`, with the same rule: it
is a primary source, not product code. The decision it answers is
[ADR-0053](adr/0053-touch-answers-a-finger.md).

## 1. The identity in one line

**Ink on paper, and the only saturated colours are the ones that mean something.**

Three consequences, and they settle most questions on their own:

- The app has **no accent colour**. A filled button is ink on paper — near-black on warm white.
  Anything that would have been the "brand colour" is instead the ink itself.
- The **Mastery level** ramps are the only decorative colour in the product, and they are not
  decorative: they carry the reader's progress.
- Two exceptions, and only two: the **language hues** on the Library's vignettes, and the **red**
  reserved for irreversible actions and errors. Both are explained in §2.

## 2. Colour

### 2.1 The three themes

An **App theme** is one of three (ADR-0036). Each is a paper and an ink:

| Theme | Paper (background) | Surface (cards, sheets, panels) | Ink | Muted |
| ----- | ------------------ | ------------------------------- | --- | ----- |
| Light — paper | `#FAF7F2` | `#F3EEE6` | `#1C1A17` | `#6B6357` |
| Dark — warm night | `#15130F` | `#1F1C17` | `#E8E2D8` | `#9A9083` |
| Sepia — rag paper | `#F6ECD8` | `#EFE3C9` | `#3B2F1E` | `#6B5B41` |

The separator between surfaces is `#D6CCBC` on Light, `#3A342B` on Dark and `#D8C7A6` on Sepia.

Ink on its own paper measures 16.2:1 (Light), 14.4:1 (Dark) and 11.1:1 (Sepia) — far above AA,
which is what makes the text calm: there is no contrast to fight.

**System, Light, Dark, Sepia** is what the reader is offered. System resolves to Light or Dark
and never to Sepia, because no operating system has a sepia state.

### 2.2 The mastery ramps

One ramp per theme, because a single table cannot serve both backgrounds (§ADR-0036). The hues
keep their meanings; their lightness is chosen per paper. The figure after each token is its
measured ratio against that theme's paper.

| Level | Meaning | Light | Sepia | Dark |
| ----- | ------- | ----- | ----- | ---- |
| 0 | unknown | `#09347C` · 10.9:1 | `#092D6B` · 11.2:1 | `#2B7FFF` · 5.0:1 |
| 1 | recognized | `#8A6D00` · 4.6:1 | `#826600` · 4.7:1 | `#E0AB00` · 8.8:1 |
| 2 | familiar | `#941818` · 8.2:1 | `#871616` · 8.3:1 | `#FF6D60` · 6.7:1 |
| 3 | learned | `#006B3C` · 6.2:1 | `#006538` · 6.2:1 | `#73E19A` · 11.5:1 |
| 4 | known | normal text | normal text | normal text |

In the **Default ramp**, any two **coloured** levels must also clear a minimum **against each
other**, not only the neighbours of the scale, because a page puts any two words side by side. The
bar is **1.25:1**; the measured pairs are:

| Pair | Light | Sepia | Dark |
| ---- | ----- | ----- | ---- |
| unknown / recognized | 2.38:1 | 2.40:1 | 1.79:1 |
| unknown / familiar | 1.33:1 | 1.35:1 | 1.36:1 |
| unknown / learned | 1.76:1 | 1.81:1 | 2.32:1 |
| recognized / familiar | 1.78:1 | 1.78:1 | 1.32:1 |
| recognized / learned | 1.35:1 | 1.32:1 | 1.30:1 |
| familiar / learned | 1.32:1 | 1.34:1 | 1.71:1 |

The two middle hues sit at the ends of their families so the pairs read: `recognized` is gold,
`familiar` is red. The tone alternates rather than climbing — unknown and familiar sit dark,
recognized and learned light — so the step between levels is a step in tone, not only in hue.
Unknown is blue, recognized gold, familiar red and learned green: four hue families the reader can
name. Sepia keeps its own four tokens rather than borrowing Light's: its warmer ink leaves less room
between the paper and normal text, so this ramp is the tightest of the three.

**The rule that is not negotiable for the ramps Lekto ships**: a coloured word is 18 sp of running
text, so its bar is **4.5:1 against its own paper**, measured, not estimated. The palette as first
delivered fails it — the yellow was 1.5:1, the orange and green 2.3:1 — and that is a defect, not a
style. Level 4 carries no colour because "known" is normal text, and the absence is the reward.

**The reader's own palette is exempt** (ADR-0068). A reader may replace any of the four coloured
levels, paper by paper, and those choices are theirs: the app measures nothing, warns about nothing,
shows no ratio and blocks nothing. What the measurements still promise is the **Default ramp**, and a
reader who changes nothing sees it. The single underline is what survives every choice — it still
carries "this is a word you are learning" to a reader who cannot read the hue — and level 4 stays
colourless, so no page can lose the calm of its known words.

**The feedback washes sit under a coloured word too.** A press, a hover and the selected word all
paint the paper's ink behind the text, so the hue is measured again on the composite rather than on
the bare paper. Over the three washes the worst case is Dark's `unknown` at **3.1:1** (the selected
18 %), and every other level clears 3.5:1; the full composite is in §8. That floor is the one §2.3
already set for a tinted word: a wash may soften the hue, but it may not swallow it.

Colouring is applied to the **letters**, with the **single underline** the reader already renders
for every highlighted level. The underline is what carries "this is a word you are learning" to a
reader who cannot read the hue; a different shape per level would need a custom `TextDecoration`
renderer Compose does not offer. A **background wash** behind the word was prototyped
(`traitements.png`) and rejected: it turns a page into an annotated workbook after three hundred
pages. It remains the documented fallback if the four levels ever prove too close in hue — both
ramps live in one file, so switching is a local change.

### 2.3 The selected word

The word under the finger takes a **state layer**, not a ripple: a 140 ms wash of the theme's ink
plus a 2 dp ring, so the tap lands on a word rather than a rectangle. Once its lookup is open it
keeps a wash of the ink at **14 % on Light, 15 % on Sepia and 18 % on Dark** — not a colour of its
own: nothing new enters the screen, and the level's colour still reads through. 24 % is the ceiling
at which the level stops reading through. The ring is what says the target is the word, not the
line; the wash is the same ink the rest of the app uses for a press.

Measured over the selected wash, the three composites are **`#DBD8D3`** on Light (14 %),
**`#DAD0BC`** on Sepia (15 %) and **`#3B3833`** on Dark (18 %). The interface ink keeps **12.2:1**,
**8.5:1** and **9.0:1**; the weakest mastery hue is Dark's `unknown` at **3.1:1**, and no wash
reaches the 24 % ceiling. These are the measurements that justify the shares.

### 2.4 The two exceptions

- **Language hues** — the Library's vignette is filled with a muted, earthy hue standing for the
  book's **Reading language**: `#4C6B8A` (en), `#8A5A44` (fr), `#9A7B33` (es), `#5F7A5A` (de),
  `#7A5F7A` (it). On Dark they are lightened by a third. They are **decoration**: the two-letter
  code printed inside the vignette is the signal, so a reader who cannot tell the hues apart
  loses nothing. The code takes whichever ink is more legible on the hue — white on the daylight
  palette, the theme's ink on the lifted night palette. The same hues fill the **catalogue plate**
  (§7.9), there with the entry's title set inside them: composed over the paper at 24 % on Light
  and Sepia and 34 % on Dark, with the spine at 80 % and 62 % on Dark so the tint never glows on
  the night paper. It is the same exception, carried one step further — the hue still stands for
  the book's language and the code still carries the fact.
- **Red** — `#B3261E` on Light and Sepia, lightened to `#F2B8B5` on Dark, and only for
  irreversible actions (delete an entry, disconnect a server, remove a key) and for failure text
  the app names in place. A snackbar carries its failure on the inverse surface instead (§8). A
  destructive confirmation may fill its confirm button with the red, and only there: the act it
  performs is the one that cannot be undone. Red never appears as decoration, and never as a
  warning about something reversible: that is what muted ink and clear words are for.

## 3. Typography

Two voices, and they never swap roles.

- **Reading** — the book's text. The platform's serif by default, or its sans, chosen by the
  reader, at a size, leading and margin the reader controls. The page is set justified, as a
  printed book is: every wrapped line runs to the right margin, while a paragraph's last line —
  and the page's bottom line, where a page is cut mid-paragraph — keeps its ragged end; a heading
  stays at the start edge. Alignment is fixed typography, not a **Reading preference**
  (ADR-0035) — it moves no glyph, so it changes no page break — and the app never overrides the
  preference.
- **Interface** — everything the app says. The platform's sans-serif. No bundled font: a shipped
  face is a new artefact with its own licence notice, and it buys what the platform already gives.

One deliberate borrowing: a **screen title** is set in the reading serif — "Library",
"Vocabulary", "Settings", and the word or phrase at the top of the lookup panel. The app's own headings
sound like a book's headings. The **Resume block**'s snippet borrows it too, because that line is the
page the reader is about to read. Every other piece of interface text is sans.

**Copy says what the reader can do, not how the app works.** Every sentence in the
interface must change what the reader can do or decide; if it only describes the
system, cut it. In particular: no implementation narration ("loaded the first time
you translate, released when you leave the book"), no privacy or platform aside
("nothing leaves the phone", "on this device", "outside the vault"), no restating
what the screen already shows ("one engine answers at a time"), and no prompt or
instruction disclosure ("what's sent?"). A setting may state what it costs or needs —
a size, a download, a memory floor — because that changes the reader's choice; it may
not explain the mechanism behind it. One rationale is allowed, because it explains
what the reader sees: the offline phrase panel shows the whole sentence it translated
with the selected part in bold, and may say in one quiet sentence why (§7.3). The raw
prompt, the request's shape and any privacy narration stay out.

The scale actually used, and nothing else:

| Role | Face | Size | Weight |
| ---- | ---- | ---- | ------ |
| Screen title | serif | 26 sp | bold |
| Section or panel title | serif | 19–24 sp | bold |
| A vocabulary word | serif | 18 sp | bold |
| The lookup panel's sentence | serif | 17 sp | normal, selection bold |
| Resume snippet | serif | 15 sp | normal |
| Resume line | sans | 13 sp | normal |
| Row title | sans | 15–16 sp | medium |
| Body, panels | sans | 13–15 sp | normal |
| Value under a row title | sans | 12 sp | normal |
| Field label, group label | sans | 11 sp | normal, muted |
| Navigation label | sans | 11 sp | medium when current |

## 4. Shape, elevation and spacing

- **Radii**: 8 dp for controls (buttons, chips, fields, vignettes), 12 dp for surfaces (cards,
  panels, sections), 16 dp for anything that is a dialogue, and the app mark's tile at 22 % of
  its size. A panel anchored to a screen edge is square: it joins the edge rather than floating
  above it, and the lookup sheet is square like the **Aa** panel (§7.3).
- **No shadow at rest.** A card is separated by a surface tone and a hairline border; a panel by a
  surface tone and a 1 dp rule. Material's ambient elevation, and the tonal lift that comes with
  it, is what makes an app look like a template. A card or a filled control carries a
  **transient** shadow only while the finger is on it — `0 6dp 16dp` at 10 % ink — and a sheet
  carries one only while it is dragged; nothing keeps a shadow once the touch ends (§8).
- **Spacing** is 4 dp based: 4 inside a label pair, 6–8 between related lines, 12–14 between rows,
  16–20 inside a panel, 20–24 at a screen's edges, 24–48 between a screen's blocks.
- **Touch targets** are at least 48 × 48 dp on Android, which is why a list row or a card is never
  shorter than 48 dp even when its content is two lines of small text.

## 5. Icons

- The set is **Lucide geometry**: a 24-unit grid, a 2-unit stroke, round caps and joins. It is
  generated once, committed as `ImageVector` Kotlin, and carries no runtime dependency — the
  reasoning and the alternatives are in `docs/research/icones-compose.md`.
- **The set is fifteen icons**: `book-open`, `book-plus`, `bookmark`, `settings`, `search`,
  `import`, `arrow-left`, `volume-2`, `a-large-small`, `x`, `trash`, `chevron-left`,
  `chevron-right`, `info`, `check`.
  `tools/icons/fetch.sh` fetches them at the pinned Lucide tag and regenerates the Kotlin; the
  generated files are never edited by hand. Their ISC and Feather/MIT notices live in
  `THIRD-PARTY-NOTICES.md` at the root, and the app names them in **Attribution**, reached from
  Languages — the same screen that carries the mark's font licence.
- **A navigation icon must be recognisable at 24 dp**, which is not the same as being handsome in
  a catalogue. `library` reads as a barcode and is not used; `book-open` is. `notebook-pen` reads
  as a scribble; `bookmark` is. An icon that only works large belongs in a sheet, not in the bar.
- `arrow-left` must mirror in right-to-left layouts; the generator must set `autoMirror` and the
  regeneration script must keep it.
- **The launcher mark is the letter**: the `L` of the reading serif, and it is the
  whole mark. There is no page beside it and no tile behind it — the ground is the theme's paper —
  so the icon, the launch screen and the guide's tab all show the same drawing.
- **The letter carries the four Mastery level colours that have one**, and the letter's ink for
  level 4. "Known" is the absence of colour (§2.2), so the mark shows what is still being learned
  and never invents a fifth hue: the cap is level 0, the shaft carries levels 1 to 3, and the foot
  is the letter's ink. The three shaft bands cover **the same area of the shaft**, measured on the
  outline rather than estimated — which is why the thirds differ by a few tenths, the shaft is not a
  rectangle. The colour stops at the foot's shoulder, `y = 63.38`: no cut crosses the arm, because a
  boundary there would leave a stray wedge of one colour at its end.
- **The letter wears a rim of its own paper.** The same outline, stroked 2 units and drawn under the
  glyph, so 1 unit shows outside. On the Light paper — the launcher's ground — the rim is the paper
  itself and draws nothing. On the Dark paper it is the letter's edge: without it the foot, which is
  the letter's ink, would be ink on ink at 1.07:1. That is what lets the launch screen keep the
  foreground alone (§7.7).
- **The mark is fixed, not themed.** A launcher knows nothing about the App theme, so the letter
  sits on the Light paper with the Light ramp (ADR-0036). This is the one place where the
  **Mastery level** colours are decoration rather than meaning, and they are what makes the mark
  Lekto's rather than any app's letter.
- **Below 32 px the letter is one ink.** Four bands in a 16 px taskbar frame are a smear; the colour
  is the identity where the size can carry it, and the letter alone where it cannot.
- **The letter is an outline, not a font.** It is the `L` of **Noto Serif Bold 2.015** — the platform
  serif Android renders for `FontFamily.Serif`, so the "reading serif" is what the mark carries —
  taken once from the glyph and mapped to a 50-unit cap height, its corners inside the 66 dp safe
  circle. A rendered `Text` would follow the machine's fonts and could not be pinned by a golden; an
  outline can. The licence is SIL OFL 1.1, with its notice in `THIRD-PARTY-NOTICES.md`.
- **One source, generated outputs.** `tools/icons/mark/` holds two SVGs — `mark.svg`, the letter with
  its paper rim and its four bands, and `letter.svg`, the same letter in one ink. `tools/icons/mark.sh`
  writes the adaptive icon's layers, the launch mark (the foreground itself) and the guide's favicon,
  and `:app:renderAppIcon` renders the desktop PNG, ICO and ICNS from them. Everything is committed,
  so a change to the mark is a reviewable diff and no build step depends on the script having run. A
  generated file is never edited by hand.

## 6. Shell and navigation

Four sections:

| Section | What it is for | Icon |
| ------- | -------------- | ---- |
| **Library** | the books, progress, search, filter, import | `book-open` |
| **Catalogue** | the public-domain books Lekto offers: search, language filter, download | `book-plus` |
| **Vocabulary** | the words the reader saved | `bookmark` |
| **Settings** | everything else: appearance, languages, provider, vault | `settings` |

- **The current section is a pill.** On a phone the bottom bar carries a 64 × 32 wash of the theme's
  ink under the current item, sliding to it over 320 ms; the icon lifts by 1 dp and scales to 1.04
  as it becomes current. The desktop rail keeps its selected ink rather than a pill, and both shapes
  answer a press with the same wash (§8).
- **Import is not a section.** It is the Library's action, a compact outlined button beside the
  title, and a filled button in the empty state. A tab that opens a file picker is not a place. The
  **Catalogue** is a section for the opposite reason: it holds books of its own, the reader
  browses and searches them, and it keeps its own view state — a place, where Import is an action
  (ADR-0057).
- **The reader leaves the shell** and is full-screen. Its chrome is two bands, 48 dp and 64 dp,
  always visible: there is no "just the content" mode.
- **A bar's controls reach the window's edge.** The reader's top band and every sub-screen header
  inset what sits at the edge by `BarInset` (4 dp), Material's app-bar inset, while the screen's
  text and rows keep `ScreenEdge` (24 dp). A header's outlined action is the exception: it takes
  `ScreenEdge`, because a bordered button at 4 dp from the window reads as glued to it. The
  reader's bottom band keeps the content margin, so its chevrons stay where they were.
- **Languages and Appearance are entries inside Settings**, not sections (ADR-0034, ADR-0036).
- **The back stack is real**, and Android's back button walks it. Opening a section or
  a screen pushes it, and Back drops it: back from Settings returns to the section it came from, and
  a bar item already behind the current place unwinds to it rather than stacking a second copy.
  Tapping the section the reader is already in — marked current while one of its own screens is open
  — returns to that section's first screen. Back from the Library is the platform's, and leaves the
  app. A screen with something open over it — the reader's lookup and **Aa** panels — closes that
  first, as the chapter list does on Back before the shell sees it (ADR-0037). The reader's settings
  link leaves the book rather than keeping it behind, so Back from Settings lands on the shelf: a
  book kept behind the link would reopen where it was opened, not where the reader had got to.
- **Desktop**: the same four sections become a fixed left column. In the reader, the right side is
  a **context column** — the chapter list when nothing is touched, the word when something is. It
  is reserved rather than overlaid, so the page never moves. It is about **320 dp** wide, a surface
  parted from the page by a 1 dp rule; a book with no chapter list says so in it rather than
  leaving it blank. Below roughly **1100 dp** the column has no room and the reader falls back to
  the phone's bottom sheet.

## 7. Screen anatomy

Each screen below is one row of what it shows, and one note on what it must not do.

### 7.1 Library

`Library` (serif) · `Import` (compact outlined button) · `Search` · filter chips · cards · bottom navigation.

A card is a **plate** (56 × 76) — the book's **Cover** when it has one, its language vignette
otherwise — the title, a line of `Author · 28 %`, a **3 dp progress rule** and a trailing
`chevron-right`. It sits on the surface tone at 12 dp with a **hairline**; the plates are no longer
columns, so no divider saws between two books. On a phone the shelf is a single column; on a wider
window it is an adaptive grid of at least 300 dp per card, and the **Resume block** and the group
headings span it. **Covers are shown.** An EPUB's cover image is extracted at import and kept as a
**Derived asset** — device-local and never synced — and the card paints it in the plate; a book
without one is never a hole. **The typographic vignette stays the mandatory fallback**: a TXT never
carries art, and an EPUB whose cover is undeclared, SVG or corrupt keeps its language plaque. The
file name is not on the card: it survives in import errors and the delete confirmation, where it
identifies a file rather than a book.

An EPUB's **Author** is read at import from its package document — the book's creator,
never an editor or illustrator, and never the `file-as` sort key — and travels on the
book's record beside the title, so a surface can name it without re-opening the
original. The card's line leads with it: `Author · 28 %`. A TXT has no author, and
neither does a book that names none, so its line is the state alone (`28 %`), with
no leading separator and no placeholder word. The format is where a file came from,
not what a reader chooses a book by, so it leaves the card.

The **Sample book** leads the shelf while it exists: one card above the vault's books, the same
plate with the language vignette and a small outlined `Sample` mark beside its title, and never
more than one. It is a **Derived asset** beside the vault, not a book in it, so it is in no count,
export or sync. Opening it is a normal reading session; the search and the filter narrow the
vault's books under it and never hide it. A thumb swipes it and a pointer gets its trash, exactly
like a book's card; both only ask. The confirmation says its files go and the reader's own books
and words stay, and once removed it never returns, whatever a later build ships.

A book is deleted **from its card or from its block**, and never from a red word that sits on every
book. On a touch screen a swipe from the trailing edge uncovers `Delete`; with a mouse, the card's
wash and a trash appear when it is hovered, and a drag does nothing — the gesture is the thumb's
idiom, not the pointer's. The **Resume block** deletes the same way: a thumb swipes it, and a mouse
gets the block's trash in its corner on hover, because a pointer has no swipe. Neither path deletes
anything by itself: both open the confirmation (§8), because there is no undo. The card exposes
the same action to a screen reader as an accessibility action, and the block's trash is its own
labelled control.

**Reading progress** is where the reader is now, not the furthest point reached: the share of the
book's rendered text before the **Reading position**, rounded down, so a book on its last page
reads just under 100 %. The number and the rule carry the same whole percentage. An **Unread**
book — no Reading position, and not **Finished** — reads `Author · Not started` (or `Not started`
alone), with no rule; an **In progress** book whose text has not been measured yet reads
`Author · …` (or `…`), also without a rule. A **Finished** book reads `Author · Finished` (or
`Finished`) with a check and carries **no progress rule**: the
declaration is not a percentage, and a book read to the end may have been reread or skipped
(ADR-0038).

The Library can also name the **Chapter** a Reading position sits in, using the same words as the
reader's chapter list (ADR-0039). It derives the name from the chapter list cached beside the
parsed text (ADR-0037) through a small index of chapter starts (ADR-0043), so it names a chapter
without opening the book. A book whose chapter list is not cached yet, that sits before its first
chapter, or that has only one chapter names none (#260).

The **Resume snippet** is the first **Paragraph** at or after the **Reading position**, captured
when the position is saved. It is a **Derived asset** beside the parsed text: every device derives
it from the same book and offset, so it never enters the **Vault**, never syncs, and deleting a
book removes it with the text. A heading, a list item or a picture is never the snippet — a
heading alone does not say where the reader was — and a blank block is skipped for the next
paragraph. A position past the last paragraph, or an empty text, stores none. Any surface shows
the line only while a snippet exists.

The `Search` field sits under the title, always visible, and hides while the vault holds no book.
It matches the title alone — a case- and accent-insensitive substring of the trimmed query —
because a book found by a string its card does not show, its file name or its language, reads as a
mistake (#173). An empty query leaves the list exactly as it is. A non-empty query flattens it: no
**Resume block** and no group heading, every match by title. The query is **view state** too: it is
cleared on leaving the Library, survives backgrounding, and never reaches the **Vault**.

Under `Search` sits one row of filter chips once the vault has a book: `Unread`, `In progress`,
`Finished`. They are **multi-select**, and the Library opens with **Unread and In progress**
selected: the shelf shows what is still to read, not the books already finished. Tapping
`Finished` adds finished books; all three selected is the whole library. The last selected chip
cannot be turned off. The row scrolls horizontally when a translation overflows it, and it carries
no counts. The filter is **view state**: it survives leaving the Library and coming back, and
resets to Unread and In progress when the app restarts. It is never written to the **Vault**.

The most recently read unfinished book leads in a **Resume block**, under the search and the
filter chips because it obeys them. One card on the theme's surface tone holds it: the cover in its
own ratio, never cropped, with the language plaque as the fallback where a book has none; the title,
then the **Author** — the author's line is absent when the book names none; `Chapter N · 28 %`, with
the card's own 3 dp rule under it at the width of the text column, the number and the rule stating the
same percentage; a filled `Resume`, the only filled control on the screen; a hairline; then the first
**Paragraph** at the saved position in the reading serif, roman and unquoted, on two lines — not a
citation, but the page the reader is about to read. Each missing piece drops on its own: no snippet
ends the card at its button, no chapter leaves `28 %`, no cover keeps the plaque. A shelf with no
unfinished book carrying a reading position has no block, and the shelf is exactly what it was. The
facts and the action are one accessible item — it announces the title, the author, the chapter and
the percentage, and `Resume` is its action — and the block is absent while a query is non-empty and
when the filter excludes `In progress`.

After the block come the remaining recently read unfinished books under `In progress`, most recent
first, then `Other books`, every other listed book by title. `Continue reading` is no heading any
more: the block says it. Both headings are the serif section title, and the gap between the groups
is wider than between two cards, so the shelf says where "read recently" ends. A shelf with no
reading history is one list by title, and carries neither heading. A finished book is never the
block or in the leading group, even if it was the last book read, because that group is for books
the reader can continue (ADR-0038). The leading group is hidden when it is empty. A query narrows
the shelf in one more step, not instead of the filter: the two apply together, so a book the filter
hides stays hidden by a query that matches it, and `Show all books` clears both (#173, #200).

**States**: the shelf has one card per vault book and, while it exists, the **Sample book** above
them. A vault with no book but a sample says what to do in one sentence and leads with the sample
card; `Import` stays the header's outlined button, because there is a shelf to add to, so the action
is not repeated. A shelf with no card at all is the empty state: it says what to do and carries its
one filled action. A materialisation that failed leaves that empty state under one line saying what
could not be written, never a card pointing at files that are not there. A Library whose filter
matches nothing says why — "All your books are finished." with `Show all books`, or "No books in
this state." with the same action — and a search with no match names the query back and offers to
clear it or show all books. Those ways out are outlined buttons, not bare words. The header's
Import and the Languages header's **Reload list** draw a 36 dp frame inside the 48 dp target, so
they sit beside the 26 sp title without raising the bar or shrinking the thumb's floor. Loading
shows **skeleton cards**, never the empty message; a failed import is a snackbar at the foot of the
screen, with a dismissal and no inline block (§8, ADR-0059).

### 7.2 Reader

`arrow-left` · book title · `Aa` | the page | `‹` · position · `›`.

The chevrons turn the page. On a touch screen a horizontal swipe turns it too — leftward for
the next page, rightward for the previous. The page has no tap zones: a tap on a word is the
lookup, and a tap anywhere else does nothing, so reaching for the text never turns a page by
accident. The bands never hide; there is no "just the content" mode. A chevron disabled at a
bound stays visible but faded, and the next chevron stays live on the last page, where it raises
the end of the book. A long press on a word selects a phrase (§7.3).

The position reads the current chapter's
title above the **Reading progress** — `XI` over `46%` — so it uses the same words as the chapter
list (ADR-0039), and measures the book rather than the screen (ADR-0040). The two lines are centred in the band; the title takes one line and ellipsises.
Before the first chapter, and in a book with one chapter, the progress line stands alone and no
chapter is current.

Both bands inset their controls by 4 dp — Material's app-bar inset, not the screen's 24 dp
edge — so the back arrow and the **Aa** control sit near the window's edge instead of floating
inward. The bottom band keeps the content margin, so the two chevrons stay where they
were. Each control keeps its 48 × 48 dp target (§9).

Tapping the position opens the chapter list, which is why the position is a control rather than a
label. A book with one chapter has no list, so its position stays a label (ADR-0037).

The `←` and `→` keys turn the page on a keyboard, through the same two calls the chevrons make.
They stand down while a panel or the end state is open, so the keys stay theirs.

The chapter list is a bottom sheet over the page on a phone, up to about 60 % of the height, and
the reserved context column on desktop (§6). It keeps the book's hierarchy, highlights the current
chapter and scrolls it into view. It closes on a choice, a tap outside, its Close action, or Back.
It rises over 380 ms and leaves over 240 ms, and returns focus to the control that opened it (§8).
The lookup panel and the chapter list are never open together. In the column the list is always
there, so the position is a label — except while a word or phrase is shown, when tapping it returns
the column to the list rather than making the reader close the word first. A column choice jumps
exactly as a sheet choice does; a book with no list reads `This book has no chapter list.` there.

Chapters start on a new page. A jump moves the **Reading position** to the chapter's first block
at once, and the reader measures that chapter only. The position reads the chapter's own title
over the **Reading progress** — no page count, which would measure the screen and the font rather
than the book (ADR-0040).

The **`Aa` panel** sits under the bottom band, in the column: opening it lifts the band and
clips the visible part of the page, so the text is never covered. The page keeps its
pagination — the words and the **Reading progress** do not move — and is whole again as soon as the
panel closes. It is a square panel of printed-form rows (`Text face`, `Text size`, `Margins`:
`Serif`/`Sans-serif`, `Narrow`/`Comfortable`/`Wide`) whose values are chips. An unselected chip carries the paper behind it, so it reads as a field on the panel
rather than a hole in it. The panel sets the face, the size and the margins, and previews live:
there is no button to confirm a reading preference. The App theme is **not** here — it recolours
the app, not the book, and it lives in Settings ▸ Appearance (ADR-0035, ADR-0036).

**The end of the book** is a full-screen reader state, not a page. The next chevron, or a
leftward swipe, on the last page raises it; reaching the last page does not. Reaching the panel never declares the book
finished by itself. `THE END` is set in the interface's small caps, the book's title in the
reading serif, then `Mark as finished` as the filled action and `Back to Library` as the text
action. Declaring finished keeps the panel open: the check and the word `Finished` appear, the
primary action becomes `Back to Library`, and `Mark as unfinished` takes the text action. Marking
never moves the reading position. The state hides the reader's chrome; system back closes it and
returns to the last page, and `Back to Library` leaves for the Library. Reopening a finished book
opens at the saved position, not on this state.

The state also reports what the book gave the reader: `18 words from this book`, then `5 now
known`, then the text action `See the words`, which opens the **Vocabulary** narrowed to that
book. A book with no saved word draws neither line nor action — never `0 words` — and that is
also what a book read before words remembered their books says. The two numbers are read from
the vocabulary, so deleting the book leaves them untouched; `See the words` leaves the book for
the list, and Back from there lands on the **Library**.

### 7.3 The lookup panel

Raised from the bottom over the reader, never above ~60 % of the height and only as tall as its
content needs — a one-sense word opens much shorter, a long answer rises to the cap and scrolls
inside its body — the page still visible and the touched word still washed above it. The page
**lifts** under the sheet by just enough to clear the word: it is not repaginated, so the page and
the **Reading progress** do not move, and the top of the page is clipped for as long as the sheet is
open — a transient state, not a new page. A panel, not an outlined card: square where it joins the
bottom edge like the **Aa** panel, the surface tone and a hairline inset to the content, and a drag
handle marks where it was raised from — dragging it down closes the sheet, the gesture the handle
promises. It rises over 380 ms and leaves over 240 ms, the timer its unmount waits for; focus moves
into it and returns to the word that opened it. On desktop it is the context column instead, and
closing the word returns the column to the chapter list. There the footer's state line stands above its chips rather than beside them: five
chips leave no room for it in the column. A footer that also carries `Send to Anki` stands the state line above its chips on a phone too, so
the receipt keeps its width; the action trails the chips and wraps under them at the trailing edge when its frame cannot fit beside them.

A **word**: the word in the serif, the **Lemma** it resolved to when the touched form is an
inflection, its parts of speech and pronunciation, the speaker and the close action; then the
senses with their translation; then the external references as a muted line at the end of that same
scroll. The level selector is the only thing pinned below it. The header, the senses and the
references share one scroll, so a short screen never pushes the pinned level past the sheet's edge,
and a wrapped reference line can never take height from the definition at rest.

**There is no Save button.** The level (`Mastery`) *is* the save: one tap on a level chip stores the word at
that level, which is one gesture for one intention. Every chip is filled with its level's colour and
carries its number. The footer **states a fact or a suggestion, never an intention**: a word that is not
saved reads `Not saved` in the muted ink, or `Likely Recognized` in the muted ink when the derived level
suggests one; a saved word reads `Saved · Recognized` in the ink, and its chip adds an ink ring. A
suggestion rings no chip, so the numbers never need a legend and a suggestion never reads as a fact. A
refused write reads `Couldn't save` in the muted ink and the word stays unsaved — there is no toast and no
undo; a wrong tap is corrected by tapping the right chip, and the line always states the current fact.

**A saved word also offers `Send to Anki`** (ADR-0054; ADR-0059): the Vocabulary panel's compact
outlined button, at the trailing edge of the level chips row — wrapped under the chips at that same
edge when five 48 dp chips leave too little of a phone for the frame — and never filled, because the
level chip is the save and sending is a second, deliberate tap. It keeps its place and greys while a
send is in flight. It is absent until the platform bridge can reach Anki — AnkiDroid installed with
its API on, or AnkiConnect answering on the desktop — and it follows each platform's availability
rule (§7.6). The Vocabulary panel names the target **Deck** under its outlined action, while the
reader's footer keeps to the action the plate draws. A send leaves one transient line inside the
panel — `Added to Anki`, `Already in this deck`, the recognition fallback when the word has no
context, the card that stayed active when suspension failed, or a failure the app wrote — and the
one live region speaks the same sentence. That line outlives the action: a failure that takes the
actions back still says why for the word it was about, until another word is opened. There is no
toast, no dialog and no undo.

A **phrase** is the word panel's sibling on the same shell: the phrase in the serif with
the close icon, then the engine line and the answer in the body size, with no label
between them. The offline engine translates the **Containing sentence**, so its header
shows that sentence, quoted in the panel's smaller normal-weight serif, with only the
selected part in bold; a quiet action below it may explain why in one sentence — a word's
meaning depends on its context. A sentence that is blank or no longer than the selection
keeps the phrase header. A provider keeps the phrase and offers no explanation. The panel
names the engine by name only — `Offline translator` or the provider's — with no "on this
device" clause, no raw prompt and no request disclosure (§3, Copy).
**Without an engine**, the sheet says that a phrase needs one while a word has its offline
dictionary, offers the settings link, the provider when one is configured, and keeps the
**Translation shortcut**, which needs nothing configured. While the offline model loads,
the panel says `Loading the model…` and offers `Cancel`; a cancelled answer leaves
`Translation stopped.` with the engine named and no half-answer, and the next selection
starts cleanly. The body scrolls under the sheet's cap, so a long phrase or a long
translation never clips or pushes the shortcut past the edge. A failure is a sentence in
the panel; the reading session is never interrupted.

There are **no dictionary tabs**. The app has one offline dictionary and four external references
that leave the app; presenting them as tabs would promise a symmetry that does not exist.

**States**: a missing dictionary still allows the save, and says so
(`The offline dictionary isn't installed yet.`) while offering `Install the offline dictionary`, which
leaves the book for Settings ▸ Languages; a phrase with no engine
explains that a phrase needs an engine while a word does not, and offers the settings
link, the provider when one is configured, and the **Translation shortcut**; a failure
is a sentence inside the panel, never a dialogue over the reader.

### 7.4 Vocabulary

`Vocabulary` (serif) · `128 words` · `Search` · level filters · rows · bottom navigation.

The **count** sits beside the title in the muted ink and counts the vocabulary, not the rows a
search or a level narrowed the list to.

The list opens on the words the reader last touched: its order is recently modified, read from
each word's record, and it is frozen while the screen is open, so changing a level never reorders
the rows under the reader. Leaving and returning sorts again.

**A book's words.** `See the words` on a book's end state opens the list with a chip carrying the
book's title before the level filters, and the rows narrowed to the words whose history names that
book. The chip exists only while the list was reached from a book, and tapping it widens the list
again; its narrowing is view state, never a **Vault** record, and the count beside the title stays
the whole vocabulary.

A row is the **word in the serif** — it is the word as the book printed it — then its colour-dotted
level and name, its translation, and the sentence it came from in the muted ink; a hairline parts
two rows. The row's one tap opens the word's **level sheet** (#178): the word, the same translation
and sentence the row shows, and the five levels by number with the current one named and ringed. One
tap on a level writes it and closes nothing — the marker moves, the row behind changes, and a level
the active filter excludes simply leaves the list, which is the confirmation. The sheet carries no
dictionary senses, no pronunciation and no references: a saved word already holds what it needs, so
opening it never asks for a **Dictionary pack**.

**Desktop**: at 1100 dp and above the word takes the same reserved right-hand column the reader shows
its lookup in (§6), with the level stacked above its chips because the column has no room for both
on one line; idle, the column says what it is for. Below that, the panel is the phone's sheet raised
from the bottom edge. The column is reserved rather than overlaid, so opening a word never narrows
the list under the reader's eye.

**Delete never sits on the row as a red word.** A row deletes the way a Library card does (§7.1): a
swipe from the trailing edge on a touch screen, and a muted-ink trash on the row's first line when a
mouse hovers it. Neither path deletes anything: both open the one confirmation, and red belongs to
the act, not to the row — the plate a swipe uncovers and the dialogue's confirm (§2.4). A list with
no undo does not get to delete on a mis-tap (§8).

**Empty and no-results are different states.** One says how words arrive (`No words saved yet` and
`Tap a word while reading, and it lands here.`); the other names the search (`No words match
"princesse".`), says what it covered and offers `Clear search`.

The filters are the **Aa** panel's own chips (§7.2) — `All levels`, then the five levels by name,
each carrying its level's dot, and the current filter is the theme's ink behind its name. On a touch
screen the row is one line that scrolls, and a partly cut chip is what says so. With a pointer the
chips wrap instead: a mouse cannot drag a row of buttons, and a small chip set reads better whole
than behind a scrollbar.

**A saved word can also go to Anki** (ADR-0054). The row's one tap opens its level sheet, and
the sheet's panel carries the same compact outlined `Send to Anki` button and names the target
**Deck**; the row itself never sends. A long press (420 ms) is the only way into selection, and
it exists only once the platform bridge can reach Anki: the line under the filters says
`Long-press a word to select it.`, and a list without the bridge carries neither the hint nor
the gesture. On Android that follows AnkiDroid as it is removed or its API is switched off;
on desktop it stays until a send meets a closed Anki, which takes it back with the other
Anki affordances.

Selection replaces the title with its own bar: `n selected`, the way out, and **Send (n)**,
which is disabled at zero rather than hidden so the controls never jump under the finger.
`Select all` is an outlined button above the search and takes exactly the rows the search, the
level filter and the book leave — never the whole **Vault**; the count beside it says what it
covers. One tap toggles a row while selecting, and the swipe and hover trash stand down, because
a delete gesture and a picking gesture cannot share a finger. Narrowing the filters drops the
picks and leaves **Send (0)** in place; a query that matches nothing leaves the mode for the
no-match state.

The batch's receipt is a sheet, not a toast: the counts of added, already there and failed, one
line when the **Context** setting had to send a word as recognition because it has no context,
one line when a card the choice did not ask for could not be suspended and stays active, and
every failure named `word — reason` in the error ink. A whole-batch refusal — a denied
permission, an unreachable bridge, an unusable note type — is one line instead of one per
selected word, because the words after it were never tried; a deck that cannot be prepared
fails only the words targeting it and the other decks keep sending. Closing the sheet lands
on the ordinary list, with selection gone; the live region speaks the same counts, or that
one refusal, once.

### 7.5 Settings

An **index**, not a form: a row per area, its name in the title style and its current value under
it in the muted ink — `Appearance · Sepia`, `App language · French`, `Reading languages · English,
Spanish`, `Translation · Offline translator` (or `Your provider`, `Set up`, or `Not available on
this device`), `Vault and sync · Synced 2 minutes ago`, `Anki · Both · Lekto::Français` (or `Anki ·
Both · 2 decks` when the library reads in several languages), then `Attribution` and `About ·
version`. A `chevron-right` closes each row, and a hairline parts two rows of one group, never one
after the last. **Translation is the single door to both engines**: the provider screen is reached
from there, so the index carries no separate **LLM provider** row.

The rows are grouped in the sentence-case labels *Reading*, *Data*, *Application*, in the small
muted style. **Reading** holds what the reader reads with, **Data** what leaves the device, and
**Application** the licences and the build itself. **Anki** sits in **Data**: a send leaves
Lekto for AnkiDroid on Android and AnkiConnect on the desktop (ADR-0054). Its row is always
visible. On Android it is greyed and inert when AnkiDroid is absent or its API is disabled,
and its value names why — `App not available`, `AnkiDroid API disabled` — so the
reader knows what to change instead of only seeing that the row does nothing. On the desktop
it says Anki isn't running or the AnkiConnect add-on isn't installed, and still opens
**Settings → Anki**, whose box explains what to install (§7.6).

The rows carry no control: a value that needs changing is a screen away, which is the whole point
of an index. A row whose screen is not wired in a build says `Not available` rather than naming a
value it does not have, and a row whose state is empty says so — `Reading languages · None yet`
before the first book.

The provider's API key and the WebDAV server are **screens of their own**, not two forms buried
mid-page. Their fields read like a printed form — the label in small muted type, the value under
it, a hairline — rather than a wall of outlined boxes.

The rules for a form: **one filled button per screen** — `Connection` on the provider, `Sync now`
on the vault; everything reversible applies on change, with no confirmation, and something that
costs a network call or writes a secret gets an explicit action; anything irreversible is written
in red. `Connection` is the explicit action for a secret: it tests first and writes only when the
endpoint answered.

### 7.6 Appearance, Mastery colours, App language, Languages, Translation, LLM provider, Vault and sync, Anki, About

- **Appearance** — the four theme entries, each *shown on its own paper*: a 48 × 34 preview with two
  lines of ink, System split down the middle. A theme is chosen by looking at it, and the current one
  carries a check rather than a word. Below the four, the index row **Mastery colours** opens the
  palette editor.
- **Mastery colours** — reached from **Appearance**, and always naming the paper it edits. Above the
  rows, one sample sentence in the **App language**, in a framed block of the paper in effect and at
  the reader's size, painted with all four levels and a normal word — a colour is chosen as a word,
  not as a chip. Then one row per highlighted level, closed at rest: its swatch, its name and number,
  its sample word, and whether the level is the reader's own or on its **Default ramp**. A press opens
  the row in place — one row at a time — to the visual picker, the hex field and `Reset this level`,
  which appears only once the level is the reader's. The two paper-wide actions sit at the foot of
  the form as outlined buttons, the shape the Vault and sync forms already give a secondary act:
  `Same colours on the other papers` copies this paper's choices to the other two, replacing theirs,
  and is disabled while the paper has none; `Reset all` clears the paper. The body keeps a readable
  measure on a wide window instead of stretching a row to the window's edges. The screen shows no
  ratio, warns about nothing and blocks nothing (ADR-0068).
- **App language** — the languages the app ships, by name, the current one checked; the choice
  re-renders the whole interface at once.
- **Languages** — two sections. The **Translation language** is a printed-form row at the top, on its
  own. A small `By language` label then opens the second section with a sentence explaining what the
  two **Derived asset**s do: word difficulty colours each word by how hard it is for the reader's
  level, and the offline dictionary looks words up with no network. The rows follow, one per
  **Reading language**: its name in the body size, its **Reader level** picker, then each
  **Derived asset**'s state in the muted ink with its download as a quiet text action —
  `Download 12 MB` when the manifest names the compressed asset's size, plain `Download` when it
  does not, `Download again`, or `Downloading…` while it runs. The level picker stays on
  the row: the planche's summary must not lose the feature, and it fits one screen's width. It reads
  `Level`, the current band and a chevron, and opens the six bands and **Not set**. A
  corrupt or incompatible asset says so, and reads differently from one never installed. The
  downloads are never full-width filled buttons, **Reload list** is the header's compact outlined
  button, and a failed download is a snackbar at the foot of the screen, named with its language or pair
  (§8, ADR-0059). The attribution link sits at the foot in the muted ink.
- **Sentence translation** — a **segmented control** under the small `Engine` label, with `Offline
  translator` and `Your provider`, then two index rows under the `Configuration` label —
  `Offline translator` and `Your provider` — in the main Settings index's own row style. The
  segments are parted by a 1 dp hairline inside the control's rounded border: the chosen one is
  filled with ink and paper text, an available but unchosen one is bare paper with ink text, and
  an engine that cannot answer is faded to 38 % over a muted surface and takes no press. A
  segment is inert until its engine is usable: offline once a model is installed and the device is
  above the **Memory floor**, the provider once one is configured (a stored key or a complete
  keyless provider). The selected segment is the stored engine only while that engine is usable;
  a stored choice whose engine has gone away leaves both unselected. Deleting the model hands the
  choice to a configured provider; removing the provider hands it to an installed model; when the
  other engine is unavailable the stored choice stays and nothing is selected. Configuring the
  missing engine again enables its segment, and a stored choice that matches it is selected again.
  The rows never select an engine; they configure one. The offline row carries the model's status
  — `Not downloaded`, `Downloading…`, `Checking…`, `Installed`, `Failed`, `Not enough space`,
  `Not available on this device`, or `Update available` — and opens the **Offline model** screen;
  the provider row carries `Anthropic · claude-3` or `Configure a provider` and opens the **LLM
  provider** screen. Both rows stay reachable while their engine is not usable, so the reader can
  set it up from here; only a platform with no offline services makes the offline row inert.
  The **Offline model** screen holds the card and its delete dialog, one tap below Translation.
  The offline card always names the model and its author, its `size · languages · licence` line,
  and one of exactly seven states: `Not downloaded` with `Download 1.26 GB`, `Downloading · 43 %`
  with the bytes written and a progress rule, `Checking the file…` while the download verifies,
  `Installed` with `Delete`, `Download failed.` with `Try again`, `Not enough space.` naming what
  is needed and what is free, and `Unavailable on this device.` naming the 5 GB of memory the
  feature needs. It never says when the model is loaded or released, never mentions a fingerprint,
  and shows the licence even before the download. Below the memory floor the card and the segment
  say so — the segment is disabled and the Settings index reads `Not available on this device`. An
  installed card whose catalogue version has moved adds the quiet line `A newer version is
  available.` and `Download again`, within **Installed** rather than as an eighth state. Deleting
  asks first, and the dialog promises the provider only when one is configured; with no key it
  says the model can be downloaded again. Back returns to **Sentence translation**, whose row carries the
  card's short status rather than the card itself.
  The provider row shows the configured provider and model (`Anthropic · claude-3`) or
  `Configure a provider`, and opens the **LLM provider** screen; Back returns to **Sentence translation**.
- **LLM provider** — provider, key, model, reached from **Sentence translation** rather than from its own
  index row. The key is masked with a reveal, and the screen says where it is stored: the device's
  keychain, never the vault. `Connection` tests it and stores it only when the provider answered;
  a stored key shows masked dots rather than an empty field.
- **Vault and sync** — export and import; then the server, the user, the application
  password, the last run ("Synced 2 minutes ago.") and the actions. `Connection` tests the
  endpoint, stores the password and turns sync on; `Sync now` runs one. The vault is
  **app-private** (ADR-0010): there is no folder to choose, and a "change location" control would
  describe an app that does not exist.
- **Anki** — the card choice a new send creates — **Both**, **Recognition**, **Context** —
  and, read-only, the target deck per **Reading language** (`Lekto::Français`) and the
  `Lekto` note type. The choice applies to new sends; notes already in Anki are never
  updated. The index row is always visible. On Android it is greyed and inert when
  AnkiDroid is absent or its API is disabled, and its value names why — `App not
  available` or `AnkiDroid API disabled`; it follows AnkiDroid as the app or its API
  comes and goes. On the desktop it says `Anki isn't running, or the AnkiConnect add-on
  isn't installed.` and still opens this screen, because the screen is where the reader
  sets Anki up: while Anki cannot be reached, a box above the choices is titled **Anki**,
  says what Anki is (free spaced repetition for cards), and names the platform line —
  `On a computer: Anki + the AnkiConnect add-on (code 2055492159). On Android: AnkiDroid.`
  The box is a surface, not naked text: the paper's background with an outline, rounded
  corners and inner padding. **Anki**, **AnkiConnect**, **AnkiDroid** and the add-on code
  carry bold spans, the two links `Download Anki` and `Install AnkiConnect` stand on one
  compact row and are underlined, and the box's sentences are selectable so the code can
  be copied — while the links stand outside that selection surface, so they keep the hand
  cursor and open on a click. One line a reader who set the add-on's own key needs follows:
  `Lekto doesn't handle AnkiConnect's API key: leave it empty.` The box is gone once Anki
  answers, and nothing in the reader advertises Anki. A probe only raises the desktop
  session, so opening Anki reveals the actions without a flicker; a send that meets a
  closed Anki takes them back — and the box returns — instead of promising an action the
  next send cannot keep. Android's actions fall with AnkiDroid.
- **About** — the version an installed copy reports, the licence it is released under and the
  way to its source. The index's row carries the version, so the reader can read it without
  opening the screen.

### 7.7 Launch

Android 12 and later paints a launch screen before the app runs: the system builds a **starting
window** from the theme the manifest declares, draws the app's icon in it, and only then lets the
first frame through. There is no launch screen to design, only a paper and a mark to get right.

The paper is the **platform's**, not the chosen one. The starting window is built before the process
starts, so it can read the device's light-or-dark setting (`values-v31`, `values-night-v31`) and
nothing else: an app set to Sepia on a light device launches on the Light paper, and Sepia never
appears at launch. From the first frame on, the window and every screen follow the **App theme**
(ADR-0036). That is the honest limit of a window the system owns.

The mark in that window is **the launcher's own layer**. The system masks the outer third of the
canvas on both surfaces, so the launch screen and the icon are the same drawing at the same
proportions — there is nothing to keep in step. The layer's paper rim (§5) is what carries the mark
off the Light paper: on the Dark paper the foot is ink on ink, and the rim is the edge that separates
them. A dark theme that flashes white has a bug, not a style.

The first frame is **the guide** when the device has not seen it and the **Vault** holds no book, and the shell's Library otherwise. The gate reads two local facts, not a network answer: the `guide.json` progress document and the vault's listing, so the decision is made before the first frame and no skeleton stands in front of it. A device that has seen the guide — or that already has a book, even a device upgraded from a build before the guide existed — opens on the shell with the Library's cards in skeleton, never a bare logo: the wait is a local vault read, and a screen shown for 40 ms is a flicker, which reads as slowness. No launch animation, no tagline, no artificial delay.

### 7.8 First launch

The guide is a **first session**, not front matter: four screens the reader walks, then the arrival on the shelf. It is built from the surfaces the product already has — the reader's own page and the reader's own lookup sheet — not from drawings of them, so the demonstration cannot drift the first time either changes. The sample is the build's one **Sample book** (ADR-0005, ADR-0049): a **Derived asset**, never a **Vault** record.

1. **The language.** `Which language would you like to read first?` over one row per language of the embedded roster — its code in the muted ink, its name in the body size, a `chevron-right` — with **no preselection** and no spinner. The list is the roster itself, never a network read, so it is complete on the first frame with no connection; it scrolls at 320 dp, and its supporting line says the app is prepared around the target language and that others can be added later. A row tap *selects*: the chosen row carries an ink rule and a wash, and the screen's one way forward is a filled, full-width button, centred and disabled until that choice, which starts the background download on the spot, announced under the list with its published size and a compact outlined `Stop` (`Resume` after a stop, `Retry` after a failure). `Continue` materialises that language's sample through the **Sample book** seam.
2. **The page, in two beats.** The sample's best paragraph for the band in an embedded page block — the one whose coloured words cover the most distinct **Mastery level**s, so the page can show one word per level — the reader's own word layer, underline and retained layout, inside the guide's frame and without the reader's page turns, **Aa** panel or chapter chrome — with **no colour at all** first — `Here is a page as you are used to reading it.` — then the same paragraph painted from the sample's own band map at **A1**, so the demonstration carries the most colour: `The more you know, the less colour`, with its one line `Lekto colours words according to how well you know your target language.` Four notes follow, one per highlighted **Mastery level**: the level's chip and number, the word, the level's name and the sample's meaning in the reader's **Translation language**, centred between the page and the way forward so the gap above and the gap below them are the same. A level the sample's paragraph does not colour has no note rather than an invented one. This screen promises no gesture; the notes carry the chips as labels, so nothing invites a tap it cannot answer. No download card sits on this screen.
3. **The tap.** The reader's **real** lookup sheet, raised over the same page only when the reader taps a word the sample's glossary answers — the demonstrated word carries the selection wash as the natural target, but any glossed word answers and a tap on empty space does nothing. Its meanings come from the sample's glossary, so it answers before any **Dictionary pack** is installed, and the screen's supporting line promises the vocabulary the save feeds. The header carries the word, its part of speech, its pronunciation and the sentence it was tapped in; the footer is the same `Not saved` / `Saved · <level>` line the reader has. One tap on a level saves that word to the real **Vocabulary** and recolours it on the page at once; level 4 reads as normal ink with no highlight. Closing the sheet writes nothing, and a tap outside it dismisses it through the reader's own outside-tap seam.
4. **Your reading level.** The same embedded page above the six CEFR bands, each with its one line — *Beginner — simple sentences.*, … *Mastery — everything.* — and the chosen one washed with an ink rule. It is the **only** screen that carries the band, and it carries it as the reader's **Reader level**. **A1 is the standing choice from entry**: the page colours at A1, so the selected treatment tells the truth, and `Start reading` writes A1 through the **Languages** surface's own action unless the reader tapped another band, which then becomes the selected and written one. The preview takes whatever the heading, the six bands and the bottom bar leave, so a taller screen shows more of the sample's coloured words, and the action anchors the very bottom in the same place as every other beat's way forward; the whole screen fits one phone without scrolling. `Skip` still writes nothing.
5. **The arrival.** The shell's own shelf, with the sample as its first card and the **Sample** mark, and the first-run sentence above it. The shelf says nothing about the download: its home is the language question, and the **Languages** surface owns its state from then on. Until a **Reader level** exists, the shelf carries `Your reading level is not set yet. Settings ▸ Languages.`; the line goes the moment the level does, from this guide, the Languages surface or a sync.

**`Skip` sits on every screen**, at the trailing edge of the step bar as a link with its underline, and it does not merely close: it lands on the shelf, records the guide as completed, leaves the sample coloured at the default band and the level undeclared. Every screen after the first carries a back chevron at the head of that bar, and a left-to-right swipe or the left arrow does the same; a leftward swipe does nothing, a swipe never advances, and the question — with no previous step — ignores both. On Android the system Back is still `Skip`, on desktop `Escape` is, and the two arrow keys page both directions. The guide opens **once**: a device that has not completed it and whose vault holds no book gets the five screens; a device that has completed it, or that already has a book, gets the `Guide` row in Settings ▸ Application. The document records completion only, so an unfinished guide starts over on the next launch. The Settings row replays from the language question, and the answer replaces the device's sample so the shelf follows the demonstration.

A build whose roster carries **one** language asks nothing: it opens on the page, and the tap screen names the language it reads. The download never gates the demonstration: every screen reads the sample's own colour maps and glossary, so the page, the tap and the band work before, during and after the bytes land. Nothing is lost when the gesture is absent: the selected word is a static wash, not a pulse.

**The guide's steps are pushed screens.** A step forward — the question to the page's first beat, one beat to the next, the page to the tap, the tap to the bands — enters from the trailing edge over the push's 300 ms while the step it leaves travels the 8 % parallax behind it; Back reverses the same move. The bar and its five marks stay outside the move, like the shell's bar while a screen moves, the step that leaves is inert, and the one live region speaks the arriving title once; the first frame is already at rest. Reduced motion changes the step without travel.


### 7.9 Catalogue

`Catalogue` (serif) · count · `Search` · language chips · rows · bottom navigation.

A row is a **catalogue plate** — the **Reading language**'s hue behind the entry's title and its
two-letter code (§2.4) — or the source's own small portrait cover where it publishes one, over
that plate while the image loads and whenever it is missing. Then the title, the **Author**, and
the language with the book's state in the muted ink: `English · Not downloaded`, `· Downloading`,
`· Failed`, `· In your library`. The trailing slot echoes the state and nothing else: a check
when the **Book** is in the **Library**, a tabular percentage while it downloads — over the row's
own 3 dp rule, the rule a card carries for **Reading progress** — and a 7 dp dot in the red when
it failed. There is no download icon anywhere: a row does not fetch, it opens. A cover is
decoration fetched from the source and cached on the device; where the source publishes none,
while it loads, offline, or after any failure the plate is the face, so a row is never a hole.

**A row opens the book's fourth cover, and the fourth cover is where the book is chosen.** It is a
pushed screen: `Catalogue` as the back control, the plate or the source's cover on its rule at
104 dp (180 dp on a wide window) with the title, the **Author** and the language banded beside it
on a phone, then the synopsis in the reading serif at a 46-character measure with a drop cap, then
the facts as a short list — `Source` and `Licence` — a credit line built from the licence itself,
and an `Open source page` action that opens the edition where it came from. The synopsis is the
source's, never the app's: an **Entry** whose source supplies none shows no synopsis, and the page
closes the gap on its own. The synopsis follows the metadata band closely — 16 dp, not a
between-blocks gap — because the two read as one statement of the book.

At its foot a fixed action bar holds **one state at a time**, on one centred axis: a filled
`Download` with no sentence beneath it; while it runs, `Downloading` with a tabular percentage over
a 3 dp rule and `Cancel` — until the body is whole, when the import follows and `Cancel` is gone,
so no control is offered where it can no longer change the outcome; once the **Library** holds the
**Book**, a filled `Read` that opens it, with `Back to the catalogue` beneath it; and after a
failure, a snackbar at the foot of the action bar with one sentence, `Retry` as its action and the
  platform's dismissal (§8, ADR-0059).
Nothing on the page is a product promise — no tagline, no "lands in your vault", no "reading opens
elsewhere". A book's page tells the book.

**Cancel lives on the fourth cover; the running book lives on both.** Going back does not stop a
download: its row keeps counting, and opening that row returns to the page where `Cancel` is. The
download dies with the app — no queue, no background service, no prefetch — and progress is
determinate from the moment the response arrives, because the length comes from `Content-Length`
rather than from the catalogue.

The count beside the title states what the query and the chips leave, and is always present:
unfiltered it states the whole catalogue, a query that matches nothing states `0 books`, and the
number changes as the reader narrows. Search matches the title and the **Author** —
the one place it differs from the Library, whose cards show a title alone — case- and
accent-insensitively, and it applies together with the chips. Entries are ordered by title, as the
Library's `Other books` are.

The language chips are the Vocabulary's level chips in shape — 8 dp radius, a 7 dp dot of the
language's hue, the ink behind the active one — over the **Reading languages** the catalogue
offers; an offered language with no entry is not a chip. They open on the reader's declared
languages, and when none of those is offered every chip is selected, so the shelf shows what it
has instead of explaining what it does not.

The sources and the licences their entries arrive under are not stated on this list:
**Attribution** names each source, the licence its entries arrive under and that licence's own
deed, and the source's site; a book's fourth cover carries its own `Source` and `Licence`, a
credit line built from that licence, and an `Open source page` action that opens the edition
where it came from. Each is derived from the shipped entries, so a source or a licence the
pipeline adds appears without an app change.

**States**: a query with no match names it back and offers `Clear search`; a failed download is a
block inside the action bar, never a screen. There is no empty catalogue — the asset ships with
the app — and no catalogue-level banner for a source that is down: its rows fail one at a time,
each behind its own fourth cover.

## 8. States and feedback

| Situation | What the reader sees |
| --------- | -------------------- |
| Saving a word | the word's colour changes in the page. No toast |
| Finishing a book | the end panel confirms it. No toast |
| Importing | an inline progress bar in the Library |
| Downloading a book | the book's page counts down its action bar, and the row keeps the count behind it |
| Loading a list | skeleton rows or cards, never the empty message |
| Empty | a sentence saying what to do, and the action |
| All books finished | "All your books are finished." and a way to show them |
| No books in this state | "No books in this state." and a way to show all books |
| No search results | the query named back, with `Clear search` and `Show all books` |
| Offline dictionary | a sentence inside the lookup panel |
| Transient success | a snackbar at the foot of the screen, auto-dismissed |
| Failure | a snackbar at the foot of the screen, with its action and a dismissal |
| Deleting anything | a confirmation, because there is no undo |

**Actions, links and snackbars.** A standalone action is an **outlined button**
(`OutlinedAction`), compact when it sits on a header or beside another line; a **link** — a source
page, the guide's `Skip` — is a `TextAction` with its underline. No standalone action is a bare
word (ADR-0059); a row-local action that lives inside its own line — a language download, a menu
row — keeps the row's quiet ink. **A dialog's two choices are actions too**: an outlined `Cancel`
beside a filled confirm; the confirmation dialog exists only for an act that cannot be undone, so
its confirm takes the error fill — the one place red may fill a control (§2.4). A dialog with a
single way out, such as the sentence explanation, draws that `Close` as an outlined button.

**Snackbars.** A transient result that has no persistent line of its own is one snackbar at a time:
two lines at most, the inverse surface, and never a `Fermer` text action (ADR-0059). A success
leaves after four seconds; a failure, and any snackbar carrying an action, stays until the reader
takes the action or dismisses it. On touch the dismissal is the swipe, with the same action exposed
to a screen reader; a pointer gets the close icon, because it cannot swipe. A failure whose way out
is elsewhere — the **Languages** fetch, whose recovery is **Reload list** — stays inline rather than
becoming a snackbar. The two "No toast" receipts above stay as they are: a saved word's colour and
the end panel already say what happened, so a snackbar would repeat them.

**Touch answers.** Every press gets the same three answers, and they are the interaction layer's
whole vocabulary:

- an **ink wash** from the point touched — 10 % of the ink on Light, 12 % on Sepia, 14 % on
  Dark — opening over 460 ms and fading as it reaches the far corner. A quick tap finishes
  spreading over 240 ms as it clears, so the answer is visible even when the finger lifts early,
  and it ends with the touch rather than the screen load;
- a **press-in** to `0.972` over 90 ms, released over 260 ms with a slight overshoot;
- a **transient shadow** under a card or a filled control — `0 6dp 16dp` at 10 % ink — only while
  the finger is down. Nothing keeps a shadow once the touch ends.

A control keeps a 48 dp target and a focus ring for a keyboard; a primary action may carry a
native haptic tick. A disabled control does none of it. Nothing is clickable without an answer, and nothing
moves at rest.

**A pointer is not a thumb.** On desktop a surface shows the pointing hand; a list row or a card
carries a wash of the theme's ink at **5.5 % on Light, 6 % on Sepia and 7 % on Dark** while the
pointer rests on it — the surface under the mouse is the one it is about — and its action appears
there (§7.1). The wash is a **rounded band inset from the row's or card's edges** — 8 dp corners,
reaching 10 dp past the content — so it reads as the target under the pointer rather than a
highlighted table cell, and the text keeps air on every side. Hover is a hint, not an animation. A
press with a mouse still presses. `HandCursor.kt` (§10) is the one modifier that asks for the hand.

Each wash is composited over its own paper and measured, not estimated. Interface ink is the
paper's `onBackground`; the hues are §2.2's **Default ramp**s. The bars are **4.5:1** for interface
ink and **3:1** for a shipped coloured word under a transient tint; the reader's own colours are
exempt (ADR-0068).

| Paper | Wash | Composite | Interface ink | Unknown | Recognized | Familiar | Learned |
| ----- | ---- | --------- | ------------- | ------- | ---------- | -------- | ------- |
| Light | press 10 % | `#E4E1DC` | 13.3:1 | 9.0:1 | 3.8:1 | 6.7:1 | 5.1:1 |
| Light | hover 5.5 % | `#EEEBE6` | 14.6:1 | 9.8:1 | 4.1:1 | 7.3:1 | 5.6:1 |
| Light | selected 14 % | `#DBD8D3` | 12.2:1 | 8.2:1 | 3.5:1 | 6.2:1 | 4.7:1 |
| Sepia | press 12 % | `#E0D5C2` | 9.0:1 | 9.1:1 | 3.8:1 | 6.7:1 | 5.0:1 |
| Sepia | hover 6 % | `#EBE1CD` | 10.0:1 | 10.1:1 | 4.2:1 | 7.5:1 | 5.5:1 |
| Sepia | selected 15 % | `#DAD0BC` | 8.5:1 | 8.6:1 | 3.6:1 | 6.4:1 | 4.7:1 |
| Dark | press 14 % | `#33302B` | 10.2:1 | 3.5:1 | 6.3:1 | 4.8:1 | 8.1:1 |
| Dark | hover 7 % | `#24211D` | 12.4:1 | 4.2:1 | 7.6:1 | 5.8:1 | 9.9:1 |
| Dark | selected 18 % | `#3B3833` | 9.0:1 | 3.1:1 | 5.5:1 | 4.2:1 | 7.2:1 |

`MasteryPaletteContrastTest` measures this table: every interface-ink cell clears 4.5:1, every hue
clears 3:1, and the selected share is asserted under the 24 % ceiling. A token may only move with a
new row here that says why.

**The word is the exception** (§2.3): it takes the state layer, not the ripple — a 140 ms wash and
a 2 dp ring, then the selected wash once its sheet is up.

**An overlay sheet** — the lookup and the chapter list — rises over 380 ms and leaves over 240 ms,
the same 240 ms its unmount waits for, so a panel is never disposed mid-flight. It carries a scrim
of the theme's ink at 28 % that fades with it, drags down to dismiss, closes on a tap outside,
`Escape` and Back, and takes focus in and hands it back. The lookup's page lifts by just enough to
clear the word, and is not repaginated. **The Aa panel** is docked rather than overlaid: it shares
the 380/240 ms and the focus contract, but it has no scrim and does not drag; the page clips under
it.

**A pushed screen** enters over 300 ms from the trailing edge with the base at 8 % parallax; a pop
reverses it, and a section switch or a `replace` crosses over. The base layer is inert while the
screen is pushed, so neither a tap nor a keyboard nor a screen reader can reach behind it. Focus
moves to the back control and returns to the row or card that opened the screen; when it has
disappeared — marking a book finished removes its card — the section title takes it. The
first-launch guide walks its steps the same way (§7.8), with its own bar standing as the shell's
does.

**A page turns at once.** The page is a still sheet: a turn draws the next page in its final frame,
with no slide and no fade. Only the **Reading progress** line and the live region's announcement say
it moved; the reader asked for the next page and gets it.

**Reduced motion.** The platform's setting is honoured. Travel, scale and shadow are dropped —
including the 0.972 press-in, the pushed screen, the guide's step and the sheet lift — and the ink
wash stays as a **still** tint under the finger, clearing when it lifts, because that is feedback
rather than movement. Nothing becomes unreachable, and every panel still appears. A desktop window
has no standard setting, so it stays on the full motion unless the platform exposes one.

**Announcements.** Screen changes, level writes, theme changes, page turns and a finished book
each write one short sentence to a polite live region. The message carries a counter, so the same
words twice still re-announce. There is no visual duplicate: a receipt that already exists on
screen stays where it is, and a transient result with no such receipt is the snackbar of §8
(ADR-0059), not a second copy of the announcement.

**The scroll edge.** Headers carry no permanent divider. Once the visible scroller moves past
2 px, a 1 px rule fades in under the bar and fades out at the top again; it is re-read on every
navigation, so a rule never survives a move it did not earn. The reader is paginated, not
scrolled, so it has no scroll edge.

Nothing blocks the reading: an error never becomes a full-screen alert, and no state ever hides
the page behind it.

## 9. Accessibility

- **4.5:1** for any coloured word of the shipped **Default ramp** (§2.2), measured per theme, and
  **1.25:1** between any two of its coloured levels — a page puts any two words side by side, not
  only the neighbours of the scale. The reader's own colours are exempt (ADR-0068).
- A **non-colour indicator** for every highlighted level: the underline.
- A **pale tint** behind a highlighted word on the daylight papers is the second cue; on Dark the
  lifted hues stand alone. The tint is tonal, not a pattern — a per-level pattern is the separate
  issue WCAG 1.4.1 asks for.
- **48 × 48 dp** minimum for anything tappable. A filter chip's visible shape may be shorter, but
  its touch target is not, and its selected state is exposed to accessibility.
  `TouchTargetSemanticsTest` walks every control on every screen, at rest, in both lanes, so the
  floor is measured rather than assumed.
- The reader's page also carries the two page turns as accessibility actions, beside the two
  chevrons and the swipe: a screen-reader or switch user keeps a way through the book.
- The language vignette's colour is decoration; its two letters are the information.
- Every icon either carries a `contentDescription` or sits beside a label that names it.
- The reading text honours the platform's font scale, and the **Reading preference**'s size stays
  in `sp` so the two multiply.
- On desktop, the page is **never covered**: the context column is reserved, so opening the panel
  does not reflow the text and does not move the reader's eye.
- **Focus follows the screen.** Opening a pushed screen moves focus to its back control; closing
  returns it to the row or card that opened it, or to the section title when that origin is gone.
  The layer behind a pushed screen is inert to focus, pointer and screen reader.
- **One polite live region** announces a screen change, a level write, a theme change, a page turn
  and a finished book; repeated identical words carry a counter so they re-announce.
- **Reduced motion** drops travel, scale and shadow and keeps the ink wash as a still tint; every
  action remains reachable.
- **A wash is measured**, not guessed: interface ink on the press, hover and selected washes clears
  its bar on each paper, and the selected word stays under the 24 % ceiling (§2.3).
  `MasteryPaletteContrastTest` composites each wash over each paper and asserts its bars.

## 10. Where this lives in code

- Tokens and `LektoTheme` — `app/src/commonMain/kotlin/app/lekto/theme/`: the three
  `ColorScheme`s, `LektoTypography`, `LektoRadii`, `LektoShapes`, `LektoSpacing`, `LektoMotion`
  (durations and curves) and `FeedbackInk` (the press, hover and selected washes per paper), and
  the composable every screen is wrapped in.
- The interaction layer — `app/src/commonMain/kotlin/app/lekto/ui/`: `Pressable.kt` (the one press
  primitive), `FilledAction.kt` (the filled and outlined actions, and the icon size a button label
  uses), `Snackbar.kt` (the transient message and its frame), `Haptics.kt` (the platform tick),
  `Sheet.kt` (the panel host), `ScreenHost.kt` (the screen host),
  `ScreenMotion.kt` (the push, pop and cross-over transforms the shell and the guide share),
  `FocusReturn.kt` (the focus contract), `Announcements.kt` (the live region), `ScrollEdge.kt` (the 1 dp rule),
  `RowHover.kt` (the pointer's measured band), `TextAction.kt` (the row's quiet action),
  `MenuAction.kt` (one dropdown row, without Material's ripple), `RowDelete.kt` (the row's
  delete), `ConfirmationDialog.kt` (the irreversible action's question, with its outlined
  `Cancel` and filled red confirm) and `LookupSheet.kt` (the sheet header and its close). There is
  no second press primitive: no screen clicks without an answer.
- The mastery ramps — `reader/MasteryPalette.kt`: the three shipped **Default ramp**s. The reader's
  own colours arrive as a device-local app-private document and are applied on top, level by level
  (§2.2, ADR-0068).
- The desktop's figures — `app/src/commonMain/kotlin/app/lekto/theme/DesktopLayout.kt`: the width at
  which a window has room to spare (`WIDE_WINDOW_BREAKPOINT`, 1100 dp) and the reserved column's
  width (`WIDE_COLUMN_WIDTH`, 320 dp), read by the reader's column and the Vocabulary list's (§6).
- The language hues — `theme/LanguageHues.kt`: one hue per **Reading language**,
  lifted by a third on night's paper, never information on their own (§2.4).
- The generated icons — `app/src/commonMain/kotlin/app/lekto/ui/icons/`, regenerated by
  `tools/icons/fetch.sh`, which pins the Lucide tag and the generator; `THIRD-PARTY-NOTICES.md`
  carries the licences.
- The launcher mark — `tools/icons/mark/mark.svg` (the letter, its paper rim and its four bands) and
  `letter.svg` (the same letter in one ink) are the source. `tools/icons/mark.sh` writes the adaptive
  icon's layers, the launch mark and the guide's favicon; `app.lekto.tools.RenderAppIcon`
  (`./gradlew :app:renderAppIcon`) renders the desktop rasters into
  `app/src/desktopMain/resources/app-icon/`. `AppIconTest`'s golden pins the geometry and
  `LauncherIconTest` the wiring.
- The screens — one file per screen, as today, with each list's item beside it: the Library's card
  in `library/BookCard.kt`, its grid and groups in `library/LibraryShelf.kt` and its staggered
  entrance in `library/ShelfEntrance.kt`; the Vocabulary list's row in
  `vocabulary/VocabularyRow.kt`, whose level sheet and desktop column are
  `vocabulary/VocabularyLevelSheet.kt`. A new screen follows §7's shape and §4's spacing.
- The **Catalogue** — `app/src/commonMain/kotlin/app/lekto/catalogue/`: `CatalogueScreen` and its
  `CatalogueRow`, `CatalogueBookScreen` and its `CatalogueActionBar`, `CatalogueController` (the
  query, the chips and the one download state the row and the page share), `CataloguePlate` (the
  **Entry**'s face), `DropCapParagraph` (the synopsis's first letter), `CatalogueProgress` (the two
  3 dp rules) and `CatalogueSourceFacts` (the sources and licences the shipped entries supply). Its
  one HTTP seam is `BookDownloader` in `core/src/commonMain/kotlin/app/lekto/core/catalogue/`, with
  the JVM driver beside it in `core/src/jvmSharedMain/` (§7.9).
- The first-launch guide — `app/src/commonMain/kotlin/app/lekto/guide/`: `GuideScreen` draws
  the screens from the reader's own page and lookup sheet, `GuideController` owns the flow,
  `GuideSample` builds that page, its notes and the sheet's answer from the sample's own maps
  and glossary, `GuideDownloadController` the background download, and `GuideProgressController`
  the device-local `guide.json` (§7.8).

- The hand cursor — `app/src/commonMain/kotlin/app/lekto/ui/HandCursor.kt`: the one modifier
  (`Modifier.handCursor(enabled)`) every clickable surface applies, and the architecture rule that
  makes a missing one fail `./gradlew check` (§8). The reader's page is text, not a clickable
  surface, so it keeps the text cursor its `SelectionContainer` asks for.
- The sub-screen header — `app/src/commonMain/kotlin/app/lekto/ui/ScreenHeader.kt`: the `arrow-left`
  and serif title every screen one tap below a section shares, with the action a screen adds at its
  edge (the **Languages** surface's **Reload list**, an outlined button) (§7.5, §7.6). Its controls
  take `BarInset` (4 dp) while the screen's text keeps `ScreenEdge`, so a screen pads its content
  and never its header.
- The row's quiet action — `app/src/commonMain/kotlin/app/lekto/ui/TextAction.kt`: a text action with
  the 48 dp target, the hand and the row's or card's hover wash, used for a link or a row-local
  action (§7.5, §8). The **Languages** surface's downloads and **Reader level** picker are its
  callers; a standalone action is an `OutlinedAction` instead.
- The list row's delete — `app/src/commonMain/kotlin/app/lekto/ui/RowDelete.kt`: `DeletingRow` is
  the one gesture the Library's cards and the Vocabulary list's rows share (§7.1, §7.4) — a
  trailing swipe on touch, a trash in the row's or card's wash on hover with a pointer, the slot
  always reserved and the confirmation the caller's. The seam that picks the idiom is
  `ui/TouchClient.kt`.
- The search field — `app/src/commonMain/kotlin/app/lekto/ui/SearchField.kt`: the surface, hairline
  and icon the Library and the Vocabulary list both search through (§7.1, §7.4).
- The choice chip — `app/src/commonMain/kotlin/app/lekto/ui/Chip.kt`: one chip, used by the **Aa**
  panel's values and by the Vocabulary list's level filters, so a chip looks the same wherever it
  chooses something (§7.2, §7.4).
- The mastery selector — `app/src/commonMain/kotlin/app/lekto/reader/MasterySelector.kt`: the level
  named beside the five numbered chips — the caller's line, so the reader's footer states its saved
  or suggested level there (§7.3) — shared by the reader's lookup footer (§7.3) and the
  Vocabulary list's level sheet (§7.4), so the two never drift into two selectors.
- The shell, its four sections and the back stack — `app/src/commonMain/kotlin/app/lekto/navigation/`:
  `AppShell` (a bar on a phone, a column beside the screen from 600 dp), `Destination` (§6's places,
  each naming the section it belongs to) and `BackStack` (the history as a value). The platform's own
  back is a seam there too: Android walks the stack, and a platform with no system back does nothing.
- Where the desktop opens files — `app/src/desktopMain/kotlin/app/lekto/DesktopFilePicker.kt`: the
  system dialog (AWT `FileDialog`) owned by the Compose window — GTK's chooser on Linux, the native
  panel on macOS and the common dialog on Windows — with the Swing chooser only as a fallback.
  Importing a book, importing a **Vault** and exporting one all pass through it, and its title is the
  one part of its chrome that follows the **app language**. On Linux the app loads the system
  FreeType before Compose starts, so GTK's chooser does not bind its fonts to Skiko's bundled copy.

When a screen changes, this document changes with it, in the same pull request. When the change
reverses something an ADR decided, the ADR wins and this document is wrong until it is fixed.
