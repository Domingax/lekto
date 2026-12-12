# Settings and FAQ

Settings holds the app-wide choices the rest of the guide points at, and this page
answers the common questions. Open it from the fourth section of the bar — the left
column on a desktop.

Settings is an **index**: one row per area, with the area's current value under
its name. The rows are grouped **Reading**, **Data** and **Application**, and each
one opens the screen where the value is changed — nothing is edited on the list
itself.

## Settings

- **Appearance** — how Lekto looks: **System** (follow the device's light or dark
  setting), **Light**, **Dark** or **Sepia**. Each entry is shown on its own paper,
  so you choose by looking. Your choice is kept on this device, recolours the whole
  app at once — never the text of a book, which keeps its own face, size and margins
  — and never travels with your Vault. A dark or sepia choice also colours the window
  behind the app, so it does not flash white while it starts. Below the four entries,
  the **Mastery colours** row opens the palette editor and says whether the paper
  still carries the colours Lekto ships (`Default colours`) or yours (`Your colours`).
- **Mastery colours** — the four colours of the highlighted **Mastery levels**, one
  palette per paper, reached from **Appearance**. The screen names the paper it edits
  and shows a sample sentence painted with all four levels in your **App language**,
  at your text size.
  Each highlighted **Mastery level** — unknown, recognized, familiar and learned —
  gets a row with its name and number, a sample word, its swatch and two ways to
  change the colour: the visual picker, or the `Hex` field. `Hex` takes a value such
  as `#09347C`, with or without the `#` and in either case; a value Lekto cannot read
  saves nothing and leaves the current colour. A level you have not changed says
  `Default` and keeps the paper's **Default ramp**; a level you changed offers
  `Reset this level`, and `Reset all` clears every choice on this paper.
  `Same colours on the other papers` carries your choices — only your own, never the
  **Default ramp** — to the other two papers, replacing theirs; a paper with no
  choices of its own copies nothing. There is nothing to confirm: a colour applies
  the moment you choose it, and the screen shows no contrast ratio and no warning,
  because the colour is yours. Level 4 stays normal text and cannot be recoloured. Your choices are kept on this device like your **App theme**, so
  they never enter your **Vault** and do not travel with an export or a sync; a
  second device starts from its **Default ramp**s. See
  [Reading](/reading#mastery-colouring).
- **App language** — the language you want Lekto's own texts in. Only the languages
  Lekto ships are offered (English and French). Your choice is kept on this device,
  so it does not travel with your Vault between devices, and the whole interface
  follows it at once — no relaunch. The language your translations appear in is a
  separate choice, the **Translation language**.
- **Reading languages** — the languages your books are in, most-read first. The row
  names them; the **Languages** screen is one tap away.
- **Translation** — the one place where you choose and configure how a phrase is
  translated. A segmented control offers the **Offline translator** and **Your
  provider**; each is available once its engine can answer — the offline one when
  its model is installed, your provider when one is configured. Below it, two
  configuration rows open each engine's own screen: **Offline translator** carries
  the model's status and opens the **Offline model** screen, and **Your provider**
  carries the provider's name and model and opens the **LLM provider** screen. Both
  rows stay available so you can set up the engine you are not using yet. The model
  screen shows the model's name, its author, its size and language coverage, and
  its licence before anything is downloaded. The model is a 1.26 GB download that
  reports its progress, keeps a partial download so a dropped connection resumes,
  checks the file before it is used, and can be deleted to reclaim the space. A
  device below the model's memory floor shows the option as **Unavailable on this
  device**. See [LLM provider and privacy](/llm-provider).
- **Languages** — the languages Lekto offers for reading, ordered by the ones you
  have most books in. Choose the **Translation language** you want translations in —
  only the languages Lekto publishes an offline dictionary for are offered, and your
  choice is kept on this device. A section under it, **By language**, explains what
  the two downloads do: word difficulty colours each word by how hard it is for your
  level, and the offline dictionary looks words up with no network. Each reading
  language is then a row: its name and the CEFR level you read at (tap the level to
  change it, or choose **Not set** to clear it), then the state of its
  word-difficulty data and of each offline dictionary it offers, labelled by the pair
  it translates into ("English → French"), with a **Download** action beside whichever
  is missing. The action names the download's size when Lekto knows it
  ("Download 12 MB"). An artefact Lekto does not publish says so and offers no
  download, and a damaged or incompatible one says so and offers **Download again**.
  **Reload list** sits at the top and refetches the list at any time; **Attribution**
  at the foot opens the licences and sources of the data you download, and of the
  icons the app draws. See [Reading](/reading) and [Word lookup](/word-lookup).
- **Vault and sync** — a screen of its own, reached from Settings. It writes your
  whole Vault to a bundle or restores one, then connects your own WebDAV server,
  tests it, turns sync on and shows its status and last result. See
  [Vault and sync](/vault-and-sync).
- **Anki** — the cards a new send creates (**Both**, **Recognition** or
  **Context**), and the read-only target deck per reading language and `Lekto`
  note type. It is visible on every device. On Android it is inert when AnkiDroid
  is absent or its API is off; on the desktop it opens even before Anki answers,
  with a box that explains what to install. See [Anki](/anki).
- **LLM provider** — a screen of its own, reached from **Translation** by the
  **Your provider** row. Choose a provider, enter an API key, load and pick a
  model, and test the connection. See
  [LLM provider and privacy](/llm-provider).
- **Guide** — replays the first-launch guide from its first screen, including the
  language question; the answer replaces the sample your device holds, so the
  shelf follows the demonstration. The guide itself opens only once, on a device
  that has no books; this row is the way back to it afterwards.
- **Attribution** — the licences and sources of the data you download, of the
  **Offline translator**'s model, of the public-domain books the **Catalogue**
  offers — each licence linked to its own terms — and of the icons the app draws.
  The model's author, licence and source are named even when the model is not
  installed.
- **About** — the version of Lekto you are running, the licence it is released
  under, and a link to its source code.

## Frequently asked questions

### My import failed, or the text looks wrong

Import reports a failure rather than blocking. Check the format: EPUB and TXT are
first-class, while PDF is best-effort and a scanned PDF may not extract. See
[Import](/import).

### I hear nothing when I tap the speaker icon

The language may have no voice installed on your device. Lekto says so instead of
failing. Install a voice for that language in your system settings and try again.
See [Pronunciation](/pronunciation).

### My provider rejects the key

Press **Connection** on the **LLM provider** screen (Settings → Translation →
Your provider) to see the failure. Check that the key is correct, that the provider is the one the
key belongs to, and that the model is available to it — **Load models** lists what
the provider offers, so you can pick a valid one. See
[LLM provider and privacy](/llm-provider).

### The offline translator download failed

A failed model download says it was interrupted or damaged, and **Try again**
resumes from the bytes already on your device. Check that you are online and that
the device has room for the rest of the file: the model screen says how much space
the model needs and how much is free, and it stops before starting a download that
cannot fit. If it reports **Not enough space.**, free some room and try again. See
[LLM provider and privacy](/llm-provider).

### The offline translator won't start or ran out of memory

A phrase answered by the **Offline translator** never traps you: the panel states
what happened and offers the next step. `The model file is damaged.` means the
installed file cannot be used — choose `Download again`, which replaces it and
translates the phrase once the new copy is installed. `The offline translator
didn't start.` and `The offline translator ran out of memory.` offer `Try again`,
and every one of these failures offers `Use your provider` when you have one
configured. If the system ended the model under memory pressure, the next time you
open a book the panel reports that it ran out of memory, so the app does not keep
reloading it blindly. Choosing `Cancel` while an answer streams leaves the panel
at `Translation stopped.`; your page does not move. See
[Word lookup](/word-lookup).

### Why can't I choose the offline translator?

Check **Settings → Translation**. On a desktop, whether the offline translator is
offered depends on the engine the build ships; [Lekto on the desktop](/desktop#the-offline-translator-runs-on-three-desktop-systems)
names the systems it covers and what an unsupported one shows, where nothing is
offered to download. A device below the model's **Memory floor** shows
the option as **Unavailable on this device** and names the 5 GB of memory the feature
needs; nothing is downloaded on a device that could not run it. On a device that
meets the floor, the **Offline translator** segment becomes available only after
its model is installed — until then, the **Offline translator** row says
**Not downloaded**, the model screen offers **Download 1.26 GB**, and the segment
waits for it.

### Every word is still highlighted

Lekto colours a word as known only when it can compare the word's difficulty with
your reader level, so both are needed: set your level for the language you are
reading in on the **Languages** surface, and download that language's
word-difficulty data there too. A language with no level set, or a word the
difficulty data does not cover, stays highlighted. See [Reading](/reading).

### The Languages list is empty

Lekto fetches the list of languages it offers once and keeps a copy on your
device, so it loads without a network next time. If nothing is stored yet and the
fetch cannot reach the server — offline, say — **Settings → Languages** says so;
the **Reload list** action at the top refetches it once you are back online.

### The second device does not see my data

Check **Settings → Vault and sync** on both devices: each needs the same WebDAV
server address and a username and application password that reach it, and sync
must be on. Press **Connection** to spot a wrong address or password — it tests
first, then stores the password and turns sync on — then **Sync now**. A failed
run says why and changes nothing locally. See
[Vault and sync](/vault-and-sync).

### Where do I get Lekto for my computer?

The [home page](/#download) links the latest Android and desktop releases. The
desktop installers, the way to move a Vault between Android and a computer, and the
desktop's accessibility limitation are all on [Lekto on the desktop](/desktop).

### Does Lekto work with a screen reader?

On Android, yes. On the desktop, only on macOS, and on Windows once the Java Access
Bridge is enabled; it does not work on Linux. See
[Lekto on the desktop](/desktop#accessibility-on-the-desktop).

### Does Lekto respect reduced motion?

On Android, yes: when you turn on the system's reduce-motion setting, Lekto drops
the travel, the scale and the shadow, but a pressed control still shows the ink
wash as a still tint, so every action keeps its answer. The desktop has no
standard reduced-motion setting, so it always plays the full motion. See
[Reading](/reading).

## Screenshots

### Desktop

![Settings on desktop](/images/settings-desktop.png)

### Android

![Settings on Android](/images/settings-android.png)
