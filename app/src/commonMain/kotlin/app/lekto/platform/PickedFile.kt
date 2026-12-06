package app.lekto.platform

/**
 * A platform-picked file: its name and bytes, read before it reaches the domain.
 *
 * A platform fact rather than a screen's (issue #392): the Android activity
 * result and the desktop file dialog both resolve to it, and `AppEnvironment`
 * carries it into the app. It is a value by content, so a re-pick of the same
 * name and bytes is the same file to a test and to the state that holds it.
 */
class PickedFile(val name: String, val bytes: ByteArray) {
    override fun equals(other: Any?): Boolean =
        this === other || (other is PickedFile && name == other.name && bytes.contentEquals(other.bytes))

    override fun hashCode(): Int = 31 * name.hashCode() + bytes.contentHashCode()
}
