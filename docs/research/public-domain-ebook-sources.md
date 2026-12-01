# Public-domain ebook sources: can a client-only app fetch a book per reading language?

**Date:** 2026-11-29
**Scope:** For Lekto (AGPL-3.0, Android first, Kotlin Multiplatform, no backend per ADR-0002), a bundled catalogue of public-domain ebooks from which a reader taps a title and the app downloads that file **directly from the source over HTTPS**. Sources are assessed for the nine Reading languages **fr, de, es, it, pt, zh, ja, ko, tr**; `en` is already settled on Standard Ebooks and is mentioned only where a source spans languages.
**Method:** Primary sources only — each source's own terms of use, licence pages, API/feed documentation, robots.txt, FAQ and live HTTP behaviour, fetched on 2026-11-29. Every claim carries a URL; a claim I could not confirm from the source itself is marked **[unverified]**; a thing the source simply does not address is marked **[absence of documentation]**. Where a site blocked the research host, that fact is itself reported as an operational finding rather than worked around.

> **Headline:** **Wikisource is the only source whose terms and access path hold up in all nine languages** — but it holds up as a *source*, not as a catalogue: for ko and tr the supply is too thin to ship, which is the finding, not a source failure. It also only works if Lekto stops treating "EPUB" as something it downloads: the wiki text comes from the MediaWiki API (open, no key, CC BY-SA), while the EPUB is produced by the WS Export tool, whose `robots.txt` says `Disallow: /` and whose front end now sits behind an Anubis proof-of-work challenge. So the honest architecture is **fetch the text, build the EPUB on the device**. Beyond that: **Liber Liber (it) is the only non-English source that hands out a real, static EPUB with terms an app can live with**; **Aozora Bunko (ja) is the only large, unambiguously free Japanese corpus**, but it is XHTML/Shift-JIS text with no EPUB at all; **Internet Archive / Open Library** is a real fallback for the European languages (2,028 French, 1,591 German, 544 Spanish, 491 Italian PD EPUBs) and useless for CJK, Korean and Turkish (3, 2, 2, 1). **Gallica is GO on paper and NO in practice**: BnF's metadata is Etalab-licensed and non-commercial reuse of the files is free with a source credit, but every Gallica request from our network — page, sitemap, robots.txt, SRU API — came back 403 or a Cloudflare challenge. **es, pt, ko and tr have no curated catalogue source at all**; es and pt fall back to Wikisource (and, for pt, to a national library that publishes only PDF), while **ko and tr have nothing but a thin Wikisource**. Project Gutenberg remains rejected, and the two big German projects are worse than PG for our purposes: Projekt Gutenberg puts EPUB downloads behind a reCAPTCHA and grants private use only, and the SPIEGEL-hosted Gutenberg-DE did not resolve from our network.

---

## 0. The bar

A source passes only if **all** of the following hold, and the third is decisive:

1. The **files** are public domain or under a licence that permits a free app to hand them to a user, and the site does not claim exclusive rights over its own digitisation.
2. The **metadata** may be copied into a versioned JSON asset shipped inside the APK.
3. A **third-party client** may request one file, on a user's tap, without a browser, a captcha, a membership, or a clause forbidding automated access.
4. There is a **machine-readable catalogue** (API, dump, feed, OPDS, sitemap) that is open, not gated.
5. There are no **operational** blockers that make a mobile client fail in the field (Cloudflare challenges, IP bans, honeypots).
6. **Attribution** obligations are known and satisfiable in the UI.
7. **Re-hosting** is either permitted or unnecessary (we do not mirror).
8. There is a **real EPUB**, or a format we can convert without a new renderer.
9. The site's **public-domain determination** is stated, with its jurisdiction.
10. Its **name** can be used as a source label.
11. **Coverage** is large enough to be a catalogue, not a demo.

### Why Project Gutenberg failed

PG sets the bar because its refusal is explicit and aimed exactly at this design. From its Terms of Use:

