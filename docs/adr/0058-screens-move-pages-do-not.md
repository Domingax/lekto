---
status: accepted
---

# Screens move; pages do not

[ADR-0053](0053-touch-answers-a-finger.md) gave the app one motion vocabulary and
counted the page turn in it: the entering page slid 22 px from the direction of
travel and faded in over 300 ms. It also counted the pushed screens, but the
first-launch guide — written before that layer — kept swapping its steps in one
frame. Seen in the product, the two answers are not the same quality: a reader who
turns a page is looking at the text, so a slide competes with the thing they are
reading; a reader walking the guide is learning the app, so a step that jumps in
one frame reads as a glitch in the first minute.

**The guide walks like any pushed screen.** The language question, the page's two
beats, the tap and the bands are five **Guide steps** in walking order; a step
forward enters from the trailing edge over the push's 300 ms with the step it
leaves at the 8 % parallax, and Back reverses it. The guide's bar and its five
marks stay outside the move, as the shell's bar does, so the progress is always
readable while the body travels. The step that leaves is inert and the arriving
title is announced once, as a pushed screen's is. Reduced motion changes the step
without travel, and the first frame is already at rest. The transforms are the shell's own
([`ui/ScreenMotion.kt`](../../app/src/commonMain/kotlin/app/lekto/ui/ScreenMotion.kt)),
not a second copy with a guide-specific curve.

**A page is a still sheet.** A page turn draws the next page in its final frame,
with no slide and no fade. The turn is still an event — the **Reading progress**
line and the one live region announce where the reader is — but it carries no
geometry and no interval. `PageTurn` keeps only its sequence, and the geometry
(`PageTurnFrame`, `pageTurnFrame`, `rememberPageTurn`), the `Page` and `PageSlide`
tokens, and their test are removed rather than left as a no-op.

Rejected: a guide crossfade, because a first session that fades where every other
screen pushes would teach the wrong motion; a separate guide motion, because two
curves are two products; keeping the page slide under reduced-motion parity,
because reduced motion would then still show the effect the owner rejected; a
page-turn crossfade, because fading prose is no calmer than sliding it; and an
extra page-turn indicator, because the position line already states the fact.

**Consequences**: one shared push/pop/cross-over seam serves the shell and the
guide; `PageTurn` becomes an announcement event; `PageTurnTest` and the page-turn
tokens go; `docs/design.md` §7.8, §8 and §9 record the rule. ADR-0053's page-turn
sentence is superseded here, and the rest of it — the press, the sheets, the
pushed screens, the focus contract — stands.

The change is **UI only and reversible**: no vault record, sync contract,
pagination or dictionary data moves. A future decision to bring page motion back
would add a geometry seam beside `PageTurn` again; nothing about the data model
would have to change.
