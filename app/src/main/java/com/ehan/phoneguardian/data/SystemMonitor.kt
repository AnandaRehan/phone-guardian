package com.ehan.phoneguardian.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Collects battery, thermal, memory, CPU, and process data.
 *
 * Shizuku is only needed for the process list and its CPU percentages; the
 * remaining values are read through regular Android APIs and /proc.
 */
class SystemMonitor(private val context: Context) {

    private var previousCpuTimes: CpuTimes? = null
    private var lastTopResult: TopResult? = null
    private var lastTopAtMs: Long = 0L

    fun snapshot(): SystemStats {
        val battery = readBattery()
        val memoryInfo = readMemoryInfo()
        val memInfo = readProcMemInfo()
        val top = readTopProcesses()

        val ramTotal = memoryInfo.total.takeIf { it > 0L }
            ?: memInfo[KEY_MEM_TOTAL]
            ?: 0L
        val ramAvailable = memoryInfo.available.takeIf { it > 0L }
            ?: memInfo[KEY_MEM_AVAILABLE]
            ?: 0L

        return SystemStats(
            batteryPercent = battery.percent,
            batteryTempC = battery.temperatureC,
            charging = battery.charging,
            thermalStatus = readThermalStatus(),
            ramTotalBytes = ramTotal,
            ramAvailableBytes = ramAvailable,
            swapTotalBytes = memInfo[KEY_SWAP_TOTAL] ?: 0L,
            swapFreeBytes = memInfo[KEY_SWAP_FREE] ?: 0L,
            cpuUsagePercent = top.cpuUsagePercent ?: readCpuUsage(),
            cpuCores = Runtime.getRuntime().availableProcessors(),
            uptimeMillis = SystemClock.elapsedRealtime(),
            topProcesses = top.processes,
            topProcessesError = top.error,
            updatedAt = System.currentTimeMillis(),
        )
    }

    private fun readBattery(): BatterySnapshot = runCatching {
        val intent = ContextCompat.registerReceiver(
            context,
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        if (intent == null) return@runCatching BatterySnapshot()

        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percent = if (level >= 0 && scale > 0) level * 100 / scale else null

        val rawTemperature = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val temperatureC = if (rawTemperature != Int.MIN_VALUE) rawTemperature / 10f else null

        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        BatterySnapshot(percent, temperatureC, charging)
    }.getOrDefault(BatterySnapshot())

    private fun readThermalStatus(): Int = runCatching {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        powerManager.currentThermalStatus
    }.getOrDefault(PowerManager.THERMAL_STATUS_NONE)

    private fun readMemoryInfo(): MemorySnapshot = runCatching {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)
        MemorySnapshot(memoryInfo.totalMem, memoryInfo.availMem)
    }.getOrDefault(MemorySnapshot(0L, 0L))

    private fun readProcMemInfo(): Map<String, Long> {
        return runCatching {
            val values = mutableMapOf<String, Long>()
            File("/proc/meminfo").useLines { lines ->
                for (line in lines) {
                    val separator = line.indexOf(':')
                    if (separator <= 0) continue
                    val key = line.substring(0, separator)
                    val kilobytes = line.substring(separator + 1)
                        .trim()
                        .substringBefore(' ')
                        .toLongOrNull()
                        ?: continue
                    values[key] = kilobytes * 1024L
                }
            }
            values
        }.getOrDefault(emptyMap())
    }

    private fun readCpuUsage(): Int? {
        val current = readCpuTimes() ?: return null
        val previous = previousCpuTimes
        previousCpuTimes = current
        if (previous == null) return null

        val totalDelta = current.total - previous.total
        val idleDelta = current.idle - previous.idle
        if (totalDelta <= 0L) return null

        return (((totalDelta - idleDelta).toDouble() / totalDelta) * 100.0)
            .roundToInt()
            .coerceIn(0, 100)
    }

    private fun readCpuTimes(): CpuTimes? {
        return runCatching {
            val line = File("/proc/stat").useLines { lines ->
                lines.firstOrNull { it.startsWith("cpu ") }
            } ?: return null
            val values = line.trim()
                .split(Regex("\\s+"))
                .drop(1)
                .mapNotNull { it.toLongOrNull() }
            if (values.size < 4) return null
            val idle = values[3] + (values.getOrNull(4) ?: 0L)
            CpuTimes(total = values.sum(), idle = idle)
        }.getOrNull()
    }

