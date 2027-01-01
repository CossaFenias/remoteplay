@file:Suppress("DEPRECATION")

package com.cossa.remoteplay

import android.app.*
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest

/** Only the Wi-Fi manifest registers this non-exported media service. */
class PlaybackService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val language = intent?.getIntExtra("language", 0) ?: 0
        val title = Words.get("background", language)
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(NotificationChannel("stream", title, NotificationManager.IMPORTANCE_LOW))
            Notification.Builder(this, "stream")
        } else Notification.Builder(this)
        val open = Intent(this, DemoActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val immutable = if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0
        startForeground(41, builder.setContentTitle("RemotePlay-RS").setContentText(title)
            .setSmallIcon(android.R.drawable.ic_media_play).setOngoing(true)
            .setContentIntent(PendingIntent.getActivity(this, 0, open, immutable or PendingIntent.FLAG_UPDATE_CURRENT))
            .build())
        return START_NOT_STICKY
    }
}

/** Keep focus and interruption monitoring alive even while the PC has revoked audio. */
internal suspend fun DemoActivity.monitorAudio() = coroutineScope {
    val manager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
    launch {
        snapshotFlow { session.ui.canListen to session.ui.usb }.collectLatest { (enabled, _) ->
            if (enabled) playAudio(session)
        }
    }
    launch {
        val service = Intent(this@monitorAudio, PlaybackService::class.java)
        snapshotFlow { session.ui.streaming && session.ui.background }.collectLatest { needed ->
            if (needed) {
                service.putExtra("language", session.ui.language)
                try {
                    if (Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
                } catch (_: RuntimeException) {
                    session.update(session.ui.copy(background = false, soundError = true))
                    return@collectLatest
                }
                try { awaitCancellation() } finally { stopService(service) }
            }
        }
    }
    snapshotFlow { session.ui.streaming }.collectLatest { streaming ->
        if (!streaming) return@collectLatest
        var focus = false
        var retry = true
        val listener = AudioManager.OnAudioFocusChangeListener {
            focus = it == AudioManager.AUDIOFOCUS_GAIN
            retry = it == AudioManager.AUDIOFOCUS_LOSS
            if (!focus) session.update(session.ui.copy(interrupted = true, firstFrame = false))
        }
        try {
            while (isActive) {
                val call = manager.mode != AudioManager.MODE_NORMAL
                if (!call && retry && !session.ui.hidden) {
                    focus = manager.requestAudioFocus(listener, AudioManager.STREAM_MUSIC,
                        AudioManager.AUDIOFOCUS_GAIN) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
                    retry = !focus
                }
                val s = session.ui
                val blocked = call || !focus
                if (s.interrupted != blocked) session.update(s.copy(interrupted = blocked, firstFrame = false))
                delay(if (retry) 500 else 150)
            }
        } finally {
            manager.abandonAudioFocus(listener)
        }
    }
}
