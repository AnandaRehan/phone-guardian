package com.ehan.phoneguardian.data

/** Result of a command executed through the Shizuku shell. */
data class ShellResult(
    val exitCode: Int,
    val output: String,
) {
    val isSuccess: Boolean get() = exitCode == 0
}

data class ProcessInfo(
    val pid: Int,
    val user: String,
    val cpuPercent: Float,
    val memoryKb: Long,
    val name: String,
)

data class SystemStats(
    val batteryPercent: Int? = null,
    val batteryTempC: Float? = null,
    val charging: Boolean = false,
    val thermalStatus: Int = 0,
    val ramTotalBytes: Long = 0L,
    val ramAvailableBytes: Long = 0L,
    val swapTotalBytes: Long = 0L,
    val swapFreeBytes: Long = 0L,
    val cpuUsagePercent: Int? = null,
    val cpuCores: Int = Runtime.getRuntime().availableProcessors(),
    val uptimeMillis: Long = 0L,
    val topProcesses: List<ProcessInfo> = emptyList(),
    val topProcessesError: String? = null,
    val updatedAt: Long = 0L,
) {
    val ramUsedBytes: Long get() = (ramTotalBytes - ramAvailableBytes).coerceAtLeast(0L)
    val ramUsedFraction: Float
        get() = if (ramTotalBytes > 0L) ramUsedBytes.toFloat() / ramTotalBytes else 0f

    val swapUsedBytes: Long get() = (swapTotalBytes - swapFreeBytes).coerceAtLeast(0L)
    val swapUsedFraction: Float
        get() = if (swapTotalBytes > 0L) swapUsedBytes.toFloat() / swapTotalBytes else 0f
}

data class AppEntry(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val enabled: Boolean,
    val versionName: String? = null,
) {
    val isProtected: Boolean get() = CriticalPackages.isProtected(packageName)
}

enum class ActionType {
    FORCE_STOP,
    DISABLE,
    ENABLE,
}

data class ActionEntry(
    val id: String,
    val timestamp: Long,
    val type: ActionType,
    val packageName: String,
    val label: String,
    val success: Boolean,
    val output: String,
    val reverted: Boolean = false,
)

data class GuardianSettings(
    val refreshSeconds: Int = 5,
    val tempWarningC: Float = 43f,
)

data class GuardianUiState(
    val shizukuAvailable: Boolean = false,
    val shizukuGranted: Boolean = false,
    val stats: SystemStats? = null,
    val statsLoading: Boolean = false,
    val apps: List<AppEntry> = emptyList(),
    val appsLoading: Boolean = false,
    val actionLog: List<ActionEntry> = emptyList(),
    val settings: GuardianSettings = GuardianSettings(),
    val busyPackage: String? = null,
    val restoringAll: Boolean = false,
    val message: String? = null,
    val messageId: Long = 0L,
    val messageIsError: Boolean = false,
)

/**
 * Walks the log chronologically and returns the packages that are currently
 * disabled because of this app, mapped to their last known label.
 */
fun List<ActionEntry>.disabledByGuardian(): Map<String, String> {
    val result = LinkedHashMap<String, String>()
    for (entry in asReversed()) {
        if (!entry.success) continue
        when (entry.type) {
            ActionType.DISABLE -> {
                if (entry.reverted) result.remove(entry.packageName)
                else result[entry.packageName] = entry.label
            }

            ActionType.ENABLE -> result.remove(entry.packageName)
            ActionType.FORCE_STOP -> Unit
        }
    }
    return result
}
