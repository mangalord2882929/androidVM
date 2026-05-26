package com.example

import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
class VirtualStubActivity : ComponentActivity() {
    private var guestAppName = "Sandbox Guest Application"
    private var guestPackage = "com.aistudio.guest"
    private var activityClassName = "com.guest.MainActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Extract original targeted virtual component details
        intent?.let {
            guestAppName = it.getStringExtra("KEY_GUEST_NAME") ?: "Guest App (Virtualized)"
            guestPackage = it.getStringExtra("KEY_GUEST_PACKAGE") ?: "com.virtualized.guest"
            activityClassName = it.getStringExtra("KEY_GUEST_ACTIVITY") ?: "com.guest.MainActivity"
        }

        setContent {
            MaterialTheme {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text("$guestAppName (Virtualized)", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                            navigationIcon = {
                                IconButton(onClick = { finish() }) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowBack,
                                        contentDescription = "Back",
                                        tint = Color(0xFFA8C7FA)
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color(0xFF0F1113),
                                titleContentColor = Color(0xFFE2E2E2)
                            )
                        )
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .background(Color(0xFF0F1113)) // Premium Slate Theme Dark Canvas
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = "L3 Virtual Activity Container Alive",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF22C55E) // Clean mint accent color Matching Elegant Dark theme
                            )

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color(0xFF2D3135), shape = RoundedCornerShape(16.dp)),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF1C1F21))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text("Virtual Container Target context:", color = Color(0xFFA8C7FA), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    InfoRow(label = "Package Name", value = guestPackage)
                                    InfoRow(label = "Component Class", value = activityClassName)
                                    InfoRow(label = "Host Container UID", value = android.os.Process.myUid().toString())
                                    InfoRow(label = "Sandbox State", value = "ACTIVE / ISOLATED")
                                }
                            }

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color(0xFF2D3135), shape = RoundedCornerShape(16.dp))
                                    .weight(1f, fill = false),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF07090F))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Simulated App Execution Stream:", color = Color(0xFF9EA1A4), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    
                                    val activityLogs = listOf(
                                        "[INFO] Mounting Layer 1 (C++ IO Hook Translation Engine) active.",
                                        "[INFO] Redirecting package database connections cleanly to secure host space.",
                                        "[INFO] Application Context created cleanly. Mapped Virtual UID: 10099.",
                                        "[INFO] Running main thread loop initialization...",
                                        "[SUCCESS] MainActivity.onCreate() invoked safely. Activity is running inside host process sandboxed boundaries."
                                    )

                                    activityLogs.forEach { log ->
                                        Text(
                                            text = log,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            color = if (log.contains("SUCCESS")) Color(0xFF22C55E) else Color(0xFFE2E2E2),
                                            lineHeight = 14.sp
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = { finish() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6D00), contentColor = Color.White),
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text("Terminate Guest Process Sandbox", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun InfoRow(label: String, value: String) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = Color(0xFF9EA1A4), fontWeight = FontWeight.Medium, fontSize = 13.sp)
            Text(value, color = Color(0xFFE2E2E2), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        }
    }
}
