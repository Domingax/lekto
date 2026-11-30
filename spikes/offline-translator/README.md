# Spike · offline translator (issue #368)

**Throwaway.** This module answers one question: is an on-device translation model
usable on a 6 GB Android phone, and which prompt shape translates best?

It is not product code. It has no tests, no persistence and no polish, and it is
excluded from the build unless asked for.

## Build and install

```sh
./gradlew -Plekto.spike=true -Plekto.android=true :spikes:offline-translator:installDebug
```

Or build the APK and copy it to the phone:

```sh
./gradlew -Plekto.spike=true -Plekto.android=true :spikes:offline-translator:assembleDebug
adb install -r spikes/offline-translator/build/outputs/apk/debug/offline-translator-debug.apk
```

## Use

1. Pick a model: **Hy-MT3-1.8B** (1.26 GB, 102 languages) or **EuroLLM-1.7B**
   (1.00 GB, 35 languages).
2. **Télécharger** — resumable, and the log prints the SHA-256 of the file.
3. **Charger** — takes the load time the log reports.
4. Edit the ten selections: one per line, `phrase || the sentence containing it`.
5. **Lancer les tests** — runs each selection through four prompt shapes:
   - `c` — the current Lekto text: `Selected phrase: … / Containing sentence: …`
   - `a` — the phrase alone
   - `b` — the whole sentence
   - `d` — the sentence plus a meta-instruction to translate only the phrase
6. **Partager** sends the log out (to a note, a chat, or yourself).

Per run the log records: first-token time, total time, delta count and rate,
and the process PSS in MiB. The closing summary gives the first TTFT, the mean
TTFT, the mean rate, the peak PSS and how many outputs reached three deltas
without error — a proxy for "it produced something", not a quality judgement.
Quality is judged by the reader.

## What the question is

The thresholds live in issue #367. If Hy-MT3 misses them, load EuroLLM from the
same screen — no rebuild — and measure that instead.
