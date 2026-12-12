# The offline translator on desktop: which JVM runtime can reach the shipped targets

**Date:** 2026-12-12
**Scope:** Whether the **Offline translator** (`integrations/offline-translation`) can
run **Hy-MT3-1.8B Q4_K_M** on the desktop artefacts Lekto ships today — Linux
x86-64 AppImage, Windows x86-64 MSI/EXE, macOS arm64 DMG and macOS x64 DMG — and
what it would cost to cover all four instead of three. It inventories the JVM/GGUF
runtimes, their native target coverage, licences, streaming APIs, installer cost
and macOS signing implications. It does not change production code.
**Requirements assessed:** the adapter's engine contract
([`Engine.kt`](../../integrations/offline-translation/src/commonMain/kotlin/app/lekto/integrations/offlinetranslation/Engine.kt)),
the AGPL-3.0 licence gate ([ADR-0011](../adr/0011-agpl3-with-separate-ccbysa-pack.md),
[`config/dependency-licences.txt`](../../config/dependency-licences.txt)), the
desktop packaging lanes ([`release.yml`](../../.github/workflows/release.yml),
[`platforms.md`](../platforms.md#desktop)), and the decision that desktop is
deferred because the runtime omits two targets
([ADR-0059](../adr/0059-offline-translator-sits-beside-the-provider.md)).
**Method:** primary sources only. Maven Central `maven-metadata.xml`, POMs and
source JARs were downloaded and read; JAR entries were listed; the Mach-O, ELF and
PE headers of every bundled native were parsed to read the CPU type rather than
trusting a filename. GitHub releases, workflows and repository trees were read
through the GitHub API. No runtime was executed on macOS or Windows, so statements
about load failure are read from the loader source, not measured. All URLs were
accessed on **2026-12-12**.

> **Headline**
> - **Llamatik 2.6.0 (Maven Central, 2026-12-02) still covers exactly three native
>   targets: Linux x86-64, Windows x86-64 and macOS arm64.** The single macOS
>   dylib in the JAR is `CPU_TYPE_ARM64`; the Linux `.so` is `EM_X86_64`. The target
>   set is identical in 2.5.2 and 2.6.0. macOS x86-64 and Linux arm64 are **not**
>   covered, and the 2.6.0 notes say nothing about desktop targets.
> - **Only one shipped desktop artefact is affected.** The release matrix builds
>   no Linux arm64 installer, so the gap is macOS Intel alone.
> - **The only Maven artifact with all four targets is `de.kherud:llama` 4.2.0**
>   (MIT, 2025-06-20): Mac x86_64 + arm64, Linux x86_64 + arm64, Windows x86 + x86_64,
>   all verified from the Mach-O/ELF/PE headers. But it embeds llama.cpp **b4916**
>   (early 2025), which predates the `hunyuan-dense` architecture (merged
>   2025-08-01), so **as published it cannot load the model**.
> - All viable runtimes are **MIT or Apache-2.0**, so none is a licence problem for
>   an AGPL-3.0 app. The MIT notice text is not in any of the JARs, so it must be
>   carried by `THIRD-PARTY-NOTICES.md`.
> - **Packaging is the sleeper cost.** The Llamatik desktop JAR is **146 MiB** in
>   every installer (of which ~51 MiB is macOS), and its loader **always extracts
>   the dylib to a temp directory** — the one pattern a notarized, hardened-runtime
>   macOS app cannot use without disabling library validation.

---

## 1. Summary

1. **Llamatik's latest release is 2.6.0.** Maven Central publishes
   `com.llamatik:core-jvm:2.6.0` on 2026-12-02; the GitHub release `v2.6.0` is
   dated 2026-12-01. It is MIT, requires Java 21 (class-file major 65), and is a
   single 153,266,892-byte JAR (146.2 MiB compressed, 412,139,644 bytes / 393 MiB
   unpacked) containing `native/linux`, `native/macos` and `native/windows`.
2. **The native coverage is unchanged: Linux x86-64, Windows x64, macOS arm64.**
   `libllama_jni.dylib` is ARM64 (`0x0100000C`); `libllama_jni.so` is x86-64
   (`0x3E`); `llama_jni.dll` is AMD64 (`0x8664`). 2.5.2 has the same layout. There
   is no `linux/aarch64`, no `macos/x86_64`, and no second artifact or classifier.
3. **The runtime's own build lanes confirm it.** `publish-mavencentral.yml` builds
   the macOS native on `macos-15` (GitHub's arm64 runner) with no `-DCMAKE_OSX_ARCHITECTURES`
   for a second architecture, and the macOS JNI build in `core/build.gradle.kts`
   takes the host platform, not an arch matrix. The JVM loader (`DesktopNativeLoader`)
   branches on OS only, never on `os.arch` for macOS.
4. **macOS Intel is the only shipped target without coverage.** `.github/workflows/release.yml`
   builds `linux-x64`, `windows-x64`, `macos-arm64` and `macos-x64`; there is no
   Linux arm64 installer. ADR-0059 names Linux arm64 as a promise the desktop lane
   makes, but the lane does not currently build it.
5. **`de.kherud:llama` 4.2.0 is the only JAR that covers all four targets**, with
   real x86-64 and arm64 Mach-Os and a Linux `aarch64` `.so`. It is MIT, 11.6 MiB,
   Java 8 bytecode, streams through a blocking `LlamaIterator` with an explicit
   `cancel()`, and can load a dylib from a path outside the JAR
   (`-Dde.kherud.llama.lib.path`). Its blocker is the **model architecture**, not
   the platform.
6. **Hy-MT3-1.8B is `hunyuan-dense`.** The GGUF metadata at the pinned revision
   reads `general.architecture = hunyuan-dense`; llama.cpp merged that architecture
   on 2025-08-01 (`0f5ccd6fd1a1f709010312933db0316867cc30b6`, PR #14878), after
   both `de.kherud:llama` 4.2.0 (b4916) and `chat.octet:llama-java-core` 1.4.2
   were built. They would fail at model load, before any native-platform question.
7. **`io.gravitee.llama.cpp:llamaj.cpp` 2.8.1 is current (2026-09-17) and active**,
   but it requires **Java 25** (class-file major 69), ships **no** natives in the
   JAR, and only supports macOS arm64 and Linux x86-64 in its own build profiles.
   Lekto's desktop runtime is JDK 21, so this is not a drop-in.
8. **All licences pass the gate.** Llamatik, `de.kherud`, `chat.octet` and llama.cpp
   itself are MIT; `llamaj.cpp` and DJL are Apache-2.0. None is copyleft. The MIT
   text must be reproduced in the app's notices because no runtime JAR carries it.
9. **The cheapest path to three-of-four is Llamatik 2.6.0 with no adapter change**,
   plus an `os.arch` gate in `platformEngine()` so a macOS Intel build reports
   `EngineUnavailable` instead of `Ready` and then failing with `LoadFailed`.
10. **"All four" needs a second native path**, because no published artifact
    combines macOS x86-64 with a `hunyuan-dense`-capable llama.cpp: either a
    rebuilt JNI (fork `de.kherud`, bump the submodule), a bundled `llama-server`
    subprocess on Intel (or everywhere), or `llamaj.cpp` plus a JDK 25 bump and
    self-built natives.

---

## 2. Coverage table

Legend: ✓ = a native for that OS/arch is present and was verified from the binary
header; ✗ = absent; — = not applicable. "Latest" is the newest version on Maven
Central at 2026-12-12, with its upload date.

| Runtime | Licence | macOS x64 | macOS arm64 | Linux x64 | Linux arm64 | Windows x64 | Streaming API | Latest version (date) |
|---|---|---|---|---|---|---|---|---|
| **Llamatik** `com.llamatik:core-jvm` | MIT | ✗ [1] | ✓ [1] | ✓ [1] | ✗ [1] | ✓ [1] | `LlamaBridge.generateStream(prompt, GenStream)` callback | **2.6.0** (2026-12-02) |
| **de.kherud:llama** (java-llama.cpp) | MIT | ✓ [2] | ✓ [2] | ✓ [2] | ✓ [2] | ✓ [2] | `LlamaModel.generate(...)` → `LlamaIterable`; `LlamaIterator.cancel()` | **4.2.0** (2025-06-20) |
| **llamaj.cpp** `io.gravitee.llama.cpp:llamaj.cpp` | Apache-2.0 | ✗ [3] | ✓ [3] | ✓ [3] | ✗ [3] | ✗ [3] | `LlamaIterator` / `Stream` over FFM | **2.8.1** (2026-09-17) |
| **chat.octet:llama-java-core** | MIT | ✓ [4] | ✓ [4] | ✓ [4] | ✗ [4] | ✓ [4] | `Model.generate(...)` → `Generator implements Iterable<Token>` | **1.4.2** (2024-06-26) |
| **ai.djl.llama:llama** | Apache-2.0 | ? [5] | ? [5] | ? [5] | ? [5] | ? [5] | `TokenIterator` | **0.28.0** (2024-05-15) |
| **jlama** `com.github.tjake:jlama-core` | Apache-2.0 | — [6] | — [6] | — [6] | — [6] | — [6] | token stream | 0.8.4 (2025-01-01) |
| **llama.cpp `llama-server`** (upstream binaries) | MIT | ✓ [7] | ✓ [7] | ✓ [7] | ✓ [7] | ✓ [7] | SSE `POST /completion` with `"stream": true` | b13171 (2026-12-11) |

Notes:
[1] JAR inspection, §3. [2] JAR inspection, §5.1. [3] Profiles and README, §5.2.
[4] JAR inspection, §5.3. [5] No native artifacts are published and the engine was
removed from DJL's tree, §5.4. [6] Pure Java, safetensors only — cannot read the
GGUF, §5.5. [7] Release assets, §5.6.

Model compatibility with the shipped GGUF is a separate axis from platform
coverage: only Llamatik (current llama.cpp), `llamaj.cpp` (llama.cpp v0.4.0,
Sep 2026) and upstream `llama-server` can load `hunyuan-dense` today; `de.kherud`
4.2.0 and `chat.octet` 1.4.2 cannot (§4).

---

## 3. Llamatik: what 2.6.0 actually ships

### 3.1 Coordinates and dates

| Item | Value | Source |
|---|---|---|
| Latest version | `2.6.0` (`<latest>` and `<release>`) | [`core-jvm/maven-metadata.xml`](https://repo1.maven.org/maven2/com/llamatik/core-jvm/maven-metadata.xml) |
| Maven Central upload | 2026-12-02, files stamped 20:34 | [`core-jvm/2.6.0/`](https://repo1.maven.org/maven2/com/llamatik/core-jvm/2.6.0/) |
| GitHub release | `v2.6.0`, published 2026-12-01T16:15:15Z | [`releases/tag/v2.6.0`](https://github.com/llamatik/Llamatik/releases/tag/v2.6.0) |
| Coordinates | `com.llamatik:core-jvm:2.6.0` (desktop), `com.llamatik:core-android:2.6.0` (AAR), `com.llamatik:core` (KMP root) | [`core-jvm-2.6.0.pom`](https://repo1.maven.org/maven2/com/llamatik/core-jvm/2.6.0/core-jvm-2.6.0.pom) |
| Licence | MIT | same POM |
| Kotlin dependency | `org.jetbrains.kotlin:kotlin-stdlib:2.4.21` | same POM |
| Bytecode | major 65 (Java 21) | `LlamaBridge.class` header |
| JAR | 153,266,892 bytes / 146.2 MiB; SHA-256 `bdc8ca83…379d` | [`core-jvm-2.6.0.jar`](https://repo1.maven.org/maven2/com/llamatik/core-jvm/2.6.0/core-jvm-2.6.0.jar) |

The release notes for 2.6.0 name only a `mtmd_tokenize` fix, a llama.cpp bump to
v1.1.0 and whisper.cpp 1.9.6. They say nothing about desktop targets
([release body](https://github.com/llamatik/Llamatik/releases/tag/v2.6.0)).

### 3.2 The natives inside the JAR

`unzip -l` on the 2.6.0 JAR shows six native files in three OS directories:

| Entry | Bytes | CPU type read from the header | Meaning |
|---|---:|---|---|
| `native/linux/libllama_jni.so` | 56,715,392 | ELF `e_machine = 0x3E` | x86-64 |
| `native/linux/libllama_jni_compat.so` | 56,715,392 | (same build, no AVX2) | x86-64 |
| `native/linux/libllama_jni_vulkan.so` | 100,922,320 | Vulkan variant | x86-64 |
| `native/linux/libllama_jni_vulkan_compat.so` | 100,922,320 | Vulkan variant | x86-64 |
| `native/macos/libllama_jni.dylib` | 53,273,808 | Mach-O `cputype = 0x0100000C` | **arm64 only** |
| `native/windows/llama_jni.dll` | 43,512,832 | PE `machine = 0x8664` | x86-64 |

There is no `native/linux-aarch64`, no `native/macos-x86_64`, no second JAR and no
classifier: the artifact directory contains only `core-jvm-2.6.0.jar`,
`-sources.jar` and `-javadoc.jar` ([directory listing](https://repo1.maven.org/maven2/com/llamatik/core-jvm/2.6.0/)).
The 2.5.2 JAR has the identical three directories and a dylib with the same
`cputype = 0x0100000C` (`core-jvm-2.5.2.jar`, 52,118,256-byte dylib), so no target
was added or removed between the version Lekto pins and the latest release.

### 3.3 How the loader chooses — and why macOS Intel cannot be rescued at runtime

`DesktopNativeLoader` (in the sources JAR) branches on `os.name` only
(`mac` → `macos`, `linux` → `linux`, `win` → `windows`) and then looks for
`/native/$platform/llama_jni*`. On macOS it always resolves
`/native/macos/libllama_jni.dylib`, extracts it to
`createTempDirectory("llamatik_macos_")`, and calls `System.load`. The only
architecture-aware branch in the whole class is a Linux x86-64 CPU-feature check
(AVX2/FMA/F16C), not an OS-arch matrix. Its own KDoc says: "macOS and Windows only
ship `llama_jni`"
([`DesktopNativeLoader.kt`](https://repo1.maven.org/maven2/com/llamatik/core-jvm/2.6.0/core-jvm-2.6.0-sources.jar)).

On an Intel Mac that produces `os.arch = x86_64`, the arm64 dylib is extracted and
`System.load` fails with an `UnsatisfiedLinkError`; the loader wraps it as
"No native library could be loaded for macos/x86_64". The failure happens in the
`init` block of the `LlamaBridge` object, i.e. on first *use*, not at object
construction. That detail matters for the adapter (§6).

### 3.4 Why the build produces only these three

`publish-mavencentral.yml` builds the native libraries in a matrix of
`macos-15` / `ubuntu-latest` / `windows-latest`, and the macOS entry runs the plain
JNI build with no `-DCMAKE_OSX_ARCHITECTURES` for a second architecture
([workflow](https://github.com/llamatik/Llamatik/blob/main/.github/workflows/publish-mavencentral.yml)).
`macos-15` is GitHub's Apple Silicon runner; `macos-15-intel` is the x64 one and
is not used. In `core/build.gradle.kts` the desktop JNI task derives
`desktopPlatform` from the *host* OS and has no arch dimension
([build file](https://github.com/llamatik/Llamatik/blob/main/core/build.gradle.kts)).
The published JAR is assembled on the `macos-latest` runner from the three
uploaded native directories.

### 3.5 Status of the two missing targets

- **macOS x86-64:** not shipped in the two 2.x desktop artifacts inspected (2.5.2
  and 2.6.0 are both arm64-only). A GitHub issue search in the repository for
  `macos intel` returned no hits (the `x86_64` hits were unrelated fixes), and the
  README's Requirements section lists only "Desktop: JVM 21+"
  ([README](https://github.com/llamatik/Llamatik/blob/main/README.md)).
  **Not covered, no announced plan.**
- **Linux arm64:** not shipped — the only ELF objects are x86-64. The README's
  Linux optimisation notes describe x86-64 CPU variants only. **Not covered.**

The repository is very active (releases every few days in November–December 2026,
open PRs dated 2026-12-12), so coverage *could* be added later; as of 2026-12-12 it
has not been.

---

## 4. The model decides as much as the platform: `hunyuan-dense`

The pinned GGUF is
`https://huggingface.co/tencent/Hy-MT3-1.8B-GGUF/resolve/02969629feae5b30a9c084179517a5de188f8862/Hy-MT3-1.8B-Q4_K_M.gguf`
(1.26 GiB) as recorded in
[`OfflineModel.kt`](../../core/src/commonMain/kotlin/app/lekto/core/offline/OfflineModel.kt).
A 1 MiB range request against that file shows the GGUF metadata begins:

```
GGUF
general.architecture   hunyuan-dense
general.basename       Hy-MT3
general.size_label     1.8B
```

(The HF repository was last modified 2026-11-27; the file listing and metadata were
read on 2026-12-12 from
[`tencent/Hy-MT3-1.8B-GGUF`](https://huggingface.co/tencent/Hy-MT3-1.8B-GGUF).)

llama.cpp added that architecture on **2025-08-01** in commit
`0f5ccd6fd1a1f709010312933db0316867cc30b6` ("model : add hunyuan dense (#14878)").
The consequence for the alternatives:

| Runtime | llama.cpp it embeds | Can it load `hunyuan-dense`? |
|---|---|---|
| Llamatik 2.6.0 | v1.1.0/v1.1.1 (Dec 2026) | **yes** — the Android engine already runs Hy-MT3 through Llamatik, and 2.5.0's notes only bumped llama.cpp |
| `de.kherud:llama` 4.2.0 | b4916 (README badge at tag `v4.2.0`) | **no** — predates 2025-08-01 |
| `chat.octet:llama-java-core` 1.4.2 | 2024-era | **no** |
| `ai.djl.llama` 0.28.0 | 2024-era | **no** |
| `llamaj.cpp` 2.8.1 | v0.4.0 (Sep 2026) | **yes** |
| upstream `llama-server` b13171 | itself | **yes** |

This is the fact that turns "de.kherud covers all four platforms" into "de.kherud
covers all four platforms *in principle*, but not for this model as published".
The fix is a rebuild, not a configuration flag: bump the JNI's llama.cpp submodule
past 2025-08-01 and rebuild the seven natives (MIT permits it).

---

## 5. The alternatives in detail

### 5.1 `de.kherud:llama` (java-llama.cpp) — 4.2.0, MIT

- **Coordinates:** `de.kherud:llama:4.2.0`; Maven Central upload 2025-06-20;
  release `v4.2.0` published 2025-06-20T19:23:44Z.
- **Licence:** MIT (POM), repository licence MIT.
- **JAR:** 12,207,002 bytes / 11.6 MiB, seven natives, no licence file inside.
- **Natives verified from headers:** `Mac/aarch64` arm64, `Mac/x86_64` x86_64,
  `Linux/aarch64` aarch64, `Linux/x86_64` x86_64, `Windows/x86_64` x86_64,
  `Windows/x86` x86, plus a `Linux-Android/aarch64` build.
- **Dependencies:** none at runtime except `org.jetbrains:annotations:24.1.0`
  (Apache-2.0). It is plain JNI (`System.load`), not JNA.
- **Streaming:** `LlamaModel.generate(InferenceParameters)` returns
  `LlamaIterable<LlamaOutput>`; `LlamaIterator` blocks in `next()` and exposes
  `cancel()` that aborts the task without unloading the model — a direct match for
  `Engine.cancel()`.
- **Loading:** `new LlamaModel(new ModelParameters().setModel(path).setCtxSize(4096)
  .setThreads(4))`. Native selection is `de/kherud/llama/<OS>/<arch>/libjllama.*`,
  extracted to a temp dir unless `-Dde.kherud.llama.lib.path=<dir>` points at a
  pre-installed copy.
- **Maintenance:** the repository's last push is 2025-06-20 (18 months before this
  report), 438 stars, 43 open issues and pull requests, not archived. The binding
  is stable but no longer moving; there is no release with `hunyuan-dense`.
- **Verdict:** best API fit and best packaging size, wrong llama.cpp vintage.

### 5.2 `io.gravitee.llama.cpp:llamaj.cpp` — 2.8.1, Apache-2.0

- **Coordinates and date:** `2.8.1`, Maven Central 2026-09-17 (the project ships
  several releases a month; 0.4.1 in mid-2025, 2.8.1 now).
- **Licence:** Apache-2.0 (parent POM and `LICENSE.txt`).
- **No natives in the JAR:** 3,349,072 bytes, Java classes only; the loader
  (`LlamaLibLoader`) reads `LLAMA_CPP_LIB_PATH` or looks for shared objects on the
  classpath. The build downloads llama.cpp release archives into
  `src/main/resources` under a platform profile.
- **Platforms:** the README is explicit — "natively supports macOS M-series and
  Linux x86_64", "other platforms (Windows, ARM, CUDA, …) can be added through
  custom builds"; the POM has exactly two profiles, `linux-x86_64` and
  `macosx-aarch64`. It targets **Java 25** (README; class-file major 69), uses the
  FFM API, and its `Platform`/`Architecture` enums reject anything else.
- **Streaming:** yes — `LlamaIterator`, `DefaultLlamaIterator.close()`, `Stream`
  helpers, and a full chat/session layer.
- **Verdict:** modern and maintained, but needs a JDK 25 desktop runtime, self-built
  natives for macOS x64/Windows, and a native-download story. Not a drop-in for a
  JDK 21 `jpackage` image.

### 5.3 `chat.octet:llama-java-core` — 1.4.2, MIT

- **Coordinates and date:** `1.4.2`, 2024-06-26; parent `chat.octet:octet-chat:1.4.2`
  declares MIT.
- **JAR:** 4,148,519 bytes, four natives at the archive root:
  `darwin-aarch64/libllamajava.dylib`, `darwin-x86-64/libllamajava.dylib`,
  `linux-x86-64/libllamajava.so`, `win32-x86-64/llamajava.dll`. **No Linux arm64.**
- **Streaming:** `Model.generate(...)` returns a `Generator implements Iterable<Token>`,
  so token streaming exists.
- **Cancellation:** no per-generation stop API; `Generator.close()`/`Model.close()`
  are the only knobs, and the model-level close unloads — which conflicts with the
  adapter's rule that cancelling keeps the model resident. Would need adapter
  surgery or an accepted reload per cancel.
- **Maintenance:** dormant since 2024; the author's GitHub account no longer
  lists the `llama-java` repository, so the source is only available from the
  published JAR and its sources JAR.
- **Model:** 2024-era llama.cpp, no `hunyuan-dense`.

### 5.4 `ai.djl.llama:llama` — 0.28.0, Apache-2.0 (abandoned)

- 0.28.0 published 2024-05-15; the `ai.djl.llama` directory on Maven Central
  contains only the engine JAR (2.6 MB of classes, no natives). `LibUtils` copies
  `native/lib/<classifier>/libllama.*` from the classpath, so a separate native
  artifact must be supplied, and none is published under that group.
- DJL itself is active (v0.41.0, 2026-12-07), but the `engines/` directory no longer
  contains `llama`: the engine has been removed from the repository.
- It does read GGUF (`findModelFile(..., "model.gguf")`), and it is Apache-2.0, but
  it is not a turnkey dependency and predates `hunyuan-dense`.
- **Verdict:** not viable.

### 5.5 Named in the brief but not viable

- **`jlama` (`com.github.tjake:jlama-core` 0.8.4, Apache-2.0):** a pure-Java
  inference engine. Its README states the model format is **SafeTensors** with its
  own Q8/Q4 quantisation; there is no GGUF reader, so it cannot open the shipped
  file at all. Java 20+/21.
- **`jllama` (crimsonmagick/jllama):** MIT, 7 stars, last push 2024-08-18, built
  against llama.cpp **b1698** (2023), snapshot-only repository, and its README lists
  Mac arm64 / Windows x64 / Linux x64 — **no macOS x64**. Not viable.
- **"llamacpp-jni":** no Maven artifact or maintained library exists under that
  name; GitHub search returns one 0-star demo application. Not a runtime choice.

### 5.6 Upstream `llama.cpp` as a subprocess

llama.cpp's own releases publish per-platform archives, including
`llama-b13171-bin-macos-x64.tar.gz` (12.3 MiB), `...-macos-arm64` (16.5 MiB),
`...-ubuntu-x64` (22.8 MiB), `...-ubuntu-arm64` (18.6 MiB) and
`...-win-cpu-x64.zip` (24.5 MiB), all MIT
([release b13171](https://github.com/ggml-org/llama.cpp/releases/tag/b13171)).
`llama-server` exposes `POST /completion` with `"stream": true` for token-by-token
SSE ([server README](https://github.com/ggml-org/llama.cpp/blob/master/tools/server/README.md)).

This covers all four targets today with a current llama.cpp, at 12–25 MiB per
installer, but the adapter becomes an HTTP client plus a process supervisor, and
the helper executable has to be signed and notarized as nested code on macOS
(§8). It is the only option that needs no JNI and no fork.

---

## 6. Adapter fit

The contract the engine must satisfy is four methods
([`Engine.kt`](../../integrations/offline-translation/src/commonMain/kotlin/app/lekto/integrations/offlinetranslation/Engine.kt)):

```kotlin
fun load(path: String): Boolean
fun generate(prompt: String, onDelta: (String) -> Unit, onError: (String) -> Unit): Boolean  // blocks
fun cancel()      // stop generation, keep the model loaded
fun unload()      // free the model, idempotent
```

The adapter (`LlamatikOfflineTranslator`) serialises generation on a `Mutex`, runs
the blocking call on an injected dispatcher, maps every throwable to a typed
`OfflineFailure`, and relies on `cancel()` being callable from another thread while
`generate` is blocked. `availability()` must never load the model.

| Runtime | `load` | `generate` (blocking + deltas) | `cancel` keeping the model | `unload` | Adapter changes |
|---|---|---|---|---|---|
| **Llamatik jvm** | `LlamaBridge.shutdown(); updateGenerateParams(...); initGenerateModel(path)` — identical to Android | `generateStream(prompt, GenStream)` | `nativeCancelGenerate()` | `shutdown()` | **None to the contract.** The existing `LlamaBridgeEngine` (androidMain) compiles against `core-jvm` because the `LlamaBridge`/`GenStream` API is the same object. The file must move or be duplicated into `jvmMain`; the Gradle dependency moves from `androidMain` to `jvmMain`. |
| **de.kherud** | `new LlamaModel(ModelParameters().setModel(path))` in `try/catch` | `for (o in model.generate(params)) onDelta(o.text)` | `iterator.cancel()` | `model.close()` | New ~40-line class; contract unchanged. Lossless fit. |
| **llamaj.cpp** | `LlamaModel` + `LlamaContext` via FFM | `LlamaIterator` stream | iterator `close()` | close context/model | New adapter **and** JDK 25 runtime; natives to ship/find. |
| **chat.octet** | `new Model(path)` | `for (t in model.generate(...)) onDelta(t.text)` | **no** stop that preserves the model | `model.close()` | Contract change or per-cancel reload. |
| **llama-server** | spawn process, wait for `/health` | read SSE, emit deltas | close the HTTP response, keep the process | kill process | New adapter (process + SSE), contract unchanged. |
| **DJL / jlama / jllama** | — | — | — | — | Not viable (§5). |

Two adapter-level facts worth recording:

1. **The JVM `platformEngine()` must gate on arch, not just OS.** On macOS x64 the
   `LlamaBridge` object fails in its `init` block, so constructing
   `LlamaBridgeEngine` is safe but the first `load()` throws. If `platformEngine()`
   returns an engine there, `availability()` says `Ready` (the model exists) and
   `prepare()` reports `LoadFailed` — a misleading state. Returning `null` for
   unsupported OS/arch is what makes the panel read `EngineUnavailable`, and it is
   a one-function change in
   [`jvmMain/PlatformEngine.kt`](../../integrations/offline-translation/src/jvmMain/kotlin/app/lekto/integrations/offlinetranslation/PlatformEngine.kt).
2. **The module's layout assumes a single engine source set.** `LlamaBridgeEngine`
   lives in `androidMain`; there is no shared `jvmCommon` set, so a desktop engine
   is either a copy in `jvmMain` or a new intermediate source set. This is file
   layout, not contract.

The adapter itself (`LlamatikOfflineTranslator.kt`) needs no change for Llamatik on
desktop: prompt construction, event order, cancellation and release are already
platform-agnostic and tested against a fake in `jvmTest`.

---

## 7. Licensing

| Runtime | Code licence | Bundled natives | Notice obligation | Gate-compatible |
|---|---|---|---|---|
| Llamatik | MIT | llama.cpp + ggml (MIT), whisper.cpp/stable-diffusion.cpp (MIT) | reproduce MIT text + copyright | **yes** |
| de.kherud:llama | MIT | llama.cpp (MIT) | reproduce MIT text | **yes** |
| chat.octet | MIT | llama.cpp (MIT) | reproduce MIT text | **yes** |
| llamaj.cpp | Apache-2.0 | llama.cpp (MIT), shipped separately | Apache-2.0 NOTICE if any; MIT text | **yes** |
| DJL | Apache-2.0 | none published | — | **yes** |
| llama-server | MIT | llama.cpp (MIT) | MIT text | **yes** |

- The production allowlist is Apache-2.0, MIT, BSD-2/3, Zlib, AGPL-3.0 and
  Unicode-3.0 ([`config/dependency-licences.txt`](../../config/dependency-licences.txt));
  every candidate above passes. None is copyleft, so nothing here changes the AGPL
  posture described in [ADR-0011](../adr/0011-agpl3-with-separate-ccbysa-pack.md)
  ("Apache-2.0 and MIT are fine; GPL-2.0-only is not").
- **None of the three JARs contains a `LICENSE`, `NOTICE` or `COPYING` entry**
  (verified by listing every entry of `core-jvm-2.6.0.jar`, `llama-4.2.0.jar` and
  `llama-java-core-1.4.2.jar`). MIT requires the copyright and permission notice to
  travel with copies, so the text belongs in `THIRD-PARTY-NOTICES.md`; today that
  file names Llamatik and llama.cpp and links them but does not reproduce the MIT
  text ([`THIRD-PARTY-NOTICES.md`](../../THIRD-PARTY-NOTICES.md)).
- **Redistribution.** Llamatik, de.kherud and chat.octet put the native binaries
  *inside the installer* — Lekto conveys them, so the notices are due. `llamaj.cpp`
  and DJL expect natives from outside the JAR, so Lekto would either convey them
  itself (same notice obligation) or download them at first use (then the download
  needs the pin-and-digest treatment the model already has, per ADR-0059).
- llama.cpp itself is MIT ([repository](https://github.com/ggml-org/llama.cpp)); the
  model weights are Apache-2.0 and remain outside the Gradle gate, unchanged by any
  of this.

---

## 8. Packaging, size, and macOS signing

### 8.1 How natives are delivered and what they cost

| Runtime | Delivery | Added to each installer | Extracted/used at runtime |
|---|---|---|---|
| Llamatik 2.6.0 | one JAR with all three OS natives | **146 MiB** (153,266,892 B; 393 MiB unpacked) | macOS 51 MiB; Windows 42 MiB; Linux 54 MiB (CPU) or 96 MiB (Vulkan) |
| de.kherud 4.2.0 | one JAR with seven natives | **11.6 MiB** | 4.6–6.0 MiB |
| chat.octet 1.4.2 | one JAR with four natives | **4.0 MiB** | ~2 MiB |
| llamaj.cpp 2.8.1 | none in JAR | llama.cpp shared objects, 12–25 MiB | in place |
| llama-server | upstream archive per platform | 12–25 MiB | runs from the bundle |
| DJL | classpath `native/lib/<classifier>` | not published | — |

The Llamatik JAR is large because Linux ships four builds (two CPU baselines, two
Vulkan). Every desktop installer — including the macOS Intel one that cannot load
it — would carry all 146 MiB unless the dependency is excluded per architecture at
build time.

The model is not in any installer: it is downloaded at first use (1.26 GiB), so
these figures are runtime only.

### 8.2 macOS: signing, hardened runtime and entitlements

Today the release lane does no macOS signing or notarization: `release.yml` builds
`packageDistributionForCurrentOS` and uploads the DMG, and `app/build.gradle.kts`
configures only `bundleID`, `dockName` and the icon — no `signing`, `notarization`
or `entitlementsFile` block
([`release.yml`](../../.github/workflows/release.yml),
[`app/build.gradle.kts`](../../app/build.gradle.kts)). That is outside this
question but is the baseline.

If the DMGs are ever signed and notarized, native libraries become the hard part:

- Notarization requires the **hardened runtime**, which enables **library
  validation** by default: the process may only load libraries signed by Apple or
  by the **same Team ID** as the main executable
  ([Apple: Hardened Runtime](https://developer.apple.com/documentation/security/hardened-runtime),
  [Disable Library Validation entitlement](https://developer.apple.com/documentation/bundleresources/entitlements/com.apple.security.cs.disable-library-validation)).
- JetBrains' Compose signing guide is blunt about JAR-extracted natives: "If you are
  loading native libraries from JVM code, they must be loaded directly from the app
  bundle … That means they cannot first be extracted from a JAR and then loaded
  (what some libraries do)" ([tutorial](https://github.com/JetBrains/compose-multiplatform/blob/master/tutorials/Signing_and_notarization_on_macOS/README.md)).
- **Llamatik always extracts.** Its loader creates a temp directory and
  `System.load`s from there; it has no "library path" override. The bundled dylib
  does carry an `LC_CODE_SIGNATURE` load command, but it is not signed with Lekto's
  Developer ID and has no Team ID in common with the app. Under hardened runtime
  that combination needs
  `com.apple.security.cs.disable-library-validation`, which Apple warns makes
  Gatekeeper checks stricter, or a fork that loads from the bundle.
- **de.kherud can avoid extraction**: `-Dde.kherud.llama.lib.path=<dir>` makes the
  loader use a pre-installed copy first. Compose can place per-arch files with
  `appResourcesRootDir` (`<root>/macos-arm64`, `<root>/macos-x64`, `linux-x64`,
  `windows-x64`) and expose them via the `compose.application.resources.dir` system
  property, so the dylib can be signed as part of the bundle
  ([Compose native distributions](https://www.jetbrains.com/help/kotlin-multiplatform-dev/compose-native-distribution.html)).
- The JVM itself needs `com.apple.security.cs.allow-jit` under hardened runtime;
  jpackage/Compose pass an entitlements file through `entitlementsFile` /
  `runtimeEntitlementsFile`.
- A `llama-server` helper is a nested executable: it must be signed with the same
  Developer ID and included in the notarization submission, but it does not hit the
  JAR-extraction problem.

Windows needs no equivalent for a JNI DLL; an unsigned MSI/EXE still trips
SmartScreen. Linux AppImages are unsigned by convention and unaffected.

---

## 9. Recommendation matrix

### 9.1 "All four shipped desktop artefacts must work"

| Option | What changes | Coverage | Effort | Risks |
|---|---|---|---|---|
| **A1. Rebuilt `de.kherud`** — fork java-llama.cpp, bump its llama.cpp submodule past 2025-08-01, rebuild seven natives | New engine class in `jvmMain`; vendored/forked JAR | all four | **High**: maintain a JNI fork and per-OS native builds; publish to a repository the build can resolve | native build reproducibility, macOS/Windows signing, upstream stays dormant |
| **A2. Bundled `llama-server`** on all four (or only on Intel) | New engine class that spawns the process and reads SSE; four binaries or one Intel binary | all four | **Medium–high**: process lifecycle, port/loopback security, cancellation, packaging per arch | a second failure surface (process dies, port taken); helper signing/notarization; not a JNI engine |
| **A3. Hybrid** — Llamatik on macOS arm64 / Linux x64 / Windows x64, `llama-server` (or a rebuilt JNI) on macOS x64 | Llamatik dependency in `jvmMain` + an arch switch in `platformEngine()` + one Intel-only path | all four | **Medium**: two engines to test, but only one small code path differs | two runtimes to keep current; the Intel path is the least-tested one |
| **A4. `llamaj.cpp`** | JDK 25 desktop runtime; ship or download natives; new adapter | macOS arm64 + Linux x64 only unless custom-built for the rest | **High**: JDK bump + native provisioning, still misses macOS x64/Windows out of the box | not actually a solution for all four |

**Verdict:** there is no single published dependency that satisfies "all four". If
the requirement is real, **A3** is the smallest credible change: Llamatik stays the
engine everywhere it works, and one Intel-only path (preferably the upstream
`llama-server`, which is current and needs no fork) fills the gap. A1 is the most
faithful to the current adapter but turns Lekto into a maintainer of llama.cpp
native builds.

### 9.2 "Three of four; macOS Intel says unavailable"

| Work item | Detail |
|---|---|
| Dependency | `com.llamatik:core-jvm:2.6.0` in `jvmMain` (not the AAR; the JVM artifact carries the same `LlamaBridge` API) |
| Engine | Reuse `LlamaBridgeEngine`; move or duplicate it into `jvmMain` (no contract change) |
| Gate | `platformEngine()` returns `null` unless the OS/arch pair is macOS arm64 (`aarch64`), Linux x86-64 (`amd64`/`x86_64`) or Windows x86-64, so Intel reports `EngineUnavailable` rather than `Ready`→`LoadFailed` |
| UI | Already exists: `OfflineAvailability.Unusable(EngineUnavailable)` drives the "Not available" row and screen ([ADR-0059](../adr/0059-offline-translator-sits-beside-the-provider.md), `docs/design.md` §7.5) |
| Installer | +146 MiB per DMG/MSI/EXE/AppImage; optionally exclude the dependency on `macos-x64` by a build property |
| Docs | ADR-0059's "deferred until the runtime covers those targets" becomes "covered for three of four; macOS Intel is unavailable", and `platforms.md` should say why |

**Verdict:** recommended for the next desktop release. The only shipped target
without coverage is macOS Intel (the lane builds no Linux arm64 artefact), the
runtime is the one already used on Android (2.5.2 today, 2.6.0 the same API), the
adapter and its tests do not change, and the honest "Not available" state already
exists. It costs one dependency, one `os.arch` gate and ~146 MiB per installer.

### 9.3 The decision in one line

> Ship Llamatik 2.6.0 on the three targets it covers and let a macOS Intel build say
> the offline translator is unavailable; revisit "all four" only if Intel demand
> justifies a second native path (a bundled `llama-server` is the cheapest one).

---

## 10. What was not verified

- **No runtime was executed.** The macOS-Intel failure is read from
  `DesktopNativeLoader` and the Mach-O header, not observed on a Mac. The
  `hunyuan-dense` incompatibility of `de.kherud` 4.2.0 is inferred from the llama.cpp
  commit date versus the release date; it was not reproduced by loading the GGUF.
- **Performance on desktop is unknown.** No CPU/GPU timing exists for Hy-MT3 on any
  desktop platform; the only measurements are the Pixel 6a ones in ADR-0059.
- **Maven Central's search index is stale** (it still reports `llamaj.cpp` 0.4.1
  while `repo1` has 2.8.1), so the inventory is built from repository listings and
  release pages, not from a search query. A binding published under a name that
  does not contain `llama` could have been missed.
- **Llamatik may add targets at any time.** The project releases weekly; this
  report is a snapshot of 2.6.0 on 2026-12-12.
- **Whether the macOS DMGs are currently signed at all** was inferred from the
  absence of signing configuration, not from `codesign` on a downloaded artefact.

---

## 11. Sources

All accessed 2026-12-12.

**Llamatik**
- <https://repo1.maven.org/maven2/com/llamatik/core-jvm/maven-metadata.xml>
- <https://repo1.maven.org/maven2/com/llamatik/core-jvm/2.6.0/>
- <https://repo1.maven.org/maven2/com/llamatik/core-jvm/2.6.0/core-jvm-2.6.0.pom>
- <https://repo1.maven.org/maven2/com/llamatik/core-jvm/2.6.0/core-jvm-2.6.0.jar> (SHA-256 `bdc8ca836a65ca2a0d8dc9f3f6392aef09e45a60d985d4f5d5c13e537c79379d`)
- <https://repo1.maven.org/maven2/com/llamatik/core-jvm/2.6.0/core-jvm-2.6.0-sources.jar> (`DesktopNativeLoader.kt`, `LlamaBridge.jvm.kt`)
- <https://repo1.maven.org/maven2/com/llamatik/core-jvm/2.5.2/core-jvm-2.5.2.jar>
- <https://github.com/llamatik/Llamatik/releases/tag/v2.6.0>
- <https://github.com/llamatik/Llamatik/blob/main/.github/workflows/publish-mavencentral.yml>
- <https://github.com/llamatik/Llamatik/blob/main/core/build.gradle.kts>
- <https://github.com/llamatik/Llamatik/blob/main/README.md>

**Alternatives**
- <https://repo1.maven.org/maven2/de/kherud/llama/maven-metadata.xml>
- <https://repo1.maven.org/maven2/de/kherud/llama/4.2.0/llama-4.2.0.pom>
- <https://repo1.maven.org/maven2/de/kherud/llama/4.2.0/llama-4.2.0.jar> (SHA-256 `f8ed8a8420f0648dac695514d03bf627e8c5c8e31edcbbfd0ecee31a71dec0a9`)
- <https://repo1.maven.org/maven2/de/kherud/llama/4.2.0/llama-4.2.0-sources.jar>
- <https://github.com/kherud/java-llama.cpp/releases/tag/v4.2.0>
- <https://github.com/kherud/java-llama.cpp>
- <https://repo1.maven.org/maven2/io/gravitee/llama/cpp/llamaj.cpp/maven-metadata.xml>
- <https://repo1.maven.org/maven2/io/gravitee/llama/cpp/llamaj.cpp/2.8.1/llamaj.cpp-2.8.1.pom>
- <https://repo1.maven.org/maven2/io/gravitee/llama/cpp/llamaj.cpp/2.8.1/llamaj.cpp-2.8.1-sources.jar>
- <https://github.com/gravitee-io/llamaj.cpp>
- <https://repo1.maven.org/maven2/chat/octet/llama-java-core/1.4.2/llama-java-core-1.4.2.jar> (SHA-256 `2b44111e3b75e6c11cce2da9a5ab2f163c84fcc4530aa8d349954fa10a1bd944`)
- <https://repo1.maven.org/maven2/chat/octet/llama-java-core/1.4.2/llama-java-core-1.4.2-sources.jar>
- <https://repo1.maven.org/maven2/chat/octet/octet-chat/1.4.2/octet-chat-1.4.2.pom>
- <https://repo1.maven.org/maven2/ai/djl/llama/llama/0.28.0/llama-0.28.0.pom>
- <https://repo1.maven.org/maven2/ai/djl/llama/llama/0.28.0/llama-0.28.0-sources.jar>
- <https://github.com/deepjavalibrary/djl>
- <https://repo1.maven.org/maven2/com/github/tjake/jlama-core/maven-metadata.xml>
- <https://github.com/tjake/Jlama>
- <https://github.com/crimsonmagick/jllama>

**Model and llama.cpp**
- <https://huggingface.co/tencent/Hy-MT3-1.8B-GGUF>
- <https://huggingface.co/tencent/Hy-MT3-1.8B-GGUF/blob/main/Hy-MT3-1.8B-Q4_K_M.gguf> (GGUF metadata read by 1 MiB range request)
- <https://github.com/ggml-org/llama.cpp>
- <https://github.com/ggml-org/llama.cpp/commit/0f5ccd6fd1a1f709010312933db0316867cc30b6>
- <https://github.com/ggml-org/llama.cpp/releases/tag/b13171>
- <https://github.com/ggml-org/llama.cpp/blob/master/tools/server/README.md>

**macOS packaging**
- <https://developer.apple.com/documentation/security/hardened-runtime>
- <https://developer.apple.com/documentation/bundleresources/entitlements/com.apple.security.cs.disable-library-validation>
- <https://github.com/JetBrains/compose-multiplatform/blob/master/tutorials/Signing_and_notarization_on_macOS/README.md>
- <https://www.jetbrains.com/help/kotlin-multiplatform-dev/compose-native-distribution.html>

**Lekto**
- [`docs/adr/0059-offline-translator-sits-beside-the-provider.md`](../adr/0059-offline-translator-sits-beside-the-provider.md)
- [`docs/adr/0011-agpl3-with-separate-ccbysa-pack.md`](../adr/0011-agpl3-with-separate-ccbysa-pack.md)
- [`docs/platforms.md`](../platforms.md)
- [`config/dependency-licences.txt`](../../config/dependency-licences.txt)
- [`THIRD-PARTY-NOTICES.md`](../../THIRD-PARTY-NOTICES.md)
- [`integrations/offline-translation/build.gradle.kts`](../../integrations/offline-translation/build.gradle.kts)
- [`integrations/offline-translation/src/commonMain/kotlin/app/lekto/integrations/offlinetranslation/Engine.kt`](../../integrations/offline-translation/src/commonMain/kotlin/app/lekto/integrations/offlinetranslation/Engine.kt)
- [`integrations/offline-translation/src/commonMain/kotlin/app/lekto/integrations/offlinetranslation/LlamatikOfflineTranslator.kt`](../../integrations/offline-translation/src/commonMain/kotlin/app/lekto/integrations/offlinetranslation/LlamatikOfflineTranslator.kt)
- [`integrations/offline-translation/src/androidMain/kotlin/app/lekto/integrations/offlinetranslation/LlamaBridgeEngine.kt`](../../integrations/offline-translation/src/androidMain/kotlin/app/lekto/integrations/offlinetranslation/LlamaBridgeEngine.kt)
- [`integrations/offline-translation/src/jvmMain/kotlin/app/lekto/integrations/offlinetranslation/PlatformEngine.kt`](../../integrations/offline-translation/src/jvmMain/kotlin/app/lekto/integrations/offlinetranslation/PlatformEngine.kt)
- [`.github/workflows/release.yml`](../../.github/workflows/release.yml)
- [`app/build.gradle.kts`](../../app/build.gradle.kts)

---

## 12. Tiny GGUF fixture for the desktop CI smoke test

**Added:** 2026-12-12, as a follow-up to §§1–11. §9.2 recommends shipping Llamatik
on the three targets it covers; this section records the tiny model that proves
the native library actually loads and generates on each of them. The shipped
model is 1.26 GiB, so the smoke test needs a fixture. No production code changes
are proposed here.

### 12.1 The fixture: `stories260K.gguf`

| Item | Value |
|---|---|
| File | `stories260K.gguf` |
| Pinned URL | <https://huggingface.co/ggml-org-dev/stories260K/resolve/4fb9893521c60d5a5aea336c7d60e1c09dd39d4c/stories260K.gguf> |
| Size | 1,185,376 bytes (1.13 MiB) |
| SHA-256 | `270cba1bd5109f42d03350f60406024560464db173c0e387d91f0426d3bd256d` |
| GGUF | version 3, 48 tensors, all F32 |
| Architecture | `llama` (Llama 2), 292.80 K parameters, 5 layers, 8 heads / 4 KV heads, 512-token SPM vocab, 2048-token context |
| Licence | MIT, per the upstream `karpathy/tinyllamas` model card; the mirror itself declares no licence and says "test model … not meant for real-world use" |

The file is the F32 GGUF conversion of `karpathy/tinyllamas/stories260K`, the
260 K-parameter Llama 2 model trained on TinyStories. It is the model llama.cpp's
own CI uses: `build-cpu.yml` and `build-riscv.yml` download the `.bin` and
`tok512.bin`, convert them with `llama-convert-llama2c-to-ggml`, and run
`llama-completion` on the result; `build-ibm.yml` fetches the prebuilt big-endian
variant from `ggml-org-dev/stories260K`. The 1.13 MiB file has no op newer than
Llama 2; stock `llama-completion` reads it in the upstream CPU CI. The same bytes
are also at `ggml-org/models/tinyllamas/stories260K.gguf` (commit
`499bc8821c6b12b4e53c5bffcb21ec206f212d81`), so either pin resolves to the same
SHA-256. Its output is nonsense — 260 K parameters cannot translate — but it
produces tokens, which is the property the smoke test needs. GGUF v3 with the
`llama` architecture has been readable since the 2023 loader, so the fixture is
not tied to a particular recent llama.cpp release; the two 2026 commits in
§12.2 are the versions actually measured.

The next-size-up candidates and why they lose:

| Candidate | Size | Verdict |
|---|---:|---|
| `stories15M-q4_0.gguf` | 19,077,344 B (18.2 MiB) | under the 20 MiB budget, but 16× larger for no extra proof; keep as a fallback if a real 32 K vocab is wanted |
| `stories15M.gguf` | 98,357,920 B (93.8 MiB) | exceeds the 50 MiB ceiling |
| TinyLlama-1.1B (any quant) | ~638 MiB | exceeds the ceiling by an order of magnitude |
| `ggml-vocab-*.gguf` | a few hundred KiB | vocab only, no weights: cannot generate |

### 12.2 Compatibility with Llamatik 2.5.2 and 2.6.0

| Llamatik | Maven Central | llama.cpp submodule | Fixture loads? |
|---|---|---|---|
| 2.5.2 | 2026-11-25 | `b1b770d90d94cad9e9ea5b993bdbc383a522fb28` (2026-11-13) | **yes** |
| 2.6.0 | 2026-12-02 | `171527522610996f5f0acf12334e185156ca8f44` (2026-11-26) | **yes** |

Both commits are far newer than the 2025-08-01 `hunyuan-dense` merge (§4) and
than the loader's GGUF v3 support; the fixture's `llama` architecture and all its
tensors predate both. Llamatik's release notes call the 2.5.x engine "llama.cpp
v1.0.0" and 2.6.0's "v1.1.0"; the submodule commits above are the exact trees.
The conservative choice is the **oldest architecture the engine supports — Llama
2 — not a newer tiny model**, because every Llamatik 2.x runtime can read it and
no future bump is likely to drop it.

Measured on Linux x64 with JDK 21.0.12, a standalone `main` against
`core-jvm-2.5.2.jar` and, separately, `core-jvm-2.6.0.jar`, using the adapter's
exact parameters (temperature 0, max 128 tokens, context 4096, batch 512,
4 threads, mmap, no flash attention, 0 GPU layers):

- the native loaded (`libllama_jni.so`, extracted by `DesktopNativeLoader`);
- `initGenerateModel` returned `true` in ~0.9 s;
- `generateStream` produced 155 characters in ~40 ms;
- `shutdown()` returned and released the model.

The generated text was `"Hello, Chicky! Chicken!" replied Chicky.` — semantically
useless, which is why the test asserts non-empty output, not a golden. Both JARs
printed the same result.

macOS x64 remains uncovered (§3.5): the only dylib in the JAR is arm64. The test
must **skip** on that host with an assumption, and the CI matrix must not include
`macos-15-intel` or `macos-13`.

### 12.3 Commit the fixture or download it in CI?

**Recommendation: commit it.** The file is 1,185,376 bytes (1.13 MiB), well under
the 50 MiB ceiling and the same order of magnitude as the 836 KiB of committed UI
goldens:

| Option | Cost | Fit with the repository |
|---|---|---|
| Commit under `integrations/offline-translation/src/jvmTest/resources/gguf/` | +1.13 MiB to a 33 MiB `.git` | matches `docs/development.md#test-data`: fixtures live under `src/<sourceSet>/resources` and are read through `testkit.TestResources`; the repository already commits an 86 KiB EPUB, 56 KiB SQLite dictionaries and 836 KiB of PNG goldens |
| Download in CI from the pinned URL | one `curl` + `sha256sum -c` step per runner | matches the `appimagetool` step in `release.yml` and the model pin in `OfflineModel.kt`, but puts Hugging Face in the critical path of three runners for a 1.13 MiB file |

There is no Git LFS in the repository (`.gitattributes` only pins the line
endings of one TXT fixture), and the workflows have no `actions/cache` for model
files: the existing download patterns are `curl` + `sha256sum -c` for
`appimagetool` and `gh release download` for dictionary packs, both for assets
too large or too generated to commit. A GGUF is binary; add `*.gguf binary` if
the team wants that stated rather than inferred. Commit the file with a
`README.md` beside it recording the URL, commit, SHA-256, size, licence and
provenance. The fixture never enters `jvmMain` or an installer, so it changes
neither `THIRD-PARTY-NOTICES.md` nor the Gradle licence gate — that gate reads
dependencies, not files.

If the team prefers the download pattern, pin the same commit and digest and use
`curl -fL --retry 3` with `sha256sum -c -`, exactly as `release.yml` does for
`appimagetool`; the test then takes the path from a system property instead of
the classpath (below).

Licence note: the upstream `karpathy/tinyllamas` card declares **MIT**; the
`ggml-org-dev/stories260K` mirror has no `license` field and describes itself as
a llama.cpp test model, not a production model. Record both facts, and reproduce
the MIT notice, in the fixture's `README.md`; a test-only file is not conveyed in
any installer, but the repository does redistribute it.

### 12.4 The CI job

**Test.** Put the test in
`integrations/offline-translation/src/jvmTest/kotlin/app/lekto/integrations/offlinetranslation/LlamaBridgeEngineSmokeTest.kt`
and guard it with
`@EnabledIfSystemProperty(named = "lekto.native.smoke", matches = "true")`, so the
ordinary `jvmTest`/`fast` lane does not load the 146 MiB native just to skip.
Wire the Gradle property to the test JVM in
`integrations/offline-translation/build.gradle.kts`:

```kotlin
val nativeSmoke = providers.gradleProperty("lekto.native.smoke").orNull ?: "false"
testRuns["test"].executionTask.configure {
    systemProperty("lekto.native.smoke", nativeSmoke)
}
```

**Body.** Once the desktop engine lands, the test uses the production path:

1. skip on macOS x64 (`Assumptions.assumeFalse(System.getProperty("os.name").startsWith("Mac") && System.getProperty("os.arch") == "x86_64")`);
2. copy the classpath resource to a temporary `.gguf` with `TestResources.bytes`;
3. `val engine = LlamaBridgeEngine(); assertTrue(engine.load(path))`;
4. `generate("Once upon a time", …)`, collect deltas, assert at least one;
5. `engine.unload()`, then delete the temporary file (mmap can hold it on Windows).

**Failure.** The first `LlamaBridge` call runs `DesktopNativeLoader` in the
Kotlin object's `init`. A missing or wrong-architecture native throws
`UnsatisfiedLinkError` there, so JUnit fails before the boolean assertion. A
loader that returns normally but cannot build the context fails
`assertTrue(engine.load(path))`. Wrap the body in
`assertTimeoutPreemptively(Duration.ofSeconds(120))` so a hang also fails.

**Task and dependency.** Run
`./gradlew :integrations:offline-translation:jvmTest --tests "*LlamaBridgeEngineSmokeTest" -Plekto.native.smoke=true --no-daemon`.
The test needs `com.llamatik:core-jvm` on the `jvmTest` runtime classpath: the
desktop-engine change puts it in `jvmMain`; until that lands, add it to
`jvmTest` only, so the rest of the module keeps compiling without the 146 MiB JAR.

**Matrix.** `ubuntu-latest` (x64), `windows-latest` (x64) and `macos-15` (arm64).
`macos-15` is GitHub's current Apple Silicon image and the label `release.yml`
already uses for `macos-arm64`; `macos-14`, the previous arm64 image, is no longer
in GitHub's standard-runner table. Do not add `macos-15-intel` or `macos-13`;
both are x64 and the native is absent there.

```yaml
native-smoke:
  needs: fast
  strategy:
    matrix:
      os: [ubuntu-latest, windows-latest, macos-15] # no macos-15-intel: x64 is not covered
  runs-on: ${{ matrix.os }}
  timeout-minutes: 15
  steps:
    - uses: actions/checkout@v7
    - uses: actions/setup-java@v6
      with: { distribution: temurin, java-version: "21" }
    - uses: gradle/actions/setup-gradle@v6
    - run: ./gradlew :integrations:offline-translation:jvmTest --tests "*LlamaBridgeEngineSmokeTest" -Plekto.native.smoke=true --no-daemon
      shell: bash
```

`shell: bash` is explicit because the Windows runner defaults to PowerShell,
where `./gradlew` resolves to `gradlew.bat`; the same line then runs on all three.

**Path plumbing.** With the fixture committed, no property is needed: the test
reads `/gguf/stories260K.gguf` through `TestResources` and writes a temporary
file. With the download variant, add a `lekto.smoke.model` value beside
`nativeSmoke` and pass it through in the same `testRuns` block:

```kotlin
val smokeModel = providers.gradleProperty("lekto.smoke.model").orNull.orEmpty()
testRuns["test"].executionTask.configure {
    systemProperty("lekto.smoke.model", smokeModel)
}
```

Then pass `-Plekto.smoke.model=$RUNNER_TEMP/stories260K.gguf` in the job.

**Runtime.** The measured test body is ~1.0 s on Linux x64 (0.9 s to load, 40 ms
for 128 tokens). A cold job is dominated by checkout, JDK setup and the 146 MiB
`core-jvm` download: budget 2–4 minutes, under a minute with a warm Gradle cache.
`timeout-minutes: 15` leaves headroom for the first macOS and Windows runs.

**Gating.** The job does not belong in `fast`: that lane is Ubuntu-only and
already runs the adapter's fake-engine tests. Add it to `ci.yml` as its own job;
make it required after it has a green history, or run it from `nightly.yml` until
then. `needs: fast` avoids spending macOS/Windows minutes on a build that is
already red.

### 12.5 What was not verified

- **Windows x64 and macOS arm64 were not executed.** The JAR's DLL and dylib and
  the loader source are the basis for expecting them to work; the matrix is the
  measurement. Linux x64 was measured with both 2.5.2 and 2.6.0.
- **The fixture was driven through `LlamaBridge` directly**, not through
  `LlamaBridgeEngine` or `LlamatikOfflineTranslator`. The calls are identical, but
  the committed smoke test should use the engine so the adapter path is covered.
- **Exact generated text is not pinned.** The 260 K model is deterministic at
  temperature 0 but a llama.cpp bump can change tokenisation or sampling; the
  test asserts only that at least one delta arrives.
- **The 1.26 GiB `hunyuan-dense` model on desktop remains unmeasured**; this
  section adds only a load/generate proof, not a translation-quality one.

### 12.6 Sources for this section

All accessed 2026-12-12.

- <https://huggingface.co/ggml-org-dev/stories260K>
- <https://huggingface.co/ggml-org-dev/stories260K/tree/4fb9893521c60d5a5aea336c7d60e1c09dd39d4c>
- <https://huggingface.co/ggml-org/models/tree/main/tinyllamas>
- <https://huggingface.co/ggml-org/models/resolve/499bc8821c6b12b4e53c5bffcb21ec206f212d81/tinyllamas/stories260K.gguf>
- <https://huggingface.co/karpathy/tinyllamas>
- <https://huggingface.co/karpathy/tinyllamas/raw/main/stories260K/readme.md>
- <https://github.com/ggml-org/llama.cpp/blob/master/.github/workflows/build-cpu.yml>
- <https://github.com/ggml-org/llama.cpp/blob/master/.github/workflows/build-ibm.yml>
- <https://github.com/ggml-org/llama.cpp/blob/master/.github/workflows/build-riscv.yml>
- <https://github.com/ggml-org/llama.cpp/commit/b1b770d90d94cad9e9ea5b993bdbc383a522fb28>
- <https://github.com/ggml-org/llama.cpp/commit/171527522610996f5f0acf12334e185156ca8f44>
- <https://repo1.maven.org/maven2/com/llamatik/core-jvm/2.5.2/>
- <https://repo1.maven.org/maven2/com/llamatik/core-jvm/2.6.0/>
- [`docs/development.md`](../development.md#test-data)
- [`integrations/offline-translation/src/androidMain/kotlin/app/lekto/integrations/offlinetranslation/LlamaBridgeEngine.kt`](../../integrations/offline-translation/src/androidMain/kotlin/app/lekto/integrations/offlinetranslation/LlamaBridgeEngine.kt)
- [`integrations/offline-translation/build.gradle.kts`](../../integrations/offline-translation/build.gradle.kts)
- [`.github/workflows/ci.yml`](../../.github/workflows/ci.yml)
- [`.github/workflows/release.yml`](../../.github/workflows/release.yml)
