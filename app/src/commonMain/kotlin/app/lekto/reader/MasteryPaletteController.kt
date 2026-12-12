package app.lekto.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.lekto.core.MasteryLevel
import app.lekto.core.theme.AppTheme
import app.lekto.core.theme.MasteryPaletteChoices
import app.lekto.core.theme.MasteryPaletteStore

/**
 * The device's live **Mastery palette** (CONTEXT.md; ADR-0068): the reader's own
 * colours as Compose state, read and written through the app-private
 * [MasteryPaletteStore], so a change repaints every surface that shows a level
 * at once with no relaunch and no confirmation — reset is the undo.
 *
 * The store is the truth; this holder only keeps the choices observable and
 * writes each one back. The palette is device-local configuration, so it is
 * never synced and never reaches the **Vault**.
 */
class MasteryPaletteController(private val store: MasteryPaletteStore) {

    /** The choices in effect; [MasteryPaletteChoices.None] on a fresh install. */
    var choices by mutableStateOf(store.load())
        private set

    /**
     * Replaces [level]'s colour on [paper] with [colour] and stores it. The
     * screen only ever names a highlighted level; **Known** stays colourless.
     */
    fun choose(paper: AppTheme, level: MasteryLevel, colour: String) {
        write(choices.choosing(paper, level, colour))
    }

    /** Puts [level] on [paper] back on its **Default ramp** and stores the change. */
    fun reset(paper: AppTheme, level: MasteryLevel) {
        write(choices.resetting(paper, level))
    }

    /** Puts every choice on [paper] back on its **Default ramp** and stores the change. */
    fun reset(paper: AppTheme) {
        write(choices.resetting(paper))
    }

    /** Writes [paper]'s choices onto the other papers, replacing theirs, and stores the change. */
    fun copyToOtherPapers(paper: AppTheme) {
        write(choices.copyToOtherPapers(paper))
    }

    private fun write(next: MasteryPaletteChoices) {
        choices = next
        store.save(next)
    }
}
