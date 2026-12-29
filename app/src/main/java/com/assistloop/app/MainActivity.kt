package com.assistloop.app

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {
    private val shizukuReady = mutableStateOf(false)
    private val shizukuGranted = mutableStateOf(false)

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        shizukuGranted.value = grantResult == PackageManager.PERMISSION_GRANTED
        LoopState.log("Shizuku permission: ${if (shizukuGranted.value) "GRANTED" else "DENIED"}")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permissionListener)
        refreshShizukuStatus()

        val darkScheme = darkColorScheme(
            primary = Color(0xFF00E5FF),
            onPrimary = Color(0xFF001F24),
            background = Color(0xFF0B0F17),
            surface = Color(0xFF141B29),
            surfaceVariant = Color(0xFF1C2538),
            onBackground = Color(0xFFE6EDF7),
            onSurface = Color(0xFFE6EDF7)
        )

        setContent {
            MaterialTheme(colorScheme = darkScheme) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    MainScreen()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshShizukuStatus()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        super.onDestroy()
    }

    private fun refreshShizukuStatus() {
        val alive = Shizuku.pingBinder()
        shizukuReady.value = alive
        shizukuGranted.value = alive && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }

    @Composable
    fun MainScreen() {
        val isRunning by LoopState.isRunning.collectAsState()
        val logs by LoopState.logs.collectAsState()
        var onSeconds by remember { mutableStateOf("5") }
        var offSeconds by remember { mutableStateOf("10") }
        var showCreditsDialog by remember { mutableStateOf(true) }

        val pm = getSystemService(PowerManager::class.java)
        val batteryIgnored = pm.isIgnoringBatteryOptimizations(packageName)

        if (showCreditsDialog) {
            AlertDialog(
                onDismissRequest = { showCreditsDialog = false },
                title = { Text("SZ Connect", fontWeight = FontWeight.Bold) },
                text = { Text("Made by saif.zel") },
                confirmButton = {
                    Button(onClick = {
                        showCreditsDialog = false
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.instagram.com/saif.zel/")))
                    }) {
                        Text("Follow")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCreditsDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("SZ Connect", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (isRunning) "Loop Active" else "Ready",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isRunning) Color(0xFF00E676) else Color(0xFF94A3B8)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(if (isRunning) Color(0xFF00E676) else Color(0xFF475569))
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusRow("Shizuku", if (shizukuReady.value) "Connected" else "Offline", shizukuReady.value)
                    StatusRow("Permission", if (shizukuGranted.value) "Granted" else "Required", shizukuGranted.value)
                    StatusRow("Battery", if (batteryIgnored) "Unrestricted" else "Restricted", batteryIgnored)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        if (shizukuReady.value && !shizukuGranted.value) {
                            Button(onClick = { Shizuku.requestPermission(100) }, modifier = Modifier.weight(1f)) {
                                Text("Grant Shizuku")
                            }
                        }
                        OutlinedButton(
                            onClick = { startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Assistant")
                        }
                        if (!batteryIgnored) {
                            OutlinedButton(
                                onClick = {
                                    startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                        data = Uri.parse("package:$packageName")
                                    })
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Battery")
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = onSeconds,
                    onValueChange = { onSeconds = it.filter { c -> c.isDigit() } },
                    label = { Text("Airplane ON (s)") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = offSeconds,
                    onValueChange = { offSeconds = it.filter { c -> c.isDigit() } },
                    label = { Text("Airplane OFF (s)") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Button(
                onClick = {
                    val intent = Intent(this@MainActivity, LoopForegroundService::class.java).apply {
                        if (isRunning) {
                            action = LoopForegroundService.ACTION_STOP
                        } else {
                            action = LoopForegroundService.ACTION_START
                            putExtra(LoopForegroundService.EXTRA_ON_SECONDS, onSeconds.toIntOrNull() ?: 5)
                            putExtra(LoopForegroundService.EXTRA_OFF_SECONDS, offSeconds.toIntOrNull() ?: 10)
                        }
                    }
                    if (isRunning) startService(intent) else startForegroundService(intent)
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRunning) Color(0xFFFF5252) else MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    if (isRunning) "STOP" else "CONNECT",
                    fontWeight = FontWeight.Bold,
                    color = if (isRunning) Color.White else MaterialTheme.colorScheme.onPrimary
                )
            }

            Text("Activity Log", style = MaterialTheme.typography.titleSmall, color = Color(0xFF94A3B8))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                LazyColumn(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(logs) { line ->
                        Text(line, style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
                    }
                }
            }
        }
    }

    @Composable
    fun StatusRow(label: String, value: String, ok: Boolean) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF94A3B8))
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (ok) Color(0xFF00E676) else Color(0xFFFFAB40)
            )
        }
    }
}
