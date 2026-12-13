package app.lekto.testkit

import app.lekto.core.theme.MasteryPaletteChoices
import app.lekto.core.theme.MasteryPaletteStore

/**
 * An in-memory [MasteryPaletteStore] for tests (ADR-0068; ADR-0023's pattern):
 * the app's composition and UI are proved without a file, while the JSON-backed
 * implementation is proved in `core/commonTest` (docs/development.md, "Test
 * levels"). A store starts with no choices — exactly what a fresh install holds,
 * so every level is at its **Default ramp**.
 */
class InMemoryMasteryPaletteStore(choices: MasteryPaletteChoices = MasteryPaletteChoices.None) : MasteryPaletteStore {

    private var stored: MasteryPaletteChoices = choices

    override fun load(): MasteryPaletteChoices = stored

    override fun save(choices: MasteryPaletteChoices) {
        stored = choices
    }
}
