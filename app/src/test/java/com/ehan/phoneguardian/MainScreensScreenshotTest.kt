package com.ehan.phoneguardian

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ehan.phoneguardian.data.ActionEntry
import com.ehan.phoneguardian.data.ActionType
import com.ehan.phoneguardian.data.AppEntry
import com.ehan.phoneguardian.data.GuardianSettings
import com.ehan.phoneguardian.data.GuardianUiState
import com.ehan.phoneguardian.data.ProcessInfo
import com.ehan.phoneguardian.data.SystemStats
import com.ehan.phoneguardian.ui.AppsScreen
import com.ehan.phoneguardian.ui.DashboardScreen
import com.ehan.phoneguardian.ui.LogScreen
import com.ehan.phoneguardian.ui.SettingsScreen
import com.ehan.phoneguardian.ui.theme.PhoneGuardianTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
class MainScreensScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val state = GuardianUiState(
        shizukuAvailable = true,
        shizukuGranted = true,
        stats = SystemStats(
            batteryPercent = 78,
            batteryTempC = 36.4f,
            charging = false,
            thermalStatus = 0,
            ramTotalBytes = 8L * 1024 * 1024 * 1024,
            ramAvailableBytes = 3L * 1024 * 1024 * 1024,
            swapTotalBytes = 2L * 1024 * 1024 * 1024,
            swapFreeBytes = 1536L * 1024 * 1024,
            cpuUsagePercent = 18,
            cpuCores = 8,
            uptimeMillis = 5 * 60 * 60 * 1000L,
            topProcesses = listOf(
                ProcessInfo(1234, "u0_a123", 12.5f, 412_000L, "com.example.notes"),
                ProcessInfo(5678, "system", 4.2f, 256_000L, "system_server"),
            ),
            updatedAt = 0L,
        ),
        apps = listOf(
            AppEntry(
                packageName = "com.example.notes",
                label = "Catatan",
                isSystem = false,
                enabled = true,
                versionName = "1.2.0",
            ),
            AppEntry(
                packageName = "com.example.games",
                label = "Game Demo",
                isSystem = false,
                enabled = false,
                versionName = "0.9.1",
            ),
            AppEntry(
                packageName = "com.android.nfc",
                label = "NFC",
                isSystem = true,
                enabled = false,
            ),
        ),
        actionLog = listOf(
            ActionEntry(
                id = "1",
                timestamp = 0L,
                type = ActionType.DISABLE,
                packageName = "com.example.games",
                label = "Game Demo",
                success = true,
                output = "",
            ),
            ActionEntry(
                id = "2",
                timestamp = 0L,
                type = ActionType.FORCE_STOP,
                packageName = "com.example.notes",
                label = "Catatan",
                success = true,
                output = "",
            ),
        ),
        settings = GuardianSettings(refreshSeconds = 5, tempWarningC = 43f),
    )

    @Test
    fun dashboard() {
        setScreen {
            DashboardScreen(state = state, onRequestPermission = {}, onOpenShizuku = {})
        }
    }

    @Test
    fun apps() {
        setScreen {
            AppsScreen(
                state = state,
                onForceStop = {},
                onDisable = {},
                onEnable = {},
            )
        }
    }

    @Test
    fun log() {
        setScreen {
            LogScreen(state = state, onRevert = {}, onRestoreAll = {}, onClear = {})
        }
    }

    @Test
    fun settings() {
        setScreen {
            SettingsScreen(
                state = state,
                onRefreshSecondsChange = {},
                onTempWarningChange = {},
                onOpenShizuku = {},
            )
        }
    }

    private fun setScreen(content: @androidx.compose.runtime.Composable () -> Unit) {
        composeRule.setContent {
            PhoneGuardianTheme(dynamicColor = false, content = content)
        }
        composeRule.onRoot().captureRoboImage()
    }
}
