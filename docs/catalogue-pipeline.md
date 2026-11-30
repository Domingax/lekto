# Catalogue pipeline

`tools/catalogue` is a standalone JVM CLI that walks each **Catalogue source**
and writes the **Catalogue** asset the app ships (ADR-0054):

```text
Standard Ebooks sitemap + published pages
        -> core/src/commonMain/resources/catalogue/catalogue.json
```

The module depends on no Lekto module. It is run by hand, never by the build or
CI: the live Standard Ebooks walk makes about 1,550 requests and takes roughly
half an hour at the polite rate. A run that cannot finish writes nothing, so a
partial asset is never committed.

## Commands

```sh
# Run the live walk and rewrite the committed asset. Gradle runs the tool from
# its module directory, so the output path is relative to tools/catalogue.
scripts/gradlew-locked :tools:catalogue:run \
  --args="--output ../core/src/commonMain/resources/catalogue/catalogue.json"

# The golden and determinism tests; no network.
scripts/gradlew-locked :tools:catalogue:test
```

`--output` defaults to the same committed path. Review the diff before
committing it: the asset is generated, and a real source change is what makes
the diff non-empty.

## The Standard Ebooks walk

1. **Sitemap.** One `GET https://standardebooks.org/sitemap`. `/sitemap.xml` is
   a 404 and the OPDS feed is not public.
2. **Published pages.** Keep a work page (`/ebooks/{author}/{work}`) or a
   translated edition (`/ebooks/{author}/{work}/{translator}`) only when the
   flat sitemap also lists its `/text` child. Exclude `/text` and
   `/text/single-page`; their URL shape otherwise resembles a translated
   edition. On the 2026-11-30 snapshot this selects **1,549** published pages
   (1,250 works + 299 translations) from 4,142 candidates.
3. **One page at a time.** Fetch each published page serially at no more than
   one request per second with
   `User-Agent: Lekto/0.1 (+https://github.com/Domingax/lekto; domingax@etik.com)`.
   On `429` or `5xx` the fetcher backs off and retries a bounded number of
   times; a failure that outlasts the retries aborts the run without writing.
4. **Fields.** Read `h1[schema:name]`, the `schema:author` names in page order
   joined with `", "`, the primary `schema:inLanguage` subtag, the
   `div[schema:description]` synopsis as plain text (falling back to
   `schema:abstract`), the canonical page URL, the edition's `schema:license`
   mapped from its URL to an SPDX id, and the **compatible** EPUB href.
5. **Resolved file address.** Emit the href with `?source=download`. The bare
   href returns an XHTML interstitial, not an EPUB; the app's one request per tap
   needs the resolved URL. `fileName` is the href's real basename.

The page-level guards remain even after the sitemap filter: a page with
`article.ebook-placeholder`, no language, an unknown licence or no compatible
EPUB is skipped and logged. The compatible EPUB is the `application/epub+zip`
encoding item that also carries `schema:description` `epub`; the advanced and
Kobo editions are rejected by name as well, because all three end in `.epub`.

## Politeness and safety

`robots.txt` for `*` only disallows `/honeypot`; one request there bans the IP
for 24 hours. The walk therefore follows **only** the sitemap, the published
page URLs the sitemap names, and the compatible `schema:contentUrl` on those
pages. It never follows an arbitrary link found in a page, and it requests no
EPUB in the pipeline. The download limit (35 in 30 seconds, 100 in 6 hours) is
for the app's readers, not this walk.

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

This ticket builds the Standard Ebooks adapter. Liber Liber is ticket #364; the
downloader is #361 and the app's Catalogue surfaces are #362/#363.
