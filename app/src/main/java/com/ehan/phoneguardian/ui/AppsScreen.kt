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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ehan.phoneguardian.R
import com.ehan.phoneguardian.data.ActionType
import com.ehan.phoneguardian.data.AppEntry
import com.ehan.phoneguardian.data.GuardianUiState

private enum class AppFilter(val labelRes: Int) {
    ALL(R.string.filter_all),
    USER(R.string.filter_user),
    SYSTEM(R.string.filter_system),
    DISABLED(R.string.filter_disabled),
}

private data class PendingAction(
    val app: AppEntry,
    val type: ActionType,
)

@Composable
fun AppsScreen(
    state: GuardianUiState,
    onForceStop: (AppEntry) -> Unit,
    onDisable: (AppEntry) -> Unit,
    onEnable: (AppEntry) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filterName by rememberSaveable { mutableStateOf(AppFilter.ALL.name) }
    var pending by remember { mutableStateOf<PendingAction?>(null) }

    val filter = AppFilter.valueOf(filterName)
    val filtered = remember(state.apps, query, filter) {
        state.apps.filter { app ->
            val matchesQuery = query.isBlank() ||
                app.label.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true)
            val matchesFilter = when (filter) {
                AppFilter.ALL -> true
                AppFilter.USER -> !app.isSystem
                AppFilter.SYSTEM -> app.isSystem
                AppFilter.DISABLED -> !app.enabled
            }
            matchesQuery && matchesFilter
        }
    }

    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                placeholder = { Text(stringResource(R.string.search_apps)) },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null)
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                Icons.Default.Clear,
                                contentDescription = stringResource(R.string.clear_search),
                            )
                        }
                    }
                } else {
                    null
                },
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AppFilter.entries) { item ->
                    FilterChip(
                        selected = filter == item,
                        onClick = { filterName = item.name },
                        label = { Text(stringResource(item.labelRes)) },
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.apps_count, filtered.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                if (state.appsLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                }
            }

            if (!state.shizukuGranted) {
                Text(
                    text = stringResource(R.string.apps_need_shizuku),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }

        when {
            state.appsLoading && state.apps.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            filtered.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.apps_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        AppRow(
                            app = app,
                            busy = state.busyPackage == app.packageName,
                            onAction = { type -> pending = PendingAction(app, type) },
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                        )
                    }
                    item { Spacer(Modifier.height(12.dp)) }
                }
            }
        }
    }

    pending?.let { action ->
        val app = action.app
        val type = action.type
        val title = when (type) {
            ActionType.FORCE_STOP -> stringResource(R.string.confirm_force_stop_title)
            ActionType.DISABLE -> stringResource(R.string.confirm_disable_title)
            ActionType.ENABLE -> stringResource(R.string.confirm_enable_title)
        }
        val description = when (type) {
            ActionType.FORCE_STOP -> stringResource(
                R.string.confirm_force_stop_desc,
                app.label,
                app.packageName,
            )

            ActionType.DISABLE -> stringResource(
                R.string.confirm_disable_desc,
                app.label,
                app.packageName,
            )

            ActionType.ENABLE -> stringResource(
                R.string.confirm_enable_desc,
                app.label,
                app.packageName,
            )
        }
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(title) },
            text = { Text(description) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pending = null
                        when (type) {
                            ActionType.FORCE_STOP -> onForceStop(app)
                            ActionType.DISABLE -> onDisable(app)
                            ActionType.ENABLE -> onEnable(app)
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = if (type == ActionType.ENABLE) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    ),
                ) {
                    Text(stringResource(R.string.confirm_yes))
                }
            },
            dismissButton = {
                TextButton(onClick = { pending = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun AppRow(
    app: AppEntry,
    busy: Boolean,
    onAction: (ActionType) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(app.packageName)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = app.label,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = app.packageName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            StatusPill(
                text = if (app.enabled) {
                    stringResource(R.string.app_active)
                } else {
                    stringResource(R.string.app_disabled)
                },
                color = if (app.enabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
        }

        when {
            busy -> CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.dp,
            )

            app.isProtected && app.enabled -> Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = stringResource(R.string.app_protected_desc),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            else -> Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.action_more),
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                ) {
                    if (!app.isProtected && app.enabled) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_force_stop)) },
                            onClick = {
                                menuOpen = false
                                onAction(ActionType.FORCE_STOP)
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    if (app.enabled) R.string.action_disable else R.string.action_enable,
                                ),
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onAction(
                                if (app.enabled) ActionType.DISABLE else ActionType.ENABLE,
                            )
                        },
                    )
                }
            }
        }
    }
}
