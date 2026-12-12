package app.lekto

import android.content.Context
import app.lekto.anki.AnkiUnavailable
import app.lekto.core.vault.JvmVaultFileSystem
import app.lekto.integrations.anki.AnkiSettingsStore
import app.lekto.integrations.anki.JsonAnkiSettingsStore
import java.io.File

/**
 * The Android wiring of the Anki card choice (issue #344; ticket #352; ADR-0023):
 * one JSON document under `Context.filesDir`, app-private and never the vault,
 * so a setting about this device's AnkiDroid never syncs and never enters an
 * export. An unreadable document reads as both cards rather than a crash.
 */
fun androidAnkiSettings(context: Context): AnkiSettingsStore =
    JsonAnkiSettingsStore(JvmVaultFileSystem(File(context.filesDir, "anki")))

/**
 * The AnkiDroid wording for an unavailable Anki (ticket #433): the two lines the
 * Android row and send failure have always shown, handed to the app by this
 * entry point so the desktop one can say something else.
 */
val androidAnkiUnavailable: AnkiUnavailable = AnkiUnavailable.Default
