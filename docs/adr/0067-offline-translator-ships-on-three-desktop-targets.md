---
status: accepted
---

# The offline translator ships on three desktop targets

[ADR-0059](0059-offline-translator-sits-beside-the-provider.md) put the **Offline
translator** beside the **LLM provider** on Android and deferred the desktop,
because the runtime's JVM artefact omitted two targets the desktop lane promised.
That deferral left the **Translation** screen visibly inert on every computer: a
reader without an **API key**, or unwilling to send a book's text to a third party,
had no equivalent there. The runtime has not changed its coverage, but three of the
four shipped desktop artefacts are covered, the adapter already compiles for both
targets, and the honest unavailable state already exists. This record supersedes
only ADR-0059's desktop deferral; the rest of that decision — the port, the model,
the downloader, the card, the lifecycle, the engine choice — stands.

## The decision

### Three targets, one gate

The **Offline translator** ships on **Linux x86-64, Windows x86-64 and macOS
arm64**. Those are the pairs Llamatik's `com.llamatik:core-jvm` artefact carries
natives for; the same runtime at the same version is used on Android. The desktop
composition root mirrors Android behind one function, `desktopOfflineTranslation`:
the model store is a dedicated app-private `models/` root outside the **Vault**,
the engine choice and the run marker share the app's `settings/` root, the
catalogue starts from the shipped entry and a published `models.json` can replace
it, and the existing JVM downloader streams, resumes and verifies the same 1.26 GB
file. The **Memory floor** is the JVM's reported total physical memory, the same
5 GiB constant Android compares with the platform's report.

Whether any services are built is decided by an injected OS/architecture probe,
using the same matrix the integration module's engine gate uses. An uncovered pair
returns **no offline services at all**, never services with a null translator: the
screen then cannot offer a model download that would fail on load, and the
provider, the reading session and the **Vault** are untouched. The engine gate and
the composition gate are deliberately the same rule in two places — the runtime's
own `platformEngine()` remains the second guard for a caller that reaches the
adapter directly.

### macOS Intel fails honestly

A macOS Intel build keeps today's **Not available on this device** state. The JVM
artefact's only macOS native is arm64; loading it on an Intel Mac fails in the
runtime's object initialiser, which would otherwise surface as `Ready` followed by
`LoadFailed` and invite a 1.26 GB download. Linux arm64 is not a shipped artefact,
but a source build on it is gated the same way rather than left to a native load
failure. The rule is "offer the feature only where the shipped native covers the
pair", not "offer it and explain the crash".

### The installer cost is accepted for now

Every desktop installer carries the JVM artefact — about **146 MiB compressed**
and 393 MiB unpacked — including the macOS Intel DMG, where the feature stays off.
The runtime ships four Linux builds (two CPU baselines, two Vulkan) inside the one
JAR, which is why the compressed figure is large. Excluding the dependency per
architecture would need a packaging change that this ticket does not make; the
cost is recorded here so the next release can decide it deliberately rather than
discover it in a download size.

### A signed and notarized macOS bundle is a future constraint

The runtime extracts its native library into a temporary directory and loads it
from there. That is compatible with today's unsigned DMGs, but a future hardened,
notarized bundle enables library validation: the process may load only libraries
signed by Apple or by the same Team ID, and JetBrains' Compose guidance is explicit
that a JAR-extracted native cannot be loaded that way. Shipping a signed macOS
build therefore needs one of: a runtime that loads the dylib from the app bundle, a
fork that does, a bundled `llama-server` subprocess, or the
`com.apple.security.cs.disable-library-validation` entitlement. This record does
not choose among them; it records that macOS signing cannot be turned on without
settling it.

## Why not a second runtime

**A second native path for macOS Intel.** `de.kherud:llama` has an Intel Mach-O,
but it predates llama.cpp's `hunyuan-dense` support, so it cannot load the shipped
GGUF at all. `chat.octet` has the same problem and no cancellation that preserves
the loaded model. `llamaj.cpp` needs a JDK 25 runtime and ships no Windows or Intel
native. A bundled `llama-server` covers every target with a current llama.cpp, but
turns the adapter into an HTTP client and a process supervisor: a second failure
surface, a helper to sign and notarize, and a port lifecycle to own. For one shipped
target whose demand is unknown, replacing the runtime that already works on three
targets and on Android is more risk than the feature is worth. Revisit "all four"
only if Intel demand justifies that path.

**Waiting for the runtime to add the missing natives.** It has shipped the same
three-directory layout across the versions inspected, and the fourth artefact is
not the only desktop client. Waiting keeps the feature absent from readers who can
run it today.

**A per-platform text set.** The **Model card** and index copy are already
device-neutral ("this device", "5 GB of memory"), so one set serves both clients
and no platform-specific wording is needed.

## Consequences

The desktop **Translation** screen now offers the same two engines as Android on
the covered pairs, and the same honest unavailable state on the other two. The
model remains outside the **Vault**, export and sync. `core` still never names the
runtime; only `integrations/offline-translation` does, and the app sees one new
public predicate and the existing port. The desktop composition test pins the five
OS/architecture cases without running on three machines. The README, the platform
notes and the desktop, LLM-provider and settings guide pages describe the
three-target scope and the Intel limitation. The installer cost and the macOS
notarization constraint are accepted, not solved.
