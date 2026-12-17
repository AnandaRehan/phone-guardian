package com.ehan.phoneguardian

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ehan.phoneguardian.data.ActionEntry
import com.ehan.phoneguardian.data.ActionLogRepository
import com.ehan.phoneguardian.data.ActionType
import com.ehan.phoneguardian.data.AppEntry
import com.ehan.phoneguardian.data.CriticalPackages
import com.ehan.phoneguardian.data.GuardianUiState
import com.ehan.phoneguardian.data.PackageRepository
import com.ehan.phoneguardian.data.SettingsRepository
import com.ehan.phoneguardian.data.ShellResult
import com.ehan.phoneguardian.data.ShizukuShell
import com.ehan.phoneguardian.data.SystemMonitor
import com.ehan.phoneguardian.data.disabledByGuardian
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

class GuardianViewModel(application: Application) : AndroidViewModel(application) {

    private val packageRepository = PackageRepository(application)
    private val logRepository = ActionLogRepository(application)
    private val settingsRepository = SettingsRepository(application)
    private val systemMonitor = SystemMonitor(application)

    private val initialSettings = settingsRepository.load()
    private val _state = MutableStateFlow(
        GuardianUiState(
            actionLog = logRepository.load(),
            settings = initialSettings,
        ),
    )
    val state = _state.asStateFlow()

