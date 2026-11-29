package app.lekto.integrations.anki

/**
 * The seam that asks the user for AnkiDroid's `READ_WRITE_DATABASE` permission
 * (issue #344, ticket #349). AnkiDroid defines it as a dangerous permission, so
 * the first send prompts the OS; a denial abandons that send with one line and
 * leaves the word saved in Lekto.
 *
 * The bridge checks [android.content.Context.checkSelfPermission] first and only
 * calls [ensure] when the permission is missing, so an already-granted permission
 * never prompts. The Activity-backed implementation lands with the send UI
 * (ticket #350); tests supply a fake.
 */
fun interface AnkiPermission {

    /** Requests the permission and returns whether it is now granted. */
    suspend fun ensure(): Boolean

    companion object {

        /** The dangerous permission AnkiDroid defines for its content provider. */
        const val READ_WRITE_DATABASE: String = "com.ichi2.anki.permission.READ_WRITE_DATABASE"
    }
}
