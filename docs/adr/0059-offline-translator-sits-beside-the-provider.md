---
status: accepted
superseded in part by ADR-0067
---

# An offline translator sits beside the provider

> The desktop deferral in this record is superseded by
> [ADR-0067](0067-offline-translator-ships-on-three-desktop-targets.md): the
> **Offline translator** now ships on Linux x86-64, Windows x86-64 and macOS
> arm64, and only macOS Intel and Linux arm64 keep the unavailable state. The rest
> of this ADR — the port, the model, the downloader, the card, the lifecycle, the
> engine choice — stands.

[ADR-0022](0022-llm-provider-is-reached-by-api-key.md) made phrase translation a
direct call to the reader's **LLM provider**: an account, an **API key** and a
network connection, with the selected text leaving the device. That shape cannot
answer on a train, costs money per lookup, and puts a third party between the
reader and their book. The prototype in #368 proved the alternative on the target
device, so this record adds a second engine rather than replacing the first.

## The decision

The **Offline translator** is a first-class engine beside the **LLM provider**, not
a fallback inside it. The reader chooses one engine at a time; exactly one answers,
the choice is an app-private setting outside the **Vault**, and the lookup panel
names the engine that answered. The provider keeps working exactly as ADR-0022
describes; the offline engine does not implement `LlmClient`, because that seam is
a base URL and an API key and forcing a model file and a gigabyte-scale lifecycle
into it would make the configuration dishonest. The engine lives behind one new
port, `OfflineTranslator`, in `core`, and one adapter module,
`integrations/offline-translation`; `core` never names the runtime.

The launch model is **Hy-MT3-1.8B**: Apache-2.0, 102 languages, one commit-pinned
Q4_K_M file, 1.26 GiB, a SHA-256 fingerprint, and an English prompt carrying the
**containing sentence**. On the 6 GB Pixel 6a in #368 it loaded in 5.3 s, produced
a first token in 0.67 s, translated a sentence in 1.6 s at 7.3 tokens/s with a
1.66 GiB peak, and was correct on 10 of 10 sentence-prompt selections. The
**Memory floor** is the platform's reported total memory, not the number on the
box, so the 6 GB phone the prototype ran on is inside it.

**Model weights are a separate artefact from the app's Gradle dependencies.** The
Gradle licence gate governs code the build resolves, and the dependency notices
cover what is installed; the model is downloaded by the reader at runtime, is not
in the APK, and is governed by its own policy: a pinned address and digest, a
published licence, an in-product attribution, and a deletion that leaves no trace.
`THIRD-PARTY-NOTICES.md` names the model and the runtime anyway, because that is
where a maintainer looks, but the weights never pass through the dependency check.
The Apache-2.0 notice travels in the app: the model card shows the licence, and
the attribution screen names the model, its author and its source even before a
download.

**Android ships first.** The runtime's JVM artefact covers Linux x86-64, Windows
x86-64 and macOS arm64, while the desktop lane also promises macOS Intel and Linux
arm64. Shipping desktop now would mean a platform whose translation silently does
not work, so desktop is deferred until the runtime covers those targets. The
desktop build wires no offline services and no engine, but the **Translation** row
and its screen are still shown: the row reads `Not available` and the screen says
the feature is unavailable in that build, rather than hiding a setting the reader
may have seen on a phone (docs/design.md §7.5).

**The downloader is raw HTTP, not the pack downloader.** `JvmPackDownloader` is
built for the language manifests and derived packs: it asks for gzip, starts a
fresh transfer every time, and reports only success or failure. The model needs the
opposite — a 1.26 GB raw body, a resume from the bytes already on disk, a disk
pre-flight that can answer `NoSpace` before the request, and byte progress the
card can show. `JvmOfflineModelDownloader` follows the same wire rules but adds
those four things, and leaves the pack path untouched.

**A version marker makes a re-download visible.** A successful install writes the
catalogue `version` beside the weights (`installed-version.txt`). When the
published entry later carries a different version, the installed card adds one
quiet line, `A newer version is available.`, and a `Download again` action; it stays
the same seven-state card, because an update is a note within **Installed**, not a
new lifecycle. Installing the new bytes replaces the marker in the same step.