    private var refreshJob: Job? = null
    private var appsJob: Job? = null
    private val messageCounter = AtomicLong(0L)

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        updateShizukuState()
        refreshStats()
        refreshApps()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        updateShizukuState()
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == SHIZUKU_REQUEST_CODE) {
            val context = getApplication<Application>()
            val granted = grantResult == PackageManager.PERMISSION_GRANTED
            updateShizukuState()
            if (granted) {
                showMessage(context.getString(R.string.shizuku_permission_granted))
                refreshStats()
                refreshApps()
            } else {
                showMessage(context.getString(R.string.shizuku_permission_denied), error = true)
            }
        }
    }

    init {
        ShizukuShell.init(application)
        runCatching { Shizuku.addBinderReceivedListenerSticky(binderReceivedListener) }
        runCatching { Shizuku.addBinderDeadListener(binderDeadListener) }
        runCatching { Shizuku.addRequestPermissionResultListener(permissionResultListener) }
        updateShizukuState()
        startRefreshLoop()
        refreshApps()
    }

    override fun onCleared() {
        refreshJob?.cancel()
        appsJob?.cancel()
        runCatching { Shizuku.removeBinderReceivedListener(binderReceivedListener) }
        runCatching { Shizuku.removeBinderDeadListener(binderDeadListener) }
        runCatching { Shizuku.removeRequestPermissionResultListener(permissionResultListener) }
        super.onCleared()
    }

    fun refreshStats() {
        viewModelScope.launch {
            if (_state.value.statsLoading) return@launch
            _state.update { it.copy(statsLoading = true) }
            val stats = withContext(Dispatchers.IO) {
                runCatching { systemMonitor.snapshot() }.getOrNull()
            }
            _state.update { current ->
                current.copy(
                    stats = stats ?: current.stats,
                    statsLoading = false,
                )
            }
        }
    }

    fun refreshApps() {
        appsJob?.cancel()
        appsJob = viewModelScope.launch {
            _state.update { it.copy(appsLoading = true) }
            val apps = withContext(Dispatchers.IO) {
                runCatching {
                    val disabledPackages = packageRepository.loadDisabledPackages()
                    packageRepository.loadApps(disabledPackages)
                }.getOrDefault(emptyList())
            }
            _state.update { it.copy(apps = apps, appsLoading = false) }
        }
    }

    fun requestShizukuPermission() {
        val context = getApplication<Application>()
        if (!_state.value.shizukuAvailable) {
            showMessage(context.getString(R.string.shizuku_not_running), error = true)
            return
        }
        runCatching { Shizuku.requestPermission(SHIZUKU_REQUEST_CODE) }
            .onFailure { throwable ->
                showMessage(
                    context.getString(
                        R.string.shizuku_permission_failed,
                        throwable.message ?: throwable.javaClass.simpleName,
                    ),
                    error = true,
                )
            }
    }

    fun openShizuku() {
        val context = getApplication<Application>()
        val intent = runCatching {
            context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
        }.getOrNull()
        if (intent == null) {
            showMessage(context.getString(R.string.shizuku_app_missing), error = true)
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .onFailure {
                showMessage(context.getString(R.string.shizuku_app_missing), error = true)
            }
    }

    fun forceStop(app: AppEntry) = performAction(app, ActionType.FORCE_STOP)

    fun disableApp(app: AppEntry) = performAction(app, ActionType.DISABLE)

    fun enableApp(app: AppEntry) = performAction(app, ActionType.ENABLE)

    private fun performAction(app: AppEntry, type: ActionType) {
        val context = getApplication<Application>()
        if (type != ActionType.ENABLE && app.isProtected) {
            showMessage(
                context.getString(R.string.action_protected_error, app.label),
                error = true,
            )
            return
        }
        if (!ShizukuShell.isReady()) {
            showMessage(context.getString(R.string.shizuku_not_ready), error = true)
            return
        }
        if (!PACKAGE_NAME_REGEX.matches(app.packageName)) {
            showMessage(context.getString(R.string.package_invalid), error = true)
            return
        }
        if (_state.value.busyPackage != null) {
            showMessage(context.getString(R.string.action_busy), error = true)
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(busyPackage = app.packageName) }
            val result = withContext(Dispatchers.IO) {
                ShizukuShell.exec(commandFor(type, app.packageName))
            }
            val success = isSuccess(result)
            val entry = ActionEntry(
                id = UUID.randomUUID().toString(),
                timestamp = System.currentTimeMillis(),
                type = type,
                packageName = app.packageName,
                label = app.label,
                success = success,
                output = result.output.take(MAX_OUTPUT_LENGTH),
            )
            val log = withContext(Dispatchers.IO) { logRepository.append(entry) }
            _state.update { it.copy(actionLog = log, busyPackage = null) }
            showMessage(
                if (success) {
                    context.getString(successMessageResource(type), app.label)
                } else {
                    context.getString(R.string.action_failed, failureText(context, result))
                },
                error = !success,
            )
            refreshApps()
        }
    }

    fun revert(entry: ActionEntry) {
        val context = getApplication<Application>()
        if (!entry.success || entry.reverted) return
        if (entry.type == ActionType.ENABLE && CriticalPackages.isProtected(entry.packageName)) {
            showMessage(
                context.getString(R.string.action_protected_error, entry.label),
                error = true,
            )
            return
        }
        if (!ShizukuShell.isReady()) {
            showMessage(context.getString(R.string.shizuku_not_ready), error = true)
            return
        }
        if (!PACKAGE_NAME_REGEX.matches(entry.packageName)) {
            showMessage(context.getString(R.string.package_invalid), error = true)
            return
        }
        if (_state.value.busyPackage != null) {
            showMessage(context.getString(R.string.action_busy), error = true)
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(busyPackage = entry.packageName) }
            val command = when (entry.type) {
                ActionType.DISABLE -> "pm enable --user 0 ${entry.packageName}"
                ActionType.ENABLE -> "pm disable-user --user 0 ${entry.packageName}"
                ActionType.FORCE_STOP ->
                    "monkey -p ${entry.packageName} -c android.intent.category.LAUNCHER 1"
            }
            val result = withContext(Dispatchers.IO) { ShizukuShell.exec(command) }
            val success = isSuccess(result)
            val log = withContext(Dispatchers.IO) {
                if (success) logRepository.markReverted(entry.id) else logRepository.load()
            }
            _state.update { it.copy(actionLog = log, busyPackage = null) }
            showMessage(
                if (success) {
                    context.getString(R.string.log_revert_success)
                } else {
                    context.getString(R.string.log_revert_failed, failureText(context, result))
                },
                error = !success,
            )
            refreshApps()
        }
    }

    fun restoreAll() {
        val context = getApplication<Application>()
        if (!ShizukuShell.isReady()) {
            showMessage(context.getString(R.string.shizuku_not_ready), error = true)
            return
        }
        val targets = _state.value.actionLog.disabledByGuardian()
        if (targets.isEmpty()) {
            showMessage(context.getString(R.string.log_restore_empty))
            return
        }
        if (_state.value.restoringAll) return

        viewModelScope.launch {
            _state.update { it.copy(restoringAll = true) }
            var successCount = 0
            var failureCount = 0
            val restoredPackages = mutableSetOf<String>()

            for ((packageName, label) in targets) {
                val result = withContext(Dispatchers.IO) {
                    ShizukuShell.exec("pm enable --user 0 $packageName")
                }
                val success = isSuccess(result)
                if (success) {
                    successCount++
                    restoredPackages.add(packageName)
                } else {
                    failureCount++
                }
                val entry = ActionEntry(
                    id = UUID.randomUUID().toString(),
                    timestamp = System.currentTimeMillis(),
                    type = ActionType.ENABLE,
                    packageName = packageName,
                    label = label,
                    success = success,
                    output = result.output.take(MAX_OUTPUT_LENGTH),
                )
                withContext(Dispatchers.IO) { logRepository.append(entry) }
            }

            val log = withContext(Dispatchers.IO) {
                if (restoredPackages.isNotEmpty()) {
                    logRepository.markRevertedForPackages(restoredPackages)
                } else {
                    logRepository.load()
                }
            }
            _state.update { it.copy(actionLog = log, restoringAll = false) }
            showMessage(
                if (failureCount == 0) {
                    context.getString(R.string.log_restore_success, successCount)
                } else {
                    context.getString(
                        R.string.log_restore_partial,
                        successCount,
                        failureCount,
                    )
                },
                error = failureCount > 0,
            )
            refreshApps()
        }
    }

    fun clearLog() {
        val context = getApplication<Application>()
        viewModelScope.launch {
            val log = withContext(Dispatchers.IO) { logRepository.clear() }
            _state.update { it.copy(actionLog = log) }
            showMessage(context.getString(R.string.log_cleared))
        }
    }

    fun updateRefreshSeconds(seconds: Int) {
        val settings = _state.value.settings.copy(refreshSeconds = seconds.coerceIn(2, 30))
        settingsRepository.save(settings)
        _state.update { it.copy(settings = settings) }
        startRefreshLoop()
    }

    fun updateTempWarning(celsius: Float) {
        val settings = _state.value.settings.copy(tempWarningC = celsius)
        settingsRepository.save(settings)
        _state.update { it.copy(settings = settings) }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }

    private fun startRefreshLoop() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            while (isActive) {
                refreshStats()
                val seconds = _state.value.settings.refreshSeconds.coerceIn(2, 30)
                delay(seconds * 1_000L)
            }
        }
    }

    private fun updateShizukuState() {
        val available = ShizukuShell.isAvailable()
        val granted = available && ShizukuShell.hasPermission()
        _state.update { it.copy(shizukuAvailable = available, shizukuGranted = granted) }
    }

    private fun commandFor(type: ActionType, packageName: String): String = when (type) {
        ActionType.FORCE_STOP -> "am force-stop $packageName"
        ActionType.DISABLE -> "pm disable-user --user 0 $packageName"
        ActionType.ENABLE -> "pm enable --user 0 $packageName"
    }

    private fun successMessageResource(type: ActionType): Int = when (type) {
        ActionType.FORCE_STOP -> R.string.action_success_stop
        ActionType.DISABLE -> R.string.action_success_disable
        ActionType.ENABLE -> R.string.action_success_enable
    }

    private fun isSuccess(result: ShellResult): Boolean {
        if (result.exitCode != 0) return false
        val output = result.output.lowercase(Locale.ROOT)
        return !output.contains("error") &&
            !output.contains("exception") &&
            !output.contains("failure") &&
            !output.contains("unknown package") &&
            !output.contains("aborted") &&
            !output.contains("no activities found")
    }

    private fun failureText(context: Context, result: ShellResult): String {
        val line = result.output.lineSequence().firstOrNull { it.isNotBlank() }
        return line?.take(MAX_OUTPUT_LENGTH)
            ?: context.getString(R.string.action_failed_code, result.exitCode)
    }

    private fun showMessage(text: String, error: Boolean = false) {
        val messageId = messageCounter.incrementAndGet()
        _state.update {
            it.copy(
                message = text,
                messageId = messageId,
                messageIsError = error,
            )
        }
    }

    private companion object {
        const val SHIZUKU_REQUEST_CODE = 1001
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val MAX_OUTPUT_LENGTH = 600
        val PACKAGE_NAME_REGEX = Regex("^[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+$")
    }
}
