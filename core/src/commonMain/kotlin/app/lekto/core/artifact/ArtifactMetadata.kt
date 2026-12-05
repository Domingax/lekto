package app.lekto.core.artifact

/**
 * The attribution and provenance every published artifact carries, which the
 * mandatory attribution screen renders (ADR-0011).
 *
 * The manifest publishes **Derived assets** of more than one kind — the
 * **Difficulty table** and the **Dictionary pack** — and each keeps its own
 * metadata class for the fields only it has. This interface is the read-only
 * subset the lifecycle and the attribution block share, so one state and one
 * screen handle both without a common, lossy data class.
 */
interface ArtifactMetadata {

    /** The artifact's format handshake: a reader refuses one it does not understand. */
    val formatVersion: Int

    /** The credit the artifact's licence requires. */
    val attribution: String?

    /** The licence's name. */
    val license: String?

    /** Where the licence's text lives. */
    val licenseUrl: String?

    /** The artifact's source, as its producer names it. */
    val source: String?

    /** The data the artifact was derived from. */
    val sourceData: String?

    /** What the build did to the source. */
    val modifications: String?

    /** The notice the licence requires to travel with the work. */
    val notice: String?
}
