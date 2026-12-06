# Catalogue pipeline

`tools/catalogue` is a standalone JVM CLI that walks each **Catalogue source**
and writes the **Catalogue** asset the app ships (ADR-0055):

```text
Standard Ebooks sitemap + published pages
Liber Liber ePub index + work pages + download interstitials
        -> core/src/commonMain/resources/catalogue/catalogue.json
```

The module depends on no Lekto module. It is run by hand, never by the build or
CI: the combined walk makes about 2,550 requests and takes roughly an hour at the
polite rate. The 2026-12-01 run measured 2,536 requests in 53.6 minutes: the
Standard Ebooks walk made 1,550 of them in about 31 m 45 s for 1,549 English
entries, and the Liber Liber walk produced 492 Italian entries after one 404. A
run that cannot finish, or that produces no entries from either source, writes
nothing, so a partial asset is never committed.

## Commands

```sh
# Run the live walk and rewrite the committed asset. Gradle runs the tool from
# its module directory, so the output path climbs out of `tools/catalogue`.
scripts/gradlew-locked :tools:catalogue:run \
  --args="--output ../../core/src/commonMain/resources/catalogue/catalogue.json"

# The golden and determinism tests; no network.
scripts/gradlew-locked :tools:catalogue:test
```

`--output` defaults to the same committed path. Review the diff before
committing it: the asset is generated, and a real source change is what makes
the diff non-empty.

## Monthly refresh

`.github/workflows/catalogue-refresh.yml` runs the same walk on the first of each
month at 04:00 UTC, and on manual dispatch. It is a convenience around the
hand-run tool, not a build step: it writes the asset, checks that the written
asset opens, and opens — or updates — a pull request from
`chore/catalogue-refresh` instead of pushing to `main`. A run that produces the
same bytes opens nothing.

A pull request opened with the workflow's `GITHUB_TOKEN` does not start the
repository's `pull_request` workflows; that is GitHub's design, not a gap in this
workflow. Set the repository secret `CATALOGUE_REFRESH_TOKEN` to a fine-grained
token with `contents: write` and `pull-requests: write` and the refresh pull
request runs CI like any other. Without it the pull request still opens, and a
maintainer starts its checks. Nothing merges itself: the JSON diff is reviewed
and merged by a person, and the published counts in this document are updated by
hand when the sources move.

## The Standard Ebooks walk

1. **Sitemap.** One `GET https://standardebooks.org/sitemap`. `/sitemap.xml` is
   a 404 and the OPDS feed is not public.
2. **Published pages.** Keep a work page (`/ebooks/{author}/{work}`) or a
   translated edition (`/ebooks/{author}/{work}/{translator}`) only when the
   flat sitemap also lists its `/text` child. Exclude `/text` and
   `/text/single-page`; their URL shape otherwise resembles a translated
   edition. On the 2026-11-30 snapshot this selects **1,549** published pages
   (1,250 works + 299 translations) from 4,142 candidates; the measured 2026-12-01
   walk was **1,550 requests** — the sitemap and those pages — in about 31 m 45 s.
3. **One page at a time.** Fetch each published page serially at no more than
   one request per second with
   `User-Agent: Lekto/0.1 (+https://github.com/Domingax/lekto; domingax@etik.com)`.
   On `429`, `5xx` or a timed-out request the fetcher backs off and retries a
   bounded number of times; a failure that outlasts the retries aborts the run
   without writing.
4. **Fields.** Read `h1[schema:name]`, the `schema:author` names in page order
   joined with `", "`, the primary `schema:inLanguage` subtag, the
   `div[schema:description]` synopsis as plain text (falling back to
   `schema:abstract`), the canonical page URL, the edition's `schema:license`
   mapped from its URL to an SPDX id, and the **compatible** EPUB href.
5. **Resolved file address.** Emit the href with `?source=download`. The bare
   href returns an XHTML interstitial, not an EPUB; the resolved URL is the
   address the app stores. Since 2026-12-06 the source wraps even that address
   in a second, per-request interstitial: its meta refresh adds a short-lived
   `download-token`, and only the tokened same-path URL serves the EPUB. The
   token cannot be written into the asset (it is minted per request), so the
   app's downloader follows that one same-path handshake at download time
   (ADR-0063). `fileName` is the href's real basename.
6. **Small cover.** Read the page's own portrait `<img>` inside
   `section#read-free figure.realistic-ebook picture`, preferring its
   `cover@2x.jpg` srcset variant and resolving it against the page URL, and store
   it as `coverUrl`. The address is hashed and cannot be derived from the work's
   slug, so it must come from the page. The full-size `schema:image`
   (`downloads/cover.jpg`, 400 KB–1 MB) is deliberately not used: a row needs the
   ~83 KB 2x portrait, not a wall poster. No extra request is made — the URL
   comes from the page already fetched — and the covers themselves are fetched by
   the app, never bundled.

The page-level guards remain even after the sitemap filter: a page with
`article.ebook-placeholder`, no language, an unknown licence or no compatible
EPUB is skipped and logged. The compatible EPUB is the `application/epub+zip`
encoding item that also carries `schema:description` `epub`; the advanced and
Kobo editions are rejected by name as well, because all three end in `.epub`.

