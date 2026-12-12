package app.lekto.settings

import app.lekto.core.MasteryLevel

/**
 * The actions the **Mastery colours** screen raises (ADR-0068): choose a hex
 * colour for a level, reset one level or the whole paper, carry this paper's
 * choices to the others, or go back to **Appearance**.
 */
data class MasteryColoursActions(
    val onChooseColour: (MasteryLevel, String) -> Unit = { _, _ -> },
    val onResetLevel: (MasteryLevel) -> Unit = {},
    val onResetAll: () -> Unit = {},
    val onCopyToOtherPapers: () -> Unit = {},
    val onBack: () -> Unit = {},
)
