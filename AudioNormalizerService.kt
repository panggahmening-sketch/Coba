package com.example.perataaudio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.audiofx.DynamicsProcessing
import android.os.Build
import android.os.IBinder
import android.widget.Toast
import androidx.core.app.NotificationCompat

class AudioNormalizerService : Service() {

    private var dynamicsProcessing: DynamicsProcessing? = null

    companion object {
        const val ACTION_START = "ACTION_START"
        const val ACTION_STOP = "ACTION_STOP"
        const val ACTION_UPDATE_GAIN = "ACTION_UPDATE_GAIN"
        const val EXTRA_GAIN_DB = "EXTRA_GAIN_DB"

        const val CHANNEL_ID = "perata_audio_channel"
        const val NOTIFICATION_ID = 1001

        var isRunning = false
        var currentGainDb = 6f
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        initAudioProcessor()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                currentGainDb = intent.getFloatExtra(EXTRA_GAIN_DB, currentGainDb)
                startAsForeground()
                dynamicsProcessing?.enabled = true
                applyLimiterSettings(currentGainDb)
                isRunning = true
            }

            ACTION_UPDATE_GAIN -> {
                currentGainDb = intent.getFloatExtra(EXTRA_GAIN_DB, currentGainDb)
                if (isRunning) {
                    applyLimiterSettings(currentGainDb)
                    updateNotification()
                }
            }

            ACTION_STOP -> {
                stopNormalizer()
            }
        }
        return START_STICKY
    }

    private fun startAsForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java)
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, AudioNormalizerService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Perata Audio Aktif")
            .setContentText("Kekuatan perataan: +${currentGainDb.toInt()} dB")
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Matikan",
                stopPendingIntent
            )
            .build()
    }

    private fun updateNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Perata Audio Background",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Menjaga perata suara tetap aktif di latar belakang"
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun initAudioProcessor() {
        try {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                1,
                true, 5,
                true, 5,
                true, 5,
                true
            ).build()

            dynamicsProcessing = DynamicsProcessing(0, 0, config).apply {
                enabled = false
            }
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Perangkat tidak mendukung pemrosesan audio global: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun applyLimiterSettings(gainDb: Float) {
        val dp = dynamicsProcessing ?: return
        val limiter = DynamicsProcessing.Limiter(
            true,
            true,
            0,
            10f,
            100f,
            4f,
            -1f,
            gainDb
        )
        dp.setLimiterAllChannelsTo(limiter)
        dp.setInputGainAllChannelsTo(gainDb * 0.5f)
    }

    private fun stopNormalizer() {
        dynamicsProcessing?.enabled = false
        isRunning = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        dynamicsProcessing?.release()
        dynamicsProcessing = null
        isRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
