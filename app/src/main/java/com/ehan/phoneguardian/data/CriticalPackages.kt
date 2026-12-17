package com.ehan.phoneguardian.data

/**
 * Packages that must never be force-stopped or disabled by this app.
 *
 * The list covers the shell itself, system UI, telephony, launchers, package
 * installers, permission controllers, core providers, and the tools this app
 * depends on (Shizuku and Termux). Re-enabling any package is always allowed.
 */
object CriticalPackages {
    val packages: Set<String> = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.incallui",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.android.shell",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.miui.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.providers.settings",
        "com.android.providers.media",
        "com.android.providers.contacts",
        "com.android.providers.telephony",
        "com.android.providers.downloads",
        "com.android.bluetooth",
        "com.android.nfc",
        "com.miui.securitycenter",
        "com.miui.permcenter",
        "com.lbe.security.miui",
        "com.miui.home",
        "com.android.launcher3",
        "com.termux",
        "moe.shizuku.privileged.api",
        "com.ehan.phoneguardian",
        "com.ehan.phoneguardian.debug",
    )

    fun isProtected(packageName: String): Boolean = packageName in packages
}
