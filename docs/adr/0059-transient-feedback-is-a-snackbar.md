---
status: accepted
---

# Transient feedback is a snackbar

A bare word is not a button. The Library's **Import** sat beside the title as
plain text, and a reader had to know the app before guessing that it acted. The
same problem reached every dismissible message: a `Fermer` word under a failure
was the only way out, and on a phone it looked like a sentence rather than a
control. The design's own answer — "a block where the action was" — kept the
failure in place but still dressed its dismissal as a word.

**Actions, links and snackbars are the three answers.** A standalone action is an
**outlined button** (`OutlinedAction`), never a bare word: Import, the no-result
`Clear search` / `Show all books`, the **Languages** screen's **Reload list**, and
the recovery action on a failure. A **link** is a `TextAction` with its underline:
a source page, an attribution, a disclosure. A **dismissible message** is a
**snackbar** at the foot of the screen, and its dismissal is never a text action.

**The snackbar follows Material's constraints, not its component.** It is low
priority and minimally interruptive: one at a time, two lines at most, the
inverse surface, the app's own press primitive for its action and close. A
success auto-dismisses after four seconds because there is nothing to act on. A
failure, and any snackbar with an action, stays until the reader acts or
dismisses it — a failure must not vanish before it is read. On touch the
dismissal is the swipe, with the same action exposed to a screen reader; a
pointer gets a visible close because a mouse cannot swipe. There is no
`Fermer` action inside a snackbar.

**What stays inline.** A failure whose way out is elsewhere — the **Languages**
surface's failed fetch, recovered by **Reload list** — stays a sentence in the
page rather than becoming a snackbar. Progress stays inline too: an import's bar
belongs where the import was started. A snackbar is for a result the screen has no
persistent line of its own for.

**Consequences.** `docs/design.md` §6, §7.1, §7.6, §7.9 and §8 now specify the
new shapes. The Library's header Import becomes an outlined button with the
`import` icon; the no-result actions become outlined buttons; the Catalogue's
failed download moves its `Retry` into the action bar's snackbar; the Library,
Vault and Languages dismissals become snackbars; and `ui/Snackbar.kt` joins the
interaction layer with a screenshot golden. The tests gain a snackbar semantics
suite on both clients and a bounds check for the header's **Reload list**. It
supersedes only the Import-affordance sentence at the end of ADR-0057; the rest
of that decision — the Catalogue is a shell section — stands.

**The follow-up swept the rest of the vocabulary.** `Send to Anki` and the
Vocabulary's `Select all` are outlined buttons; the **Aa** panel and the
folder-sync caution dismiss through the shared close icon or an outlined `Close`;
a confirmation draws an outlined `Cancel` beside a filled destructive confirm, the
one place red may fill a control; and the guide's `Skip` is an underlined link
while its download actions are compact outlined buttons. A row-local action that
lives inside its own line — a language download, a menu row — keeps the row's quiet
ink, because it is not a standalone action. The **Languages** surface's attribution
link and its remaining controls stay its own rework. `docs/design.md` §2.4, §7.3,
§7.4, §7.6, §7.8, §8 and §10 record the applied result.

**Rejected.** Keeping the inline block and merely restyling `Fermer` — that keeps
the word-shaped control the issue was about. A Material `Snackbar` — it owns a
centre ripple and an elevation the identity rejects, and the app's own press
primitive is already the seam. A dialog — too heavy for a transient result. A
toast — invisible to the eye and to the app's one polite live region. And an
auto-dismissing error — a failure the reader may not have finished reading is
worse than one extra dismissal.
