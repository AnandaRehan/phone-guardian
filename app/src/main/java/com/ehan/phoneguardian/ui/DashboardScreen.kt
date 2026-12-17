package com.ehan.phoneguardian.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ehan.phoneguardian.R
import com.ehan.phoneguardian.data.GuardianSettings
import com.ehan.phoneguardian.data.GuardianUiState
import com.ehan.phoneguardian.data.ProcessInfo
import com.ehan.phoneguardian.data.SystemStats
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    state: GuardianUiState,
    onRequestPermission: () -> Unit,
    onOpenShizuku: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ShizukuCard(
                state = state,
                onRequestPermission = onRequestPermission,
                onOpenShizuku = onOpenShizuku,
            )
        }
        item { HealthCard(state.stats, state.settings) }
        item { MetricsGrid(state.stats) }
        item { TopProcessesCard(state) }
        item { Spacer(Modifier.height(4.dp)) }
    }
}

@Composable
private fun ShizukuCard(
    state: GuardianUiState,
    onRequestPermission: () -> Unit,
    onOpenShizuku: () -> Unit,
) {
    val statusColor = when {
        state.shizukuGranted -> MaterialTheme.colorScheme.primary
        state.shizukuAvailable -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.error
    }
    val statusText = when {
        state.shizukuGranted -> stringResource(R.string.shizuku_active)
        state.shizukuAvailable -> stringResource(R.string.shizuku_no_permission)
        else -> stringResource(R.string.shizuku_inactive)
    }
    val description = when {
        state.shizukuGranted -> stringResource(R.string.shizuku_active_desc)
        state.shizukuAvailable -> stringResource(R.string.shizuku_permission_desc)
        else -> stringResource(R.string.shizuku_inactive_desc)
    }
    val pillText = when {
        state.shizukuGranted -> stringResource(R.string.shizuku_status_active)
        state.shizukuAvailable -> stringResource(R.string.shizuku_status_permission)
        else -> stringResource(R.string.shizuku_status_inactive)
    }

    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (state.shizukuGranted) {
                        Icons.Default.CheckCircle
                    } else {
                        Icons.Default.Warning
                    },
                    contentDescription = null,
                    tint = statusColor,
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.shizuku),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor,
                    )
                }
                StatusPill(text = pillText, color = statusColor)
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!state.shizukuGranted) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.shizukuAvailable) {
                        Button(onClick = onRequestPermission) {
                            Text(stringResource(R.string.shizuku_request_permission))
                        }
                    }
                    OutlinedButton(onClick = onOpenShizuku) {
                        Text(stringResource(R.string.shizuku_open))
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthCard(stats: SystemStats?, settings: GuardianSettings) {
    val (label, color, icon) = when {
        stats == null -> Triple(
            stringResource(R.string.condition_loading),
            MaterialTheme.colorScheme.outline,
            Icons.Default.Info,
        )

        (stats?.thermalStatus ?: 0) >= 3 ||
            (stats.batteryTempC ?: 0f) >= settings.tempWarningC + 2f -> Triple(
            stringResource(R.string.condition_hot),
            MaterialTheme.colorScheme.error,
            Icons.Default.Warning,
        )

        (stats?.batteryTempC ?: 0f) >= settings.tempWarningC ||
            (stats?.thermalStatus ?: 0) >= 2 -> Triple(
            stringResource(R.string.condition_warm),
            MaterialTheme.colorScheme.tertiary,
            Icons.Default.Warning,
        )

        (stats?.ramUsedFraction ?: 0f) >= 0.9f -> Triple(
            stringResource(R.string.condition_ram),
            MaterialTheme.colorScheme.tertiary,
            Icons.Default.Warning,
        )

        else -> Triple(
            stringResource(R.string.condition_good),
            MaterialTheme.colorScheme.primary,
            Icons.Default.CheckCircle,
        )
    }

    Card(colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.12f))) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = color)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(R.string.device_condition),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun MetricsGrid(stats: SystemStats?) {
    val context = LocalContext.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard(
                title = stringResource(R.string.battery),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stats?.batteryPercent?.let { "$it%" } ?: "—",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (stats?.charging == true) {
                        stringResource(R.string.battery_charging)
                    } else {
                        stringResource(R.string.battery_not_charging)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = formatTemperature(stats?.batteryTempC),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            MetricCard(
                title = stringResource(R.string.thermal),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = thermalLabel(stats?.thermalStatus),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = formatTemperature(stats?.batteryTempC),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard(
                title = stringResource(R.string.ram),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stats?.let {
                        stringResource(
                            R.string.ram_used,
                            formatBytes(context, it.ramUsedBytes),
                            formatBytes(context, it.ramTotalBytes),
                        )
                    } ?: "—",
                    style = MaterialTheme.typography.bodySmall,
                )
                LinearProgressIndicator(
                    progress = { stats?.ramUsedFraction ?: 0f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                )
                Text(
                    text = formatPercent(((stats?.ramUsedFraction ?: 0f) * 100f).roundToInt()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MetricCard(
                title = stringResource(R.string.swap),
                modifier = Modifier.weight(1f),
            ) {
                val swapTotal = stats?.swapTotalBytes ?: 0L
                Text(
                    text = if (swapTotal > 0L) {
                        stringResource(
                            R.string.swap_used,
                            formatBytes(context, stats?.swapUsedBytes ?: 0L),
                            formatBytes(context, swapTotal),
                        )
                    } else {
                        stringResource(R.string.swap_none)
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                LinearProgressIndicator(
                    progress = { stats?.swapUsedFraction ?: 0f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                )
                Text(
                    text = formatPercent(((stats?.swapUsedFraction ?: 0f) * 100f).roundToInt()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard(
                title = stringResource(R.string.cpu),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stats?.cpuUsagePercent?.let { usage ->
                        stringResource(R.string.cpu_usage, usage, stats?.cpuCores ?: 0)
                    } ?: stringResource(R.string.cpu_unknown),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            MetricCard(
                title = stringResource(R.string.uptime),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = formatUptime(stats?.uptimeMillis ?: 0L),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun thermalLabel(status: Int?): String = when (status) {
    0 -> stringResource(R.string.thermal_normal)
    1 -> stringResource(R.string.thermal_light)
    2 -> stringResource(R.string.thermal_moderate)
    3 -> stringResource(R.string.thermal_severe)
    4 -> stringResource(R.string.thermal_critical)
    5 -> stringResource(R.string.thermal_emergency)
    6 -> stringResource(R.string.thermal_shutdown)
    else -> "—"
}

@Composable
private fun TopProcessesCard(state: GuardianUiState) {
    val stats = state.stats
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.top_processes),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.top_processes_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.statsLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                }
            }

            when {
                !state.shizukuGranted -> Text(
                    text = stringResource(R.string.top_processes_need_shizuku),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                stats == null || stats.topProcesses.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.top_processes_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    stats?.topProcessesError?.let { error ->
                        Text(
                            text = stringResource(R.string.top_processes_error, error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                else -> {
                    stats.topProcesses.forEach { process ->
                        ProcessRow(process)
                    }
                    stats.topProcessesError?.let { error ->
                        Text(
                            text = stringResource(R.string.top_processes_error, error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProcessRow(process: ProcessInfo) {
    val context = LocalContext.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = process.name,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = stringResource(R.string.process_pid, process.pid),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = formatPercent(process.cpuPercent.roundToInt()),
            modifier = Modifier.widthIn(min = 38.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.tertiary,
            textAlign = TextAlign.End,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = formatBytes(context, process.memoryKb * 1024L),
            modifier = Modifier.widthIn(min = 52.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
        )
    }
}
