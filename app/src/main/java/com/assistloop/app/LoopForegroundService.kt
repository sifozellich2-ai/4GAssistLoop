package com.assistloop.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object LoopState {
    private val _isRunning = MutableStateFlow(false)
    val isRunning = _isRunning.asStateFlow()

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs = _logs.asStateFlow()

    fun setRunning(running: Boolean) {
        _isRunning.value = running
    }

    fun log(msg: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        _logs.value = (_logs.value + "[$time] $msg").takeLast(80)
    }
}

class LoopForegroundService : Service() {
    companion object {
        const val ACTION_START = "com.assistloop.app.ACTION_START"
        const val ACTION_STOP = "com.assistloop.app.ACTION_STOP"
        const val EXTRA_ON_SECONDS = "on_seconds"
        const val EXTRA_OFF_SECONDS = "off_seconds"
        private const val CHANNEL_ID = "assist_loop_channel"
        private const val NOTIF_ID = 1001
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loopJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopLoop()
            return START_NOT_STICKY
        }

        val onSec = intent?.getIntExtra(EXTRA_ON_SECONDS, 5) ?: 5
        val offSec = intent?.getIntExtra(EXTRA_OFF_SECONDS, 10) ?: 10

        startForeground(NOTIF_ID, buildNotification("Running: ON ${onSec}s / OFF ${offSec}s"))
        acquireWakeLock()

        if (loopJob?.isActive != true) {
            LoopState.setRunning(true)
            LoopState.log("Loop started (ON=${onSec}s, OFF=${offSec}s)")
            loopJob = scope.launch {
                while (true) {
                    toggleAirplaneMode(true)
                    delay(onSec * 1000L)
                    toggleAirplaneMode(false)
                    delay(offSec * 1000L)
                }
            }
        }
        return START_STICKY
    }

    private fun toggleAirplaneMode(enable: Boolean) {
        if (rikka.shizuku.Shizuku.pingBinder() &&
            rikka.shizuku.Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            try {
                val cmd = arrayOf("cmd", "connectivity", "airplane-mode", if (enable) "enable" else "disable")
                val service = moe.shizuku.server.IShizukuService.Stub.asInterface(rikka.shizuku.Shizuku.getBinder())
                val proc = service.newProcess(cmd, null, null)
                val code = proc.waitFor()
                val current = Settings.Global.getInt(contentResolver, Settings.Global.AIRPLANE_MODE_ON, -1)
                LoopState.log("Shizuku airplane=$enable (exit=$code) -> global=$current")
                return
            } catch (e: Exception) {
                LoopState.log("Shizuku failed: ${e.message}, trying voice intent...")
            }
        }
        try {
            val voiceIntent = Intent("android.settings.VOICE_CONTROL_AIRPLANE_MODE").apply {
                addCategory(Intent.CATEGORY_VOICE)
                putExtra("airplane_mode_enable", enable)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(voiceIntent)
            val current = Settings.Global.getInt(contentResolver, Settings.Global.AIRPLANE_MODE_ON, -1)
            LoopState.log("VOICE_CONTROL_AIRPLANE_MODE($enable) -> global=$current")
        } catch (e: Exception) {
            LoopState.log("Voice intent failed: ${e.message}")
        }
    }

    private fun stopLoop() {
        loopJob?.cancel()
        loopJob = null
        LoopState.setRunning(false)
        LoopState.log("Loop stopped")
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun acquireWakeLock() {
        if (wakeLock == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "4GAssistLoop::WakeLock").apply {
                acquire(60 * 60 * 1000L)
            }
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) it.release()
        }
        wakeLock = null
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "4G Assist Loop",
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(text: String): Notification {
        val stopIntent = Intent(this, LoopForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this, 0, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openPending = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("4G Assist Loop")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_rotate)
            .setContentIntent(openPending)
            .addAction(Notification.Action.Builder(null, "Stop", stopPending).build())
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        releaseWakeLock()
        LoopState.setRunning(false)
        super.onDestroy()
    }
}
