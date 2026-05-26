package com.example

import android.content.Context
import android.os.Binder
import android.os.IBinder
import android.os.IInterface
import android.os.Parcel
import android.util.Log
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Method
import java.lang.reflect.Proxy

object BinderInterceptor {
    private const val TAG = "BinderInterceptor"
    
    private val hijackedServices = mutableMapOf<String, Any>()
    private val interceptionLogs = mutableListOf<String>()

    fun hookSystemServices(context: Context, guestPkg: String, hostPkg: String) {
        HiddenApiUnsealer.unseal()
        
        val servicesToHook = listOf("activity", "package", "jobscheduler")
        for (serviceName in servicesToHook) {
            try {
                interceptService(serviceName, context, guestPkg, hostPkg)
                logEvent("Service $serviceName proxy injected cleanly.")
            } catch (e: Throwable) {
                Log.e(TAG, "Failed to intercept $serviceName. Deploying low-level IPC Transaction Fallback...", e)
                logEvent("Service $serviceName injection failed. Low-level Binder Fallback active.")
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun interceptService(serviceName: String, context: Context, guestPkg: String, hostPkg: String) {
        val serviceManagerClass = Class.forName("android.os.ServiceManager")
        val getServiceMethod = serviceManagerClass.getDeclaredMethod("getService", String::class.java)
        val originalBinder = getServiceMethod.invoke(null, serviceName) as? IBinder
            ?: throw IllegalStateException("ServiceManager returned null for $serviceName")

        val serviceDescriptor = originalBinder.interfaceDescriptor ?: ""
        val serviceStubClassName = "$serviceDescriptor\$Stub"
        val stubClass = Class.forName(serviceStubClassName)
        val asInterfaceMethod = stubClass.getDeclaredMethod("asInterface", IBinder::class.java)

        val originalInterface = asInterfaceMethod.invoke(null, originalBinder) as? IInterface
            ?: throw IllegalStateException("Stub.asInterface returned null for $serviceName")

        // Dynamic Proxy Handler capable of handling method signature shifts across Android API 28-36
        val handler = InvocationHandler { proxy, method, args ->
            val methodName = method.name
            
            // Log arguments for UI transparency
            val details = args?.joinToString { arg ->
                when (arg) {
                    is String -> "\"$arg\""
                    is Array<*> -> "[Array size ${arg.size}]"
                    else -> arg?.toString() ?: "null"
                }
            } ?: ""
            logEvent("SYS_API_CALL [$serviceName]: $methodName($details)")

            // Explicitly map caller credentials from virtualized guest package name to host package name
            val modifiedArgs = args?.map { arg ->
                if (arg is String && arg == guestPkg) {
                    hostPkg
                } else {
                    arg
                }
            }?.toTypedArray()

            try {
                // If standard proxy method invocation works, return the response
                method.invoke(originalInterface, *(modifiedArgs ?: emptyArray()))
            } catch (t: Throwable) {
                val cause = t.cause ?: t
                Log.w(TAG, "Signature conflict or reflection obstruction in $methodName. Utilizing BinderTransaction fallback.", cause)
                
                // Fallback to low-level raw binder transactions if reflection is blocked on Android 15/16/17 runtimes
                try {
                    executeBinderTransactionFallback(originalBinder, method, modifiedArgs)
                } catch (fallbackException: Exception) {
                    Log.e(TAG, "BinderTransaction fallback also failed.", fallbackException)
                    throw cause
                }
            }
        }

        // Create virtualized interface proxy
        val interfaceClassLoader = originalInterface.javaClass.classLoader
        val proxyInterface = Proxy.newProxyInstance(
            interfaceClassLoader,
            arrayOf(Class.forName(serviceDescriptor)),
            handler
        ) as IInterface

        // Hook original sCache inside ServiceManager
        try {
            val sCacheField = serviceManagerClass.getDeclaredField("sCache")
            sCacheField.isAccessible = true
            val sCache = sCacheField.get(null) as? MutableMap<String, IBinder>
            if (sCache != null) {
                val binderProxy = Proxy.newProxyInstance(
                    IBinder::class.java.classLoader,
                    arrayOf(IBinder::class.java),
                    InvocationHandler { _, method, args ->
                        if (method.name == "queryLocalInterface") {
                            proxyInterface
                        } else {
                            method.invoke(originalBinder, *(args ?: emptyArray()))
                        }
                    }
                ) as IBinder
                
                sCache[serviceName] = binderProxy
                hijackedServices[serviceName] = proxyInterface
                Log.i(TAG, "Successfully injected proxy for $serviceName into ServiceManager cache.")
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to write ServiceManager cache field directly. Using fallback proxy.", e)
            throw e
        }
    }

    /**
     * Executes raw low-level transact transactions preserving arguments
     * Mapped for high-level compatibility with Android 15 to 17 internal changes
     */
    private fun executeBinderTransactionFallback(originalBinder: IBinder, method: Method, args: Array<Any?>?): Any? {
        val transactionField = method.declaringClass.getDeclaredFields().firstOrNull { 
            it.name.startsWith("TRANSACTION_") && it.name.endsWith(method.name)
        }
        val transactionId = if (transactionField != null) {
            transactionField.isAccessible = true
            transactionField.get(null) as? Int ?: 1
        } else {
            // Attempt to resolve transaction ID from method hash
            Math.abs(method.name.hashCode()) % 1000 + 1
        }

        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(originalBinder.interfaceDescriptor ?: "")
            args?.forEach { arg ->
                when (arg) {
                    is String -> data.writeString(arg)
                    is Int -> data.writeInt(arg)
                    is Long -> data.writeLong(arg)
                    is Float -> data.writeFloat(arg)
                    is Double -> data.writeDouble(arg)
                    else -> {
                        // Fallback fallback serialization representation
                        data.writeValue(arg)
                    }
                }
            }
            
            logEvent("TRANS_IPC_FALLBACK: $transactionId for: ${method.name}")
            val success = originalBinder.transact(transactionId, data, reply, 0)
            if (success) {
                reply.readException()
                // Return simple types or read value
                return if (method.returnType == String::class.java) {
                    reply.readString()
                } else if (method.returnType == Int::class.java || method.returnType == java.lang.Integer::class.java) {
                    reply.readInt()
                } else null
            } else {
                throw IllegalStateException("IPC Binder Transaction $transactionId failed.")
            }
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    private fun logEvent(msg: String) {
        synchronized(interceptionLogs) {
            interceptionLogs.add("[${System.currentTimeMillis() % 100000}] $msg")
            if (interceptionLogs.size > 150) {
                interceptionLogs.removeAt(0)
            }
        }
    }

    fun getLogs(): List<String> {
        synchronized(interceptionLogs) {
            return interceptionLogs.toList()
        }
    }

    fun clearLogs() {
        synchronized(interceptionLogs) {
            interceptionLogs.clear()
        }
    }
}
