package com.example

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class HostAppInfo(
    val packageName: String,
    val appName: String,
    val mainActivity: String,
    val isSystem: Boolean
)

data class SandboxUiState(
    val guestApks: List<GuestApk> = emptyList(),
    val activeSandboxPackage: String? = null,
    val activeSandboxName: String? = null,
    val logs: List<String> = emptyList(),
    val isNativeHookActive: Boolean = false,
    val notificationMessage: String? = null,
    val hostApps: List<HostAppInfo> = emptyList(),
    val isSearchingHostApps: Boolean = false
)

class SandboxViewModel(private val context: Context) : ViewModel() {
    private val database = VirtualAppDatabase.getDatabase(context)
    private val dao = database.guestApkDao()
    
    private val _uiState = MutableStateFlow(SandboxUiState())
    val uiState: StateFlow<SandboxUiState> = _uiState.asStateFlow()

    init {
        // Collect available non-installed & cloned guest apps registered persistently in the Room Database
        viewModelScope.launch {
            dao.getAllGuestApks().collect { apks ->
                _uiState.update {
                    it.copy(
                        guestApks = apks,
                        isNativeHookActive = VirtualIOBridge.isNativeActive()
                    )
                }
            }
        }
        
        // Populate standard sample sandboxed apps initially if list is empty, ensuring dynamic usability
        viewModelScope.launch {
            dao.getAllGuestApks().first().let { current ->
                if (current.isEmpty()) {
                    val defaultSample = GuestApk(
                        packageName = "com.aistudio.guest.demo",
                        appName = "Demo Guest App",
                        mainActivity = "com.example.demoguest.MainActivity",
                        installTime = System.currentTimeMillis(),
                        isCloned = false
                    )
                    dao.insertGuestApk(defaultSample)
                }
            }
        }

        // Pull engine logs periodically
        viewModelScope.launch {
            while (true) {
                updateLogs()
                kotlinx.coroutines.delay(1000)
            }
        }
        loadHostApps()
    }

    fun loadHostApps() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _uiState.update { it.copy(isSearchingHostApps = true) }
            try {
                val pm = context.packageManager
                val apps = pm.getInstalledApplications(android.content.pm.PackageManager.GET_META_DATA)
                val mappedApps = apps.mapNotNull { appInfo ->
                    // Exclude our own app
                    if (appInfo.packageName == context.packageName) return@mapNotNull null
                    
                    val isSystem = (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
                    val isUpdatedSystem = (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                    
                    val launchIntent = pm.getLaunchIntentForPackage(appInfo.packageName)
                    val mainActivity = launchIntent?.component?.className ?: "com.example.VirtualStubActivity"
                    
                    val label = pm.getApplicationLabel(appInfo).toString()
                    HostAppInfo(
                        packageName = appInfo.packageName,
                        appName = label,
                        mainActivity = mainActivity,
                        isSystem = isSystem && !isUpdatedSystem
                    )
                }.sortedBy { it.appName.lowercase() }
                
                _uiState.update { 
                    it.copy(
                        hostApps = mappedApps,
                        isSearchingHostApps = false
                    )
                }
            } catch (e: Exception) {
                Log.e("SandboxViewModel", "Failed to load host apps", e)
                _uiState.update { it.copy(isSearchingHostApps = false) }
            }
        }
    }

    fun cloneHostApp(hostApp: HostAppInfo) {
        viewModelScope.launch {
            val alreadyExists = dao.getGuestApkByPackageName(hostApp.packageName)
            if (alreadyExists != null) {
                _uiState.update { it.copy(notificationMessage = "${hostApp.appName} is already installed inside Virtual Environment.") }
                return@launch
            }
            
            val newApk = GuestApk(
                packageName = hostApp.packageName,
                appName = hostApp.appName,
                mainActivity = hostApp.mainActivity,
                installTime = System.currentTimeMillis(),
                isCloned = true
            )
            dao.insertGuestApk(newApk)
            _uiState.update { it.copy(notificationMessage = "Successfully cloned and installed ${hostApp.appName} inside Sandbox!") }
        }
    }

    private fun updateLogs() {
        val mergedLogs = mutableListOf<String>()
        mergedLogs.add("--- LAYER 1 F/S VIRTUALIZATION ENGINE LOGS ---")
        mergedLogs.addAll(VirtualIOBridge.getLogs())
        mergedLogs.add("--- LAYER 2 BINDER INTERCEPTION LOGS ---")
        mergedLogs.addAll(BinderInterceptor.getLogs())
        mergedLogs.add("--- LAYER 3 LIFECYCLE COMPONENT SPOOFING LOGS ---")
        mergedLogs.addAll(ActivityThreadHook.getLogs())
        
        _uiState.update { it.copy(logs = mergedLogs) }
    }

    fun registerApp(appName: String, packageName: String, mainActivityName: String, isCloned: Boolean) {
        viewModelScope.launch {
            if (packageName.isBlank() || appName.isBlank() || mainActivityName.isBlank()) {
                _uiState.update { it.copy(notificationMessage = "Input fields cannot be empty") }
                return@launch
            }
            val newApk = GuestApk(
                packageName = packageName.trim(),
                appName = appName.trim(),
                mainActivity = mainActivityName.trim(),
                installTime = System.currentTimeMillis(),
                isCloned = isCloned
            )
            dao.insertGuestApk(newApk)
            _uiState.update { it.copy(notificationMessage = "Successfully registered: $appName") }
        }
    }

    fun deleteApp(apk: GuestApk) {
        viewModelScope.launch {
            dao.deleteGuestApk(apk)
            _uiState.update { it.copy(notificationMessage = "Deleted App: ${apk.appName}") }
        }
    }

    fun mountAndRunSandbox(apk: GuestApk) {
        viewModelScope.launch {
            val hostPkg = context.packageName
            val targetRedirectPath = "/data/data/$hostPkg/virtual/user_0/${apk.packageName}"
            
            // Step 1: Initialize Layer 1 Native C++ FileSystem Translation redirects
            val filesystemInit = VirtualIOBridge.initializeIO(
                guestPackage = apk.packageName,
                hostPackage = hostPkg,
                targetRedirectPath = targetRedirectPath
            )
            
            // Step 2: Initialize Layer 2 IBinder Proxy & AIDL Interceptor hook
            BinderInterceptor.hookSystemServices(
                context = context,
                guestPkg = apk.packageName,
                hostPkg = hostPkg
            )
            
            // Step 3: Initialize Layer 3 ActivityThread Lifecycle Component Spoofer
            ActivityThreadHook.setupActivityHook(
                guestPkg = apk.packageName,
                stubActivityClassName = "com.example.VirtualStubActivity"
            )

            _uiState.update {
                it.copy(
                    activeSandboxPackage = apk.packageName,
                    activeSandboxName = apk.appName,
                    notificationMessage = "Sandbox Container fully mounted for: ${apk.appName}"
                )
            }
        }
    }

    fun clearNotifications() {
        _uiState.update { it.copy(notificationMessage = null) }
    }

    fun clearEngineLogs() {
        VirtualIOBridge.clearLogs()
        BinderInterceptor.clearLogs()
        ActivityThreadHook.clearLogs()
        updateLogs()
    }
}
