package app.lekto.theme

/** The system property a desktop run can set to ask for reduced motion (`-Dlekto.reduceMotion=true`). */
internal const val REDUCE_MOTION_PROPERTY = "lekto.reduceMotion"

/**
 * A desktop window has no standard reduced-motion setting, so the app reads a
 * system property and stays on full motion unless one is set (`docs/design.md`
 * §8, §9; ADR-0053).
 */
internal actual fun reduceMotionByOs(): Boolean = System.getProperty(REDUCE_MOTION_PROPERTY)?.toBoolean() ?: false
