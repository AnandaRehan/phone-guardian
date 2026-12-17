package com.ehan.phoneguardian.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ehan.phoneguardian.BuildConfig
import com.ehan.phoneguardian.R
import com.ehan.phoneguardian.data.CriticalPackages
import com.ehan.phoneguardian.data.GuardianUiState

@Composable
fun SettingsScreen(
    state: GuardianUiState,
    onRefreshSecondsChange: (Int) -> Unit,
    onTempWarningChange: (Float) -> Unit,
    onOpenShizuku: () -> Unit,
) {
    var showProtected by remember { mutableStateOf(false) }
    val settings = state.settings

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { SectionTitle(stringResource(R.string.settings_monitoring)) }
        item {
            SettingsCard(
                title = stringResource(R.string.settings_refresh_interval),
                description = stringResource(R.string.settings_refresh_desc),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 5, 10).forEach { seconds ->
                        FilterChip(
                            selected = settings.refreshSeconds == seconds,
                            onClick = { onRefreshSecondsChange(seconds) },
                            label = {
                                Text(
                                    stringResource(R.string.settings_refresh_seconds, seconds),
                                )
                            },
                        )
                    }
                }
            }
        }
        item {
            SettingsCard(
                title = stringResource(R.string.settings_temp_warning),
                description = stringResource(R.string.settings_temp_desc),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(40f, 43f, 45f).forEach { temperature ->
                        FilterChip(
                            selected = settings.tempWarningC == temperature,
                            onClick = { onTempWarningChange(temperature) },
                            label = {
                                Text(
                                    stringResource(
                                        R.string.settings_temp_value,
                                        temperature.toInt(),
                                    ),
                                )
                            },
                        )
                    }
                }
            }
        }

        item { SectionTitle(stringResource(R.string.settings_security)) }
        item {
            Card {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_protected),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = stringResource(
                                    R.string.settings_protected_desc,
                                    CriticalPackages.packages.size,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    TextButton(onClick = { showProtected = true }) {
                        Text(stringResource(R.string.settings_show_protected))
                    }
                }
            }
        }

        item { SectionTitle(stringResource(R.string.settings_about)) }
        item {
            Card {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KeyValueRow(
                        label = stringResource(R.string.settings_version),
                        value = BuildConfig.VERSION_NAME,
                    )
                    KeyValueRow(
                        label = stringResource(R.string.settings_shizuku_status),
                        value = stringResource(
                            if (state.shizukuGranted) {
                                R.string.settings_connected
                            } else {
                                R.string.settings_not_connected
                            },
                        ),
                    )
                    HorizontalDivider()
                    AboutRow(
                        icon = Icons.Default.CheckCircle,
                        title = stringResource(R.string.settings_offline),
                        subtitle = stringResource(R.string.settings_offline_desc),
                    )
                    AboutRow(
                        icon = Icons.Default.CheckCircle,
                        title = stringResource(R.string.settings_privacy),
                        subtitle = stringResource(R.string.settings_privacy_desc),
                    )
                }
            }
        }
        item {
            OutlinedButton(
                onClick = onOpenShizuku,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_open_shizuku))
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }

    if (showProtected) {
        AlertDialog(
            onDismissRequest = { showProtected = false },
            title = { Text(stringResource(R.string.settings_protected_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = stringResource(R.string.settings_protected_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    CriticalPackages.packages.sorted().forEach { packageName ->
                        Text(
                            text = packageName,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showProtected = false }) {
                    Text(stringResource(R.string.close))
                }
            },
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    description: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            content()
        }
    }
}

@Composable
private fun AboutRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
