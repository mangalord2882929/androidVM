package com.example

import android.os.Handler
import android.os.Message
import android.util.Log
import java.lang.reflect.Field

object ActivityThreadHook {
    private const val TAG = "ActivityThreadHook"
    private val activityInterceptionLogs = mutableListOf<String>()

    private const val LAUNCH_ACTIVITY = 100
    private const val EXECUTE_TRANSACTION = 159

    fun setupActivityHook(guestPkg: String, stubActivityClassName: String) {
        HiddenApiUnsealer.unseal()
        
        try {
            val activityThreadClass = Class.forName("android.app.ActivityThread")
            val currentActivityThreadMethod = activityThreadClass.getDeclaredMethod("currentActivityThread")
            currentActivityThreadMethod.isAccessible = true
            val activityThreadInstance = currentActivityThreadMethod.invoke(null)
                ?: throw IllegalStateException("Failed to retrieve current ActivityThread instance.")

            // Locate standard internal 'mH' field (the execution master handler of Android's system components)
            val mHField = activityThreadClass.getDeclaredField("mH")
            mHField.isAccessible = true
            val handlerInstance = mHField.get(activityThreadInstance) as? Handler
                ?: throw IllegalStateException("mH Handler field could not be fetched.")

            // Intercept Callback sequence to hook component execution
            val mCallbackField = Handler::class.java.getDeclaredField("mCallback")
            mCallbackField.isAccessible = true
            
            val originalCallback = mCallbackField.get(handlerInstance) as? Handler.Callback

            val customCallback = Handler.Callback { msg ->
                try {
                    when (msg.what) {
                        LAUNCH_ACTIVITY -> {
                            // Android 9 Lifecycle Launch Hooks
                            interceptLaunchActivityMsg(msg, guestPkg, stubActivityClassName)
                        }
                        EXECUTE_TRANSACTION -> {
                            // Android 10 to Android 17 Transaction-driven component execution
                            interceptExecuteTransactionMsg(msg, guestPkg, stubActivityClassName)
                        }
                    }
                } catch (e: Throwable) {
                    Log.e(TAG, "Lifecycle intercept loop crashed.", e)
                }

                // Forward processing back to original lifecycle chain
                originalCallback?.handleMessage(msg) ?: false
            }

            mCallbackField.set(handlerInstance, customCallback)
            logActivityEvent("ActivityThread Lifecycle interceptor injected successfully.")
            Log.i(TAG, "ActivityThread mH handler successfully wrapped in custom transaction filter.")
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to mount ActivityThread Lifecycle Interceptor hook: ${e.message}", e)
            logActivityEvent("Lifecycle Interactor installation failed: ${e.message}")
        }
    }

    private fun interceptLaunchActivityMsg(msg: Message, guestPkg: String, stubClass: String) {
        try {
            val obj = msg.obj ?: return
            val intentField = obj.javaClass.getDeclaredField("intent")
            intentField.isAccessible = true
            val intent = intentField.get(obj) as? android.content.Intent ?: return

            val cmp = intent.component
            if (cmp != null && cmp.packageName == guestPkg) {
                logActivityEvent("LAUNCH_ACTIVITY [Android 9]: Mapped guest target activity ${cmp.className} to host stub activity.")
                // Set component swap dynamically right before platform instantiation
                intent.setClassName(cmp.packageName, stubClass)
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Error processing LAUNCH_ACTIVITY frame.", e)
        }
    }

    private fun interceptExecuteTransactionMsg(msg: Message, guestPkg: String, stubClass: String) {
        try {
            val transaction = msg.obj ?: return
            // Get transaction callback items from ClientTransaction
            val callbacksField = transaction.javaClass.getDeclaredField("mActivityCallbacks")
            callbacksField.isAccessible = true
            val callbacks = callbacksField.get(transaction) as? List<*> ?: return

            for (item in callbacks) {
                if (item != null && item.javaClass.name.contains("LaunchActivityItem")) {
                    val mIntentField = item.javaClass.getDeclaredField("mIntent")
                    mIntentField.isAccessible = true
                    val intent = mIntentField.get(item) as? android.content.Intent

                    if (intent != null) {
                        val cmp = intent.component
                        if (cmp != null && cmp.packageName == guestPkg) {
                            logActivityEvent("EXECUTE_TRANSACTION [Android 10-17]: Component ${cmp.className} successfully targeted and swapped.")
                            
                            // Swap target component class with the pre-registered host stub Class
                            intent.setClassName(intent.component?.packageName ?: guestPkg, stubClass)
                        }
                    }
                }
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Failed resolving EXECUTE_TRANSACTION items. System execution will continue via fallback.", e)
        }
    }

    private fun logActivityEvent(msg: String) {
        synchronized(activityInterceptionLogs) {
            activityInterceptionLogs.add("[${System.currentTimeMillis() % 100000}] $msg")
            if (activityInterceptionLogs.size > 150) {
                activityInterceptionLogs.removeAt(0)
            }
        }
    }

    fun getLogs(): List<String> {
        synchronized(activityInterceptionLogs) {
            return activityInterceptionLogs.toList()
        }
    }

    fun clearLogs() {
        synchronized(activityInterceptionLogs) {
            activityInterceptionLogs.clear()
        }
    }
}
