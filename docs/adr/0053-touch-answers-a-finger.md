# Touch answers a finger: motion, transient depth, and a card shelf

> **Superseded in part by [ADR-0058](0058-screens-move-pages-do-not.md):** a page
> turn is a still cut, not a 22 px slide. The rest of this decision stands.

Lekto's design language was written for a still surface. `docs/design.md` §4 says **no shadows**
and §8 says **nothing moves**; `ui/PlainClickable.kt` exists so that a whole row does not blink
when it is tapped, and the app has no explicit animation at all. The identity that rule protects
is real: ink on paper, no accent, no Material elevation, no ambient motion in a reading app.

It is also a rule written before the app had a touch surface worth the name. A press that gives
nothing back reads as a dead control, a sheet that disappears in one frame reads as a glitch, and
a reader who taps a word has no way to see which word the tap landed on. The OpenDesign prototype
on `prototype/interaction-layer` demonstrated the opposite of what the rule feared: motion
confined to the answer of an action does not make the app feel like a template; it makes the paper
feel responsive. The user asked for that life on Android and explicitly allowed departing from
`docs/design.md` where it is right to do so.

**The app now has an interaction layer.** It is one vocabulary, shared by every surface:

1. **A press answers with ink.** A wash of the theme's own ink starts where the finger landed and
   opens to the far corner over 460 ms: **10 % on Light, 12 % on Sepia, 14 % on Dark**. The surface
   presses in to `scale(0.972)` over 90 ms and releases over 260 ms with a slight overshoot. A
   card or a filled control also carries a **transient** shadow — `0 6dp 16dp` at 10 % ink — while
   the finger is down. Nothing keeps a shadow once the touch ends.
2. **Motion only answers an action.** There is no ambient animation, no entrance on a screen that
   was already there, no motion at rest. The rules don't change: they now say what happens *while*
   something is touched rather than forbidding the answer.
3. **The input chooses the idiom.** A thumb gets the wash, the press-in and a native haptic tick;
   a pointer gets the hand, a 5.5 / 6 / 7 % hover wash and the same press. The shell, the sheets,
   the pushed screens and the page turns are common to both clients, so Android and desktop do not
   become two products.
4. **A panel rises and leaves on one timer.** Sheets enter over 380 ms and leave over 240 ms, and
   the 240 ms is the unmount timer, so a panel is never disposed mid-flight. A sheet takes a scrim
   of the ink at 28 %, drags down to dismiss, closes on a tap outside, `Escape` and Back, takes
   focus in and hands it back. The page lifts by just enough to clear the touched word and is not
   repaginated.
5. **A pushed screen carries the focus.** It enters over 300 ms from the trailing edge with 8 %
   parallax on the base; a pop reverses it, and a section switch or a `replace` crosses over. The
   base layer is inert while it is pushed. Focus moves to the back control and returns to the row
   or card that opened the screen; when that origin is gone — marking a book finished removes its
   card — the section title takes it.
6. **The word is the one exception.** A ripple inside a line of prose reads as a defect, so the
   word takes a Material-style state layer instead: a 140 ms wash plus a 2 dp ring under the
   finger, then the selected wash at 14 / 15 / 18 % once the lookup is up. The ring is what says
   the target is the word, not the line.
7. **The shelf is cards.** The Library's rows become a single column of cards on a phone and an
   adaptive grid — at least 300 dp per card — on a wide window. The card is the surface tone at
   12 dp with a 56 × 76 plate, a hairline, `Author · 28 %` and a 3 dp rule; the Resume block is
   the only filled control on the shelf, and its snippet is set in the reading serif. Delete stays
   a swipe on touch and a hover trash with a pointer: a gesture is not a motion, and nothing about
   this decision moves it onto a red word.
8. **Three behaviours belong to the system.** One polite live region announces a screen change, a
   level write, a theme change, a page turn and a finished book, with a counter so identical words
   re-announce. A 1 px scroll edge fades in after 2 px of scroll and out at the top, re-read on
   every navigation; the reader is paginated, so it has none. And the platform's reduced-motion
   setting drops travel, scale and shadow while keeping the wash as a **still** tint, because the
   ink is feedback rather than movement.

**Rejected: keep the still surface.** It is the rule this ADR supersedes. The prototype showed
that the identity survives the layer; the cost is a real contract and real tests, not a change of
look. **Rejected: Material's default ripple and elevation.** A ripple starts at the centre, not
at the finger; the tonal elevation is exactly the template look §4 was written against; and two
visual languages would coexist on the same screen. **Rejected: animation at rest**, because a
reading app is a page, not a feed. **Rejected: Android only**, because the shell, the sheets and
the pushed screens are shared Compose code and a desktop that stays still would be a second
product to maintain. **Rejected: porting `App.jsx` as a web client.** The product is Compose
Multiplatform; the prototype is a primary source on its own branch, read for values and edge
cases, never shipped and never translated line by line.

**Consequences**: `theme/LektoMotion.kt` and `theme/FeedbackInk.kt` become the token seam;
`ui/Pressable.kt`, `ui/FilledAction.kt`, `ui/Haptics.kt`, `ui/Sheet.kt`, `ui/ScreenHost.kt`,
`ui/FocusReturn.kt`, `ui/Announcements.kt` and `ui/ScrollEdge.kt` join the UI layer, and
`library/BookCard.kt` replaces the Library's row. `ui/PlainClickable.kt` is retired. Every screen
is touched, so every screen gets a semantics test and, where the look moves, a golden; the
architecture rule that a clickable carries the hand cursor stays. `docs/design.md` §2.3, §4, §6,
§7.1, §8, §9 and §10 change in the same commit, and the prototype's durable content moves there
from `DESIGN.md`. The tokens are measured, not guessed: the wash contrast is a test, and the
selected word stays under the 24 % ceiling §2.3 already set.

The change is **UI only and reversible**: no vault record, no sync contract, no reader
pagination, no dictionary data. Its blast radius is every screen's feel and every golden, which is
why it lands as a chain of tickets rather than one diff. A future decision to go still again would
delete the layer and restore the old paragraphs; nothing about the data model would have to move.

**Not decided here**: the identity itself — the palette, the type scale, the radii, the icon set —
and the exact anatomy of a card beyond the plate, the meta line and the rule. Those are reversible
choices about how the app looks, so they live in `docs/design.md` and in `app/.../theme/`, not in
an ADR. The one thing this ADR fixes is that feedback answers an action, that the ink is the
feedback, and that nothing moves at rest.
