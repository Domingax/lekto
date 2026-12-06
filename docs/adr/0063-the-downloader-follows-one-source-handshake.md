---
status: accepted
---

# The downloader follows one source's own download handshake

Standard Ebooks no longer serves its EPUB from the `?source=download` address the
**Catalogue** stores. Since 2026-12-06 that address answers with a 200 XHTML
“Your Download Has Started!” page whose meta refresh points back at the same path
with a short-lived `download-token`; only the tokened address returns the EPUB.
The one-request rule of ADR-0055 therefore no longer reaches the file, and a
reader's Download tap failed as `MissingContentLength` (the interstitial declares
none) before it could even fail as `NotAnEpub`.

**The seam follows exactly one same-source handshake.** When a download answer is
HTML, the driver reads it up to a small cap, finds a `meta http-equiv="refresh"`
whose target stays on the same scheme, host, port and path and carries a
non-empty `download-token`, and requests that URL once. It does not follow an
HTTP redirect, a second interstitial, a different path or a link found anywhere
else. Only that URL's body must be the EPUB. The token is minted per request, so
the catalogue pipeline cannot embed it; the handshake has to happen at download
time.

The narrow rule is what keeps Standard Ebooks' hidden `/honeypot` link out of
reach: one request to it bans the client's address for 24 hours, and “follow the
page's first link” or “follow every redirect” would reach it. Following the
source's own same-path download address is not that; it is completing the
download the reader asked for.

Rejected: refreshing the catalogue asset with a tokened URL (the token is
short-lived and minted per request); making the reader open the source's page in
a browser (the app is local-first and the Catalogue downloads in place); dropping
Standard Ebooks (the only English source in v1); following arbitrary redirects or
meta refreshes (the honeypot); and a source-specific downloader (the wire rule is
one same-path handshake, which Liber Liber's direct file simply never triggers).

**Consequences**: a Standard Ebooks tap costs two GETs instead of one; Liber
Liber's stays one. The seam's “a redirect is a failure” rule is unchanged. The
driver keeps a 64 KiB probe cap, so an HTML answer that is not a handshake still
fails as `NotAnEpub` without buffering an arbitrary page. The shared contract
gains the handshake case, so both the in-memory fake and the JVM driver pin it.
