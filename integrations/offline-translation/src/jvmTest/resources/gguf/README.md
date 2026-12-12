# `stories260K.gguf` — the native smoke fixture

A 1.13 MiB Llama 2 GGUF used by `LlamaBridgeEngineSmokeTest` to prove that
Llamatik's desktop native library loads and generates on Linux x86-64, Windows
x86-64 and macOS arm64. It is **test-only**: it never enters `jvmMain` or an
installer. It is not the translation model and cannot translate anything.

| Item | Value |
| ---- | ----- |
| File | `stories260K.gguf` |
| Size | 1,185,376 bytes (1.13 MiB) |
| SHA-256 | `270cba1bd5109f42d03350f60406024560464db173c0e387d91f0426d3bd256d` |
| Pinned URL | <https://huggingface.co/ggml-org-dev/stories260K/resolve/4fb9893521c60d5a5aea336c7d60e1c09dd39d4c/stories260K.gguf> |
| Mirror, same bytes | <https://huggingface.co/ggml-org/models/resolve/499bc8821c6b12b4e53c5bffcb21ec206f212d81/tinyllamas/stories260K.gguf> |
| Upstream model | <https://huggingface.co/karpathy/tinyllamas> (`stories260K`) |
| Licence | MIT (see below) |
| Format | GGUF v3, architecture `llama`, 48 F32 tensors, 292.80 K parameters, 5 layers, 8 heads / 4 KV heads, 512-token SPM vocabulary, 2048-token context |

## Where it comes from

It is the F32 GGUF conversion of `karpathy/tinyllamas/stories260K`, a 260 K
parameter Llama 2 model trained on TinyStories. llama.cpp's own CPU, RISC-V and
IBM CI lanes use the same model (converted from the original `.bin`, or fetched
as this GGUF), and the pinned file above is the prebuilt conversion. Its output
is nonsense — 260 K parameters cannot write a story — which is why the test
asserts non-empty generation rather than a golden.

The file was downloaded from the pinned URL on 2026-12-12 and its SHA-256
verified. To re-fetch it:

```sh
curl -fL --retry 3 -o stories260K.gguf \
  https://huggingface.co/ggml-org-dev/stories260K/resolve/4fb9893521c60d5a5aea336c7d60e1c09dd39d4c/stories260K.gguf
shasum -a 256 stories260K.gguf   # must print 270cba1b…
```

Do not replace it with a larger model: the repository's fixture budget is
50 MiB, and a bigger one adds no proof that the native loads and emits tokens.

## Licence

The upstream `karpathy/tinyllamas` model card declares `license: mit`. The
`ggml-org-dev/stories260K` mirror carries no licence field and describes itself
as a test model "not meant for real-world use"; it is a conversion of the same
weights. The upstream `llama2.c` project, which trained and published these
weights, is MIT-licensed. The MIT text below is reproduced from that project,
because the model card carries no copyright line of its own.

This file is committed for the test suite and is not conveyed in any installer.
It sits outside the Gradle licence gate, which reads dependencies rather than
files, but its MIT notice and provenance are recorded in
`THIRD-PARTY-NOTICES.md` alongside the other third-party work.

```
MIT License

Copyright (c) 2023 Andrej

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```
