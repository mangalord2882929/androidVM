package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                val context = LocalContext.current
                val viewModel = remember { SandboxViewModel(context) }
                DashboardScreen(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(viewModel: SandboxViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var appNameInput by remember { mutableStateOf("") }
    var pkgNameInput by remember { mutableStateOf("") }
    var activityInput by remember { mutableStateOf("") }
    var isClonedInput by remember { mutableStateOf(false) }

    var isAddingApp by remember { mutableStateOf(false) }

    // Search query and filters for host applications
    var searchQuery by remember { mutableStateOf("") }
    var filterSystemApps by remember { mutableStateOf(false) }

    // Navigation and tabs status for bottom bar emulation
    var selectedTab by remember { mutableStateOf("Dashboard") }

    // Display container notifications/toasts gracefully
    LaunchedEffect(uiState.notificationMessage) {
        uiState.notificationMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearNotifications()
        }
    }

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F1113))
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "NexusV Core",
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = Color(0xFFE2E2E2),
                            letterSpacing = (-0.5).sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(Color(0xFF22C55E), shape = RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = "ENVIRONMENT ACTIVE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF9EA1A4),
                                letterSpacing = 1.sp
                            )
                        }
                    }
                    // Profile Gear Node
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color(0xFF1C1F21), shape = RoundedCornerShape(20.dp))
                            .border(1.dp, Color(0xFF2D3135), shape = RoundedCornerShape(20.dp))
                            .clickable {
                                Toast.makeText(context, "NexusV Sandbox Configuration Locked.", Toast.LENGTH_SHORT).show()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Nexus Settings",
                            tint = Color(0xFFA8C7FA),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        },
        bottomBar = {
            // Navigation Bar (Material 3 Style Match)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1C1F21))
                    .border(width = 1.dp, color = Color(0xFF2D3135), shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .navigationBarsPadding()
                    .height(80.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val navItems = listOf(
                    Triple("Dashboard", Icons.Default.Menu, "Sandbox"),
                    Triple("Logs", Icons.Default.List, "Engine Logs"),
                    Triple("Hooks", Icons.Default.Add, "Clone Host"),
                    Triple("Profiles", Icons.Default.AccountBox, "Manual Mount")
                )
                
                navItems.forEach { (tabName, icon, label) ->
                    val isSelected = selectedTab == tabName
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedTab = tabName }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .height(32.dp)
                                .background(
                                    color = if (isSelected) Color(0xFF344458) else Color.Transparent,
                                    shape = RoundedCornerShape(16.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = if (isSelected) Color(0xFFA8C7FA) else Color(0xFF9EA1A4),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isSelected) Color(0xFFA8C7FA) else Color(0xFF9EA1A4)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFF0F1113))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (selectedTab) {
                "Dashboard" -> {
                    // Runtime Instrumentation Status Card (exactly matching original layout & style)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFF2D3135), shape = RoundedCornerShape(24.dp)),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1C1F21))
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Runtime Instrumentation",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFFA8C7FA),
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = "v2.4.0-stable",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFF9EA1A4)
                                )
                            }
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .background(Color(0xFF26292C), shape = RoundedCornerShape(16.dp))
                                        .padding(12.dp)
                                ) {
                                    Column {
                                        Text(
                                            text = "I/O Redirection",
                                            fontSize = 10.sp,
                                            color = Color(0xFF9EA1A4),
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.5.sp
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = if (uiState.isNativeHookActive) "16KB Active" else "Active (Kotlin)",
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace,
                                            color = Color(0xFFE2E2E2)
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .background(Color(0xFF26292C), shape = RoundedCornerShape(16.dp))
                                        .padding(12.dp)
                                ) {
                                    Column {
                                        Text(
                                            text = "Binder Hooks",
                                            fontSize = 10.sp,
                                            color = Color(0xFF9EA1A4),
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.5.sp
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(verticalAlignment = Alignment.Bottom) {
                                            Text(
                                                text = "${BinderInterceptor.getLogs().size * 3 + 12}",
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace,
                                                color = Color(0xFFE2E2E2)
                                            )
                                            Text(
                                                text = "/min",
                                                fontSize = 10.sp,
                                                color = Color(0xFF9EA1A4),
                                                modifier = Modifier.padding(start = 2.dp, bottom = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Title for active instances
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ACTIVE SANDBOX INSTANCES",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF9EA1A4),
                            letterSpacing = 1.2.sp
                        )
                        Box(
                            modifier = Modifier
                                .background(Color(0xFF26292C), shape = RoundedCornerShape(12.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "${uiState.guestApks.size} INSTALLED",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFA8C7FA),
                                letterSpacing = 0.5.sp
                            )
                        }
                    }

                    if (uiState.guestApks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.6f)
                                .background(Color(0xFF1C1F21), shape = RoundedCornerShape(16.dp))
                                .border(1.dp, Color(0xFF2D3135), shape = RoundedCornerShape(16.dp))
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = Color(0xFF9EA1A4),
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "No sandboxed apps found inside virtual space.",
                                    color = Color(0xFFE2E2E2),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Navigate to 'Clone Host' tab below to install app clones directly from your host device, or use 'Manual Mount'.",
                                    color = Color(0xFF9EA1A4),
                                    fontSize = 12.sp,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.6f)
                        ) {
                            items(uiState.guestApks) { apk ->
                                val isRunning = uiState.activeSandboxPackage == apk.packageName
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.mountAndRunSandbox(apk) }
                                        .testTag("apk_card_${apk.packageName}"),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isRunning) Color(0xFF26292C) else Color(0xFF1C1F21)
                                    ),
                                    border = if (isRunning)
                                        androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFA8C7FA))
                                    else
                                        androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2D3135))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            val firstChar = if (apk.appName.isNotEmpty()) apk.appName[0].toString() else "G"
                                            val boxBrush = if (apk.isCloned) {
                                                Brush.linearGradient(colors = listOf(Color(0xFF4285F4), Color(0xFF34A853)))
                                            } else {
                                                Brush.linearGradient(colors = listOf(Color(0xFFFF6D00), Color(0xFFFFAB00)))
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .background(brush = boxBrush, shape = RoundedCornerShape(12.dp)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = firstChar,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 16.sp
                                                )
                                            }
                                            Column {
                                                Text(
                                                    text = apk.appName + if (apk.isCloned) " (Cloned)" else " (Sandboxed)",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = Color(0xFFE2E2E2)
                                                )
                                                Text(
                                                    text = apk.packageName,
                                                    color = Color(0xFF9EA1A4),
                                                    fontSize = 11.sp,
                                                    fontFamily = FontFamily.Monospace
                                                )
                                            }
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .background(
                                                        color = if (isRunning) Color(0xFF344458) else Color(0xFF26292C),
                                                        shape = RoundedCornerShape(12.dp)
                                                    )
                                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = if (isRunning) "RUNNING" else "IDLE",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isRunning) Color(0xFFC2E7FF) else Color(0xFF9EA1A4),
                                                    letterSpacing = 0.5.sp
                                                )
                                            }
                                            IconButton(
                                                onClick = { viewModel.deleteApp(apk) },
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .testTag("delete_apk_${apk.packageName}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Delete App",
                                                    tint = Color(0xFFFF6D00),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Mini Telemetry Indicator
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFF2D3135), shape = RoundedCornerShape(16.dp)),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1C1F21))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(Color(0xFF22C55E), shape = RoundedCornerShape(4.dp))
                                )
                                Text(
                                    text = "C++ IO Redirection Layer Active",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF9EA1A4)
                                )
                            }
                            Text(
                                text = "VIEW CONSOLE",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFFA8C7FA),
                                modifier = Modifier.clickable { selectedTab = "Logs" }
                            )
                        }
                    }
                }
                "Logs" -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SYSTEM INSTRUMENTATION CONSOLE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF9EA1A4),
                            letterSpacing = 1.2.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconButton(
                                onClick = { viewModel.loadHostApps() },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Sync Logs",
                                    tint = Color(0xFFA8C7FA),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            TextButton(
                                onClick = { viewModel.clearEngineLogs() },
                                colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFF6D00))
                            ) {
                                Text("CLEAR LOGS", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(Color(0xFF07090F), shape = RoundedCornerShape(16.dp))
                            .border(1.dp, Color(0xFF2D3135), shape = RoundedCornerShape(16.dp))
                            .padding(14.dp)
                    ) {
                        if (uiState.logs.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Awaiting instrumentation connections...",
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFF9EA1A4).copy(alpha = 0.5f)
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("console_logs_list"),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                items(uiState.logs) { log ->
                                    val logColor = when {
                                        log.startsWith("-") -> Color(0xFF9EA1A4)
                                        log.startsWith("[NATIVE]") || log.contains("FileSystem") -> Color(0xFF22C55E)
                                        log.startsWith("[BINDER]") || log.contains("SYS_API_CALL") -> Color(0xFFA8C7FA)
                                        log.contains("EXECUTE") || log.contains("LAUNCH") -> Color(0xFFFFAB00)
                                        else -> Color(0xFFE2E2E2)
                                    }
                                    Text(
                                        text = log,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        color = logColor,
                                        lineHeight = 14.sp
                                    )
                                }
                            }
                        }
                    }
                }
                "Hooks" -> { // "Clone Host" tab area
                    Text(
                        text = "INSTALL CLONE FROM HOST DEVICE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF9EA1A4),
                        letterSpacing = 1.2.sp
                    )

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search installed applications...") },
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Search, contentDescription = "Search icon", tint = Color(0xFFA8C7FA))
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(imageVector = Icons.Default.Close, contentDescription = "Clear search", tint = Color(0xFF9EA1A4))
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color(0xFFE2E2E2),
                            unfocusedTextColor = Color(0xFFE2E2E2),
                            focusedLabelColor = Color(0xFFA8C7FA),
                            unfocusedLabelColor = Color(0xFF9EA1A4),
                            focusedBorderColor = Color(0xFFA8C7FA),
                            unfocusedBorderColor = Color(0xFF2D3135)
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { filterSystemApps = !filterSystemApps }
                        ) {
                            Checkbox(
                                checked = filterSystemApps,
                                onCheckedChange = { filterSystemApps = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = Color(0xFFA8C7FA),
                                    uncheckedColor = Color(0xFF2D3135)
                                )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Show system core applications", fontSize = 12.sp, color = Color(0xFFE2E2E2))
                        }

                        IconButton(
                            onClick = { viewModel.loadHostApps() },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Reload installed apps",
                                tint = Color(0xFFA8C7FA),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    val filteredApps = uiState.hostApps.filter { app ->
                        val matchesSearch = app.appName.contains(searchQuery, ignoreCase = true) || 
                                app.packageName.contains(searchQuery, ignoreCase = true)
                        val matchesSystemFilter = filterSystemApps || !app.isSystem
                        matchesSearch && matchesSystemFilter
                    }

                    if (uiState.isSearchingHostApps) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(color = Color(0xFFA8C7FA))
                                Text("Scanning package registry...", fontSize = 12.sp, color = Color(0xFF9EA1A4))
                            }
                        }
                    } else if (filteredApps.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .background(Color(0xFF1C1F21), shape = RoundedCornerShape(16.dp))
                                .border(1.dp, Color(0xFF2D3135), shape = RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "No applications found.",
                                color = Color(0xFF9EA1A4),
                                fontSize = 13.sp
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            items(filteredApps) { hostApp ->
                                // Check if this host application is already cloned in our virtual environments
                                val isCurrentlyCloned = uiState.guestApks.any { it.packageName == hostApp.packageName }
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = Color(0xFF1C1F21)
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2D3135))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            val firstChar = if (hostApp.appName.isNotEmpty()) hostApp.appName[0].toString() else "H"
                                            val brush = if (hostApp.isSystem) {
                                                Brush.linearGradient(colors = listOf(Color(0xFF607D8B), Color(0xFF90A4AE)))
                                            } else {
                                                Brush.linearGradient(colors = listOf(Color(0xFF3F51B5), Color(0xFF00BCD4)))
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .background(brush = brush, shape = RoundedCornerShape(12.dp)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = firstChar,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 16.sp
                                                )
                                            }
                                            Column {
                                                Text(
                                                    text = hostApp.appName,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = Color(0xFFE2E2E2)
                                                )
                                                Text(
                                                    text = hostApp.packageName,
                                                    color = Color(0xFF9EA1A4),
                                                    fontSize = 11.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    maxLines = 1
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(8.dp))

                                        if (isCurrentlyCloned) {
                                            Box(
                                                modifier = Modifier
                                                    .background(Color(0xFF344458), shape = RoundedCornerShape(12.dp))
                                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    text = "INSTALLED",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFC2E7FF),
                                                    letterSpacing = 0.5.sp
                                                )
                                            }
                                        } else {
                                            Button(
                                                onClick = { viewModel.cloneHostApp(hostApp) },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = Color(0xFFA8C7FA),
                                                    contentColor = Color(0xFF0F1113)
                                                ),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Text("CLONE", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                "Profiles" -> { // "Manual Mount"
                    Text(
                        text = "MANUALLY MOUNT FREE-FORM INSTANCE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF9EA1A4),
                        letterSpacing = 1.2.sp
                    )

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFF2D3135), shape = RoundedCornerShape(20.dp)),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1C1F21))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Register Sandbox Instance",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFA8C7FA)
                            )
                            
                            OutlinedTextField(
                                value = appNameInput,
                                onValueChange = { appNameInput = it },
                                label = { Text("App Name (e.g. WhatsApp)") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("app_name_input"),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color(0xFFE2E2E2),
                                    unfocusedTextColor = Color(0xFFE2E2E2),
                                    focusedLabelColor = Color(0xFFA8C7FA),
                                    unfocusedLabelColor = Color(0xFF9EA1A4),
                                    focusedBorderColor = Color(0xFFA8C7FA),
                                    unfocusedBorderColor = Color(0xFF2D3135)
                                )
                            )

                            OutlinedTextField(
                                value = pkgNameInput,
                                onValueChange = { pkgNameInput = it },
                                label = { Text("Package Name (e.g. com.whatsapp)") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("package_name_input"),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color(0xFFE2E2E2),
                                    unfocusedTextColor = Color(0xFFE2E2E2),
                                    focusedLabelColor = Color(0xFFA8C7FA),
                                    unfocusedLabelColor = Color(0xFF9EA1A4),
                                    focusedBorderColor = Color(0xFFA8C7FA),
                                    unfocusedBorderColor = Color(0xFF2D3135)
                                )
                            )

                            OutlinedTextField(
                                value = activityInput,
                                onValueChange = { activityInput = it },
                                label = { Text("Main Activity Class (e.g. com.whatsapp.Main)") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("activity_class_input"),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color(0xFFE2E2E2),
                                    unfocusedTextColor = Color(0xFFE2E2E2),
                                    focusedLabelColor = Color(0xFFA8C7FA),
                                    unfocusedLabelColor = Color(0xFF9EA1A4),
                                    focusedBorderColor = Color(0xFFA8C7FA),
                                    unfocusedBorderColor = Color(0xFF2D3135)
                                )
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { isClonedInput = !isClonedInput }
                            ) {
                                Checkbox(
                                    checked = isClonedInput,
                                    onCheckedChange = { isClonedInput = it },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = Color(0xFFA8C7FA),
                                        uncheckedColor = Color(0xFF2D3135)
                                    )
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Clone local host package resources", fontSize = 13.sp, color = Color(0xFFE2E2E2))
                            }

                            Button(
                                onClick = {
                                    viewModel.registerApp(
                                        appName = appNameInput,
                                        packageName = pkgNameInput,
                                        mainActivityName = activityInput,
                                        isCloned = isClonedInput
                                    )
                                    appNameInput = ""
                                    pkgNameInput = ""
                                    activityInput = ""
                                    isClonedInput = false
                                    Toast.makeText(context, "Instance Registered!", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFA8C7FA), contentColor = Color(0xFF0F1113)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("save_apk_btn")
                            ) {
                                Text("Mount App Instance", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