## The Liber Liber walk

1. **One index GET.** `GET https://liberliber.it/opere/libri/argomento/epub/`.
   The page's `page/N/` and `rel="next"` links are **not** followed: every one
   sampled returned the same rows with a canonical pointing at page 1, so
   pagination would loop without adding an entry. On the 2026-11-30 snapshot the
   index carries 494 rows and **493** unique work URLs (one row is duplicated);
   the duplicate is dropped by work URL.
2. **Rows.** Keep only `div.fusion-text.fusion-text-1 > ul > li` rows with a
   work-shaped anchor (`/autori/{bucket}/{author}/{work}/`). The index is the
   source of `title`, `author` and the stable `{author-slug}/{work-slug}` id.
   The index's printed title and author are kept, including the Italian
   conjunction, aliases in parentheses and curly apostrophes. An anonymous work
   whose author text merely repeats its title carries no `author`.
3. **One work page at a time**, then its download interstitial, serially at no
   more than one request per second with the same contact User-Agent as Standard
   Ebooks. The page supplies `link[rel=canonical]` (trailing slash kept),
   `html[lang]` (its primary subtag, `it`), the `licenza:` link mapped from its
   URL to an SPDX id, and the opaque
   `/opere/download/?op=…&type=opera_url_epub` endpoint.
4. **The static file address.** GET the opaque endpoint and read
   `input#myUrl[value]`: the static `https://www.liberliber.eu/.../*.epub` file.
   The endpoint returns 200 HTML, not a redirect, and its value is the only
   place the static path exists — it cannot be derived from the page slugs. The
   EPUB is never downloaded. `fileName` is the static URL's basename. An empty
   200 intermittently appears; the interstitial is read once more before the
   entry is skipped.
5. **Licence and no synopsis.** The page's `licenza:` link maps to
   `CC-BY-NC-SA-4.0`; an unknown licence is skipped and logged. Every Italian
   entry omits `description` entirely (absent key, never `null` or `""`),
   because the source's notes and synopses fall outside the licence that covers
   its editions.
6. **No cover.** The work page publishes only a 1200 × 600 illustration, not the
   EPUB's portrait cover. Extracting the real cover would mean downloading every
   EPUB, which the source offers as a paid bulk option, so the walk emits no
   `coverUrl` for `liber_liber`. Those entries keep the **Catalogue plate**
   everywhere; this is the source's limit, not an app fallback.

On the full index the walk is about **986 requests** — 1 index, 493 work pages
and 492 interstitials whose work page answered — roughly 22 minutes at one
request per second. A work page with no language, an unknown licence or no EPUB
endpoint, a page or endpoint the source answers with an error, and an
interstitial with no static EPUB on `www.liberliber.eu`, are skipped and logged. On the 2026-12-01 run the index's
`louis-guillaume-figuier/i-molluschi-e-i-zoofiti/` link answered 404, so the
asset carries **492** Italian entries from 493 index works.

## Politeness and safety

Standard Ebooks' `robots.txt` for `*` only disallows `/honeypot`; one request
there bans the IP for 24 hours. The walk therefore follows **only** the sitemap,
the published page URLs the sitemap names, and the compatible
`schema:contentUrl` on those pages. It never follows an arbitrary link found in
a page, and it requests no EPUB in the pipeline. The download limit (35 in 30
seconds, 100 in 6 hours) is for the app's readers, not this walk.

Liber Liber's `robots.txt` allows `*` and carries Cloudflare Content-Signal
`search=yes,ai-train=no,use=reference`; the contact User-Agent is not one of the
training crawlers it disallows. Its walk follows only the documented ePub index,
the work pages the index names, and each work page's `type=opera_url_epub`
endpoint. It never follows the index's pagination, an author page, an
audiolibro, or the static file host, and it downloads no EPUB.

## Determinism

Entries are deduplicated by `(source, sourceId)` and sorted by the same pair with
ordinal string comparison before serialisation. The asset is pretty-printed with
two-space indentation, uses `\n`, ends in one newline, and records
`formatVersion: 1`. It contains no timestamp, count or locale-dependent value,
so a second run over an unchanged source produces identical bytes. The app sorts
for display; the asset's order exists only so the diff is stable.

The producer's version constant is duplicated in `CatalogueFormat.VERSION`
because the tool may not depend on `core`. `CatalogueFormatSynchronisationTest`
in `architecture` keeps it equal to `CatalogueFormatVersion.VERSION` in `core`.

## Scope

The pipeline builds both v1 sources: Standard Ebooks for English and Liber Liber
for Italian, the two the research accepted
([`research/public-domain-ebook-sources.md`](research/public-domain-ebook-sources.md);
ADR-0055). The app's download seam, `BookDownloader`, and the surfaces that read
this asset are described by ADR-0055, ADR-0063 and `docs/design.md` §7.9. Adding a source
is an adapter in this module plus a walk here; the app maps the `source` id and
renders its entries like any other.
