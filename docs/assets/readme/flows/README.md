# README assets — how they are made

The images and GIFs in this directory are captures of the running app, not
mockups. This folder keeps the Maestro flows and the recording helper that
produced them, so a change to the reader or the shell can be re-shot the same way.

These flows are **not tests** and never run in CI. The E2E lane lives in `e2e/`
and is documented in `docs/development.md`; nothing here replaces it.

## Prerequisites

- An Android emulator or device with the debug build installed (`app.lekto`).
- The app in **English**, on the **Sepia** theme, with a French **reading
  language** and the French difficulty table installed.
- For `journey.yaml`: the French Sample on the shelf (`library-row-sample:fr`).
  It is materialised by the first-launch Guide, or by replaying it from
  **Settings → Guide**.
- For `vocabulary-anki.yaml`: saved words, plus AnkiDroid installed with its
  local API enabled. The `vocabulary-row-fr-*` ids follow the saved words, so a
  fresh vault needs its own word.
- For `catalogue.yaml`: a network connection, and a book that is not already
  in the Library.

## Flows

| Flow | What it drives |
| ---- | -------------- |
| `journey.yaml` | The hero: open the French Sample, tap a word, open its panel, save it at Learned. |
| `catalogue.yaml` | Browse the Catalogue, open a book page, download it, return to the Library. |
| `vocabulary-anki.yaml` | Open a saved word's sheet and send it to Anki. |
| `anki-card.yaml` | The AnkiDroid side: open the Lekto deck and reveal the card's answer. |

Run one with the pinned CLI:

```sh
scripts/maestro-install          # prints the bin directory
maestro --device emulator-5554 test docs/assets/readme/flows/journey.yaml
```

## Recording

`record.sh` starts `screenrecord`, runs a flow, pulls the video and converts it
to a palette GIF:

```sh
DEVICE=emulator-5554 docs/assets/readme/flows/record.sh \
  docs/assets/readme/flows/journey.yaml /tmp/journey.gif 2.5 17 1.4
```

The last three arguments are the trim start (seconds), the length to keep, and a
playback speed factor. Both are worth tuning per capture: Maestro spends a few
seconds starting its driver before the first tap, and the tail is usually still.

The mastery chip sits at the bottom of the lookup panel and moves with the
panel's height, so a fixed coordinate ages badly. The flows tap it by id and wait
for the panel to settle; if a capture comes out with the wrong chip, give the
panel a longer pause rather than hard-coding a point.

## Stills

The still images (`reader.png`, `lookup.png`, `translation.png`) are plain screen
captures with the status bar and the gesture bar cropped off:

```sh
adb -s emulator-5554 exec-out screencap -p > /tmp/shot.png
magick /tmp/shot.png -crop 1080x2205+0+132 +repage docs/assets/readme/reader.png
```

`desktop.png` comes from the desktop client: run it on a virtual display, then
capture the window. The shipped shot was taken at 1200×820 with the Sepia theme
and an English UI.
