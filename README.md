<h1 align="center">
  <img src="docs/assets/readme/app-mark.png" alt="" width="72" /><br />
  Lekto
</h1>

<p align="center">
  Read your own books. Learn the words.<br />
  An open-source, local-first immersive reader for language learners.
</p>

<p align="center">
  <a href="LICENSE"><img alt="Licence: AGPL-3.0" src="https://img.shields.io/badge/licence-AGPL--3.0-1C1A17?labelColor=FAF7F2" /></a>
  <img alt="Platforms: Android, macOS, Windows, Linux" src="https://img.shields.io/badge/Android%20%C2%B7%20macOS%20%C2%B7%20Windows%20%C2%B7%20Linux-1C1A17?labelColor=FAF7F2" />
</p>

<p align="center">
  <a href="https://github.com/Domingax/lekto/actions/workflows/ci.yml"><img alt="CI: passing" src="https://github.com/Domingax/lekto/actions/workflows/ci.yml/badge.svg?branch=main" /></a>
  <a href="https://sonarcloud.io/project/overview?id=Domingax_lekto"><img alt="Quality gate: passed" src="https://sonarcloud.io/api/project_badges/measure?project=Domingax_lekto&amp;metric=alert_status" /></a>
  <a href="https://sonarcloud.io/project/overview?id=Domingax_lekto"><img alt="Coverage: 87.9%" src="https://sonarcloud.io/api/project_badges/measure?project=Domingax_lekto&amp;metric=coverage" /></a>
  <a href="https://sonarcloud.io/project/overview?id=Domingax_lekto"><img alt="Maintainability: A" src="https://sonarcloud.io/api/project_badges/measure?project=Domingax_lekto&amp;metric=sqale_rating" /></a>
</p>

<p align="center">
  <img src="docs/assets/readme/journey.gif" alt="Reading Le Tour du monde en quatre-vingts jours in Lekto: a word is tapped, its lookup panel opens, and the word is saved at a mastery level" width="420" />
</p>

## Why Lekto?

Three decisions shape the app.

**The Vault is the only store.** Your books, your reading positions and your
vocabulary sit in one folder on your device. There is no account to create, no
Lekto server to reach, and a backup is a copy of that folder.

**Colour carries your progress.** Every word is drawn at your **Mastery level**,
so the page shows what you know: unfamiliar words are blue, and the ones you save
return to ordinary text.

**The reference material is downloaded once.** A dictionary pack, a difficulty
table and the **Offline translator** arrive on first use and answer offline. A
tunnel changes nothing about a lookup.

## Getting started

Lekto runs on Android and on the desktop. The first launch creates your Vault,
asks which language you want to read, and colours a short Sample of it, so you
can see a page before you import anything.

**Android** — download [the latest APK](https://github.com/Domingax/lekto/releases/latest)
and open it. Android asks you to allow installs from your browser the first time.

**Desktop** — [the latest release](https://github.com/Domingax/lekto/releases/latest)
carries an `.msi` and an `.exe` for Windows, a `.dmg` for Apple Silicon and Intel
Macs, and a portable `.AppImage` for Linux.

The [user guide](https://domingax.github.io/lekto/) walks through the first
launch, importing, reading, lookup and sync, screen by screen.

## Features

<table>
<tr>
<td width="50%" valign="middle">

### Read your own books

Import an EPUB, a TXT or a PDF and read it page by page, in Light, Dark or Sepia.
Headings, chapters and pictures stay where the book put them.

</td>
<td width="50%" align="center">
  <img src="docs/assets/readme/reader.png" alt="A page of Le Tour du monde en quatre-vingts jours set in the sepia theme, its words coloured by mastery level" width="340" />
</td>
</tr>
<tr>
<td width="50%" valign="middle">

### See what you know

Every word is coloured by your Mastery level. Tap one to read its meaning, hear
its pronunciation and save it, and the page follows.

</td>
<td width="50%" align="center">
  <img src="docs/assets/readme/lookup.png" alt="The lookup panel open on a French word, with its meanings, pronunciation button and mastery level chips" width="340" />
</td>
</tr>
<tr>
<td width="50%" valign="middle">

### Find something to read

The Catalogue gathers public-domain books. Download one and it lands in your
Library, ready to read like a book you imported.

</td>
<td width="50%" align="center">
  <img src="docs/assets/readme/catalogue.gif" alt="Browsing the Catalogue, opening a book's page and downloading it into the Library" width="340" />
</td>
</tr>
<tr>
<td width="50%" valign="middle">

### Keep the words

Saved words collect in Vocabulary, where you can search them and filter by level.
Send one to Anki and review it where you already study.

</td>
<td width="50%" align="center">
  <img src="docs/assets/readme/vocabulary.gif" alt="Sending a saved word to AnkiDroid from the Vocabulary list, then seeing the note in Anki" width="340" />
</td>
</tr>
<tr>
<td width="50%" valign="middle">

### Translate a phrase

Read the senses of a word with their translations, from the offline dictionary.
Select a phrase and the **Offline translator**, or a provider of your own, answers
a whole sentence in context.

</td>
<td width="50%" align="center">
  <img src="docs/assets/readme/translation.png" alt="The lookup panel showing a French word's senses with their English translations" width="340" />
</td>
</tr>
<tr>
<td width="50%" valign="middle">

### Read on your computer

The desktop client runs the same reader, library and vocabulary, and reads the
same Vault format. Export on one device and import on the other, or sync through
your own WebDAV server.

</td>
<td width="50%" align="center">
  <img src="docs/assets/readme/desktop.png" alt="Lekto on the desktop, reading a French novel in the sepia theme with the chapter list beside the page" width="100%" />
</td>
</tr>
</table>

**Also in the box:** [WebDAV sync](https://domingax.github.io/lekto/vault-and-sync)
through your own server, the [Vault export and
import](https://domingax.github.io/lekto/vault-and-sync) bundle, [pronunciation](https://domingax.github.io/lekto/pronunciation)
through your device's speech engine, and a screen-reader accessible Android
client.

## Documentation

- [User guide](https://domingax.github.io/lekto/) — the app, screen by screen.
- [ARCHITECTURE.md](ARCHITECTURE.md) — modules and their allowed dependencies.
- [docs/adr/](docs/adr/) — the decisions and what they rejected.
- [CONTEXT.md](CONTEXT.md) — the domain vocabulary.
- [docs/development.md](docs/development.md) — the build, the test harness and the
  quality gates.

## Contributing

Lekto is built in the open and contributions are welcome. Start with
[CONTRIBUTING.md](CONTRIBUTING.md): it covers commits, pull requests, ADRs and
`CONTEXT.md`.

```sh
./gradlew check          # build, JVM suites, ktlint and detekt
./gradlew :app:run       # the desktop client
```

## Licence

Lekto is released under the [AGPL-3.0](LICENSE). The dictionary pack is a
separate CC BY-SA 4.0 artifact and is never committed here (ADR-0011). Accepted
licences and the triage of alerts are in
[docs/dependencies.md](docs/dependencies.md).
