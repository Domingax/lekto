package app.lekto.navigation

/**
 * The app's back stack: where it is now, at the end, and the way back before it
 * (issue #185; docs/design.md §6).
 *
 * It is a value, not a holder, so every move is a pure function a test can drive
 * without a composition: [push] opens a place, [select] taps a bar item, [back]
 * walks one step home. The composition keeps the current value in state and
 * replaces it, which is what makes Android's back button a walk rather than the
 * app leaving from wherever it stands.
 *
 * [select] unwinds instead of pushing when the section is already behind the
 * current place: the bar cannot build a loop, so Back always retraces a route the
 * reader has seen, and the Library — the root — always exits the app.
 */
@ConsistentCopyVisibility
data class BackStack private constructor(private val entries: List<Destination>) {

    init {
        require(entries.isNotEmpty()) { "the back stack always holds the place the app is in" }
    }

    /** Where the app is now. */
    val current: Destination get() = entries.last()

    /** Whether there is anywhere to go back to. At the root, Back is the platform's (it exits). */
    val canGoBack: Boolean get() = entries.size > 1

    /** How far down the stack the app is: the root is `0`, and each open screen adds `1`. */
    val depth: Int get() = entries.lastIndex

    /**
     * The stack the shell shows: the same stack with a reader, which covers the
     * shell, taken off the top (docs/design.md §6).
     *
     * The reader is pushed onto the shell's stack, but it is not a shell place:
     * the bar marks the section the reader left, and a pop from the reader lands
     * on the screen that opened it.
     */
    val shell: BackStack
        get() {
            val places = entries.dropLastWhile { entry -> entry.section == null }
            return if (places.isEmpty()) Root else BackStack(places)
        }

    /**
     * How the app moved from [previous] to this stack, as the screen host animates
     * it (issue #336): a push slides in from the trailing edge, a pop reverses it,
     * a section switch and a replace cross over.
     *
     * The kind is read from the two stacks — their depth and the place each is in —
     * rather than from the move that produced them, because the bar's [select] both
     * unwinds (a pop) and opens a new section (a switch), and an unwind can itself
     * be a switch: a bar tap from Settings back to the Library crosses over, it
     * does not pop like leaving a sub-screen. A [push] that changes the shell's
     * section is a section switch too; the reader, which has no section, stays a
     * push because it covers the shell instead.
     *
     * `null` [previous] is the first composition, and a stack that came back to the
     * same place did not move: both are [ScreenMove.Root], which animates nothing.
     */
    fun movementFrom(previous: BackStack?): ScreenMove = when {
        previous == null || previous == this -> ScreenMove.Root

        depth > previous.depth -> {
            val section = current.section
            // A screen with no section — the reader — covers the shell rather than
            // switching it, so it enters like any other pushed screen.
            if (section != null && section != previous.current.section) {
                ScreenMove.Select
            } else {
                ScreenMove.Push
            }
        }

        depth < previous.depth -> if (crossesSections(previous)) ScreenMove.Select else ScreenMove.Pop

        else -> ScreenMove.Replace
    }

    /**
     * Whether a shrinking stack is a switch between two shell sections rather than a
     * walk back through one: both the place left and the place arrived at must
     * belong to a section, and the sections must differ. The reader has none, so
     * closing it always pops; Settings' own sub-screens belong to Settings, so
     * closing one of those pops too.
     */
    private fun crossesSections(previous: BackStack): Boolean {
        val before = previous.current.section
        val after = current.section
        return before != null && after != null && before != after
    }

    /**
     * Opens [destination] above the current place. The reader is pushed, so Back
     * returns to the shelf it was opened from.
     *
     * Pushing the place already shown is a no-op, so a repeated tap cannot stack
     * the same screen twice.
     */
    fun push(destination: Destination): BackStack =
        if (destination == current) this else BackStack(entries + destination)

    /**
     * Taps [section] in the bar.
     *
     * A section already behind the current place unwinds to the copy the reader
     * has been to rather than stacking a second one. The section the reader is in
     * — selected in the bar while one of its own screens is open — unwinds to its
     * root, so a second tap on the current section closes the screen over it and
     * returns to the section's first screen, the way a tab bar does.
     */
    fun select(section: ShellSection): BackStack {
        val known = entries.indexOfFirst { destination -> destination.section == section }
        return when {
            known >= 0 -> BackStack(entries.take(known + 1))
            else -> push(section.root)
        }
    }

    /**
     * Walks one step home, dropping the current place. At the root there is
     * nothing to drop, so the stack is unchanged and the caller lets the platform
     * leave the app.
     */
    fun back(): BackStack = if (canGoBack) BackStack(entries.dropLast(1)) else this

    /**
     * Leaves the current place for [destination].
     *
     * Only the reader's settings link uses it: the link takes the reader out of
     * the book, so the book is not kept behind it. Returning to it would reopen the
     * session captured when the book was opened, before the reader turned a page,
     * and move them. At the root — nothing behind — this is a [push].
     */
    fun replace(destination: Destination): BackStack =
        if (canGoBack) BackStack(entries.dropLast(1) + destination) else push(destination)

    companion object {
        /** The stack the app opens on: the Library, with nothing behind it. */
        val Root: BackStack = BackStack(listOf(Destination.Library))
    }
}

/**
 * One move between two [BackStack]s, named by the motion the reader sees (issue
 * #336; docs/design.md §8): a [Push] enters from the trailing edge over a base
 * that travels a little, a [Pop] reverses it, a [Select] switches sections and a
 * [Replace] swaps one place for another, both crossing over. [Root] is the first
 * composition or a move that changed nothing, and animates nothing.
 */
enum class ScreenMove { Root, Push, Pop, Select, Replace }
