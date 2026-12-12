package app.lekto.core.theme

import app.lekto.core.MasteryLevel
import app.lekto.core.document.JsonDocument
import app.lekto.core.vault.VaultFileSystem
import kotlinx.serialization.Serializable

/**
 * The reader's own **Mastery palette** colours (CONTEXT.md; ADR-0068): one
 * optional colour per highlighted level, per **App theme**. An absent entry
 * means that level keeps its paper's **Default ramp**.
 *
 * A choice is a **per-level override**, not a copy of the paper's four colours,
 * so a later retune of a shipped hue still reaches every level the reader never
 * changed. **Known** is normal text and can carry no choice at all: the map is
 * keyed by [AppTheme] and each paper by [MasteryLevel], and [colourOf] answers
 * `null` for it.
 *
 * The colours are opaque `#RRGGBB` strings rather than UI colour values,
 * because the domain module must not depend on the UI toolkit; parsing and
 * formatting belong to the app.
 */
@Serializable
data class MasteryPaletteChoices(private val papers: Map<AppTheme, MasteryPaperChoices> = emptyMap()) {

    /** The reader's colour for [level] on [theme]'s paper, or `null` for its default. */
    fun colourOf(theme: AppTheme, level: MasteryLevel): String? = papers[theme]?.colourOf(level)

    /**
     * This palette with [level] on [theme]'s paper replaced by [colour]. A level
     * that cannot carry a colour — **Known** — is left untouched.
     */
    fun choosing(theme: AppTheme, level: MasteryLevel, colour: String): MasteryPaletteChoices {
        if (!level.highlighted) return this
        val chosen = (papers[theme] ?: MasteryPaperChoices()).choosing(level, colour)
        return withPaper(theme, chosen)
    }

    /** This palette with [level] on [theme]'s paper back on its **Default ramp**. */
    fun resetting(theme: AppTheme, level: MasteryLevel): MasteryPaletteChoices {
        val paper = papers[theme] ?: return this
        return withPaper(theme, paper.resetting(level))
    }

    /** This palette with every choice on [theme]'s paper back on its **Default ramp**. */
    fun resetting(theme: AppTheme): MasteryPaletteChoices = MasteryPaletteChoices(papers - theme)

    /**
     * This palette with [theme]'s choices written onto the other papers, replacing
     * theirs. Only the reader's own choices travel — a level left on its **Default
     * ramp** stays untouched on every paper. A paper with no choices copies
     * nothing, so the palette is unchanged.
     */
    fun copyToOtherPapers(theme: AppTheme): MasteryPaletteChoices {
        val chosen = papers[theme]?.takeUnless { paper -> paper.isEmpty }?.canonicalised() ?: return this
        // Only the three papers exist; SYSTEM is the platform's choice, never a paper
        // a level can be stored against.
        val others = AppTheme.entries.filter { other -> other != AppTheme.SYSTEM && other != theme }
        return MasteryPaletteChoices(papers + others.associateWith { chosen })
    }

    /** Whether any highlighted level on [theme]'s paper carries the reader's own colour. */
    fun hasChoices(theme: AppTheme): Boolean =
        MasteryLevel.entries.any { level -> level.highlighted && colourOf(theme, level) != null }

    /** Whether no level on any paper carries a choice, so every ramp is the shipped one. */
    val isEmpty: Boolean get() = papers.values.all { paper -> paper.isEmpty }

    /** Replaces one paper's choices, dropping the paper once it carries none. */
    private fun withPaper(theme: AppTheme, chosen: MasteryPaperChoices): MasteryPaletteChoices =
        MasteryPaletteChoices(if (chosen.isEmpty) papers - theme else papers + (theme to chosen))

    companion object {
        /** No choices at all: exactly the **Default ramp**s a fresh install sees. */
        val None: MasteryPaletteChoices = MasteryPaletteChoices()
    }
}

