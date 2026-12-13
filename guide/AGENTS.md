# Lekto user guide — agent guide

This directory is the **end-user guide**: a VitePress site published to GitHub
Pages (ADR-0051). It is a **documented surface**, so a change to a user-visible
behaviour updates the page(s) named below in the same pull request, the way
`/sync-docs` reconciles `CONTEXT.md`, the ADRs and the reference docs.

## Rules

- Never author an ADR, a `CONTEXT.md` or a research report here. The internal
  material lives in `docs/` and is never a source of this site.
- Use the terms in `CONTEXT.md` exactly; do not invent synonyms.
- English is the guide's language. The `fr/` tree is reserved for the future
  French translation and holds only a placeholder page.
- `AGENTS.md` and `README.md` are excluded from the build (`srcExclude` in
  `.vitepress/config.mts`), so they are not published.
- Run the site's checks from this directory: `npm test`,
  `npm run check:licences` and `npm run build`. The build fails on a dead
  internal link.

## Pages

| Page | File |
| ---- | ---- |
| Home and download | `index.md` |
| Getting started | `getting-started.md` |
| Lekto on the desktop | `desktop.md` |
| Import | `import.md` |
| Library | `library.md` |
| Catalogue (browsing, downloading, the book's page) | `library.md`, `import.md` |
| Reading | `reading.md` |
| Word lookup | `word-lookup.md` |
| Vocabulary | `vocabulary.md` |
| Pronunciation | `pronunciation.md` |
| LLM provider and privacy | `llm-provider.md` |
| Vault and sync | `vault-and-sync.md` |
| Anki | `anki.md` |
| Settings and FAQ | `settings-and-faq.md` |

## Feature → page map

| A change to… | Updates |
| ------------ | ------- |
| Importing a book, the supported formats or extraction | `import.md` |
| Installing on a computer, the desktop Vault or its accessibility | `desktop.md`, `index.md` |
| The Library list, ordering or opening a book | `library.md` |
| The Catalogue section, browsing or searching it, downloading a book, its book page or its sources and licences | `library.md`, `import.md`, `getting-started.md`, `settings-and-faq.md` |
| The reader, pagination or the Reading position | `reading.md` |
| The Reader level, word difficulty or the difficulty download | `reading.md`, `settings-and-faq.md` |
| The Languages surface and the offered languages | `settings-and-faq.md` |
| The **Mastery palette**, its **Default ramp** or the reader's own colours | `reading.md`, `settings-and-faq.md` |
| The sections, the navigation bar or the way back | `getting-started.md`, `library.md`, `reading.md`, `settings-and-faq.md`, `vocabulary.md` |
| The word lookup panel or Dictionary shortcuts | `word-lookup.md` |
| Sending a saved word to Anki, its selection or its result | `anki.md`, `word-lookup.md`, `vocabulary.md`, `settings-and-faq.md` |
| Saving, searching, filtering or deleting vocabulary | `vocabulary.md` |
| Pronunciation and its unavailable-language message | `pronunciation.md` |
| The LLM provider, API key or Translation shortcut | `llm-provider.md` |
| The **Offline translator**, its model download, engine choice or offline answers | `llm-provider.md`, `word-lookup.md`, `settings-and-faq.md`, `desktop.md` |
| The Vault, export/import or syncing to a WebDAV server | `vault-and-sync.md` |
| Settings, attribution or a common failure | `settings-and-faq.md` |
| Motion, press feedback or reduced motion | `settings-and-faq.md`, `reading.md` |
| The first-launch guide, its five screens, its sample or its `Skip` | `getting-started.md`, `library.md`, `reading.md`, `word-lookup.md` |
| The `Guide` row that replays the first launch | `settings-and-faq.md` |
| First launch or the download links | `getting-started.md`, `index.md`, `desktop.md` |
