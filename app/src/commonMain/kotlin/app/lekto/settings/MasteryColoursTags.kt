package app.lekto.settings

import app.lekto.core.MasteryLevel

/**
 * The **Mastery colours** screen's test tags (ADR-0068): the vocabulary the
 * desktop and Android semantics twins share, kept beside the screen they name so
 * the two lanes cannot drift apart.
 */
internal const val MASTERY_COLOURS_BACK_TAG: String = "mastery-colours-back"

/** The test tag on the screen's title. */
internal const val MASTERY_COLOURS_TITLE_TAG: String = "mastery-colours-title"

/** The test tag on the sample sentence. */
internal const val MASTERY_COLOURS_PREVIEW_TAG: String = "mastery-colours-preview"

/** The test tag on `Reset all`. */
internal const val MASTERY_COLOURS_RESET_ALL_TAG: String = "mastery-colours-reset-all"

/** The test tag on `Same colours on the other papers`. */
internal const val MASTERY_COLOURS_COPY_TAG: String = "mastery-colours-copy"

/** The test tag on one level's row. */
internal fun masteryColoursRowTag(level: MasteryLevel): String = "mastery-colours-${level.name.lowercase()}"

/** The test tag on one level's colour swatch. */
internal fun masteryColoursSwatchTag(level: MasteryLevel): String = "mastery-colours-swatch-${level.name.lowercase()}"

/** The test tag on one level's saturation/value picker. */
internal fun masteryColoursPickerTag(level: MasteryLevel): String = "mastery-colours-picker-${level.name.lowercase()}"

/** The test tag on one level's hue bar. */
internal fun masteryColoursHueTag(level: MasteryLevel): String = "mastery-colours-hue-${level.name.lowercase()}"

/** The test tag on one level's hex field. */
internal fun masteryColoursHexTag(level: MasteryLevel): String = "mastery-colours-hex-${level.name.lowercase()}"

/** The test tag on one level's malformed-hex message. */
internal fun masteryColoursHexErrorTag(level: MasteryLevel): String =
    "mastery-colours-hex-error-${level.name.lowercase()}"

/** The test tag on one level's `Reset this level`. */
internal fun masteryColoursResetTag(level: MasteryLevel): String = "mastery-colours-reset-${level.name.lowercase()}"
