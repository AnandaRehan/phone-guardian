package com.ehan.phoneguardian.data

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.ehan.phoneguardian.BuildConfig
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import rikka.shizuku.Shizuku

/**
 * Thin wrapper around a Shizuku user service that runs shell commands as
 * uid 2000. All calls block, so callers must invoke [exec] off the main thread.
 */
object ShizukuShell {
    private const val BIND_TIMEOUT_MS = 15_000L

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var service: IGuardianService? = null

    private var serviceArgs: Shizuku.UserServiceArgs? = null
    private var connectingLatch: CountDownLatch? = null
    private val lock = Any()

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            synchronized(lock) {
                service = IGuardianService.Stub.asInterface(binder)
                connectingLatch?.countDown()
                connectingLatch = null
            }
        }

        override fun onServiceDisconnected(name: ComponentName) {
            synchronized(lock) {
                service = null
                connectingLatch?.countDown()
                connectingLatch = null
            }
        }
    }

    fun init(context: Context) {
        if (appContext != null) return
        synchronized(lock) {
            if (appContext != null) return
            appContext = context.applicationContext
            runCatching {
                Shizuku.addBinderDeadListener {
                    synchronized(lock) {
                        service = null
                        connectingLatch?.countDown()
                        connectingLatch = null
                    }
                }
            }
        }
    }

    fun isAvailable(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun hasPermission(): Boolean = isAvailable() && runCatching {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun isReady(): Boolean = isAvailable() && hasPermission()

    fun exec(command: String): ShellResult {
        if (!isReady()) {
            return ShellResult(exitCode = -1, output = "Shizuku belum siap")
        }

        var attempt = 0
        while (attempt < 2) {
            val current = ensureService()
                ?: return ShellResult(exitCode = -1, output = "Layanan shell Shizuku belum terhubung")
            val result = runCatching {
                parseResult(current.exec(command))
            }
            if (result.isSuccess) {
                return result.getOrThrow()
            }
            synchronized(lock) {
                if (service === current) service = null
            }
            attempt++
            if (attempt >= 2) {
                val throwable = result.exceptionOrNull()
                return ShellResult(
                    exitCode = -1,
                    output = throwable?.message ?: throwable?.javaClass?.simpleName ?: "Gagal menjalankan perintah",
                )
            }
        }
        return ShellResult(exitCode = -1, output = "Gagal menjalankan perintah")
    }

    private fun ensureService(): IGuardianService? {
        service?.let { return it }

        val latch: CountDownLatch
        synchronized(lock) {
            service?.let { return it }
            if (!isReady()) return null

            val existing = connectingLatch
            if (existing != null) {
                latch = existing
            } else {
                val context = appContext ?: return null
                val newLatch = CountDownLatch(1)
                connectingLatch = newLatch
                latch = newLatch
                val args = serviceArgs ?: createArgs(context).also { serviceArgs = it }
                val bound = runCatching { Shizuku.bindUserService(args, connection) }
                if (bound.isFailure) {
                    connectingLatch = null
                    newLatch.countDown()
                    return null
                }
            }
        }

        latch.await(BIND_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        synchronized(lock) {
            if (service == null && connectingLatch === latch) {
                connectingLatch = null
            }
            return service
        }
    }

    private fun createArgs(context: Context): Shizuku.UserServiceArgs {
        val component = ComponentName(context.packageName, GuardianUserService::class.java.name)
        return Shizuku.UserServiceArgs(component)
            .daemon(false)
            .processNameSuffix("guardian")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private fun parseResult(raw: String): ShellResult {
        val separator = raw.indexOf('\n')
        if (separator < 0) {
            return ShellResult(
                exitCode = raw.trim().toIntOrNull() ?: -1,
                output = "",
            )
        }
        val exitCode = raw.substring(0, separator).trim().toIntOrNull() ?: -1
        return ShellResult(exitCode = exitCode, output = raw.substring(separator + 1).trim())
    }
}
