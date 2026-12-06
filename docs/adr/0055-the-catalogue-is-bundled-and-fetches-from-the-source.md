---
status: accepted
---

# The catalogue is bundled and fetches books from their source

> **Superseded in part by [ADR-0063](0063-the-downloader-follows-one-source-handshake.md):**
> a source that publishes its own same-path download handshake may cost one
> extra request. The rest of this decision stands.

A reader with no file to import had nothing to read: the only way in was the
platform's file picker, and a book has to come from somewhere. The **Catalogue**
closes that gap with a list of public-domain books the reader can download
inside the app. Two questions decide its shape — where the list lives, and who
serves the file — and ADR-0002 forces both.

**The list is a bundled asset.** `tools/catalogue` reads each source's own
catalogue and writes one versioned JSON into
`core/src/commonMain/resources/catalogue/catalogue.json`, committed, the way the
**Sample catalogue** is (ADR-0049). The shelf is therefore browsable with no
network: only a download needs one. No remote refresh in v1 — a few hundred
titles do not spoil in a release cycle, and a second read path would add a state
to the screen before there is a reason for it.

**The file comes from the source, and only from the source.** One `GET`, on a
tap, from the reader's own device: no Lekto proxy, no mirror, no torrent. A
source that refuses an automated client is not a source, and the ones that
refuse say so explicitly — Project Gutenberg is "intended for human users only"
and forbids linking to a specific file, and it warns that proxied products get
their shared address blocked. A source that hands out only HTML, TXT, PDF or
page scans is not a source either: building an EPUB needs a converter, and
shipping one means either a converter on the reader's device or a content store
the project would have to operate.

**An entry names a file and cites a page.** It carries the address of the file
to fetch and the address of the page to credit. The earlier rule — the entry
names only the page and the app resolves the file from it — was written for
Project Gutenberg's terms and dies with that source: it would cost a request and
an HTML parser to reach a static file the source publishes openly.

**The licence is per entry, not per source.** Sources attach different
obligations — CC0 for Standard Ebooks, CC BY-NC-SA on Liber Liber's editions —
and the non-commercial ones bind the future, so the qualifier is recorded on each
entry and can be enumerated the day the project charges for anything.

Rejected: a Lekto proxy (ADR-0002, and the sources meter or block shared
fetchers); re-hosting a mirror (it makes Lekto a distributor and a content store,
which is another product); a torrent swarm (no maintained public-domain swarm
exists, one torrent per title has no seeders, and a BitTorrent client on a phone
is battery and Play-policy cost for a two-megabyte file); building Wikisource
and Aozora EPUBs inside the app (a converter in every install, hundreds of
requests per work, and Wikimedia's rate limit on the reader's connection) or in
a data release (the store again); and every source the research rejected —
Project Gutenberg, Projekt Gutenberg, the Biblioteca Virtual Miguel de Cervantes,
the BNE, the Chinese Text Project, Kanripo and Domínio Público.

**Consequences**: v1 offers two languages — Standard Ebooks for English, Liber
Liber for Italian — and no catalogue at all for Japanese, Chinese, Korean or
Turkish, which is a finding rather than a gap to paper over
(`docs/research/public-domain-ebook-sources.md`). A language with no entry is not
a chip on the screen. Neither source publishes a checksum, so the only integrity
check is that the bytes parse as the format the entry promised. Each source needs
a kill switch, because sources disappear. Wikisource and Aozora reopen only with
a converter in the pipeline *and* a data release to host the files, which is
out of scope until the project chooses to run a content store.
