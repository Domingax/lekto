---
status: accepted
---

# A downloaded book remembers where it came from

The **Catalogue** must not offer a book the reader already owns, and a licence
that can only be read on the network is not a licence the app can honour. Both
need one fact the **Book** record does not hold: where the book came from.

**The record carries it, as four optional fields.** `Book` gains
`catalogueSource`, `catalogueSourceId`, `cataloguePageUrl` and
`catalogueLicence` — the **Catalogue source**, the book's identity in that
source, the page that describes it, and the licence of the edition taken. They
are four individually defaulted fields rather than one nested object, because the
record has to survive partial data: a record written before the origin existed,
or one written by a build that knew only some of the facts, still decodes and its
book still lists. One accessor assembles them, and it answers only when both the
source and the identity are present — those two are what the **Catalogue**
matches on. A book imported by hand has none of the four, which is the only
difference between the two, and the record stays one record at the same schema
version: the origin travels with the book through export and **Sync** like its
title.

**It is matched, not guessed.** The Catalogue marks an entry as already in the
**Library** when a book's origin names the same source and the same identity. A
hand-imported copy carries no origin, so the Catalogue will offer that book again
— an accepted limit, because the alternative is guessing by title and author and
being wrong about a different edition of the same work. The match is re-derived
from the vault whenever a surface reads it, never cached for the session: a book
deleted through the **Library** stops marking its entry owned, and the entry is
downloadable again (US28).

Rejected: a sidecar record keyed by book id (a second store to keep in step with
every deletion and every merge); keeping the origin in the **Derived asset**
store (never synced, so a second device would offer books the vault already
holds); re-deriving the source from the file (an EPUB carries no source address
worth trusting, and the one that matters is the one the app recorded when it
fetched); and a nested origin object (all four fields required, so a partial
record would fail to decode and its book would vanish from the shelf).

**Consequences**: the exported and synced record grows four optional fields; a
record written by an older build decodes with no origin, and its books read
exactly as they do today; the merge is unchanged, because the origin rides in the
same record body. The licence qualifier is data on the record, so the
non-commercial entries are enumerable — the day the project charges for anything,
the entries that must go can be listed without reading every source's terms
again. Nothing surfaces the origin to the reader in v1 beyond the Catalogue's
"In your library" mark; the licence is read before the download, on the entry,
and in **Attribution**.