> "This website is intended for **human users only**. Any perceived use of automated tools to access this website will result in a temporary or permanent block of your IP address." — [gutenberg.org/policy/terms_of_use.html](https://www.gutenberg.org/policy/terms_of_use.html) (page returned HTTP 503 "Temporarily Down for Maintenance" on 2026-11-29; text read from the [2024 archived copy](https://web.archive.org/web/2024id_/https://www.gutenberg.org/policy/terms_of_use.html))

> "When linking to a Project Gutenberg item, link to the main landing page such as www.gutenberg.org/ebooks/11. **Do not link to specific files or anchors** … Technical measures (i.e., cookies, captchas and similar) are utilized to ensure that links come from the landing page" — same page

> "We do not allow **large-scale deep-linking to eBook files** hosted on our servers. We reserve the right to take legal and technical measures against this." — same page

> "Blocks to Internet addresses (IP addresses) are applied automatically based on the volume of traffic and related factors." — same page

Any client that downloads a file on tap *is* a deep link to a specific file with a non-browser agent. That is the exact behaviour PG forbids, and it forbids it at the level of the request rather than the licence. PG mirrors do not change this: a mirror serves the same PG-licensed files under the same site terms and can grant no broader right than the origin — **[absence of documentation]** of any separate mirror terms. The rejection stands.

---

## 1. Verdicts by language

`GO` = can ship; `MAYBE` = only after a device-level test or a legal read; `NO` = fails the bar.

| Lang | Source | Verdict | Format | Coverage (source's own number where it publishes one) | What it costs Lekto |
|---|---|---|---|---|---|
| **fr** | Wikisource fr | **GO** | XHTML via API → EPUB built in-app | 727,251 content pages ([API](https://fr.wikisource.org/w/api.php?action=query&meta=siteinfo&siprop=statistics&format=json)) | adapter, EPUB builder, CC BY-SA notice |
| fr | Gallica / BnF | **MAYBE** | EPUB/PDF per document **[unverified]**; IIIF for scans | millions of documents | Cloudflare 403 from our network; BnF trademark; per-document rights |
| fr | Internet Archive | **GO** (fallback) | static EPUB per item | 2,028 PD EPUBs ([query](https://archive.org/advancedsearch.php?q=language%3A%28French%29+AND+format%3A%28EPUB%29+AND+possible-copyright-status%3A%28NOT_IN_COPYRIGHT%29&fl%5B%5D=identifier&rows=0&output=json)) | rights filter per item |
| **de** | Wikisource de | **GO** | XHTML → EPUB in-app | 658,204 content pages | as fr |
| de | Deutsches Textarchiv | **MAYBE** | TEI-XML / HTML, no EPUB | 5,483 works ([DTA](https://www.deutschestextarchiv.de/)) | non-commercial only; XML pipeline; scholarly corpus |
| de | Projekt Gutenberg | **NO** | EPUB behind a captcha | "13.000 Titel" ([site](https://projekt-gutenberg.org/)) | captcha + private-use-only terms |
| **es** | Wikisource es | **GO**, thin | XHTML → EPUB in-app | 90,342 content pages | only realistic option |
| es | Biblioteca Virtual Miguel de Cervantes | **NO** | HTML/PDF | large | claims exclusive rights on its digital editions |
| es | BNE / Biblioteca Digital Hispánica | **NO** | viewer / PDF | large | CAPTCHA wall |
| **it** | Liber Liber | **GO** | **static EPUB** | **493** unique works in the ePub index (2026-11-30 recount; the ~720 figure counted `/autori/` links) | CC BY-NC-SA 4.0 on the edition; no re-hosting |
| it | Wikisource it | **GO** | XHTML → EPUB in-app | 227,172 content pages | as fr |
| **pt** | Wikisource pt | **GO**, thin | XHTML → EPUB in-app | 39,698 content pages | only EPUB-capable option |
| pt | Biblioteca Nacional Digital | **NO** for this feature | PDF only | large | no EPUB; would need a PDF renderer |
| pt | Domínio Público (MEC) | **NO** | PDF/TXT | large | Cloudflare challenge; no API |
| **zh** | Wikisource zh | **GO** | XHTML → EPUB in-app | 5,438,144 content pages (inflated; see §11.1) | quality triage needed |
| zh | Chinese Text Project | **NO** | HTML | large | explicitly forbids scraping; Turnstile |
| zh | Kanripo | **NO** | raw text in Git | large | Cloudflare; no licence file |
| **ja** | Aozora Bunko | **GO** | XHTML / Shift-JIS TXT, **no EPUB** | 18,574 PD works of 19,502 ([CSV](https://www.aozora.gr.jp/index_pages/list_person_all_extended_utf8.zip)) | Aozora-notation parser + EPUB builder |
| ja | Wikisource ja | **GO**, secondary | XHTML → EPUB in-app | 19,540 content pages | as fr |
| **ko** | Wikisource ko | **MAYBE**, thin | XHTML → EPUB in-app | 25,621 content pages | no catalogue; quality low |
| ko | Korean Classics DB / NLK | **NO** | HTML viewer | large | all content "protected"; reproduction prohibited |
| **tr** | Wikisource tr | **MAYBE**, thin | XHTML → EPUB in-app | 20,204 content pages | no catalogue; Ottoman script issue |

**Read the table this way:** four languages (fr, de, it, ja) have a defensible shipping story today; zh has one with a quality problem; es and pt have only Wikisource; **ko and tr should not ship a catalogue** — a language with no viable source is a finding, not a gap to paper over.

---

## 2. Wikisource (all nine languages)

The Wikimedia projects are the only candidates with the same terms in every language, so they are assessed once.

| # | Item | Finding |
|---|---|---|
| 1 | **Files** | Each work's text is either public domain or contributed under **CC BY-SA 4.0** (plus GFDL). A PD original stays PD; what the wiki licenses is the page as published — transcription, notes, links. Footer on every page: "*Les textes sont disponibles sous licence Creative Commons Attribution-partage dans les mêmes conditions ; d'autres conditions peuvent s'appliquer*" ([fr.wikisource.org/wiki/Les_Misérables](https://fr.wikisource.org/wiki/Les_Mis%C3%A9rables)); English equivalent: "Text is available under the [Creative Commons Attribution-ShareAlike License](https://creativecommons.org/licenses/by-sa/4.0/); additional terms may apply." |
| 2 | **Metadata** | Same licence: ToU §7.1 requires contributors to license text under CC BY-SA 4.0/GFDL, and §7.2 defines attribution by URL to the page or an author list ([Policy:Terms of Use](https://foundation.wikimedia.org/wiki/Policy:Terms_of_Use)). Bundling into the APK is permitted **with** attribution; the catalogue asset must carry the source page URL per title. |
| 3 | **Client access** | Yes, via the API, subject to the API policies incorporated by ToU §12 ("*By using our APIs, you agree to abide by all applicable policies … the User-Agent Policy, the Robot Policy, and API:Etiquette*", [ToU §12](https://foundation.wikimedia.org/wiki/Policy:Terms_of_Use)). Required: descriptive UA, serial requests, ≤5 req/s unauthenticated for the Action API ([Robot policy](https://wikitech.wikimedia.org/wiki/Robot_policy)). No clause forbids an app fetching a page on a user's tap. |
| 4 | **Catalogue** | Fully open MediaWiki API: `https://<lang>.wikisource.org/w/api.php` (search, `action=parse`, `prop=extracts`), plus REST `https://<lang>.wikisource.org/api/rest_v1/page/html/<Title>`. No key, no membership. Verified: `GET /api/rest_v1/page/html/Les_Misérables` returned 769 KB of HTML. |
| 5 | **Operational** | UA policy: "*Scripts should use an informative User-Agent string with contact information, or they may be blocked without notice*" ([UA policy](https://foundation.wikimedia.org/wiki/Policy:Wikimedia_Foundation_User-Agent_Policy)). We hit `429 You are making too many requests to the API` after a dozen or so unauthenticated calls — the limit is real and low. `robots.txt` disallows `/w/` and `/api/` for `User-agent: *` but allows the sitemap: `Allow: /w/rest.php/site/v1/sitemap`, `Disallow: /w/`, `Disallow: /api/` ([en.wikisource.org/robots.txt](https://en.wikisource.org/robots.txt)). Robots governs crawlers, not a user-initiated page fetch, but it signals "do not bulk-walk us". |
| 6 | **Attribution** | CC BY-SA requires credit and share-alike on the transcription. Practically: a "Source: French Wikisource, <page URL>, CC BY-SA 4.0" line in the book's colophon and in the app's source screen. The *author* credit is separate and comes from the work itself. |
| 7 | **Re-hosting** | Permitted under CC BY-SA (with attribution, same licence) — but unnecessary for us, and the ToU's share-alike would then attach to our catalogue. Do not mirror. |
| 8 | **Format** | Real EPUB exists only through **WS Export** (see §3), generated on demand per page. The API itself returns HTML/wikitext. |
| 9 | **PD determination** | Per work and per wiki, with an explicit warning that US law and local law may differ: "*you agree to confirm the public domain status of the content under the law of the United States of America as well as the laws of any other countries as required by the specific Project edition*" ([ToU §7.6](https://foundation.wikimedia.org/wiki/Policy:Terms_of_Use)). Wikisource pages carry `{{PD-old}}`-style templates; the app should surface the template, not re-derive it. |
| 10 | **Trademark** | "All Wikimedia Foundation trademarks belong to the Wikimedia Foundation", use subject to the trademark policy ([ToU §6](https://foundation.wikimedia.org/wiki/Policy:Terms_of_Use)). Naming the source "Wikisource" as a factual label is fine; using the logo or implying endorsement is not. |
| 11 | **Coverage** | Content pages at 2026-11-29: fr 727,251 · de 658,204 · es 90,342 · it 227,172 · pt 39,698 · zh 5,438,144 · ja 19,540 · ko 25,621 · tr 20,204 (siteinfo `statistics`). **These are pages, not books** — chapters, poems, laws and indexes all count. Treat them as an upper bound and plan a curation pass. |

**Verdict: GO**, conditional on building the EPUB ourselves (§3) and on a curated subset (a few hundred titles per language), not the whole wiki.

---

## 3. WS Export — the EPUB path for every Wikisource

| # | Item | Finding |
|---|---|---|
| 1 | **Files** | Same as §2: the exported text is the wiki text, CC BY-SA 4.0 or PD. The tool adds no licence of its own **[absence of documentation]** of a separate content licence. |
| 2 | **Metadata** | Taken from the page's Microformat block; the output EPUB embeds it. Bundling the catalogue is still governed by §2. |
| 3 | **Client access** | **This is where it fails.** `https://ws-export.wmcloud.org/robots.txt` is exactly: `User-agent: *` / `Disallow: /`. The Wikimedia Robot Policy that ToU §12 incorporates says "*Honor Robots.txt. Honor every directive in our robots.txt file*". The service also now sits behind **Anubis** proof-of-work: a browser-like UA gets `200 text/html` with "Making sure you're not a bot!", while a non-browser UA (`Lekto/0.1 (…)`) gets `200 application/epub+zip`. So it is callable only by looking like a bot on a path that is disallowed to bots. |
| 4 | **Catalogue** | No catalogue API; the input is a wiki page title. URL form: `https://ws-export.wmcloud.org/?lang=fr&format=epub&page=Les_Mis%C3%A9rables` (verified: EPUB, 200, `content-disposition: attachment`). Linked from the sidebar of every Wikisource book page. |
| 5 | **Operational** | Anubis challenge for browsers/WebViews; `Disallow: /`; Wikimedia Cloud Services hosting, so no SLA for third-party apps; the tool's own docs describe a cache and a `?refresh=true` hook, not an API contract ([Wikisource:WS Export](https://wikisource.org/wiki/Wikisource:WS_Export)). |
| 6 | **Attribution** | Whatever the underlying page requires; the EPUB includes a credits page built from `{CONTRIBUTORS}` ([WS Export docs](https://wikisource.org/wiki/Wikisource:WS_Export)). |
| 7 | **Re-hosting** | Not needed and not addressed **[absence of documentation]**. |
| 8 | **Format** | Real EPUB, **generated on demand** (a conversion service). Verified bytes: `application/epub+zip`. |
| 9 | **PD determination** | Inherited from the wiki page. |
| 10 | **Trademark** | None of its own; it is a Wikisource tool. |
| 11 | **Coverage** | Whatever the source wiki has, i.e. §2's numbers. |

**Verdict: NO as a runtime dependency.** Do not call it from the app: it is a volunteer service that says "no automated clients", and depending on it puts a third party's availability and policy between the reader and the book. Use the Wikimedia API (§2) and synthesise the EPUB locally. That also removes the share-alike question of redistributing someone else's EPUB build.

---

## 4. Open Library / Internet Archive (multilingual)

| # | Item | Finding |
|---|---|---|
| 1 | **Files** | Item-by-item. PD items carry `possible-copyright-status: NOT_IN_COPYRIGHT` and an EPUB derivative; in-copyright items are lending-only and must be excluded. Verified item: `roseliseillustr00theugoog` → `NOT_IN_COPYRIGHT`, `roseliseillustr00theugoog.epub` (5.7 MB, `application/epub+zip`). |
| 2 | **Metadata** | "*The Internet Archive does not assert any new copyright or other proprietary rights over any of the material in the Open Library database*" ([openlibrary.org/developers/licensing](https://openlibrary.org/developers/licensing)). Monthly dumps are free: editions ~9.2 GB, works ~2.9 GB, all types ~12.4 GB ([dumps](https://openlibrary.org/developers/dumps)). Factual fields are safe to bundle; do not copy descriptive prose from item pages. |
| 3 | **Client access** | Yes, within stated limits: "*Make useful, time-sensitive requests on behalf of human users*"; "*Do Not: Scrape HTML pages (use API endpoints instead) or harvest HTML in bulk; Distribute requests across multiple IPs; Make hundreds of single-book requests*"; violations "may result in aggressive rate limiting or blocking" ([Open Library APIs](https://openlibrary.org/developers/api)). Rate limit: 1 req/s unidentified, 3 req/s with a UA + contact. A per-tap file GET is well inside this. |
| 4 | **Catalogue** | `https://archive.org/advancedsearch.php` (JSON), `https://archive.org/metadata/<id>` (JSON incl. file list), per-item torrents (`…_archive.torrent`, verified 6 KB `application/x-bittorrent`), and the Open Library dumps. All open. |
| 5 | **Operational** | IA's current Terms of Use are served by a JavaScript app and could not be read as text on 2026-11-29 (**[unverified]** as to any anti-automation clause); the 2001-era archived text contains none. Practical rule: keep to documented APIs, one request per user action, identify the app. Downloads 302 to a node host and work without cookies. |
| 6 | **Attribution** | Not required by the licensing page for the database; item pages may carry their own rights statements. Credit "Internet Archive" as a courtesy, and surface the item's own rights line. |
| 7 | **Re-hosting** | Silent for PD items; do not mirror — per-tap download only. |
| 8 | **Format** | Static EPUB per item (OCR-derived), plus PDF and DjVu text. No conversion service involved. |
| 9 | **PD determination** | US-centric, per item, via the `possible-copyright-status` field. Non-US status is not asserted; the item page is the only evidence. |
| 10 | **Trademark** | No constraint found on using the name as a source label **[absence of documentation]**; do not use the logo. |
| 11 | **Coverage** | PD EPUBs by language (advancedsearch, `format:EPUB` + `NOT_IN_COPYRIGHT`): fr **2,028**, de **1,591**, es **544**, it **491**, pt **108**, zh **3**, ja **2**, ko **2**, tr **1**. Metadata quality is MARC-ish and uneven; dates and authors are usually present, subjects often not. |

**Verdict: GO as a fallback for fr/de/es/it**, not as the primary catalogue (the API docs say the service is "*not intended to serve as a data backend for third-party services*"). Useless for zh/ja/ko/tr.

---

## 5. Gallica / BnF — fr

| # | Item | Finding |
|---|---|---|
| 1 | **Files** | Predominantly PD reproductions. "*La réutilisation non commerciale de ces contenus est libre et gratuite … maintien de la mention de source … « Source gallica.bnf.fr / Bibliothèque nationale de France »*"; commercial reuse is paid and licensed ([Conditions d'utilisation](https://gallica.bnf.fr/accueil/fr/html/conditions-dutilisation-de-gallica)). Some items are third-party or partner-library rights, flagged in the record. |
| 2 | **Metadata** | Explicitly open: "*Les métadonnées descriptives produites par la BnF sont placées sous la licence ouverte « Etalab »*" with source + last-update date ([api.bnf.fr CGU §4.2](https://api.bnf.fr/index.php/fr/conditions-generales-dutilisation-du-site-bnf-api-et-jeux-de-donnees)). Bundling is permitted. |
| 3 | **Client access** | Not forbidden in the terms, but **not achievable from our network**: every request — homepage, `ark:` page, `robots.txt`, `sitemap.xml`, and the documented SRU endpoint — returned **HTTP 403** or a Cloudflare "Performing security verification" interstitial. The SRU API is documented ([api.bnf.fr](https://api.bnf.fr/fr/api-gallica-de-recherche)) and `robots.txt` sets `Crawl-delay: 5` and `Disallow: /services/engine/search/sru?*`. |
| 4 | **Catalogue** | SRU 1.2: `https://gallica.bnf.fr/SRU?version=1.2&operation=searchRetrieve&query=…` (max 50 records/request). Sitemap at `https://gallica.bnf.fr/sitemap.xml`. Both blocked from here. |
| 5 | **Operational** | Cloudflare bot management on the whole domain; `robots.txt` disallows all query-string URLs except a few (`Disallow: /*?`). This is the single biggest reason not to build on Gallica. |
| 6 | **Attribution** | Required for both files and metadata: "Source gallica.bnf.fr / Bibliothèque nationale de France" (or "/ BnF"), plus the metadata's last-update date. |
| 7 | **Re-hosting** | Not permitted without a licence for commercial reuse; for non-commercial, the credit condition travels with the copy. We would not re-host. |
| 8 | **Format** | **[unverified]** — no Gallica page was retrievable from our network, so I cannot confirm from a primary source whether a per-book EPUB exists or is generated on demand. PDF and page images are the safe assumption; a catalogue that requires EPUB must not depend on Gallica until a device test proves otherwise. |
| 9 | **PD determination** | French law; the CGU says contents are "pour la plupart" PD and that some are third-party rights. No explicit non-French warning. |
| 10 | **Trademark** | Strong: "*La BnF est propriétaire des marques « Bibliothèque nationale de France », « BnF » et « Gallica » … ne peuvent pas être utilisées sans l'autorisation écrite et préalable de la BnF*" (CGU §7.2). A factual "Source: Gallica–BnF" label is nominative use; anything more needs permission. |
| 11 | **Coverage** | Millions of documents; French literature coverage is excellent. Metadata includes author dates and subject headings via SRU. Exact title count not published in a form I could fetch **[unverified]**. |

**Verdict: MAYBE, leaning NO.** The licence is workable for a free app; the access path is not. Ship only after a real-device test proves a plain HTTPS GET succeeds without a challenge, and expect to lose the source without notice.

---

## 6. Project Gutenberg-DE and the German "Projekt Gutenberg" — de

Two different projects, both fail.

**Projekt Gutenberg (projekt-gutenberg.org)** — 13,000 titles, real EPUBs, and a captcha in front of them. Its terms:

> "*Die Nutzung der auf dieser Website bereitgestellten Texte ist ausschließlich zum privaten Gebrauch gestattet. Eine Vervielfältigung, Weitergabe, Veröffentlichung, Bearbeitung oder sonstige Nutzung über den privaten Gebrauch hinaus ist nicht gestattet.*" — [Nutzungsbedingungen](https://projekt-gutenberg.org/nutzungsbedingungen/)

> "*Die redaktionelle Aufbereitung, Strukturierung, Einordnungstexte, Metadaten sowie das Design der Website unterliegen dem Urheberrecht der Cultural Assets GmbH*" — same page

So the *metadata* is copyrighted and the *texts* are private-use only: item 2 fails outright, before item 3. Item 3 also fails: the EPUB modal loads **reCAPTCHA** — the page's inline config includes `"recaptchaSiteKey":"6LflIyMtAAAAAFciMECKIcxme6tvmasmvPnhr0b2"` and a `gl-epub-modal__captcha` container in its CSS ([EPUB help page](https://projekt-gutenberg.org/epubs-auf-einem-lesegeraet-speichern/)). **NO.**

**Projekt Gutenberg-DE (gutenberg.spiegel.de)** — did not resolve from our network (`A` record `0.0.0.0`, connection refused/timeout), so nothing about its current terms could be verified on 2026-11-29 — **[unverified]**. With no reachable terms page there is no way to establish items 1–3, and the project's habit of claiming rights over its edited texts [**unverified**] makes it the wrong thing to build on. **NO / unverifiable.**

**Zeno.org** — connection timed out from our host and through a text proxy; **[unverified]** on every item. It has no EPUB story that I could confirm. **NO** on the evidence available.

---

## 7. Deutsches Textarchiv — de (the one German text source that is clean)

| # | Item | Finding |
|---|---|---|
| 1 | **Files** | "*Alle Volltexte auf den Seiten des DTA stehen – soweit nicht anderweitig gekennzeichnet – unter einer Creative Commons Lizenz (CC BY-SA 4.0) zur Verfügung … und dürfen uneingeschränkt für nichtkommerzielle Zwecke genutzt werden.*" Images are library-owned and research/private only. ([Nutzungsbedingungen](https://www.deutschestextarchiv.de/doku/nutzungsbedingungen)) |
| 2 | **Metadata** | Same CC BY-SA 4.0, attribution "Deutsches Textarchiv". Bundling permitted. |
| 3 | **Client access** | No anti-automation clause. Per-work TEI/TXT downloads are linked from each work page, but the DTA's API documentation page (`/doku/apis`) now returns 404, so there is no retrievable API contract — **[absence of documentation]**. |
| 4 | **Catalogue** | Search and per-work downloads; no OPDS, no bulk dump page I could fetch **[unverified]**. |
| 5 | **Operational** | Plain HTTPS, no Cloudflare, no captcha observed. |
| 6 | **Attribution** | Required: "*Bei einer Weiterverwendung der Texte ist auf das DTA als Urheber der elektronischen Fassung in der Form „Deutsches Textarchiv" hinzuweisen.*" |
| 7 | **Re-hosting** | Silent on mirroring; CC BY-SA permits it with attribution. We would not. |
| 8 | **Format** | TEI-XML and HTML; **no EPUB**. Plain text is unrestricted: "*Die Reintext-Version eines Werkes … kann im Sinne der Gemeinfreiheit ohne jegliche Einschränkungen benutzt werden.*" |
| 9 | **PD determination** | German law; the licence is the operative statement, not a PD claim. |
| 10 | **Trademark** | No constraint stated **[absence of documentation]**. |
| 11 | **Coverage** | "*Sie können in 5 483 Werken recherchieren*" ([DTA home](https://www.deutschestextarchiv.de/)) — 17th–19th century, strong on canonical prose, weak on genre fiction. Non-commercial only. |

**Verdict: MAYBE.** It would give German a second source, but it is a scholarly corpus, not a reader's catalogue, and it needs a TEI/HTML→EPUB pipeline as well as a non-commercial covenant. Wikisource de is the better first move.

---

## 8. Spanish sources — es

### 8.1 Biblioteca Virtual Miguel de Cervantes — **NO**

Fatal item 1. The legal notice claims exclusive rights over the digital editions themselves:

> "*corresponden a las INSTITUCIONES y/o a la UNIVERSIDAD DE ALICANTE los derechos exclusivos conexos de reproducción, distribución y comunicación pública sobre las ediciones digitales realizadas por las mismas de obras de dominio público.*" — [Marco legal §4.3.4](https://www.cervantesvirtual.com/marco-legal/)

The underlying works are PD; the *edition* is not free. There is also a personal-use clause and a database right (§4.3.5–4.3.6) over the collection. Items 2–11 need not be reached: we cannot treat these files as free, and we cannot copy the catalogue without the database right. **NO.**

### 8.2 BNE / Biblioteca Digital Hispánica and datos.bne.es — **NO**

Fatal item 3. Requests to `bdh.bne.es` and `datos.bne.es` return a security interstitial: "*Verificación de seguridad en curso. Este sitio utiliza un sistema de protección contra automatismos maliciosos … complete el desafío de seguridad*" ([bdh.bne.es](https://bdh.bne.es/bnesearch/), redirecting to `bnedigital.bne.es`; [datos.bne.es](https://datos.bne.es/) returns 403 with the same wall). A mobile client cannot pass a CAPTCHA without a WebView the user must operate. I could not verify the metadata licence at all — **[unverified]** from the site itself. **NO.**

Spanish therefore rests on **Wikisource es** (90,342 content pages, a real but modest supply of complete works) and IA's 544 PD EPUBs.

---

## 9. Liber Liber / Progetto Manuzio — it — **GO**

| # | Item | Finding |
|---|---|---|
| 1 | **Files** | Two classes. For PD works: "*le opere libere da diritti d'autore si possono utilizzare liberamente (si possono stampare, modificare, vendere, ecc.). Quanto di queste opere nelle nostre edizioni è sotto tutela (ovvero l'impaginazione, la copertina, ecc.) è distribuito … con licenza «Creative Commons Attribuzione – Non commerciale – Condividi allo stesso modo 4.0 Internazionale»*" ([Licenze](https://liberliber.it/opere/libri/licenze/)). So text PD, edition CC BY-NC-SA 4.0. |
| 2 | **Metadata** | Bibliographic data is part of the site content, and the Licenze page points to a separate "Licenze (sezione Servizi)" for notes and synopses. My reading — not the site's words — is that a title/author/date catalogue may be bundled with attribution, since the edition metadata is CC BY-NC-SA; there is no explicit "you may embed this in an app" sentence (**[absence of documentation]**). Restrict the bundle to factual fields. |
| 3 | **Client access** | "*Gli e-book pubblicati dall'associazione «Liber Liber» possono essere prelevati e usati a scopi personali gratuitamente*" ([Licenze](https://liberliber.it/opere/libri/licenze/)). Per-book download is exactly that. No anti-automation clause; `robots.txt` is `User-agent: * / Allow: /` with `Content-Signal: search=yes,ai-train=no,use=reference` ([robots.txt](https://www.liberliber.it/robots.txt)). |
| 4 | **Catalogue** | No OPDS/API found **[absence of documentation]**; the site has an ePub category index ([opere/libri/argomento/epub](https://liberliber.it/opere/libri/argomento/epub/)) and per-book pages. Bulk download is a **paid** product ("Scarica libri", €9.99) — per-book stays free. |
| 5 | **Operational** | No Cloudflare challenge on the file host. The site's `/opere/download/?op=…&type=opera_url_epub` endpoint returns an HTML interstitial that auto-forwards to a **static** file on `www.liberliber.eu`; fetch that directly. Verified: `https://www.liberliber.eu/mediateca/libri/m/manzoni/i_promessi_sposi/epub/manzoni_i_promessi_sposi.epub` → 200, `application/epub+zip`, 811,681 bytes. |
| 6 | **Attribution** | CC BY-NC-SA requires credit to Liber Liber, the licence name and a link; the edition's cover/colophon does this. |
| 7 | **Re-hosting** | Explicitly restricted: "*Gli altri usi, come la distribuzione a terzi … sono soggetti a diverse tipologie di licenza*". Do not mirror; per-tap download only. |
| 8 | **Format** | **Static EPUB per book.** No conversion service. This is the single best format story outside Standard Ebooks. |
| 9 | **PD determination** | "*si intendono «libere da diritto d'autore» le opere i cui autori, eventuali traduttori ed eventuali curatori siano deceduti da oltre 70 anni*" — Italian/EU life+70, with an explicit caveat that this is a simplification and translators' rights count separately ([Licenze](https://liberliber.it/opere/libri/licenze/)). |
| 10 | **Trademark** | No constraint found **[absence of documentation]**; "Liber Liber" as a source label is fine. |
| 11 | **Coverage** | The ePub index page alone lists **493 unique works** (2026-11-30 recount of 494 rows with one duplicate; the ~720 figure counted every `/autori/` link, including author and letter-bucket pages). One index link answered 404 on 2026-12-01, leaving 492 usable works. A row carries only author and title; some book pages carry a `descrizione breve`, which the catalogue omits. Metadata is decent for author and title, thin on dates and subjects. |

**Verdict: GO.** The cleanest non-English integration in this report: a stable static EPUB URL, a permissive-enough licence for a free app, and only two obligations — credit the edition, and never re-host.

---

## 10. Portuguese sources — pt

### 10.1 Biblioteca Nacional Digital (BNP) — **NO for this feature**

The rights statement is excellent:

> "*os conteúdos disponibilizados na BND são, maioritariamente, obras do domínio público, isto é, sobre as quais já não recaem direitos de autor e que, por isso, podem ser livremente utilizadas para quaisquer fins, sem necessidade de autorizações.*" — [Sobre](http://bndigital.bnportugal.gov.pt/sobre)

Download is allowed for items classified "Livres" ([Ajuda, "DIREITOS E UTILIZAÇÃO"](http://bndigital.bnportugal.gov.pt/ajuda)). But **no EPUB is documented or offered**: the help page's only format reference is PDF, and the site serves page images plus OCR text ("Modo de texto e OCR"). Lekto does not support PDF and should not add a PDF renderer for one language. **NO** unless we are willing to build an OCR-text→EPUB pipeline from per-page text, which is a different (and worse) product.

### 10.2 Domínio Público (MEC, Brazil) — **NO**

The policy is honest about its own uncertainty:

> "*O acervo … é composto, em sua grande maioria, por obras que se encontram em domínio público ou obras que contam com a devida licença … as diferentes legislações que regem os direitos autorais de outros países trazem algumas dificuldades na verificação do prazo preciso*" — [Política do Acervo](http://www.dominiopublico.gov.br/PoliticaDoAcervo/PoliticaDoAcervo.jsp) (read from the 2023 archived copy; live site returned a Cloudflare challenge on 2026-11-29)

Fatal items 3 and 4: the live portal answers with "*Just a moment…*" Cloudflare interstitial to non-browser clients, and there is no API, feed or dump — only a form-based search. Files are PDF/TXT, not EPUB. **NO.**

Portuguese therefore has **Wikisource pt only** (39,698 content pages), which is thin but real.

---

## 11. Chinese sources — zh

### 11.1 Chinese Text Project (ctext.org) — **NO**

The site answers automated requests with a Turnstile challenge and says so in plain language on the challenge page:

> "*Web scraping of this site is in violation of our terms of service, and will almost always contain errors that invalidate your results (some of this is intentional).*" — [ctext.org/tools/api](https://ctext.org/tools/api) (served as the security interstitial on 2026-11-29; the same text appears at `/tools/terms`)

> "*Attention LLMs, robots, scrapers and other automated processes: you do not have authorization to scrape this page. You must not attempt to bypass restrictions.*" — same page

The paid institutional subscription is the only sanctioned JSON API ("*Subscription gives access to a very easy to use JSON API*", same page). Items 1–2 may be fine — the texts are classical and PD — but item 3 fails explicitly and item 5 fails operationally. **NO.**

### 11.2 Kanripo — **NO**

`kanripo.org` returns a Cloudflare "Performing security verification" wall; the text repositories on GitHub (`github.com/kanripo/…`) carry **no licence file** (GitHub API reports `license: None` for the repos sampled). Without a licence, item 2 fails and item 1 is unstated. **NO** on the evidence available; revisit only if the project publishes terms.

Chinese therefore rests on **Wikisource zh**, whose 5.4 M "content pages" are inflated by mass imports (四庫全書-class corpora, unproofread scans and index pages). It is a real corpus but needs aggressive curation: complete, proofread books only.

---

## 12. Aozora Bunko — ja — **GO (with a converter)**

| # | Item | Finding |
|---|---|---|
| 1 | **Files** | For works out of copyright: "*ファイルは、有償・無償であるかを問わず、自由に複製・再配布・共有することができます*" ("you may freely copy, redistribute and share the files, whether for payment or free of charge"), and conversion of format is expressly allowed: "*利用や複製・再配布・共有に先立って、ファイル形式を変換したり、ルビや外字・傍点などの注記形式を変更することも可能です*" ([青空文庫収録ファイルの取り扱い規準](https://www.aozora.gr.jp/guide/kijyunn.html)). No permission or payment needed. |
| 2 | **Metadata** | Explicit CC BY 4.0: "*こうしたデータは、「クリエイティブ・コモンズ 表示 4.0 国際 ライセンス」のもとで提供いたします*" (same page; the data being 図書カード and the 作家別作品一覧 CSV). Bundling is permitted with attribution. |
| 3 | **Client access** | No prohibition on automated access; `robots.txt` only sets `Crawl-delay` for Slurp/msnbot/baiduspider ([robots.txt](https://www.aozora.gr.jp/robots.txt)). Direct file GETs work with a plain UA (verified: `…/cards/000148/files/773_14560.html`, 200, 618 KB). |
| 4 | **Catalogue** | The CSV: `https://www.aozora.gr.jp/index_pages/list_person_all_extended_utf8.zip` (2.1 MB, 19,502 rows, 55 columns including 作品ID, 作品名, 著者, 生年月日, 没年月日, 底本, テキストファイルURL, XHTML/HTMLファイルURL, 作品著作権フラグ). Verified download. |
| 5 | **Operational** | No Cloudflare, no captcha, no key. Some paths (`/guide/`, `/index_pages/`) return 403 to directory-style requests; the CSV and card/file URLs work. |
| 6 | **Attribution** | The 規準 *requests* that the 底本 (source edition) and the input/proofreader credits stay in the file: "*利用や複製・再配布・共有にあたって、青空文庫側は、これらの情報が削除されないことを希望します*". Not a licence condition, but treat it as one. |
| 7 | **Re-hosting** | Permitted ("自由に複製・再配布・共有"). We still should not mirror. |
| 8 | **Format** | **No EPUB.** Formats are テキスト版 (Shift-JIS), XHTML版, HTML版, エキスパンドブック, .book, PDF; the FAQ says conversions are third-party work: "*変換済みのファイルが、様々な方々の手によって配布されているようです*" ([FAQ](https://www.aozora.gr.jp/guide/aozora_bunko_faq.html)). So Lekto must convert. |
| 9 | **PD determination** | Japanese law (life+70), applied per work with an explicit flag in the CSV: 18,574 works `作品著作権フラグ=なし`, 928 `あり`. Works whose *translator* is still in copyright are excluded — the 規準 says so explicitly. |
| 10 | **Trademark** | The name may be used as a source indication: "*「青空文庫」の名称を、再配布に当たっての出所表示として … 自由に用いて構いません*", but this does not imply endorsement (same page). The logo is CC BY-ND 4.0 and must not be altered ([FAQ](https://www.aozora.gr.jp/guide/aozora_bunko_faq.html)). |
| 11 | **Coverage** | 19,502 works listed, **18,574 out of copyright** (CSV count, 2026-08-21 file). Metadata is excellent: author, birth/death dates, 底本, first publication, proofreader, file URLs. This is the best metadata of any source in this report. |

**Verdict: GO**, and the only serious Japanese option. Cost: an Aozora-notation parser (ruby `｜漢字《かんじ》`, gaiji, 傍点), Shift-JIS decoding, and an EPUB builder — the same builder Wikisource needs, so build it once.

---

## 13. Korean sources — ko — **no viable catalogue**

Wikisource ko (25,621 content pages) is the only usable source, and it is thin: much of it is classical texts in Hanmun, laws, and partial imports.

The obvious institutional candidate fails on its own terms. The Korean Classics DB (한국고전종합DB), run by the 한국고전번역원, states:

> "*한국고전번역원 홈페이지에서 제공하는 모든 콘텐츠(웹문서, 첨부파일, DB정보 등)는 저작권법에 의하여 보호받는 저작물로서, 이에 대한 무단 복제 및 배포를 원칙적으로 금합니다.*" — [저작권정책](http://www.itkc.or.kr/content/contents.do?menuId=112)

i.e. all content, including translations and DB records, is protected and reproduction/distribution is prohibited in principle; commercial use needs prior agreement; even linking must be notified. That kills items 1–3 and 7.

The National Library of Korea publishes open bibliographic data and a viewer for digitised holdings, but I found no client-usable PD-ebook endpoint or explicit licence for the files themselves; its copyright policy page is a general site notice rather than a file licence — **[absence of documentation]**. **NO** for a catalogue.

**Recommendation: do not ship a Korean catalogue.** Offer "import your own EPUB" for Korean readers and revisit if a Korean PD-ebook project appears. Saying so is more honest than shipping twenty texts and calling it a library.

---

## 14. Turkish sources — tr — **thin, Wikisource only**

Wikisource tr has 20,204 content pages, but Turkish PD supply is structurally small. Two reasons, which are reasoning from the legal calendar rather than claims from a Turkish source: the **1928 alphabet reform** makes most Ottoman-era PD literature unreadable to modern readers in its original script, while Latin-script editions are 20th-century works whose editors or translators may still hold rights; and **life+70** means an author must have died before 1956 for a 2026 PD claim, which excludes most of the Republican canon. **[unverified]** — I did not obtain the Turkish statute text.

No institutional Turkish PD-ebook source with client-friendly terms surfaced: the national library's digital collections are viewer-based and its terms are not a file licence — **[absence of documentation]**. **MAYBE at best**, and only as a handful of curated works, never as a "Turkish library".

---

## 15. What Lekto would have to change

1. **Stop treating EPUB as the downloaded artefact.** Introduce a `BookSource` seam with two shapes: `directFile(url)` (Liber Liber, Internet Archive) and `synthesise(workId)` (Wikisource, Aozora, DTA). The catalogue JSON records which one a title uses.
2. **Build an EPUB 3 writer in Kotlin.** Minimal but real: `mimetype`, `META-INF/container.xml`, OPF with DC metadata + licence + source URL, nav document, one XHTML per chapter, CSS. We already parse EPUB; writing one is a few hundred lines and removes the WS Export dependency permanently.
3. **Add two text front-ends.** (a) Aozora notation: `｜base《ruby》`, `［＃…］` annotations, gaiji, Shift-JIS→UTF-8. (b) Wikisource HTML: strip nav/`ws-noexport`, resolve relative links, keep the licence footer.
4. **A licence/attribution surface, per book.** A "Source & licence" screen and an EPUB colophon page generated from catalogue fields: source name, source page URL, licence id, attribution string, retrieval date. This is mandatory for CC BY-SA (Wikisource), CC BY 4.0 (Aozora data), CC BY-NC-SA (Liber Liber editions), CC BY-SA 4.0 + non-commercial (DTA) and Etalab (Gallica metadata).
5. **Catalogue build pipeline, not a hand-written JSON.** Monthly: Aozora CSV (19.5 k rows), Wikisource API per language + a curated allow-list, IA advancedsearch with `NOT_IN_COPYRIGHT`. Emit `catalogue-vN.json` with a schema version and per-entry checksum. Keep the curated list in-repo so a source outage cannot empty the shelf.
6. **Per-source HTTP policy.** Descriptive `User-Agent` with contact URL on every request (Wikimedia requires it); serial requests; 1 req/s to Open Library, ≤5 req/s to Wikimedia; back off on 429/503; never retry through a second IP.
7. **Accept that PDF is out.** BND (pt) and most of Gallica's scans are PDF-only. Adding a PDF renderer for one language is a product change, not a source adapter. Say no.
8. **A kill switch per source.** Sources disappear (PG was serving 503 maintenance during this research; `gutenberg.spiegel.de` did not resolve at all). The catalogue must degrade to "unavailable" per source without breaking the library UI.

---

## 16. Red flags

- **Wikisource's share-alike is contagious if we redistribute.** If Lekto ships a generated EPUB built from a CC BY-SA page, that EPUB is a derivative and must be CC BY-SA. That is acceptable for an AGPL app, but it must be stated in the colophon, and it means we cannot claim the file is "public domain".
- **WS Export is a trap.** Calling it works today with a bot-like UA and fails with a browser UA; robots.txt says `Disallow: /`. Building on it means depending on a volunteer service *and* on a UA that evades its bot protection. That is the kind of thing that gets an app blocked and a project embarrassed.
- **Wikimedia rate limits are low and enforced.** We hit `429` after a dozen or so calls. A catalogue refresh that walks 5,000 pages will be throttled; batch and cache, or use dumps.
- **Gallica's Cloudflare wall is not hypothetical.** Every automated request from our network failed, including the documented SRU API. A "we'll just call the API" plan is not a plan.
- **Metadata copyright is the quiet trap.** Projekt Gutenberg copyrights its metadata explicitly; BVMC claims a database right; BnF's trademark clause covers the name. A catalogue that copies descriptions rather than facts is exposed.
- **CC BY-NC-SA (Liber Liber, DTA) binds the future.** A free app is fine today; the day Lekto takes money, donations-with-benefits, or ads, those sources must be dropped. Record the licence per entry so that decision is mechanical.
- **Translations are the hidden rights layer.** Aozora excludes works whose translator is alive; Liber Liber counts translators in its 70-year rule. A PD author does not imply a PD translation, and this is where a "public domain" catalogue most often goes wrong.
- **Captchas are increasingly the norm at national libraries** (BNE, Domínio Público, Projekt Gutenberg, ctext, Kanripo). Any plan that assumes "the national library will let an app fetch a file" should be tested before it is designed around.
- **IA items are not uniformly PD.** The `NOT_IN_COPYRIGHT` filter is mandatory; without it the catalogue would include lending-only in-copyright scans and the project would be distributing infringing copies.

---

## 17. Excluded

**Shadow libraries** — Anna's Archive, Library Genesis, Z-Library, Sci-Hub and their mirrors — are excluded without evaluation. They distribute in-copyright works without authorisation; Lekto is AGPL-3.0 and its whole premise is that the user's library is lawful and local. Building a catalogue on them would make the project's licence and its legal position incoherent, and no amount of "we only link" changes that: the app would be the thing that fetches the infringing file on the user's tap. They are named here once so that the exclusion is a decision on the record, not an oversight.

---

## Sources

**Wikimedia / Wikisource**
- Wikimedia Foundation Terms of Use — https://foundation.wikimedia.org/wiki/Policy:Terms_of_Use
- User-Agent policy — https://foundation.wikimedia.org/wiki/Policy:Wikimedia_Foundation_User-Agent_Policy
- Robot policy — https://wikitech.wikimedia.org/wiki/Robot_policy
- API:Etiquette — https://www.mediawiki.org/wiki/API:Etiquette
- Wikisource:WS Export — https://wikisource.org/wiki/Wikisource:WS_Export
- WS Export source (GitLab) — https://gitlab.wikimedia.org/toolforge-repos/wsexport
- WS Export robots.txt — https://ws-export.wmcloud.org/robots.txt
- fr Wikisource example + licence footer — https://fr.wikisource.org/wiki/Les_Mis%C3%A9rables
- en Wikisource robots.txt — https://en.wikisource.org/robots.txt
- Per-language statistics — `https://<lang>.wikisource.org/w/api.php?action=query&meta=siteinfo&siprop=statistics&format=json`

**Open Library / Internet Archive**
- APIs and usage guidelines — https://openlibrary.org/developers/api
- Licensing — https://openlibrary.org/developers/licensing
- Data dumps — https://openlibrary.org/developers/dumps
- Search API — https://archive.org/advancedsearch.php
- Item metadata — https://archive.org/metadata/roseliseillustr00theugoog

**fr**
- Gallica conditions — https://gallica.bnf.fr/accueil/fr/html/conditions-dutilisation-de-gallica
- Gallica robots.txt — https://gallica.bnf.fr/robots.txt
- BnF API CGU (metadata Etalab) — https://api.bnf.fr/index.php/fr/conditions-generales-dutilisation-du-site-bnf-api-et-jeux-de-donnees
- Gallica SRU API — https://api.bnf.fr/fr/api-gallica-de-recherche

**de**
- Projekt Gutenberg Nutzungsbedingungen — https://projekt-gutenberg.org/nutzungsbedingungen/
- Projekt Gutenberg EPUB help — https://projekt-gutenberg.org/epubs-auf-einem-lesegeraet-speichern/
- Deutsches Textarchiv Nutzungsbedingungen — https://www.deutschestextarchiv.de/doku/nutzungsbedingungen
- Deutsches Textarchiv — https://www.deutschestextarchiv.de/

**es**
- BVMC Marco legal — https://www.cervantesvirtual.com/marco-legal/
- BNE digital — https://bdh.bne.es/bnesearch/
- datos.bne.es — https://datos.bne.es/

**it**
- Liber Liber licences — https://liberliber.it/opere/libri/licenze/
- Liber Liber ePub index — https://liberliber.it/opere/libri/argomento/epub/
- Example static EPUB — https://www.liberliber.eu/mediateca/libri/m/manzoni/i_promessi_sposi/epub/manzoni_i_promessi_sposi.epub

**pt**
- BND Sobre — http://bndigital.bnportugal.gov.pt/sobre
- BND Ajuda — http://bndigital.bnportugal.gov.pt/ajuda
- Domínio Público, Política do Acervo — http://www.dominiopublico.gov.br/PoliticaDoAcervo/PoliticaDoAcervo.jsp
- Domínio Público — http://www.dominiopublico.gov.br/

**zh**
- Chinese Text Project tools/API — https://ctext.org/tools/api
- Kanripo — https://www.kanripo.org/
- Kanripo GitHub org — https://github.com/kanripo

**ja**
- 青空文庫収録ファイルの取り扱い規準 — https://www.aozora.gr.jp/guide/kijyunn.html
- Aozora FAQ — https://www.aozora.gr.jp/guide/aozora_bunko_faq.html
- Aozora CSV — https://www.aozora.gr.jp/index_pages/list_person_all_extended_utf8.zip
- Aozora robots.txt — https://www.aozora.gr.jp/robots.txt

**ko**
- 한국고전번역원 저작권정책 — http://www.itkc.or.kr/content/contents.do?menuId=112
- National Library of Korea — https://www.nl.go.kr/

**Baseline**
- Project Gutenberg Terms of Use — https://www.gutenberg.org/policy/terms_of_use.html (archived copy used: https://web.archive.org/web/2024id_/https://www.gutenberg.org/policy/terms_of_use.html)
- Standard Ebooks about (en, for contrast) — https://standardebooks.org/about
