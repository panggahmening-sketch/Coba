package com.example.perataaudio

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var tvGainLabel: TextView
    private lateinit var switchNormalizer: SwitchCompat
    private lateinit var seekGain: SeekBar

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            startAudioService()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        tvGainLabel = findViewById(R.id.tvGainLabel)
        switchNormalizer = findViewById(R.id.switchNormalizer)
        seekGain = findViewById(R.id.seekGain)

        attachSwitchListener()

        seekGain.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val gainDb = progress.toFloat()
                AudioNormalizerService.currentGainDb = gainDb
                tvGainLabel.text = "Kekuatan Perataan: +$progress dB"

                if (AudioNormalizerService.isRunning) {
                    val intent = Intent(this@MainActivity, AudioNormalizerService::class.java).apply {
                        action = AudioNormalizerService.ACTION_UPDATE_GAIN
                        putExtra(AudioNormalizerService.EXTRA_GAIN_DB, gainDb)
                    }
                    startService(intent)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
    }

    override fun onResume() {
        super.onResume()
        val running = AudioNormalizerService.isRunning
        val gain = AudioNormalizerService.currentGainDb.toInt()

        switchNormalizer.setOnCheckedChangeListener(null)
        switchNormalizer.isChecked = running
        attachSwitchListener()

        seekGain.progress = gain
        tvGainLabel.text = "Kekuatan Perataan: +$gain dB"
        tvStatus.text = if (running) "Status: Aktif di Latar Belakang" else "Status: Nonaktif"
    }

    private fun attachSwitchListener() {
        switchNormalizer.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                if (needsNotificationPermission()) {
                    requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    startAudioService()
                }
            } else {
                stopAudioService()
            }
        }
    }

    private fun needsNotificationPermission(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
    }

    private fun startAudioService() {
        val intent = Intent(this, AudioNormalizerService::class.java).apply {
            action = AudioNormalizerService.ACTION_START
            putExtra(AudioNormalizerService.EXTRA_GAIN_DB, seekGain.progress.toFloat())
        }
        ContextCompat.startForegroundService(this, intent)
        tvStatus.text = "Status: Aktif di Latar Belakang"
    }

    private fun stopAudioService() {
        val intent = Intent(this, AudioNormalizerService::class.java).apply {
            action = AudioNormalizerService.ACTION_STOP
        }
        startService(intent)
        tvStatus.text = "Status: Nonaktif"
    }
}
