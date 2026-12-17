package com.ehan.phoneguardian.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ehan.phoneguardian.R
import com.ehan.phoneguardian.data.ActionEntry
import com.ehan.phoneguardian.data.ActionType
import com.ehan.phoneguardian.data.GuardianUiState
import com.ehan.phoneguardian.data.disabledByGuardian

@Composable
fun LogScreen(
    state: GuardianUiState,
    onRevert: (ActionEntry) -> Unit,
    onRestoreAll: () -> Unit,
    onClear: () -> Unit,
) {
    var showRestoreDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var revertTarget by remember { mutableStateOf<ActionEntry?>(null) }
    val restorable = remember(state.actionLog) { state.actionLog.disabledByGuardian() }

    Column(Modifier.fillMaxSize()) {
        Card(Modifier.padding(16.dp)) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.log_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.log_count, state.actionLog.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (state.restoringAll) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showRestoreDialog = true },
                        enabled = restorable.isNotEmpty() && !state.restoringAll,
                    ) {
                        Text(stringResource(R.string.log_restore_all, restorable.size))
                    }
                    OutlinedButton(
                        onClick = { showClearDialog = true },
                        enabled = state.actionLog.isNotEmpty() && !state.restoringAll,
                    ) {
                        Text(stringResource(R.string.log_clear))
                    }
                }
            }
        }

        if (state.actionLog.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.log_empty),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.actionLog, key = { it.id }) { entry ->
                    LogRow(
                        entry = entry,
                        busy = state.busyPackage == entry.packageName,
                        onRevert = { revertTarget = entry },
                    )
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }

    if (showRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text(stringResource(R.string.log_confirm_restore_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.log_confirm_restore_desc,
                        restorable.size,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRestoreDialog = false
                        onRestoreAll()
                    },
                ) {
                    Text(stringResource(R.string.confirm_yes))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.log_confirm_clear_title)) },
            text = { Text(stringResource(R.string.log_confirm_clear_desc)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClear()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(stringResource(R.string.confirm_yes))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    revertTarget?.let { entry ->
        AlertDialog(
            onDismissRequest = { revertTarget = null },
            title = { Text(stringResource(R.string.log_confirm_revert_title)) },
            text = {
                Text(stringResource(R.string.log_confirm_revert_desc, entry.label))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        revertTarget = null
                        onRevert(entry)
                    },
                ) {
                    Text(stringResource(R.string.confirm_yes))
                }
            },
            dismissButton = {
                TextButton(onClick = { revertTarget = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun LogRow(
    entry: ActionEntry,
    busy: Boolean,
    onRevert: () -> Unit,
) {
    val accent = when (entry.type) {
        ActionType.FORCE_STOP -> MaterialTheme.colorScheme.tertiary
        ActionType.DISABLE -> MaterialTheme.colorScheme.error
        ActionType.ENABLE -> MaterialTheme.colorScheme.primary
    }
    val icon = when (entry.type) {
        ActionType.FORCE_STOP -> Icons.Default.Warning
        ActionType.DISABLE -> Icons.Default.Lock
        ActionType.ENABLE -> Icons.Default.CheckCircle
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = actionLabel(entry.type),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = entry.label,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = entry.packageName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    StatusPill(
                        text = if (entry.success) {
                            stringResource(R.string.log_success)
                        } else {
                            stringResource(R.string.log_failed)
                        },
                        color = if (entry.success) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                    if (entry.reverted) {
                        Spacer(Modifier.height(4.dp))
                        StatusPill(
                            text = stringResource(R.string.log_reverted),
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }

            Text(
                text = formatTimestamp(entry.timestamp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!entry.success && entry.output.isNotBlank()) {
                Text(
                    text = entry.output,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (entry.success && !entry.reverted) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    TextButton(
                        onClick = onRevert,
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                    ) {
                        Text(
                            stringResource(
                                if (entry.type == ActionType.FORCE_STOP) {
                                    R.string.log_force_stop_revert
                                } else {
                                    R.string.action_revert
                                },
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun actionLabel(type: ActionType): String = stringResource(
    when (type) {
        ActionType.FORCE_STOP -> R.string.action_force_stop
        ActionType.DISABLE -> R.string.action_disable
        ActionType.ENABLE -> R.string.action_enable
    },
)
