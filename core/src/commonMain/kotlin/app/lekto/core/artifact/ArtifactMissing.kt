package app.lekto.core.artifact

/**
 * Thrown by a platform database factory when no artifact file lives at the path
 * it was asked to open.
 *
 * It is its own type so the installer can tell absence — [ArtifactState.NotInstalled]
 * — from a file that is present but unreadable, which is [ArtifactState.Corrupt].
 */
class ArtifactMissing : Exception("no artifact is installed")
