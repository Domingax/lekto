---
status: accepted
---

# A core failure is a kind, and the app names it

Core failures used to travel as English sentences. `AppTexts` held a 21-entry
`CORE_KEYS` map from each constant's exact text to a `TextKey`, and
`coreMessage` fell back to passing an unknown sentence through unchanged. A new
core failure that missed the map therefore reached a French reader in English,
and no test failed: nothing enumerated the map.

The survey found the shape better than it looked. The 21 constants were a
closed set — no external text could enter `SecretResult`,
`LlmConnectionResult`, `LlmModelsResult`, `LlmTranslationEvent`,
`WordLookup.Unavailable` or `SpeechResult`; the adapters mapped an HTTP status
or a machine identifier to a constant and never copied the provider's message.
Exactly one production branch decided on failure text
(`ProviderController` compared `outcome.message == LlmModelsResult.MISSING_KEY`),
and the three LLM channels already shared a vocabulary (`LlmModelsResult.UNREACHABLE`
aliased `LlmConnectionResult.UNREACHABLE`).

## The decision

Core stops speaking English. Each seam names its failures with a type of its
own, and the app translates a kind through one exhaustive mapping.

```kotlin
// core.llm
enum class LlmFailure {
    Incomplete, Unreachable, RejectedKey, NotFound, RateLimited, BadRequest,
    UnknownModel, MissingSession, NoFunds, ServerError,
    ModelsIncomplete, MissingKey, Unsupported, Empty,
}

// core.dictionary
enum class DictionaryUnavailable { NotInstalled, UnknownLanguage }

// core.speech
enum class SpeechFailure { UnknownLanguage, NoEngine, Failed, Starting }
```

The results carry the type: `LlmConnectionResult.Failed(failure)`,
`LlmModelsResult.Failed(failure)`, `LlmTranslationEvent.Failed(failure)`,
`WordLookup.Unavailable(reason)` and `SpeechResult.Unavailable(reason)`.
`SecretResult.Unavailable` has exactly one reason, so it becomes a `data object`
rather than a one-entry enum. The English constants, `LlmModelsResult.UNREACHABLE`
and `SecretStore.UNAVAILABLE` are deleted; `KNOWN_ERRORS` maps a provider's
machine identifier to an entry.

`app/src/commonMain/kotlin/app/lekto/text/FailureKey.kt` is the one place a kind
becomes copy, as an extension returning a `TextKey`:

```kotlin
fun LlmFailure.textKey(): TextKey = when (this) { /* 14 entries */ }
```

A direct surface renders `texts[failure.textKey()]`; a deferred surface stores
`AppMessage.of(failure.textKey())`. A branch on a fact becomes a typed
comparison — `outcome.failure == LlmFailure.MissingKey` — rather than string
equality.

### One type per seam, not one shared kind

The three LLM channels share `LlmFailure` because they already shared a
vocabulary and a result flows from one to the other. Dictionary and speech keep
their own enums: folding their four and two facts into one large kind would
couple two unrelated seams and let a speech result name a dictionary failure.
The compiler still proves each seam's mapping total.

### Kinds carry no free text

Because nothing external enters these types, a `Known`/`External` wrapper would
have no producer. A failure kind names a fact; external prose keeps its own
channel. `AppMessage.Core` is therefore renamed `External`, its factory becomes
`external(text)`, and its stored tag stays `"c"` so existing `sync-outcome.json`
documents still decode. Import, vault, manifest and download failures, and the
sync failure reason interpolated into `{0}`, stay external text: translating
them is a different change.

### The mapping is a key, not a sentence

Returning a `TextKey` keeps the text layer's one job — resolve a key in the
reader's **app language** — and lets the same mapping serve a screen that
renders directly and a controller that stores an `AppMessage`. `AppTexts` keeps
its tables and its resolution unchanged; only the constant map and
`coreMessage` leave it. The 21 keys keep their `CORE_*` names: the copy for a
core fact still reads true.

### Verification

`FailureKeyTest` pins each type's full `kind → TextKey` table and that no two
kinds of one type share a key. The compiler proves totality, not that two kinds
kept two phrases. The assertions that compared constants become kind
assertions; rendered-text tests do not change, because the copy is the same.

A `failure-key` architecture rule keeps the defect from returning: in `app`
production code, no file outside the text tables and `FailureKey.kt` names a
`CORE_*` key. A failure reaches copy through its typed mapping.

## What was rejected

- **Keeping the constant map and adding a test.** A completeness test over a
  string map would catch a dropped entry, but the design would still let a
  surface index a `CORE_*` key by hand and still make the domain author
  English.
- **One shared failure enum.** It would couple unrelated seams and make an
  invalid combination representable.
- **A `Known`/`External` wrapper.** Nothing external enters these types, so the
  external case would never be produced.
- **Returning the phrase from the mapping.** Core would keep owning copy, or
  the app would hold English fragments outside its tables.
- **Converting the raw-text channels in this change.** Import, vault, manifest
  and download prose is genuinely external and is recorded separately (#412).

## Out of scope

Three neighbours share a surface but not this defect, and each is its own issue:
the Anki bridge's `contains("duplicate")` decision (#411), import and vault
failures that show raw English prose beside a fallback key (#412), and
`BookDownloadException`'s typed subclasses flattened to one state (#410).
