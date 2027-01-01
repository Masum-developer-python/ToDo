package com.example.prayertimes

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper

/** Plays prayer reminders on the alarm stream without changing ringer mode. */
class AudioService : Service() {
    private val alarmStream = AudioManager.STREAM_ALARM
    private var restoreVolume: Pair<Int, Int>? = null
    private var mp: MediaPlayer? = null
    private val h = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startFg()
        val name = intent?.getStringExtra("name") ?: ""
        val preview = intent?.getBooleanExtra("force", false) ?: false
        var vol = ((intent?.getIntExtra("vol", 30) ?: 30).coerceIn(0, 100)) / 100f
        val vf = ((intent?.getIntExtra("vf", 25) ?: 25).coerceIn(0, 100)) / 100f
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val tone = when (name) {
            "system_alarm" -> android.media.RingtoneManager.getActualDefaultRingtoneUri(this, android.media.RingtoneManager.TYPE_ALARM)
            "system_notification" -> android.media.RingtoneManager.getActualDefaultRingtoneUri(this, android.media.RingtoneManager.TYPE_NOTIFICATION)
            else -> null
        }
        val id = if (tone == null) resources.getIdentifier(if (name.startsWith("system_")) "salat_salat" else name, "raw", packageName) else 0
        h.removeCallbacksAndMessages(null)
        release()
        if (am.ringerMode == AudioManager.RINGER_MODE_VIBRATE) vol *= vf
        if ((id == 0 && tone == null) || vol <= 0f) {
            if (preview && (id != 0 || tone != null)) {
                h.post { android.widget.Toast.makeText(this, "এই রিমাইন্ডারের ভলিউম বন্ধ — শব্দ বাজবে না", android.widget.Toast.LENGTH_LONG).show() }
            }
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            val max = am.getStreamMaxVolume(alarmStream)
            if (!preview && max > 0) {
                val before = am.getStreamVolume(alarmStream)
                val target = kotlin.math.ceil(max * vol).toInt().coerceIn(1, max)
                if (before < target && !am.isVolumeFixed) {
                    try {
                        restoreVolume = before to target
                        am.setStreamVolume(alarmStream, target, 0)
                        restoreVolume = before to am.getStreamVolume(alarmStream)
                    } catch (e: RuntimeException) {
                        android.util.Log.w("PrayerAudio", "Alarm volume change unavailable", e)
                    }
                }
                val actual = am.getStreamVolume(alarmStream)
                if (actual > 0) vol = (vol * max / actual).coerceIn(0f, 1f)
            }
            val m = MediaPlayer()
            mp = m
            m.setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            )
            if (tone != null) m.setDataSource(this, tone)
            else resources.openRawResourceFd(id).use { afd ->
                m.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            m.setVolume(vol, vol)
            m.setOnCompletionListener { stopSelf() }
            m.setOnErrorListener { _, _, _ -> stopSelf(); true }
            m.prepare()
            m.start()
            h.postDelayed({ stopSelf() }, 90_000L)
        } catch (e: Exception) {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startFg() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel("audio", "রিমাইন্ডারের শব্দ", NotificationManager.IMPORTANCE_LOW))
        }
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "audio") else Notification.Builder(this)
        val n = b.setSmallIcon(R.drawable.ic_notif).setContentTitle("রিমাইন্ডার বাজছে").setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(4711, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        else startForeground(4711, n)
    }

    private fun release() {
        try { mp?.stop() } catch (e: Exception) { }
        try { mp?.release() } catch (e: Exception) { }
        mp = null
        val levels = restoreVolume
        restoreVolume = null
        if (levels != null && levels.first != levels.second) {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            try {
                if (am.getStreamVolume(alarmStream) == levels.second) {
                    am.setStreamVolume(alarmStream, levels.first, 0)
                }
            } catch (e: RuntimeException) {
                android.util.Log.w("PrayerAudio", "Alarm volume restore unavailable", e)
            }
        }
    }

    override fun onDestroy() {
        h.removeCallbacksAndMessages(null)
        release()
        super.onDestroy()
    }

    companion object {
        /** vol = ০–১০০ (অ্যালার্ম-ভলিউমের সর্বোচ্চ মাত্রার শতাংশ); vf = ভাইব্রেট মোডে ভলিউমের কত শতাংশ (০ = বাজবে না); preview = অ্যাপের "শুনুন" বোতাম */
        fun play(ctx: Context, name: String, vol: Int, preview: Boolean = false, vf: Int = 25) {
            val i = Intent(ctx, AudioService::class.java).putExtra("name", name).putExtra("vol", vol).putExtra("force", preview).putExtra("vf", vf)
            try {
                if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
            } catch (e: Exception) { }
        }

        fun stop(ctx: Context) {
            try { ctx.stopService(Intent(ctx, AudioService::class.java)) } catch (e: Exception) { }
        }
    }
}
