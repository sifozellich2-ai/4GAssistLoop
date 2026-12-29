package com.assistloop.app

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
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

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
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

        val pm = getSystemService(PowerManager::class.java)
        val batteryIgnored = pm.isIgnoringBatteryOptimizations(packageName)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("4G Assist Loop", style = MaterialTheme.typography.headlineMedium)

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Shizuku Binder: ${if (shizukuReady.value) "Connected" else "Not Running"}")
                    Text("Shizuku Permission: ${if (shizukuGranted.value) "Granted" else "Not Granted"}")
                    Text("Battery Optimization Ignored: $batteryIgnored")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (shizukuReady.value && !shizukuGranted.value) {
                            Button(onClick = { Shizuku.requestPermission(100) }) {
                                Text("Grant Shizuku")
                            }
                        }
                        Button(onClick = {
                            startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
                        }) {
                            Text("Assistant Settings")
                        }
                        if (!batteryIgnored) {
                            Button(onClick = {
                                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                    data = Uri.parse("package:$packageName")
                                })
                            }) {
                                Text("Battery")
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = onSeconds,
                    onValueChange = { onSeconds = it.filter { c -> c.isDigit() } },
                    label = { Text("ON (sec)") },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = offSeconds,
                    onValueChange = { offSeconds = it.filter { c -> c.isDigit() } },
                    label = { Text("OFF (sec)") },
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
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isRunning) "Stop Loop" else "Start Loop")
            }

            Text("Logs:", style = MaterialTheme.typography.titleSmall)
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(logs) { line ->
                    Text(line, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
