package com.assistloop.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService

class LoopVoiceInteractionService : VoiceInteractionService()

class LoopVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession {
        return object : VoiceInteractionSession(this) {
            override fun onShow(args: Bundle?, showFlags: Int) {
                super.onShow(args, showFlags)
                toggleServiceFromAssist(context)
                hide()
            }
        }
    }
}

class AssistActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        toggleServiceFromAssist(this)
        finish()
    }
}

class LoopTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = if (LoopState.isRunning.value) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        toggleServiceFromAssist(this)
        qsTile?.apply {
            state = if (!LoopState.isRunning.value) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            updateTile()
        }
    }
}

private fun toggleServiceFromAssist(context: android.content.Context) {
    val running = LoopState.isRunning.value
    val intent = Intent(context, LoopForegroundService::class.java).apply {
        action = if (running) LoopForegroundService.ACTION_STOP else LoopForegroundService.ACTION_START
    }
    if (running) {
        context.startService(intent)
    } else {
        context.startForegroundService(intent)
    }
}
