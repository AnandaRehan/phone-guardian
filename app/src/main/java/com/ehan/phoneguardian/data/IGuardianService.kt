package com.ehan.phoneguardian.data

import android.os.Binder
import android.os.IBinder
import android.os.IInterface
import android.os.Parcel
import android.os.RemoteException

/**
 * Binder contract between the app and [GuardianUserService].
 *
 * Written by hand instead of AIDL so the build does not need the AIDL compiler.
 */
interface IGuardianService : IInterface {
    @Throws(RemoteException::class)
    fun exec(command: String): String

    @Throws(RemoteException::class)
    fun destroy()

    abstract class Stub : Binder(), IGuardianService {
        override fun asBinder(): IBinder = this

        override fun getInterfaceDescriptor(): String = DESCRIPTOR

        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            return when (code) {
                TRANSACTION_EXEC -> {
                    data.enforceInterface(DESCRIPTOR)
                    val command = data.readString().orEmpty()
                    val result = exec(command)
                    reply?.writeNoException()
                    reply?.writeString(result)
                    true
                }

                TRANSACTION_DESTROY -> {
                    destroy()
                    true
                }

                else -> super.onTransact(code, data, reply, flags)
            }
        }

        companion object {
            const val DESCRIPTOR = "com.ehan.phoneguardian.data.IGuardianService"

            // AIDL transaction ids start at FIRST_CALL_TRANSACTION (1). Shizuku
            // sends 16777115 for destroy, which AIDL expresses as 16777114.
            const val TRANSACTION_EXEC = FIRST_CALL_TRANSACTION
            const val TRANSACTION_DESTROY = 16777115

            fun asInterface(binder: IBinder): IGuardianService {
                val local = binder.queryLocalInterface(DESCRIPTOR)
                return if (local is IGuardianService) local else Proxy(binder)
            }
        }
    }

    private class Proxy(private val remote: IBinder) : IGuardianService {
        override fun asBinder(): IBinder = remote

        override fun exec(command: String): String {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            try {
                data.writeInterfaceToken(Stub.DESCRIPTOR)
                data.writeString(command)
                if (!remote.transact(Stub.TRANSACTION_EXEC, data, reply, 0)) {
                    throw RemoteException("Transaksi exec ditolak")
                }
                reply.readException()
                return reply.readString().orEmpty()
            } finally {
                data.recycle()
                reply.recycle()
            }
        }

        override fun destroy() {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            try {
                data.writeInterfaceToken(Stub.DESCRIPTOR)
                remote.transact(Stub.TRANSACTION_DESTROY, data, reply, IBinder.FLAG_ONEWAY)
            } finally {
                data.recycle()
                reply.recycle()
            }
        }
    }
}
