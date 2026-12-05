---
status: accepted
---

# The Catalogue is a shell section

`docs/design.md` §6 said "Three sections, and no fourth", and gave its reason:
Import is the Library's action, and "a tab that opens a file picker is not a
place". That reason does not reach the **Catalogue**, which is not Import. It
holds books of its own, it is browsed, searched and filtered, and it keeps view
state — a place by every test the shell applies. Behind a word in the Library
header it would be found by few of the readers it exists for: the reader who has
no book to import and no idea that Lekto offers one.

**Four sections, the catalogue second**: `Library · Catalogue · Vocabulary ·
Settings`. The two surfaces of content sit together, then the tool, then the
configuration.

**The cost is named, not hidden.** An app that offers other people's books reads
as a shop, and this product has spent its identity on not being one — no accent
colour, no brand mark, no shadow at rest, a source's name kept a factual label.
A permanent tab is the strongest signal in the opposite direction. The trade is
made knowingly: discoverability is measurable, "looks like a store" is not, and
the identity resists it everywhere else. This ADR is where the tension lives, so
that a later reader does not have to rediscover it.

Rejected: a word in the Library header (found by few, and the feature exists for
the reader with an empty shelf); a choice behind Import (a menu in front of the
action that stays the most frequent); an entry inside Settings (a place with
content, buried as a preference).

**Consequences**: `ShellSection` gains a fourth value, the phone's pill and the
desktop rail carry four items, and the icon set gains a fifteenth (`book-plus`,
"add a book") through the pinned Lucide tag and `tools/icons/fetch.sh`. The back
stack rule applies unchanged: a section's bar item returns to its first screen,
and tapping the current section does the same. `docs/design.md` §5, §6, §8 and
§7.9 specify the section. The icon (`app/.../ui/icons/BookPlus.kt`), the screens
(`app/.../catalogue/`) and the `tools/catalogue` module are in the tree, and
`LektoArchitecture` declares the module's policy, so the section, its icon and
the pipeline that fills it ship together. Import stays the Library's action: the
Catalogue is a place, a file picker is not.

## Update — ADR-0059

The decision above is untouched; only its affordance moved. Import is now an
outlined button beside the title rather than a word, and a dismissible message is
a snackbar rather than an inline block. ADR-0059 records the action, link and
snackbar vocabulary that made that change.
