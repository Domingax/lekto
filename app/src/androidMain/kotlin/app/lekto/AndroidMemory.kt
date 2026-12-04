package app.lekto

import android.app.ActivityManager
import android.content.Context

/**
 * The device's total memory in bytes, as the platform reports it, or `null` when it
 * cannot be read. The **Offline translator**'s memory floor is compared with this
 * figure, not with the marketing number on the box (spec #367); the debug entry
 * reports the same number so a developer can see what the floor will decide.
 */
internal fun totalMemoryBytes(context: Context): Long? {
    val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return null
    val info = ActivityManager.MemoryInfo()
    manager.getMemoryInfo(info)
    return info.totalMem.takeIf { total -> total > 0 }
}
