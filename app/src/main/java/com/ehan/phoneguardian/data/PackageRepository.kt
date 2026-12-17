package com.ehan.phoneguardian.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

class PackageRepository(private val context: Context) {

    @Suppress("DEPRECATION")
    fun loadApps(disabledPackages: Set<String>): List<AppEntry> {
        val packageManager = context.packageManager
        return runCatching {
            packageManager.getInstalledPackages(0).mapNotNull { packageInfo ->
                val applicationInfo = packageInfo.applicationInfo ?: return@mapNotNull null
                val label = runCatching {
                    packageManager.getApplicationLabel(applicationInfo).toString()
                }.getOrDefault(packageInfo.packageName)
                val isSystem = (applicationInfo.flags and (
                    ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
                    )) != 0
                AppEntry(
                    packageName = packageInfo.packageName,
                    label = label,
                    isSystem = isSystem,
                    enabled = applicationInfo.enabled &&
                        packageInfo.packageName !in disabledPackages,
                    versionName = packageInfo.versionName,
                )
            }.sortedWith(
                compareByDescending<AppEntry> { !it.isSystem }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label },
            )
        }.getOrDefault(emptyList())
    }

    fun loadDisabledPackages(): Set<String> {
        if (!ShizukuShell.isReady()) return emptySet()
        val result = ShizukuShell.exec("pm list packages -d --user 0")
        if (!result.isSuccess) return emptySet()
        return result.output.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("package:") }
            .map { it.removePrefix("package:").trim() }
            .filter { it.isNotEmpty() }
            .toSet()
    }

    fun loadIcon(packageName: String, sizePx: Int = 128): ImageBitmap? = runCatching {
        context.packageManager.getApplicationIcon(packageName)
            .toBitmap(sizePx, sizePx)
            .asImageBitmap()
    }.getOrNull()

    fun hasLaunchIntent(packageName: String): Boolean = runCatching {
        context.packageManager.getLaunchIntentForPackage(packageName) != null
    }.getOrDefault(false)

    fun packageManager(): PackageManager = context.packageManager
}