    private fun readTopProcesses(): TopResult {
        if (!ShizukuShell.isReady()) {
            lastTopResult = null
            return TopResult()
        }

        val now = SystemClock.elapsedRealtime()
        val cached = lastTopResult
        if (cached != null && now - lastTopAtMs < TOP_REFRESH_INTERVAL_MS) {
            return cached
        }

        val result = ShizukuShell.exec(TOP_COMMAND)
        val parsed = if (result.isSuccess && result.output.isNotBlank()) {
            parseTop(result.output)
        } else {
            TopResult(
                error = result.output.ifBlank { "Kode ${result.exitCode}" },
            )
        }
        lastTopResult = parsed
        lastTopAtMs = now
        return parsed
    }

    private fun parseTop(output: String): TopResult {
        var cpuUsage: Int? = null
        var lastBlock = mutableListOf<ProcessInfo>()
        var currentBlock: MutableList<ProcessInfo>? = null

        for (rawLine in output.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            val cpuMatch = CPU_LINE_REGEX.find(line)
            if (cpuMatch != null) {
                val total = cpuMatch.groupValues[1].toFloatOrNull()
                val idle = cpuMatch.groupValues[2].toFloatOrNull()
                if (total != null && idle != null && total > 0f) {
                    cpuUsage = (((total - idle) / total) * 100f)
                        .roundToInt()
                        .coerceIn(0, 100)
                }
                continue
            }

            if (line.startsWith("PID")) {
                currentBlock?.let { block ->
                    if (block.isNotEmpty()) lastBlock = block
                }
                currentBlock = mutableListOf()
                continue
            }

            val block = currentBlock ?: continue
            val parts = line.split(Regex("\\s+"), limit = 5)
            if (parts.size < 5) continue
            val pid = parts[0].toIntOrNull() ?: continue
            val cpuPercent = parts[2].toFloatOrNull() ?: 0f
            val memoryKb = parseSizeKb(parts[3])
            val name = parts[4].trim()
            if (name.isNotEmpty()) {
                block.add(
                    ProcessInfo(
                        pid = pid,
                        user = parts[1],
                        cpuPercent = cpuPercent,
                        memoryKb = memoryKb,
                        name = name,
                    ),
                )
            }
        }

        currentBlock?.let { block ->
            if (block.isNotEmpty()) lastBlock = block
        }

        return TopResult(
            processes = lastBlock.take(MAX_TOP_PROCESSES),
            cpuUsagePercent = cpuUsage,
        )
    }

    private fun parseSizeKb(raw: String): Long {
        val text = raw.trim().uppercase(Locale.US)
        if (text.isEmpty()) return 0L
        val number = text.dropLastWhile { it.isLetter() }.toDoubleOrNull() ?: return 0L
        return when (text.last()) {
            'G' -> (number * 1024 * 1024).toLong()
            'M' -> (number * 1024).toLong()
            'K' -> number.toLong()
            'B' -> (number / 1024).toLong()
            else -> number.toLong()
        }
    }

    private data class BatterySnapshot(
        val percent: Int? = null,
        val temperatureC: Float? = null,
        val charging: Boolean = false,
    )

    private data class MemorySnapshot(
        val total: Long,
        val available: Long,
    )

    private data class CpuTimes(
        val total: Long,
        val idle: Long,
    )

    private data class TopResult(
        val processes: List<ProcessInfo> = emptyList(),
        val cpuUsagePercent: Int? = null,
        val error: String? = null,
    )

    private companion object {
        const val TOP_COMMAND = "top -b -n 2 -d 1 -m 12 -o PID,USER,%CPU,RES,ARGS"
        const val TOP_REFRESH_INTERVAL_MS = 10_000L
        const val MAX_TOP_PROCESSES = 12
        const val KEY_MEM_TOTAL = "MemTotal"
        const val KEY_MEM_AVAILABLE = "MemAvailable"
        const val KEY_SWAP_TOTAL = "SwapTotal"
        const val KEY_SWAP_FREE = "SwapFree"
        val CPU_LINE_REGEX = Regex("""^(\d+)%cpu\b.*?(\d+)%idle""")
    }
}
