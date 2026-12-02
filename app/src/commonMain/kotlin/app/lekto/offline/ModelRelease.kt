package app.lekto.offline

/**
 * The one moving address of the **Offline translator** model manifest (issue
 * #370; spec #367), like `LanguageRelease` for the **Language manifest**: the
 * pinned URL and fingerprint every shipped entry can be updated from.
 *
 * The release may not exist yet; a 404, an unreachable host or a document this
 * build refuses simply leaves the shipped entry in place, so the card renders and
 * the download works with no network.
 */
object ModelRelease {
    const val URL: String =
        "https://github.com/Domingax/lekto-data/releases/latest/download/models.json"
}
