# Spike: a Standard Ebooks sitemap walk yields a downloadable EPUB (ticket #358)

**Date:** 2026-11-30
**Issue:** [#358](https://github.com/Domingax/lekto/issues/358) (parent [#357](https://github.com/Domingax/lekto/issues/357))
**Scope:** Answer the one question the Catalogue pipeline depends on: can a
client walk Standard Ebooks' public sitemap to an ebook page, read the fields
the app needs, and download that EPUB without a membership, a captcha, or a
bot-blocked user agent? This note is the source research the Standard Ebooks
adapter in [#360](https://github.com/Domingax/lekto/issues/360) points at.
**Method:** Live requests from a plain non-browser client with
`User-Agent: Lekto/0.1 (+https://github.com/Domingax/lekto; domingax@etik.com)`.
The sitemap was downloaded once. Three page samples were fetched serially at
one request per second: 20 mixed pages (8 published, 12 placeholders), 50
published work pages, and 30 published pages including six translated
editions. One work EPUB and one translated EPUB were downloaded. No
`/honeypot` request was made, on purpose.

> **Headline:** The path works. The public sitemap at
> `https://standardebooks.org/sitemap` enumerates **4,142 ebook page URLs**,
> but only **1,549 are published**; the other 2,593 are work-in-progress
> placeholders with no EPUB. A published page yields title, author,
> language, synopsis and a CC0 licence through schema.org/RDFa, and exposes
> three EPUB links. The compatible `.epub` downloads from a fresh client with
> no login, captcha or cookie — **but not from the bare URL**. A GET of the
> canonical EPUB href returns a 200 XHTML "Your Download Has Started!" page
> with a meta refresh; the EPUB is served when the same URL is fetched with
> `?source=download`. The adapter must emit that resolved URL, or the
> downloader must follow the meta refresh. The hidden `/honeypot` link is the
> barrier to avoid, not a membership: one request to it bans the IP for 24
> hours.

> **Update 2026-12-06:** the resolved `?source=download` address now hands back
> the interstitial too. It carries `<meta http-equiv="refresh" content="0;
> url=…?download-token=<epoch>.<hash>">`, and only that tokened same-path URL
> returns `application/epub+zip`. The token changes per request and the page
> declares no `Content-Length`, so the pipeline cannot store a working address:
> the app follows the one same-path refresh at download time (ADR-0063). The
> “meta refresh is the fallback” note below is what happened.

## What the sitemap enumerates

`https://standardebooks.org/robots.txt` points at
`Sitemap: https://standardebooks.org/sitemap`. The `sitemap.xml` spelling is a
404; `/sitemap` is the canonical address. The response is
`Content-Type: application/xml`, 947,516 bytes, with no `<lastmod>` values and
no `ETag` or `Last-Modified` header. The snapshot used here has
SHA-256 `705415cf41ceffa8b526989f80b05dee56352e1cbe4d08584ad9cb519d43dbd4`.

It contains **9,021 unique `<loc>` URLs**:

| Shape | Count | What it is |
| --- | ---: | --- |
| `/ebooks/{author}` | 1,551 | author pages; not catalogue entries |
| `/ebooks/{author}/{work}` | 3,558 | work page: 1,250 published, 2,308 placeholders |
| `/ebooks/{author}/{work}/{translator}` | 584 | translated edition page: 299 published, 285 placeholders |
| `/ebooks/.../text` and `/ebooks/.../text/single-page` | 3,098 | online reading views; not entries |
| `/collections/{slug}` | 190 | collections |
| everything else | 40 | site pages, feeds, blog, vocabulary |

So the sitemap has **4,142 ebook page URLs** — 3,558 work pages plus 584
translated edition pages — and **1,549 published pages** — 1,250 work pages
plus 299 translated editions. The other **2,593 are placeholders**. Every
published page is a distinct work: there are no duplicate work pages among the
1,549.

The placeholder split is not visible in the sitemap's shape alone. A published
page has a `/text` child in the sitemap (`.../text` and
`.../text/single-page`); a placeholder has no text URL and its page carries
`<article class="ebook ebook-placeholder">` with no
`section id="read-free"`, no `schema:license` and no download links. A naive
adapter that treats every `/ebooks/{author}/{work}` as an entry emits 2,593
entries with no EPUB and breaks the rule that every entry names one. Filter on
the presence of a `schema:contentUrl` `.epub`, or pre-filter on the sitemap's
`/text` child and still skip any page that has no download.

All of the sampled published pages are English editions: `en-GB`, `en-US` or
`en-CA`. The Catalogue's Reading language is the primary subtag, `en`; the
region is not a language and must be normalised away.

The OPDS route is not public: `GET /feeds/opds/new-releases` returns `401` with
`WWW-Authenticate: Basic realm="Enter your Patrons Circle email address and
leave the password empty."` The sitemap is the public path the parent issue
named.

## URL shapes

```text
sitemap       https://standardebooks.org/sitemap
work page     https://standardebooks.org/ebooks/{author}/{work}
translation   https://standardebooks.org/ebooks/{author}/{work}/{translator}
text          {page}/text
single page   {page}/text/single-page
EPUB          {page}/downloads/{author}_{work}[_{translator}].epub
Kobo EPUB     {page}/downloads/{author}_{work}[_{translator}].kepub.epub
advanced EPUB {page}/downloads/{author}_{work}[_{translator}]_advanced.epub
```

The canonical page is also named by `<link rel="canonical">`; it is the page
URL to store as `pageUrl`. Examples:

- `https://standardebooks.org/ebooks/jane-austen/pride-and-prejudice`
- `https://standardebooks.org/ebooks/victor-hugo/les-miserables/isabel-f-hapgood`

A bare work URL with a published translation redirects to the translated
edition (`301`), and the sitemap lists the translated page, not the bare one.
The `sourceId` is the path below `/ebooks/`, for example
`jane-austen/pride-and-prejudice` or
`victor-hugo/les-miserables/isabel-f-hapgood`. It is unique per entry.

Each published page exposes **three** `.epub` links: the compatible EPUB, a
Kobo EPUB (`.kepub.epub`) and an advanced EPUB (`_advanced.epub`). They are all
EPUBs, but the compatible one is the first link inside the
`application/epub+zip` encoding and the one an ordinary reader should receive.
Do not take the first href ending in `.epub` without checking the encoding;
`.kepub.epub` also ends in `.epub`. In the 30-page sample the compatible link
always matched `{page}/downloads/{file}.epub`.

## What an ebook page yields

The page is XHTML with schema.org RDFa. The fields the Catalogue needs are:

| Catalogue field | Page source | Example / rule |
| --- | --- | --- |
| `title` | `<h1 property="schema:name">` | `Pride and Prejudice` |
| `author` | `<a property="schema:author">` … `<span property="schema:name">` | `Jane Austen`; there can be more than one |
| `language` | `<meta property="schema:inLanguage" content="…">` | `en-GB` → `en` |
| `description` | text of `<div property="schema:description">` | real prose synopsis, may contain links/italics |
| fallback summary | `<meta property="schema:abstract" content="…">` | plain one-sentence abstract |
| `licence` | `<meta property="schema:license" content="…">` | `https://creativecommons.org/publicdomain/zero/1.0/` → `CC0-1.0` |
| `fileUrl` | `<a property="schema:contentUrl" href="…" class="epub">` inside the `application/epub+zip` encoding | `…/downloads/jane-austen_pride-and-prejudice.epub` |
| `pageUrl` | `<link rel="canonical">` | the work or translated-edition URL |
| `fileName` | basename of the compatible href | `jane-austen_pride-and-prejudice.epub` |

Notes for the adapter:

- **Use `schema:description`, not the meta description.** The
  `<meta name="description">` and `og:description` values carry the
  "Free epub ebook download of the Standard Ebooks edition of …" boilerplate.
  The `schema:description` div is the actual synopsis; the
  `schema:abstract` meta is a shorter plain-text fallback. All 30 sampled
  published pages had both.
- **Author is a list.** One of the 50 work pages sampled had two authors
  (`The Inheritors`, Joseph Conrad and Ford Madox Ford). The JSON's `author`
  is one optional string, so the adapter has to join names in page order; pick
  one separator and keep it stable. A page with no author is possible in the
  model; drop the field rather than inventing "Unknown".
- **Language is a region-tagged tag.** All sampled values were `en-GB`,
  `en-US` or `en-CA`; the Catalogue wants `en`.
- **Licence is uniform in the sample.** All 30 published pages carried the CC0
  URL, which maps to SPDX `CC0-1.0`. The page also carries a US
  public-domain warning for the underlying text; that is not the edition's
  licence. Standard Ebooks dedicates its own content to the public domain via
  CC0; the entry's `licence` is `CC0-1.0`.
- **The description is HTML.** Strip tags and decode entities before writing
  the JSON; a real XML/HTML parser is safer than a regex because descriptions
  contain links and italics.
- **The sitemap has no last-modified data.** For the pipeline's "second run
  produces no diff" rule, sort entries by `sourceId` before writing. If the
  adapter wants a change signal, hash the sitemap.

## The EPUB download

The canonical href is stable, but a bare GET does not return the file. With a
fresh client, no cookies and the contact User-Agent:

```http
GET /ebooks/jane-austen/pride-and-prejudice/downloads/jane-austen_pride-and-prejudice.epub
→ 200 OK
  Content-Type: application/xhtml+xml; charset=utf-8
  Set-Cookie: download-count=1; …; Max-Age=1209600
  <title>Your Download Has Started!</title>
  <meta http-equiv="refresh" content="0; url=/ebooks/…/jane-austen_pride-and-prejudice.epub?source=download">
```

That is the donation/thank-you interstitial, not a barrier: no login, no
captcha, no membership. Following it with the same client gives the file:

```http
GET /ebooks/jane-austen/pride-and-prejudice/downloads/jane-austen_pride-and-prejudice.epub?source=download
→ 200 OK
  Content-Type: application/epub+zip
  Content-Disposition: attachment; filename="jane-austen_pride-and-prejudice.epub"
  Content-Length: 831931
  ETag: "1bdd29-cb1bb-660bfc7ab3b14"
  Last-Modified: Sat, 21 Nov 2026 02:04:25 GMT
```

The body is a valid EPUB: ZIP signature `PK`, `mimetype` stored first with
`application/epub+zip`, 84 entries, SHA-256
`bc41e616c102d33c4c37b91baaa0c87af9c73838f32d4c75c600939b1c7ea587`.
Its OPF carries `dc:title` "Pride and Prejudice", `dc:creator` "Jane Austen",
`dc:language` `en-GB` and the same `dc:identifier` as the page. The translated
edition behaved the same: 3,025,076 bytes, `application/epub+zip`, 447 entries,
`dc:title` "Les Misérables", `dc:creator` "Victor Hugo", `dc:language`
`en-US`.

`source` is not a free-form cache-buster. Standard Ebooks' own enum has
`feed` and `download`; any other value falls back to the thank-you page. A
download from `?source=download` sets no cookie and needs no prior request.
The one-request form is therefore:

```text
{page}/downloads/{file}.epub?source=download
```

**This is the failure mode to avoid in the pipeline.** If `fileUrl` is the
bare `schema:contentUrl` from the page, the app receives XHTML and the import
fails as "not an EPUB". Either the Standard Ebooks adapter writes the resolved
`?source=download` URL into `fileUrl`, or the downloader appends the query for
this source. The parent's "one request per tap" rule favours the resolved URL:
one GET, no HTML parser in the downloader. The meta refresh is the fallback if
Standard Ebooks ever changes the query parameter.

A User-Agent such as
`Lekto/0.1 (+https://github.com/Domingax/lekto; domingax@etik.com)` is
accepted. Standard Ebooks' download bookkeeping classifies an agent as a bot
when it is empty, shorter than 13 characters, or contains tokens such as
`bot`, `crawl`, `spider`, `slurp`, `search`, `python`, `java`, `curl`, `wget`,
`scrape`, `headless`, `phantom`, `selenium` or `puppeteer`. That classification
only affects its download statistics, not whether the file is served, but the
app's UA should stay clear of those tokens anyway, and it must carry a contact
address.

## The honeypot and the polite rate

Every page's header starts with this hidden link:

```html
<a href="/honeypot" hidden="hidden" class="honeypot" rel="nofollow">Following this link will ban your IP for 24 hours</a>
```

`robots.txt` disallows `/honeypot` for `*`, and Standard Ebooks' fail2ban
filter matches a single `GET /honeypot` with `maxretry = 1` and
`bantime = 24h`. For the generic `*` agent, `/honeypot` is the only
disallowed path; the `Disallow: /ebooks/*/downloads/*` and
`Disallow: /ebooks/*/text*` lines sit under the named SEO-crawler agents, not
under `*`. The app's UA must not be one of those named agents. A walker must
never follow an arbitrary link found on a page.
The header link is the first link in the document, so "follow every link" or
"take the first link" hits it immediately. Follow only:

- the sitemap URL, and
- the known `/ebooks/...` page URL, and
- the `schema:contentUrl` href on that page.

No `/honeypot` request was made while producing this note, and none should be
made by the adapter or its tests against the live site.

Standard Ebooks publishes no `Crawl-delay` and no HTML rate limit. Its only
published throttle is on downloads, in `www/ebooks/download.php`:
`SHORT_DOWNLOAD_COUNT = 35` in 30 seconds and `LONG_DOWNLOAD_COUNT = 100` in
6 hours per IP, after which it records the IP and returns `429` (logged-in
users are exempt). That limit is for downloads, not for page reads, and the
app downloads one book per reader tap. A pipeline that "verifies" every EPUB
link by downloading it would hit the 100-per-6-hours limit and is the wrong
shape.

The adapter should therefore walk **serially, never in parallel, at most one
request per second** — one second between responses is a defensible polite
rate and orders of magnitude below the only hard limit. Back off on `429` or
`5xx`; do not retry from another address. At that rate:

| Walk | Requests | At 1 request/second, start-to-start | With a 1 s sleep after each response (measured median page time 0.423 s) |
| --- | ---: | ---: | ---: |
| Every ebook page in the sitemap | 4,142 | 1 h 09 min | 1 h 38 min |
| Only the 1,549 published pages | 1,549 | 25 min 49 s | 36 min 44 s |

The sitemap fetch itself is one request of 947 KB (1.23 s measured); it is
noise against either walk. The published-only walk is the one the adapter
should take: it avoids 2,593 placeholder requests and still fetches every page
that has an EPUB.

## What this means for the pipeline (#360) and the downloader (#361)

1. **Walk `/sitemap`**, not `/sitemap.xml` and not the OPDS feed. Parse the
   `<loc>` values and keep the `/ebooks/{author}/{work}` and
   `/ebooks/{author}/{work}/{translator}` shapes.
2. **Pre-filter placeholders.** Keep a page only if the sitemap also lists a
   `/text` child for it, then still skip a fetched page with
   `article.ebook-placeholder` or no `schema:contentUrl`. This is the
   difference between 1,549 reviewable entries and 4,142 URLs of which 2,593
   have no book.
3. **Fetch published pages serially** at one request per second with the
   contact UA, and only follow the URLs above. Never follow the header's
   hidden link.
4. **Read the RDFa fields** in the table above. Use `schema:description` for
   the synopsis, the `application/epub+zip` `schema:contentUrl` for the file,
   and the canonical link for the page.
5. **Write `fileUrl` as the resolved download URL** (`…?source=download`), or
   make the downloader append it. A bare canonical href is not a downloadable
   EPUB. Pick the compatible `.epub`, not `.kepub.epub` or `_advanced.epub`.
6. **Normalise** language to the primary subtag (`en`), map the CC0 URL to
   `CC0-1.0`, join multiple authors in page order, strip HTML from the
   synopsis, and sort entries by `sourceId` so a second run on an unchanged
   sitemap produces the same bytes.
7. **Download once, from the device, on a reader's tap.** Do not prefetch,
   proxy or verify every EPUB. The download limit is 35 in 30 seconds and 100
   in 6 hours per IP.

## Acceptance criteria

| Criterion | Evidence |
| --- | --- |
| The public sitemap enumerates ebook pages, and the count is recorded | 4,142 ebook pages in 9,021 URLs; 1,549 published (1,250 work + 299 translated); 2,593 placeholders. |
| One ebook page yields title, author, language, summary, licence and a working EPUB address | `Pride and Prejudice`: title, Jane Austen, `en-GB`, `schema:description`, CC0, `/ebooks/jane-austen/pride-and-prejudice/downloads/jane-austen_pride-and-prejudice.epub`; 30-page sample complete for all fields. |
| That EPUB downloads from a plain non-browser client with a contact User-Agent | Fresh `curl`, no cookies, UA `Lekto/0.1 (+https://github.com/Domingax/lekto; domingax@etik.com)`, `…?source=download` → 200 `application/epub+zip`, 831,931 bytes, valid EPUB. |
| The rate a walk must keep, and the honeypot rule, are written down | Serial, ≤1 request/second, back off on 429; `/honeypot` = one request → 24 h fail2ban; follow no arbitrary links. |
| The finding is written where the pipeline ticket can point at it | This note. |

## What was not tested

- The whole 4,142-page walk was not run; counts come from the sitemap and the
  field checks from three page samples (20 mixed, 50 published work pages, 30
  published pages including six translations; samples may overlap). The
  wall-clock figures are extrapolations at the stated rate, not a stopwatch
  over the full walk.
- Only two EPUBs were downloaded (one work, one translation). All 30 sampled
  published pages exposed the same three-link shape, but a future page could
  omit or rename the compatible EPUB; the adapter must skip a page with no
  `schema:contentUrl` rather than assume.
- `/honeypot` was deliberately not requested. Its effect is taken from
  Standard Ebooks' fail2ban configuration and the visible notice.
- The `?source=download` parameter is an implementation detail of the current
  site. The visible meta refresh is the fallback if it changes.
- The sitemap snapshot is dated 2026-11-30 and grows as books are published;
  the counts are a snapshot, not a constant.

## Sources

- Sitemap: <https://standardebooks.org/sitemap>
- Robots: <https://standardebooks.org/robots.txt>
- Example page: <https://standardebooks.org/ebooks/jane-austen/pride-and-prejudice>
- Example EPUB (needs `?source=download`): <https://standardebooks.org/ebooks/jane-austen/pride-and-prejudice/downloads/jane-austen_pride-and-prejudice.epub>
- Site source: [`config/fail2ban/filter.d/se.conf`](https://github.com/standardebooks/web/blob/master/config/fail2ban/filter.d/se.conf), [`config/fail2ban/jail.local`](https://github.com/standardebooks/web/blob/master/config/fail2ban/jail.local), [`templates/Header.php`](https://github.com/standardebooks/web/blob/master/templates/Header.php), [`www/ebooks/download.php`](https://github.com/standardebooks/web/blob/master/www/ebooks/download.php), [`lib/Constants.php`](https://github.com/standardebooks/web/blob/master/lib/Constants.php), [`lib/Enums/EbookDownloadSource.php`](https://github.com/standardebooks/web/blob/master/lib/Enums/EbookDownloadSource.php)
