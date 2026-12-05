package app.lekto.core.artifact

/**
 * An open, device-local published artifact: the domain handle an
 * [ArtifactFormat] opens and the installer keeps while it is [ArtifactState.Ready].
 *
 * It is deliberately tiny: a handle can say what it is (its [metadata]) and close
 * itself. Everything a reader does with one — a word lookup, a difficulty band —
 * lives on the domain interface that extends this one.
 */
interface ArtifactHandle : AutoCloseable {

    /** The artifact's attribution, provenance and format version, read once at open. */
    val metadata: ArtifactMetadata
}
