package app.lekto.core.vault

/**
 * The signal a **Vault** write raises so **Sync** can push it (issue #121;
 * ADR-0028). The ownership seam (issue #387) raises it, never the callers: a
 * **Derived asset** write — the **Sample book**'s position or **Finished** fact
 * — stays silent, so a sample page turn cannot wake a sync run.
 */
interface VaultChangeListener {

    /** A reading position moved in the vault. */
    fun progressChanged()

    /** A discrete vault change, such as a book declared **Finished**. */
    fun contentChanged()
}
