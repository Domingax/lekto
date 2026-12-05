---
status: accepted
---

# One installation lifecycle for manifest-published artifacts

The **Language manifest** publishes two artifacts the app installs on demand: the
**Difficulty table** and the **Dictionary pack**. Their lifecycles were written
twice, once in `DifficultyInstaller` and once in `DictionaryPackInstaller`, and
the copies had already drifted: the table removed a corrupt or incompatible file
on inspection, the pack kept it. The state holders one layer up repeated the same
shape a second time — a map keyed by something, an `installing` flag, a map of
download jobs, and the same `refresh / install / stop / dismiss` body — and the
**Guide** re-encoded the same `Ready / Corrupt / Incompatible` facts a third time.

This record makes the lifecycle one implementation, without making the artifacts
one type.

## The decision

### Scope

Only the artifacts a **Language manifest** publishes for a **Reading language**
are in scope: the **Difficulty table** and the **Dictionary pack**. The
**Offline translator** model is out of scope because it has a dedicated root,
resume and a memory floor; **Catalogue** downloads, book import and **Vault**
export/import keep their own lifecycles. The seam can absorb them later if it
proves itself, but it is not stretched to cover them now.

### Core: `core/artifact`

`ArtifactInstaller<H>` owns the lifecycle: `status()`, `open(): H?`,
`install(OfferedArtifact)` and `close()`. It owns the `DerivedAssetStore` and the
`PackDownloader`, so no adapter knows where the bytes live or how they arrive.
There is no public `remove()`: discarding a refused file is private, and the
capability returns only when a product surface needs it.

`ArtifactFormat<H>` owns what makes an artifact itself: its relative path in the
derived store, the format version this build reads, its refusal wording, how to
open it into its domain handle, and the `ArtifactMetadata` that handle carries.
`DictionaryPackFormat` and `DifficultyFormat` are the two adapters; the pack and
the table keep their own SQL, metadata class and paths.

`ArtifactState` is deliberately **not generic**: `NotInstalled`,
`Ready(ArtifactMetadata)`, `Incompatible(found, expected)` and `Corrupt(reason)`.
Only `ArtifactInstaller` and `ArtifactFormat` are generic over the domain handle
(`DictionaryPack`, `WordDifficulty`). `ArtifactMetadata` is the read-only subset
the state and the attribution block share; `PackMetadata` and
`DifficultyMetadata` remain separate classes, and the pack keeps
`licenseFullTextUrl`.

The canonical policy is one line: **a `Corrupt` or `Incompatible` file is removed
on inspection**, whichever artifact it is. A good installed artifact is never
removed on a checksum mismatch, because the downloader does not replace the
destination before the digest matches; only a first install has nothing to keep.
This is the dictionary side adopting the table's already-correct behaviour.

### App: `app/artifact`

One `ArtifactInstallController` holds one `StateFlow<Map<String, ArtifactUiState>>`
keyed by `OfferedArtifact.name` for both kinds, plus one `installing` flag per
artifact and one `install` body. It exposes `refresh(offeredLanguages)`,
`installDifficulty`, `installDictionary`, `stop(artifactName)` and
`dismissError(artifactName)`, and takes one `onInstalled` callback wired to
`mastery.invalidate()` for every artifact: both change what the reader sees, so
both recolour the open book (ADR-0030).

`DictionaryController`, `DifficultyController`, their UI-state types and the two
per-kind status accessors are deleted. `ArtifactStatusLabels` keeps each kind's
existing wording, so the visible copy is unchanged. The **Languages** surface and
the first-launch **Guide** both read the same state map; the guide's
`InstallStates` and `guideOutcomeOf` disappear, and its `GuideDownloadPhase`
remains for preparation (manifest fetch, refusal, plan).

The attribution screen takes the shared `ArtifactMetadata` and renders one block
for the common fields, with the pack's and the table's own grant and
not-installed keys.

## Consequences

- `core/artifact` is now the one place status, download, checksum refusal,
  discard and close are written. A change to the policy is one change.
- The dictionary side removes a corrupt or incompatible file on inspection, as
  the table already did.
- `ArtifactState`, the app map and the state holder stay non-generic; adding the
  **Offline translator** later would need a separate seam rather than a wider
  generic.
- The public `remove()` is gone until a surface needs it, which keeps a
  capability out of the API that the product does not offer.
- The **Guide** and the **Languages** surface can no longer disagree about what
  is installed, because there is only one map.

## Rejected

- **One type per artifact sharing a base class.** The state is the same fact for
  both; a generic state would force every screen to name a type parameter for no
  gain.
- **A `PackMetadata` and `DifficultyMetadata` merged into one class.** The pack's
  `licenseFullTextUrl` is its own field, and a lossy common class would push the
  distinction back into nullable fields.
- **Keeping `remove()` public.** No product surface removes a published artifact;
  keeping the capability would invite a caller to delete a good file.
- **Removing a good artifact on a checksum mismatch.** The downloader already
  refuses before replacing the destination; deleting the installed good file
  would punish a network failure.
- **Extending the seam to the offline model and catalogue now.** Their roots,
  resume and progress are different, and folding them in would make the one
  lifecycle less honest rather than more shared.
