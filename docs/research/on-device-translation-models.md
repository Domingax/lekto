# On-device phrase translation: runtimes, models, licences, and prior art

**Date:** 2026-11-30
> **Update (2026-11-30):** the prototype in #368 ran **Hy-MT3-1.8B Q4_K_M** on a 6 GB
> Pixel 6a through llama.cpp (Llamatik): **5.3 s** cold load, **0.67 s** mean first
> token, **1.6 s** for a sentence, **7.3 tok/s** and **1.66 GiB** peak PSS. It also
> settled the prompt: translating the **containing sentence** is correct (10/10),
> while the phrase alone loses polysemy and every labelled or meta-instruction
> wrapper is translated as text. The "no phone measurement" claims below describe
> the state before that run.
**Scope:** Whether Lekto can run a small language model (SLM) or a dedicated neural machine translation (NMT) model **on the device** to play the phrase-translator role, either beside the bring-your-own-key (BYOK) provider ([ADR-0022](../adr/0022-llm-provider-is-reached-by-api-key.md)) or instead of it. The report inventories the runtimes, the candidate models, the licences, the shipped prior art, and the measured evidence. It does **not** choose between them and makes no recommendation.
**Requirements assessed:** Android is the first-class target and desktop/JVM the second; the app is Kotlin Multiplatform with a shared `core` ([ADR-0007](../adr/0007-android-desktop-are-kotlin-multiplatform.md)); there is no Lekto backend ([ADR-0002](../adr/0002-no-backend-server.md)); the app is AGPL-3.0 ([ADR-0011](../adr/0011-agpl3-with-separate-ccbysa-pack.md)); only Apache-2.0, MIT, BSD-2/3-Clause, Zlib, AGPL-3.0 and Unicode-3.0 pass the production dependency gate in [`config/dependency-licences.txt`](../../config/dependency-licences.txt); large derived assets are opened by path ([ADR-0017](../adr/0017-large-derived-assets-open-by-path.md)) and dictionary data is downloaded and SHA-256-pinned ([ADR-0047](../adr/0047-dictionary-data-lives-outside-the-applications-releases.md)); phrase translation today is a streaming OpenAI-compatible chat call behind [`LlmClient.translate`](../../core/src/commonMain/kotlin/app/lekto/core/llm/LlmClient.kt) with the prompt built in [`LlmTranslation.kt`](../../core/src/commonMain/kotlin/app/lekto/core/llm/LlmTranslation.kt) and a 600-character context cap.
**Method:** Primary sources only: the repositories and source files themselves (anti-vocale at commit `9c0c6a81`, RTranslator at `ae96b008`, offline-translator at `2102618`), official runtime documentation and Maven metadata, Hugging Face model cards, `config.json` files and file listings, licence texts, the model authors' papers, Mozilla's public translation-evaluation database, Android/Apple/Google platform documentation, and F-Droid policy. Secondary sources are labelled as such. Every claim carries a URL; version numbers and dates are those observed on 2026-11-30. Claims that could not be traced to the owning source are listed in §8.

