package com.example

import android.util.Log

object VirtualIOBridge {
    private const val TAG = "VirtualIOBridge"
    private var isNativeLibraryLoaded = false

    init {
        try {
            System.loadLibrary("virtual_io")
            isNativeLibraryLoaded = true
            Log.i(TAG, "Native virtual_io engine successfully loaded.")
        } catch (e: UnsatisfiedLinkError) {
            Log.w(TAG, "Native library 'virtual_io' not loaded. Falling back to pure Kotlin I/O translation.", e)
            isNativeLibraryLoaded = false
        }
    }

    private var guestPkg = ""
    private var hostPkg = ""
    private var redirectPath = ""
    private val redirectionLogs = mutableListOf<String>()

    fun initializeIO(guestPackage: String, hostPackage: String, targetRedirectPath: String): Boolean {
        guestPkg = guestPackage
        hostPkg = hostPackage
        redirectPath = targetRedirectPath
        
        logRedirect("Engine initialized. Guest: $guestPackage, Host: $hostPackage, Target: $targetRedirectPath")
        
        return if (isNativeLibraryLoaded) {
            try {
                nativeInitializeIO(guestPackage, hostPackage, targetRedirectPath)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize native hook, using Kotlin translation fallback.", e)
                false
            }
        } else {
            Log.i(TAG, "Initialized and configured Layer 1 (Kotlin-only Mode).")
            true
        }
    }

    fun getRedirectedPath(path: String): String {
        val redirected = if (isNativeLibraryLoaded) {
            try {
                nativeGetRedirectedPath(path)
            } catch (e: Exception) {
                fallbackRedirect(path)
            }
        } else {
            fallbackRedirect(path)
        }
        
        if (path != redirected) {
            logRedirect("FileSystem Hook: [Intercepted] -> Access $path mapped to $redirected")
        }
        return redirected
    }

    private fun fallbackRedirect(path: String): String {
        if (guestPkg.isEmpty() || hostPkg.isEmpty() || path.isEmpty()) return path
        val prefix1 = "/data/data/$guestPkg"
        val prefix2 = "/data/user/0/$guestPkg"
        
        return when {
            path.startsWith(prefix1) -> {
                redirectPath + path.substring(prefix1.length)
            }
            path.startsWith(prefix2) -> {
                redirectPath + path.substring(prefix2.length)
            }
            else -> path
        }
    }

    private fun logRedirect(msg: String) {
        synchronized(redirectionLogs) {
            redirectionLogs.add("[${System.currentTimeMillis() % 100000}] $msg")
            if (redirectionLogs.size > 100) {
                redirectionLogs.removeAt(0)
            }
        }
    }

    fun getLogs(): List<String> {
        synchronized(redirectionLogs) {
            return redirectionLogs.toList()
        }
    }

    fun clearLogs() {
        synchronized(redirectionLogs) {
            redirectionLogs.clear()
        }
    }

    fun isNativeActive(): Boolean = isNativeLibraryLoaded

    // Native JNI functions
    private external fun nativeInitializeIO(guestPkg: String, hostPkg: String, targetPath: String): Boolean
    private external fun nativeGetRedirectedPath(path: String): String
}
