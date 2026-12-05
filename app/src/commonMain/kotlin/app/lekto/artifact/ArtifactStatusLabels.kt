package app.lekto.artifact

import app.lekto.text.TextKey

/**
 * One artifact kind's wording for the four lifecycle states, so the shared
 * state holder and the shared status line keep each kind's honest copy without a
 * second `when` per screen.
 *
 * Only the words differ: the **Dictionary pack** and the **Difficulty table**
 * share [app.lekto.core.artifact.ArtifactState], and the visible copy of each
 * kind is unchanged (issue #386).
 */
data class ArtifactStatusLabels(
    val notInstalled: TextKey,
    val ready: TextKey,
    val incompatible: TextKey,
    val corrupt: TextKey,
) {
    companion object {

        /** The **Dictionary pack**'s four lines. */
        val DICTIONARY: ArtifactStatusLabels = ArtifactStatusLabels(
            notInstalled = TextKey.DICTIONARY_STATUS_NOT_INSTALLED,
            ready = TextKey.DICTIONARY_STATUS_READY,
            incompatible = TextKey.DICTIONARY_STATUS_INCOMPATIBLE,
            corrupt = TextKey.DICTIONARY_STATUS_CORRUPT,
        )

        /** The **Difficulty table**'s four lines. */
        val DIFFICULTY: ArtifactStatusLabels = ArtifactStatusLabels(
            notInstalled = TextKey.DIFFICULTY_STATUS_NOT_INSTALLED,
            ready = TextKey.DIFFICULTY_STATUS_READY,
            incompatible = TextKey.DIFFICULTY_STATUS_INCOMPATIBLE,
            corrupt = TextKey.DIFFICULTY_STATUS_CORRUPT,
        )
    }
}
