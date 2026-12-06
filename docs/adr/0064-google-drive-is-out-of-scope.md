---
status: accepted
---

# Google Drive is out of scope as a sync target, closed rather than deferred

ADR-0009 rejected **Google Drive** as a first target and left it "deferred, perhaps
permanently"; the MVP spec's non-goals repeated the hedge. A deferral keeps the question
alive — every conversation about sync reopens it. This ADR closes it. Google Drive will
not be a **Sync target**, and it is not a backlog item waiting for capacity.

## The decision

Lekto will not ship a Google Drive driver. The `SyncTarget` seam (ADR-0009, ADR-0024)
stays, and a future target is still welcome, but Drive is not one: its absence is a
product decision rather than a gap in the engine. A target is chosen on the criteria
`docs/research/cloud-sync-backends.md` fixes — a fork-safe token model, a documented
conditional write, and a change cursor. Drive fails the first two in ways the engine
cannot repair; the third is the only one it satisfies.

## Why

**No documented conditional write.** Drive exposes `version` and `headRevisionId`, which
let a client notice that something changed, but no `If-Match`-style conditional update and
no documented `412`. The engine can degrade to write-then-verify-then-repair
(`conditionalWrites = false`), which is honest for a backend that merely lacks the
primitive — but on Drive it turns a *detected* lost update into a silent one. That is a
wider failure than ADR-0004 accepts: last-writer-wins already accepts that two offline
edits of the same record overwrite each other, not that a sync cannot tell.

**Android cannot refresh without a server.** The Android identity flow returns an access
token while the app is in the foreground; offline access needs a `serverAuthCode`
exchanged on a backend, and storing a refresh token on the device is discouraged. ADR-0002
rules out a backend, so Drive sync would be foreground-only on the product's **first-class
client**, and unavailable on de-Googled devices. Desktop has a clean PKCE/loopback flow,
which makes the asymmetry worse: the primary client would be the degraded one.

**The vault is bound to the OAuth client ID.** Drive access is scoped to the client that
created the files. A fork cannot see the upstream app's files, the maintainer cannot
commit client credentials, and every fork must create its own Google Cloud project,
register per-platform clients (Android is bound to package name and SHA-1) and
re-authorize. That is exactly the fork lock-in ADR-0002's no-secret promise exists to
avoid. Google's OAuth policies, brand verification and Play's data-safety duties add
recurring work for a target that ranks last on capability.

## What would reopen it

All four would have to hold; any one alone is not enough:

- Google documents a conditional write a client-only app can use — a precondition that
  fails on a stale version — or the engine gains an equivalent guarantee.
- Android can renew offline access without a server, or the project reverses ADR-0002,
  which is a different decision rather than a Drive ticket.
- A vault created under one client ID can be read under a fork's client ID without
  breaking Google's policies, or export/import makes the lock-in irrelevant to users.
- Demand justifies the permanent OAuth, verification and support surface after WebDAV,
  Dropbox and the rest of the ranking.

Reopening means a new ADR that supersedes this one, with that evidence — not a quiet
reversal in a driver ticket.

## Consequences

- The **Sync target** line stays WebDAV first, then Dropbox, then OneDrive/Graph and
  S3-compatible storage, as `docs/research/cloud-sync-backends.md` ranks them.
- No Google Cloud project, Drive OAuth client, brand verification or Drive-specific Play
  disclosure enters the project, and forks inherit none.
- A reader who wants Google Drive uses what the product already offers: export/import and
  the **Sync target**s the roadmap actually names. The product does not promise Drive
  interoperability.
- `CONTEXT.md` is unchanged: **Sync target** already names WebDAV, and this decision
  introduces no term.

## Rejected alternative

Keeping the softer "deferred" status was rejected because it is what kept the question
resurfacing, and because the blockers are structural rather than scheduling. ADR-0008
already set the precedent for the web client: **closed, not deferred**, while leaving the
seam that would make a reversal possible.
