package com.example

import android.os.Build
import android.util.Log
import java.lang.reflect.Method

object HiddenApiUnsealer {
    private const val TAG = "HiddenApiUnsealer"
    private var isUnsealed = false

    fun unseal(): Boolean {
        if (isUnsealed) return true
        if (Build.VERSION.SDK_INT < 28) {
            isUnsealed = true
            return true
        }

        Log.i(TAG, "Initiating Hidden API unsealing for Android API level: ${Build.VERSION.SDK_INT}")
        try {
            // Reflectively obtain the fundamental Class methods
            val forNameMethod = Class::class.java.getDeclaredMethod("forName", String::class.java)
            val getDeclaredMethodMethod = Class::class.java.getDeclaredMethod(
                "getDeclaredMethod",
                String::class.java,
                Class.forName("[Ljava.lang.Class;")
            )

            // Resolve dalvik.system.VMRuntime
            val vmRuntimeClass = forNameMethod.invoke(null, "dalvik.system.VMRuntime") as Class<*>

            // Retrieve the VMRuntime.getRuntime method
            val getRuntimeMethod = getDeclaredMethodMethod.invoke(
                vmRuntimeClass,
                "getRuntime",
                null
            ) as Method

            // Instantiate VMRuntime
            val vmRuntimeInstance = getRuntimeMethod.invoke(null)

            // Retrieve the VMRuntime.setHiddenApiExemptions secret method
            val setHiddenApiExemptionsMethod = getDeclaredMethodMethod.invoke(
                vmRuntimeClass,
                "setHiddenApiExemptions",
                arrayOf(Class.forName("[Ljava.lang.String;"))
            ) as Method

            // Bypass all verification: prefix "L" matches all JVM package descriptors
            setHiddenApiExemptionsMethod.invoke(
                vmRuntimeInstance,
                arrayOf(arrayOf("L"))
            )

            isUnsealed = true
            Log.i(TAG, "Hidden API restrictions bypassed successfully via VMRuntime.")
            return true
        } catch (e: Throwable) {
            Log.e(TAG, "Reflective unsealing failed.", e)
            return false
        }
    }
}
