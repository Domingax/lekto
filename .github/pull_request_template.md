<!--
Keep the change small and single-purpose. Use the vocabulary in CONTEXT.md and
link the issue this closes. `./gradlew check` must be green. See
docs/contributing.md.
-->

## Summary

<!--
The smallest view that makes the change clear: a diff sketch, a call tree, or a
decision list.
-->

## Evidence

<!-- The red → green: the failing test or output before, the passing one after. -->

- **Before:**
- **After:**

## Feel and motion

<!--
Only for a change to an interactive surface or a transition. The goldens pin the
frames (`pressable-frame-*`); this list pins the sequence, by hand. Delete the
section when it does not apply.
-->

- [ ] A short tap answers visibly and stops painting once the screen loads
- [ ] Press and hold keeps the surface pressed, then releases cleanly
- [ ] Card hover follows the card's own shape; line hover stays inside its row
- [ ] A section change crossfades in both directions
- [ ] A sheet opens in front of the navigation bar and closes without a flash
- [ ] Reduced motion keeps the answer and drops the travel

## Merge Danger

**Door:** <!-- one-way or two-way -->

**Blast radius:** <!-- one word -->

Closes #