> **Headline:**
> - **The capability is already shipped on Android, twice.** [offline-translator](https://github.com/DavidVentura/offline-translator) (F-Droid, GPL-3.0) translates EN↔FR fully offline with Mozilla Bergamot models in a **~24.6 MiB pack per direction**; [RTranslator](https://github.com/niedev/RTranslator) (Apache-2.0) runs NLLB-200-distilled-600M plus Whisper Small through ONNX Runtime with a **1.2 GB first download** and a **6 GB RAM floor**.
> - **There are three product shapes, not two.** Dedicated NMT runs from a **24.6 MiB per-direction Bergamot pack** to **Hy-MT3-1.8B: 1,286 MiB Q4, 102 languages, Apache-2.0**; the 1–4 B general tier is **0.75–2.33 GiB** and mostly publishes no MT benchmark; Gemma 4 E2B is **2,468 MiB**.
> - **Runtime coverage is solved for KMP; licence coverage is not.** ONNX Runtime, LiteRT-LM and llama.cpp (via Llamatik) each ship both an Android AAR and a desktop-JVM artefact and pass the POM allowlist. Bergamot/slimt is MPL-2.0/GPL-2.0 and ML Kit is proprietary, so neither passes the gate as-is.
> - **Weight licences split the field.** Gemma 4 is **Apache-2.0**, but Gemma 3 1B/4B/270M and TranslateGemma are **Gemma Terms**; NLLB is **CC-BY-NC-4.0**; Hunyuan-MT-7B excludes the **EU, UK and South Korea**, while its **Hy-MT 1.8B** successor is **Apache-2.0**; Tower+ is **NC-SA**; M2M-100, Opus-MT, MADLAD, Qwen3, EuroLLM and Seed-X are permissive.
> - **The 1–4 B tier is real but unevenly evidenced.** EuroLLM-1.7B (Apache-2.0, 35 languages) reports FLORES COMET-22 **87.69 EN→FR / 88.95 FR→EN**, and Hy-MT3-1.8B (Apache-2.0, 102 languages) reports TransRubric **75.05**, but Qwen3, SmolLM3 and Salamandra publish **no MT benchmark**; only Gemma 3 1B/4B add a published chrF row (36.7/48.4).
> - **Quality evidence is desktop-shaped.** On Mozilla's own FLORES harness Bergamot/Opus are within ~3 COMET points of Google (0.865/0.862 vs 0.894), but on WMT24++ they fall to 0.757/0.719 vs 0.833; TranslateGemma 4B improves WMT24++ MetricX from 6.97 to 5.32 at 2,375 MiB, and **no phone latency figure existed for any of them before #368**.

---

## 1. How anti-vocale actually does it

anti-vocale is an Android **speech-to-text** app, not a translator: its engines include Gemma (LLM), Whisper, Parakeet TDT, Qwen3-ASR, GigaAM v3, Nemotron 3.5 and Whistle ([README](https://github.com/RisorseArtificiali/anti-vocale)). It is useful here only as an existence proof of a shipped, F-Droid-distributed Android app that downloads multi-gigabyte models, verifies them unevenly, gates them by RAM, and recovers from corruption.

### 1.1 Build and runtime pins

| Item | Value | Source |
|---|---|---|
| App version | `1.18.0-SNAPSHOT`, versionCode 53 | [`app/build.gradle.kts`](https://github.com/RisorseArtificiali/anti-vocale/blob/9c0c6a8111aeea93a7deb040d6f6e1a7892d8ea2/app/build.gradle.kts) |
| Android | minSdk 26, targetSdk 36, compileSdk 36 | same |
| JDK / Kotlin / AGP / Gradle | 21 / 2.4.10 / 9.4.1 / 9.8.0 | [`docs/BUILD.md`](https://github.com/RisorseArtificiali/anti-vocale/blob/9c0c6a8111aeea93a7deb040d6f6e1a7892d8ea2/docs/BUILD.md) |
| NDK | r27 (`27.0.12077973`), pinned for F-Droid reproducibility | [`app/build.gradle.kts`](https://github.com/RisorseArtificiali/anti-vocale/blob/9c0c6a8111aeea93a7deb040d6f6e1a7892d8ea2/app/build.gradle.kts) |
| LiteRT-LM | `com.google.ai.edge.litertlm:litertlm-android:0.17.1` | [`gradle/libs.versions.toml`](https://github.com/RisorseArtificiali/anti-vocale/blob/9c0c6a8111aeea93a7deb040d6f6e1a7892d8ea2/gradle/libs.versions.toml) |
| MediaPipe GenAI fallback | `com.google.mediapipe:tasks-genai:0.10.33` | same |
| sherpa-onnx | v2.0.2 AAR, fetched by script, not committed | [`scripts/fetch-sherpa-aar.sh`](https://github.com/RisorseArtificiali/anti-vocale/blob/9c0c6a8111aeea93a7deb040d6f6e1a7892d8ea2/scripts/fetch-sherpa-aar.sh) |

Two details matter for a translation feature. First, `BUILD.md` is stale: it names `litertlm-android:0.11.0` while the version catalogue pins **0.17.1** (the same file that actually builds). Second, LiteRT-LM v0.10.0+ ships Java 21 bytecode, which forces JDK 21 on the app build ([`docs/BUILD.md`](https://github.com/RisorseArtificiali/anti-vocale/blob/9c0c6a8111aeea93a7deb040d6f6e1a7892d8ea2/docs/BUILD.md)).

### 1.2 Two inference backends, two model families

The app routes everything through a `TranscriptionBackend` registry ([`app/src/main/java/com/antivocale/app/transcription/TranscriptionBackend.kt`](https://github.com/RisorseArtificiali/anti-vocale/blob/9c0c6a8111aeea93a7deb040d6f6e1a7892d8ea2/app/src/main/java/com/antivocale/app/transcription/TranscriptionBackend.kt)):

| Backend | Native runtime | Model family | Role |
|---|---|---|---|
| `SherpaBackend` | sherpa-onnx 2.0.2 (`OfflineRecognizer` / `OnlineRecognizer`) | Parakeet TDT, Whisper, Qwen3-ASR, GigaAM, Nemotron | ASR |
| `ExternalSherpaBackend` | same | Imported Transducer/Whisper/CTC/SenseVoice/Canary/Moonshine/Dolphin | ASR |
| `WhistleBackend` | Cactus Needle JNI | Whistle | ASR |
| `LlmTranscriptionBackend` | LiteRT-LM `Engine` + `Conversation` | Gemma 4 E2B/E4B, Gemma 3n E2B/E4B (`.litertlm`) | ASR **and text generation** |

The last one is the only reusable path for translation. `LlmTranscriptionBackend.generateText(prompt)` delegates to `LlmManager.generateText(prompt)` ([`LlmTranscriptionBackend.kt`](https://github.com/RisorseArtificiali/anti-vocale/blob/9c0c6a8111aeea93a7deb040d6f6e1a7892d8ea2/app/src/main/java/com/antivocale/app/transcription/LlmTranscriptionBackend.kt)); the same Gemma engine already performs summaries, punctuation and transcript Q&A. The model files and download estimates are:

| Model | Download estimate | Actual `.litertlm` | Auth |
|---|---|---|---|
| Gemma 4 E2B | 2,600 MB | 2,468.3 MiB | no |
| Gemma 4 E4B | 3,700 MB | 3,490.0 MiB | no |
| Gemma 3n E2B | 3,300 MB | — | Hugging Face token |
| Gemma 3n E4B | 4,235 MB | — | Hugging Face token |

Sizes are from [`ModelDownloader.kt`](https://github.com/RisorseArtificiali/anti-vocale/blob/9c0c6a8111aeea93a7deb040d6f6e1a7892d8ea2/app/src/main/java/com/antivocale/app/data/ModelDownloader.kt) and the [LiteRT community repo](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/tree/main). The app also sets `useLegacyPackaging = true` for the LiteRT-LM native libraries and declares `libvndksupport.so` and `libOpenCL.so` for the GPU backend ([`docs/BUILD.md`](https://github.com/RisorseArtificiali/anti-vocale/blob/9c0c6a8111aeea93a7deb040d6f6e1a7892d8ea2/docs/BUILD.md)).

### 1.3 Model acquisition and verification

There are three acquisition paths, with three different integrity stories:

1. **Gemma via Hugging Face.** `ModelDownloader` first sends a `HEAD` to `https://huggingface.co/<repo>/resolve/main/<file>`, downloads without auth if public, otherwise asks for a stored token, resumes with HTTP `Range`, retries three times, and writes through a `.tmp` file ([`ModelDownloader.kt`](https://github.com/RisorseArtificiali/anti-vocale/blob/9c0c6a8111aeea93a7deb040d6f6e1a7892d8ea2/app/src/main/java/com/antivocale/app/data/ModelDownloader.kt)). It verifies SHA-256 **only when `expectedSha256` is non-null** — and none of the four Gemma variants sets it. The built-in Gemma download is therefore protected by TLS and a version sidecar, not by a content hash.
2. **sherpa-onnx AAR via GitHub Releases.** The script downloads `sherpa-onnx-2.0.2.aar`, checks only that the first four bytes are `PK`, compares it byte-for-byte with an existing copy, and writes a `.version` sidecar ([`fetch-sherpa-aar.sh`](https://github.com/RisorseArtificiali/anti-vocale/blob/9c0c6a8111aeea93a7deb040d6f6e1a7892d8ea2/scripts/fetch-sherpa-aar.sh)). There is **no SHA-256** on the AAR either.
3. **Sherpa/catalog models.** The curated external catalogue pins a SHA-256 and size per file and **rejects hashless entries**; LFS files are checked against the server-side SHA-256, and plain files get a trust-on-first-use pin ([`docs/external-models.md`](https://github.com/RisorseArtificiali/anti-vocale/blob/9c0c6a8111aeea93a7deb040d6f6e1a7892d8ea2/docs/external-models.md)).

Recovery is load-time, not download-time: a model directory that fails native metadata validation is removed and the user is offered a clean re-download instead of a crash (TASK-660, documented in [`docs/external-models.md`](https://github.com/RisorseArtificiali/anti-vocale/blob/9c0c6a8111aeea93a7deb040d6f6e1a7892d8ea2/docs/external-models.md)). The README also claims a corrupted model directory "heals itself with a fresh download", and that an NNAPI crash resets the provider to CPU on the next launch ([README](https://github.com/RisorseArtificiali/anti-vocale)).

### 1.4 "Fits your device" RAM gating

`DeviceCompatibility` is the useful part to copy. It enforces a **1.5 GB sanity floor**; estimates a model's requirement as **2.5× its download size**, with a **1,200 MB minimum**; and classifies the result as `Fits`, `Tight` (within 25% of the budget), or `DoesNotFit` ([`DeviceCompatibility.kt`](https://github.com/RisorseArtificiali/anti-vocale/blob/9c0c6a8111aeea93a7deb040d6f6e1a7892d8ea2/app/src/main/java/com/antivocale/app/util/DeviceCompatibility.kt)). The verdict is advisory: the user can still install. RAM tiers are read from `ActivityManager.totalMem`: `CONSTRAINED` below 3.5 GiB, `STANDARD` from 3.5 GiB, `HIGH` from 7 GiB; the model tab caps its suggestions at 750 MB for entry devices and 1,500 MB for mid-range ([`docs/model-catalog.md`](https://github.com/RisorseArtificiali/anti-vocale/blob/9c0c6a8111aeea93a7deb040d6f6e1a7892d8ea2/docs/model-catalog.md)).

Applying the same 2.5× rule to the translation candidates gives the practical device classes in §7.2. The formula is a heuristic, not a measurement.

### 1.5 What transfers to translation, and what does not

| anti-vocale component | Reusable for translation? | Why |
|---|---|---|
| Model catalogue schema (id, files, size, SHA-256, languages) | **Yes** | Model-agnostic; the same fields describe an NMT pack or a `.litertlm` |
| Downloader (resume, retry, disk pre-flight, atomic install) | **Yes** | Directly reusable for model weights |
| SHA-256 verification / hashless rejection | **Yes** | The correct pattern; note the Gemma path itself does not use it |
| Version marker and re-download prompt | **Yes** | Solves mutable upstream URLs |
| 2.5× RAM fit badge | **Yes** | Portable heuristic |
| LiteRT-LM `Engine`/`Conversation` text path | **Yes** | The existing Gemma text generation is a working SLM translator candidate |
| Backend registry, foreground service, keep-alive/unload | **Yes** | Operational plumbing, not model-specific |
| sherpa-onnx `OfflineRecognizer`/`OnlineRecognizer` | **No** | ASR only; the repo has no translation/NMT example (§4.2) |
| Audio preprocessing, VAD, chunking, transcript history | **No** | ASR-specific |
| Whisper/Parakeet/Qwen3-ASR/GigaAM model catalogue | **No** | All ASR checkpoints |

The honest summary: anti-vocale proves the **distribution and memory-management** half of on-device models, and it proves that a 2,468 MiB LiteRT-LM model can be loaded on a phone. It does **not** prove anything about translation quality or NMT runtimes.

---

## 2. Runtimes that could run a translation model on the device

### 2.1 Runtime matrix

| Runtime | Latest (2026-11-30) | Android artefact | Desktop-JVM artefact | Licence | Android minSdk / ABIs | Binary size impact | Notes |
|---|---|---|---|---|---|---|---|
| **ONNX Runtime** | 1.32.0, 2026-11-14 | `com.microsoft.onnxruntime:onnxruntime-android:1.32.0` | `com.microsoft.onnxruntime:onnxruntime:1.32.0` | MIT | 24; `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` | 59.3 MB AAR (all ABIs); 55.7 MB JVM jar | Encoder-decoder and LLM graphs; no built-in generation loop |
| **ONNX Runtime GenAI** | docs current; no Maven Central release | Build from source → AAR | Build from source → JAR | MIT | API 27 default; ABI selected at build | Generated AAR/JAR | LLM loop (KV cache, sampling, tools); not drop-in |
| **LiteRT** | 2.4.1, 2026-11-26 | `com.google.ai.edge.litert:litert:2.4.1` | — (LiteRT-LM covers JVM) | Apache-2.0 | 24; `arm64-v8a`, `armeabi-v7a`, `x86_64` | 8.1 MB AAR | Generic `.tflite` graphs |
| **LiteRT-LM** | 0.20.0, 2026-11-23 | `com.google.ai.edge.litertlm:litertlm-android:0.20.0` | `com.google.ai.edge.litertlm:litertlm-jvm:0.20.0` | Apache-2.0 | 24; `arm64-v8a`, `x86_64` | 9.9 MB AAR; 119.8 MB JVM jar (341.5 MB unpacked) | `.litertlm`; Gemma 4; Java 21 bytecode |
| **ExecuTorch** | 1.5.1, 2026-10-01 | `org.pytorch:executorch-android:1.5.1` | No JVM binding | BSD-3-Clause | 23; `arm64-v8a`, `x86_64` | 7.6 MB AAR | `.pte`; Java/Kotlin Android API; C++/Python desktop |
| **llama.cpp** | b12864, 2026-11-30 | `examples/llama.android` + CMake/NDK | Native C/C++; JVM via Llamatik | MIT | Sample 33; NDK build targets `android-28` | A few MB per ABI | GGUF; official Kotlin binding in the sample |
| **Llamatik** (llama.cpp KMP) | 2.5.2, 2026-11-25 | `com.llamatik:core-android:2.5.2` | `com.llamatik:core-jvm:2.5.2` | MIT | 26; `arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86` | 86.1 MB AAR; 149.3 MB JVM jar | KMP Android/iOS/Desktop JVM/WASM; llama.cpp + whisper.cpp |
| **MLC-LLM** | repo pushed 2026-11-21 | Build the MLCChat app from source | Desktop CLI/Python | Apache-2.0 | 26 | Model-specific compiled libs | TVM/MLC compilation per model; no Maven artefact |
| **Bergamot / slimt** | Bergamot 2024-05; slimt 2024-10 | C++/JNI or Wasm | C++ | MPL-2.0 / GPL-2.0 | Proven on Android by two apps | ~25 MB pack, runtime not published | Dedicated NMT only; no general LLM |
| **CTranslate2** | 4.9.1 | No Android prebuilt | Desktop wheels | MIT | No Java binding | — | AArch64 CPU supported, but no Android artifact |
| **ML Kit Translation** | 17.0.3 | `com.google.mlkit:translate:17.0.3` | No | ML Kit Terms | 23 | 27.7 MB AAR | Proprietary; 50+ languages; dynamic models |

Version and size sources: [ONNX Runtime metadata](https://repo1.maven.org/maven2/com/microsoft/onnxruntime/onnxruntime-android/maven-metadata.xml), [ONNX Runtime JVM jar](https://repo1.maven.org/maven2/com/microsoft/onnxruntime/onnxruntime/1.32.0/onnxruntime-1.32.0.jar), [LiteRT metadata](https://dl.google.com/dl/android/maven2/com/google/ai/edge/litert/litert/maven-metadata.xml), [LiteRT-LM metadata](https://dl.google.com/dl/android/maven2/com/google/ai/edge/litertlm/litertlm-android/maven-metadata.xml), [ExecuTorch metadata](https://repo1.maven.org/maven2/org/pytorch/executorch-android/maven-metadata.xml), [llama.cpp releases](https://github.com/ggml-org/llama.cpp/releases), [Llamatik](https://github.com/llamatik/Llamatik), [MLC-LLM Android](https://llm.mlc.ai/docs/deploy/android.html), [ML Kit POM](https://dl.google.com/dl/android/maven2/com/google/mlkit/translate/17.0.3/translate-17.0.3.pom). AAR minSdk and ABI values were read from the published AAR manifests and `jni/` trees on 2026-11-30.

### 2.2 ONNX Runtime

ONNX Runtime is the most conservative fit: **one Java API (`ai.onnxruntime`), two artefacts**, and a decade of mobile production use. The Android AAR contains all four ABIs and a 24 minSdk; the desktop jar contains the JVM bindings and native libraries for Linux, macOS and Windows. ONNX Runtime's own compatibility page says Android is **tested with API 28** and "may be compatible with API level 21+" ([compatibility](https://onnxruntime.ai/docs/reference/compatibility.html)).

For translation there are two shapes. A dedicated encoder-decoder (Opus-MT, NLLB, MADLAD) runs as a normal ONNX graph with a KV cache; RTranslator does exactly this on Android with `onnxruntime-android:1.30.0` and `onnxruntime-extensions-android:0.13.0` ([`app/build.gradle`](https://github.com/niedev/RTranslator/blob/ae96b008e31323ba8b75f94e8b5d4c29b8c1307e/app/build.gradle)). A general LLM needs either ONNX Runtime GenAI's generation loop or a hand-written loop; ONNX Runtime GenAI supports Android and desktop Java, but **must be built from source** and produces its own AAR/JAR ([build-from-source](https://onnxruntime.ai/docs/genai/howto/build-from-source.html)). The documented Android defaults are API 27 and `armeabi-v7a|arm64-v8a|x86|x86_64`.

The cost is binary size: 59.3 MB for the Android AAR (all ABIs; a per-ABI split removes roughly three quarters) and 55.7 MB for the desktop jar. There is no POM-visible "translation" module; the same runtime serves every graph.

### 2.3 LiteRT and LiteRT-LM

LiteRT is Google's on-device graph runtime; LiteRT-LM is the LLM orchestration layer on top of it. The important 2026 fact is that **LiteRT-LM is genuinely cross-platform in Kotlin**: `litertlm-android` and `litertlm-jvm` are published in lockstep, and the official Kotlin guide describes the JVM API as covering **Linux, macOS and Windows** ([LiteRT-LM Android guide](https://ai.google.dev/edge/litert-lm/android)). The JVM jar contains native libraries for `linux-x86_64`, `linux-aarch64`, `darwin-aarch64` and `windows-x86_64`; there is no macOS x86_64 binary in the 0.20.0 jar. The Android AAR contains only `arm64-v8a` and `x86_64`, so 32-bit Android is excluded. The LiteRT and LiteRT-LM Android AARs both declare minSdk 24.

The runtime's own published performance table is in §6.4. The model format is `.litertlm`; Google publishes Gemma 4 E2B/E4B, Qwen3 0.6B and Gemma 3 270M conversions in the [LiteRT community](https://huggingface.co/litert-community). LiteRT-LM powers Chrome, Chromebook Plus and Pixel Watch, which is the strongest production evidence in this survey ([LiteRT-LM README](https://github.com/google-ai-edge/LiteRT-LM)); anti-vocale pins `litertlm-android:0.17.1` and ships Gemma 4 E2B/E4B through this Kotlin API, which is a second production sample.

The constraints are real: Java 21 bytecode, only two Android ABIs, and a 119.8 MB JVM jar (341.5 MB unpacked when all four platform natives are present).

### 2.4 llama.cpp and its Kotlin bindings

llama.cpp is the reference GGUF runtime and is MIT-licensed ([LICENSE](https://github.com/ggml-org/llama.cpp/blob/master/LICENSE)). Its official Android example is a Kotlin app that parses GGUF metadata through a `ContentResolver`, loads a model by path, and collects generated tokens as a Kotlin `Flow` ([`docs/android.md`](https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md)). The sample's `minSdk` is 33, but the documented NDK cross-compile targets `android-28` with `-DANDROID_ABI=arm64-v8a`; `armeabi-v7a` and `x86_64` are build-time choices. There is no official Maven artefact: packaging is CMake/JNI, and the app owns the `.so` files.

For a KMP app the practical wrapper is **Llamatik** (`com.llamatik:core`), a Kotlin Multiplatform SDK that binds llama.cpp, whisper.cpp and stable-diffusion.cpp behind one API and publishes Android AAR and JVM jar artefacts ([README](https://github.com/llamatik/Llamatik), [Maven](https://repo1.maven.org/maven2/com/llamatik/core/maven-metadata.xml)). Version 2.5.2 (2026-11-25) is MIT, minSdk 26, and supports Android, iOS, Desktop JVM and WASM. The binary cost is high: 86.1 MB for the Android AAR and 149.3 MB for the JVM jar, because both bundle several native engines.

For a dedicated NMT model, llama.cpp is the wrong tool in practice: its GGUF path is built around decoder-only LLMs, and none of the Bergamot/Opus apps surveyed runs an encoder-decoder through it. For an SLM (Qwen3 0.6B, Gemma 4 in GGUF, SmolLM3), it is the most portable option.

### 2.5 ExecuTorch

ExecuTorch is Meta's PyTorch edge runtime, BSD-3-Clause, with an Android AAR (`org.pytorch:executorch-android:1.5.1`, minSdk 23) containing `arm64-v8a` and `x86_64` only ([Android guide](https://pytorch.org/mobile/android)). The AAR contains the Java API, JNI, XNNPACK, portable/optimized/quantized kernels and the Llama custom ops. Models are exported ahead of time to `.pte`; the runtime does not run ONNX or GGUF.

The Java/Kotlin API is Android-only. Desktop use is C++ or Python. That makes ExecuTorch a poor fit for Lekto's shared `jvmSharedMain`: it would need a separate Android-only adapter and a separate desktop story. Its published Llama 3.2 1B numbers are good (§6.4), and it has an active release cadence (1.5.1, 2026-10-01), but it does not close the desktop-JVM requirement.

### 2.6 MLC-LLM

MLC-LLM (Apache-2.0) compiles models with TVM into model-specific native libraries, then ships an Android app that loads those libraries plus weights ([Android SDK](https://llm.mlc.ai/docs/deploy/android.html)). The Android app has minSdk 26 and is built from source with the NDK, Rust, CMake and a matching TVM/MLC Python package. There is no generic Maven runtime: every model needs a compiled artefact, and the app bundles or downloads model libraries.

This is a research/deployment stack, not an embeddable library. It covers Android and desktop, but not through a JVM API, and the build pipeline is materially heavier than ONNX Runtime or LiteRT-LM.

### 2.7 Bergamot and slimt

Bergamot is the Mozilla/EU project behind Firefox Translations. The inference engine is a C++ library derived from Marian; `bergamot-translator` is MPL-2.0 ([repo](https://github.com/browsermt/bergamot-translator)), and the smaller `slimt` reimplementation is GPL-2.0 ([repo](https://github.com/jerinphilip/slimt)). The models are Marian `intgemm` binaries, not ONNX or GGUF.

The Android evidence is direct: **offline-translator** ships Bergamot models on F-Droid through a Rust/Uniffi binding to slimt, and **RTranslator 3.0 beta** ships Bergamot models through its own C++ JNI bridge ([`BergamotTranslator.java`](https://github.com/niedev/RTranslator/blob/ae96b008e31323ba8b75f94e8b5d4c29b8c1307e/app/src/main/java/nie/translator/rtranslator/voice_translation/neural_networks/translation/BergamotTranslator.java)). Firefox for Android also uses Bergamot models, with Mozilla's support article stating that translation is limited to **aarch64** devices because the engine runs as WebAssembly ([Firefox Android help](https://support.mozilla.org/en-US/kb/android-translation)).

The maintenance risk is concrete: `bergamot-translator` was last pushed in 2024-05, `slimt` in 2024-10, and `slimt` has 19 stars. Mozilla's active repository is `mozilla/translations` (pushed 2026-11-27), which owns the training pipeline and model registry, not the embeddable engine. A Lekto integration would either vendor a stale C++ engine or adopt the Firefox Wasm build.

### 2.8 CTranslate2 and ML Kit

**CTranslate2** is the engine behind Argos Translate and LibreTranslate. It is MIT, supports x86-64 and AArch64 CPUs, and has prebuilt wheels for desktop Linux/macOS/Windows ([hardware support](https://opennmt.net/CTranslate2/hardware_support.html)). It has **no Android AAR, no Java/Kotlin binding, and no official Bionic build**; an Android port would mean building the C++ library with the NDK and writing JNI. That is a research project, not an integration.

**ML Kit Translation** is the only first-party Android text-translation API found in this survey. It is proprietary: the AAR's POM declares the **ML Kit Terms of Service**, not an OSI licence ([POM](https://dl.google.com/dl/android/maven2/com/google/mlkit/translate/17.0.3/translate-17.0.3.pom)), the terms prohibit reverse engineering, and the SDK may contact Google for model updates and sends usage metrics ([ML Kit terms](https://developers.google.com/ml-kit/terms)). It runs on-device after a model download, supports 50+ languages, and pivots non-English pairs through English ([translation guide](https://developers.google.com/ml-kit/language/translation)). It has no desktop target.

### 2.9 Which runtimes genuinely cover both Android and desktop-JVM

| Runtime | Android | Desktop JVM | One shared API | Practical verdict for KMP |
|---|---|---|---|---|
| ONNX Runtime | ✅ AAR | ✅ jar | ✅ `ai.onnxruntime` | The cleanest shared adapter; LLM loop is the gap |
| ONNX Runtime GenAI | ✅ source build | ✅ source build | ✅ Java API | Works, but build-from-source on both |
| LiteRT-LM | ✅ AAR | ✅ jar | ✅ `com.google.ai.edge.litertlm` | Cleanest first-party LLM path; Java 21, two ABIs |
| llama.cpp + Llamatik | ✅ AAR | ✅ jar | ✅ `com.llamatik` | Works; large binaries; GGUF only |
| MLC-LLM | ✅ source build | ✅ Python/C++ | ❌ | Not a JVM library |
| ExecuTorch | ✅ AAR | ❌ | ❌ | Android-only for Kotlin |
| Bergamot/slimt | ✅ JNI/Wasm | ✅ C++ | ❌ (no Maven) | Works, but stale engine and MPL/GPL |
| ML Kit | ✅ AAR | ❌ | ❌ | Proprietary, Android-only |

Lekto already reaches a local **Ollama** server from desktop ([ADR-0022](../adr/0022-llm-provider-is-reached-by-api-key.md)); that is a desktop-only path and none of the runtimes above changes it. The gap this survey is about is **Android on-device**, where there is no local server to call.

---

## 3. Candidate models for phrase translation

### 3.1 Dedicated NMT

**Opus-MT (Helsinki-NLP).** Per-pair Marian models; the English→French checkpoint is a 6-layer encoder/decoder with a 512-token limit and 59,514-token vocabulary ([`config.json`](https://huggingface.co/Helsinki-NLP/opus-mt-en-fr/blob/main/config.json)). The ONNX export is 47.6 MiB encoder + 54.5 MiB merged int8 decoder = **102.1 MiB** for one direction ([Xenova file listing](https://huggingface.co/Xenova/opus-mt-en-fr/tree/main/onnx)). The Hugging Face card declares **Apache-2.0**, but the upstream OPUS-MT training repository says the pre-trained models are distributed under **CC-BY 4.0** ([OPUS-MT-train README](https://github.com/Helsinki-NLP/OPUS-MT-train)) — a real metadata conflict. Helsinki-NLP publishes **at least 1,000** `opus-mt` checkpoints (the HF API returns 1,000 at its page limit).

**Bergamot / Firefox Translations.** The Mozilla model registry contains **118 model entries**. The EN→FR entry is **31.25M parameters** and **31,561,787 bytes (30.1 MiB)** uncompressed int8 ([models.json](https://storage.googleapis.com/moz-fx-translations-data--303e-prod-translations-data/db/models.json)). The full install pack that offline-translator downloads for EN→FR is **25,752,472 bytes (24.6 MiB)** (model 23,045,432 + lexical shortlist 2,297,334 + vocab 409,706) ([index_v7.json](https://github.com/DavidVentura/offline-translator/blob/210261853a5d8a35bbceb08e83591a53a1a03756/app/src/main/assets/index_v7.json)). The weights are **MPL-2.0** ([mozilla/translations README](https://github.com/mozilla/translations)). Mozilla's own FLORES-200-plus score for EN→FR is BLEU 48.85, chrF 70.80, COMET22 0.8653; FR→EN is 42.95 / 68.07 / 0.8860.

**NLLB-200 distilled 600M.** Meta's 202-language model; 600M parameters, 12 encoder/decoder layers, 1,024 positions, 200-token training max ([`config.json`](https://huggingface.co/facebook/nllb-200-distilled-600M/blob/main/config.json)). The ONNX int8 export is 396.1 MiB encoder + 453.5 MiB merged decoder = **849.6 MiB** ([Xenova listing](https://huggingface.co/Xenova/nllb-200-distilled-600M/tree/main/onnx)). The weight licence is **CC-BY-NC-4.0** ([model card](https://huggingface.co/facebook/nllb-200-distilled-600M)), which is non-commercial.

**MADLAD-400 3B.** Google's 419-language data/model family; the 3B translation checkpoint is 2.94B parameters, 512 positions, 256k vocabulary ([`config.json`](https://huggingface.co/google/madlad400-3b-mt/blob/main/config.json)). It ships a **Q4_K_M GGUF at 1,577.9 MiB** ([file listing](https://huggingface.co/google/madlad400-3b-mt/tree/main)). Licence **Apache-2.0**. The paper claims competitive quality with much larger models across 450+ languages ([arXiv 2309.04662](https://arxiv.org/abs/2309.04662)).

**TranslateGemma 4B / 12B / 27B.** Google's January 2026 translation-specialised Gemma 3 fine-tunes, released in 4B, 12B and 27B ([Gemma releases](https://ai.google.dev/gemma/docs/releases)). The 4B is 4.30B parameters; the Q4_K_M GGUF is **2,374.6 MiB**, and even Q3_K_S is 1,847.6 MiB ([GGUF listing](https://huggingface.co/bullerwins/translategemma-4b-it-GGUF/tree/main)). The model card declares the **Gemma** licence, not Apache-2.0 ([HF metadata](https://huggingface.co/google/translategemma-4b-it)). The paper reports WMT24++ average MetricX **5.32** for 4B vs 6.97 for base Gemma 3 4B, and COMET22 80.1 vs 77.2 ([arXiv 2601.09012](https://arxiv.org/abs/2601.09012)). The card is gated; a secondary summary reports a **2,000-token total input context** ([The Rundown](https://www.therundown.ai/tools/translategemma)), which would make it a sentence/phrase model, not a document translator. The 12B and 27B variants are laptop/workstation-class at any usable quantisation; only the 4B is a phone candidate.

**Hunyuan-MT-7B.** Tencent's 33-language translation model, 8.03B parameters, 32,768 positions, 128k vocabulary ([`config.json`](https://huggingface.co/tencent/Hunyuan-MT-7B/blob/main/config.json)). It reports **first place in 30 of 31 WMT25 language categories** ([model card](https://huggingface.co/tencent/Hunyuan-MT-7B)). Q4_K_M is **4,411 MiB** ([GGUF](https://huggingface.co/mradermacher/Hunyuan-MT-7B-GGUF/tree/main)). The licence is the **Tencent Hunyuan Community License**, which is limited to a territory that **excludes the European Union, the United Kingdom and South Korea**, adds an acceptable-use policy, and requires a separate licence above 100M monthly active users ([License.txt](https://github.com/Tencent-Hunyuan/Hunyuan-MT/blob/main/License.txt)).

**Seed-X 7B.** ByteDance's 28-language translation family, 7B parameters, 32,768 positions, 4,096 sliding window ([`config.json`](https://huggingface.co/ByteDance-Seed/Seed-X-PPO-7B/blob/main/config.json)). Q4_K_M is **4,346 MiB** ([GGUF](https://huggingface.co/mradermacher/Seed-X-PPO-7B-GGUF/tree/main)). The weights use **OpenMDW-1.0**, a permissive MIT-like licence that requires retaining the agreement and notices and terminates patent grants on patent aggression ([LICENSE](https://huggingface.co/ByteDance-Seed/Seed-X-PPO-7B/blob/main/LICENSE)). The paper claims quality on par with Gemini-2.5 and GPT-4o across 28 languages ([arXiv 2507.13618](https://arxiv.org/abs/2507.13618)).

**EuroLLM-1.7B.** A 1.66B European-language model with translation-focused instruction tuning; 4,096 positions ([`config.json`](https://huggingface.co/utter-project/EuroLLM-1.7B-Instruct/blob/main/config.json)), Apache-2.0, Q4_K_M 997 MiB. Its card reports FLORES-200 en→fr COMET **87.69** and fr→en **88.95** ([model card](https://huggingface.co/utter-project/EuroLLM-1.7B-Instruct)). Those are the author's COMET implementation, not the Mozilla harness in §6, so they are not directly comparable.

**Tower+ 2B / 9B.** Unbabel's 22-language translation specialists built on Gemma 2; 8,192 positions, Q4_K_M 1,629 MiB for 2B ([GGUF](https://huggingface.co/DZgas/Tower-Plus-2B-GGUF/tree/main)). The card declares **CC-BY-NC-SA-4.0** ([Tower-Plus-2B](https://huggingface.co/Unbabel/Tower-Plus-2B)), so non-commercial and share-alike.

**ALMA-13B.** A 13B translation model under **MIT** ([card](https://huggingface.co/HaoranXu/ALMA-13B)); it is included as an upper bound only, because a 13B Q4 model needs roughly 8 GiB and is outside phone territory.

### 3.2 General SLMs

**Gemma 4 E2B / E4B.** Released 2026-03-31 under **Apache-2.0**, unlike Gemma 3/3n and TranslateGemma, which remain under the custom Gemma Terms ([release notes](https://ai.google.dev/gemma/docs/releases), [licence](https://ai.google.dev/gemma/docs/gemma_4_license)). E2B is 5.12B total parameters with ~2.3B effective (per-layer embeddings) and 128K context; E4B is 8.0B total / ~4.5B effective ([model card](https://huggingface.co/google/gemma-4-E2B-it)). The `.litertlm` files are **2,468.3 MiB** (E2B) and **3,490.0 MiB** (E4B) ([LiteRT community](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/tree/main)); anti-vocale ships both through LiteRT-LM as its ASR/LLM backend. The card reports MMLU-Pro 60.0 for E2B and 69.4 for E4B, but **no text-MT benchmark**; its translation evidence is audio: CoVoST 33.47 and FLEURS 0.09 for E2B.

**Gemma 3 270M.** 268M parameters (170M embeddings + 100M transformer), 256k vocabulary, 32K context, INT4 QAT checkpoints ([blog](https://developers.googleblog.com/en/introducing-gemma-3-270m/), [model card](https://ai.google.dev/gemma/docs/core/model_card_3)). Q4_K_M is **241.4 MiB** ([GGUF](https://huggingface.co/unsloth/gemma-3-270m-it-GGUF/tree/main)). It is designed for task-specific fine-tuning and instruction following, not as a chat model; Google's own launch material does not report MT quality. Licence: **Gemma Terms of Use** ([HF metadata](https://huggingface.co/google/gemma-3-270m-it)).

**Qwen3 0.6B.** 752M parameters, 32K context, 100+ languages, Apache-2.0 ([model card](https://huggingface.co/Qwen/Qwen3-0.6B)). Q4_K_M is **378.3 MiB**; the LiteRT dynamic-int4 `.litertlm` is **327.6 MiB** ([GGUF](https://huggingface.co/unsloth/Qwen3-0.6B-GGUF/tree/main), [LiteRT community](https://huggingface.co/litert-community/Qwen3-0.6B/tree/main)). The card claims strong multilingual instruction following and translation, but publishes no MT benchmark.

**SmolLM3 3B.** 3.08B parameters, 64K context (128K with YaRN), Apache-2.0, six languages (EN/FR/ES/DE/IT/PT) ([model card](https://huggingface.co/HuggingFaceTB/SmolLM3-3B)). Q4_K_M is **1,827 MiB**. It is a general model with no translation-specific evaluation.

**Salamandra-2B.** 2.25B parameters, 8,192 positions, Apache-2.0, 35 European languages plus code ([model card](https://huggingface.co/BSC-LT/salamandra-2b-instruct)). Q4_K_M is **1,436 MiB**. It is a general European SLM, not an NMT model.

### 3.3 Model matrix

| Model | Coverage | Params | On-disk size (format) | Weight licence | Builds available | Context |
|---|---|---|---|---|---|---|
| [Opus-MT en-fr](https://huggingface.co/Helsinki-NLP/opus-mt-en-fr) | 1 per direction; at least 1,000 checkpoints | ~75M | 102.1 MiB int8 ONNX | Apache-2.0 (HF) / CC-BY-4.0 (upstream) | ONNX, PyTorch | 512 |
| [Bergamot en-fr](https://storage.googleapis.com/moz-fx-translations-data--303e-prod-translations-data/db/models.json) | 118 models, mostly X↔EN | 31.25M | 24.6 MiB pack int8 | MPL-2.0 | Marian intgemm, Wasm/JNI | sentence-level |
| [NLLB-200 distilled 600M](https://huggingface.co/facebook/nllb-200-distilled-600M) | 202 languages | 600M | 849.6 MiB int8 ONNX | CC-BY-NC-4.0 | ONNX, PyTorch | 1,024 positions |
| [MADLAD-400 3B](https://huggingface.co/google/madlad400-3b-mt) | 400+ languages | 2.94B | 1,577.9 MiB Q4_K_M | Apache-2.0 | GGUF, PyTorch | 512 |
| [TranslateGemma 4B](https://huggingface.co/google/translategemma-4b-it) | 55 languages | 4.30B | 2,374.6 MiB Q4_K_M | Gemma Terms | GGUF, PyTorch | 2,000 (secondary) |
| [Gemma 4 E2B](https://huggingface.co/google/gemma-4-E2B-it) | 140+ languages | 5.12B total / 2.3B effective | 2,468.3 MiB `.litertlm` | Apache-2.0 | LiteRT-LM, GGUF, PyTorch | 128K |
| [Gemma 4 E4B](https://huggingface.co/google/gemma-4-E4B-it) | 140+ languages | 8.0B total / 4.5B effective | 3,490.0 MiB `.litertlm` | Apache-2.0 | LiteRT-LM, GGUF, PyTorch | 128K |
| [Gemma 3 270M](https://huggingface.co/google/gemma-3-270m-it) | 140+ languages | 268M | 241.4 MiB Q4_K_M | Gemma Terms | LiteRT, GGUF, PyTorch | 32K |
| [Qwen3 0.6B](https://huggingface.co/Qwen/Qwen3-0.6B) | 100+ languages | 752M | 378.3 MiB Q4_K_M; 327.6 MiB `.litertlm` | Apache-2.0 | LiteRT-LM, GGUF, PyTorch | 32K |
| [SmolLM3 3B](https://huggingface.co/HuggingFaceTB/SmolLM3-3B) | 6 languages | 3.08B | 1,827 MiB Q4_K_M | Apache-2.0 | GGUF, PyTorch | 64K |
| [EuroLLM-1.7B](https://huggingface.co/utter-project/EuroLLM-1.7B-Instruct) | 35 languages | 1.657B | 996.7 MiB Q4_K_M; 1,582 MiB int8 ONNX | Apache-2.0 | GGUF, ONNX, PyTorch, ExecuTorch (community) | 4K |
| [Salamandra-2B](https://huggingface.co/BSC-LT/salamandra-2b-instruct) | 35 European languages + code | 2.25B | 1,436.3 MiB Q4_K_M | Apache-2.0 | GGUF, PyTorch | 8K |
| [Seed-X 7B](https://huggingface.co/ByteDance-Seed/Seed-X-PPO-7B) | 28 languages | 7B | 4,346 MiB Q4_K_M | OpenMDW-1.0 | GGUF, PyTorch | 32K |
| [Tower+ 2B](https://huggingface.co/Unbabel/Tower-Plus-2B) | 22 languages | 2B | 1,629 MiB Q4_K_M | CC-BY-NC-SA-4.0 | GGUF, PyTorch | 8K |
| [Hunyuan-MT-7B](https://huggingface.co/tencent/Hunyuan-MT-7B) | 33 languages | 8.03B | 4,411 MiB Q4_K_M | Tencent Community (no EU/UK/KR) | GGUF, PyTorch | 32K |
| [ALMA-13B](https://huggingface.co/HaoranXu/ALMA-13B) | 6 directions | 13B | ~8 GiB Q4 (est.) | MIT | PyTorch | 512 |

### 3.4 The EN↔FR matrix, per shape

| Shape | EN→FR | FR→EN | Both directions | Licence |
|---|---|---|---|---|
| Bergamot | 24.6 MiB | 25.0 MiB | **49.6 MiB** | MPL-2.0 |
| Opus-MT | 102.1 MiB | 102.1 MiB | **204.2 MiB** | Apache-2.0 / CC-BY-4.0 |
| NLLB-600M | 849.6 MiB (shared) | shared | **849.6 MiB** | CC-BY-NC-4.0 |
| MADLAD-3B | 1,577.9 MiB (shared) | shared | **1,577.9 MiB** | Apache-2.0 |
| Qwen3 0.6B | 378.3 MiB (shared) | shared | **378.3 MiB** | Apache-2.0 |
| Gemma 3 270M | 241.4 MiB (shared) | shared | **241.4 MiB** | Gemma Terms |
| Gemma 4 E2B | 2,468.3 MiB (shared) | shared | **2,468.3 MiB** | Apache-2.0 |
| TranslateGemma 4B | 2,374.6 MiB (shared) | shared | **2,374.6 MiB** | Gemma Terms |
| Gemma 4 E4B | 3,490.0 MiB (shared) | shared | **3,490.0 MiB** | Apache-2.0 |
| Hunyuan-MT-7B | 4,411 MiB (shared) | shared | **4,411 MiB** | Tencent (territorial) |

The storage difference is two orders of magnitude: a Bergamot pair is ~49.6 MiB, a Gemma 4 pair is ~2.41 GiB. That is the central engineering trade-off, before quality and licence.

### 3.5 The mid-tier: 1–4 B models

The survey above keeps returning two poles: a 25 MiB per-pair specialist and a 2.4 GiB Gemma 4. The band between them is where most current open checkpoints live, so it needs its own table rather than a sentence. A row is included only if a public weight file, a readable licence and at least one downloadable runtime artefact can be cited; where no figure is published, the cell says so rather than inferring one. Sizes are Hugging Face file-listing `size` fields in MiB, as in the rest of the report.

| Model | Params | Languages covered | On-disk Q4 / int8 | Weight licence | Published MT score (harness) | Min. phone RAM, 2.5×† | Runtime build that exists |
|---|---|---|---|---|---|---|---|
| [EuroLLM-1.7B-Instruct](https://huggingface.co/utter-project/EuroLLM-1.7B-Instruct) | 1.657B total / 1.133B non-embedding ([card](https://huggingface.co/utter-project/EuroLLM-1.7B-Instruct), [config](https://huggingface.co/utter-project/EuroLLM-1.7B-Instruct/blob/main/config.json)) | **35**: the 24 EU official languages plus Arabic, Catalan, Chinese, Galician, Hindi, Japanese, Korean, Norwegian, Russian, Turkish, Ukrainian ([card](https://huggingface.co/utter-project/EuroLLM-1.7B-Instruct)); 4,096 positions | **996.7 MiB** Q4_K_M ([GGUF](https://huggingface.co/mradermacher/EuroLLM-1.7B-Instruct-GGUF/tree/main)); **1,582 MiB** int8 ONNX ([listing](https://huggingface.co/flackzz/EuroLLM-1.7B-Instruct-ONNX/tree/main)); 1,585.6 MiB XNNPACK PTE ([ExecuTorch](https://huggingface.co/software-mansion/EuroLLM-1.7B-Instruct-ExecuTorch/tree/main)) | **Apache-2.0** | FLORES-200 **COMET-22 87.69 EN→FR / 88.95 FR→EN** (author's harness; metric named in [paper](https://arxiv.org/abs/2409.16235), table in [card](https://huggingface.co/utter-project/EuroLLM-1.7B-Instruct)) | 2,492 MiB (6 GB tight; 8 GB comfortable) | **GGUF, ONNX, ExecuTorch** (community export; no LiteRT) |
| [Qwen3-1.7B](https://huggingface.co/Qwen/Qwen3-1.7B) | 1.7B / 1.4B non-embedding ([card](https://huggingface.co/Qwen/Qwen3-1.7B)) | **100+** languages and dialects (card claim) | **1,056.1 MiB** Q4_K_M ([GGUF](https://huggingface.co/unsloth/Qwen3-1.7B-GGUF/tree/main)); 1,661.7 MiB int8 ONNX ([listing](https://huggingface.co/onnx-community/Qwen3-1.7B-ONNX/tree/main)) | **Apache-2.0** | **None published** — card claims translation, no MT score | 2,640 MiB (6 GB tight; 8 GB comfortable) | **GGUF, ONNX** (no LiteRT) |
| [Qwen3-4B](https://huggingface.co/Qwen/Qwen3-4B) | 4.0B / 3.6B non-embedding ([card](https://huggingface.co/Qwen/Qwen3-4B)) | **100+** languages and dialects (card claim) | **2,381.6 MiB** Q4_K_M ([GGUF](https://huggingface.co/unsloth/Qwen3-4B-GGUF/tree/main)) | **Apache-2.0** | **None published** — no MT benchmark in the model card | 5,954 MiB (8 GB) | **GGUF, ONNX** (LiteRT ships Qwen3.5-4B, not Qwen3-4B) |
| [Gemma 3 1B IT](https://huggingface.co/google/gemma-3-1b-it) | 1.000B: 302M embedding + 698M non-embedding, no vision encoder ([Table 1](https://arxiv.org/abs/2503.19786)) | **140+** languages ([model card](https://ai.google.dev/gemma/docs/core/model_card_3)) | **768.7 MiB** Q4_K_M ([GGUF](https://huggingface.co/unsloth/gemma-3-1b-it-GGUF/tree/main)); 557.3 MiB int4 `.litertlm` ([LiteRT](https://huggingface.co/litert-community/Gemma3-1B-IT/tree/main)) | **Gemma Terms** | WMT24++ **chrF 36.7** (5-shot, pre-trained checkpoint, [Table 13](https://arxiv.org/abs/2503.19786)) | 1,922 MiB (4 GB) | **GGUF, LiteRT** (`.litertlm`) |
| [Gemma 3 4B IT](https://huggingface.co/google/gemma-3-4b-it) | 4.301B: 417M vision + 675M embedding + 3,209M non-embedding ([Table 1](https://arxiv.org/abs/2503.19786)) | **140+** languages ([model card](https://ai.google.dev/gemma/docs/core/model_card_3)) | **2,374.5 MiB** Q4_K_M ([GGUF](https://huggingface.co/unsloth/gemma-3-4b-it-GGUF/tree/main)); 2,440.9 MiB int4 `.task` ([LiteRT](https://huggingface.co/litert-community/Gemma3-4B-IT/tree/main)) | **Gemma Terms** | WMT24++ **chrF 48.4** (5-shot, pre-trained, [Table 13](https://arxiv.org/abs/2503.19786)); as the TranslateGemma base: **MetricX 6.97 / COMET22 77.2** ([arXiv 2601.09012](https://arxiv.org/abs/2601.09012)) | 5,936 MiB (8 GB) | **GGUF, LiteRT** (`.task`) |
| [Salamandra-2B-Instruct](https://huggingface.co/BSC-LT/salamandra-2b-instruct) | 2.253B ([card](https://huggingface.co/BSC-LT/salamandra-2b-instruct)) | **35 European languages + code** (card; 8,192 positions) | **1,436.3 MiB** Q4_K_M ([GGUF](https://huggingface.co/mradermacher/salamandra-2b-instruct-GGUF/tree/main)) | **Apache-2.0** | **None published** — no translation benchmark in the card or technical report | 3,591 MiB (6 GB) | **GGUF** (no ONNX/LiteRT for the base checkpoint) |
| [SmolLM3-3B](https://huggingface.co/HuggingFaceTB/SmolLM3-3B) | 3.08B ([card](https://huggingface.co/HuggingFaceTB/SmolLM3-3B)) | **6 natively supported**: English, French, Spanish, German, Italian, Portuguese (card) | **1,826.6 MiB** Q4_K_M ([GGUF](https://huggingface.co/unsloth/SmolLM3-3B-GGUF/tree/main)) | **Apache-2.0** | **None published** — general model, no MT evaluation | 4,567 MiB (8 GB) | **GGUF, ONNX** |
| [Hy-MT3-1.8B](https://huggingface.co/tencent/Hy-MT3-1.8B) (the Hunyuan-MT 1.8B lineage) | 1.8B | **102** languages ([card](https://huggingface.co/tencent/Hy-MT3-1.8B)); 256K positions; Hy-MT2 was 38 in that paper | **1,286 MiB** Q4_K_M; 1,820.1 MiB Q8_0 ([GGUF](https://huggingface.co/tencent/Hy-MT3-1.8B-GGUF/tree/main)) | **Apache-2.0**, with an explicit "no additional restrictions" statement ([LICENSE.txt](https://huggingface.co/tencent/Hy-MT3-1.8B/blob/main/LICENSE.txt)) | **TransRubric 75.05** average, up from Hy-MT2-1.8B's 56.51 (author's rubric harness, not COMET; [paper](https://arxiv.org/abs/2611.27673)) | 3,215 MiB (6 GB) | **GGUF** (official; no ONNX/LiteRT verified) |
| [MADLAD-400-3B-MT](https://huggingface.co/google/madlad400-3b-mt) | 2.94B | **400+** languages (419); 512 positions ([`config.json`](https://huggingface.co/google/madlad400-3b-mt/blob/main/config.json)) | **1,577.9 MiB** Q4_K ([listing](https://huggingface.co/google/madlad400-3b-mt/tree/main)) | **Apache-2.0** | Author claim only: "competitive with much larger models" across 450+ languages ([arXiv 2309.04662](https://arxiv.org/abs/2309.04662)) | 3,945 MiB (6 GB) | **GGUF, ONNX** (community export) |
| [TranslateGemma 4B](https://huggingface.co/google/translategemma-4b-it) | 4.30B | **55** languages | **2,374.6 MiB** Q4_K_M ([GGUF](https://huggingface.co/bullerwins/translategemma-4b-it-GGUF/tree/main)); 3,715.9 MiB int8 `.task` ([LiteRT](https://huggingface.co/litert-community/TranslateGemma-4B-IT/tree/main)) | **Gemma Terms** | WMT24++ **MetricX 5.32 / COMET22 80.1** (55-pair average, author's harness; [arXiv 2601.09012](https://arxiv.org/abs/2601.09012)) | 5,937 MiB (8 GB) | **GGUF, LiteRT** (`.task` int8) |
| [NLLB-200-distilled-1.3B](https://huggingface.co/facebook/nllb-200-distilled-1.3B) | 1.3B | **202** languages; 1,024 positions ([card](https://huggingface.co/facebook/nllb-200-distilled-1.3B)) | **1,820.4 MiB** int8 ONNX: 736.4 encoder + 1,084 decoder ([listing](https://huggingface.co/fine444666/nllb-200-distilled-1.3B-onnx-int8/tree/main)) | **CC-BY-NC-4.0** | Paper averages only; per-pair EN↔FR not extracted (§8 item 14) | 4,551 MiB (8 GB) | **ONNX** |
| [M2M-100 418M / 1.2B](https://huggingface.co/facebook/m2m100_1.2B) | 418M / 1.2B | **100** languages, 9,900 directions ([card](https://huggingface.co/facebook/m2m100_1.2B)) | **1,091.5 MiB** / **1,444.5 MiB** int8 ONNX (encoder + decoder; [418M](https://huggingface.co/Xenova/m2m100_418M/tree/main), [1.2B](https://huggingface.co/Linguonnx/m2m100-1.2B-onnx/tree/main)) | **MIT** — not CC-BY-NC ([card](https://huggingface.co/facebook/m2m100_1.2B)) | Paper averages only; no single EN↔FR row extracted ([arXiv 2010.11125](https://arxiv.org/abs/2010.11125)) | 2,729 / 3,611 MiB (6 GB) | **ONNX** |
| [Tower+ 2B](https://huggingface.co/Unbabel/Tower-Plus-2B) — **excluded** | 2B | **22** languages; 8,192 positions | **1,629.4 MiB** Q4_K_M ([GGUF](https://huggingface.co/DZgas/Tower-Plus-2B-GGUF/tree/main)) | **CC-BY-NC-SA-4.0** (card metadata; body text says CC-BY-NC-4.0) | Not restated — excluded on licence | 4,074 MiB (8 GB) | **GGUF** |

† RAM floor is anti-vocale's **2.5× download size** heuristic (§1.4), not a measurement; the parenthetical is the smallest device class by that arithmetic with a reader open, marked tight or comfortable. **No mid-tier checkpoint has a published phone RAM measurement.** The nearest measured 1 B-class figure is ExecuTorch Llama 3.2 1B at **1,921 MiB RSS** (§6.4), which is a different model. Measured throughput, not RAM, exists for Qwen3-4B at 8-bit: **12.6–13.8 tok/s** on a OnePlus 15 and **0.7–4.8 tok/s** on a OnePlus 8 Pro ([Mobile AI Factory](https://arxiv.org/abs/2611.13509)).

Three further candidates were checked and are not table rows. **NLLB-200 3.3B is CC-BY-NC-4.0** like the 1.3B ([card](https://huggingface.co/facebook/nllb-200-3.3B)); the only ONNX listing found is fp32 (6,620.1 MiB encoder + 10,158.8 MiB decoder), so no phone-viable quantised build was verified. **ALMA-7B-R exists and is MIT** ([card](https://huggingface.co/haoranxu/ALMA-7B-R)), but **no upstream ALMA checkpoint under 4 B exists** — the HaoranXu family is 7B and 13B only, so it is outside this tier. **Hunyuan-MT-1.8B exists**, contrary to §8 item 11: Tencent renamed the line and publishes **Hy-MT2-1.8B** (2026-05-21, 33 languages on the card) and **Hy-MT3-1.8B** (2026, 102 languages), both **Apache-2.0** ([Hy-MT2 card](https://huggingface.co/tencent/Hy-MT2-1.8B), [Hy-MT3 card](https://huggingface.co/tencent/Hy-MT3-1.8B)); HY-MT1.5-1.8B was released 2025-12-30. The 7B `Hunyuan-MT` licence that excludes the EU/UK/South Korea does **not** carry over to the 1.8B `Hy-MT` releases.

**What the mid-tier buys.** A 1.7–1.8 B checkpoint is **~1.0–1.3 GiB at Q4** and covers either EuroLLM's **35** languages or Hy-MT3-1.8B's **102** in a single file. The sub-2 B tier now has usable translation evidence: EuroLLM reports COMET-22 **87.69 EN→FR / 88.95 FR→EN** on FLORES-200 (0–100 scale), and Hy-MT3-1.8B reports **75.05** average TransRubric against 56.51 for its predecessor. Both are author-run harnesses, so neither can be placed beside Bergamot's **0.8653** in §6.1; they establish that these models translate, not that they beat a 31 M specialist. The 2–4 B general models (Qwen3-4B, Gemma 3 4B, SmolLM3-3B, Salamandra-2B) are **1.4–2.4 GiB** and mostly publish no MT score at all — Gemma 3 is the exception, with chrF **48.4** (4B) and **36.7** (1B) on WMT24++. On devices the 1.7–1.8 B Q4 files imply **2.5–3.2 GiB** by the 2.5× rule, making a **6 GB** phone the arithmetic floor; the 2–4 B files imply **3.5–5.8 GiB** and an **8 GB** phone.

**What it costs.** The RAM floor is the price. A 1.0–1.3 GiB Q4 file becomes **2.5–3.2 GiB** under the heuristic, and the reader, image cache and Compose UI share that budget: a 4 GB phone is out, a **6 GB phone is tight, and only an 8 GB phone is comfortable** once the reader is resident. A 2.4 GiB file becomes **~6.0 GiB** and needs **8 GB minimum**. Against the per-pair shape the multiplier is steep: Bergamot's 24.6 MiB pack sits under the 1,200 MiB floor and runs on a **4 GB** phone, so a 1.0 GiB mid-tier model costs **~40× the storage** (996.7 vs 24.6 MiB) and **~2× the RAM floor** (2,492 vs 1,200 MiB) of the 49.6 MiB EN↔FR pair, while the 2.4 GiB class costs **~100× the storage** and **~5× the RAM**. The one compression escape hatch is Hy-MT2-1.8B's **440.5 MiB 1.25-bit GGUF** ([listing](https://huggingface.co/tencent/Hy-MT2-1.8B-1.25bit-GGUF/tree/main)), which halves the download but has no published phone RAM or quality figure for that quantisation.

**The coverage-vs-size frontier.** For a **known** pair, the small per-pair shape wins on quality per byte. Bergamot's 31.25 M parameters and 24.6 MiB produce a FLORES COMET-22 of **0.8653** on Mozilla's harness, and no mid-tier model publishes a score on that harness at all; nothing in the table shows a 1–4 B model beating it on bytes or on comparable evidence. The mid-tier wins when the pair is **unknown or many**: for 20 languages ↔ English, Bergamot needs about **0.96 GiB of 40 packs** and EuroLLM needs about **1.0 GiB of one file** — the storage is a wash, but the catalogue collapses from 40 downloads, versions and deletions to one, and pairs Mozilla never shipped are covered. The Gemma 4 class (**2.4–3.5 GiB**) wins only on a different axis: prompt-following, a 128 K context, explanation and reuse of the existing chat seam — not MT quality per byte. On the published evidence, paying 2.4 GiB for a general model buys conversational flexibility, not a better translation.

---

## 4. Prior art: shipped on-device translation and model-download apps

### 4.1 Open-source translators

| Project | Platform | Runtime | Model and size | Licence | Fully on-device | Model acquisition | What it proves / disproves |
|---|---|---|---|---|---|---|---|
| **[offline-translator](https://github.com/DavidVentura/offline-translator)** (`DavidVentura/offline-translator`) | Android, F-Droid | slimt (Rust/C++ via Uniffi), MNN for OCR/TTS | Mozilla Bergamot; **24.6 MiB EN→FR**, 25.0 MiB FR→EN | App GPL-3.0; weights MPL-2.0; slimt GPL-2.0 | **Yes** | Bundled catalogue `index_v7.json` + project CDN packs | Per-pair NMT on Android at ~25 MB/direction is a shipping reality; F-Droid accepts the app; the catalogue pins sizes but **no SHA-256 field was found** in `index_v7.json` |
| **[RTranslator](https://github.com/niedev/RTranslator)** (`niedev/RTranslator`) | Android | ONNX Runtime 1.30.0 + extensions 0.13.0 | v2: NLLB-200-distilled-600M int8 + Whisper Small 244M, **1.2 GB** download; v3 beta: Bergamot (FR pack **49.6 MB**), MADLAD 3B int4 **1.38 GB**, HY-MT 1.5 1.8B int8 **1.79 GB** | App Apache-2.0; NLLB **CC-BY-NC-4.0**; MADLAD Apache-2.0; HY-MT Tencent | **Yes** | GitHub Releases and `OnnxModelsEnhancer` release zips | A 600M NMT + 244M ASR stack runs on a **6 GB** phone, uses **1.3 GB** RAM and translates **75 tokens in ~2 s**; v3 proves a multi-model catalogue on Android |
| **[Firefox Translations / Bergamot](https://github.com/mozilla/translations)** | Desktop and Android | Bergamot / slimt, Wasm on Android | [118 models](https://storage.googleapis.com/moz-fx-translations-data--303e-prod-translations-data/db/models.json), **31.5 MB** per direction | MPL-2.0 | **Yes** after pack download | Remote Settings / language-pack download | Per-pair packs at browser scale; [Mozilla's Android help](https://support.mozilla.org/en-US/kb/android-translation) says translation is **aarch64-only** because the engine is WebAssembly |
| **[translateLocally](https://github.com/XapaJIaMnu/translateLocally)** (`XapaJIaMnu/translateLocally`) | Desktop (Qt) | Marian / Bergamot | Bergamot models, tens of MB per pair | App MIT; weights MPL-2.0 | **Yes** | `--available-models` lists online; `--download-model` installs | The catalogue/download UX is not mobile-specific; it is a solved desktop pattern |
| **[Argos Translate](https://github.com/argosopentech/argos-translate)** (`argosopentech/argos-translate`) | Desktop/server (Python) | CTranslate2 | Argos packages (size varies by pair) | App MIT; model licences vary | **Yes** on desktop | Argos package index | **Disproves** CTranslate2 as an Android drop-in: no AAR, no Java binding, no official Bionic build |
| **[LibreTranslate](https://github.com/LibreTranslate/LibreTranslate)** | Server | CTranslate2/Argos | Argos packages | AGPL-3.0 | No (self-hosted server) | Model packages | A server, not an on-device precedent |
| **[LibreTranslator](https://codeberg.org/BeoCode/LibreTranslator)** (Android port) | Android | HTTP client | None (server-side translation) | EUPL-1.2 | **No** | User-supplied LibreTranslate server | **Dropped**: it is a client for a LibreTranslate instance, the repository is archived, and the F-Droid listing is no longer served (404 on 2026-11-30) ([Codeberg](https://codeberg.org/BeoCode/LibreTranslator)) |

The CTranslate2 answer is unambiguous: its prebuilt binaries target desktop x86-64 and AArch64 CPUs, and it exposes C++/Python APIs, not Android AARs or Java bindings ([hardware support](https://opennmt.net/CTranslate2/hardware_support.html)). An Android app can link a self-built CTranslate2 with the NDK, but no app in this survey does; Argos and LibreTranslate are desktop/server tools, and the only Android "LibreTranslate" app is a network client.

### 4.2 On-device LLM apps with model catalogues

| Project | Platform | Runtime | Model / size | Licence | On-device | Model acquisition | What it proves |
|---|---|---|---|---|---|---|---|
| **[PocketPal AI](https://github.com/a-ghorbani/pocketpal-ai)** (`a-ghorbani/pocketpal-ai`) | Android, iOS | llama.rn → llama.cpp | GGUF, quant-dependent (sub-GB to several GB) | MIT | **Yes** | Hugging Face Hub search/download, quant choice, gated models with token | Consumers accept multi-GB downloads and quant selection; the README documents no RAM gate or SHA-256 step |
| **[ChatterUI](https://github.com/Vali-98/ChatterUI)** (`Vali-98/ChatterUI`) | Android | `cui-llama.rn` → llama.cpp | GGUF | AGPL-3.0 | **Yes** | Import from storage or "external model" (no copy) | Sideloading UX works; no catalogue verification |
| **[Layla](https://www.layla-network.ai/offline-ai)** (`layla-network.ai`) | Android, iOS | llama.cpp, LiteRT-LM, ExecuTorch (PTE) | GGUF/PTE; default download ~4 GB (vendor claim) | Proprietary | **Yes** (vendor claim) | In-app model picker and Hugging Face GGUF | A commercial multi-runtime model catalogue is viable; the claims are not independently verifiable |
| **[MLC Chat](https://github.com/mlc-ai/mlc-llm)** (`mlc-ai/mlc-llm`) | Android, iOS, desktop | MLC-LLM / TVM | Compiled model libs + weights, model-specific | Apache-2.0 | **Yes** | Model libraries and weights packaged/downloaded per model | Cross-platform compiled model distribution works, at the cost of a per-model build pipeline |
| **[FUTO Voice Input / Keyboard](https://github.com/futo-org/voice-input)** (`futo-org/voice-input`) | Android | Whisper / Parakeet / asr4all | ASR models, integrated into the keyboard | **FUTO Source First License 1.0** (source-available, not OSI) | **Yes** | Built-in models; separate app for asr4all/Nemotron | On-device model distribution and a ~70 MB standalone APK are viable; **not a translation precedent** and the licence would fail Lekto's allowlist |
| **[sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx)** (`k2-fsa/sherpa-onnx`) | Android, iOS, desktop | sherpa-onnx | ASR/TTS/VAD models | Apache-2.0 | **Yes** | Model downloads | **Disproves** reuse for translation: the repository has no translation/NMT example or model family; it is speech-only |

### 4.3 Shipped platform features

| Feature | Platform | On-device? | Model source | Model / size | Third-party API? | Terms / licence | What it proves |
|---|---|---|---|---|---|---|---|
| **[ML Kit Translation](https://developers.google.com/ml-kit/language/translation)** | Android | **Yes** after model download | Google-trained models, dynamic download via Play Services or bundled | Google NMT; per-pair size unpublished | Yes (`com.google.mlkit:translate:17.0.3`) | **ML Kit Terms**; closed source; may contact Google and sends metrics | Android has a first-party on-device translator, but it is proprietary and Play-Services-shaped |
| **[Google Pixel Live Translate](https://support.google.com/pixelphone/answer/11209263)** | Pixel 6+ | **Yes**; language packs | Google system models | Google system models; pack sizes unpublished | No public API | Proprietary | System-level downloadable packs are a shipped UX; not available to Lekto |
| **[Samsung Interpreter](https://www.samsung.com/au/support/mobile-devices/how-to-use-interpreter-setting)** | Galaxy AI devices (S24 series and newer per secondary) | **Yes** for downloaded packs; some languages hybrid (secondary) | Samsung system models | Samsung system models; pack sizes unpublished (~500 MB is secondary) | No public API | Proprietary; Samsung account required | Same conclusion: pack-based translation is a platform feature, not an app library |
| **[Apple Translation framework](https://developer.apple.com/documentation/translation)** | iOS 17.4+, iPadOS 17.4+, macOS 14.4+ | **Yes**; on-device | Apple system models; language packs installed by the system | Apple system models; pack sizes unpublished | **Yes** (`TranslationSession`) | Proprietary; Apple may collect usage metrics, not content | The closest API precedent for "download a language pack, translate offline"; 9 languages at introduction, Apple-only |
| **[Google Translate offline](https://support.google.com/translate/answer/6142473)** | Android, iOS | **Yes** after pack download | Google offline packs | Google offline packs; sizes unpublished | No public API | Proprietary | Offline packs are normal to users; Google offers an "Upgrade" path to a higher-quality pack, which implies the base pack is not the best model |
| **[AICore / Gemini Nano](https://developers.google.com/ml-kit/genai)** | Android | **Yes** | System service; Gemini Nano 2/3/4 | Gemini Nano 2/3/4; system-managed, no app download | ML Kit GenAI APIs (Beta/Alpha) | **ML Kit GenAI Additional Terms**; closed | **No dedicated text-translation API**: only speech translation (Alpha) and custom prompting via Direct Model Access (Beta) |
| **[DeepL](https://support.deepl.com/)** | Desktop/mobile | No offline mode documented | Server | Server model; no offline pack | API | Proprietary | Excluded: no primary documentation of an on-device mode was found |

### 4.4 What the prior art establishes

1. **Dedicated NMT on Android is not speculative.** Two independent open-source apps ship it: offline-translator with Bergamot/slimt at ~25 MB per direction, and RTranslator with NLLB-600M through ONNX Runtime at 1.3 GB RAM. Both are fully offline after download.
2. **The per-pair model is the cheap shape.** Bergamot's 31M parameters and 24.6 MiB pack are two orders of magnitude below an SLM. Opus-MT's 75M/102 MiB is the next step up. NLLB's 600M/850 MiB buys 202 languages in one file.
3. **The general SLM is the flexible shape.** Gemma 4 E2B (2,468 MiB, Apache-2.0) and Qwen3 0.6B (378 MiB, Apache-2.0) reuse a chat prompt and cover many pairs, but no one publishes their EN↔FR MT quality.
4. **Model-download UX is solved, verification is not uniformly solved.** anti-vocale and offline-translator both ship catalogues; anti-vocale's Gemma path and offline-translator's catalogue do not pin a SHA-256 for every model. Lekto's ADR-0047 already has the stronger pattern.
5. **Platform features do not close the gap for an AGPL app.** ML Kit, Pixel, Samsung and Apple are closed and platform-bound; AICore has no text-translation API. They validate the UX, not the licensing model.
6. **anti-vocale's ASR stack does not generalise.** sherpa-onnx is speech-only; its value to translation is the downloader, catalogue and RAM gate, not the engine.

The technical answer to the research question is therefore **yes for both shapes**: a general SLM can replace the BYOK call behind the existing `LlmClient` seam, and a dedicated NMT engine can be added beside it. The remaining constraints are quality evidence, licence compatibility and the memory/storage budget, not feasibility.

---

## 5. Licence compatibility

### 5.1 Runtime licences against Lekto's allowlist

| Runtime | Licence | POM / repository evidence | Passes `checkDependencyLicences`? |
|---|---|---|---|
| ONNX Runtime | MIT | [POM](https://repo1.maven.org/maven2/com/microsoft/onnxruntime/onnxruntime-android/1.32.0/onnxruntime-android-1.32.0.pom) | **Yes** |
| ONNX Runtime GenAI | MIT | [docs](https://onnxruntime.ai/docs/genai/) (no Maven POM) | Yes in principle; build artefact not on Maven |
| LiteRT | Apache-2.0 | [POM](https://dl.google.com/dl/android/maven2/com/google/ai/edge/litert/litert/2.4.1/litert-2.4.1.pom) | **Yes** |
| LiteRT-LM | Apache-2.0 | [POM](https://dl.google.com/dl/android/maven2/com/google/ai/edge/litertlm/litertlm-android/0.20.0/litertlm-android-0.20.0.pom) | **Yes** |
| ExecuTorch | BSD-3-Clause | [POM](https://repo1.maven.org/maven2/org/pytorch/executorch-android/1.5.1/executorch-android-1.5.1.pom) | **Yes** |
| llama.cpp | MIT | [LICENSE](https://github.com/ggml-org/llama.cpp/blob/master/LICENSE) | Yes (vendored; no POM) |
| Llamatik | MIT | [POM](https://repo1.maven.org/maven2/com/llamatik/core-android/2.5.2/core-android-2.5.2.pom) | **Yes** |
| MLC-LLM / TVM | Apache-2.0 | [LICENSE](https://github.com/mlc-ai/mlc-llm/blob/main/LICENSE) | Yes (vendored) |
| Bergamot | MPL-2.0 | [repo](https://github.com/browsermt/bergamot-translator) | **No** — MPL-2.0 is not on the allowlist (it is GPLv3-compatible via its secondary-licence clause, but the gate would fail) |
| slimt | GPL-2.0 | [LICENSE](https://github.com/jerinphilip/slimt/blob/main/LICENSE) | **No** — GPL-2.0-only is not AGPL-compatible under [ADR-0011](../adr/0011-agpl3-with-separate-ccbysa-pack.md); if the source grants "or later", it would be |
| CTranslate2 | MIT | [repo](https://github.com/OpenNMT/CTranslate2) | Yes, but no Android artefact |
| ML Kit Translation | ML Kit Terms of Service | [POM](https://dl.google.com/dl/android/maven2/com/google/mlkit/translate/17.0.3/translate-17.0.3.pom) | **No** — proprietary, not on the allowlist |

The gate reads **POM licences only**; it cannot see a native `.so` fetched by a script or a model weight. That is why the AAR-fetch and weight-download paths need their own licence review, separate from the Gradle gate.

### 5.2 Weight licences: bundle, download, redistribute

| Model family | Weight licence | Bundle in an AGPL app? | Download at runtime? | Redistribute? | Trap |
|---|---|---|---|---|---|
| Opus-MT | Apache-2.0 on HF; **CC-BY-4.0** upstream | Yes with attribution | Yes | Yes | The two sources disagree; CC-BY-4.0 requires attribution |
| Bergamot | MPL-2.0 | Yes | Yes | Yes | File-level copyleft and "source form" obligations for model files are legally ambiguous |
| MADLAD | Apache-2.0 | Yes | Yes | Yes | None |
| Gemma 4 E2B/E4B | **Apache-2.0** | Yes | Yes | Yes | None (Apache-2.0 is on the allowlist) |
| Gemma 3 270M | **Gemma Terms of Use** | Yes, if the terms and notice flow to recipients | Yes | Yes, with terms | Not OSI; use restrictions; Google may restrict usage remotely |
| TranslateGemma | **Gemma Terms of Use** | Same | Yes | Same | Same |
| NLLB-200 | **CC-BY-NC-4.0** | **No for commercial use** | **No** (NC) | No commercial | Non-commercial clause conflicts with an AGPL app that may be used commercially |
| Hunyuan-MT | **Tencent Hunyuan Community License** | **No in the EU/UK/South Korea** | No in those territories | No outside the territory | Territorial exclusion, AUP, 100M MAU clause |
| Tower+ | **CC-BY-NC-SA-4.0** | **No for commercial use** | No commercial | No commercial | NC + ShareAlike |
| Seed-X | **OpenMDW-1.0** | Yes | Yes | Yes | Retain agreement and notices; patent-termination clause |
| Qwen3 | Apache-2.0 | Yes | Yes | Yes | None |
| SmolLM3 | Apache-2.0 | Yes | Yes | Yes | None |
| EuroLLM | Apache-2.0 | Yes | Yes | Yes | None |
| Salamandra | Apache-2.0 | Yes | Yes | Yes | None |
| ALMA | MIT | Yes | Yes | Yes | None |

The decisive 2026 change is **Gemma 4's Apache-2.0 licence**. The earlier Gemma generations (Gemma 3 270M, Gemma 3n, TranslateGemma) remain under the custom **Gemma Terms of Use** ([terms](https://ai.google.dev/gemma/terms)), which require the distributor to pass on the terms and the use restrictions, and reserve Google's right to restrict usage it believes violates the agreement. Those are not additional permissions an AGPL app can simply absorb; they are terms imposed on every downstream user.

### 5.3 Non-commercial, territorial and share-alike clauses

- **NLLB-200 is CC-BY-NC-4.0** ([card](https://huggingface.co/facebook/nllb-200-distilled-600M)). RTranslator ships it in a free app and describes it as "open-source, but only for non-commercial use" ([README](https://github.com/niedev/RTranslator)). Lekto cannot treat that as a production-weight licence without a commercial agreement.
- **Hunyuan-MT's licence excludes the EU, UK and South Korea** and requires the acceptable-use policy to be passed on ([License.txt](https://github.com/Tencent-Hunyuan/Hunyuan-MT/blob/main/License.txt)). The project has a French/European user base; this is a direct conflict, independent of AGPL.
- **Tower+ is CC-BY-NC-SA-4.0** ([card](https://huggingface.co/Unbabel/Tower-Plus-2B)); the ShareAlike obligation would attach to derivatives of the weights, and the NC clause blocks commercial use.
- **Bergamot's MPL-2.0** is weaker copyleft than the GPL, but it is not on Lekto's allowlist and its application to binary model files is not obvious. It needs a legal opinion, not a table lookup.
- **Opus-MT's dual metadata** (Apache-2.0 on HF, CC-BY-4.0 upstream) is permissive either way, but the attribution obligation differs.

### 5.4 ML Kit and AICore terms

**ML Kit Translation.** The SDK is on-device, but the POM licence is **"ML Kit Terms of Service"**, the code is closed, reverse engineering is prohibited, the SDK may contact Google for bug fixes and updated models, and it sends performance/utilization metrics ([ML Kit terms](https://developers.google.com/ml-kit/terms)). Model installation can be **unbundled via Google Play Services**, bundled, or dynamically downloaded ([installation paths](https://developers.google.com/ml-kit/tips/installation-paths)). For an offline, no-backend, AGPL app this is a triple conflict: a proprietary dependency that fails the licence gate, a Google service dependency for model delivery, and telemetry the app must disclose. The translation text itself stays on-device.

**AICore / Gemini Nano.** The ML Kit GenAI APIs are built on **AICore**, an Android system service that owns Gemini Nano 2/3/4 ([overview](https://developers.google.com/ml-kit/genai)). The task list includes **speech translation (Alpha)** but **not text translation**; text translation is only possible through **Direct Model Access (Beta)**, i.e. prompting Gemini Nano like any other model. The APIs are limited to a device list of flagships and upper-mid-range phones, enforce an **inference quota per app**, and permit inference **only while the app is the top foreground app** (foreground services are blocked). The GenAI Additional Terms prohibit using the services to develop competing models or products and prohibit extracting the weights ([GenAI terms](https://developers.google.com/ml-kit/genai-terms)). This is not an on-device translation API in the sense Lekto needs.

### 5.5 AGPL, F-Droid and the weights question

Lekto's AGPL-3.0 licence and its dependency allowlist are code-level constraints. Model weights are a separate legal object. ADR-0011 already treats the dictionary pack as a **separate CC-BY-SA artefact**, not a combined work; the same reasoning could apply to model weights, but the NC and territorial clauses above are restrictions on **use**, not just on copying, and an AGPL app cannot pass those restrictions through to its users without becoming less free.

F-Droid's inclusion policy requires FLOSS dependencies and allows non-functional assets under less restrictive licences only if redistribution is allowed ([Inclusion Policy](https://f-droid.org/docs/Inclusion_Policy/)); its anti-feature list includes **Non-Free Assets** for non-libre media in things that are not code ([Anti-Features](https://f-droid.org/docs/Anti-Features/)). anti-vocale's own catalogue policy applies a stricter rule than the public F-Droid text: it restricts the curated index to Apache-2.0, MIT, BSD, CC-BY and CC-BY-SA because "F-Droid policy treats runtime-downloaded non-free models as a NonFreeAsset for the whole app" ([`docs/external-models.md`](https://github.com/RisorseArtificiali/anti-vocale/blob/9c0c6a8111aeea93a7deb040d6f6e1a7892d8ea2/docs/external-models.md)). The exact F-Droid treatment of a user-initiated download of a Gemma-Terms model is not settled by the public policy text; see §8.

---

## 6. Quality and performance evidence

### 6.1 Apples-to-apples EN↔FR on Mozilla's harness

Mozilla publishes a SQLite database of final evaluations (`db.sqlite`) with the same test sets and metrics for Bergamot, Google, Microsoft, NLLB and Opus-MT ([database](https://storage.googleapis.com/moz-fx-translations-data--303e-prod-translations-data/db/db.sqlite)). The following numbers are read directly from that database on 2026-11-30; lower MetricX is better, higher BLEU/chrF/COMET is better.

**FLORES-200-plus, EN→FR**

| System | Params | BLEU | chrF | COMET22 | MetricX24 |
|---|---|---|---|---|---|
| Bergamot (base-memory) | 31.25M | 48.85 | 70.80 | 0.8653 | 2.17 |
| Opus-MT en-fr | ~75M | 47.83 | 69.86 | 0.8617 | 2.19 |
| NLLB-200 distilled 600M | 600M | 45.09 | 67.09 | 0.8587 | 2.51 |
| Google v2 | — | 49.96 | 71.10 | 0.8936 | 1.34 |
| Microsoft 3.0 | — | 48.25 | 70.64 | 0.8844 | 1.61 |

**FLORES-200-plus, FR→EN**

| System | BLEU | chrF | COMET22 | MetricX24 |
|---|---|---|---|---|
| Bergamot | 42.95 | 68.07 | 0.8860 | 2.32 |
| Opus-MT fr-en | 41.73 | 66.94 | 0.8835 | 2.46 |
| NLLB-600M | 42.42 | 66.30 | 0.8801 | 2.63 |
| Google v2 | 47.94 | 71.08 | 0.8992 | 1.79 |
| Microsoft 3.0 | 48.10 | 71.10 | 0.8969 | 1.90 |

**WMT24++, EN→FR**

| System | BLEU | chrF | COMET22 | MetricX24 |
|---|---|---|---|---|
| Bergamot | 33.89 | 60.56 | 0.7565 | 5.14 |
| Opus-MT | 29.58 | 55.45 | 0.7193 | 5.95 |
| NLLB-600M | 26.92 | 51.97 | 0.7196 | 6.04 |
| Google v2 | 35.54 | 61.70 | 0.8329 | 2.78 |
| Microsoft 3.0 | 33.53 | 61.18 | 0.8077 | 3.78 |

**WMT24++, FR→EN**

| System | BLEU | chrF | COMET22 | MetricX24 |
|---|---|---|---|---|
| Bergamot | 33.04 | 58.96 | 0.8183 | 4.61 |
| Opus-MT | 31.40 | 57.72 | 0.8120 | 4.89 |
| NLLB-600M | 28.58 | 53.00 | 0.7893 | 5.39 |
| Google v2 | 38.13 | 62.47 | 0.8475 | 3.24 |
| Microsoft 3.0 | 37.27 | 61.91 | 0.8385 | 3.79 |

The pattern is consistent in both directions: **on FLORES the small dedicated models are close to Google** (COMET 0.865 vs 0.894 EN→FR; 0.886 vs 0.899 FR→EN), but **on WMT24++ the gap widens** (0.757 vs 0.833; 0.818 vs 0.848). WMT24++ is the harder, newer test; the small models were trained on older data and degrade more on it.

### 6.2 Author-reported results for the other candidates

| Model | Benchmark | Result | Comparability |
|---|---|---|---|
| Opus-MT en-fr | `newsdiscusstest2015` | BLEU 40.0, chrF 0.643 | Older WMT test set, not FLORES; [card](https://huggingface.co/Helsinki-NLP/opus-mt-en-fr) |
| Bergamot en-fr | FLORES-200-plus | BLEU 48.85, COMET22 0.8653 | Same harness as §6.1; [registry](https://storage.googleapis.com/moz-fx-translations-data--303e-prod-translations-data/db/models.json) |
| NLLB-200 | FLORES-200 | 202 languages; paper reports large gains over prior SOTA | Paper averages, not a specific EN-FR row; [arXiv 2207.04672](https://arxiv.org/abs/2207.04672) |
| MADLAD-400 3B | Paper | "competitive with models significantly larger" on 450+ languages | Author claim, no single EN-FR number in the abstract; [arXiv 2309.04662](https://arxiv.org/abs/2309.04662) |
| TranslateGemma 4B | WMT24++ (55 pairs) | MetricX **5.32**, COMET22 **80.1**; base Gemma 3 4B 6.97 / 77.2 | Author's harness, average over 55 pairs; [arXiv 2601.09012](https://arxiv.org/abs/2601.09012) |
| TranslateGemma 12B | WMT24++ | MetricX 3.60, COMET22 83.5; base 4.86 / 81.6 | Same |
| TranslateGemma 27B | WMT24++ | MetricX 3.09, COMET22 84.4; base 4.04 / 83.1 | Same |
| EuroLLM-1.7B | FLORES-200 | en→fr COMET **87.69**, fr→en **88.95** | Author's COMET implementation, different scale; [card](https://huggingface.co/utter-project/EuroLLM-1.7B-Instruct) |
| Hunyuan-MT-7B | WMT25 | First place in **30 of 31** language categories | Author/competition claim; [card](https://huggingface.co/tencent/Hunyuan-MT-7B) |
| Seed-X 7B | 28 languages | "On par with Gemini-2.5 and GPT-4o" | Author claim, human + automatic eval; [paper](https://arxiv.org/abs/2507.13618) |
| Gemma 4 E2B | MMLU-Pro 60.0, MMMLU 67.4 | No text-MT benchmark | [card](https://huggingface.co/google/gemma-4-E2B-it) |
| Gemma 3 270M | IFEval | Strong instruction following for its size; no MT benchmark | [blog](https://developers.googleblog.com/en/introducing-gemma-3-270m/) |
| Qwen3 0.6B | Multilingual instruction following | No MT benchmark | [card](https://huggingface.co/Qwen/Qwen3-0.6B) |

The only **like-for-like** comparison in this report is §6.1. Everything else is on a different test set, metric implementation, or language pair.

### 6.3 What the numbers mean for phrase translation

- **A dedicated NMT model is the quality-per-byte leader for EN↔FR.** Bergamot at 31M parameters matches Opus-MT at 75M on FLORES and beats NLLB-600M on both FLORES and WMT24++, at roughly 1/20th of NLLB's parameters and 1/35th of its int8 footprint.
- **The general SLMs have no comparable evidence.** Gemma 4 E2B, Qwen3 0.6B and Gemma 3 270M may translate well, but the model cards do not publish EN↔FR MT scores. The 2026 translation-specialised exception, TranslateGemma 4B, does publish WMT24++ numbers and is materially better than base Gemma 3 4B — at 2,375 MiB and under Gemma Terms.
- **The 7B translation specialists are an upper bound, not a phone option.** Hunyuan-MT-7B and Seed-X 7B are 4.2–4.3 GiB at Q4 and carry territorial/NC traps; they show what quality looks like when size is not constrained.

### 6.4 Published on-device latency, memory and throughput

| Runtime / model | Device | Measurement | Source |
|---|---|---|---|
| LiteRT-LM / Gemma 4 E2B (2.58 GB) | Galaxy S26 Ultra, CPU | Prefill 557 tok/s; decode 47 tok/s; TTFT **1.8 s**; peak CPU memory **1,733 MB** | [LiteRT-LM overview](https://ai.google.dev/edge/litert-lm/overview) |
| LiteRT-LM / Gemma 4 E2B | Galaxy S26 Ultra, GPU | Prefill 3,808 tok/s; decode 52 tok/s; TTFT **0.3 s**; peak CPU memory **676 MB** | same |
| LiteRT-LM / Gemma 4 E2B | Linux, RTX 4090 | Prefill 11,234 tok/s; decode 143 tok/s; TTFT 0.1 s; peak CPU memory 913 MB | same |
| ExecuTorch / Llama 3.2 1B SpinQuant | OnePlus 12 | Decode **50.2 tok/s**; TTFT 0.3 s; PTE 1,083 MiB; RSS 1,921 MiB | [ExecuTorch Llama README](https://github.com/pytorch/executorch/blob/main/examples/models/llama/README.md) |
| ExecuTorch / Llama 3.2 1B QAT+LoRA | OnePlus 12 | Decode **45.8 tok/s**; TTFT 0.3 s; PTE 1,127 MiB; RSS 2,255 MiB | same |
| llama.cpp / Qwen3 0.6B, 4-bit CPU | OnePlus 15 | **72 tok/s** decode; best prompt processing 309 tok/s | [Mobile AI Factory, arXiv 2611.13509](https://arxiv.org/abs/2611.13509) |
| llama.cpp / Qwen3 0.6B, 4-bit CPU | Galaxy S23 | **50 tok/s** decode | same |
| llama.cpp / Qwen3 0.6B, 4-bit CPU | OnePlus 8 Pro | **48 tok/s** decode | same |
| llama.cpp / Qwen3 0.6B, 4-bit CPU | Redmi 9A | **1.7 tok/s** decode; worst prompt processing 3.3 tok/s | same |
| RTranslator / NLLB-600M int8 | Unspecified Android | **2 s for 75 tokens**; **1.3 GB** RAM | [RTranslator README](https://github.com/niedev/RTranslator) |
| RTranslator / NLLB-600M (unoptimised ONNX) | Unspecified Android | 8 s for 75 tokens; 2.5 GB RAM | same |

The spread is the story. On a 2026 flagship, Gemma 4 E2B (2,468 MiB) starts answering in **0.3–1.8 s** and decodes at **47–52 tok/s**. On a 4 GB budget phone, Qwen3 0.6B decodes at **1.7 tok/s**, so a 20-token translation takes ~12 s before prompt processing; the same paper measures prompt processing at **3.3 tok/s**, so a 600-character context (~150 tokens) adds ~45 s. Those are arithmetic projections from measured throughput, not end-to-end measurements.

### 6.5 The measurement gap

anti-vocale's README states the problem better than this report can: "Published WER numbers almost never match real-phone experience: they are typically measured on full-precision models running on desktops, before quantization and before vendor-specific Android quirks" ([README](https://github.com/RisorseArtificiali/anti-vocale)). The same applies to BLEU/COMET/MetricX. None of the translation numbers in §6.1–§6.2 was measured on a phone, and none of the on-device numbers in §6.4 is a translation benchmark. The two literatures do not meet.

---

## 7. The honest cost

### 7.1 Storage and per-pair matrix

| Shape | EN↔FR both directions | 20 languages ↔ EN | Model updates | Licence complexity |
|---|---|---|---|---|
| Bergamot | **~49.6 MiB** | ~40 packs × 24.6 MiB ≈ **0.96 GiB** | Per-pack; Mozilla registry | MPL-2.0; stale engine |
| Opus-MT | **~204 MiB** | ~40 × 102 MiB ≈ **4.0 GiB** | Per-direction; 1,000+ checkpoints | Apache/CC-BY metadata conflict |
| NLLB-600M | **~850 MiB** once | ~850 MiB once | One file | **NC** |
| MADLAD-3B | **~1,578 MiB** once | same | One file | Apache-2.0 |
| Qwen3 0.6B | **~378 MiB** once | same | One file | Apache-2.0 |
| Gemma 3 270M | **~241 MiB** once | same | One file | Gemma Terms |
| Gemma 4 E2B | **~2,468 MiB** once | same | One file | Apache-2.0 |
| TranslateGemma 4B | **~2,375 MiB** once | same | One file | Gemma Terms |

The per-pair shape is cheap in bytes but expensive in catalogue size: 20 languages ↔ English means 40 Bergamot packs (~1 GiB) or 40 Opus-MT packs (~4 GiB), each with its own download, version and deletion. The one-model shape is expensive in bytes but trivial in catalogue size: one 0.24–2.41 GiB file covers every pair the model knows.

Lekto's reader already treats the dictionary pack as a large derived asset opened by path ([ADR-0017](../adr/0017-large-derived-assets-open-by-path.md)); model weights fit the same storage shape, but they are **not** user data and do not belong in the vault ([ADR-0005](../adr/0005-vault-holds-user-data-only.md)).

### 7.2 RAM ceiling with a reader open

Applying anti-vocale's 2.5× heuristic to the candidates:

| Model | Download | 2.5× budget | Device class that fits |
|---|---|---|---|
| Bergamot | 24.6 MiB | 1,200 MiB (floor) | 4 GB |
| Opus-MT | 102 MiB | 1,200 MiB (floor) | 4 GB |
| Qwen3 0.6B | 378 MiB | 1,200 MiB (floor) | 4 GB |
| Gemma 3 270M | 241 MiB | 1,200 MiB (floor) | 4 GB |
| NLLB-600M | 850 MiB | 2,125 MiB | 4 GB tight, 6 GB comfortable |
| MADLAD-3B | 1,578 MiB | 3,945 MiB | 6 GB |
| Gemma 4 E2B | 2,468 MiB | 6,170 MiB | 8 GB |
| TranslateGemma 4B | 2,375 MiB | 5,938 MiB | 8 GB |

These are heuristics, not guarantees. The measured peak for Gemma 4 E2B on a flagship is **1,733 MB CPU** / **676 MB GPU** ([LiteRT-LM](https://ai.google.dev/edge/litert-lm/overview)), and RTranslator's NLLB-600M uses **1.3 GB** ([README](https://github.com/niedev/RTranslator)). The reader itself needs memory for the EPUB text, images and Compose UI; the model and the reader share one process. Android 17 adds a **per-app total-memory limit scaled to device RAM**, enforced with zRAM throttling and then process termination ([Android 17 behaviour changes](https://developer.android.com/about/versions/17/behavior-changes-all)); the exact formula is not published. A 2,468 MiB model plus a reader on a 4 GB phone is not a safe target; a 6 GB phone is the practical floor for NLLB/MADLAD and 8 GB for Gemma 4 E2B.

### 7.3 First-token latency

Published **TTFT** numbers exist only for flagship-class devices: 0.3 s (Gemma 4 E2B GPU), 1.8 s (Gemma 4 E2B CPU), 0.3 s (Llama 3.2 1B SpinQuant). For a mid-range phone, the Qwen3 0.6B throughput spread (72 → 1.7 tok/s) is the best available proxy. A translation panel that opens on a tap and waits 1–2 s is a different product from one that waits 10–50 s; the latter is what the budget-phone arithmetic predicts for an SLM with a 600-character prompt.

Dedicated NMT has a different latency profile: one encoder pass plus a short decoder loop, no 600-character chat prompt. RTranslator's 75-token NLLB decode in **2 s** is the only NMT device measurement in this survey; Bergamot and Opus-MT have no published phone latency. Mozilla ships Bergamot in Firefox for Android, which proves it runs, not how fast it feels.

### 7.4 Download and update UX

The recurring requirements from the prior art:

- **Resumable, retried downloads** with a disk pre-flight: anti-vocale uses HTTP `Range`, three retries and a `.tmp` file ([`ModelDownloader.kt`](https://github.com/RisorseArtificiali/anti-vocale/blob/9c0c6a8111aeea93a7deb040d6f6e1a7892d8ea2/app/src/main/java/com/antivocale/app/data/ModelDownloader.kt)); Lekto's `JvmPackDownloader` already streams, checks SHA-256 and renames atomically ([`JvmPackDownloader.kt`](../../core/src/jvmSharedMain/kotlin/app/lekto/core/dictionary/JvmPackDownloader.kt)).
- **A versioned manifest with immutable URLs and SHA-256**: ADR-0047's pattern. Hugging Face's `resolve/main` path is mutable; anti-vocale records a `.version` sidecar because "HF lets authors replace a file's bytes under the same path" ([`ModelDownloader.kt`](https://github.com/RisorseArtificiali/anti-vocale/blob/9c0c6a8111aeea93a7deb040d6f6e1a7892d8ea2/app/src/main/java/com/antivocale/app/data/ModelDownloader.kt)). A production catalogue would need to pin a commit or a hash, not `main`. A model download is a fetch from the model host, not a Lekto backend; ADR-0047 already treats dictionary data as a downloadable artifact, and model weights fit that shape.
- **A fit badge and a size on the card**: anti-vocale's 2.5× rule and tier suggestions; PocketPal's "pick one that fits your phone"; Layla's model picker. The user needs to know that a 2.4 GiB download will not run on a 4 GB phone before spending the bandwidth.
- **A delete path and a storage-usage view**: every app in §4 has one. Models are the largest thing the app will ever store.
- **A recovery path**: anti-vocale deletes a corrupt model directory and offers re-download; offline-translator has a "repair" download. A half-written 2.4 GiB file is a support burden if the app only reports "model failed".

### 7.5 Engineering surface

| Work item | Dedicated NMT (Bergamot/Opus) | General SLM (Gemma/Qwen) |
|---|---|---|
| Runtime | ONNX Runtime (Opus/NLLB/MADLAD) or JNI/Wasm (Bergamot) | LiteRT-LM or llama.cpp/Llamatik |
| Prompt integration | New seam: NMT takes a source sentence + language pair, not a chat prompt | Reuses `translationPrompt` and `Flow<LlmTranslationEvent>` |
| Language pair | Per-pair model id; source language must be known/detected | Target language in the prompt; source inferred |
| Streaming | One sentence at a time; no token deltas | Token deltas, same as today |
| Binary | ONNX AAR 59 MB or vendored C++ | LiteRT-LM 10 MB or Llamatik 86 MB |
| Model catalogue | 40+ packs for 20 languages | One file per model |
| Licence review | MPL-2.0/GPL-2.0 or Apache/CC-BY | Apache-2.0 (Gemma 4/Qwen3) or Gemma Terms |
| Quality evidence | Strong FLORES/WMT24++ NMT numbers | No EN↔FR MT numbers for the small models |

The current `LlmClient` seam carries `LlmTranslationRequest(config, apiKey, messages)` and returns a `Flow` of `Delta`/`Failed` ([`LlmClient.kt`](../../core/src/commonMain/kotlin/app/lekto/core/llm/LlmClient.kt)). A general SLM fits it almost unchanged, so it can be a drop-in replacement for the BYOK provider. A dedicated NMT engine does not: it needs a different request (source text, source language, target language, model id) and a different lifecycle (load/unload a model, not open a socket), so it would be a second translation engine rather than a replacement behind the same seam. That is the main architectural fork, independent of quality.

Both Android and desktop are JVM in Lekto, so ONNX Runtime's `ai.onnxruntime` and LiteRT-LM's Kotlin API can live in `jvmSharedMain` behind one adapter. That is a genuine cost saving compared with an iOS target. It does not remove the per-platform AAR/JAR dependency split, the ProGuard keep rules, or the ABI splits.

### 7.6 What shipping would actually require

A minimum honest scope for one pair (EN↔FR) with a dedicated NMT shape:

1. A model catalogue with one entry per direction, a pinned SHA-256, a size, a language pair and a licence field.
2. A downloader with resume, retry, disk pre-flight, atomic install, versioning and deletion.
3. A runtime adapter: ONNX Runtime for Opus/NLLB/MADLAD, or a C++/JNI bridge for Bergamot.
4. A new translation seam or an adapter that maps the existing `LlmTranslationRequest` onto an NMT request.
5. A RAM fit check and a model-management screen.
6. A licence audit for the weights, separate from `checkDependencyLicences`.
7. Tests: model load failure, hash mismatch, out-of-disk, low-memory kill, corrupt model, language-pair mismatch.

For a general SLM shape, items 1–3 and 5–7 remain; item 4 collapses into the existing `LlmClient`. The model is larger, the catalogue is smaller, and the quality evidence for EN↔FR is absent.

---

## 8. What we could not verify

1. **No end-to-end phone latency or RAM measurement existed for most of these models.** The LiteRT-LM, ExecuTorch and Mobile AI Factory numbers are chat/LLM benchmarks; RTranslator's 2 s/75 tokens is the only NMT device number, and its device is unspecified. Hy-MT3-1.8B was measured on a 6 GB phone by #368 (see the update at the top); EuroLLM, Bergamot, Opus-MT, NLLB and TranslateGemma remain unmeasured on a phone.
2. **TranslateGemma's model card is gated.** Its 2,000-token context and "runs on mobile" claims come from secondary summaries; the WMT24++ numbers are from the paper, not the card. The 4B's actual phone memory footprint is unmeasured.
3. **Gemma 4 E2B's text-MT quality is unpublished.** The card's translation evidence is audio (CoVoST/FLEURS), not text. The same applies to Qwen3 0.6B, Gemma 3 270M, SmolLM3 and Salamandra.
4. **Mozilla's Android support page is JS-rendered.** The aarch64-only statement is from the page's indexed text; the page itself returned a client challenge on 2026-11-30. The underlying claim (Firefox Android translation runs as WebAssembly) is consistent with Mozilla's engine but was not re-read from a rendered page.
5. **ML Kit per-language model sizes and quality are not published.** Google documents dynamic downloads and "same models as Google Translate offline", but not the bytes per pair or a benchmark.
6. **Pixel/Samsung/Apple language-pack sizes are not published.** The ~500 MB Samsung figure is secondary; Apple does not publish pack sizes.
7. **F-Droid's treatment of runtime-downloaded Gemma-Terms weights is not settled by the public policy text.** anti-vocale's free-licences-only catalogue is its own policy, not an F-Droid ruling. Whether F-Droid would flag a Lekto build that downloads Gemma 3 270M is unknown.
8. **MPL-2.0 obligations for binary model weights are legally ambiguous.** Whether the "source form" of a quantised Bergamot model must be offered is a legal question, not a table lookup.
9. **slimt's exact licence is unresolved.** The repository's `LICENSE` is GPLv2; no "or later" grant was found in the files checked. GPL-2.0-only is incompatible with AGPL-3.0 under ADR-0011; GPL-2.0-or-later would be compatible. offline-translator (GPL-3.0) linking slimt suggests the maintainers believe it is compatible, but that is not a licence grant.
10. **ONNX Runtime GenAI's repository visibility/status is unclear.** The docs link to `https://github.com/microsoft/onnxruntime-genai` returned 404 on 2026-11-30; the documentation and build-from-source pages are live, but there is no Maven Central artefact and no release page to date.
11. **Hunyuan-MT 1.8B exists, under the `Hy-MT` name.** Tencent publishes `tencent/Hy-MT2-1.8B` (2026-05-21, 33 languages) and `tencent/Hy-MT3-1.8B` (2026-11, 102 languages), both **Apache-2.0**; HY-MT1.5-1.8B was released 2025-12-30 (§3.5). The earlier statement that Tencent listed only the 7B and Chimera 7B was true of the `Hunyuan-MT` repository name, not of the lineage; RTranslator's "HY-MT 1.5 1.8B" matches the 2025-12-30 release.
12. **The exact Android 17 per-app memory cap formula is unpublished.** The behaviour-change page describes RAM-scaled limits and `MemoryLimiter:AnonSwap`, not the threshold. The 2.5× table is a heuristic.
13. **Thermal throttling is qualitative.** The Mobile AI Factory paper notes that thermal state changes which configuration meets a requirement; it does not publish a throttling curve. Sustained translation on a phone is unmeasured.
14. **NLLB's per-pair EN↔FR paper numbers were not extracted.** The report uses Mozilla's harness instead, which is a different evaluation; the NLLB paper's own table was not parsed.
15. **Whether Gemma Terms are AGPL-compatible for bundling is a legal question.** The terms impose use restrictions and a notice obligation; Apache-2.0 (Gemma 4) does not. This report records the terms, not a legal conclusion.
16. **Whether a model can be loaded while a large EPUB reader is active is unmeasured.** The RAM table is arithmetic; no one has profiled Lekto's reader plus a 2,468 MiB model.
17. **DeepL's offline story was not verified from DeepL's own help centre.** The help centre returned a Cloudflare challenge; secondary sources say every translation is server-side. DeepL is therefore excluded rather than counted as prior art.
18. **The quality of Qwen3 0.6B, Gemma 3 270M and SmolLM3 as translators is unknown.** Their cards claim multilingual ability but publish no MT benchmark; a "it can translate" demo is not evidence of phrase-level quality.

---

*All product names, versions and licences are those observed on 2026-11-30. File sizes on Hugging Face are the `size` fields returned by the HF API in MiB (1 MiB = 1,048,576 bytes); Android artefact sizes are HTTP `Content-Length` values in decimal bytes. Model weights are not dependencies of the Gradle build and are not seen by `checkDependencyLicences`; their licences were read from the model cards and licence files cited above.*