/** One paper's overrides: an absent field means that level keeps its **Default ramp**. */
@Serializable
data class MasteryPaperChoices(
    val unknown: String? = null,
    val recognized: String? = null,
    val familiar: String? = null,
    val learned: String? = null,
) {

    /** This paper's colour for [level], or `null` for its default or an unreadable value. */
    fun colourOf(level: MasteryLevel): String? = fields()[level]?.let(::canonicalHex)

    /**
     * This paper's choices with [level] replaced by [colour], normalised to the
     * uppercase `#RRGGBB` the document stores; **Known** and a malformed value are
     * left untouched.
     */
    fun choosing(level: MasteryLevel, colour: String): MasteryPaperChoices =
        replacing(level, canonicalHex(colour) ?: return this)

    /** This paper's choices with [level] back on its **Default ramp**. */
    fun resetting(level: MasteryLevel): MasteryPaperChoices = replacing(level, null)

    /** Whether this paper carries no readable choice, so every one of its levels is at its default. */
    val isEmpty: Boolean
        get() = fields().values.none { stored -> stored?.let(::canonicalHex) != null }

    /** This paper with [level] set to [colour], or unchanged when [level] cannot carry one. */
    private fun replacing(level: MasteryLevel, colour: String?): MasteryPaperChoices {
        val fields = fields().toMutableMap()
        if (level !in fields) return this
        fields[level] = colour
        return of(fields)
    }

    /** The four highlighted levels' stored values, the one map the three accessors share. */
    private fun fields(): Map<MasteryLevel, String?> = mapOf(
        MasteryLevel.UNKNOWN to unknown,
        MasteryLevel.RECOGNIZED to recognized,
        MasteryLevel.FAMILIAR to familiar,
        MasteryLevel.LEARNED to learned,
    )

    /** A paper built from [fields]; **Known** has no field because it carries no colour. */
    private fun of(fields: Map<MasteryLevel, String?>): MasteryPaperChoices = MasteryPaperChoices(
        unknown = fields[MasteryLevel.UNKNOWN],
        recognized = fields[MasteryLevel.RECOGNIZED],
        familiar = fields[MasteryLevel.FAMILIAR],
        learned = fields[MasteryLevel.LEARNED],
    )
}

/** This paper's readable values, so a copy can never carry a malformed one to another paper. */
private fun MasteryPaperChoices.canonicalised(): MasteryPaperChoices = MasteryPaperChoices(
    unknown = colourOf(MasteryLevel.UNKNOWN),
    recognized = colourOf(MasteryLevel.RECOGNIZED),
    familiar = colourOf(MasteryLevel.FAMILIAR),
    learned = colourOf(MasteryLevel.LEARNED),
)

/** [colour] as the opaque uppercase `#RRGGBB` the document stores, or `null` when unreadable. */
private fun canonicalHex(colour: String): String? {
    val digits = colour.trim().removePrefix("#")
    if (digits.length != HEX_DIGITS || !digits.all(Char::isHexDigit)) return null
    return "#${digits.uppercase()}"
}

private const val HEX_DIGITS = 6

private fun Char.isHexDigit(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

/**
 * The app-private home of the reader's **Mastery palette** (ADR-0068), the seam
 * ADR-0023 established and ADR-0061 made one document. It is deliberately **not**
 * the **Vault** (ADR-0005): a palette is a choice about this device, like the
 * **App theme**, so it never appears in an export and does not move between
 * devices. A store that cannot be read reports [MasteryPaletteChoices.None]
 * rather than throwing, so every level keeps its **Default ramp**.
 */
interface MasteryPaletteStore {

    /** The stored choices, or no choices when none are stored. */
    fun load(): MasteryPaletteChoices

    /** Replaces the stored choices. */
    fun save(choices: MasteryPaletteChoices)
}

/**
 * The platform [MasteryPaletteStore] (ADR-0068): the choices as one JSON document
 * over any [VaultFileSystem], on the same write-temp-rename byte seam as the
 * vault and the **App theme** (ADR-0003, ADR-0010, ADR-0061). It is shared by
 * both clients because the same file seam backs them identically; only the root
 * differs.
 *
 * A document this version cannot read — corrupt, or written by a future one —
 * is treated as no choices rather than a crash, exactly as the theme, provider,
 * language and reading settings degrade (ADR-0023). An absent document is the
 * fresh install: nothing has been chosen, so every level is at its default.
 */
class JsonMasteryPaletteStore(files: VaultFileSystem) : MasteryPaletteStore {

    private val document = JsonDocument(
        files = files,
        path = PATH,
        serializer = MasteryPaletteChoices.serializer(),
        default = MasteryPaletteChoices.None,
    )

    override fun load(): MasteryPaletteChoices = document.read()

    override fun save(choices: MasteryPaletteChoices) {
        document.write(choices)
    }

    companion object {
        /** The single document the store owns, beside `app-theme.json` under the settings root. */
        const val PATH: String = "mastery-palette.json"
    }
}