**Cancellation stops generation; it does not unload the model.** Issue #369's early
draft released the model when a stream was cancelled; the reader's lifecycle from
#371 supersedes it. Cancelling or dismissing the panel stops the engine's
generation but keeps the loaded model resident, so the next phrase in the same
book does not pay the load again. The model unloads only when the reader closes the
book. This is recorded here because the two tickets' wording disagreed, and the
lifecycle ruling is the one the adapter and its tests now enforce.

**The reader chooses the engine in one segmented control, and the panel names the
engine, and only the engine.** **Translation** is the single door to both engines:
a segmented control under an `Engine` label selects `Offline translator` or `Your
provider`, each segment inert until its engine can answer, with a 1 dp hairline
between the two and a disabled segment faded over a muted surface. Two index rows
under a `Configuration` label — in the main Settings index's own style — open the
configuration screens: `Offline translator` carries the model's status and opens
the **Offline model** screen, where the card and its delete dialog live;
`Your provider` carries the provider's name and model and opens the **LLM
provider** screen. Both rows stay reachable while their engine is unusable, so an
engine that cannot answer yet can still be set up; deleting the model or removing
the provider hands the choice to the other engine only when that one is usable,
and leaves the stored choice for the panel to explain otherwise. The index carries
no separate **LLM provider** row.

Copy in `docs/design.md` §3 and §7.3 says what the reader can do, not how the app
works: the panel says `Offline translator` or the provider's name, never "on this
device", and offers no "What's sent?" disclosure or raw prompt. One deliberate
exception is allowed because it explains what the reader sees: the offline panel
shows the **Containing sentence** it translated in a smaller normal-weight serif,
with only the selected part in bold, and a quiet action may explain in one sentence
that a word's meaning depends on its context. The engine line and the answer sit
together with no label between them: `The sentence, translated` and `The phrase,
translated` said nothing the header and the answer did not already show, so
issue #377 removed them. A provider keeps the phrase header with no explanation.

## Why not the alternatives

**A per-pair engine (Bergamot/slimt).** Its packs are tens of megabytes rather than
a gigabyte, and it runs on a 4 GB phone. But its MPL-2.0/GPL-2.0 licences are not
on the project's dependency allowlist, one pack covers one direction rather than
102 languages, and adopting it would be a separate licensing decision with a
separate quality story. It is rejected for this launch, not forever.

**Desktop at launch.** See above: the runtime's JVM artefact omits two targets the
desktop lane promises. A feature that is present but cannot load its engine is
worse than one the screen honestly marks unavailable.

**Words through the model.** The **Dictionary pack** already answers a single word
offline, faster and with a dictionary's precision; sending a word to a translation
model would duplicate it and lose the entry. The model translates the
**containing sentence**; the panel shows that sentence with the selected part in
bold.

**A second shipped model.** EuroLLM-1.7B was a prototype candidate only. One model
at launch keeps the card, the floor, the download and the prompt a single tested
path; a second model is a later decision with its own memory and quality budgets.

## F-Droid

Lekto does not bundle the weights, so a reproducible APK contains no model. Whether
F-Droid accepts a runtime download of an Apache-2.0 model as part of a free app is
a policy question for that repository, not a licence problem, and it is recorded
here so a future submission settles it deliberately rather than by discovering it
in review.

## Consequences

The engine is isolated: replacing llama.cpp with another runtime is a change to
`integrations/offline-translation` and its adapter, not to the reader, the panel or
the **Vault**. The model sits outside the **Vault**, export and sync, so a backup
never grows by a gigabyte and a fresh install downloads it again; the reader can
delete and re-download it whenever they choose. Failures are first-class outcomes
— absent, unverifiable, out of memory, cancelled — reported inline with a next
step, never thrown into the reading session. The provider remains untouched, and a
build without offline services behaves as if the engine were not offered.
