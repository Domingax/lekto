# Library

The **Library** is the shelf of **Books** in your **Vault**. It is the app's
starting screen and the way back from a reading session, on Android and on
desktop alike.

The next section in the bar is the **Catalogue**: the public-domain books Lekto
offers, which you can browse, search and narrow by **Reading language**. It is not
your Vault and not a second Library — a catalogue book reads **Not downloaded**
until you download it, and a book you already have reads **In your library**.
The number beside the title always says how many books you are looking at. The
language chips open on the languages of your own books when the Catalogue offers
them, and otherwise show everything it holds.

Where a source publishes a cover, the rows and the book's page show it; a cover
may take a moment to appear the first time. Offline, or where a source has no
cover, the language plate is the book's face rather than an empty space.

The sources and the licences the books arrive under are listed in **Attribution**,
reached from Settings, with each licence's own terms. Each book's page also shows
its own `Source` and `Licence`, and opens the edition where it came from with
`Open source page`.

## Downloading a book from the Catalogue

Choose a row in the Catalogue to open the book's page: its plate or cover, title,
author and **Reading language**, the source's synopsis when it supplies one, the
`Source` and `Licence`, and a credit line built from that licence.

At the foot of the page there is one action at a time. Choose **Download** and
the bar shows **Downloading**, the percentage and a thin rule, with **Cancel**
beside it. The row in the list keeps the same count behind the page: going back
does not stop the download, and opening the row again returns to the page where
**Cancel** is. Cancel writes nothing, so the book stays **Not downloaded**. Once
the whole file has arrived the book is being saved: **Cancel** goes, because from
then on there is no download left to stop.

A finished download lands in your Library as an ordinary book: you read it, keep
your place in it, record vocabulary from it, sync it and export it like a book
you imported yourself. Its row reads **In your library**, and its page offers
**Read**, which opens the book in the reader. **Back to the catalogue** returns
to the list.

If the download fails, a snackbar at the foot of the page says so, with
**Retry**. The catalogue row reads **Failed** until you retry it or dismiss the
snackbar — swipe it away, or use its close on a computer. A download dies with
the app: there is no queue and nothing runs in the background after you close
Lekto.

## What you see

The book you read most recently, and have not finished, leads the Library in a
larger block above the shelf: its cover, its title and author, the chapter and
percentage you are at, and a **Resume** button that opens it where you left off.
Under the button comes the first paragraph at your reading position, so you can
see the page you are about to read. Each piece stands on its own: a book with no
snippet ends the block at the button, a book with no chapter shows the percentage
alone, and a book with no cover keeps its language tile. A book you have declared
**Finished** never leads, even if it was the last one you read: that place is for
a book you can carry on with.

The other books you have read recently follow under **In progress**, the most
recent first. Below them, under **Other books**, every other book — including a
finished one, and one you have not opened yet — is listed by title. When you have
not read anything yet, there is no block and no headings: the list is just your
books, by title.

Each book is one card: a small plate showing the book's cover when Lekto has
one, or else a coloured tile carrying its **Reading language** — `EN`, `FR`,
`ES`, `DE` or `IT` — then its title, then a line naming its author and its
**Reading progress**, like `Victor Hugo · 28 %`. A book Lekto cannot name an
author for reads the progress alone, like `28 %`, with no separator in front. A
thin rule under the line fills to the same whole percentage. A book you have
declared finished reads `Victor Hugo · Finished` (or `Finished` alone) with a
check, and carries no rule: the declaration is not a percentage. When the
plate shows the language, the tile's colour is decoration: the two letters are
what tells you the language, so it reads the same if you cannot tell the colours
apart. A text file, and an EPUB whose cover Lekto cannot read, keeps the
language tile, so no card is ever blank. There is no file name on the card — the
book is what you see, and its file is named only when an import fails or when
you delete the book.

On a phone the cards stand in one column. On a wide desktop window they reflow
into an adaptive grid, with room for at least three hundred pixels per card, so
a larger window shows more books beside one another instead of longer lines.
The **Resume block** and the group headings always span the whole grid.

When the Library is empty, it says so and offers one action: **Import a book**.
While it is being read, the shelf shows skeleton cards instead of claiming there
are no books.

The percentage is how far you are now, not the furthest you have read: paging
back lowers it. It is the share of the book's text that lies before your
**Reading position**, rounded down, so the last page reads a little under 100 %.

