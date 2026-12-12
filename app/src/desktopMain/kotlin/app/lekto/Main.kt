package app.lekto

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import app.lekto.anki.AnkiAvailabilityPolicy
import app.lekto.catalogue.desktopCatalogueCovers
import app.lekto.core.catalogue.JvmBookDownloader
import app.lekto.core.catalogue.shippedCatalogue
import app.lekto.core.speech.JvmPronouncer
import app.lekto.core.text.IcuTextSegmenter
import app.lekto.integrations.anki.AnkiConnectBridge
import app.lekto.platform.AppEnvironment
import app.lekto.text.appTextsFor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import java.util.Locale

@Suppress("LongMethod") // The desktop composition root wires each independent seam once; splitting scatters it.
fun main() {
    // Must run before anything touches AWT: it reads the setting once.
    treatWindowManagerAsNonReparenting()
    // The device's language is read before composition and handed in, so the
    // first-launch default is a value rather than a locale read in a composable.
    val systemLanguage = Locale.getDefault().language
    // GTK's chooser must not bind its fonts to Skiko's bundled FreeType (issue #219).
    preloadSystemFreeType()
    application {
        // The one signal the shelf raises its import and removal on (issue #408),
        // created here so the library and the app hold the same instance.
        val changes = remember { LocalChanges() }
        val books = remember(changes) { desktopBookLibrary(changes = changes) }
        val catalogue = remember { shippedCatalogue().orEmpty() }
        // The Catalogue's one HTTP seam (issue #361): one tap, one request, no queue.
        val bookDownloader = remember { JvmBookDownloader() }
        val guide = remember { desktopGuideProgress() }
        val vocabulary = remember { desktopVocabulary() }
        val readerLevels = remember { desktopReaderLevels() }
        val languageSettings = remember { desktopLanguageSettings() }
        val readingPreferences = remember { desktopReadingPreferences() }
        val appTheme = remember { desktopAppTheme() }
        val masteryPalette = remember { desktopMasteryPalette() }
        val dictionary = remember { desktopDictionary() }
        val difficulty = remember { desktopDifficulty() }
        val languages = remember { desktopLanguage() }
        val pronouncer = remember { JvmPronouncer() }
        val secrets = remember { desktopSecretStore() }
        val llm = remember { desktopLlm() }
        val offlineTranslation = remember { desktopOfflineTranslation() }
        val sync = remember { desktopSync() }
        // The local AnkiConnect driver and the device's card choice (ticket #433;
        // ADR-0068). Both are composed once for the window's life: availability
        // rises within the session and a probe is never repeated per screen.
        val anki = remember { AnkiConnectBridge() }
        val ankiSettings = remember { desktopAnkiSettings() }
        // Anki is an app the reader closes and reopens while reading, so a probe
        // that fails after Anki answered must not retract the send action; a send
        // that meets a closed Anki is the one fact that takes it back (ticket #438).
        val ankiAvailability = AnkiAvailabilityPolicy.STICKY
        // The desktop "the app came back" signal (issue #121): a shared flow the
        // window's focus listener raises, so sync runs when the user returns to the
        // app rather than only on its bounded timer.
        val resumes = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
        Window(onCloseRequest = ::exitApplication, title = "Lekto", icon = markIcon()) {
            // The dialogs are owned by this window (issue #219), so they are modal
            // to the app, centred on it and cannot open behind it.
            val vaultTransfer = remember {
                desktopVaultTransfer(
                    save = { name, bytes ->
                        withContext(dialogDispatcher()) {
                            saveVaultToFile(window, appTextsFor(languageSettings.load().appLanguage), name, bytes)
                        }
                    },
                    open = {
                        withContext(dialogDispatcher()) {
                            pickVaultFileToImport(window, appTextsFor(languageSettings.load().appLanguage))
                        }
                    },
                )
            }
            DisposableEffect(window, resumes) {
                val listener = object : WindowFocusListener {
                    override fun windowGainedFocus(event: WindowEvent?) {
                        resumes.tryEmit(Unit)
                    }

                    override fun windowLostFocus(event: WindowEvent?) = Unit
                }
                window.addWindowFocusListener(listener)
                onDispose { window.removeWindowFocusListener(listener) }
            }
            App(
                AppEnvironment(
                    segmenter = IcuTextSegmenter(),
                    library = books.library,
                    books = books.sessions,
                    changes = changes,
                    catalogue = catalogue,
                    bookDownloader = bookDownloader,
                    catalogueCovers = desktopCatalogueCovers(),
                    guide = guide,
                    vocabulary = vocabulary,
                    readerLevels = readerLevels,
                    languageSettings = languageSettings,
                    systemLanguage = systemLanguage,
                    readingPreferences = readingPreferences,
                    appTheme = appTheme,
                    masteryPalette = masteryPalette,
                    pickFile = {
                        withContext(dialogDispatcher()) {
                            pickFileToImport(window, appTextsFor(languageSettings.load().appLanguage))
                        }
                    },
                    dictionary = dictionary,
                    difficulty = difficulty,
                    languages = languages,
                    pronouncer = pronouncer,
                    openUrl = ::openInBrowser,
                    vaultTransfer = vaultTransfer,
                    secrets = secrets,
                    llm = llm,
                    offlineTranslation = offlineTranslation,
                    sync = sync,
                    anki = anki,
                    ankiSettings = ankiSettings,
                    ankiAvailability = ankiAvailability,
                    ankiUnavailable = desktopAnkiUnavailable,
                    onResume = resumes,
                ),
                onWindowBackgroundChange = { paper ->
                    window.background = java.awt.Color(paper.red, paper.green, paper.blue)
                },
            )
        }
    }
}

/**
 * The window and taskbar icon (issue #177): the committed 512 px raster, drawn
 * from the same mark as the launcher by `tools/icons/mark.sh`.
 *
 * It is a raster because `Window(icon = …)` hands the painter to AWT. On macOS
 * the Dock icon is `iconFile` of a packaged app and a window icon is ignored,
 * which issue #29 owns; the same PNG feeds it.
 */
@Composable
private fun markIcon(): Painter = remember {
    val png = checkNotNull(IconResources::class.java.getResourceAsStream("/app-icon/app-icon.png")) {
        "app-icon/app-icon.png is missing; run tools/icons/mark.sh"
    }.use { it.readBytes() }
    BitmapPainter(Image.makeFromEncoded(png).toComposeImageBitmap())
}

/** The classloader anchor for the icon raster, which ships beside the app's classes. */
private object IconResources

/**
 * The dispatcher the desktop **dialogs** block on (issue #192).
 *
 * A modal Swing dialog pumps its own nested event loop while the user answers.
 * Run on the composition's dispatcher — Compose's flush dispatcher, on the AWT
 * event thread — that loop re-enters the flush while the picker's continuation
 * is mid-resume, and the machinery resumes it twice: an intermittent
 * `CoroutineInternalError`, and a `ClassCastException` that drops the import.
 * A dialog blocks its thread, so it belongs on the I/O dispatcher.
 */
@Suppress("InjectDispatcher") // The composition root is where a real dispatcher belongs; tests inject their own.
private fun dialogDispatcher(): CoroutineDispatcher = Dispatchers.IO
