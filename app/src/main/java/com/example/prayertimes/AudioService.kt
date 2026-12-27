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

/**
 * আযান/"আসসালাত" ক্লিপ নির্দিষ্ট ভলিউমে বাজায় (ফোনের নোটিফিকেশন-ভলিউমের শতাংশ)।
 * ফোন সাইলেন্ট বা ভাইব্রেট মোডে থাকলে বাজায় না (শুধু নোটিফিকেশনের ভাইব্রেশন)।
 * অডিও res/raw/<নাম>.mp3 থেকে।
 */
class AudioService : Service() {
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
        val id = resources.getIdentifier(name, "raw", packageName)
        // সাধারণ মোড: নোটিফিকেশন-ভলিউমের শতাংশ। ভাইব্রেট মোড: অ্যালার্ম-স্ট্রিমে (ভাইব্রেট মোডেও শোনা যায়) কমানো ভলিউম। সাইলেন্ট: বাজে না
        var usage = AudioAttributes.USAGE_NOTIFICATION
        when (am.ringerMode) {
            AudioManager.RINGER_MODE_VIBRATE -> { usage = AudioAttributes.USAGE_ALARM; vol *= vf }
            AudioManager.RINGER_MODE_SILENT -> vol = 0f
        }
        if (id == 0 || vol <= 0f) {
            if (preview && id != 0) {
                h.post { android.widget.Toast.makeText(this, "ফোন সাইলেন্ট মোডে বা ভাইব্রেট-ভলিউম বন্ধ — শব্দ বাজবে না", android.widget.Toast.LENGTH_LONG).show() }
            }
            stopSelf()
            return START_NOT_STICKY
        }
        release()
        try {
            val m = MediaPlayer()
            m.setAudioAttributes(
                AudioAttributes.Builder().setUsage(usage)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            )
            val afd = resources.openRawResourceFd(id)
            m.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            m.setVolume(vol, vol)
            m.setOnCompletionListener { stopSelf() }
            m.setOnErrorListener { _, _, _ -> stopSelf(); true }
            m.prepare()
            m.start()
            mp = m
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
    }

    override fun onDestroy() {
        h.removeCallbacksAndMessages(null)
        release()
        super.onDestroy()
    }

    companion object {
        /** vol = ০–১০০ (নোটিফিকেশন-ভলিউমের শতাংশ); vf = ভাইব্রেট মোডে ভলিউমের কত শতাংশ (০ = বাজবে না); preview = অ্যাপের "শুনুন" বোতাম */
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
