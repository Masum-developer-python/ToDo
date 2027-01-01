package com.example.prayertimes

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager

/** লক/স্ক্রিন-বন্ধ অবস্থায় full-screen intent দিয়ে খোলে (আনলক অবস্থায় ReminderOverlay)। বাইরে চাপলে সরে না; ভিউ PopupView-তে। */
class ReminderPopupActivity : Activity() {
    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        show(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        show(intent)
    }

    private fun show(i: Intent) {
        val v = PopupView.create(this, i) { finish() }
        if (v == null) { finish(); return }
        setContentView(v)
    }
}