A book with no Reading position reads `Victor Hugo · Not started` (or `Not
started` alone), with no rule. That describes the data, not your history:
opening a book without turning a page writes no position. A book whose text
Lekto is still measuring on this device reads `Victor Hugo · …` (or `…` alone)
until the measurement lands, then shows its percentage.

The Library is a view of the Vault, not the storage itself: the books are one
part of the Vault, and your vocabulary and your **Reading positions** live in
the same Vault beside them. The card's **Reading progress** is worked out from
your Reading position and the book's text; the text itself is measured on this
device and is never part of the Vault. For where that data lives and how to move
it, see [Vault and sync](/vault-and-sync).

## The sample book

On a device that has no book yet, the Library leads with the **Sample book**: one
card above your own books, marked `Sample` beside its title, with the sentence
`Start with the sample below, or import a book of your own.` above the shelf. It
is a real reading session — open it like any book, and it keeps its place and its
**Finished** declaration the same way.

The first launch also downloads the language's word-difficulty data and offline
dictionary in the background. The guide's language question shows what is
arriving and its published size while it runs, with a **Stop** action beside it.
After that, the [Languages](/settings-and-faq) surface says where each one stands
— installed, stopped or why it did not finish — and offers the download again
when it has to.

Until you set a **Reader level** for the sample's language, the shelf carries
`Your reading level is not set yet. Settings ▸ Languages.` The line goes as soon
as the level exists, whether you set it here, in the guide or in the Languages
surface.

The sample is not in your **Vault**. It appears in no count and in no export, it
never syncs, and removing it asks once — *Remove the sample?* — and then it never
returns. Your own books and words are untouched.

## Filtering by reading state

Every book is in one of three **Reading states**: **Unread** (you have not turned
a page), **In progress** (you have) or **Finished** (you declared it). Under the
search field sits one row of chips — `Unread`, `In progress`, `Finished` — and
you can select any combination of them.

The Library opens with **Unread** and **In progress** selected, so the shelf
shows what is still to read; select **Finished** to add the books you have
finished. The last selected chip cannot be turned off, so a chip tap never
leaves the shelf empty by accident.

The filter is a view of your Library, not a setting: it stays as you leave the
Library and come back, resets when you close the app, and is never written to
your **Vault**.

If the filter hides every book, the Library says why. When all your books are
finished it reads **All your books are finished.**; otherwise it reads **No books
in this state.** Either way, **Show all books** clears the filter and the search
and shows the whole shelf.

## Finding a book

When the Library holds at least one book, a **Search** field sits under the
title. Type part of a title and the list narrows to the books that contain it:
matching ignores capitals and accents, so *emile* finds *Émile*. Only titles are
searched, not file names.

While you are searching, the resume block disappears and the matches are listed
by title. An empty field shows the Library as usual. The search narrows the shelf
in one more step, not instead of the reading-state filter: the two apply together,
so a book the filter hides stays hidden by a query that matches it. If nothing
matches, Lekto names what you typed and offers **Clear search** and **Show all
books**.

The search is a view of your Library, not a setting: leaving the Library — to
read a book, to open Vocabulary or Settings, or to open the Languages surface
inside Settings — clears it, and it is never saved to your **Vault**.

## Opening a book

Tap a book to open a [reading session](/reading). Lekto restores your **Reading
position** automatically, so you continue where you left off; see
[Reading](/reading) for how that position survives a change of screen or font.

## Deleting a book

There is no Delete word on the shelf. On a phone or a tablet, swipe a card from
the right and the action appears; with a mouse, point at the card — it picks up a
faint tint and a small trash appears at its trailing edge. The book in the resume
block deletes the same way: swipe it from the right on a phone or tablet, or point
at it with a mouse and use the trash in its corner. Either way Lekto asks you to confirm
first — *Delete « title »?* — and names the imported file, so you can tell which
file is about to go. Only then does it remove the **Book**: its original file,
the text derived from it, your **Reading position** for it and your **Finished**
declaration. If sync is on, the deletion travels to your other devices instead of
the book coming back; see [Vault and sync](/vault-and-sync) for how a deletion is
remembered.

Deleting a book is permanent, so Lekto offers it only from the Library, never
from inside a [reading session](/reading). Deleting a book you downloaded from
the Catalogue also frees its entry: it reads **Not downloaded** again and you can
download it once more.

## Bringing books in

**Import** brings a book into the Library: an outlined button beside the title
once there is a shelf, and the filled button in an empty Library. See
[Import](/import) for the formats and what each supports.

## Screenshots

### Desktop

![The Library on desktop](/images/library-desktop.png)

### Android

![The Library on Android](/images/library-android.png)
