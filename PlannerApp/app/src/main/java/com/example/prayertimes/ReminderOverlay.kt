package com.example.prayertimes

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.view.WindowManager

/**
 * আনলক অবস্থায় পপআপ: অ্যাক্টিভিটি চালু করার বদলে সরাসরি "অন্য অ্যাপের ওপর" ভাসমান উইন্ডো।
 * কারণ: full-screen intent শুধু লক/স্ক্রিন-বন্ধ অবস্থায় চলে; আনলকে শুধু হেডস-আপ আসে, আর
 * ব্যাকগ্রাউন্ড থেকে অ্যাক্টিভিটি চালানো অনেক ফোনে (MIUI/Android 14-15) আটকে যায়।
 * অনুমতি: "অন্য অ্যাপের ওপর দেখানো" (SYSTEM_ALERT_WINDOW)।
 */
object ReminderOverlay {
    private val main = Handler(Looper.getMainLooper())
    private var view: View? = null
    private var wm: WindowManager? = null
    private var auto: Runnable? = null

    /** ফোন এখন জাগ্রত ও আনলক? (লক/স্ক্রিন-বন্ধ হলে ওভারলে নয়, full-screen intent-এর অ্যাক্টিভিটি) */
    fun isUnlocked(ctx: Context): Boolean = try {
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
        val km = ctx.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        pm.isInteractive && !km.isKeyguardLocked
    } catch (e: Exception) { false }

    fun canShow(ctx: Context): Boolean = Settings.canDrawOverlays(ctx)

    /** সফলভাবে বসাতে পারলে true; ব্যর্থ হলে false (ডাকার জায়গা অ্যাক্টিভিটিতে ফিরে যাবে) */
    @Suppress("DEPRECATION")
    fun show(ctx: Context, i: Intent, autoCloseMs: Long): Boolean {
        if (!canShow(ctx)) return false
        return try {
            val app = ctx.applicationContext
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT
            )
            val intent = Intent(i)
            var ok = false
            val task = Runnable {
                try {
                    removeNow()
                    val manager = app.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                    val v = PopupView.create(app, intent) { removeNow() }
                    if (v != null) {
                        manager.addView(v, lp)
                        view = v
                        wm = manager
                        val r = Runnable { removeNow() }
                        auto = r
                        main.postDelayed(r, autoCloseMs)
                        ok = true
                    } else ok = true
                } catch (e: Exception) { ok = false }
            }
            if (Looper.myLooper() == Looper.getMainLooper()) { task.run(); ok } else { main.post(task); true }
        } catch (e: Exception) { false }
    }

    private fun removeNow() {
        auto?.let { main.removeCallbacks(it) }
        auto = null
        try { view?.let { wm?.removeViewImmediate(it) } } catch (e: Exception) { }
        view = null
        wm = null
    }

    /** নোটিফিকেশনের বোতাম/স্নুজ/শেষ — যেকোনো জায়গা থেকে কাজ হলে ওভারলে সরে যায় */
    fun dismiss() {
        if (Looper.myLooper() == Looper.getMainLooper()) removeNow() else main.post { removeNow() }
    }
}
