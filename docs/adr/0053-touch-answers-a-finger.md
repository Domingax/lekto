# Touch answers a finger: motion, transient depth, and a card shelf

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

## Audit: what the measurements settled (#340)

The prototype left four layout warnings, the fate of the row view and the five-versus-four level
question open. Tickets #337 (cards), #334 (the press primitive) and this audit close them; nothing
below reverses the decision, it records what was measured after it landed.

- **Every target clears 48 × 48 dp.** `ui/TouchTargetSemanticsTest` walks every control in the
  semantics tree, at rest, and runs as a desktop test and as its Robolectric twin. The prototype's
  warnings about the navigation bar and the chips were already answered by `SelectablePressable`
  and `Pressable`'s `defaultMinSize`; the walk found the real survivors: the lookup, phrase,
  chapter and Vocabulary-level sheets' Material `IconButton` was **40 × 40 dp** on a pointer
  platform, and the quiet `TextButton` actions in the lookup, phrase and **Aa** panels were
  **40 dp** high. The close takes `LektoSpacing.TouchTarget` explicitly and the quiet actions are
  `TextAction`, so neither client has a target the other does not.
- **The wash is measurable, not "unmeasurable on a translucent background".** Each wash is
  composited over its paper and measured; the table is in `docs/design.md` §8. Interface ink clears
  4.5:1 on every composite (worst 8.5:1, Sepia's selected 15 %), every mastery hue stays at or above
  3:1 (worst 3.1:1, Dark's `unknown` under the selected 18 %), and no selected share exceeds the
  24 % ceiling. No alpha moved: the numbers justify the values ADR-0053 already chose.
- **The row view is not ported.** The Library is cards only — one column on a phone, an adaptive
  grid of at least 300 dp per card on a wide window — per #337 and `docs/design.md` §7.1. The
  `Shelf: rows` prototype toggle stays on the prototype branch.
- **Five levels, four colours.** `MasteryLevel` keeps five states; `Known` is normal text with no
  hue of its own (`MasteryPaletteContrastTest.knownStaysColourlessOnEveryPaper`). The prototype
  read this as an inconsistency; the ADR's "level 4 carries no colour because known is normal text,
  and the absence is the reward" is the intention, not an omission.
- **The row shelf and the old primitive are gone.** `ui/PlainClickable.kt` has no call site and is
  deleted; `ui/RowHover.kt` survives because the settings rows, the guide, `TextAction` and
  `RowDelete` still use it, and it now takes `FeedbackInk.hover` per paper with the design's 8 dp
  corners and 10 dp overhang. The only `indication = null` left is inside `Pressable`, which draws
  its own ink; each site says so.
- **The goldens were re-recorded deliberately.** The set changed where this epic moved pixels: the
  card shelf and its desktop grid (#337), the sheet host, the reader's word layer, the live region
  and scroll edge (#339), and this audit's 48 dp close buttons and `TextAction` quiet actions. Light,
  Dark, Sepia, phone and the wide grid were all verified after recording.
- **The Android manual pass remains human work.** The host lane proves the semantics tree, the
  composite contrast and the recorded pixels; it cannot press a real finger, hear TalkBack, or close
  a sheet mid-flight on a device. That pass is listed in the ticket's hand-off, not claimed here.
