package app.lekto.core.artifact

/**
 * Where one installed, published artifact stands, for an honest message on screen
 * (issues #148, #149).
 *
 * It is not generic over the domain handle: the **Difficulty table** and the
 * **Dictionary pack** share this one lifecycle and one state, and only what they
 * open differs. [Ready] carries the read-only [ArtifactMetadata] both kinds
 * expose.
 */
sealed interface ArtifactState {

    /** No artifact has been downloaded yet. */
    data object NotInstalled : ArtifactState

    /** An artifact this build understands is installed and openable. */
    data class Ready(val metadata: ArtifactMetadata) : ArtifactState

    /** An artifact is installed but its format is one this build cannot read. */
    data class Incompatible(val found: Int, val expected: Int) : ArtifactState

    /** An artifact file is present but unreadable or damaged. */
    data class Corrupt(val reason: String) : ArtifactState
}
