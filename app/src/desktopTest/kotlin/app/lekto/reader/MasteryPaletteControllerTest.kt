package app.lekto.reader

import app.lekto.core.MasteryLevel
import app.lekto.core.theme.AppTheme
import app.lekto.core.theme.MasteryPaletteChoices
import app.lekto.testkit.InMemoryMasteryPaletteStore
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The reader's live **Mastery palette** (ADR-0068): it reads the stored choices
 * at startup, every change writes through, and a "restart" — a fresh controller
 * over the same store — shows the last choices. The store is the truth; the
 * controller only keeps the choices observable so a change repaints at once.
 */
class MasteryPaletteControllerTest {

    @Test
    fun aFreshStoreHasNoChoices() {
        val controller = MasteryPaletteController(InMemoryMasteryPaletteStore())

        assertEquals(MasteryPaletteChoices.None, controller.choices)
    }

    @Test
    fun storedChoicesAreLoadedAtStartup() {
        val stored = MasteryPaletteChoices.None.choosing(AppTheme.LIGHT, MasteryLevel.UNKNOWN, "#123456")

        assertEquals(stored, MasteryPaletteController(InMemoryMasteryPaletteStore(stored)).choices)
    }

    @Test
    fun choosingAColourWritesThrough() {
        val store = InMemoryMasteryPaletteStore()
        val controller = MasteryPaletteController(store)

        controller.choose(AppTheme.LIGHT, MasteryLevel.UNKNOWN, "#123456")

        assertEquals("#123456", controller.choices.colourOf(AppTheme.LIGHT, MasteryLevel.UNKNOWN))
        assertEquals(controller.choices, store.load())
    }

    @Test
    fun resettingALevelWritesThrough() {
        val store = InMemoryMasteryPaletteStore(
            MasteryPaletteChoices.None
                .choosing(AppTheme.LIGHT, MasteryLevel.UNKNOWN, "#123456")
                .choosing(AppTheme.LIGHT, MasteryLevel.FAMILIAR, "#654321"),
        )
        val controller = MasteryPaletteController(store)

        controller.reset(AppTheme.LIGHT, MasteryLevel.UNKNOWN)

        assertEquals(null, controller.choices.colourOf(AppTheme.LIGHT, MasteryLevel.UNKNOWN))
        assertEquals("#654321", controller.choices.colourOf(AppTheme.LIGHT, MasteryLevel.FAMILIAR))
        assertEquals(controller.choices, store.load())
    }

    @Test
    fun resettingAPaperWritesThrough() {
        val store = InMemoryMasteryPaletteStore(
            MasteryPaletteChoices.None
                .choosing(AppTheme.LIGHT, MasteryLevel.UNKNOWN, "#123456")
                .choosing(AppTheme.DARK, MasteryLevel.UNKNOWN, "#654321"),
        )
        val controller = MasteryPaletteController(store)

        controller.reset(AppTheme.LIGHT)

        assertEquals(null, controller.choices.colourOf(AppTheme.LIGHT, MasteryLevel.UNKNOWN))
        assertEquals("#654321", controller.choices.colourOf(AppTheme.DARK, MasteryLevel.UNKNOWN))
        assertEquals(controller.choices, store.load())
    }

    @Test
    fun copyingAPapersChoicesToTheOthersWritesThrough() {
        val store = InMemoryMasteryPaletteStore(
            MasteryPaletteChoices.None
                .choosing(AppTheme.LIGHT, MasteryLevel.UNKNOWN, "#123456")
                .choosing(AppTheme.DARK, MasteryLevel.UNKNOWN, "#654321"),
        )
        val controller = MasteryPaletteController(store)

        controller.copyToOtherPapers(AppTheme.LIGHT)

        assertEquals("#123456", controller.choices.colourOf(AppTheme.DARK, MasteryLevel.UNKNOWN))
        assertEquals("#123456", controller.choices.colourOf(AppTheme.SEPIA, MasteryLevel.UNKNOWN))
        assertEquals(controller.choices, store.load())
    }

    @Test
    fun copyingAPaperWithNoChoicesChangesNothing() {
        val store = InMemoryMasteryPaletteStore(
            MasteryPaletteChoices.None.choosing(AppTheme.DARK, MasteryLevel.UNKNOWN, "#654321"),
        )
        val controller = MasteryPaletteController(store)

        controller.copyToOtherPapers(AppTheme.LIGHT)

        assertEquals(null, controller.choices.colourOf(AppTheme.LIGHT, MasteryLevel.UNKNOWN))
        assertEquals("#654321", controller.choices.colourOf(AppTheme.DARK, MasteryLevel.UNKNOWN))
        assertEquals(controller.choices, store.load())
    }

    @Test
    fun aRestartKeepsTheChoices() {
        val store = InMemoryMasteryPaletteStore()
        MasteryPaletteController(store).choose(AppTheme.SEPIA, MasteryLevel.LEARNED, "#123456")

        assertEquals(
            "#123456",
            MasteryPaletteController(store).choices.colourOf(AppTheme.SEPIA, MasteryLevel.LEARNED),
        )
    }
}
