package com.ehan.phoneguardian.data

import android.content.Context

/**
 * Runs inside Shizuku's shell (uid 2000) process. Shizuku instantiates this
 * class reflectively, so both constructors must exist even though we do not
 * need the Context.
 */
class GuardianUserService : IGuardianService.Stub {
    @Suppress("unused")
    constructor()

    @Suppress("unused")
    constructor(context: Context)

    override fun destroy() {
        System.exit(0)
    }

    override fun exec(command: String): String {
        return runCatching {
            val process = ProcessBuilder("sh", "-c", command)
                .redirectErrorStream(true)
                .start()
            process.outputStream.close()
            val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
            val exitCode = process.waitFor()
            "$exitCode\n$output"
        }.getOrElse { throwable ->
            "-1\n${throwable.message ?: throwable.javaClass.simpleName}"
        }
    }
}
